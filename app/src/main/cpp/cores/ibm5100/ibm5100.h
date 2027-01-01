// PocketPlug - IBM 5100 (1975) and IBM 5110 (1978), portable computers with BASIC and APL
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's ibm/ibm5100.cpp, ibm/ibm5100_kbd.cpp and cpu/palm (Patrick Mackinlay; BSD-3-Clause): the PALM processor
// with four sets of sixteen registers, 64 KB of memory ("RWS"), its own ROS and the larger one it reads byte by byte, which holds
// the two languages as programs for other IBM computers; a screen of 64 x 16 letters; the keyboard. No tape or disk drive.
//
// Media 0 = a BASIC program as text, which is typed in and run; 2 = the same, but the user starts it.
// Option 1: start again, 6: 1 = empty, 9: 0 BASIC, 1 APL (starts again), 10: 0 white on black, 1 black on white.
// Keys: column * 4 + row as in MAME; 72 SHIFT, 73 CMD.
#pragma once
#include "../../common/homecore.h"

class Ibm5100Core : public HomeCore {
public:
    explicit Ibm5100Core(bool newer);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 60; }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void mediaEject(int) override { m_first.clear(); }
    int mediaActivity() override { return 0; }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", reinterpret_cast<const uint8_t*>(m_s.rws), sizeof(m_s.rws) }); }
    void typeText(const std::string& t) { m_text = t; m_at = 0; m_pause = 30; }

protected:
    void blocks(Blocks& b) override { b.push_back({ &m_s, sizeof(m_s) }); }
    void frame() override;
    void start() override { reset(); if (!m_quiet && !m_apl && !m_first.empty()) { m_text = m_first; m_pause = 800; } }
    bool press(char, uint8_t*) override { return false; }

private:
    static constexpr int W = 640, H = 384, PER_FRAME = 9315;       // instructions: 1.75 us each on average
    static constexpr double HZ = 15091200.0 / 27;
    enum { IPL = 0x80, MSS = 0x40, IE = 8 };
    uint16_t program(uint16_t a) const;
    void step();
    void control(uint8_t d);
    uint8_t ioc(int da, uint8_t gate);
    void put(int da, uint8_t d);
    uint8_t iod(int da);
    void iod(int da, uint8_t d);
    uint8_t rb(uint16_t a) const { const uint16_t w = m_s.rws[a >> 1]; return uint8_t(a & 1 ? w : w >> 8); }
    void wb(uint16_t a, uint8_t d) { uint16_t& w = m_s.rws[a >> 1]; w = uint16_t(a & 1 ? (w & 0xff00) | d : (w & 0xff) | d << 8); }
    void strike(int key, bool shift, bool cmd);
    void typeNext();
    std::string line(int row) const;
    void draw();

    const bool m_new;
    std::vector<uint16_t> m_ros, m_ros2[2], m_lang[3];
    std::vector<uint8_t> m_font;
    bool m_apl = false; int m_light = 0;
    std::vector<uint32_t> m_frame;
    std::string m_first, m_text; size_t m_at = 0; int m_pause = 0;
    struct State {
        uint16_t rws[0x8000];                                       // the registers are its first 64 words
        uint16_t nxrAt;
        uint8_t il, ff, nxr, bio, exr, scan, typamatic, alarm, held[10];
        int32_t key, repeat, work; double soundAt; float tone;
    } m_s {};
};
