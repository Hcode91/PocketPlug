// PocketPlug - Enterprise 64 and Enterprise 128 (1985)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's enterprise/ep64.cpp, nick.cpp, dave.cpp and bus/ep64/exdos.cpp (Curt Coder, Kevin Thacker;
// BSD-3-Clause), with the sound chip's noise and filters as its data sheet describes them:
//   Z80 at 4 MHz, 4 MB of address space in pages of 16 KB, the NICK (a display list, 256 colours), the DAVE (three tones,
//   noise, stereo, interrupts), the built-in joystick, two more, the EXDOS disk interface with two drives.
//
// ROMs: EXOS, BASIC (optional, in the cartridge slot), EXDOS (optional). Other cartridges as a further ROM.
// Media 0, 1 = disks A and B (.img, 720 KB; empty path = a new one), 2 = a cartridge.
// Option 1: start again, past the title to the disk; 5: 1 = 384 KB more memory; 8: what setInputs' first player moves, 0 = the built-in joystick and the
//   space bar, 1 = the external joystick.
// mediaActivity: bits 0, 1 the drives' lights. Keys: line * 8 + bit, as in MAME. Inputs: up, down, left, right, fire in bits
//   0-4; 8-12 = external joystick 2.
#pragma once
#include "../../common/wd1770sec.h"
#include "../../common/z80/z80.h"
#include "../../core_api.h"

class EnterpriseCore : public Core {
public:
    explicit EnterpriseCore(bool big) : m_big(big), m_frame(W * H, 0xff000000) {}
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 1000000.0 / 64 / LINES; }
    int sampleRate() const override { return 44100; }
    int audioChannels() const override { return 2; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override { m_in = in; }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_ram.data(), m_ram.size() }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t read(uint16_t a) const { return m_page[a >> 14][a & 0x3fff]; }
    void write(uint16_t a, uint8_t d) { if (uint8_t* p = m_wpage[a >> 14]) p[a & 0x3fff] = d; }
    uint8_t in(uint8_t p);
    void out(uint8_t p, uint8_t d);

private:
    static constexpr int W = 800, H = 280, LINES = 312;
    void map(int i);
    void soundTo(uint64_t t);
    void soundTick();
    void irq(uint8_t set, uint8_t flip);
    void nickLine();
    void pixels(uint8_t b, bool wide, int chr);
    void two(int pen0, int pen1, uint8_t b, bool wide);
    void put(uint32_t c, int n) { while (n-- && m_x < 1024) m_line[m_x++] = c; }
    int pen(int i) const { return i & 8 ? (m_s.bias & 31) << 3 | (i & 7) : m_s.lpt[8 + i]; }
    uint8_t vram(uint16_t a) const { return m_ram[a]; }

    bool m_big, m_more = false;
    int m_outside = 0;
    uint32_t m_in = 0;
    z80 m_cpu {};
    std::vector<uint8_t> m_exos, m_basic, m_exdos, m_cart;
    std::vector<uint8_t> m_ram = std::vector<uint8_t>(0x80000);    // the first 64 KB are pages FC-FF, the next F8-FB ...
    uint8_t m_none[0x4000];
    const uint8_t* m_page[4] {}; uint8_t* m_wpage[4] {};
    Wd1770Sectors m_fdc; Wd1770Sectors::Disk m_disk[2];
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    float m_hp[4] {};
    uint32_t m_pal[256] {}, m_line[1024] {}; int m_x = 0;
    struct State {
        uint8_t seg[4], keys[10], row, disk;
        // NICK
        uint8_t lpt[16], bias, border, lpl, lph, flags, vsync;
        uint16_t lptAt, ld1, ld2;
        int32_t left, y;
        // DAVE
        uint8_t reg[16], irqStat, irqOn, tone[3], out[4], before[3], noise, noiseLp, noiseClock;
        int32_t count[3], t1k, t1s, t31;
        uint32_t p4, p5, p7, pv;
        uint64_t soundAt; double pos, sumL, sumR; int32_t n;
        double cycles;
        int32_t boot;                       // frames since a start that passes the title by itself
    } m_s {};
};
