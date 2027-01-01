// PocketPlug - RCA COSMAC VIP (1977)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's rca/vip.cpp and sound/cdp1861.cpp (Curt Coder; BSD-3-Clause):
//   CDP1802 at 1.76 MHz, 4 KB of RAM, 512 bytes of ROM, a CDP1861 that fetches 64 x 128 points by DMA, a keypad of 16 keys
//   and a beeper. The expansion boards and the cassette aren't in here.
//
// A game is a CHIP-8 program, for the interpreter RCA gave with the machine (chip8.bin), or a dump that has one in front.
// Media 0: another program (it starts). Option 1: start again.
// Inputs: the keys 0-F in bits 0-15.
#pragma once
#include "../../common/cdp1802.h"
#include "../../core_api.h"

class CosmacVipCore : public Core {
public:
    CosmacVipCore() : m_cpu(this), m_frame(W * H, 0xff000000) {}
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 3521280.0 / 2 / 8 / (LINE * LINES); }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override { m_keys = in; }
    void keyEvent(int code, bool down) override { if (code >= 0 && code < 16) m_typed = down ? m_typed | 1u << code : m_typed & ~(1u << code); }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void mediaEject(int drive) override { if (drive == 0) { m_game = m_chip8; reset(); } }
    void setOption(int id, int value) override { if (id == 1 && value) reset(); }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t read(uint16_t a) const { return a & 0x8000 || m_s.boot ? m_rom[a & 0x1ff] : m_s.ram[a & 0xfff]; }
    void write(uint16_t a, uint8_t d) { if (!(a & 0x8000) && !m_s.boot) m_s.ram[a & 0xfff] = d; }
    uint8_t in(int n) { if (n == 1) m_s.show = 1; if (n & 4) m_s.boot = 0; return 0xff; }
    void out(int n, uint8_t d) { if (n == 1) m_s.show = 0; if (n == 2) m_s.latch = d & 15; if (n & 4) m_s.boot = 0; }
    void q(int) {}
    bool flag(int n) const;

private:
    bool use(const std::vector<uint8_t>& game, std::string& error);
    std::vector<uint8_t> m_chip8;
    static constexpr int W = 256, H = 192, LINE = 14, LINES = 262, FIRST = 80;
    void cycles(int n);

    Cdp1802<CosmacVipCore> m_cpu;
    uint8_t m_rom[0x200] {};
    std::vector<uint8_t> m_game;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    uint32_t m_keys = 0, m_typed = 0;
    float m_level = 0;
    struct State { uint8_t ram[0x1000]; uint8_t boot, latch, show; int32_t at; double pos, tone; } m_s {};
};
