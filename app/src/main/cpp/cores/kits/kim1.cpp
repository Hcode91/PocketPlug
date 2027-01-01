// PocketPlug - MOS Technology KIM-1: see kim1.h
// SPDX-License-Identifier: BSD-3-Clause
#include "kim1.h"

namespace {
constexpr double CLOCK = 1000000;
uint8_t rT(void* c, uint16_t a) { return static_cast<Kim1Core*>(c)->read(a); }
void wT(void* c, uint16_t a, uint8_t d) { static_cast<Kim1Core*>(c)->write(a, d); }
}

Kim1Core::Kim1Core() : HomeCore("KIM1") { m_cpu.setBus(this, rT, wT); }

bool Kim1Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) if (r.data.size() == 0x400) {
        if (r.name == "6530-002.u2") { std::copy(r.data.begin(), r.data.end(), m_rom + 0x400); got |= 1; }
        if (r.name == "6530-003.u3") { std::copy(r.data.begin(), r.data.end(), m_rom); got |= 2; }
    }
    if (got != 3) { error = std::string("Missing ") + (got & 1 ? "6530-003.u3" : "6530-002.u2") + " (from kim1.zip)"; return false; }
    reset();
    for (auto& r : roms) if (r.name != "6530-002.u2" && r.name != "6530-003.u3") return mediaInsert(0, r.path, error);
    return true;
}

void Kim1Core::reset()
{
    fresh(); m_s = State(); m_s.from = -1;
    for (auto& t : m_s.io) { t.per = 1024; t.timer = 0xff; t.left = 1024; }
    // what its handbook has everyone key in first: where ST, SST and BRK go
    m_s.small[0x7a] = 0; m_s.small[0x7b] = 0x1c; m_s.small[0x7e] = 0; m_s.small[0x7f] = 0x1c;
    m_cpu.reset();
}

void Kim1Core::start()
{
    h.head[0] = {}; reset(); h.deck = 0;
    int at = 0;
    if (!m_paper.empty()) { std::vector<uint8_t> ram(m_s.ram, m_s.ram + sizeof(m_s.ram)); paper(m_paper, &ram, at); std::copy(ram.begin(), ram.end(), m_s.ram); m_s.from = at; m_s.want = 3; }
    else if (!m_quiet && !m_tape[0].empty()) m_s.want = 1;
}

void Kim1Core::setInputs(uint32_t in)
{
    const uint32_t now = in & ~m_in; m_in = in;
    if (now >> 22 & 1) { h.at = h.length; m_cpu.reset(); m_s.io[0] = m_s.io[1] = {}; for (auto& t : m_s.io) { t.per = 1024; t.left = 1024; } m_s.want = 0; }
    if (now >> 21 & 1) m_cpu.pulseNmi();
}

// ---- the 6530s: chip 0 = the keys, digits and tape, 1 = the user's ----
void Kim1Core::tick(Io& t, int n)
{
    t.left -= n;
    while (t.left <= 0) { if (!t.timer) { t.flag = 1; t.per = 1; } t.timer--; t.left += int32_t(t.per); }
}
uint8_t Kim1Core::pins(int chip, bool b)
{
    if (chip) return 0xff;
    const int sel = m_s.io[0].b >> 1 & 15;
    if (!b) {
        uint8_t v = 0xff; const uint32_t k = m_in;
        if (sel == 0) { for (int i = 0; i < 7; i++) if (k >> i & 1) v &= uint8_t(~(0x40 >> i)); }
        else if (sel == 1) { for (int i = 0; i < 7; i++) if (k >> (7 + i) & 1) v &= uint8_t(~(0x40 >> i)); }
        else if (sel == 2) { static const int K[7] = { 20, 19, 18, 17, 16, 15, 14 }; for (int i = 0; i < 7; i++) if (k >> K[i] & 1) v &= uint8_t(~(1 << i)); }
        return v;
    }
    // the tape's two tones: a circuit tells which one it hears
    if (m_s.io[0].b & 0x20 && m_s.io[0].db & 0x20) return 0xff;
    tapeLevel(m_s.now, CLOCK);
    const TapeWave& t = m_tape[h.deck]; const uint32_t i = h.head[h.deck].at;
    if (i > 3 && i < t.len.size()) { uint32_t n = 0; for (uint32_t k = 1; k < 5; k++) n += std::min(t.len[i - k], 4000u); m_s.high = n < 1700 * 4; }
    return m_s.high ? 0x7f : 0xff;
}
uint8_t Kim1Core::ioRead(int chip, int r)
{
    Io& t = m_s.io[chip];
    switch (r & 7) {
    case 0: return uint8_t((t.a & t.da) | (pins(chip, false) & ~t.da));
    case 1: return t.da;
    case 2: return uint8_t((t.b & t.db) | (pins(chip, true) & ~t.db));
    case 3: return t.db;
    case 4: case 6: t.irq = r >> 3 & 1; if (t.per == 1 && t.flag) t.per = 1; t.flag = 0; return t.timer;
    default: return t.flag ? 0x80 : 0;
    }
}
void Kim1Core::ioWrite(int chip, int r, uint8_t d)
{
    Io& t = m_s.io[chip];
    switch (r & 7) {
    case 0: t.a = d; break;
    case 1: t.da = d; break;
    case 2: { const uint8_t was = t.b; t.b = d; if (!chip && d & 0x20 && (was ^ d) & 0x80) tapeOut(d & 0x80 ? 0 : 1, m_s.now, CLOCK); break; }
    case 3: t.db = d; break;
    default: { static const uint32_t P[4] = { 1, 8, 64, 1024 }; t.per = P[r & 3]; t.timer = d; t.left = int32_t(t.per); t.flag = 0; t.irq = r >> 3 & 1; }
    }
}

uint8_t Kim1Core::read(uint16_t a)
{
    a &= 0x1fff;
    if (a < 0x400 || (m_more && a < 0x1400)) return m_s.ram[a];
    if (a >= 0x1800) return m_rom[a - 0x1800];
    if (a >= 0x1780) return m_s.small[a & 0x7f];
    if (a >= 0x1700) return ioRead(a & 0x40 ? 0 : 1, a & 15);
    return 0xff;
}
void Kim1Core::write(uint16_t a, uint8_t d)
{
    a &= 0x1fff;
    if (a < 0x400 || (m_more && a < 0x1400)) m_s.ram[a] = d;
    else if (a >= 0x1780 && a < 0x1800) {
        m_s.small[a & 0x7f] = d;
        if (a == 0x17ee && m_s.want == 2 && m_s.from < 0 && m_cpu.pc >= 0x18c0 && m_cpu.pc < 0x1900) m_s.from = m_s.small[0x6d] | d << 8;      // where the tape's first part goes
    } else if (a >= 0x1700 && a < 0x1780) ioWrite(a & 0x40 ? 0 : 1, a & 15, d);
}

void Kim1Core::frame()
{
    std::fill(std::begin(m_lit), std::end(m_lit), 0u);
    const bool waits = m_cpu.pc >= 0x1f00 || (m_cpu.pc >= 0x1c4f && m_cpu.pc < 0x1c6a) || (m_cpu.pc >= 0x1e88 && m_cpu.pc < 0x1ea0);
    if (waits && h.flash > 20) {
        if (m_s.want == 1) { m_s.small[0x79] = 0; m_s.ram[0xf1] = 0; m_cpu.pc = 0x1873; m_cpu.s = 0xff; m_s.want = 2; h.tapeIdle = 0; }
        else if (m_s.want == 2 && ++h.tapeIdle > 4) {
            // the tape's part is in (or wasn't any good, which the display says): the next one
            const TapeWave& t = m_tape[0]; uint64_t left = 0; for (size_t i = h.head[0].at; i < t.len.size() && left < 3 * TapeWave::UNIT; i++) if (t.len[i] < 4000) left += t.len[i];
            const bool good = !m_s.ram[0xfa] && !m_s.ram[0xfb];
            if (good && left > 2 * TapeWave::UNIT) { m_s.want = 1; h.tapeIdle = 0; } else { m_s.want = 0; if (good && m_s.from >= 0) show(uint16_t(m_s.from)); }
        } else if (m_s.want == 3) { m_s.want = 0; m_s.ram[0xf1] = 0; if (m_s.from >= 0) show(uint16_t(m_s.from)); }
    }
    const uint64_t end = m_s.late + uint64_t(CLOCK / 60); m_s.late = end;
    while (m_s.now < end) {
        const uint16_t pc = m_cpu.pc; const int n = m_cpu.step();
        m_s.now += uint64_t(n); tick(m_s.io[0], n); tick(m_s.io[1], n);
        m_cpu.setIrq(false);
        if (m_in >> 23 & 1 && (pc & 0x1c00) != 0x1c00) m_cpu.pulseNmi();
        const Io& t = m_s.io[0]; const int d = (t.b >> 1 & 15) - 4;
        if (d >= 0 && d < 6) for (int s = 0; s < 7; s++) if (t.a & t.da & 1 << s) m_lit[d * 8 + s] += uint32_t(n);
        for (h.cycles += n; h.cycles >= CLOCK / 44100; h.cycles -= CLOCK / 44100) mix(m_s.io[1].a & m_s.io[1].da & 1 ? 5000.f : 0.f, 1);
    }
    // the digits are lit one after another: what the eye sees of it
    for (int i = 0; i < 48; i++) {
        float& g = m_s.glow[i]; g = g * 0.6f + 0.4f * float(m_lit[i]) / float(CLOCK / 60);
        m_out[i] = uint32_t(std::min(255.f, g < 0.006f ? 0.f : g * 255 * 7));
    }
}

// MOS's paper tapes (;count address data sum), Intel's (:count address type data sum) or just "0200: A9 00 ..."
bool Kim1Core::paper(const std::vector<uint8_t>& d, std::vector<uint8_t>* ram, int& at) const
{
    size_t p = 0; at = -1; int lines = 0;
    while (p < d.size()) {
        size_t e = p; while (e < d.size() && d[e] != '\r' && d[e] != '\n') e++;
        std::string s(d.begin() + long(p), d.begin() + long(e)); p = e + 1;
        auto hex = [&](size_t i, int n) { int v = 0; for (int k = 0; k < n; k++) { if (i + size_t(k) >= s.size() || !isxdigit(uint8_t(s[i + size_t(k)]))) return -1; const char c = char(toupper(s[i + size_t(k)])); v = v << 4 | (c > '9' ? c - 55 : c - 48); } return v; };
        const size_t m = s.find_first_of(";:"); if (m == std::string::npos) { continue; }
        const bool plain = s[m] == ':' && m >= 4;
        int n, a; size_t q;
        if (plain) { a = hex(m - 4, 4); n = 32; q = m + 1; } else { n = hex(m + 1, 2); a = hex(m + 3, 4); q = m + 7; if (s[m] == ':') { if (hex(q, 2)) continue; q += 2; } }
        if (n <= 0 || a < 0) continue;
        for (int i = 0; i < n; i++) {
            while (plain && q < s.size() && s[q] == ' ') q++;
            const int v = hex(q, 2); if (v < 0) break;
            q += 2;
            if (ram) { if (size_t(a + i) < ram->size()) (*ram)[size_t(a + i)] = uint8_t(v); }
        }
        if (at < 0) at = a;
        lines++;
    }
    return lines > 0;
}

bool Kim1Core::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive < 0 || drive > 2) return false;
    TapeWave& t = m_tape[drive == 1];
    if (path.empty()) { t.clear(); h.head[drive == 1].rewind(); return true; }
    const auto d = TapeWave::file(path); int at;
    if (drive != 1) m_paper.clear();
    if (TapeWave::isWav(d)) { if (!t.fromWav(d, error)) return false; }
    else if (d.size() > 9 && !std::memcmp(d.data(), "KIM1", 4)) {
        t.clear(); t.add(TapeWave::UNIT / 10);
        auto tone = [&](bool high) { for (int i = high ? 18 : 12; i--;) t.add(high ? 1361 : 2041); };
        auto byte = [&](int v) { for (int i = 0; i < 8; i++) { tone(true); tone(!(v >> i & 1)); tone(false); } };
        auto two = [&](int v) { byte("0123456789ABCDEF"[v >> 4 & 15]); byte("0123456789ABCDEF"[v & 15]); };
        const size_t n = std::min<size_t>(size_t(d[6] | d[7] << 8), d.size() - 9); int sum = d[4] + d[5];
        for (int i = 0; i < 100; i++) byte(0x16);
        byte(0x2a); two(d[8]); two(d[4]); two(d[5]);
        for (size_t i = 0; i < n; i++) { two(d[9 + i]); sum += d[9 + i]; }
        byte(0x2f); two(sum & 255); two(sum >> 8 & 255); byte(4); byte(4); t.add(TapeWave::UNIT);
    }
    else if (drive != 1 && d.size() < 100000 && paper(d, nullptr, at)) m_paper = d;
    else { error = "The KIM-1 takes tapes (.wav .kim) and paper tapes as text (.ptp .pap .hex)."; return false; }
    h.head[drive == 1].rewind();
    if (drive == 0) start();
    return true;
}
