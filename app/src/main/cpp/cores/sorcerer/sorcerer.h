// PocketPlug - Exidy Sorcerer (1978)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's exidy/sorcerer.cpp and sorcerer_m.cpp (Robbbert, Kevin Thacker; BSD-3-Clause):
//   Z80 at 2.1 MHz, 48 KB, 64 x 30 letters, 128 of them in RAM, tapes at 300 or 1200 baud through a serial chip, ROM PACs,
//   and the converter people put on the printer port for sound. The disk systems aren't in here.
//
// Media 3 = a ROM PAC (.rom .bin); the others, options and lights: see common/homecore.h. Tapes are .wav.
// Keys: line * 8 + bit as in MAME (0 = STOP, 1 = GRAPHIC, 2 = CONTROL, 3 = SHIFT LOCK, 4 = SHIFT); 128 = RESET (both keys).
// Inputs: left, right, up, down, fire in bits 0-4: the 4, 6, 8, 2 and 5 of the keypad.
#pragma once
#include "../../common/homecore.h"
#include "../../common/z80/z80.h"

class SorcererCore : public HomeCore {
public:
    SorcererCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return CLOCK * 6 / 806 / 261; }
    void keyEvent(int code, bool down) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void mediaEject(int drive) override;
    bool mediaSave(int drive, const std::string& path) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }

    uint8_t read(uint16_t a) const;
    void write(uint16_t a, uint8_t d);
    uint8_t in(uint8_t p);
    void out(uint8_t p, uint8_t d);

protected:
    void blocks(Blocks& b) override { b.push_back({ &m_cpu, sizeof(m_cpu) }); b.push_back({ &m_s, sizeof(m_s) }); }
    void loaded() override;
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;
    bool ready() override;

private:
    static constexpr int W = 544, H = 256;
    static constexpr double CLOCK = 12638000.0 / 6;
    struct Got { uint32_t end; uint8_t byte; };                 // when a byte has come off the tape, in 20ths of a millisecond
    void decode(const TapeWave& t, int slow, std::vector<Got>& o) const;
    void look();
    void tape(uint64_t now);
    void audioTo(uint64_t t);

    z80 m_cpu {};
    uint8_t m_rom[0x1000] {}, m_font[0x400] {};
    std::vector<uint8_t> m_pac, m_basic;
    bool m_needsBasic = false;
    std::vector<uint32_t> m_frame;
    std::vector<Got> m_bytes[2];                // at 1200 and at 300 baud
    std::string m_script;
    struct State {
        uint8_t ram[0x10000];
        uint8_t line, port, dac, have, byte, sent; int32_t y;
        uint64_t last; double at, outAt;
        uint32_t seen;
    } m_s {};
};
