// PocketPlug - Luxor ABC 80
// SPDX-License-Identifier: BSD-3-Clause AND GPL-2.0-or-later (font.inc)
//
// Written after MAME's luxor/abc80.cpp, abc80_v.cpp and bus/abcbus/fd2.cpp (Curt Coder; BSD-3-Clause):
//   Z80A at 3 MHz, 16 KB of BASIC, 16 KB of RAM (32 with option 7), 40 x 24 characters whose timing and signs
//   come out of the machine's own five PROMs, a Z80 PIO for keyboard and tape, an SN76477 for sound.
// The disk drive is ABC-DOS in ROM (abc_fd2 zip) talking to the drive's own computer; what that one answers is done
// here, after its program, and with 640 sectors as well as its 320.
//
// Media 0 = a disk (.dsk .img .imd), tape (.wav) or program (.bac .bas), started by itself; 1 = the tape it saves to;
//   2 = as 0, but the machine goes on; 4 = the second drive.
// Option 1: start again; 2: tape in the recorder, 0 = the game's, 1 = yours; 3: rewind; 5: 1 = tapes as fast as it
//   goes; 6: 1 = start with an empty machine; 7: 1 = 16 KB more RAM.
// mediaActivity: 1 tape running, 2 recording, 4 / 8 the drives, how far the tape is << 8.
// Keys: the character's code in the machine's Swedish ASCII; 200 = RESET.
#pragma once
#include "../../core_api.h"
#include "../../common/sn76477.h"
#include "../../common/tapewave.h"
#include "../../common/z80/z80.h"

class Abc80Core : public Core {
public:
    Abc80Core();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 5990400.0 / (384 * 313); }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t) override {}
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); out.push_back({ "screen", m_s.vram, sizeof(m_s.vram) }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t read(uint16_t a) const;
    void write(uint16_t a, uint8_t d);
    uint8_t in(uint8_t p);
    void out(uint8_t p, uint8_t d);

private:
    static constexpr int COLS = 64, LINES = 313, W = 288, H = 256, VX = 78, VY = 39;
    // the parallel chip, as far as this machine uses it: bit mode with interrupts, and strobed input
    struct Pio {
        uint8_t mode[2], dir[2], out[2], in[2], vector[2], ctrl[2], mask[2], next[2], match[2], pending[2], service[2], late[2];
        // next: 1 = direction, 2 = mask comes; late: matched while its interrupt was being served
    };
    // the disk drive's computer
    struct Card { uint8_t selected, status, data, rdy, k[4], phase, op; int32_t at, busy; uint8_t buf[4][256]; };

    void drawLine(int y);
    void character(int y, int sx, bool dv);
    void frame();
    void start();
    void typing();
    bool program(const std::vector<uint8_t>& d);
    void pioWrite(int port, bool control, uint8_t d);
    void pioInput(int port, uint8_t v);
    void pioCheck(int port);
    void pioInt();
    void tapeTo(uint64_t now);
    void motor(bool on);
    void cardOut(uint8_t d);
    uint8_t cardIn();
    void cardStart();
    void cardNext();
    uint8_t* sector(int& error);

    z80 m_cpu;
    std::vector<uint8_t> m_rom, m_dos, m_hsync, m_vsync, m_attr, m_line, m_chars;
    std::vector<uint8_t> m_disk[2]; bool m_dirty[2] = {}, m_locked[2] = {};
    std::vector<uint8_t> m_bac;                 // a tokenized program to put in memory
    std::string m_text, m_run;                  // one to be typed in; what starts the medium
    TapeWave m_tape[2]; std::vector<uint32_t> m_session;
    bool m_fast = true, m_quiet = false, m_more = false;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    SN76477 m_csg;
    float m_hpIn = 0, m_hpOut = 0;
    std::string m_type;
    struct State {
        uint8_t ram[0x8000], vram[0x400];
        Pio pio; Card card;
        uint8_t key, strobe, held, latch, blink, mode, motorOn, tapeLevel, tapeLatch, tapeOut, deck, typeWhat;
        int32_t c, r, line, frames, keyFrames, typeWait, running, writing;
        uint64_t tapeAt, outAt;
        double sample, cycles;
        TapeHead head[2];
    } m_s {};
};
