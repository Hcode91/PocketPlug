// PocketPlug - Exelvision EXL 100 (1984), a French home computer with a wireless keyboard and joysticks
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Written after MAME's ti/exelv.cpp (Raphael Nabet, Robbbert; GPL-2.0+): a TMS7020 with a TMS3556 for the
//   picture, and a TMS7041 that looks after the infrared receiver and the TMS5220C's speech. Both processors run their own ROMs.
//
// Media 3: a cartridge, started at once (or the last file of load()). Media 0 and 1, options and lights: see common/homecore.h (tapes are .wav).
// Keys: row * 8 + bit as in MAME. Inputs: left, right, up, down and the two buttons in bits 0-5, the second joystick in 8-13.
#pragma once
#include "../../common/homecore.h"
#include "../../common/tms3556.h"
#include "../../common/tms5220.h"
#include "../../common/tms7000.h"

class ExelvCore : public HomeCore {
public:
    ExelvCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return Tms3556::W; }
    int frameHeight() const override { return Tms3556::H; }
    double refreshRate() const override { return 50; }
    void keyEvent(int code, bool down) override { if (code < 64) key(code, down); }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void mediaEject(int drive) override { if (drive == 3) m_cart.clear(); else HomeCore::mediaEject(drive); }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); out.push_back({ "vram", m_vdp.s.ram, sizeof(m_vdp.s.ram) }); }

    uint8_t read(uint16_t a);
    void write(uint16_t a, uint8_t d);
    uint8_t mainIn(int port);
    void mainOut(int port, uint8_t d);
    uint8_t subIn(int port);
    void subOut(int port, uint8_t d);

protected:
    void blocks(Blocks& b) override;
    void loaded() override;
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;

private:
    static constexpr double CLOCK = 2457600;
    int held(int who, int last) const;
    void remote(uint64_t now);
    void speechTo(uint64_t t);

    Tms7000 m_cpu, m_sub;
    Tms3556 m_vdp;
    Tms5220 m_talk;
    uint8_t m_rom[0x1000] {}, m_subRom[0x1000] {};
    std::vector<uint8_t> m_cart;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_said;
    struct State {
        uint8_t ram[0x800];
        uint8_t portB, subB, subC, toSub, toMain, primed;
        // the two infrared senders
        struct Ray { uint64_t next; uint8_t code, bit, half, sending; } ray[2];
        uint64_t talkAt; double talkAcc; float voice, voiceBefore; uint64_t voiceAt;
    } m_s {};
};
