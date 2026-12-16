// PocketPlug - Benesse Challenge Gear (2002, Japan)
// SPDX-License-Identifier: BSD-3-Clause
//
// A learning handheld with a 100 x 64 LCD, a calculator-style keypad and a slot for content
// cards. MAME (benesse/challenge_gear.cpp, David Haywood) has the memory map only: an Oki
// MSM66573-class MCU (nX-8/500S) at 4 MHz with the 512 KB mask ROM as program memory, a
// Novatek NT7502 LCD controller at 8000H-8001H in data space, P8 driving the key matrix read
// on P10, and a 24C16 EEPROM on P6.5 (SDA) / P6.6 (SCL). The CPU is a port of MAME's core;
// this file adds the MCU's peripherals that the firmware uses, from Oki's MSM66573 manual:
// the interrupt controller, timer 0, the 8-bit timers, the real-time counter, the A/D converter
// and the ports. Timer 9's output (P11.6) drives the buzzer.
//
// Option 0 picks the firmware: 0 = 5th grade (ms040501), 1 = 4th grade (ms040402).
//
// Input bits: 0 up, 1 down, 2 left, 3 right, 4 OK, 5 CE / back, 6 menu, 7 AC, 8 ON / OFF,
// 9-18 digits 0-9, 19 '.', 20 '=', 21 '+', 22 '-', 23 'x', 24 '/', 25 reset pinhole.
// The keys are a 4 x 7 matrix: P8.0-P8.3 select columns, P10.0-P10.5 / P10.7 read rows.

#pragma once
#include "../../core_api.h"
#include "msm665xx.h"
#include <cstdint>
#include <vector>

class ChalgearCore : public Core, private Msm665xx::Bus {
public:
    ChalgearCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    bool wantsRomPaths() const override { return false; }
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_fb.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override;
    void setOption(int id, int value) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    static const int W = 100, H = 64;
    static const int CLOCK = 4000000;

    // debug (headless tracing): called on every SFR access
    static void (*s_sfrHook)(int addr, int value, bool write);
    Msm665xx& cpu() { return m_cpu; }
    uint8_t sfr(int a) const { return m_s.sfr[a & 0x1ff]; }

private:
    // Msm665xx::Bus
    uint8_t prog_r8(uint32_t a) override;
    uint8_t data_r8(uint32_t a) override;
    uint16_t data_r16(uint32_t a) override { a &= ~1u; return uint16_t(data_r8(a) | data_r8(a + 1) << 8); }
    void data_w8(uint32_t a, uint8_t d) override;
    void data_w16(uint32_t a, uint16_t d) override { a &= ~1u; data_w8(a, uint8_t(d)); data_w8(a + 1, uint8_t(d >> 8)); }
    int irq_pending() override;
    void irq_taken(int vector) override;

    uint8_t sfrRead(int a);
    void sfrWrite(int a, uint8_t d);
    uint8_t lcdRead(int a);
    void lcdWrite(int a, uint8_t d);
    uint8_t keyRows();
    void tick(int clocks);
    int32_t adTime() const;
    void adResult(int ch);
    void adTick(int clocks);
    void render();
    void eepromLines();

    void eepromSave();
    void selectBios();
    std::vector<uint8_t> m_bios[2];     // ms040501 (5th grade), ms040402 (4th grade)
    std::string m_dir;
    int m_grade4 = 0;

    std::vector<uint8_t> m_rom;
    Msm665xx m_cpu;
    std::string m_eepPath;          // the EEPROM is kept in a file beside the ROM set
    bool m_eepDirty = false;
    std::vector<int16_t> m_audio;
    double m_audAcc = 0, m_audClk = 0;
    std::vector<uint32_t> m_fb;
    uint32_t m_in = 0;
    uint32_t m_matrix = 0;      // pressed key-matrix positions: bit = P8 column * 8 + P10 line
    void setMatrix(uint32_t m);

    struct State {
        uint8_t ram[0x1000];      // internal RAM 0200H-11FFH
        uint8_t sfr[0x200];
        // NT7502
        uint8_t ddr[1188];
        uint8_t page, column, oldColumn, startLine, adc, lcdOn, reverse, fill, modifyWrite, data, lastCmd, contrast;
        // timers: prescale remainders (CPU clocks) for timer 0, 3, 4, 5, 6, 9 and the real-time counter
        uint32_t pre[6];
        uint32_t rtcAcc;
        int32_t adSelect, adScan;     // CPU clocks until the select / scan conversion completes (0 = idle)
        uint8_t adScanCh;
        uint16_t tm0r;
        uint8_t tmr[6];           // 8-bit reload values (index 1-5 = timers 3, 4, 5, 6, 9)
        // 24C16 EEPROM (I2C)
        uint8_t eeprom[2048];
        uint8_t i2cScl, i2cSda, i2cState, i2cBits, i2cByte, i2cDev, i2cAddr, i2cOut, i2cRead;
        uint64_t clocks;
    } m_s;
};
