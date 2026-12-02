// PocketPlug - Hitachi Basic Master Jr.
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Port of MAME's bmjr.cpp. See bmjr.h.

#include "bmjr.h"
#include <algorithm>
#include <cstring>

namespace {
constexpr int CPU_HZ = 754560;
constexpr int RATE = 44100;
// MAME's BRG_3BIT: bit 0 blue, bit 1 red, bit 2 green
uint32_t pen(int c) { return 0xff000000u | ((c & 2) ? 0xff0000u : 0) | ((c & 4) ? 0xff00u : 0) | ((c & 1) ? 0xffu : 0); }
}

BmjrCore::BmjrCore() : m_cpu(this)
{
    m_cpu.setPlain6800(true);
    m_cpu.autoAckIrq1 = true;
    std::memset(m_basic, 0xff, sizeof(m_basic)); std::memset(m_mon, 0xff, sizeof(m_mon));
    std::memset(m_prt, 0xff, sizeof(m_prt)); std::memset(m_font, 0, sizeof(m_font));
    std::memset(m_keys, 0, sizeof(m_keys));
    std::memset(m_fb, 0, sizeof(m_fb));
    std::memset(&m_s, 0, sizeof(m_s));
}

bool BmjrCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        if (r.name == "bas.rom" && r.data.size() == 0x3000) { std::memcpy(m_basic, r.data.data(), 0x3000); got |= 1; }
        if (r.name == "mon.rom" && r.data.size() == 0x1000) { std::memcpy(m_mon, r.data.data(), 0x1000); got |= 2; }
        if (r.name == "prt.rom" && r.data.size() == 0x800) { std::memcpy(m_prt, r.data.data(), 0x800); got |= 4; }
        if (r.name == "font.rom" && r.data.size() == 0x800) { std::memcpy(m_font, r.data.data(), 0x800); got |= 8; }
    }
    if (got != 15) { error = "Missing bas.rom, mon.rom, prt.rom or font.rom"; return false; }
    reset();
    return true;
}

void BmjrCore::reset()
{
    m_s.bankMode = 0; m_s.keySelect = 0; m_s.tapeSwitch = 0;
    m_s.tileLatch = 7; m_s.screenReverse = 0; m_s.screenMode = 0;
    m_cpu.setNmi(false); m_cpu.setIrq1(false);
    m_cpu.reset();
}

void BmjrCore::keyEvent(int code, bool down)
{
    if (code >= 0 && code < 64) {
        uint8_t b = uint8_t(1 << (code & 3));
        if (down) m_keys[code >> 2] |= b; else m_keys[code >> 2] &= ~b;
    } else if (code >= 64 && code < 68) {
        uint8_t b = uint8_t(0x10 << (code - 64));
        if (down) m_mods |= b; else m_mods &= ~b;
    } else if (code == 80) {
        if (down && !m_break && m_s.nmiEnable) m_cpu.setNmi(true);
        m_break = down;
    }
}

uint8_t BmjrCore::extRead(uint16_t a)
{
    if (a >= 0xb000 && a < 0xe000 && !(m_s.bankMode & 1)) return m_basic[a - 0xb000];
    if (a >= 0xf000 && !(m_s.bankMode & 4)) return m_mon[a - 0xf000];
    if (a >= 0xe000 && a < 0xf000) {
        if (!(m_s.bankMode & 2)) {
            if (a < 0xe800) return m_prt[a - 0xe000];
            if (a == 0xe890) return m_s.tileLatch;
            if (a == 0xe892) return m_s.colorMode;
            if (a < 0xee00) return 0xff;     // the rest of the view is unmapped
        }
        switch (a) {
        case 0xee00: m_s.tapeSwitch = 0; return 0x01;
        case 0xee20: m_s.tapeSwitch = 1; return 0x01;
        case 0xee80: return 0x00;                         // tape in: silent
        case 0xeec0: return uint8_t((~m_keys[m_s.keySelect & 0xf] & 0x0f) | (~m_mods & 0xf0));
        case 0xef00: return 0xff;
        case 0xef80: return m_break ? 0x80 : 0x00;
        case 0xefd0: return m_s.bankMode;
        default: break;
        }
        if (a == 0xee40 || a == 0xefe0) return 0xff;
    }
    return m_s.ram[a];
}

void BmjrCore::extWrite(uint16_t a, uint8_t d)
{
    if (a >= 0x100 && a < 0x400) { m_s.ram[a] = d; m_s.colorRam[a - 0x100] = m_s.tileLatch; return; }
    if (a >= 0xe000 && a < 0xf000) {
        if (!(m_s.bankMode & 2)) {
            if (a == 0xe890) { m_s.tileLatch = d; return; }
            if (a == 0xe892) { m_s.colorMode = d; return; }
            if (a < 0xee00) return;
        }
        switch (a) {
        case 0xee40: m_s.screenReverse = d >> 7; return;
        case 0xee80: if (!m_s.tapeSwitch) m_s.dac = (d >> 1) & 0x1f; return;
        case 0xeec0:
            m_s.keySelect = d & 0xf;
            m_s.nmiEnable = d >> 7;
            if (!m_s.nmiEnable) m_cpu.setNmi(false);
            return;
        case 0xefd0: m_s.bankMode = d; return;
        case 0xefe0: m_s.screenMode = d; return;
        case 0xee00: case 0xee20: case 0xef00: case 0xef80: return;
        default: break;
        }
    }
    m_s.ram[a] = d;
}

void BmjrCore::render()
{
    const int fgShift = m_s.screenReverse ? 4 : 0, bgShift = m_s.screenReverse ? 0 : 4;
    const uint16_t bank = uint16_t(0x900 + ((m_s.screenMode & 0xf) << 9));
    for (int y = 0; y < 192; y++)
        for (int cx = 0; cx < 32; cx++) {
            int cell = cx + (y >> 3) * 32;
            uint8_t tile = m_s.ram[0x100 + cell];
            uint8_t g = (m_s.screenMode & 0x80) ? m_s.ram[uint16_t(bank + cx + y * 32)] : m_font[tile * 8 + (y & 7)];
            uint8_t attr = (m_s.colorMode & 1) ? m_s.colorRam[cell] : 0x07;
            uint32_t fg = pen((attr >> fgShift) & 7), bg = pen((attr >> bgShift) & 7);
            uint32_t* d = &m_fb[y * 256 + cx * 8];
            for (int i = 0; i < 8; i++) d[i] = (g >> (7 - i) & 1) ? fg : bg;
        }
}

void BmjrCore::runFrame()
{
    // vblank IRQ (MAME: irq0_line_hold) at the start of the frame, then the
    // frame in audio-sample slices so the DAC writes land in time
    m_cpu.setIrq1(true);
    const int samples = RATE / 60;
    for (int i = 0; i < samples; i++) {
        double want = double(CPU_HZ) / RATE + m_carry;
        int n = int(want); m_carry = want - n;
        if (n > 0) m_carry += n - m_cpu.run(n);
        // the DAC idles at whatever level was last written: a DC blocker keeps silence silent
        double x = m_s.dac * 600.0;
        m_hp = 0.995 * (m_hp + x - m_hpLast); m_hpLast = x;
        m_audio.push_back(int16_t(std::max(-32000.0, std::min(32000.0, m_hp))));
    }
    render();
}

size_t BmjrCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy(m_audio.begin(), m_audio.begin() + n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + n);
    return n;
}

bool BmjrCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x524a4d42;   // 'BMJR'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4); put(&m_s, sizeof(m_s)); put(m_cpu.state(), sizeof(M6801::State));
    return true;
}

bool BmjrCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_s) + sizeof(M6801::State)) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x524a4d42) return false;
    std::memcpy(&m_s, in.data() + 4, sizeof(m_s));
    std::memcpy(m_cpu.state(), in.data() + 4 + sizeof(m_s), sizeof(M6801::State));
    return true;
}
