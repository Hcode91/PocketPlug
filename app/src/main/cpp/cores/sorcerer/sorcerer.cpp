// PocketPlug - Exidy Sorcerer. See sorcerer.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "sorcerer.h"

namespace {
uint8_t busR(void* c, uint16_t a) { return static_cast<SorcererCore*>(c)->read(a); }
void busW(void* c, uint16_t a, uint8_t d) { static_cast<SorcererCore*>(c)->write(a, d); }
uint8_t ioR(z80* z, uint8_t p) { return static_cast<SorcererCore*>(z->userdata)->in(p); }
void ioW(z80* z, uint8_t p, uint8_t d) { static_cast<SorcererCore*>(z->userdata)->out(p, d); }
// bits 0-4 of each line
const char* const ROWS[2][12] = { { "\x01\x01\x01\x01\x01", "\x0c\x01 \x01\x01", "xzaq1", "cdsw2", "fre43", "bvgt5", "mnhy6", "kiju7", ",lo98", "/.;p0", "\\@][:", "_\r\x01^-" },
                                  { "\x01\x01\x01\x01\x01", "\x01\x01\x01\x01\x01", "XZAQ!", "CDSW\"", "FRE$#", "BVGT%", "MNHY&", "KIJU'", "<LO)(", "?>+P\x01", "|`}{*", "\x01\x01\x01~=" } };
constexpr double UNITS = 20000;                 // of Got::end in a second
}

SorcererCore::SorcererCore() : HomeCore("SOR1"), m_frame(W * H, 0xff000000) { m_hold = 5; m_mods[0] = 28; }
void SorcererCore::loaded() { m_cpu.read_byte = busR; m_cpu.write_byte = busW; m_cpu.port_in = ioR; m_cpu.port_out = ioW; m_cpu.userdata = this; }

bool SorcererCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        if (r.name == "exmo1-1.1e" && r.data.size() == 0x800) { std::copy(r.data.begin(), r.data.end(), m_rom); got |= 1; }
        if (r.name == "exmo1-2.2e" && r.data.size() == 0x800) { std::copy(r.data.begin(), r.data.end(), m_rom + 0x800); got |= 2; }
        if (r.name == "exchr-1.20d" && r.data.size() == 0x400) { std::copy(r.data.begin(), r.data.end(), m_font); got |= 4; }
        if (r.name == "exidy standard basic v1.rom" && r.data.size() == 0x2000) m_basic = r.data;
    }
    static const char* const names[3] = { "exmo1-1.1e", "exmo1-2.2e", "exchr-1.20d" };
    for (int i = 0; i < 3; i++) if (!(got >> i & 1)) { error = std::string("Missing ") + names[i] + " (from sorcerer.zip)"; return false; }
    m_pac = m_basic;
    reset();
    return true;
}

void SorcererCore::reset()
{
    double at = m_s.at; uint32_t seen = m_s.seen;
    fresh(); m_s = State(); m_s.at = at; m_s.seen = seen; m_s.sent = 1;
    z80_init(&m_cpu); loaded(); m_cpu.pc = 0xe000;
}

void SorcererCore::keyEvent(int code, bool down)
{
    if (code == 128) { if (down) reset(); }
    else key(code, down);
}

uint8_t SorcererCore::read(uint16_t a) const
{
    if (a >= 0xc000 && a < 0xe000) return m_pac.empty() ? 0xff : m_pac[(a & 0x1fff) % m_pac.size()];
    if (a >= 0xe000 && a < 0xf000) return m_rom[a & 0xfff];
    if (a >= 0xf800 && a < 0xfc00) return m_font[a & 0x3ff];
    return m_s.ram[a];
}
void SorcererCore::write(uint16_t a, uint8_t d)
{
    if ((a >= 0xc000 && a < 0xf000) || (a >= 0xf800 && a < 0xfc00)) return;
    m_s.ram[a] = d;
}

uint8_t SorcererCore::in(uint8_t p)
{
    switch (p) {
    case 0xfc: tape(m_cpu.cyc); m_s.have = 0; return m_s.byte;
    case 0xfd: tape(m_cpu.cyc); return uint8_t(0xe0 | (m_s.outAt <= double(m_cpu.cyc) ? 1 : 0) | (m_s.have ? 2 : 0));
    case 0xfe: {
        uint8_t v = row(m_s.line & 15);
        if ((m_s.line & 15) == 13) v |= uint8_t((m_in & 1 ? 4 : 0) | (m_in & 4 ? 8 : 0));
        if ((m_s.line & 15) == 14) v |= uint8_t((m_in & 2 ? 8 : 0) | (m_in & 8 ? 2 : 0) | (m_in & 16 ? 4 : 0));
        return uint8_t(0xc0 | (m_s.y < 240 ? 0x20 : 0) | (~v & 31));
    }
    case 0xff: return 0x7f;                     // the printer's never busy
    }
    return 0xff;
}

void SorcererCore::out(uint8_t p, uint8_t d)
{
    tape(m_cpu.cyc);
    switch (p) {
    case 0xfc: {                                // a byte for the tape: 1 = two short half waves, 0 = one long one, at 300 baud eight and four
        if (m_s.port & 0x80) break;
        bool slow = !(m_s.port & 0x40);
        const double bit = slow ? 1 / 300.0 : 1 / 1200.0;
        m_s.outAt = double(m_cpu.cyc) + CLOCK * bit * 11;
        if (!(m_s.port & 0x30)) break;
        TapeWave& t = m_tape[1];
        auto put = [&](int b) {
            const int n = slow ? (b ? 16 : 8) : (b ? 2 : 1); const uint32_t l = uint32_t(TapeWave::UNIT * bit / n);
            for (int i = 0; i < n; i++) t.add(l);
        };
        if (h.writing > 25) { if (!t.empty()) t.silence(TapeWave::UNIT); for (int i = 0; i < 300; i++) put(1); }
        put(0); for (int i = 0; i < 8; i++) put(d >> i & 1); put(1); put(1);
        t.dirty = true; h.writing = 0;
        break;
    }
    case 0xfe: m_s.port = d; m_s.line = d & 15; break;
    case 0xff: audioTo(m_cpu.cyc); m_s.dac = d; break;
    }
}

// ---- tapes ----
// every half wave is a stretch of ones or zeros on the serial line; then find the bytes in it
void SorcererCore::decode(const TapeWave& t, int slow, std::vector<Got>& o) const
{
    o.clear();
    const double U = TapeWave::UNIT, limit = U * (slow ? 312e-6 : 625e-6), none = U * (slow ? 700e-6 : 1400e-6), bit = U / (slow ? 300 : 1200);
    double at = 0, from = -1; int line = 1, v = 0, n = 0; double next = 0;
    for (uint32_t l : t.len) {
        int b = l < limit || l > none;
        double end = at + l;
        if (from < 0 && line && !b) { from = at; next = at + bit / 2; n = 0; v = 0; }
        line = b;
        while (from >= 0 && next < end) {
            if (n == 0) { if (b) { from = -1; break; } }
            else if (n <= 8) v |= b << (n - 1);
            else { if (b) o.push_back({ uint32_t(next / U * UNITS), uint8_t(v) }); from = -1; break; }
            n++; next += bit;
        }
        at = end;
    }
}

// the tape runs while its motor is on, and waits when nobody fetches what came
void SorcererCore::tape(uint64_t now)
{
    double d = double(now - m_s.last) / CLOCK; m_s.last = now;
    if (m_s.port & 0x80 || !(m_s.port & 0x30)) { m_s.have = 0; return; }
    const auto& b = m_bytes[m_s.port & 0x40 ? 0 : 1];
    const TapeWave& t = m_tape[h.deck];
    if (t.empty() || b.empty() || d > 0.01) return;
    while (m_s.seen < b.size() && b[m_s.seen].end < uint32_t(m_s.at)) m_s.seen++;
    if (m_s.seen >= b.size()) return;
    h.running = 0;
    if (m_s.have) return;
    m_s.at += d * UNITS;
    if (b[m_s.seen].end <= uint32_t(m_s.at)) { m_s.byte = b[m_s.seen].byte; m_s.have = 1; m_s.seen++; h.head[h.deck].at = m_s.seen; }
}
int SorcererCore::mediaActivity()
{
    const auto& b = m_bytes[m_bytes[0].size() >= m_bytes[1].size() ? 0 : 1];
    int pc = b.empty() ? 0 : std::min(100, int(m_s.at * 100 / (b.back().end + 1)));
    return (h.running < 25 ? 1 : 0) | (h.writing < 25 ? 2 : 0) | pc << 8;
}

// what the tape in the recorder holds
void SorcererCore::look()
{
    decode(m_tape[h.deck], 0, m_bytes[0]); decode(m_tape[h.deck], 1, m_bytes[1]);
    m_s.at = 0; m_s.seen = 0; m_script.clear(); m_needsBasic = false;
    const int k = m_bytes[0].size() >= m_bytes[1].size() ? 0 : 1; const auto& b = m_bytes[k];
    // zeros, 01, then name (5), 55, kind, length, address, where it starts
    for (size_t i = 20; i + 18 < b.size(); i++) {
        if (b[i].byte != 1 || b[i - 1].byte || b[i - 10].byte || b[i - 20].byte) continue;
        int kind = b[i + 7].byte, at = b[i + 10].byte | b[i + 11].byte << 8;
        m_needsBasic = at == 0x1d5 || kind == 0xc2;
        break;
    }
    const std::string speed = k ? "SE T=1\r" : "";
    m_script = m_needsBasic ? (k ? "\x03" "BYE\r\x02\x06SE T=1\rPP\r\x02\x06" : "\x03") + std::string("CLOAD\r\x01\x02\x0cRUN\r") : (m_pac.empty() ? "\x02\x1e" : "\x03" "BYE\r\x02\x06") + speed + "LOG\r\x01";
}

bool SorcererCore::mediaInsert(int drive, const std::string& path, std::string& error)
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
        if (d.size() > 0x2000 || d.size() % 0x400) { error = "Not a Sorcerer ROM PAC"; return false; }
        m_pac = d; reset(); return true;
    }
    if (!TapeWave::isWav(d)) { error = "Not a Sorcerer tape (.wav)"; return false; }
    if (!m_tape[0].fromWav(d, error)) return false;
    h.deck = 0; look();
    if (m_bytes[0].size() < 30 && m_bytes[1].size() < 30) { m_tape[0].clear(); error = "No Sorcerer program found on this tape"; return false; }
    if (m_needsBasic) {
        if (m_basic.empty()) { error = "This program is in BASIC: add the Standard BASIC ROM PAC (basicpac.zip) as well"; return false; }
        m_pac = m_basic; look();
    }
    if (drive == 0 && !m_quiet) start();
    return true;
}
bool SorcererCore::mediaSave(int drive, const std::string& path) { return HomeCore::mediaSave(drive, path); }
void SorcererCore::mediaEject(int drive) { if (drive == 3) { m_pac.clear(); reset(); } else { HomeCore::mediaEject(drive); if (drive == 0) { m_bytes[0].clear(); m_bytes[1].clear(); } } }

void SorcererCore::start()
{
    look(); reset();
    if (!m_tape[h.deck].empty()) type(m_script, 20);
}

bool SorcererCore::ready()
{
    const std::string s(reinterpret_cast<const char*>(&m_s.ram[0xf080]), 64 * 30);
    return s.find("READY") != std::string::npos;
}

bool SorcererCore::press(char c, uint8_t* rows)
{
    for (int s = 0; s < 2; s++) for (int r = 0; r < 12; r++) if (const char* p = c > 1 ? strchr(ROWS[s][r], c) : nullptr) {
        rows[r] |= uint8_t(1 << (p - ROWS[s][r])); if (s) rows[0] |= 16;
        return true;
    }
    return false;
}

// ---- time ----
void SorcererCore::audioTo(uint64_t t)
{
    for (; h.audioAt < t; h.audioAt++) mix(m_s.dac * 50.f, CLOCK / 44100);
}

void SorcererCore::frame()
{
    for (int l = 0; l < 261; l++) {
        m_s.y = l;
        if (l < 240) {
            uint32_t* p = &m_frame[size_t(l + 8) * W + 16];
            const uint8_t* c = &m_s.ram[0xf080 + (l >> 3) * 64];
            for (int x = 0; x < 64; x++) {
                uint8_t g = c[x] < 128 ? m_font[c[x] * 8 + (l & 7)] : m_s.ram[0xfc00 + (c[x] & 127) * 8 + (l & 7)];
                for (int i = 0; i < 8; i++) *p++ = g & 0x80 >> i ? 0xffffffff : 0xff000000;
            }
        }
        h.cycles += 806.0 / 6;
        uint64_t t0 = m_cpu.cyc;
        while (double(m_cpu.cyc - t0) < h.cycles) z80_step(&m_cpu);
        h.cycles -= double(m_cpu.cyc - t0);
    }
    tape(m_cpu.cyc); audioTo(m_cpu.cyc);
}
