// PocketPlug - GamePark GP32 (2001)
// SPDX-License-Identifier: GPL-3.0-or-later
//
// Written after MAME's gamepark/gp32.cpp and machine/smartmed.cpp, nandflash.cpp (Tim Schuerewegen, Raphael Nabet;
// BSD-3-Clause) and Samsung's S3C2400X01 manual, on DidjDroid's ARM interpreter (GPL-3.0-or-later):
//   Samsung S3C2400 (ARM920T, up to 166 MHz), 512 KB of firmware, 8 MB of SDRAM, 4 KB EEPROM, 320 x 240 pixels (a screen
//   of 240 x 320 on its side), stereo sound, and a SmartMedia card whose pins the processor moves one by one.
//
// load: the firmware first, the card last. Inputs: the bits of Button. Media 0: what was written to the card, media 1: the EEPROM.
// Option 1: machine cycles for an instruction (2-6); 2: 0 = the firmware's menu, not straight to the game.
#pragma once
#include "../../core_api.h"
#include "../gpl32/arm926.h"
#include <map>

class Gp32Core : public Core, public didj::Bus {
public:
    Gp32Core();
    ~Gp32Core() override { delete m_cpu; }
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
    void setInputs(uint32_t pressed) override { m_keys = pressed; }
    void setOption(int id, int value) override;
    void setWallClock(int64_t s) override { m_wall = s; }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_ram.data(), m_ram.size() }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    enum Button : uint32_t { UP = 1, DOWN = 2, LEFT = 4, RIGHT = 8, B = 16, A = 32, SELECT = 64, START = 128, L = 256, R = 512 };

    uint8_t* page_ptr(uint32_t pa) override;
    bool page_readonly(uint32_t pa) override { return pa < ROM_SIZE; }
    uint32_t read32(uint32_t pa) override;
    uint16_t read16(uint32_t pa) override;
    uint8_t read8(uint32_t pa) override;
    void write32(uint32_t pa, uint32_t v) override;
    void write16(uint32_t pa, uint16_t v) override;
    void write8(uint32_t pa, uint8_t v) override;

private:
    static constexpr int W = 320, H = 240, PAGE = 528;
    static constexpr uint32_t RAM = 0x0c000000, RAM_SIZE = 0x800000, ROM_SIZE = 0x80000, BLOCKS = 29;
    // one block of 2 KB for each part of the chip; the second serial port has the last
    static uint32_t slot(uint32_t pa) { return ((pa & 0xfffff000) == 0x15004000 ? 28 : (pa >> 20) - 0x140) * 512 + (pa >> 2 & 511); }
    uint32_t& reg(uint32_t pa) { return m_s.io[slot(pa)]; }
    uint32_t ioRead(uint32_t pa);
    void ioWrite(uint32_t pa, uint32_t v, int size);
    void request(int n) { m_s.srcpnd |= 1u << n; update(); }
    void update();
    uint32_t hclk() const { return m_s.fclk >> (m_s.io[slot(0x14800014)] >> 1 & 1); }
    uint32_t pclk() const { return hclk() >> (m_s.io[slot(0x14800014)] & 1); }
    void clocks();
    void advance(uint32_t cycles);
    void sync();
    void dma(int ch, bool once);
    void audioSlots(uint32_t cycles);
    void iicGo();
    void draw();
    // the card
    std::vector<uint8_t>& page(uint32_t p);
    void cardPins();
    void cardWrite(uint8_t v);
    uint8_t cardRead();

    didj::ARM926* m_cpu = nullptr;
    std::vector<uint8_t> m_rom, m_card, m_ram;
    uint8_t m_id[2] = { 0xec, 0x75 }, m_unique[272] = {};
    std::map<uint32_t, std::vector<uint8_t>> m_written;             // pages of the card that were programmed or erased
    std::vector<uint32_t> m_fb;
    std::vector<int16_t> m_audio;
    bool m_cardDirty = false, m_eepromDirty = false, m_start = true;
    int m_cpi = 3;
    uint32_t m_crc = 0, m_keys = 0;
    int64_t m_wall = 0;
    struct Timer { uint32_t cnt, cntb; uint8_t on, reload; uint64_t acc; };
    struct State {
        uint32_t io[BLOCKS * 512];
        uint8_t eeprom[0x2000];
        uint32_t srcpnd, intpnd, offset, fclk;
        Timer t[5];
        struct { uint32_t src, dst, tc; uint8_t on; } d[4];
        uint64_t last, idle, tick, lcd; uint32_t boot;
        // I2S
        uint64_t slot; uint16_t fifo[16]; int32_t head, count, channel; int16_t out[2]; double pos;
        // I2C
        int32_t iicCount, iicWait, iicAddr, iicSel;
        // the card: its pins, and what it is doing
        uint8_t pins, rx, tx, cmd, addrN, status, unique; uint32_t page; int32_t col, half; uint8_t prog[PAGE];
    } m_s {};
};
