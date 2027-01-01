// PocketPlug - Laser 200 and VZ-200: see vz200.h
// SPDX-License-Identifier: GPL-2.0-or-later
#include "vz200.h"
#include "../../common/mc6847_fonts.inc"

#define ME(c) static_cast<Vz200Core*>(c)
namespace {
uint8_t mR(void* c, uint16_t a) { return ME(c)->read(a); }
void mW(void* c, uint16_t a, uint8_t d) { ME(c)->write(a, d); }
uint8_t pR(z80* z, uint8_t p) { return ME(z->userdata)->in(p); }
void pW(z80*, uint8_t, uint8_t) {}
// row * 8 + bit, without and with SHIFT
const char KEYS[2][65] = { "TW\001EQR\001\001" "GS\001DAF\001\001" "BX\001CZV\001\001" "52\001314\001\001" "N.\001, M\001\001" "69-807\001\001" "YO\rIPU\001\001" "HL:K;J\001\001",
                           "\001\001\001\001\001\001\001\001" "\001\001\001\001\001\001\001\001" "\001\001\001\001\001\001\001\001" "%\"\001#!$\001\001" "^>\001<\001\\\001\001" "&)=(@'\001\001" "\001[\001\001]\001\001\001" "\001?*/+\001\001\001" };
}

Vz200Core::Vz200Core(bool vz) : HomeCore("VZ20"), m_vz(vz), m_frame(W * H, 0xff000000) { m_mods[2] = 4; m_mods[1] = 4; }

bool Vz200Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    const char* const names[2] = { m_vz ? "vtechv20.u09" : "vtechv12.u09", m_vz ? "vtechv20.u10" : "vtechv12.u10" };
    int got = 0;
    for (auto& r : roms) for (int i = 0; i < 2; i++) if (r.name == names[i] && r.data.size() == 0x2000) { std::copy(r.data.begin(), r.data.end(), m_rom + i * 0x2000); got |= 1 << i; }
    // VZ-200 Enhanced BASIC, when it's there
    if (got != 3) { error = std::string("Missing ") + names[got & 1] + (m_vz ? " (from vz200.zip or laser210.zip)" : " (from laser200.zip)"); return false; }
    reset();
    return true;
}

void Vz200Core::loaded() { m_cpu.userdata = this; m_cpu.read_byte = mR; m_cpu.write_byte = mW; m_cpu.port_in = pR; m_cpu.port_out = pW; }
void Vz200Core::reset() { fresh(); m_s = State(); z80_init(&m_cpu); loaded(); }

// ---- memory ----
uint8_t Vz200Core::read(uint16_t a)
{
    if (a < 0x4000) return m_rom[a];
    if (a >= 0x7000 && a < 0xd000) return m_s.ram[a - 0x7000];
    if (a < 0x6800 || a >= 0x7000) return 0xff;
    uint8_t v = 0;
    for (int i = 0; i < 8; i++) if (!(a >> i & 1)) v |= row(i);
    if (m_keys) {
        auto k = [&](int bit, int r, int m) { if (m_in >> bit & 1 && !(a >> r & 1)) v |= uint8_t(m); };
        k(2, 0, 0x10); k(3, 1, 0x10); k(0, 4, 0x20); k(1, 4, 8); k(4, 4, 0x10); k(5, 2, 4);
    }
    v = uint8_t(~v & 0x3f);
    // the keys are looked at in short bursts, the tape without a pause
    if (m_cpu.cyc - h.tapeRead > 20000) m_s.looks = 0;
    if (m_s.looks < 40) { m_s.looks++; h.tapeRead = m_cpu.cyc; if (!h.head[h.deck].level(m_tape[h.deck])) v |= 0x40; }
    else { if (m_cpu.cyc - h.tapeRead > 1500) h.tapeRead = m_cpu.cyc; if (!tapeLevel(m_cpu.cyc, CLOCK)) v |= 0x40; }     // (it waits while "LOADING" is written)
    return uint8_t(v | (m_s.low ? 0 : 0x80));
}
void Vz200Core::write(uint16_t a, uint8_t d)
{
    if (a >= 0x7000 && a < 0xd000) { m_s.ram[a - 0x7000] = d; return; }
    if (a < 0x6800 || a >= 0x7000) return;
    if ((d ^ m_s.latch) & 0x21) audioTo(m_cpu.cyc);
    if ((d ^ m_s.latch) & 6) tapeOut(d >> 2 & 1, m_cpu.cyc, CLOCK);
    m_s.latch = d;
}
uint8_t Vz200Core::in(uint8_t p) const
{
    if ((p & 0xf0) != 0x20 || m_keys) return 0xff;
    uint8_t v = 0;
    for (int j = 0; j < 2; j++) {
        const uint32_t k = m_in >> (j * 8);
        if (!(p >> (j * 2) & 1)) v |= uint8_t((k >> 2 & 3) | (k & 3) << 2 | (k & 0x10));
        if (!(p >> (j * 2 + 1) & 1) && k & 0x20) v |= 0x10;
    }
    return uint8_t(~v);
}

// ---- time ----
void Vz200Core::audioTo(uint64_t t)
{
    static const float L[4] = { 0, 7000, -7000, 0 };
    const float v = L[(m_s.latch >> 4 & 2) | (m_s.latch & 1)];
    for (; h.audioAt < t; h.audioAt++) mix(v, CLOCK / 44100);
}

void Vz200Core::drawLine(int y)
{
    static const uint32_t C[16] = { 0xff30d200, 0xffc1e500, 0xff4c3ab4, 0xff9a3236, 0xffbfc8ad, 0xff41af71, 0xffc84ef0, 0xffd47f00,
                                    0xff263016, 0xff30d200, 0xff263016, 0xffbfc8ad, 0xff007c00, 0xff30d200, 0xff6b2700, 0xffffb700 };
    uint32_t* o = &m_frame[size_t((y + 16) * W)];
    const bool css = m_s.latch & 0x10, dots = m_s.latch & 8;
    const uint32_t edge = dots ? C[css ? 4 : 0] : C[8];
    if (y < 0 || y >= 192) { std::fill(o, o + W, edge); return; }
    std::fill(o, o + 20, edge); std::fill(o + W - 20, o + W, edge); o += 20;
    for (int x = 0; x < 32; x++) {
        if (dots) { const uint8_t b = m_s.ram[y / 3 * 32 + x]; for (int i = 0; i < 8; i++) *o++ = C[(b >> (6 - (i & 6)) & 3) | (css ? 4 : 0)]; continue; }
        const uint8_t c = m_s.ram[y / 12 * 32 + x]; const int l = y % 12;
        uint8_t g; uint32_t on, off;
        if (c & 0x80) { g = semigraphics4_fontdata8x12[(c & 15) * 12 + l]; on = C[c >> 4 & 7]; off = C[8]; }
        else { g = uint8_t(vdg_fontdata8x12[(c & 63) * 12 + l] ^ (c & 0x40 ? 0xff : 0)); on = C[css ? 15 : 13]; off = C[css ? 14 : 12]; }
        for (int i = 0; i < 8; i++) *o++ = g << i & 0x80 ? on : off;
    }
}

void Vz200Core::frame()
{
    if (m_s.want && ready()) { if (!--m_s.want) snapshot(); }
    for (int y = 0; y < LINES; y++) {
        m_s.low = y >= TOP + 192 && y < TOP + 224;
        for (h.cycles += LINE; h.cycles > 0;) {
            const uint64_t t = m_cpu.cyc;
            if (m_s.low) z80_gen_int(&m_cpu, 0xff); else m_cpu.int_pending = 0;
            z80_step(&m_cpu);
            h.cycles -= double(m_cpu.cyc - t);
        }
        if (y >= TOP - 16 && y < TOP + 208) drawLine(y - TOP);
    }
    audioTo(m_cpu.cyc);
}

// BASIC says READY and waits
bool Vz200Core::ready()
{
    static const uint8_t R[5] = { 18, 5, 1, 4, 25 };
    for (int l = 0; l < 16; l++) { int i = 0; while (i < 5 && (m_s.ram[l * 32 + i] & 63) == R[i]) i++; if (i == 5) return true; }
    return false;
}

bool Vz200Core::press(char c, uint8_t* rows)
{
    if (c >= 'a' && c <= 'z') c = char(c - 32);
    for (int s = 0; s < 2; s++) for (int i = 0; i < 64; i++) if (c > 3 && KEYS[s][i] == c) { rows[i >> 3] |= uint8_t(1 << (i & 7)); if (s) rows[2] |= 4; return true; }
    return false;
}

// a memory picture: 4 letters, a name of 17, what it is, where it goes
void Vz200Core::snapshot()
{
    const auto& d = m_picture; if (d.size() < 25) return;
    const int at = d[22] | d[23] << 8, end = at + int(d.size()) - 24;
    for (size_t i = 24; i < d.size(); i++) write(uint16_t(at + int(i) - 24), d[i]);
    auto word = [&](int a, int v) { write(uint16_t(a), uint8_t(v)); write(uint16_t(a + 1), uint8_t(v >> 8)); };
    if (d[21] == 0xf1) { word(0x788e, at); m_cpu.pc = uint16_t(at); m_cpu.halted = 0; }
    else { word(0x78a4, at); word(0x78f9, end); word(0x78fb, end); word(0x78fd, end); if (!m_quiet) type("RUN\r", 10); }
}

void Vz200Core::start()
{
    h.head[0] = {}; reset(); h.deck = 0;
    if (!m_picture.empty()) { m_s.want = 30; return; }
    if (!m_quiet && !m_tape[0].empty()) type("\x03" "CRUN\r", 30);
}

bool Vz200Core::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive < 0 || drive > 2) return false;
    TapeWave& t = m_tape[drive == 1];
    if (path.empty()) { t.clear(); h.head[drive == 1].rewind(); return true; }
    const auto d = TapeWave::file(path);
    if (drive != 1) m_picture.clear();
    if (TapeWave::isWav(d)) { if (!t.fromWav(d, error)) return false; for (int i = 0; i < 6; i++) t.add(2800); }        // (the last wave needs its end)
    else if (drive != 1 && d.size() > 24 && d.size() < 50000 && (d[21] == 0xf0 || d[21] == 0xf1) && (d[22] | d[23] << 8) >= 0x7000) { m_tape[0].clear(); m_picture = d; }
    else if (d.size() > 200 && d.size() < 200000 && std::count(d.begin(), d.begin() + 100, 0x80) > 60) {
        // bytes, highest bit first: a short wave, then two more for 1 or a long one for 0
        t.clear(); t.add(TapeWave::UNIT / 2);
        const uint32_t S = TapeWave::UNIT / 3600; bool zero = false;
        for (uint8_t v : d) {
            for (int i = 7; i >= 0; i--) { t.add(S); t.add(S); if (v >> i & 1) for (int k = 0; k < 4; k++) t.add(S); else { t.add(S * 2); t.add(S * 2); } }
            if (!v && !zero) { zero = true; t.silence(S * 12); }
        }
        for (int i = 0; i < 6; i++) t.add(S);
        t.add(TapeWave::UNIT);
    }
    else { error = "This machine takes tapes (.wav .cas) and memory pictures (.vz)."; return false; }
    h.head[drive == 1].rewind();
    if (drive == 0) start();
    return true;
}
