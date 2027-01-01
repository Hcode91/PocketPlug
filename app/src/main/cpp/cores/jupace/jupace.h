// PocketPlug - Cantab Jupiter Ace (1982)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's cantab/jupace.cpp, formats/ace_tap.cpp (Curt Coder, Robbbert and others; BSD-3-Clause):
//   Z80 at 3.25 MHz, 3 KB with the 16 KB RAM pack, 32 x 24 letters whose shapes are in RAM, a speaker, tapes; the Boldfield
//   joystick and an AY-3-8910 on the edge connector. FORTH instead of BASIC.
//
// Media, options and lights: see common/homecore.h. Tapes are .tap or .wav, memory pictures .ace.
// Keys: row * 8 + bit as in MAME (0 = SHIFT, 1 = SYMBOL SHIFT); 64 = BREAK (both shifts' row and SPACE).
// Inputs: left, right, up, down, fire in bits 0-4: the joystick, and the keys the game on the tape asks for (5 8 7 6 0 if unknown).
#pragma once
#include "../../common/ay8910.h"
#include "../../common/homecore.h"
#include "../../common/z80/z80.h"

class JupiterAceCore : public HomeCore {
public:
    JupiterAceCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return CLOCK / 208 / 312; }
    void keyEvent(int code, bool down) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }

    uint8_t read(uint16_t a) const;
    void write(uint16_t a, uint8_t d);
    uint8_t in(uint8_t p);
    void out(uint8_t p, uint8_t d);

protected:
    void blocks(Blocks& b) override { b.push_back({ &m_cpu, sizeof(m_cpu) }); b.push_back({ &m_ay.s, sizeof(m_ay.s) }); b.push_back({ &m_s, sizeof(m_s) }); }
    void loaded() override;
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;

private:
    static constexpr int W = 288, H = 224;
    static constexpr double CLOCK = 3250000;
    bool fromTap(const std::vector<uint8_t>& d);
    bool fromAce(const std::vector<uint8_t>& d);
    void audioTo(uint64_t t);

    z80 m_cpu {};
    Ay8910 m_ay;
    uint8_t m_rom[0x2000] {};
    std::vector<uint32_t> m_frame;
    std::string m_script, m_pad;
    std::vector<uint8_t> m_picture;             // an .ace file's memory from 2000
    struct State { uint8_t ram[0x8000]; uint8_t speaker, tape; } m_s {};       // ram: 0000-7FFF, the ROM's part unused
};
