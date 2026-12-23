// PocketPlug - Nintendo Computer Mah-jong Yakuman. See hh_compmahj.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "hh_compmahj.h"
#include <algorithm>
#include <cstring>

static const double kHz = 1300000;       // 2.6 MHz crystal / 2, as in the PC-1500 (not measured)

bool HhCompMahjCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    const RomFile* rom = nullptr;
    for (auto& r : roms) if (r.name == "mj-02") rom = &r;
    if (!rom || rom->data.size() != sizeof(m_rom)) { error = "Missing mj-02"; return false; }
    std::memcpy(m_rom, rom->data.data(), sizeof(m_rom));
    setClock(kHz);
    if (!loadScreen(roms, "", 1, 1, error)) return false;
    m_fbW = 160; m_fbH = 32; m_fb.assign(160 * 32, 0xff000000);
    reset();
    return true;
}

void HhCompMahjCore::reset()
{
    m = {};
    m.timerAt = -1;
    m_cpu.reset();
    m_spkPos = 0;
}

// The counter is a shift register clocked by the oscillator's divider, which isn't documented for this chip. The
// program always loads the same value, blinks the cursor on each run-out and switches itself off after about 870 of
// them: half a second fits both.
void HhCompMahjCore::timerLoaded(int) { m.timerAt = int64_t(m_cpu.s.total) + int64_t(kHz / 2); }

int HhCompMahjCore::runCpu(int n)
{
    int done = 0;
    while (done < n) {
        if (m.timerAt >= 0 && int64_t(m_cpu.s.total) >= m.timerAt) { m.timerAt = -1; m_cpu.timerIrq(); }
        int k = std::min(n - done, 200);
        done += m_cpu.run(k);
    }
    return done;
}

uint8_t HhCompMahjCore::read(uint16_t a)
{
    if (a >= 0xe000) return m_rom[a & 0x1fff];
    if (a >= 0x8000 && a < 0x8100) return m.ram[a & 0xff];
    if (a < 0x10) {
        uint8_t in = 0;
        switch (a) {
        case 0x0e: in = m_opt[0] ? 0 : 0x20; return uint8_t((m.reg[14] & m.reg[12]) | (in & ~m.reg[12]));
        case 0x0f: in = m_opt[1] ? 0xff : 0; return uint8_t((m.reg[15] & m.reg[13]) | (in & ~m.reg[13]));
        default: return m.reg[a];
        }
    }
    return 0xff;
}

void HhCompMahjCore::write(uint16_t a, uint8_t d)
{
    if (a >= 0x8000 && a < 0x8100) { m.ram[a & 0xff] = d; return; }
    if (a >= 0x10) return;
    m.reg[a] = d;
    switch (a) {
    case 0: if (d & 0x40) m.mode = d; else m.half = d & 1; break;
    case 1: if (d & 0x80) m.chr = d & 15; else m.line = m.line0 = d & 31; break;
    case 2: {
        if (m.chr < 10) m.lcd[m.half][m.line][m.chr] = d;
        int lines = (m.mode & 7) == 2 ? 10 : 11;
        bool back = (m.mode & 0x18) == 8;
        m.line = uint8_t((m.line + (back ? -1 : 1)) & 31);
        if (m.line == ((m.line0 + (back ? -lines : lines)) & 31)) { m.line = m.line0; m.chr = uint8_t((m.chr + (back ? -1 : 1)) & 15); if (m.chr >= 10) m.chr = back ? 9 : 0; }
        break;
    }
    }
}

uint8_t HhCompMahjCore::inPort()
{
    uint8_t v = 0;
    for (int c = 0; c < 3; c++) if (!(m.reg[14] >> (2 - c) & 1)) v |= uint8_t(m_in >> (c * 8));
    return uint8_t(~v);
}

void HhCompMahjCore::runFrame()
{
    m_carry += m_hz / 60.0;
    int n = int(m_carry);
    m_carry -= n;
    m_carry -= runCpu(n) - n;
    audioTo(double(now()));
    draw();
}

void HhCompMahjCore::draw()
{
    if (int(m_fb.size()) != 160 * 32) return;
    for (int y = 0; y < 32; y++)
        for (int x = 0; x < 160; x++) {
            // your tiles are the bottom row, the text row is wired upside down, and every other character back to front
            int line = y < 11 ? 21 + y : y < 21 ? 31 - y : y - 21, c = x % 80 / 8;
            bool on = m.lcd[x >= 80][line][c] >> ((c & 1) ? x % 8 : 7 - x % 8) & 1;
            int v = m.shown[y][x]; v += on ? (255 - v + 2) / 3 : -((v + 2) / 3); m.shown[y][x] = uint8_t(v);
            m_fb[size_t(y * 160 + x)] = 0xff000000u | uint32_t(255 - v) * 0x10101u;   // dark dots on a clear glass
        }
}

bool HhCompMahjCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x314a4d59;   // 'YMJ1'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4); put(&m_cpu.s, sizeof(m_cpu.s)); put(&m, sizeof(m)); put(&m_spk, sizeof(m_spk)); put(&m_carry, sizeof(m_carry));
    return true;
}

bool HhCompMahjCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_cpu.s) + sizeof(m) + sizeof(m_spk) + sizeof(m_carry)) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x314a4d59) return false;
    const uint8_t* p = in.data() + 4;
    std::memcpy(&m_cpu.s, p, sizeof(m_cpu.s)); p += sizeof(m_cpu.s);
    std::memcpy(&m, p, sizeof(m)); p += sizeof(m);
    std::memcpy(&m_spk, p, sizeof(m_spk)); p += sizeof(m_spk);
    std::memcpy(&m_carry, p, sizeof(m_carry));
    m_spkPos = double(now());
    m_audio.clear();
    return true;
}
