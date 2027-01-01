// PocketPlug - Fairchild Channel F (1976)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Written after MAME's fairchild/channelf.cpp, channelf_v.cpp, channelf_a.cpp (Juergen Buchmueller, Frank Palazzolo, Sean Riddle; GPL-2.0+)
// and bus/chanf/rom.cpp (Fabio Priuli; BSD-3-Clause):
//   F8 at 1.79 MHz with 64 bytes of memory, a picture of 128 x 64 points that can't be read back, three tones, 2 KB of ROM with Hockey and Tennis.
//
// Inputs: one controller in bits 0-7, the other in 8-15: right, left, down, up, turned left, turned right, pulled up, pushed down.
//   Bits 16-19 the console's buttons 1-4, 20 its RESET.
// Option 1: 1 = a European console (50 Hz, 2 MHz). Option 2: 1 = bits 0-7 are the left controller instead of the right one.
#pragma once
#include "../../common/f8.h"
#include "../../core_api.h"

class ChannelFCore : public Core {
public:
    ChannelFCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return m_pal ? 50.08 : 60.53; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override { m_in = in; }
    void setOption(int id, int value) override { if (id == 1) m_pal = value != 0; if (id == 2) m_swap = value != 0; }
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    enum { W = 204, H = 232 };                  // 102 x 58 points
    enum Kind : uint8_t { PLAIN, MAZE, HANGMAN, SCHACH, MULTI, MULTI_OLD };
    uint8_t rd(uint16_t a) const;
    void wr(uint16_t a, uint8_t d);
    uint8_t in(uint8_t port);
    void out(uint8_t port, uint8_t d);
    uint8_t ram2102_r(int n);
    void ram2102_w(int n, uint8_t d);
    void audioTo(int cycles);
    void mirror();
    double clock() const { return m_pal ? 2000000.0 : 3579545.0 / 2; }

    F8 m_cpu;
    std::vector<uint8_t> m_bios, m_cart;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    uint8_t m_map[0x10000] {};                  // the memory as RetroAchievements sees it
    uint8_t m_reg[64] {};
    Kind m_kind = PLAIN;
    bool m_pal = false, m_swap = false;
    uint32_t m_in = 0;
    int m_ran = 0;
    struct State {
        uint8_t video[0x2000];
        uint8_t latch[4], val, row, col;
        uint8_t ram[0x800];                     // on the cartridge: 2 KB, or 1024 bits
        uint8_t cl[2]; uint16_t addrLatch, addr; uint8_t write;
        uint8_t bank;
        uint8_t mode; uint32_t count; int32_t forced; double env, due;
        uint8_t held;
        int over;
    } m_s {};
};
