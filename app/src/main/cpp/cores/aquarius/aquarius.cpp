// PocketPlug - Mattel Electronics Aquarius. See aquarius.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "aquarius.h"
#include <cmath>

namespace {
uint8_t busR(void* c, uint16_t a) { return static_cast<AquariusCore*>(c)->read(a); }
void busW(void* c, uint16_t a, uint8_t d) { static_cast<AquariusCore*>(c)->write(a, d); }
uint8_t ioR(z80* z, uint8_t p) { return static_cast<AquariusCore*>(z->userdata)->in(p); }
void ioW(z80* z, uint8_t p, uint8_t d) { static_cast<AquariusCore*>(z->userdata)->out(p, d); }
const char* const ROWS[2][8] = { { "=\b:\r;.", "-/0pl,", "9okmnj", "8i7uhb", "6ygvcf", "5t4rdx", "3esz a", "2w1q" },
                                 { "+\\*\x01@>", "_^?PL<", ")OKMNJ", "(I'UHB", "&YGVCF", "%T$RDX", "#ESZ\x01" "A", "\"W!Q" } };
constexpr uint32_t HZ1800 = TapeWave::UNIT / 3600, HZ900 = TapeWave::UNIT / 1800;      // half waves
}

AquariusCore::AquariusCore() : HomeCore("AQU1"), m_frame(W * H, 0xff000000)
{
    m_hold = 5; m_mods[7] = 0x30;
    // the TEA1002's sixteen colours
    static const double lum[16] = { 0, 22.5, 44, 66.5, 8.5, 31, 52.5, 100, 75, 52.5, 31, 8.5, 66.5, 44, 22.5, 0 };
    static const int phase[16] = { 0, 103, 241, 167, 347, 61, 283, 0, 0, 283, 61, 347, 167, 241, 103, 0 }, amp[16] = { 0, 48, 44, 33, 33, 44, 48, 0, 0, 24, 22, 17, 17, 22, 24, 0 };
    for (int i = 0; i < 16; i++) {
        double a = (phase[i] - 6) * 3.14159265358979 / 180, y = lum[i] / 100, u = std::cos(a) * amp[i] / 100, v = std::sin(a) * amp[i] / 100;
        auto c = [](double x) { return uint32_t(std::clamp(x * 255, 0.0, 255.0)); };
        m_pal[i] = 0xff000000 | c(y + v * 1.14) << 16 | c(y - u * 0.395 - v * 0.581) << 8 | c(y + u * 2.032);
    }
    m_ay.inA = [this] { return disc(0); };
    m_ay.inB = [this] { return disc(1); };
}
void AquariusCore::loaded() { m_cpu.read_byte = busR; m_cpu.write_byte = busW; m_cpu.port_in = ioR; m_cpu.port_out = ioW; m_cpu.userdata = this; }

bool AquariusCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        if (r.name == "aq_s2.u2" && r.data.size() == 0x2000) { std::copy(r.data.begin(), r.data.end(), m_rom); got |= 1; }
        if (r.name == "aq2.u5" && r.data.size() == 0x800) { std::copy(r.data.begin(), r.data.end(), m_font); got |= 2; }
    }
    if (got != 3) { error = std::string("Missing ") + (got & 1 ? "aq2.u5" : "aq_s2.u2") + " (from aquarius.zip)"; return false; }
    reset();
    return true;
}

void AquariusCore::reset() { fresh(); m_s = State(); m_ay.reset(); z80_init(&m_cpu); loaded(); }

uint8_t AquariusCore::read(uint16_t a)
{
    if (m_s.swap) a ^= 0xc000 * ((a >> 14) == 0 || (a >> 14) == 3);
    if (a < 0x3000) return a < 0x2000 ? m_rom[a] : 0;
    if (a < 0x4000) return m_s.ram[a - 0x3000];
    if (a < 0x8000) return m_s.ram[a - 0x3000];
    if (a < 0xc000 || m_cart.empty()) return 0xff ^ m_s.lock;
    size_t n = m_cart.size(), o = a & 0x3fff;
    if (n > 0x4000) o = o & 0x2000 ? o + n - 0x4000 : o + m_s.bank * 0x2000u;      // the SuperCarts change 8 KB at a time
    return m_cart[o % n] ^ m_s.lock;
}
void AquariusCore::write(uint16_t a, uint8_t d)
{
    if (m_s.swap) a ^= 0xc000 * ((a >> 14) == 0 || (a >> 14) == 3);
    if (a >= 0x3000 && a < 0x8000) m_s.ram[a - 0x3000] = d;
    else if (a >= 0xe000) m_s.bank = (d ^ m_s.lock) & 127;
}

// a hand controller: a disc of sixteen directions and six keys, all on the same eight wires
uint8_t AquariusCore::disc(int p) const
{
    static const uint8_t way[16] = { 0xfb, 0xeb, 0xe9, 0xf9, 0xfd, 0xed, 0xec, 0xfc, 0xfe, 0xee, 0xe6, 0xf6, 0xf7, 0xe7, 0xe3, 0xf3 }, keys[6] = { 0xbf, 0x7b, 0x5f, 0xdf, 0x7d, 0x7e };
    uint32_t j = m_in >> (p * 16); uint8_t v = 0xff;
    float x = m_stick[p * 2] + (j & 2 ? 1.f : 0) - (j & 1 ? 1.f : 0), y = m_stick[p * 2 + 1] + (j & 8 ? 1.f : 0) - (j & 4 ? 1.f : 0);
    if (x * x + y * y > 0.12f) v &= way[int(std::lround(std::atan2(x, -y) * 8 / 3.14159265)) & 15];
    for (int i = 0; i < 6; i++) if (j >> (i + 4) & 1) v &= keys[i];
    return v;
}

uint8_t AquariusCore::in(uint8_t p)
{
    switch (p) {
    case 0xf6: return m_ay.read();
    case 0xfc: return uint8_t(0xfe | tapeLevel(m_cpu.cyc, CLOCK));
    case 0xfd: return m_s.line < 16 || m_s.line > 215 ? 0xfe : 0xff;
    case 0xfe: return 0xff;
    case 0xff: { uint8_t v = 0; for (int i = 0; i < 8; i++) if (!(m_cpu.port_hi >> i & 1)) v |= row(i); return uint8_t(~v); }
    }
    return 0xff;
}
void AquariusCore::out(uint8_t p, uint8_t d)
{
    switch (p) {
    case 0xf6: audioTo(m_cpu.cyc); m_ay.write(d); break;
    case 0xf7: m_ay.address(d); break;
    case 0xfc:
        if ((d & 1) == m_s.speaker) break;
        audioTo(m_cpu.cyc);
        if (m_cpu.pc >= 0x1b00 && m_cpu.pc < 0x1c00 && !m_s.swap) tapeOut(m_s.speaker, m_cpu.cyc, CLOCK);    // (the ROM's tape routines; the rest is sound)
        m_s.speaker = d & 1; break;
    case 0xfd: m_s.swap = d & 1; break;
    case 0xff: m_s.lock = d; break;
    }
}

// ---- tapes ----
bool AquariusCore::fromCaq(const std::vector<uint8_t>& d)
{
    size_t p = 0;
    while (p < d.size() && p < 300 && d[p] == 0xff) p++;
    if (p < 4 || p + 8 > d.size() || d[p]) return false;
    TapeWave& t = m_tape[0]; t.clear();
    auto bit = [&](int b) { for (int i = 0; i < 4; i++) t.add(b ? HZ1800 : HZ900); };
    auto byte = [&](uint8_t v) { bit(0); for (int i = 7; i >= 0; i--) bit(v >> i & 1); bit(1); bit(1); };
    for (int i = 0; i < 60; i++) byte(0xff);
    for (size_t i = p - std::min<size_t>(p, 12); i < d.size(); i++) byte(d[i]);
    t.silence(TapeWave::UNIT);
    return true;
}

bool AquariusCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 1) {
        m_tape[1].clear(); h.head[1].rewind();
        if (path.empty()) return true;
        auto d = TapeWave::file(path);
        return d.empty() || m_tape[1].fromWav(d, error);
    }
    if (drive != 0 && drive != 2 && drive != 3) { error = "No such drive"; return false; }
    auto d = TapeWave::file(path);
    if (d.empty()) { error = "The file couldn't be read"; return false; }
    if (drive == 3) {
        if (d.size() % 0x1000 || d.size() > 0x100000) { error = "Not an Aquarius cartridge"; return false; }
        m_cart = d; reset(); return true;
    }
    if (TapeWave::isWav(d)) { if (!m_tape[0].fromWav(d, error)) return false; }
    else if (!fromCaq(d)) { m_tape[0].clear(); error = "Not an Aquarius tape (.caq, .wav)"; return false; }
    h.head[0].rewind(); h.deck = 0;
    if (drive == 0 && !m_quiet) start();
    return true;
}

void AquariusCore::start()
{
    reset(); h.head[0].rewind();
    if (!m_tape[0].empty()) { m_cart.clear(); type("\r\x02\x10" "CLOAD\r\x02\x08\r\x01RUN\r", 60); }     // RETURN starts BASIC, and the recorder
}

bool AquariusCore::press(char c, uint8_t* rows)
{
    if (c >= 'A' && c <= 'Z') c = char(c + 32);
    for (int s = 0; s < 2; s++) for (int r = 0; r < 8; r++) if (const char* p = c > 1 ? strchr(ROWS[s][r], c) : nullptr) {
        rows[r] |= uint8_t(1 << (p - ROWS[s][r])); if (s) rows[7] |= 16;
        return true;
    }
    return false;
}

// ---- time ----
void AquariusCore::audioTo(uint64_t t)
{
    for (; h.audioAt < t; h.audioAt++) mix((m_s.speaker ? 7000.f : 0) + (h.audioAt & 1 ? 0 : m_ay.clock() * 9000.f), CLOCK / 44100);
}

void AquariusCore::frame()
{
    for (int l = 0; l < 262; l++) {
        m_s.line = l;
        if (l < H) {
            uint32_t* p = &m_frame[size_t(l) * W];
            int r = (l >> 3) - 2;
            for (int x = 0; x < 44; x++) {
                int at = r >= 0 && r < 25 && x >= 2 && x < 42 ? r * 40 + x - 2 : 0;
                uint8_t g = m_font[m_s.ram[at] * 8 + (l & 7)], c = m_s.ram[0x400 + at];
                uint32_t fg = m_pal[c >> 4], bg = m_pal[c & 15];
                for (int i = 0; i < 8; i++) *p++ = g & 0x80 >> i ? fg : bg;
            }
        }
        h.cycles += 225;            // (229, some of which the picture takes)
        uint64_t t0 = m_cpu.cyc;
        while (double(m_cpu.cyc - t0) < h.cycles) z80_step(&m_cpu);
        h.cycles -= double(m_cpu.cyc - t0);
    }
    audioTo(m_cpu.cyc);
}
