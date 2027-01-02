// PocketPlug - NEC TK-80: see tk80.h
// SPDX-License-Identifier: BSD-3-Clause
#include "tk80.h"
#include <algorithm>
#include <cstring>

#define ME(c) static_cast<Tk80Core*>(c)

Tk80Core::Tk80Core()
{
    m_cpu.ctx = this;
    m_cpu.rd = [](void* c, uint16_t a, I8080::Access) { return a & 0x8000 ? ME(c)->m_s.ram[a & 0x3ff] : (a & 0x3ff) < 0x300 ? ME(c)->m_rom[a & 0x3ff] : uint8_t(0xff); };
    m_cpu.wr = [](void* c, uint16_t a, uint8_t d, I8080::Access) { if (a & 0x8000) ME(c)->m_s.ram[a & 0x3ff] = d; };
    m_cpu.in = [](void* c, uint8_t p) {
        if ((p & 3) == 1) return uint8_t(0);
        if (p & 3) return ME(c)->m_s.portC;
        uint8_t v = 0xff;
        for (int i = 0; i < 3; i++) if (!(ME(c)->m_s.portC >> (4 + i) & 1)) v &= uint8_t(~(ME(c)->m_keys >> i * 8));
        return v;
    };
    m_cpu.out = [](void* c, uint8_t p, uint8_t d) {
        uint8_t& o = ME(c)->m_s.portC;
        if ((p & 3) == 2) o = d;
        else if ((p & 3) == 3) { if (d & 0x80) o = 0; else { const uint8_t b = uint8_t(1 << (d >> 1 & 7)); o = d & 1 ? o | b : o & ~b; } }
    };
}

bool Tk80Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) for (int i = 0; i < 3; i++)
        if (r.name == std::string("tk80-") + char('1' + i) + ".bin" && r.data.size() == 0x100) { std::copy(r.data.begin(), r.data.end(), m_rom + i * 0x100); got |= 1 << i; }
    if (got != 7) { error = "Missing tk80-1.bin, tk80-2.bin and tk80-3.bin (from tk80.zip)"; return false; }
    reset();
    return true;
}

void Tk80Core::reset() { m_cpu.reset(); m_s.portC = 0; }
void Tk80Core::setInputs(uint32_t pressed) { if ((pressed & ~m_keys) >> 24 & 1) reset(); m_keys = pressed; }

void Tk80Core::runFrame()
{
    for (m_s.over += 2048000 / 60; m_s.over > 0;) m_s.over -= m_cpu.step();
    for (int i = 0; i < 64; i++) m_out[i] = m_s.portC & 0x80 && m_s.ram[0x3f8 + (i >> 3)] >> (i & 7) & 1 ? 255 : 0;
    m_audioDue += 735;
}

size_t Tk80Core::readAudio(int16_t* out, size_t maxSamples)
{
    const size_t n = std::min<size_t>(maxSamples, m_audioDue);
    std::fill_n(out, n, int16_t(0)); m_audioDue -= uint32_t(n);
    return n;
}

bool Tk80Core::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'T', 'K', '8', '0' });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(&m_s, sizeof(m_s)); put(&m_cpu.r, sizeof(m_cpu.r));
    return true;
}
bool Tk80Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_s) + sizeof(m_cpu.r) || std::memcmp(in.data(), "TK80", 4)) return false;
    std::memcpy(&m_s, &in[4], sizeof(m_s)); std::memcpy(&m_cpu.r, &in[4 + sizeof(m_s)], sizeof(m_cpu.r));
    return true;
}
