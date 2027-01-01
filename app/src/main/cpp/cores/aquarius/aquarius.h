// PocketPlug - Mattel Electronics Aquarius (1983)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's mattel/aquarius.cpp, aquarius_v.cpp, bus/aquarius and formats/aquarius_caq.cpp (Nigel Barnes and
// others; BSD-3-Clause):
//   Z80 at 3.58 MHz, 4 KB and a 16 KB cartridge, 40 x 24 letters in 16 colours, a speaker, tapes, and the Mini Expander
//   with its AY-3-8910 and two hand controllers.
//
// Media 3 = a cartridge (.bin .rom); the others, options and lights: see common/homecore.h. Tapes are .caq or .wav.
// Keys: row * 8 + bit as in MAME (0x3c = SHIFT, 0x3d = CTL); 64 = RST.
// Inputs: player 1's left, right, up, down, K1-K6 in bits 0-9, player 2's in 16-25; setAnalog 0 and 1 = the discs.
#pragma once
#include "../../common/ay8910.h"
#include "../../common/homecore.h"
#include "../../common/z80/z80.h"

class AquariusCore : public HomeCore {
public:
    AquariusCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return CLOCK / 229 / 262; }
    void keyEvent(int code, bool down) override { if (code == 64) { if (down) reset(); } else if (code < 64) key(code, down); }
    void setAnalog(int stick, float x, float y) override { if (stick >= 0 && stick < 2) { m_stick[stick * 2] = x; m_stick[stick * 2 + 1] = y; } }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void mediaEject(int drive) override { if (drive == 3) { m_cart.clear(); reset(); } else HomeCore::mediaEject(drive); }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }

    uint8_t read(uint16_t a);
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
    static constexpr int W = 352, H = 232;
    static constexpr double CLOCK = 7159090.0 / 2;
    bool fromCaq(const std::vector<uint8_t>& d);
    void audioTo(uint64_t t);
    uint8_t disc(int p) const;

    z80 m_cpu {};
    Ay8910 m_ay;
    uint8_t m_rom[0x2000] {}, m_font[0x800] {};
    std::vector<uint8_t> m_cart;
    std::vector<uint32_t> m_frame;
    uint32_t m_pal[16];
    float m_stick[4] {};
    struct State { uint8_t ram[0x5000]; uint8_t speaker, swap, lock, bank; int32_t line; } m_s {};     // 3000-3FFF, then the 16 KB at 4000
};
