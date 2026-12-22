// PocketPlug - Titan 1.0C system-on-chip (AtGames Colecovision Flashback)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Two ARM cores with their own fast SRAM sharing 4 MB of SDRAM, mailboxes between them, a
// 320x240 256-colour frame buffer and a sound DMA. The flash holds a small shell, a file
// system, the menu and AtGames' own ColecoVision emulator (cv.exe), all of which run here
// as the original ARM code. Worked out from the firmware itself.
#pragma once
#include "../../core_api.h"
#include "../gpl32/arm926.h"
#include <memory>

class TitanCore : public Core {
public:
    TitanCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_fb.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 22050; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    // bits 0-3 stick, 4 / 5 left / right fire, 6 MENU, 8-19 keypad 1-9 * 0 #;
    // player 2: 20-25 stick and fire, 26-31 keypad 1-6
    void setInputs(uint32_t pressed) override { m_in = pressed; }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_ram.data(), uint32_t(m_ram.size()) }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    static constexpr int W = 320, H = 240, LINES = 262, SLICES = 4, CLOCK = 60000000;
    static constexpr uint32_t SOUNDBUF = 0x041d5800;

    // each of the two ARM cores sees its own SRAM and exception vectors
    struct CpuBus : didj::Bus {
        TitanCore* t = nullptr; int n = 0;
        uint8_t* page_ptr(uint32_t pa) override { return t->page(n, pa); }
        bool page_readonly(uint32_t pa) override { return (pa & 0x7fffffff) < 0x200000; }
        uint32_t read32(uint32_t pa) override;
        uint16_t read16(uint32_t pa) override;
        uint8_t read8(uint32_t pa) override;
        void write32(uint32_t pa, uint32_t v) override;
        void write16(uint32_t pa, uint16_t v) override;
        void write8(uint32_t pa, uint8_t v) override;
    };
    friend struct CpuBus;
    uint8_t* page(int cpu, uint32_t pa);
    uint32_t ioRead(int cpu, uint32_t pa, int size);
    void ioWrite(int cpu, uint32_t pa, uint32_t v, int size);
    uint32_t& io(uint32_t pa) { return m_s.io[(pa >> 2) & 0x7fff]; }     // 0x01800000-0x0181ffff
    uint32_t port(int n);
    uint32_t pending(int cpu) const;
    void updateIrq();
    void idle(int cpu) { if (++m_polls[cpu] > 6) m_cpu[cpu]->halt(); }   // only waiting: skip ahead
    void render();

    std::vector<uint8_t> m_rom, m_ram, m_sram[2], m_page0[2];
    CpuBus m_bus[2];
    std::unique_ptr<didj::ARM926> m_cpu[2];
    struct State {
        uint32_t io[0x8000], sys[0x40], intc[2][16], latch[2];
        uint32_t shared[0x800];                // 0x03200000: mailboxes and memory both cores talk through
        uint16_t dspProg[0x800];
        uint32_t remap, cpu2;                  // vectors in SRAM; second core running
        uint32_t disp;                         // picture address latched at vertical blank
        uint32_t apos, aacc;
        uint64_t frame;
    } m_s = {};
    int m_line = 0, m_polls[2] = {};
    uint32_t m_in = 0;
    std::vector<uint32_t> m_fb;
    std::vector<int16_t> m_audio;
};
