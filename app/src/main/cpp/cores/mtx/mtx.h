// PocketPlug - Memotech MTX512 (1983)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's memotech/mtx.cpp (Lee Ward, Dirk Best, Curt Coder; BSD-3-Clause): a Z80 at 4 MHz, a TMS9929A, an SN76489A,
// a Z80 CTC that the tape and the picture interrupt through, 64 KB, two joysticks. No disks.
//
// Media 0 = a program, loaded and started: a tape (.wav) or a memory picture (.mtx .run); 1 = the tape it saves to (.wav); 2 = put
// in only. Options: common/homecore.h. Keys: row * 8 + bit, and 64 + row * 8 + (bit - 8) for bits 8 and 9 as in
// MAME (16 CTRL, 46 RET, 48 SHIFT, 120 space). Inputs, eight bits for each player: left, right, up, down, fire; option 12: 1 = swapped.
#pragma once
#include "../../common/homecore.h"
#include "../../common/sn76489.h"
#include "../../common/tms9928a.h"
#include "../../common/z80/z80.h"

class MtxCore : public HomeCore {
public:
    MtxCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return CLOCK / (LINES * LINE); }
    void keyEvent(int code, bool down) override { key(code, down); }
    void setOption(int id, int value) override { if (id == 12) m_swap = value != 0; else HomeCore::setOption(id, value); }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }

    uint8_t read(uint16_t a) { const uint8_t* p = at(a, false); return p ? *p : 0xff; }
    void write(uint16_t a, uint8_t d) { if (uint8_t* p = at(a, true)) *p = d; }
    uint8_t in(uint8_t p);
    void out(uint8_t p, uint8_t d);

protected:
    void blocks(Blocks& b) override { b.push_back({ &m_cpu, sizeof(m_cpu) }); b.push_back({ &m_s, sizeof(m_s) }); b.push_back({ &m_vdp, offsetof(Tms9928a, out) }); b.push_back({ &m_sn.s, sizeof(m_sn.s) }); }
    void loaded() override;
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;
    bool ready() override;

private:
    static constexpr int W = 288, H = 224, LINES = 313, LINE = 256;
    static constexpr double CLOCK = 4000000;
    uint8_t* at(uint16_t a, bool write);
    void count(int c);                  // one pulse for the CTC's channel
    void time(int cycles);
    uint16_t keys() const;
    void picture();

    z80 m_cpu {};
    Tms9928a m_vdp;
    Sn76489 m_sn;
    uint8_t m_rom[0x6000] {};
    bool m_swap = false;
    std::vector<uint32_t> m_frame;
    std::vector<uint8_t> m_picture;
    struct State {
        uint8_t ram[0x10000];
        uint8_t bank, sense, latch, vector, ear, vdpLine, want;
        struct { uint8_t control, constant, next, pending, running, pad[3]; int32_t down, pre; } ctc[4];
        int32_t baud, sound;
    } m_s {};
};
