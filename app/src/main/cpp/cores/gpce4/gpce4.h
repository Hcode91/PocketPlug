// PocketPlug - GeneralPlus GPCE4 (u'nSP 2.0) handhelds with an ST7735 LCD and an SPI flash (BSD-3-Clause)
// SPDX-License-Identifier: BSD-3-Clause
// Based on MAME's generalplus_gpce4 / generalplus_gpce4_soc / st7735_lcdc / generic_spi_flash (David Haywood)
#pragma once
#include "../../core_api.h"
#include "../spg2xx/unsp.h"

struct Gpce4Config {
    std::string internalName, flashName;
    uint32_t flashSize = 0x800000;
    int lcdX = 0, lcdY = 0, lcdW = 128, lcdH = 128;   // the part of the controller's picture the glass shows
};

// Digimon Color: inputs bit 0 = A (left), 1 = B (middle), 2 = C (right)
class Gpce4Core : public Core, public unsp_device::Bus {
public:
    explicit Gpce4Core(const Gpce4Config& c) : m_cfg(c) {}
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_fb.data(); }
    int frameWidth() const override { return m_cfg.lcdW; }
    int frameHeight() const override { return m_cfg.lcdH; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 48000; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override;
    bool advanceTime(double seconds) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", (const uint8_t*)m_ram, sizeof(m_ram) }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint16_t read_word(uint32_t address) override;
    void write_word(uint32_t address, uint16_t data) override;

protected:
    static constexpr int CLOCK = 48000000;
    static constexpr int TICK = 200;            // clocks between looks at the timers

    uint16_t ioRead(int a);
    void ioWrite(int a, uint16_t d);
    void irq(int bit) { m_status |= 1u << bit; updateIrqs(); }
    void updateIrqs();
    uint32_t pending() const { return m_s.status & (uint32_t(m_s.io[0x50]) << 16 | m_s.io[0x53]); }
    void tick(double dt);
    void runClocks(int clocks, bool sound);
    void render();
    void flashByte(uint8_t d);
    void lcdCommand(uint8_t d);
    void lcdData(uint8_t d);

    Gpce4Config m_cfg;
    unsp_device m_cpu;
    std::vector<uint16_t> m_rom;                // internal ROM words, seen at 4000
    std::vector<uint8_t> m_flash, m_flashRom;   // the SPI flash now / as dumped
    std::vector<uint8_t> m_dirty;               // 4 KB sectors that were written
    std::vector<size_t> m_settle;               // where the program's key-settling loops keep their limit
    std::vector<uint32_t> m_fb;
    std::vector<uint16_t> m_lcd;                // 128 x 160 RGB565
    std::vector<int16_t> m_audio;
    uint32_t m_in = 0;

    uint16_t m_ram[0x1000] = {};
    // plain chip state, saved in one block
    struct State {
        uint16_t io[0x100] = {};                // last value written to 30xx
        uint32_t status = 0;
        uint8_t rx[8] = {}; int32_t rxn = 0;    // SPI1 receive FIFO
        // flash command being received
        int32_t fcmd = -1, fstep = 0; uint32_t faddr = 0; uint8_t fstat = 0, fconf = 0, flatch = 0;
        // LCD controller
        int32_t lcmd = 0, lstep = 0, on = 0, sleep = 1, madctl = 0;
        int32_t x = 0, y = 0, x0 = 0, x1 = 0, y0 = 0, y1 = 0; uint32_t latch = 0;
        // timers
        double acc[8] = {};
        double pwmPhase = 0, sampleAcc = 0, level = 0;
        int32_t left = 0;
        int32_t asleep = 0;                     // the whole chip waits for an interrupt
    } m_s;
    uint32_t& m_status = m_s.status;
};
