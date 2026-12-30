// PocketPlug - ColecoVision (Coleco, 1982 cartridge console)
// SPDX-License-Identifier: BSD-3-Clause
//
// Port of MAME's coleco/coleco.cpp, bus/coleco cartridges and bus/coleco/expansion/sgm.cpp
// (Mike Balfour, Ben Bruscella, Sean Young, Dirk Best, Curt Coder and contributors; BSD-3):
// a Z80 at 3.58 MHz with a wait on every opcode fetch, 1 KB of RAM at 6000h, a TMS9928A
// (PAL console: TMS9929A) whose interrupt is the NMI, an SN76489A, and two controller ports.
// The Super Game Module (32 KB of RAM over 0000h-7fffh, an AY-3-8910) is always there: a game
// has to switch it on, so the others never notice.
//
// Cartridges: plain ones up to 32 KB, MegaCart (16 KB banks), the 31/63-in-1 kind (32 KB
// blocks), Opcode's Super Game Cartridge (8 KB banks) and the Activision board with an EEPROM.
//
// Inputs, controller 1 in bits 0-15 and controller 2 in bits 16-31:
//   up 0x01, down 0x02, left 0x04, right 0x08, left button 0x10, right button 0x20
//   (Super Action Controller: yellow 0x10, orange 0x20), and in bits 6-9 the keypad's four
//   lines, 1 = pulled low, so that two keys at once mix as they do in the real controller.
// Analog stick n: x turns the spinner / steering wheel in port n + 1 by x steps;
//   with the Roller Controller stick 0 rolls the ball by x, y steps.
// Option 1 / 2: what is in port 1 / 2 (0 hand controller, 2 Super Action, 3 steering wheel);
// option 3: 1 = the Roller Controller.
// Media 0: the EEPROM of a cartridge that has one.

#pragma once
#include "../../core_api.h"
#include "../../common/ay8910.h"
#include "../../common/i2cmem24.h"
#include "../../common/sn76489.h"
#include "../../common/tms9928a.h"
#include "../../common/z80/z80.h"
#include <vector>

class ColecoCore : public Core {
public:
    explicit ColecoCore(bool pal);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return m_pal ? 50.158974 : 59.922743; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_pad = pressed; }
    void setAnalog(int stick, float x, float y) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t memRead(uint16_t a);
    void memWrite(uint16_t a, uint8_t d);
    uint8_t ioRead(uint8_t a);
    void ioWrite(uint8_t a, uint8_t d);

    static constexpr int W = 272, H = 208;

private:
    // the VDP's interrupt line is the NMI, which only its edge fires: looked at after every instruction,
    // or a status read just before the next frame's interrupt would hide the edge
    void vdpLine()
    {
        bool irq = m_vdp.irq();
        if (irq && !m_s.vdpIrq) z80_gen_nmi(&m_z80);
        m_s.vdpIrq = irq;
    }
    enum Board { STD, MEGA, XIN1, SGC, ACTIVISION };
    void findBoard();
    uint8_t cartRead(int offset);
    void cartWrite(int offset, uint8_t d);
    uint8_t flashByte(uint32_t a) const { return m_cart[a % m_cart.size()]; }
    uint8_t padRead(int port);
    void spin(int cycles);

    const bool m_pal;
    uint8_t m_bios[0x2000];
    std::vector<uint8_t> m_cart;
    Board m_board = STD;
    int m_eepromSize = 0;           // 0, 256 or 32768
    I2cMem24C02 m_ee2;
    I2cMem24C256 m_ee256;
    bool m_eeDirty = false;

    struct State {
        uint8_t ram[0x400];
        uint8_t sgmLow[0x2000], sgmHigh[0x6000];
        uint8_t lowOn, highOn;
        uint8_t joyMode, vdpIrq;
        int32_t bank[4];
        uint32_t offset;            // 31/63-in-1: the block shown
        // spinners: steps still to come, time to the next, D7 and direction
        float turn[2];
        int32_t gap[2], d7[2], irq;
        int8_t dir[2];
        double phase;
        int32_t lineLeft;           // cycles to the end of the line (an instruction can run past it)
    } m_s;
    int m_kind[2] = { 0, 0 };
    bool m_roller = false;
    uint32_t m_pad = 0;
    int m_stall = 0;                // cycles the sound chip holds the CPU
    z80 m_z80;
    Tms9928a m_vdp;
    Sn76489 m_psg;
    Ay8910 m_ay;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    double m_audioAcc = 0, m_dcX = 0, m_dcY = 0, m_ayOut = 0;
    int m_audioN = 0;
    int m_ayHalf = 0;
};
