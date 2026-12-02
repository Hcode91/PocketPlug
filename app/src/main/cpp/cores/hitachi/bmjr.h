// PocketPlug - Hitachi Basic Master Jr. (MB-6885, 1981)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Port of MAME's hitachi/bmjr.cpp (Angelo Salese, Robbbert; BSD-3-Clause):
// a 6800 at ~0.75 MHz with 64 KB of RAM under the BASIC (B000), printer
// (E000) and monitor (F000) ROMs, which port EFD0 can bank out; a 32x24
// text screen from RAM at 0100 with an 8x8 font (or a 256x192 bitmap from
// RAM at 0900 + bank * 0x200), the MP-1710 colour adapter's per-cell
// attributes, a 5-bit DAC for sound on the tape port and the vblank IRQ.
// The cassette isn't emulated.
//
// keyEvent(code, down): code = row * 4 + bit of MAME's KEY0-KEY12 matrix;
// 64 NORMAL, 65 SHIFT, 66 KANA SHIFT, 67 KANA, 80 BREAK (NMI).

#pragma once
#include "../../core_api.h"
#include "../../common/m6801.h"
#include <vector>

class BmjrCore : public Core, M6801::Ports {
public:
    BmjrCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_fb; }
    int frameWidth() const override { return 256; }
    int frameHeight() const override { return 192; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { (void)pressed; }
    void keyEvent(int code, bool down) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t extRead(uint16_t a) override;
    void extWrite(uint16_t a, uint8_t d) override;

private:
    void render();

    uint8_t m_basic[0x3000], m_mon[0x1000], m_prt[0x800], m_font[0x800];
    M6801 m_cpu;
    uint8_t m_keys[16];         // active-high bits 0-3 per row
    uint8_t m_mods = 0;         // bits 4-7 held
    bool m_break = false;
    uint32_t m_fb[256 * 192];
    std::vector<int16_t> m_audio;
    double m_carry = 0, m_hp = 0, m_hpLast = 0;

    struct State {
        uint8_t ram[0x10000];
        uint8_t colorRam[0x300];
        uint8_t bankMode, keySelect, nmiEnable, tapeSwitch;
        uint8_t screenReverse, screenMode, colorMode, tileLatch;
        uint8_t dac;
    } m_s;
};
