// PocketPlug - Heathkit H8 and H11 (1977), H88 and H89 (1979)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's heathzenith/h8.cpp, h89.cpp, bus/heathzenith (h19/tlbbase, h8/front_panel, h_8_5, h_88_5, h17_fdc),
// machine/mm5740.cpp and s2350.cpp (Mark Garlanger, Sandro Ronco, R. Belmont and others; BSD-3-Clause):
//   H8: 8080A at 2.048 MHz, 64 KB, the front panel with nine digits and sixteen keys, tape and console on the H-8-5 card,
//       with an H19 terminal. H88: a Z80 computer inside the H19 terminal, tapes. H89: the same with the H17 disk
//       controller for 5.25" disks with ten sector holes. The terminal is a computer of its own: a Z80 with its program,
//       a 6845 and a keyboard; here the two talk in whole bytes at 9600 baud. H11: see lsi11.h, with the same terminal.
//
// Media 0 = a tape (.h8t .wav), 1 = the one it saves to (.wav), 4 and 5 = disks (.h8d; the H11: .dsk .img); options and lights: common/homecore.h.
// Option 10: the screen's phosphor, 0 green, 1 amber, 2 white.
// Keys: the terminal's matrix, line * 10 + column as in MAME; 96 SHIFT, 97 CTRL, 98 CAPS LOCK (on or off), 99 BREAK;
//   the H8's panel: 104 - 119 = 0 - 9, +, -, *, /, #, ., 120 = both reset keys.
#pragma once
#include "../../common/homecore.h"
#include "../../common/i8080.h"
#include "../../common/z80/z80.h"
#include "lsi11.h"

class HeathCore : public HomeCore {
public:
    enum Kind { H8, H88, H89, H11 };
    explicit HeathCore(Kind k);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 60; }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override { if (id == 10) m_ink = value % 3; else HomeCore::setOption(id, value); }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override { if (m_kind == H11) out.push_back({ "ram", m_l.s.ram, sizeof(m_l.s.ram) }); else out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }

    uint8_t read(uint16_t a) const;
    void write(uint16_t a, uint8_t d);
    uint8_t in(uint8_t p);
    void out(uint8_t p, uint8_t d);
    uint8_t termRead(uint16_t a) const;
    void termWrite(uint16_t a, uint8_t d) { if (a >= 0xc000) m_s.video[a & 0x7ff] = d; else if (a >= 0x4000 && a < 0x8000) m_s.scratch[a & 0xff] = d; }
    uint8_t termIn(uint8_t p);
    void termOut(uint8_t p, uint8_t d);

protected:
    void blocks(Blocks& b) override { b.push_back({ &m_z, sizeof(m_z) }); b.push_back({ &m_i.r, sizeof(m_i.r) }); b.push_back({ &m_t, sizeof(m_t) }); b.push_back({ &m_s, sizeof(m_s) }); if (m_kind == H11) b.push_back({ &m_l.s, sizeof(m_l.s) }); }
    void loaded() override;
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;
    bool ready() override;

private:
    static constexpr int W = 640, H = 300, TOP = 25;
    static constexpr double CLOCK = 2048000;
    static constexpr int TRACK = 3200, BYTE = 128;              // bytes on a track, and the cycles each takes
    // a serial chip, in whole bytes
    struct Serial { uint8_t rx, have, got, tx, full, ier, lcr, mcr, mode, cmd, scratch; uint8_t dl[2]; uint64_t txAt, rxAt; };
    bool aceIrq(const Serial& s) const { return (s.ier & 1 && s.have) || (s.ier & 2 && !s.full && s.got); }
    uint8_t aceIn(Serial& s, int r);
    void aceOut(Serial& s, int r, uint8_t d);
    void serial();
    int keyValue(int key, bool shift, bool ctrl) const;
    void keyScan();
    void interrupts();
    void termLines();
    void disk();
    void tape();
    void audioTo(uint64_t t);
    void draw();
    void panel();
    std::string screen() const;
    std::vector<uint8_t> raw(const std::vector<uint8_t>& image) const;

    Kind m_kind;
    z80 m_z {}, m_t {};
    I8080 m_i;
    Lsi11 m_l;
    uint8_t m_rom[0x1000] {}, m_h17[0x800] {}, m_code[0x1000] {}, m_font[0x800] {}, m_decode[0x800] {}, m_matrix[450] {};
    int m_ink = 0;
    std::vector<uint32_t> m_frame;
    std::vector<uint8_t> m_bytes[2];                            // what the two tapes hold
    std::vector<uint8_t> m_disk[2];                             // the disks as they pass under the head
    bool m_dirty[2] = {};
    struct State {
        uint64_t now, late, last;                               // the computer's clock, the terminal's, the sound's
        uint8_t ram[0x10000], fdc[0x400], scratch[0x100], video[0x800];
        uint8_t port, fmwe, irq;
        Serial main, term, cass;
        // terminal
        uint8_t crtc[18], reg, allowNmi, strobe, code, lastKey, caps; int32_t repeat;
        uint64_t clickTo, bellTo, tick;
        // front panel
        uint8_t digit, seg, led[10], ctl; int32_t age[10];
        // tape: where it is, when the next byte is due
        uint32_t at; uint64_t due;
        // disk controller
        uint8_t ctrl, sync, fill, hold, tbmt, fct, data, rda, ror, scr, search, inSync, track[2]; uint64_t byteAt; int32_t quiet;
    } m_s {};
};
