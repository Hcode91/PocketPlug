// PocketPlug - Fairchild Channel F. See channelf.h.
// SPDX-License-Identifier: GPL-2.0-or-later
#include "channelf.h"
#include <algorithm>
#include <cmath>
#include <cstring>

static uint32_t crc32of(const std::vector<uint8_t>& d)
{
    uint32_t c = ~0u;
    for (uint8_t b : d) { c ^= b; for (int i = 0; i < 8; i++) c = c >> 1 ^ (c & 1 ? 0xedb88320u : 0); }
    return ~c;
}

ChannelFCore::ChannelFCore()
{
    m_frame.assign(size_t(W) * H, 0xff000000u);
    m_cpu.ctx = this;
    m_cpu.memRd = [](void* c, uint16_t a) { return static_cast<ChannelFCore*>(c)->rd(a); };
    m_cpu.memWr = [](void* c, uint16_t a, uint8_t d) { static_cast<ChannelFCore*>(c)->wr(a, d); };
    m_cpu.portRd = [](void* c, uint8_t p) { return static_cast<ChannelFCore*>(c)->in(p); };
    m_cpu.portWr = [](void* c, uint8_t p, uint8_t d) { static_cast<ChannelFCore*>(c)->out(p, d); };
}

bool ChannelFCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    m_bios.assign(0x800, 0xff);
    bool low = false, high = false;
    m_cart.clear();
    for (auto& r : roms) {
        if (r.name == "sl31253.rom" && r.data.size() == 0x400) { std::copy(r.data.begin(), r.data.end(), m_bios.begin()); low = true; }
        else if (r.name == "sl90025.rom" && r.data.size() == 0x400) { if (!low) { std::copy(r.data.begin(), r.data.end(), m_bios.begin()); low = true; } }
        else if (r.name == "sl31254.rom" && r.data.size() == 0x400) { std::copy(r.data.begin(), r.data.end(), m_bios.begin() + 0x400); high = true; }
        else if (!r.data.empty()) m_cart = r.data;
    }
    if (!low || !high) { error = "Missing sl31253.rom and sl31254.rom (from the channelf zip)"; return false; }
    if (m_cart.size() > 0x40000) { error = "That's too large for a Channel F cartridge"; return false; }
    m_kind = PLAIN;
    switch (m_cart.empty() ? 0 : crc32of(m_cart)) {
    case 0x4d42b296: case 0x0a948b61: m_kind = MAZE; break;
    case 0x9238d6ce: case 0x3a386e79: case 0x87752425: m_kind = HANGMAN; break;
    case 0x04fb6dce: m_kind = SCHACH; break;
    case 0xa1ecbd58: m_kind = MULTI; break;
    case 0xad4ebe3f: m_kind = MULTI_OLD; break;
    default:
        // home-made ones: the large ones change banks, those of more than 2 KB may have the 2 KB of memory (a write to a ROM does no harm)
        if (m_cart.size() > 0xf800) { m_kind = MULTI; if (m_cart.size() % 0x1000) m_cart.resize((m_cart.size() + 0xfff) & ~size_t(0xfff), 0xff); }
        else if (m_cart.size() <= 0x2000) m_kind = SCHACH;
    }
    reset();
    return true;
}

void ChannelFCore::reset()
{
    m_s = State();
    m_cpu.reset();
    m_map[0] = 0;
    mirror();
}

uint8_t ChannelFCore::rd(uint16_t a) const
{
    if (a < 0x800) return m_bios[a];
    if (m_kind >= SCHACH && a >= 0x2800 && a < 0x3000) return m_s.ram[a - 0x2800];
    size_t o = a - 0x800u;
    if (m_kind >= MULTI) {
        if (o >= 0x2000) return 0xff;
        o += size_t(m_s.bank & 0x1f) * 0x2000;
        if (m_kind == MULTI && m_s.bank & 0x20) o += 0x1000;
    }
    return o < m_cart.size() ? m_cart[o] : 0xff;
}

void ChannelFCore::wr(uint16_t a, uint8_t d)
{
    if (m_kind >= SCHACH && a >= 0x2800 && a < 0x3000) { m_s.ram[a - 0x2800] = d; m_map[a] = d; }
    else if (m_kind >= MULTI && a >= 0x3000 && a < 0x4000) m_s.bank = d & 0x3f;
}

// the 1024 bits on Maze and Hangman, behind two ports
uint8_t ChannelFCore::ram2102_r(int n)
{
    if (n) return m_s.cl[1];
    if (m_s.write) return m_s.cl[0];
    m_s.addr = m_s.addrLatch;
    return uint8_t((m_s.cl[0] & 0x7f) | (m_s.ram[m_s.addr] & 1) << 7);
}
void ChannelFCore::ram2102_w(int n, uint8_t d)
{
    m_s.cl[n] = d;
    if (n == 0) {
        m_s.write = d & 1;
        m_s.addrLatch = uint16_t((m_s.addrLatch & 0x3f3) | (d >> 2 & 1) << 2 | (d >> 1 & 1) << 3);
        m_s.addr = m_s.addrLatch;
        if (m_s.write) m_s.ram[m_s.addr] = d >> 3 & 1;
    } else
        m_s.addrLatch = uint16_t((m_s.addrLatch & 0x0c) | (d & 1) | (d >> 4 & 1) << 1 | (d >> 1 & 7) << 4 | (d >> 5 & 7) << 7);
}

uint8_t ChannelFCore::in(uint8_t p)
{
    const uint8_t one = uint8_t(m_in), two = uint8_t(m_in >> 8), right = m_swap ? two : one, left = m_swap ? one : two;
    const bool sticks = !(m_s.latch[0] & 0x40);
    switch (p) {
    case 0: return uint8_t(~(0xf0 | (m_in >> 16 & 15)) | m_s.latch[0]);
    case 1: return uint8_t(~(right | (sticks ? 0 : 0xc0)) | m_s.latch[1]);
    case 4: return uint8_t(~(sticks ? left : 0xff) | m_s.latch[2]);
    case 5: return m_s.latch[3];
    }
    if (m_kind == MAZE && (p == 0x24 || p == 0x25)) return ram2102_r(p & 1);
    if (m_kind == HANGMAN && (p == 0x20 || p == 0x21)) return ram2102_r(p & 1);
    return 0xff;
}

void ChannelFCore::out(uint8_t p, uint8_t d)
{
    switch (p) {
    case 0: m_s.latch[0] = d; if (d & 0x20) m_s.video[m_s.row * 128 + m_s.col] = m_s.val; return;
    case 1: m_s.latch[1] = d; m_s.val = uint8_t(~d >> 6 & 3); return;
    case 4: m_s.latch[2] = d; m_s.col = ~d & 0x7f; return;
    case 5: {
        m_s.latch[3] = d; m_s.row = ~d & 0x3f;
        uint8_t mode = d >> 6;
        if (mode != m_s.mode) { audioTo(m_ran); m_s.mode = mode; m_s.env = mode ? 1 : 0; m_s.forced = mode ? 88 : 0; }
        return;
    }
    }
    if (m_kind == MAZE && (p == 0x24 || p == 0x25)) ram2102_w(p & 1, d);
    if (m_kind == HANGMAN && (p == 0x20 || p == 0x21)) ram2102_w(p & 1, d);
}

// the tones come from the picture's counters, and fade within some 9 ms; each sounds for 2 ms at least
void ChannelFCore::audioTo(int cycles)
{
    static const uint32_t masks[4] = { 0, 0x10000, 0x20000, 0x140000 };
    static const double decay = std::exp(-0.693 / 9e-3 / 44100);
    const double per = clock() / 44100;
    while (m_s.due + per <= cycles) {
        m_s.due += per;
        const uint32_t m = masks[m_s.mode];
        bool on = m_s.mode && (m_s.forced > 0 || (m_s.count & m) == m);
        if (m_audio.size() < 44100) m_audio.push_back(int16_t(on ? m_s.env * 14000 : 0));
        m_s.count += uint32_t(65536.0 * 2000 / 44100);
        m_s.env *= decay;
        if (m_s.forced > 0) m_s.forced--;
    }
}

void ChannelFCore::runFrame()
{
    // RESET starts the program in the console again, which asks the cartridge to begin
    uint8_t held = m_in >> 20 & 1;
    if (held && !m_s.held) { m_cpu.reset(); std::memset(m_s.latch, 0, sizeof m_s.latch); m_s.mode = 0; }
    m_s.held = held;
    const int total = int(clock() / refreshRate());
    for (m_ran = m_s.over; m_ran < total;) m_ran += m_cpu.run(64);
    m_s.over = m_ran - total;
    audioTo(total); m_s.due -= total;
    m_ran = 0;

    static const uint32_t pens[16] = {
        0xff101010, 0xfffdfdfd, 0xfffdfdfd, 0xfffdfdfd, 0xffced0ff, 0xff4b3ff3, 0xffff3153, 0xff02cc5d,
        0xffe0e0e0, 0xff4b3ff3, 0xffff3153, 0xff02cc5d, 0xff91ffa6, 0xff4b3ff3, 0xffff3153, 0xff02cc5d };
    for (int y = 0; y < H / 4; y++) {
        const uint8_t* v = &m_s.video[(y + 4) * 128];
        const uint32_t* pal = &pens[((v[126] & 2) | (v[125] >> 1 & 1)) << 2];
        uint32_t* o = &m_frame[size_t(y) * 4 * W];
        for (int x = 0; x < W / 2; x++) o[x * 2] = o[x * 2 + 1] = pal[v[x + 4] & 3];
        for (int i = 1; i < 4; i++) std::copy(o, o + W, o + i * W);
    }
    mirror();
}

void ChannelFCore::mirror()
{
    F8::State s; m_cpu.saveTo(s);
    std::memcpy(m_reg, s.r, 64);
    if (m_kind >= MULTI || !m_map[0]) for (int a = 0; a < 0x10000; a++) m_map[a] = rd(uint16_t(a));
}

// RetroAchievements' order: the processor's 64 bytes, 2 KB of the picture, the memory from 0 to ffff, Maze's and Hangman's memory
void ChannelFCore::memory(std::vector<MemRegion>& out)
{
    out.push_back({ "registers", m_reg, 64 });
    out.push_back({ "video", m_s.video, 0x800 });
    out.push_back({ "bus", m_map, 0x10000 });
    out.push_back({ "2102", m_s.ram, 0x400 });
}

size_t ChannelFCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

bool ChannelFCore::saveState(std::vector<uint8_t>& out)
{
    F8::State c; std::memset(&c, 0, sizeof c); m_cpu.saveTo(c);
    out.assign({ 'C', 'H', 'F', '1' });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(&c, sizeof c); put(&m_s, sizeof m_s);
    return true;
}

bool ChannelFCore::loadState(const std::vector<uint8_t>& in)
{
    F8::State c;
    if (in.size() != 4 + sizeof c + sizeof m_s || std::memcmp(in.data(), "CHF1", 4)) return false;
    std::memcpy(&c, &in[4], sizeof c); std::memcpy(&m_s, &in[4 + sizeof c], sizeof m_s);
    m_cpu.loadFrom(c);
    m_audio.clear();
    for (int a = 0; a < 0x10000; a++) m_map[a] = rd(uint16_t(a));
    mirror();
    return true;
}
