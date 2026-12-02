// PocketPlug - BOB-85
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Port of MAME's bob85.cpp. See bob85.h.

#include "bob85.h"
#include <algorithm>
#include <cstring>

namespace {
constexpr int CPU_HZ = 2500000;
}

Bob85Core::Bob85Core()
{
    std::memset(m_rom, 0xff, sizeof(m_rom));
    std::memset(m_out, 0, sizeof(m_out));
    std::memset(&m_s, 0, sizeof(m_s));
    m_cpu.ctx = this; m_cpu.rd = rd; m_cpu.wr = wr; m_cpu.in = in; m_cpu.out = out;
    m_cpu.is8085 = true;
}

bool Bob85Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (auto& r : roms) {
        if (r.name == "bob85.rom" && r.data.size() == 0x300) {
            std::memcpy(m_rom, r.data.data(), 0x300);
            reset();
            return true;
        }
    }
    error = "Missing bob85.rom (the 768-byte monitor)";
    return false;
}

void Bob85Core::reset()
{
    m_cpu.reset();
    m_cpu.intMask = 7;
    m_s.prevKey = m_s.countKey = 0;
}

void Bob85Core::setInputs(uint32_t pressed)
{
    if ((pressed & ~m_keys) >> 24 & 1) reset();
    m_keys = pressed;
}

uint8_t Bob85Core::rd(void* c, uint16_t a, I8080::Access)
{
    auto* s = static_cast<Bob85Core*>(c);
    if (a < 0x300) return s->m_rom[a];
    if (a >= 0x600 && a < 0xa00) return s->m_s.ram[a - 0x600];
    return 0xff;
}

void Bob85Core::wr(void* c, uint16_t a, uint8_t d, I8080::Access)
{
    auto* s = static_cast<Bob85Core*>(c);
    if (a >= 0x600 && a < 0xa00) s->m_s.ram[a - 0x600] = d;
}

uint8_t Bob85Core::keyboard()
{
    // MAME's encoding: the lowest held hex key gives 0x80+n, a command key ORs in 0x90-0xE0
    uint8_t v = 0;
    uint32_t hex = m_keys & 0xffff;
    if (hex) {
        // MAME only answers when exactly one key of a row of eight is held
        uint8_t lo = hex & 0xff, hi = hex >> 8;
        auto one = [](uint8_t b) { return b && !(b & (b - 1)); };
        if (one(lo)) v = uint8_t(0x80 + __builtin_ctz(lo));
        if (one(hi)) v = uint8_t(0x88 + __builtin_ctz(hi));
    }
    uint8_t cmd = (m_keys >> 16) & 0x3f;
    if (cmd && !(cmd & (cmd - 1))) v |= uint8_t(0x90 + 0x10 * __builtin_ctz(cmd));
    if (v != m_s.prevKey) { m_s.prevKey = v; m_s.countKey = 0; return v; }
    if (m_s.countKey < 1) { m_s.countKey++; return v; }
    return 0;
}

uint8_t Bob85Core::in(void* c, uint8_t port)
{
    auto* s = static_cast<Bob85Core*>(c);
    if (port == 0x0a) return s->keyboard();
    return 0xff;
}

void Bob85Core::out(void* c, uint8_t port, uint8_t d)
{
    auto* s = static_cast<Bob85Core*>(c);
    if (port >= 0x0a && port <= 0x0f) s->m_s.digits[port - 0x0a] = uint8_t(d << 4 | d >> 4);
}

void Bob85Core::runFrame()
{
    int done = 0;
    while (done < CPU_HZ / 60) done += m_cpu.step();
    for (int d = 0; d < 6; d++)
        for (int b = 0; b < 8; b++) m_out[d * 8 + b] = (m_s.digits[d] >> b & 1) ? 255 : 0;
    m_audioDue += 735;
}

size_t Bob85Core::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min<size_t>(maxSamples, m_audioDue);
    std::memset(out, 0, n * sizeof(int16_t));
    m_audioDue -= uint32_t(n);
    return n;
}

bool Bob85Core::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x35384f42;   // 'BO85'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4); put(&m_s, sizeof(m_s)); put(&m_cpu.r, sizeof(m_cpu.r)); put(&m_cpu.intMask, 1);
    return true;
}

bool Bob85Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_s) + sizeof(m_cpu.r) + 1) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x35384f42) return false;
    std::memcpy(&m_s, in.data() + 4, sizeof(m_s));
    std::memcpy(&m_cpu.r, in.data() + 4 + sizeof(m_s), sizeof(m_cpu.r));
    m_cpu.intMask = in[4 + sizeof(m_s) + sizeof(m_cpu.r)];
    return true;
}
