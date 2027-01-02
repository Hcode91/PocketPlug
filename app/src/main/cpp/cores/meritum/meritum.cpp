// PocketPlug - Mera-Elzab Meritum: see meritum.h
// SPDX-License-Identifier: BSD-3-Clause
#include "meritum.h"

#define ME(c) static_cast<MeritumCore*>(c)
namespace {
uint8_t mR(void* c, uint16_t a) { return ME(c)->read(a); }
void mW(void* c, uint16_t a, uint8_t d) { ME(c)->write(a, d); }
uint8_t pR(z80* z, uint8_t p) { return ME(z->userdata)->in(p); }
void pW(z80* z, uint8_t p, uint8_t d) { ME(z->userdata)->out(p, d); }
// row * 8 + bit, without and with SHIFT
const char KEYS[2][65] = { "@ABCDEFGHIJKLMNOPQRSTUVWXYZ\1\1\1\1\1" "0123456789:;,-./" "\r\1\1\1\1\1\1 " "\1\1\1\1\1\1\1\1",
                           "\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1\1" "\1!\"#$%&'()*+<=>?" "\1\1\1\1\1\1\1\1" "\1\1\1\1\1\1\1\1" };
}

MeritumCore::MeritumCore(int model) : HomeCore("MERI"), m_model(model), m_frame(W * H, 0xff000000) { m_mods[7] = 1; }

bool MeritumCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    // three of the chips are the same in both, and may be in the other's file only
    static const char* const A[7] = { "rom_0.ic7", "rom_1.ic8", "rom_2.ic9", "rom_3.ic10", "rom_4.ic11", "rom_5.ic12", "rom_6.ic13" };
    static const char* const B[7] = { "01.ic7", "02.ic8", "03.ic9", "04.ic10", "05.ic11", "06.ic12", "07.ic13" };
    int got = 0; bool font = false;
    for (auto& r : roms) {
        for (int i = 0; i < 7; i++) {
            const bool mine = r.name == (m_model == 2 ? B : A)[i], same = (i == 1 || i == 2 || i == 5) && r.name == (m_model == 2 ? A : B)[i];
            if ((mine || (same && !(got >> i & 1))) && r.data.size() == 0x800) { std::copy(r.data.begin(), r.data.end(), m_rom + i * 0x800); got |= 1 << i; }
        }
        if (m_model == 1 && r.name == "char_gen.ic72" && r.data.size() == 0x800) { for (int i = 0; i < 0x1000; i++) m_font[i] = uint8_t(~r.data[size_t((i & 0x3ff) | (i >> 1 & 0x400))]); font = true; }
        if (m_model == 2 && r.name == "chargen.ic72" && r.data.size() == 0x1000) { for (int i = 0; i < 0x1000; i++) m_font[i] = uint8_t(~r.data[size_t(i)]); font = true; }
    }
    for (int i = 0; i < 7; i++) if (!(got >> i & 1)) { error = std::string("Missing ") + (m_model == 2 ? B : A)[i] + (m_model == 2 && i != 1 && i != 2 && i != 5 ? " (from meritum2.zip)" : " (from meritum1.zip)"); return false; }
    if (!font) { error = m_model == 2 ? "Missing chargen.ic72 (from meritum2.zip)" : "Missing char_gen.ic72 (from meritum1.zip)"; return false; }
    reset();
    return true;
}

void MeritumCore::loaded() { m_cpu.userdata = this; m_cpu.read_byte = mR; m_cpu.write_byte = mW; m_cpu.port_in = pR; m_cpu.port_out = pW; }
void MeritumCore::reset() { fresh(); m_s = State(); z80_init(&m_cpu); loaded(); }

// ---- memory ----
uint8_t MeritumCore::read(uint16_t a) const
{
    if (a < 0x3800) return m_rom[a];
    if (a < 0x3c00) {
        uint8_t v = 0;
        for (int i = 0; i < 8; i++) if (a >> i & 1) v |= row(i);
        if (a & 0x40) v |= uint8_t((m_in & 1) << 5 | (m_in & 2) << 5 | (m_in & 4) << 1 | (m_in & 8) << 1 | (m_in & 0x30 ? 0x80 : 0));
        return v;
    }
    return m_model == 1 && a >= 0x8000 ? 0xff : m_s.ram[a - 0x3c00];
}
void MeritumCore::write(uint16_t a, uint8_t d) { if (a >= 0x3c00 && (m_model == 2 || a < 0x8000)) m_s.ram[a - 0x3c00] = d; }

uint8_t MeritumCore::in(uint8_t p)
{
    if (p == 0xff) return uint8_t((m_s.latch & 8 ? 0 : 0x40) | (m_s.pulse ? 0x80 : 0) | 0x3f);
    return p == 0xfd ? 0x05 : 0xff;
}
void MeritumCore::out(uint8_t p, uint8_t d)
{
    if (p != 0xff) return;
    if (d & 4 && ((d & 3) == 1) != ((m_s.latch & 3) == 1)) tapeOut((d & 3) == 1, m_cpu.cyc, CLOCK);
    m_s.latch = d; m_s.pulse = 0;
}

// ---- time ----
void MeritumCore::frame()
{
    static const float L[4] = { 0, 6000, -6000, 0 };
    if (m_s.want && ready() && !--m_s.want) program();
    for (h.cycles += double(LINES) * LINE; h.cycles > 0;) {
        const uint64_t t = m_cpu.cyc;
        z80_step(&m_cpu);
        const int n = int(m_cpu.cyc - t); h.cycles -= n;
        // the recorder runs; the middle of a pulse is what counts, for the ROM is late for the first bit
        if (m_s.latch & 4) { const int e = tapeLevel(m_cpu.cyc, CLOCK); if (!e && m_s.ear) m_s.pulse = 1; m_s.ear = uint8_t(e); }
        const float v = m_s.latch & 4 ? 0 : L[m_s.latch & 3];
        for (int i = 0; i < n; i++) mix(v, CLOCK / 44100);
    }
    static const uint32_t C[3] = { 0xffe8ecf0, 0xff40f060, 0xffffb020 };
    const uint32_t on = C[m_colour >= 0 && m_colour < 3 ? m_colour : 0], off = 0xff0c0c0e;
    std::fill(m_frame.begin(), m_frame.end(), off);
    const bool wide = m_s.latch & 8;
    for (int y = 0; y < 192; y++) for (int x = 0; x < 64; x += wide ? 2 : 1) {
        const int l = y % 12; uint8_t c = m_s.ram[y / 12 * 64 + x], g;
        if (m_model == 1) c &= 0xbf;
        // (Model 1's comma and semicolon hang lower)
        if (m_model == 1 && c == 0x2c && l >= 2) g = m_font[0x2be + l]; else if (m_model == 1 && c == 0x3b && l >= 1) g = m_font[0x3af + l]; else g = m_font[c << 4 | l];
        uint32_t* o = &m_frame[size_t((y + 8) * W + 8 + x * 6)];
        for (int i = 0; i < 6; i++) { const uint32_t v = g >> (5 - i) & 1 ? on : off; if (wide) o[i * 2] = o[i * 2 + 1] = v; else o[i] = v; }
    }
}

// BASIC says READY and waits, or asks how much memory it may have
bool MeritumCore::ready()
{
    if (m_s.ram[64] == ' ' && std::find(&m_s.ram[0], &m_s.ram[40], '?') != &m_s.ram[40]) return true;
    for (int l = 15; l >= 0; l--) { int i = 0; while (i < 5 && !((m_s.ram[l * 64 + i] ^ "READY"[i]) & 0x3f)) i++; if (i == 5) return true; }
    return false;
}

bool MeritumCore::press(char c, uint8_t* rows)
{
    if (c >= 'a' && c <= 'z') c = char(c - 32);
    for (int s = 0; s < 2; s++) for (int i = 0; i < 64; i++) if (c > 3 && KEYS[s][i] == c) { rows[i >> 3] |= uint8_t(1 << (i & 7)); if (s) rows[7] |= 1; return true; }
    return false;
}

// a command file: 1 = some bytes and where they go, 2 = where it starts
void MeritumCore::program()
{
    const auto& d = m_command;
    for (size_t p = 0; p + 4 <= d.size();) {
        const int kind = d[p], at = d[p + 2] | d[p + 3] << 8; int n = d[p + 1];
        if (kind == 2) { m_cpu.pc = uint16_t(at); m_cpu.halted = 0; return; }
        if (kind == 1) { if (n < 3) n += 256; for (int i = 0; i < n - 2 && p + 4 + size_t(i) < d.size(); i++) write(uint16_t(at + i), d[p + 4 + size_t(i)]); }
        else if (kind > 0x1f) return;
        p += 2 + size_t(n);
    }
}

void MeritumCore::start()
{
    h.head[0] = {}; reset(); h.deck = 0;
    if (!m_command.empty()) { m_s.want = 90; type("\x03\r", 60); return; }
    if (m_quiet || m_tape[0].empty()) return;
    // BASIC on a tape begins with three D3s, a program of its own with a 55
    type(m_machine ? "\x03\r\x02\x0a\x03SYSTEM\r\x02\x04" + m_name + "\r\x01/\r" : "\x03\r\x02\x0a\x03" "CLOAD\r\x01RUN\r", 60);
}

bool MeritumCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive < 0 || drive > 2) return false;
    TapeWave& t = m_tape[drive == 1];
    if (path.empty()) { t.clear(); h.head[drive == 1].rewind(); return true; }
    const auto d = TapeWave::file(path);
    if (drive != 1) { m_command.clear(); m_machine = false; }
    if (TapeWave::isWav(d)) { if (!t.fromWav(d, error)) return false; }
    else if (drive != 1 && d.size() > 8 && (d[0] == 1 || d[0] == 5)) { m_tape[0].clear(); m_command = d; }
    else if (d.size() > 20 && std::find(d.begin(), d.begin() + long(std::min<size_t>(d.size(), 600)), 0xa5) != d.begin() + long(std::min<size_t>(d.size(), 600))) {
        // bytes, highest bit first: a pulse, and a second one half way for 1. The ROM counts loops, so everything goes quicker than on a TRS-80.
        const double S = 1.77408 / 2.5 * 10; const uint32_t P = uint32_t(128 * S), G = uint32_t(1000 * S);
        t.clear(); t.add(G);
        for (uint8_t v : d) {
            for (int i = 7; i >= 0; i--) { t.add(P); t.add(G - P); if (v >> i & 1) { t.add(P); t.add(G - P); } else t.silence(G); }
            t.silence(2000);                                    // (writing takes its time too)
        }
        const size_t at = size_t(std::find(d.begin(), d.end(), 0xa5) - d.begin()) + 1;
        if (drive != 1 && at + 7 < d.size() && d[at] == 0x55) { m_machine = true; m_name.assign(d.begin() + long(at) + 1, d.begin() + long(at) + 7); while (!m_name.empty() && m_name.back() == ' ') m_name.pop_back(); }
    }
    else { error = "This machine takes tapes (.wav .cas) and command files (.cmd)."; return false; }
    h.head[drive == 1].rewind();
    if (drive == 0) start();
    return true;
}
