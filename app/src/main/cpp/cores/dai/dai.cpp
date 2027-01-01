// PocketPlug - DAI Personal Computer. See dai.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "dai.h"
#include <chrono>
#include <cstdio>

namespace {
// a character as line * 8 + bit, plus 256 with SHIFT
int keyFor(char c)
{
    static const char* const plain[8] = { "08\rHPX", "19AIQY", "2:BJRZ", "3;CKS[", "4,DLT^", "5-EMU ", "6.FNV", "7/GOW" };
    static const char* const shift[8] = { " (", "!)", "\"*", "#+", "$<", "%=", "&>", "'?" };
    for (int l = 0; l < 8; l++) for (int b = 0; plain[l][b]; b++) if (plain[l][b] == c) return l * 8 + b;
    for (int l = 0; l < 8; l++) for (int b = 0; shift[l][b]; b++) if (shift[l][b] == c) return 256 + l * 8 + b;
    return -1;
}
}

DaiCore::DaiCore() : m_frame(W * H, 0xff000000) { wire(); }

void DaiCore::wire()
{
    m_cpu.ctx = this;
    m_cpu.rd = [](void* c, uint16_t a, I8080::Access) { return static_cast<DaiCore*>(c)->read(a); };
    m_cpu.wr = [](void* c, uint16_t a, uint8_t d, I8080::Access) { static_cast<DaiCore*>(c)->write(a, d); };
    m_cpu.in = [](void*, uint8_t) { return uint8_t(0xff); };
    m_cpu.out = [](void*, uint8_t, uint8_t) {};
}

bool DaiCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    static const struct { const char* name; size_t at, size; } part[5] = { { "dai.bin", 0, 0x2000 }, { "dai00.bin", 0x2000, 0x1000 }, { "dai01.bin", 0x3000, 0x1000 }, { "dai02.bin", 0x4000, 0x1000 }, { "dai03.bin", 0x5000, 0x1000 } };
    int got = 0;
    for (auto& r : roms) {
        for (int i = 0; i < 5; i++) if (r.name == part[i].name && r.data.size() == part[i].size) { std::copy(r.data.begin(), r.data.end(), m_rom + part[i].at); got |= 1 << i; }
        if (r.name == "nch.bin" && r.data.size() == 0x1000) { std::copy(r.data.begin(), r.data.end(), m_font); got |= 32; }
    }
    for (int i = 0; i < 5; i++) if (!(got >> i & 1)) { error = std::string("Missing ") + part[i].name + " (from dai.zip)"; return false; }
    if (!(got & 32)) { error = "Missing nch.bin (from dai.zip)"; return false; }
    reset();
    return true;
}

void DaiCore::reset()
{
    uint8_t keys[8]; std::memcpy(keys, m_s.keys, 8);
    TapeHead h[2] = { m_s.head[0], m_s.head[1] };
    m_s = State(); std::memcpy(m_s.keys, keys, 8); m_s.head[0] = h[0]; m_s.head[1] = h[1];
    m_s.running = m_s.writing = 1000; m_s.shadow = 1; m_s.lfsr = 1; m_s.port6 = 0x30;
    for (auto& p : m_s.pit) { p.reload = 0; p.left = 0x10000; p.out = 1; p.mode = 3; }
    m_tms.reset(); m_ppi.reset();
    m_cpu.r = I8080::Regs(); m_cpu.reset();
}

void DaiCore::keyEvent(int code, bool down)
{
    if (code < 0 || code > 63) return;
    uint8_t b = uint8_t(1 << (code & 7));
    if (down) m_s.keys[code >> 3] |= b; else m_s.keys[code >> 3] &= uint8_t(~b);
}

uint8_t DaiCore::read(uint16_t a)
{
    if (a < 0xc000) return m_s.shadow && a < 0x800 ? m_rom[a] : m_s.ram[a];
    if (a < 0xe000) { if (a < 0xc800) m_s.shadow = 0; return m_rom[a - 0xc000]; }
    if (a < 0xf000) return m_rom[0x2000 + (m_s.port6 >> 6) * 0x1000 + (a & 0xfff)];
    switch (a >> 8) {
    case 0xf8: return m_s.stack[a & 0xff];
    case 0xfc: {
        int n = a >> 1 & 3; if (n == 3) return 0xff;
        soundTo(m_s.now);
        auto& p = m_s.pit[n];
        uint16_t v = p.latched ? p.latch : uint16_t(p.left);
        uint8_t d = p.half ? uint8_t(v >> 8) : uint8_t(v);
        if (p.half) p.latched = 0;
        p.half ^= 1;
        return d;
    }
    case 0xfd:
        if (a & 15) return 0xff;
        tapeTo(m_s.now);
        m_s.lfsr = m_s.lfsr << 1 | ((m_s.lfsr >> 16 ^ m_s.lfsr >> 13) & 1);
        return uint8_t(0x08 | (m_s.blank ? 4 : 0) | (m_in & 16 ? 0x10 : 0) | (m_s.lfsr & 1 ? 0x40 : 0) | (m_s.head[m_s.deck].level(m_tape[m_s.deck]) ? 0x80 : 0));
    case 0xfe: return m_ppi.read(a & 3);
    case 0xff:
        switch (a & 15) {
        case 0: return m_tms.rb();
        case 1: {
            uint8_t v = 0;
            for (int i = 0; i < 8; i++) if (m_s.scan >> i & 1) {
                v |= uint8_t(m_s.keys[i] | m_s.typed[i]);
                if (i < 4 && m_in >> i & 1) v |= 0x40;
                if (i == 5 && m_in & 16) v |= 0x20;
            }
            return m_tms.xi(v);
        }
        case 2: { int n = m_tms.pending(); if (n < 0) return 0; m_tms.taken(n); return Tms5501::rst(n); }
        case 3: return m_tms.status();
        }
        return 0xff;
    }
    return 0xff;
}

void DaiCore::write(uint16_t a, uint8_t d)
{
    if (a < 0xc000) { m_s.ram[a] = d; return; }
    if (a < 0xf000) return;
    if (a < 0xf800) { m_tms.sens(); return; }                // the stack has run over
    switch (a >> 8) {
    case 0xf8: m_s.stack[a & 0xff] = d; break;
    case 0xfc: {
        soundTo(m_s.now);
        int n = a >> 1 & 3;
        if (n == 3) {
            if (d >> 6 == 3) break;
            auto& p = m_s.pit[d >> 6];
            if (d >> 4 & 3) { p.mode = d >> 1 & 7; p.flip = d >> 4 & 3; p.half = 0; p.latched = 0; p.out = p.mode & 7 ? 1 : 0; p.left = 0; } else { p.latch = uint16_t(p.left); p.latched = 1; p.half = 0; }
            break;
        }
        auto& p = m_s.pit[n];
        if (p.flip == 3 && !p.half) { p.count = d; p.half = 1; break; }
        if (p.flip == 3) p.reload = uint16_t(p.count | d << 8); else p.reload = p.flip == 2 ? uint16_t(d << 8) : d;
        p.half = 0;
        if (p.left <= 0 || p.mode == 0) { p.left = p.reload ? p.reload : 0x10000; if (p.mode == 0) p.out = 0; }
        break;
    }
    case 0xfd:
        soundTo(m_s.now);
        if ((a & 15) == 4) { m_s.vol[0] = d & 15; m_s.vol[1] = d >> 4; }
        else if ((a & 15) == 5) { m_s.vol[2] = d & 15; m_s.vol[3] = d >> 4; }
        else if ((a & 15) == 6) {
            tapeTo(m_s.now);
            if ((d ^ m_s.port6) & 1) {
                TapeWave& t = m_tape[1];
                double w = double(m_s.now - m_s.tapeWritten) * (TapeWave::UNIT / CLOCK); m_s.tapeWritten = m_s.now; m_s.writing = 0;
                if (w > TapeWave::UNIT / 4) { t.silence(TapeWave::UNIT / 2); if (t.endLevel() == (d & 1)) t.add(1000); } else { t.add(uint32_t(w)); t.dirty = true; }
            }
            m_s.port6 = d;
        }
        break;
    case 0xfe: m_ppi.write(a & 3, d); break;
    case 0xff:
        switch (a & 15) {
        case 4: m_tms.command(d); break;
        case 5: m_tms.rate(d); break;
        case 6: m_tms.raise(0x20); break;                     // nobody is at the other end
        case 7: m_s.scan = d; break;
        case 8: m_tms.mask(d); break;
        case 9: case 10: case 11: case 12: case 13: m_tms.timer((a & 15) - 9, d); break;
        }
        break;
    }
}

// ---- tapes: they run while the motor does ----
void DaiCore::tapeTo(int64_t t)
{
    int64_t d = t - m_s.tapeAt; m_s.tapeAt = t;
    if (m_s.port6 & 0x10 || m_tape[m_s.deck].empty() || d <= 0 || m_s.head[m_s.deck].atEnd(m_tape[m_s.deck])) return;
    m_s.head[m_s.deck].move(m_tape[m_s.deck], uint32_t(double(d) * (TapeWave::UNIT / CLOCK)));
    m_s.running = 0;
}

bool DaiCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 1) {
        m_tape[1].clear(); m_s.head[1].rewind();
        if (path.empty()) return true;
        auto d = TapeWave::file(path);
        return d.empty() || m_tape[1].fromWav(d, error);
    }
    if (drive != 0 && drive != 2) { error = "No such drive"; return false; }
    auto d = TapeWave::file(path);
    if (d.empty()) { error = "The file couldn't be read"; return false; }
    if (!TapeWave::isWav(d)) { error = "A DAI tape is a recording (.wav)"; return false; }
    if (!m_tape[0].fromWav(d, error)) return false;
    m_s.head[0].rewind(); m_s.deck = 0;
    if (drive == 0 && !m_quiet) start();
    return true;
}
bool DaiCore::mediaSave(int drive, const std::string& path) { return drive == 1 && m_tape[1].dirty && m_s.writing > 100 && m_tape[1].toWav(path); }
void DaiCore::mediaEject(int drive) { m_tape[drive == 1].clear(); m_s.head[drive == 1].rewind(); }
int DaiCore::mediaActivity() { return (m_s.running < 25 ? 1 : 0) | (m_s.writing < 25 ? 2 : 0) | m_s.head[m_s.deck].percent(m_tape[m_s.deck]) << 8; }

void DaiCore::setOption(int id, int value)
{
    if (id == 1) start();
    else if (id == 2) m_s.deck = uint8_t(value & 1);
    else if (id == 3) m_s.head[m_s.deck].rewind();
    else if (id == 4) m_fast = value != 0;
    else if (id == 6) m_quiet = value != 0;
}

void DaiCore::start()
{
    reset();
    m_s.head[0].rewind();
    if (m_tape[0].empty()) return;
    snprintf(m_s.command, sizeof(m_s.command), "\rLOAD\r");
    m_s.typeWhat = 1; m_s.typeWait = 100;
}

// RETURN past the title, LOAD, and RUN when the motor has stopped
void DaiCore::typing()
{
    if (!m_s.typeWhat) return;
    std::memset(m_s.typed, 0, sizeof(m_s.typed));
    if (m_s.typeWhat == 2) {
        if (m_s.head[0].at < 200 || m_s.running < 10) { m_s.idle = 0; return; }
        if (++m_s.idle < 40) return;
        m_s.typeWhat = 3; m_s.typeAt = 0; snprintf(m_s.command, sizeof(m_s.command), "RUN\r");
    }
    if (m_s.typeWait > 0) { m_s.typeWait--; return; }
    int step = m_s.typeAt / 10, phase = m_s.typeAt % 10;
    m_s.typeAt++;
    if (!m_s.command[step]) { m_s.typeWhat = m_s.typeWhat == 1 ? 2 : 0; return; }
    int k = keyFor(m_s.command[step]);
    if (k >= 0 && phase < 5) { if (k & 256) m_s.typed[7] |= 0x40; m_s.typed[(k & 255) >> 3] |= uint8_t(1 << (k & 7)); }
    if (phase == 9 && m_s.command[step] == '\r') m_s.typeWait = 40;
}

// ---- sound: three counters of the 8253 as square waves, and noise ----
void DaiCore::soundTo(int64_t t)
{
    const double per = CLOCK / 44100.0;
    while (m_s.soundAt < t) {
        int step = int(std::min<int64_t>(t - m_s.soundAt, 16));
        m_s.soundAt += step;
        int v[3];
        for (int i = 0; i < 3; i++) {
            auto& p = m_s.pit[i];
            int full = p.reload ? p.reload : 0x10000;
            if (p.mode == 0) { if (p.left > 0 && (p.left -= step) <= 0) p.out = 1; }
            else if ((p.left -= (p.mode & 3) == 3 ? step * 2 : step) <= 0) {
                // (a whole number of turns of the shortest waves isn't heard)
                int turns = -p.left / full + 1; p.left += turns * full;
                if ((p.mode & 3) == 3) p.out ^= turns & 1;
            }
            v[i] = (full < 40 ? 0 : p.out ? 1 : -1) * 500 * m_s.vol[i];
        }
        m_s.lfsr = m_s.lfsr << 1 | ((m_s.lfsr >> 16 ^ m_s.lfsr >> 13) & 1);
        int n = m_s.vol[3] > 7 ? (m_s.lfsr & 1 ? 500 : -500) * (m_s.vol[3] - 7) : 0;
        m_s.sumL += double(v[0] + v[1] + n) * step; m_s.sumR += double(v[1] + v[2] + n) * step; m_s.n += step;
        if ((m_s.pos += step) < per) continue;
        m_s.pos -= per;
        float s[2] = { float(m_s.sumL / m_s.n), float(m_s.sumR / m_s.n) };
        m_s.sumL = m_s.sumR = 0; m_s.n = 0;
        for (int c = 0; c < 2; c++) {
            float o = s[c] - m_hp[c] + 0.995f * m_hp[c + 2]; m_hp[c] = s[c]; m_hp[c + 2] = o;
            if (m_audio.size() < 88200) m_audio.push_back(int16_t(std::clamp(o, -32000.f, 32000.f)));
        }
    }
}

// ---- the picture: from BFFF down, each line of it begins with what it is ----
void DaiCore::draw()
{
    static const uint32_t rgb[16] = { 0xff000000, 0xff00008b, 0xffb10095, 0xffff0000, 0xff752e50, 0xff00b238, 0xff986200, 0xffae7a00,
                                      0xff898989, 0xffa16fff, 0xffffa500, 0xffff99ff, 0xff9ef4ff, 0xffb3ffbb, 0xffffff28, 0xffffffff };
    uint16_t at = 0xbfff;
    auto next = [&] { uint8_t v = at < 0xc000 ? m_s.ram[at] : 0; at--; return v; };
    for (int y = 0; y < H;) {
        uint8_t mode = next(), colour = next();
        int high = (mode & 15) + 1, res = mode >> 4 & 3, kind = mode >> 6; bool each = colour & 0x40;
        if (colour & 0x80) m_s.pal[colour >> 4 & 3] = colour & 15;
        static const int cells[4] = { 11, 22, 44, 66 }; static const int wide[4] = { 12, 6, 3, 2 };
        int n = cells[res], w = wide[res];
        uint8_t a = 0, b = 0, row[66];
        bool english = m_english && (kind & 1) && each;
        if (english) { for (int i = 0; i < n; i++) { uint16_t q = uint16_t(at - 2 * i); row[i] = q < 0xc000 ? m_s.ram[q] : 0; } m_text.apply(row, n, 1); }
        for (int i = 0; i < n; i++) {
            if (each || !i) { a = next(); b = next(); }
            if (english) a = row[i];
            for (int j = 0; j < high && y + j < H; j++) {
                uint32_t* p = &m_frame[size_t((y + j) * W + i * 8 * w)];
                uint8_t g = kind & 1 ? m_font[a * 16 + j] : a;
                for (int k = 0; k < 8; k++) {
                    int s = kind & 1 ? k : 7 - k, c;
                    if (kind < 2) c = m_s.pal[kind ? (b >> s & 1) << 1 | (g >> s & 1) : (g >> s & 1) << 1 | (b >> s & 1)];
                    else c = g >> s & 1 ? b >> 4 : b & 15;
                    std::fill_n(p, w, rgb[c]); p += w;
                }
            }
        }
        if (res < 2 && (!each || kind & 1)) at = uint16_t(at - 2);
        y += high;
    }
}

// ---- time ----
void DaiCore::frame()
{
    typing();
    if (m_s.running < 1000) m_s.running++;
    if (m_s.writing < 1000) m_s.writing++;
    for (int l = 0; l < LINES; l++) {
        int b = l >= H - 1;
        if (b != m_s.blank) { m_s.blank = uint8_t(b); m_tms.xi7(b); }
        m_s.cycles += int(CLOCK / 50 / LINES + 0.5);
        while (m_s.cycles > 0) {
            int n = m_tms.line() ? m_tms.pending() : -1;
            m_cpu.r.irq = n >= 0; if (n >= 0) m_cpu.r.irqVector = Tms5501::rst(n);
            int c = m_cpu.step();
            if (n >= 0 && !m_cpu.r.irq) m_tms.taken(n);
            m_s.cycles -= c; m_s.now += c; m_tms.tick(c);
        }
        tapeTo(m_s.now);
    }
    soundTo(m_s.now);
}

void DaiCore::runFrame()
{
    frame();
    if (m_fast) {
        auto t0 = std::chrono::steady_clock::now();
        size_t keep = m_audio.size();
        while ((m_s.running < 3 || m_s.writing < 3) && std::chrono::steady_clock::now() - t0 < std::chrono::milliseconds(12)) frame();
        m_audio.resize(std::min(keep, m_audio.size()));
    }
    draw();
}

size_t DaiCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples & ~size_t(1), m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

// ---- save states (the tapes themselves aren't in them) ----
bool DaiCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'D', 'A', 'I', '1' });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(&m_cpu.r, sizeof(m_cpu.r)); put(&m_tms.s, sizeof(m_tms.s)); put(&m_ppi.s, sizeof(m_ppi.s)); put(&m_s, sizeof(m_s));
    return true;
}
bool DaiCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_cpu.r) + sizeof(m_tms.s) + sizeof(m_ppi.s) + sizeof(m_s) || std::memcmp(in.data(), "DAI1", 4)) return false;
    size_t p = 4;
    auto get = [&](void* q, size_t n) { std::memcpy(q, &in[p], n); p += n; };
    uint8_t keys[8]; std::memcpy(keys, m_s.keys, 8);
    get(&m_cpu.r, sizeof(m_cpu.r)); get(&m_tms.s, sizeof(m_tms.s)); get(&m_ppi.s, sizeof(m_ppi.s)); get(&m_s, sizeof(m_s));
    std::memcpy(m_s.keys, keys, 8);
    m_audio.clear();
    return true;
}
