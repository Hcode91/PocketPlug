// PocketPlug - MSX1 home computers: Frael Bruc 100-1 / 100-2 (Italy)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// After MAME's msx/msx.cpp and msx/msx1_bruc100.cpp (Wilbert Pol and others,
// BSD-3): a Z80 at 3.58 MHz, a TMS9129 (the PAL 9128, 50 Hz) with 16 KB of
// VRAM, an AY-3-8910 at 1.79 MHz, the 8255 PPI (port A: primary slot select,
// B: keyboard columns, C: keyboard row, cassette, caps lamp, key click) and
// the 11-row keyboard. The Bruc's firmware slot (slot 0) holds the MSX BIOS
// and BASIC in one 32 KB bank and Frael's firmware in the other; bit 7 of
// I/O 90h switches them (MAME's msx_slot_bruc100). Bruc 100-1: 64 KB of
// mapper RAM in slot 3 (ports FCh-FFh); Bruc 100-2: 64 KB in slot 1 and a
// cartridge slot (slot 2, media 2: plain ROMs up to 32 KB at 4000h).
//
// keyEvent(code, down): code = row * 8 + bit of MAME's KEY0-KEY10.
// Inputs (joystick 1): up 0x01, down 0x02, left 0x04, right 0x08, trigger A
// 0x10, trigger B 0x20. Option 0 (Bruc 100-2): firmware 0 = v1.3, 1 = v1.2,
// 2 = v1.1. The frame is 272 x 208 (the picture with an 8-pixel border).

#pragma once
#include "../../core_api.h"
#include "../../common/z80/z80.h"
#include "../../common/tms9928a.h"
#include "../../common/ay8910.h"
#include "../../common/i8255.h"
#include <string>
#include <vector>

class MsxCore : public Core {
public:
    explicit MsxCore(const std::string& id);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 50.0; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_pad = pressed; }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void mediaEject(int drive) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t memRead(uint16_t a);
    void memWrite(uint16_t a, uint8_t d);
    uint8_t ioRead(uint8_t a);
    void ioWrite(uint8_t a, uint8_t d);
    bool capsLamp() const { return !(m_ppi.s.out[2] & 0x40); }

    static constexpr int W = 272, H = 208;

private:
    void buildFirmware();
    int slotOf(uint16_t a) const { return (m_ppi.s.out[0] >> ((a >> 14) * 2)) & 3; }

    std::string m_id;
    bool m_two = false;                          // Bruc 100-2
    std::vector<uint8_t> m_bios, m_fw[3];        // 100-2: firmware v1.3 / v1.2 / v1.1
    std::vector<uint8_t> m_main;                 // the firm slot's 64 KB region (MAME's "mainrom")
    int m_fwSel = 0;
    std::vector<uint8_t> m_cart;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    uint8_t m_keys[11] = {};
    uint32_t m_pad = 0;
    double m_audioAcc = 0; int m_audioN = 0; double m_dcX = 0, m_dcY = 0;
    unsigned long m_over = 0;       // how far the last instruction ran past its line
    z80 m_z80{};
    Tms9928a m_vdp;
    Ay8910 m_psg;
    I8255 m_ppi;
    struct State {
        uint8_t ram[0x10000];
        uint8_t mapper[4];
        uint8_t fwBank;
        uint8_t click;
        double phase;
        uint32_t psgDiv;
    } m_s;
};
