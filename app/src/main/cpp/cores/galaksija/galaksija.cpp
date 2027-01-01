// PocketPlug - Galaksija. See galaksija.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "galaksija.h"

namespace {
uint8_t busR(void* c, uint16_t a) { return static_cast<GalaksijaCore*>(c)->read(a); }
void busW(void* c, uint16_t a, uint8_t d) { static_cast<GalaksijaCore*>(c)->write(a, d); }
uint8_t ioR(z80*, uint8_t) { return 0xff; }
void ioW(z80*, uint8_t, uint8_t) {}
const char* const KEYS[2] = { "\x01" "ABCDEFGHIJKLMNOPQRSTUVWXYZ\x01\x01\x01\x01 0123456789;:,=./\r", "\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01\x01_!\"#$%&'()+*<->?" };
}

GalaksijaCore::GalaksijaCore() : HomeCore("GAL1"), m_frame(W * H, 0xff000000) { m_hold = 5; m_mods[6] = 0x20; }
void GalaksijaCore::loaded() { m_cpu.read_byte = busR; m_cpu.write_byte = busW; m_cpu.port_in = ioR; m_cpu.port_out = ioW; m_cpu.userdata = this; }

bool GalaksijaCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        if (r.name == "rom_a_v29.dd8" && r.data.size() == 0x1000) { std::copy(r.data.begin(), r.data.end(), m_rom); got |= 1; }
        if (r.name == "rom_b_v5.dd9" && r.data.size() == 0x1000) { std::copy(r.data.begin(), r.data.end(), m_rom + 0x1000); got |= 2; }
        if (r.name == "chr_mipro.dd3" && r.data.size() == 0x800) { std::copy(r.data.begin(), r.data.end(), m_font[0]); got |= 4; }
        if (r.name == "chr_eling.dd3" && r.data.size() == 0x800) { std::copy(r.data.begin(), r.data.end(), m_font[1]); got |= 8; }
    }
    static const char* const names[3] = { "rom_a_v29.dd8", "rom_b_v5.dd9", "chr_mipro.dd3" };
    for (int i = 0; i < 3; i++) if (!(got >> i & 1)) { error = std::string("Missing ") + names[i] + " (from galaxy.zip)"; return false; }
    if (!(got & 8)) std::copy_n(m_font[0], 0x800, m_font[1]);
    reset();
    return true;
}

void GalaksijaCore::reset() { fresh(); m_s = State(); z80_init(&m_cpu); loaded(); }

uint8_t GalaksijaCore::read(uint16_t a)
{
    if (a < 0x2000) return m_rom[a];
    if (a >= 0x2800) return m_s.ram[a - 0x2800];
    int k = a & 0x3f;
    if (!k) return tapeLevel(m_cpu.cyc, CLOCK, 24) ? 0xff : 0xfe;
    uint8_t v = row(k >> 3);
    if (k >> 3 == 3) v |= uint8_t((m_in & 4 ? 8 : 0) | (m_in & 8 ? 16 : 0) | (m_in & 1 ? 32 : 0) | (m_in & 2 ? 64 : 0) | (m_in & 16 ? 128 : 0));
    return v >> (k & 7) & 1 ? 0xfe : 0xff;
}
void GalaksijaCore::write(uint16_t a, uint8_t d)
{
    if (a >= 0x2800) { m_s.ram[a - 0x2800] = d; return; }
    if (a < 0x2000 || (a & 0x3f) < 0x38) return;
    if ((d ^ m_s.latch) & 0x44) {
        audioTo(m_cpu.cyc);
        auto lv = [](uint8_t l) { return l >> 6 & 1 ? (l >> 2 & 1 ? 1 : 0) : 1; };      // below the middle only with bit 6 alone; programs make their sound here, the ROM its tapes
        if (lv(d) != lv(m_s.latch) && m_cpu.pc < 0x2000) tapeOut(!lv(d), m_cpu.cyc, CLOCK);
    }
    m_s.latch = d;
}

// ---- tapes ----
bool GalaksijaCore::fromGtp(const std::vector<uint8_t>& d)
{
    TapeWave& t = m_tape[0]; t.clear();
    const uint32_t ms = TapeWave::UNIT / 1000;
    const uint32_t P = uint32_t(0.68 * ms), ONE = uint32_t(1.02 * ms), ZERO = uint32_t(2.72 * ms), GAP = uint32_t(5.1 * ms);
    auto byte = [&](uint8_t v) {
        t.silence(GAP);
        for (int i = 0; i < 8; i++, v >>= 1) { t.add(P); if (v & 1) { t.add(ONE); t.add(P); t.add(ONE); } else t.add(ZERO); }
    };
    bool any = false;
    t.add(1);                                   // (level 0 is the pulse, 1 the rest)
    for (size_t p = 0; p + 5 <= d.size();) {
        int kind = d[p]; size_t n = size_t(d[p + 1] | d[p + 2] << 8); p += 5;
        if (p + n > d.size()) break;
        if (kind < 2) {
            if (!any && (n < 8 || d[p] != 0xa5)) return false;
            any = true;
            t.add(uint32_t(300 * ms));
            for (int i = 0; i < 100; i++) byte(0);
            for (size_t i = 0; i < n; i++) byte(d[p + i]);
            byte(0);                            // the ROM reads one more, which many files leave out
        } else if (kind != 0x10) return false;
        p += n;
    }
    return any;
}

bool GalaksijaCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 1) {
        m_tape[1].clear(); h.head[1].rewind();
        if (path.empty()) return true;
        auto d = TapeWave::file(path);
        return d.empty() || m_tape[1].fromWav(d, error);
    }
    if (drive != 0 && drive != 2) { error = "No such drive"; return false; }
    auto d = TapeWave::file(path);
    if (d.empty()) { error = "The file couldn't be read"; return false; }
    m_picture.clear();
    if (TapeWave::isWav(d)) { if (!m_tape[0].fromWav(d, error)) return false; }
    else if (d.size() == 8268 || d.size() == 8244) { m_tape[0].clear(); m_picture = d; }
    else if (!fromGtp(d)) { m_tape[0].clear(); error = "Not a Galaksija tape (.gtp, .wav) or memory picture (.gal)"; return false; }
    h.head[0].rewind(); h.deck = 0;
    if (drive == 0 && !m_quiet) start();
    return true;
}

void GalaksijaCore::start()
{
    reset(); h.head[0].rewind();
    if (!m_picture.empty()) {
        const bool old = m_picture.size() == 8268; const int step = old ? 4 : 2;
        const uint8_t* p = m_picture.data();
        auto f = [&] { uint8_t v = *p; p += step; return v; };
        auto pair = [&](uint8_t& hi, uint8_t& lo) { lo = p[0]; hi = p[1]; p += step; };
        auto word = [&](uint16_t& w) { w = uint16_t(p[0] | p[1] << 8); p += step; };
        uint8_t fl; pair(m_cpu.a, fl);
        m_cpu.sf = fl >> 7; m_cpu.zf = fl >> 6 & 1; m_cpu.yf = fl >> 5 & 1; m_cpu.hf = fl >> 4 & 1; m_cpu.xf = fl >> 3 & 1; m_cpu.pf = fl >> 2 & 1; m_cpu.nf = fl >> 1 & 1; m_cpu.cf = fl & 1;
        pair(m_cpu.b, m_cpu.c); pair(m_cpu.d, m_cpu.e); pair(m_cpu.h, m_cpu.l); word(m_cpu.ix); word(m_cpu.iy); word(m_cpu.pc); word(m_cpu.sp);
        pair(m_cpu.a_, m_cpu.f_); pair(m_cpu.b_, m_cpu.c_); pair(m_cpu.d_, m_cpu.e_); pair(m_cpu.h_, m_cpu.l_);
        if (old) { m_cpu.iff1 = f() & 1; m_cpu.iff2 = f() & 1; m_cpu.halted = f() & 1; m_cpu.interrupt_mode = f() & 3; m_cpu.i = f(); m_cpu.r = uint8_t(p[0] & 127); m_cpu.r |= p[4] & 128; }
        else { m_cpu.iff1 = p[0] & 1; m_cpu.iff2 = 0; m_cpu.interrupt_mode = p[0] >> 1 & 3; m_cpu.i = p[1]; m_cpu.r = p[2]; }
        std::copy_n(m_picture.begin() + (old ? 0x84c : 0x834), 0x1800, m_s.ram);
        return;
    }
    if (!m_tape[0].empty()) type("OLD\r\x01RUN\r", 50);
}

bool GalaksijaCore::press(char c, uint8_t* rows)
{
    if (c >= 'a' && c <= 'z') c = char(c - 32);
    for (int s = 0; s < 2; s++) if (const char* p = c > 1 ? strchr(KEYS[s], c) : nullptr) {
        int k = int(p - KEYS[s]);
        rows[k >> 3] |= uint8_t(1 << (k & 7)); if (s) rows[6] |= 0x20;
        return true;
    }
    return false;
}

// ---- time ----
void GalaksijaCore::audioTo(uint64_t t)
{
    float v = float((m_s.latch >> 6 & 1) + (m_s.latch >> 2 & 1)) * 6000.f;
    for (; h.audioAt < t; h.audioAt++) mix(v, CLOCK / 44100);
}

// eight points, from the address the processor puts out while it refreshes its memory
void GalaksijaCore::column()
{
    int x = int(m_s.count % 48), y = int(m_s.count / 48) - 2;
    m_s.count++;
    if (y < 0 || y >= H) return;
    m_s.drawn = 1;
    uint16_t at = uint16_t((m_cpu.i << 8 | m_cpu.r) | (~m_s.latch & 0x80));
    uint8_t g = 0xff;
    if (!(m_s.latch & 2)) {
        if (!m_s.first && !(m_cpu.r & 31)) {
            m_s.first = 1;
            if (!m_s.base && (m_s.latch >> 2 & 15) < 13) m_s.base = uint8_t(x + 1);
        } else {
            uint8_t c = at >= 0x2800 && at < 0x2a00 && m_english ? m_letters[at - 0x2800] : read(at);
            c &= 0xbf; c = uint8_t(c + ((c & 0x80) >> 1));
            g = m_font[m_other][(c & 127) | (m_s.latch >> 2 & 15) << 7]; m_s.first = 0;
        }
    } else {
        if (!m_s.base && !(m_cpu.r & 31)) { m_s.base = uint8_t(x + 1); }
        int c = x + 1 - m_s.base;
        if (m_s.base && !c) m_s.at = at & 0xffe0;
        if (m_s.base && c >= 0 && c < 32) g = read(uint16_t(m_s.at + c));
        x++;
    }
    int px = (x - (m_s.base ? m_s.base : 11) + 2) * 8;
    if (px < 0 || px >= W) return;
    uint32_t* p = &m_frame[size_t(y * W + px)];
    for (int i = 0; i < 8; i++) p[i] = g >> i & 1 ? 0xff000000 : 0xffffffff;
}

void GalaksijaCore::frame()
{
    if (!m_s.drawn) std::fill(m_frame.begin(), m_frame.end(), 0xff000000);
    m_s.drawn = 0; m_s.drawing = 0;
    if (m_english) { std::copy_n(m_s.ram, 512, m_letters); m_text.apply(m_letters, 32, 16); }
    h.cycles += CLOCK / 50;
    uint64_t t0 = m_cpu.cyc; bool asked = false;
    while (double(m_cpu.cyc - t0) < h.cycles) {
        if (!asked && m_cpu.iff1 && !m_cpu.iff_delay) { z80_gen_int(&m_cpu, 0xff); asked = true; m_s.drawing = 1; m_s.count = 0; m_s.first = 0; m_s.base = 0; m_s.next = m_cpu.cyc + 4; }
        z80_step(&m_cpu);
        while (m_s.drawing && m_s.next <= m_cpu.cyc) { m_s.next += 4; column(); if (m_s.count >= 48 * 210) m_s.drawing = 0; }
    }
    h.cycles -= double(m_cpu.cyc - t0);
    audioTo(m_cpu.cyc);
}
