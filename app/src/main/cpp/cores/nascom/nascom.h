// PocketPlug - Nascom 1 (1978) and Nascom 2 (1979)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's nascom/nascom1.cpp, bus/nasbus/floppy.cpp, bus/nasbus/avc.cpp and formats/nascom_dsk.cpp (Paul Daniels, Dirk Best; BSD-3-Clause):
// a Z80 at 2 or 4 MHz, text of 48 x 16, a UART with a tape recorder, 32 or 48 KB. Nascom 2: BASIC in ROM, graphics letters, a 1793
// with two disk drives (NAS-DOS in its socket when the ROM is there, then ZEAP, NAS-DIS) and the
// Advanced Video Controller: colour graphics of 384 x 256.
//
// Media 0 = a program, loaded and started: a tape (.wav), a listing of bytes (.nas) or a disk (.dsk, NAS-DOS 320 and 640 KB); 1 = the
// tape it saves to (.wav); 2 = put in only; 4 and 5 = a disk into the
// first or second drive, no file = an empty one. Options: common/homecore.h; 10: picture 0 white, 1 green, 2 amber;
// 11: 1 = ZEAP in place of NAS-DOS; 12: 0 graphics when a program draws some, 1 always the text, 2 both. Keys: row * 8 + bit as in MAME (1 ENTER, 3 CTRL, 4 SHIFT, 14 22 30 38 arrows, 60 space).
// Inputs: left, right, up, down, space, ENTER, as the keys.
#pragma once
#include "../../common/homecore.h"
#include "../../common/wd1770sec.h"
#include "../../common/z80/z80.h"

class NascomCore : public HomeCore {
public:
    explicit NascomCore(int model);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 50; }
    void keyEvent(int code, bool down) override { if (code < 64) key(code, down); }
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    int mediaActivity() override { return HomeCore::mediaActivity() | (m_fdc.light() ? 4 : 0); }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }

    uint8_t read(uint16_t a) const;
    void write(uint16_t a, uint8_t d);
    uint8_t in(uint8_t p);
    void out(uint8_t p, uint8_t d);

protected:
    void blocks(Blocks& b) override { b.push_back({ &m_cpu, sizeof(m_cpu) }); b.push_back({ &m_s, sizeof(m_s) }); b.push_back({ &m_fdc.s, sizeof(m_fdc.s) }); }
    void loaded() override;
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;
    bool ready() override;

private:
    static constexpr int W = 400, H = 272;
    uint8_t keys(int row) const;
    void uart(int cycles);
    void listing();
    void picture();
    void drive();

    const int m_model;
    const double CLOCK;
    z80 m_cpu {};
    uint8_t m_rom[0x800] {}, m_font[0x1000] {}, m_basic[0x2000] {};
    std::vector<uint8_t> m_dos, m_zeap, m_dis;
    bool m_wantZeap = false;
    int m_colour = 0, m_view = 0;
    Wd1770Sectors m_fdc;
    Wd1770Sectors::Disk m_disk[2];
    std::vector<uint32_t> m_frame;
    std::vector<uint8_t> m_listing;
    struct State {
        uint8_t ram[0x10000], plane[3][0x4000], crt[18], crtReg, avc, drawn;
        uint8_t port0, column, select, want;
        uint8_t rx, rxReady, rxBit, rxByte, line, ear, tx, txFull, txBits, txNow, bit, half, out;
        int32_t rxLeft, txLeft;
        uint64_t since;
    } m_s {};
};
