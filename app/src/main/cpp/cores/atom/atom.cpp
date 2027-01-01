// PocketPlug - Acorn Atom. See atom.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "atom.h"
#include <chrono>
#include <cstdio>
#include <zlib.h>

namespace {
constexpr double CLOCK = 1000000.0;
constexpr uint32_t LOW = 4167, HIGH = 2083;                     // half waves of 1200 and 2400 Hz
constexpr int BASIC = 0xc2b2;                                   // the start address that BASIC programs are saved with
int keyFor(char c)
{
    static const char* const plain[10] = { " 3-GQ ", " 2,FPZ", " 1;EOY", " 0:DNX", "  9CMW", "^ 8BLV", "]\r7AKU", "\\ 6@JT", "[ 5/IS", "  4.HR" };
    static const char* const shift[10] = { " #=   ", " \"<   ", " !+   ", "  *   ", "  )   ", "  (   ", "  '   ", "  &   ", "  %?  ", "  $>  " };
    if (c == ' ') return 9 * 8;
    for (int l = 0; l < 10; l++) for (int b = 0; b < 6; b++) { if (plain[l][b] == c) return l * 8 + b; if (shift[l][b] == c) return 256 + l * 8 + b; }
    return -1;
}
}

AtomCore::AtomCore() : m_vdg(this), m_frame(MC6847::WIDTH * MC6847::HEIGHT, 0xff000000)
{
    m_cpu.setBus(this, [](void* c, uint16_t a) { return static_cast<AtomCore*>(c)->read(a); }, [](void* c, uint16_t a, uint8_t d) { static_cast<AtomCore*>(c)->write(a, d); });
    m_ppi.outA = [this](uint8_t d) {
        m_s.pa = d;
        m_vdg.changeMode(MC6847::MODE_AG, d >> 4 & 1); m_vdg.changeMode(MC6847::MODE_GM0, d >> 5 & 1);
        m_vdg.changeMode(MC6847::MODE_GM1, d >> 6 & 1); m_vdg.changeMode(MC6847::MODE_GM2, d >> 7 & 1);
    };
    m_ppi.inB = [this] { int l = m_s.pa & 15; return uint8_t(~((l < 10 ? line(l) & 0x3f : 0) | (line(10) & 0xc0))); };
    m_ppi.inC = [this] {
        uint8_t v = uint8_t((int64_t(double(m_s.now) * 2403.846 * 2 / CLOCK) & 1 ? 0x10 : 0) | (line(11) & 0x40 ? 0 : 0x40) | (m_s.fs ? 0x80 : 0));
        const TapeWave& t = m_tape[m_s.deck]; TapeHead& h = m_s.head[m_s.deck];
        // the tape moves while the kernel's own routines for it look at it; games that wait for the picture read this port too
        if (m_cpu.pc >= 0xfb00 && m_cpu.pc < 0xfe00) {
            int64_t d = m_s.now - m_s.tapeRead; m_s.tapeRead = m_s.now;
            if (!t.empty() && d > 0 && d < 6000) { h.move(t, uint32_t(d * 10)); m_s.running = 0; }
        }
        return uint8_t(v | (h.level(t) ? 0x20 : 0));
    };
    m_ppi.outC = [this](uint8_t d) { portC(d); };
    m_via.inA = [] { return uint8_t(0xff); }; m_via.inB = [] { return uint8_t(0xff); };
    m_via.outA = m_via.outB = [](uint8_t) {};
    m_via.ca2Out = m_via.cb2Out = [](int) {};
    m_via.irqOut = [this](bool on) { m_cpu.setIrq(on); };
}

bool AtomCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    std::vector<uint8_t> a, f;
    for (auto& r : roms) {
        if (r.name == "abasic.ic20" && r.data.size() == 0x2000) a = r.data;
        if (r.name == "afloat.ic21" && r.data.size() == 0x1000) f = r.data;
    }
    if (a.empty()) { error = "Missing abasic.ic20 (from the atom zip)"; return false; }
    if (f.empty()) { error = "Missing afloat.ic21 (from the atom zip)"; return false; }
    m_rom.assign(0x4000, 0xff);
    std::copy(a.begin(), a.begin() + 0x1000, m_rom.begin()); std::copy(a.begin() + 0x1000, a.end(), m_rom.begin() + 0x3000); std::copy(f.begin(), f.end(), m_rom.begin() + 0x1000);
    reset();
    return true;
}

void AtomCore::reset()
{
    uint8_t keys[12]; std::memcpy(keys, m_s.keys, 12);
    TapeHead h[2] = { m_s.head[0], m_s.head[1] };
    m_s = State(); std::memcpy(m_s.keys, keys, 12); m_s.head[0] = h[0]; m_s.head[1] = h[1];
    m_s.running = m_s.writing = 1000; m_s.nextHsync = 228;
    for (int i = 0; i < 4; i++) m_s.ram[8 + i] = uint8_t(0x5b * (i + 3));       // where the random numbers start from
    m_vdg.reset(); m_ppi.reset(); m_via.reset(); m_cpu.setIrq(false); m_cpu.reset();
}

void AtomCore::keyEvent(int code, bool down)
{
    if (code == 96) { if (down) { m_ppi.reset(); m_via.reset(); m_cpu.reset(); } return; }
    if (code < 0 || code >= 96) return;
    uint8_t b = uint8_t(1 << (code & 7));
    if (down) m_s.keys[code >> 3] |= b; else m_s.keys[code >> 3] &= uint8_t(~b);
}

// ---- memory and ports ----
uint8_t AtomCore::read(uint16_t a)
{
    if (a < 0xa000) return m_s.ram[a];
    if (a >= 0xc000) return m_rom[a - 0xc000];
    if (a >= 0xb000 && a < 0xb400) return m_ppi.read(a & 3);
    if (a >= 0xb800 && a < 0xbc00) return m_via.read(a & 15);
    return 0xff;
}
void AtomCore::write(uint16_t a, uint8_t d)
{
    if (a < 0xa000) m_s.ram[a] = d;
    else if (a >= 0xb000 && a < 0xb400) m_ppi.write(a & 3, d);
    else if (a >= 0xb800 && a < 0xbc00) m_via.write(a & 15, d);
}
uint8_t AtomCore::vdgInput(uint16_t address)
{
    if (address == 0xffff) return 0xff;
    uint8_t d = m_s.ram[0x8000 + (address & 0x1fff) % 0x1800];
    m_vdg.changeMode(MC6847::MODE_AS, d >> 6 & 1); m_vdg.changeMode(MC6847::MODE_INTEXT, d >> 6 & 1); m_vdg.changeMode(MC6847::MODE_INV, d >> 7);
    return d;
}

void AtomCore::portC(uint8_t d)
{
    if ((d ^ m_s.pc) & 4) audioTo(m_s.now);
    if ((d ^ m_s.pc) & 3 && m_cpu.pc >= 0xfb00 && m_cpu.pc < 0xfe00) {      // the kernel is recording
        int64_t gap = m_s.now - m_s.tone; m_s.tone = m_s.now;
        if (gap > 1500000) {                                                // the tone that has been going on for a while
            m_tape[1].silence(TapeWave::UNIT / 2);
            for (int i = 0; i < std::min<int64_t>(gap, 4000000) / 1000 * 48 / 10; i++) m_tape[1].add(HIGH);
            m_s.tapeWritten = m_s.now;
        }
        m_s.writing = 0;
    }
    m_s.pc = d;
    m_vdg.changeMode(MC6847::MODE_CSS, d >> 3 & 1);
}

// the tone that's recorded: bit 0 lets it through, bit 1 mixes 2400 Hz in
void AtomCore::tapeOut(int64_t t, int level)
{
    if (level == m_s.level) return;
    m_s.level = uint8_t(level);
    int64_t d = t - m_s.tapeWritten;
    m_s.tapeWritten = t;
    if (t - m_s.tone > 1500000 || !m_s.tone) return;
    m_tape[1].add(uint32_t(std::min<int64_t>(d, 100000) * 10)); m_tape[1].dirty = true;
}

// ---- tapes ----
// 300 baud: a 0 is four waves of 1200 Hz, a 1 eight of 2400
void AtomCore::bits(int byte)
{
    TapeWave& t = m_tape[0];
    auto bit = [&](int b) { for (int i = 0; i < (b ? 16 : 8); i++) t.add(b ? HIGH : LOW); };
    bit(0); for (int i = 0; i < 8; i++) bit(byte >> i & 1); bit(1);
}

// what the first program on the tape is called and how it starts, from the blocks' headings: 0 *RUN, 1 LOAD and RUN,
// 2 *LOAD. A list of contents (it goes straight to the screen) in front of a single program is passed over.
void AtomCore::firstName(const std::vector<uint8_t>& b)
{
    std::memset(m_s.name, 0, sizeof(m_s.name)); m_s.basic = 1;
    std::vector<std::pair<std::string, int>> files;
    for (size_t i = 0; i + 24 < b.size(); i++) {
        if (b[i] != '*' || b[i + 1] != '*' || b[i + 2] != '*' || b[i + 3] != '*') continue;
        size_t p = i + 4; std::string name;
        while (p < b.size() && b[p] != '\r' && name.size() < 14) name += char(b[p++]);
        if (p + 10 >= b.size() || b[p] != '\r' || b[p + 2] || b[p + 3]) continue;      // flag, number (2), length, start (2), load (2)
        int go = b[p + 5] << 8 | b[p + 6], at = b[p + 7] << 8 | b[p + 8];
        files.push_back({ name, go == BASIC || (go == at && b[p + 9] == '\r') ? 1 : at == 0x8000 && go == 0x8000 ? 2 : 0 });
        i = p;
    }
    if (files.empty()) return;
    const auto& f = files.size() == 2 && files[0].second == 2 ? files[1] : files[0];
    snprintf(m_s.name, sizeof(m_s.name), "%s", f.first.c_str()); m_s.basic = f.second;
}

void AtomCore::fromTap(const std::vector<uint8_t>& d)
{
    TapeWave& t = m_tape[0];
    t.clear(); t.add(1000);
    for (int i = 0; i < 4 * 2400 * 2; i++) t.add(HIGH);
    for (size_t i = 0; i < d.size(); i++) {
        // a file starts with its four stars: the reader wants a tone before them
        if (i && i + 3 < d.size() && !std::memcmp(&d[i], "****", 4)) for (int k = 0; k < 2400 * 2; k++) t.add(HIGH);
        bits(d[i]);
    }
    t.silence(TapeWave::UNIT);
    firstName(d);
}

// UEF: a gzipped list of chunks
bool AtomCore::fromUef(std::vector<uint8_t> d, std::string& error)
{
    if (d.size() > 2 && d[0] == 0x1f && d[1] == 0x8b) {
        std::vector<uint8_t> o(1 << 22);
        z_stream z {}; z.next_in = d.data(); z.avail_in = uInt(d.size()); z.next_out = o.data(); z.avail_out = uInt(o.size());
        if (inflateInit2(&z, 31) != Z_OK) return false;
        int r = inflate(&z, Z_FINISH); size_t n = z.total_out; inflateEnd(&z);
        if (r != Z_STREAM_END && n == 0) { error = "This UEF file is damaged"; return false; }
        o.resize(n); d.swap(o);
    }
    if (d.size() < 12 || std::memcmp(d.data(), "UEF File!", 9)) { error = "Not a UEF tape"; return false; }
    TapeWave& t = m_tape[0];
    t.clear(); t.add(1000);
    std::vector<uint8_t> bytes;
    int waves = 4; double base = 1200;                          // waves of 1200 Hz in a bit
    auto half = [&](bool high) { t.add(uint32_t(double(TapeWave::UNIT) / base / (high ? 4 : 2))); };
    auto bit = [&](int b) { for (int i = 0; i < waves * (b ? 4 : 2); i++) half(b); };
    auto f32 = [&](size_t p) { float f; std::memcpy(&f, &d[p], 4); return double(f); };
    for (size_t p = 12; p + 6 <= d.size();) {
        int id = d[p] | d[p + 1] << 8; size_t n = size_t(d[p + 2] | d[p + 3] << 8 | d[p + 4] << 16) | size_t(d[p + 5]) << 24, q = p + 6;
        if (n > d.size() - q) n = d.size() - q;
        auto w = [&](size_t i) { return i + 1 < n ? d[q + i] | d[q + i + 1] << 8 : 0; };
        auto tone = [&](int c) { for (int i = 0; i < c * 2; i++) half(true); };
        switch (id) {
        case 0x100: for (size_t i = 0; i < n; i++) { bit(0); for (int k = 0; k < 8; k++) bit(d[q + i] >> k & 1); bit(1); bytes.push_back(d[q + i]); } break;
        case 0x104: {                                           // bits, parity, stop bits said beforehand
            int nb = n > 0 ? d[q] : 8, par = n > 1 ? d[q + 1] : 'N', stop = n > 2 ? int8_t(d[q + 2]) : 1;
            for (size_t i = 3; i < n; i++) {
                int v = d[q + i], ones = 0; bit(0);
                for (int k = 0; k < nb; k++) { bit(v >> k & 1); ones += v >> k & 1; }
                if (par == 'E') bit(ones & 1); else if (par == 'O') bit(~ones & 1);
                for (int k = 0; k < std::abs(stop); k++) bit(1);
                if (stop < 0) { half(true); half(true); }
                bytes.push_back(uint8_t(v));
            }
            break;
        }
        case 0x102: for (size_t i = 1; i < n; i++) for (int k = 0; k < 8 && (i - 1) * 8 + size_t(k) < (n * 8 - 8 - (n ? d[q] : 0)); k++) bit(d[q + i] >> k & 1); break;
        case 0x110: tone(w(0)); break;
        case 0x111: tone(w(0)); bit(0); for (int k = 0; k < 8; k++) bit(0xaa >> k & 1); bit(1); tone(w(2)); break;
        case 0x112: t.silence(uint32_t(std::min(6.0, w(0) / (base * 2)) * TapeWave::UNIT)); break;
        case 0x116: if (n >= 4) t.silence(uint32_t(std::clamp(f32(q), 0.0, 6.0) * TapeWave::UNIT)); break;
        case 0x113: if (n >= 4) { double f = f32(q); if (f > 600 && f < 2400) base = f; } break;
        case 0x117: if (w(0) == 300) waves = 4; else if (w(0) == 1200) waves = 1; break;
        case 0x114:                                             // single waves
            if (n > 5) { int c = d[q] | d[q + 1] << 8 | d[q + 2] << 16; for (int i = 0; i < c && size_t(5 + i / 8) < n; i++) { bool h = d[q + 5 + size_t(i / 8)] >> (7 - (i & 7)) & 1; half(h); half(h); } }
            break;
        }
        p = q + n;
    }
    t.silence(TapeWave::UNIT);
    if (t.len.size() < 200) { t.clear(); error = "Nothing recorded on this tape"; return false; }
    firstName(bytes);
    return true;
}

// the bytes on a recording, to find the first name
void AtomCore::bytesOfWave()
{
    const auto& l = m_tape[0].len;
    std::vector<uint8_t> out; double t = 0, bit = TapeWave::UNIT / 300.0; std::vector<double> at { 0 };
    for (uint32_t x : l) at.push_back(t += x);
    size_t i = 0;
    auto low = [&](size_t k) { return k + 1 < at.size() && at[k + 1] - at[k] > 3100 && at[k + 1] - at[k] < 6000; };
    while (i + 90 < l.size() && out.size() < 4000) {
        if (!(low(i) && low(i + 1) && low(i + 2))) { i++; continue; }
        double from = at[i]; int v = 0; size_t j = i;
        for (int b = 1; b <= 9; b++) {
            double a = from + bit * b, e = a + bit; int lows = 0, all = 0;
            while (j < l.size() && at[j] < a + bit * 0.15) j++;
            for (size_t k = j; k < l.size() && at[k + 1] < e; k++) { all++; if (low(k)) lows++; }
            if (b < 9 && lows * 2 < all) v |= 1 << (b - 1);
        }
        out.push_back(uint8_t(v));
        while (j < l.size() && at[j] < from + bit * 9.6) j++;
        i = j;
    }
    firstName(out);
}

bool AtomCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 1) {
        m_tape[1].clear(); m_s.head[1].rewind();
        if (path.empty()) return true;
        auto d = TapeWave::file(path);
        return d.empty() || m_tape[1].fromWav(d, error);
    }
    if (drive != 0 && drive != 2) { error = "No such drive"; return false; }
    auto d = TapeWave::file(path);
    std::string e = path.size() > 4 ? path.substr(path.size() - 4) : ""; for (char& c : e) c = char(std::tolower(c));
    if (d.size() < 24) { error = "The file couldn't be read"; return false; }
    m_atm.clear();
    if (e == ".atm") {
        size_t n = size_t(d[0x14] | d[0x15] << 8);
        if (d.size() < 0x16 + std::min<size_t>(n, 1) || n > 0xa000) { error = "Not an Atom program (.atm)"; return false; }
        m_tape[0].clear(); m_atm = d;
    } else if (TapeWave::isWav(d)) { if (!m_tape[0].fromWav(d, error)) return false; bytesOfWave(); }
    else if (e == ".uef") { if (!fromUef(d, error)) return false; }
    else fromTap(d);
    m_s.head[0].rewind(); m_s.deck = 0;
    if (drive == 0 && !m_quiet) start();
    return true;
}
bool AtomCore::mediaSave(int drive, const std::string& path) { return drive == 1 && m_tape[1].dirty && m_s.writing > 100 && m_tape[1].toWav(path); }
void AtomCore::mediaEject(int drive) { m_tape[drive == 1].clear(); m_s.head[drive == 1].rewind(); if (!drive) m_atm.clear(); }
int AtomCore::mediaActivity() { return (m_s.running < 25 ? 1 : 0) | (m_s.writing < 25 ? 2 : 0) | m_s.head[m_s.deck].percent(m_tape[m_s.deck]) << 8; }

void AtomCore::setOption(int id, int value)
{
    if (id == 1) start();
    else if (id == 2) m_s.deck = uint8_t(value & 1);
    else if (id == 3) m_s.head[m_s.deck].rewind();
    else if (id == 4) m_fast = value != 0;
    else if (id == 5) m_mono = value != 0;
    else if (id == 6) m_quiet = value != 0;
}

void AtomCore::start()
{
    char name[16]; std::memcpy(name, m_s.name, sizeof(name)); int basic = m_s.basic;
    reset();
    std::memcpy(m_s.name, name, sizeof(name)); m_s.basic = basic;
    m_s.head[0].rewind();
    m_s.typeWait = 60;
    if (!m_atm.empty()) { m_s.typeWhat = 4; return; }
    if (m_tape[0].empty()) return;
    // the kernel says PLAY TAPE and waits for a key
    snprintf(m_s.command, sizeof(m_s.command), basic == 1 ? "LOAD\"%s\"\r\1\1 " : basic ? "*LOAD\"%s\"\r\1\1 " : "*RUN\"%s\"\r\1\1 ", name);
    m_s.typeWhat = 1;
}

void AtomCore::typing()
{
    if (!m_s.typeWhat) return;
    std::memset(m_s.typed, 0, sizeof(m_s.typed));
    if (m_s.typeWait > 0) { m_s.typeWait--; return; }
    if (m_s.typeWhat == 4) {                                    // a program file: into memory with it
        size_t at = size_t(m_atm[0x10] | m_atm[0x11] << 8), go = size_t(m_atm[0x12] | m_atm[0x13] << 8), n = std::min(size_t(m_atm[0x14] | m_atm[0x15] << 8), m_atm.size() - 0x16);
        for (size_t i = 0; i < n && at + i < sizeof(m_s.ram); i++) m_s.ram[at + i] = m_atm[0x16 + i];
        size_t end = at + n;
        if (go == size_t(BASIC) || go < 0x20) {                 // BASIC: where its text starts and ends
            m_s.ram[0x12] = uint8_t(at >> 8); m_s.ram[0x0d] = uint8_t(end); m_s.ram[0x0e] = uint8_t(end >> 8);
            snprintf(m_s.command, sizeof(m_s.command), "RUN\r");
        } else snprintf(m_s.command, sizeof(m_s.command), "LINK#%04X\r", unsigned(go));
        m_s.typeWhat = 3; m_s.typeAt = 0; return;
    }
    if (m_s.typeWhat == 2) {                                    // wait for the tape to have been read
        if (m_s.head[0].at < 200 || m_s.running < 40) return;
        if (++m_s.tapeIdle < 20) return;
        if (m_s.basic != 1) { m_s.typeWhat = 0; return; }
        m_s.typeWhat = 3; m_s.typeAt = 0; snprintf(m_s.command, sizeof(m_s.command), "RUN\r");
    }
    int step = m_s.typeAt / 8, phase = m_s.typeAt % 8;
    m_s.typeAt++;
    if (!m_s.command[step]) { m_s.typeWhat = m_s.typeWhat == 1 ? 2 : 0; return; }
    char ch = m_s.command[step];
    int k = keyFor(ch >= 'a' && ch <= 'z' ? char(ch - 32) : ch);
    if (k >= 0 && phase < 5) { if (k & 256) m_s.typed[10] |= 0x80; if (phase > 0) m_s.typed[(k & 255) >> 3] |= uint8_t(1 << (k & 7)); }
}

// ---- time ----
void AtomCore::audioTo(int64_t t)
{
    const double per = CLOCK / 44100.0;
    double n = double(t - m_s.audioAt);
    m_s.audioAt = t;
    while (n > 0) {
        double k = std::min(n, per - m_s.audioAcc);
        m_s.audioAcc += k; m_s.high += m_s.pc & 4 ? k : 0; n -= k;
        if (m_s.audioAcc >= per - 1e-9) {
            float v = float(m_s.high / per) * 14000.f, o = v - m_hpIn + 0.995f * m_hpOut;
            m_hpIn = v; m_hpOut = o;
            if (m_audio.size() < 44100) m_audio.push_back(int16_t(o));
            m_s.audioAcc = m_s.high = 0;
        }
    }
}

void AtomCore::frame()
{
    typing();
    if (m_s.running < 1000) m_s.running++;
    if (m_s.writing < 1000) m_s.writing++;
    for (int64_t stop = m_s.now + 20000; m_s.now < stop;) {
        int c = m_cpu.step();
        m_s.now += c;
        m_via.tick(c);
        int tone = int(int64_t(double(m_s.now) * 2403.846 * 2 / CLOCK) & 1);
        tapeOut(m_s.now, m_s.pc & 1 && !(m_s.pc & 2 && !tone) ? 0 : 1);
        const int64_t t = vdgNow();
        for (;;) {
            const int64_t h = m_s.nextHsync, f = m_vdg.fsyncDue();
            if (f >= 0 && f <= t && f < h) { m_vdg.fireFsync(); continue; }
            if (h <= t) { m_vdg.hsyncOn(h); m_s.nextHsync = h + 228; continue; }
            break;
        }
        if (m_vdg.frameReady()) {
            m_vdg.render(m_frame.data());
            if (m_mono) for (uint32_t& p : m_frame) { uint32_t y = ((p >> 16 & 255) * 77 + (p >> 8 & 255) * 150 + (p & 255) * 29) >> 8; p = 0xff000000u | y * 0x10101u; }
            break;
        }
    }
    audioTo(m_s.now);
}

void AtomCore::runFrame()
{
    frame();
    if (!m_fast) return;
    auto t0 = std::chrono::steady_clock::now();
    size_t keep = m_audio.size();
    while ((m_s.running < 3 || m_s.writing < 3) && std::chrono::steady_clock::now() - t0 < std::chrono::milliseconds(11)) frame();
    m_audio.resize(std::min(keep, m_audio.size()));
}

size_t AtomCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

// ---- save states (the tapes themselves aren't in them) ----
namespace { struct Cpu { uint16_t pc; uint8_t a, x, y, s, p, irq, nmi, skip; }; }
bool AtomCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'A', 'T', 'O', '1' });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    Cpu c { m_cpu.pc, m_cpu.a, m_cpu.x, m_cpu.y, m_cpu.s, m_cpu.p, m_cpu.m_irqLine, m_cpu.m_nmiPending, m_cpu.m_irqSkip };
    put(&c, sizeof(c)); put(&m_vdg.s, sizeof(m_vdg.s)); put(&m_ppi.s, sizeof(m_ppi.s)); put(&m_via.s, sizeof(m_via.s)); put(&m_s, sizeof(m_s));
    return true;
}
bool AtomCore::loadState(const std::vector<uint8_t>& in)
{
    Cpu c;
    if (in.size() != 4 + sizeof(c) + sizeof(m_vdg.s) + sizeof(m_ppi.s) + sizeof(m_via.s) + sizeof(m_s) || std::memcmp(in.data(), "ATO1", 4)) return false;
    size_t p = 4;
    auto get = [&](void* q, size_t n) { std::memcpy(q, &in[p], n); p += n; };
    uint8_t keys[12]; std::memcpy(keys, m_s.keys, 12);
    get(&c, sizeof(c)); get(&m_vdg.s, sizeof(m_vdg.s)); get(&m_ppi.s, sizeof(m_ppi.s)); get(&m_via.s, sizeof(m_via.s)); get(&m_s, sizeof(m_s));
    m_cpu.pc = c.pc; m_cpu.a = c.a; m_cpu.x = c.x; m_cpu.y = c.y; m_cpu.s = c.s; m_cpu.p = c.p; m_cpu.m_irqLine = c.irq; m_cpu.m_nmiPending = c.nmi; m_cpu.m_irqSkip = c.skip;
    std::memcpy(m_s.keys, keys, 12);
    m_audio.clear();
    return true;
}
