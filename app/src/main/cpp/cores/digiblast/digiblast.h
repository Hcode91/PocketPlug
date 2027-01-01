// PocketPlug - Nikko digiBLAST (2005)
// SPDX-License-Identifier: GPL-3.0-or-later
//
// Written after MAME's misc/digiblast.cpp, machine/s3c24xx.cpp, bus/digiblast and sound/cs43l43.cpp (David Haywood, Ryan
// Holtz, Peter Wilhelmsen, Tim Schuerewegen; BSD-3-Clause) and Samsung's S3C2410X manual, on DidjDroid's ARM interpreter
// (GPL-3.0-or-later):
//   Samsung S3C2410 (ARM920T at 200 MHz), 16 MB of SDRAM, 240 x 160 pixels, CS43L43. There's no ROM in it: a cartridge is a
//   NAND flash with its own loader, Linux and the film or game.
//
// Inputs: the bits of Button. saveMemory: mediaSave(0) / mediaInsert(0) are the cartridge's 1 KB EEPROM.
// Option 1: 1 = the television instead of the screen; 2: machine cycles for an instruction (2-6).
#pragma once
#include "../../core_api.h"
#include "../gpl32/arm926.h"
#include <map>

class DigiblastCore : public Core, public didj::Bus {
public:
    DigiblastCore();
    ~DigiblastCore() override { delete m_cpu; }
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_fb.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 44100; }
    int audioChannels() const override { return 2; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override;
    void setOption(int id, int value) override;
    void setWallClock(int64_t s) override { m_wall = s; }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_ram.data(), m_ram.size() }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    enum Button : uint32_t { UP = 1, DOWN = 2, LEFT = 4, RIGHT = 8, A = 16, B = 32, C = 64, L = 128, R = 256, START = 512, SELECT = 1024,
                             PREV = 1 << 11, STOP = 1 << 12, PLAY = 1 << 13, NEXT = 1 << 14 };

    uint8_t* page_ptr(uint32_t pa) override;
    uint32_t read32(uint32_t pa) override;
    uint16_t read16(uint32_t pa) override;
    uint8_t read8(uint32_t pa) override;
    void write32(uint32_t pa, uint32_t v) override;
    void write16(uint32_t pa, uint16_t v) override;
    void write8(uint32_t pa, uint8_t v) override;

    std::string serialLog;              // what the loader and the kernel say

private:
    static constexpr int W = 240, H = 160;
    static constexpr uint32_t RAM = 0x30000000, RAM_SIZE = 0x1000000;
    uint32_t& reg(uint32_t pa) { return m_s.io[((pa >> 24) - 0x48) * 512 + (pa >> 2 & 511)]; }
    uint32_t ioRead(uint32_t pa, int size);
    void ioWrite(uint32_t pa, uint32_t v, int size);
    void request(int n) { m_s.srcpnd |= 1u << n; update(); }
    void update();
    void eintCheck();
    void uartCheck();
    uint32_t fclk() const { return m_s.fclk; }
    uint32_t hclk() const { return m_s.fclk >> (m_s.io[0x4c - 0x48 ? (0x4c - 0x48) * 512 + 5 : 0] >> 1 & 1); }
    uint32_t pclk() const { return hclk() >> (m_s.io[(0x4c - 0x48) * 512 + 5] & 1); }
    void clocks();
    void advance(uint32_t cycles);
    void sync();
    void dma(int ch, bool once);
    void audioSlots(uint32_t cycles);
    void iicGo();
    void draw();
    // NAND
    uint8_t nandRead();
    void nandCommand(uint8_t c);
    uint32_t ecc() const;

    didj::ARM926* m_cpu = nullptr;
    std::vector<uint8_t> m_nand, m_ram;
    std::map<uint32_t, std::vector<uint8_t>> m_written;             // pages of the NAND that were programmed or erased
    std::vector<uint32_t> m_fb;
    std::vector<int16_t> m_audio;
    bool m_tv = false, m_eepromDirty = false;
    int m_cpi = 3;
    uint32_t m_crc = 0;
    int64_t m_wall = 0;
    struct Timer { uint32_t cnt, cntb, cmpb; uint8_t on, reload; uint64_t acc; };
    struct State {
        uint32_t io[20 * 512];
        uint8_t sram[0x1000], eeprom[0x400], eccBuf[512];
        uint32_t srcpnd, intpnd, offset, subsrc, eintpend, keys, fclk;
        Timer t[5];
        struct { uint32_t src, dst, tc; uint8_t on; } d[4];
        uint64_t last, idle, tick, lcd; int32_t lcdLine;
        // I2S
        uint64_t slot; uint16_t fifo[32]; int32_t head, count, channel; int16_t out[2]; double pos;
        // I2C
        int32_t iicCount, iicWait, iicAddr, iicMem, iicSel; uint8_t iicFirst, dac[16], dacReg;
        // NAND
        uint8_t cmd, addrN, status; uint32_t page; int32_t col, area, eccN, half; uint8_t prog[528];
    } m_s {};
};
