// PocketPlug - Apple I with its cassette card
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's apple/apple1.cpp and bus/a1bus/a1cassette.cpp (R. Belmont; BSD-3-Clause):
//   6502 at 0.96 MHz, 48 KB of RAM and 4 KB more at E000 for BASIC, the 256-byte monitor, a 6820 between it and
//   the keyboard and the terminal of 40 x 24 characters that takes one character a frame. No sound.
//
// Media 0 = a program: a tape (.wav), a listing for the monitor (.txt .mon .hex) or a snapshot (.snp); put into
//   memory and started by itself. 1 = the tape it saves to (.wav); 2 = as 0 but only put in the recorder;
//   3 = BASIC (its tape or its 4 KB), which most programs want in memory first.
// Option 1: start the program again; 2: tape in the recorder, 0 = the program's, 1 = yours; 3: rewind;
//   4: 1 = the terminal doesn't wait for the screen; 5: 1 = tapes as fast as it goes; 6: 1 = start with an empty machine; 8: BASIC is started.
// mediaActivity: 1 tape running, 2 recording, 16 = BASIC is there, how far the tape is << 8.
// Keys: the character's ASCII code; 200 = RESET, 201 = CLEAR SCREEN.
#pragma once
#include "../../core_api.h"
#include "../../common/m6502.h"
#include "../../common/pia6821.h"
#include "../../common/tapewave.h"

class Apple1Core : public Core, PIA6821::Host {
public:
    Apple1Core();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 14318181.0 / (65 * 14 * 262); }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t) override {}
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); out.push_back({ "basic", m_s.basic, sizeof(m_s.basic) }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t read(uint16_t a);
    void write(uint16_t a, uint8_t d);

private:
    static constexpr int W = 320, H = 208;
    bool hasInA() override { return true; }
    uint8_t inA() override { return m_s.key | 0x80; }
    bool hasInB() override { return true; }
    uint8_t inB() override { return m_s.busy ? 0x80 : 0; }
    void outB(uint8_t d, uint8_t) override { m_s.shown = d & 0x7f; }
    void cb2(int state) override;
    void show(uint8_t c);
    void draw();
    void frame();
    int tapeLevel();
    void tapeOut();
    void start();
    void type(const std::string& s) { m_type += s; }

    struct Piece { int at; std::vector<uint8_t> data; };
    static std::vector<std::vector<uint8_t>> decode(const TapeWave& t);
    bool fromText(const std::vector<uint8_t>& d);
    bool place(std::string& error);             // where the tape's pieces go

    M6502 m_cpu;
    PIA6821 m_pia;
    std::vector<uint8_t> m_rom, m_card, m_font, m_basic;
    TapeWave m_tape[2];
    std::vector<Piece> m_pieces;
    std::string m_run, m_type;                  // what starts it; what's still to be typed
    bool m_isBasic = false, m_quick = false, m_quiet = false, m_fast = true;
    std::vector<uint32_t> m_frame;
    double m_silence = 0;
    size_t m_mark = 0; bool m_markDirty = false;     // where the piece being recorded began
    struct State {
        uint8_t ram[0xc000], basic[0x1000], vram[40 * 24];
        int32_t cx, cy, frames, wait, running, writing, toneOut;
        uint8_t key, busy, shown, clearing, deck, ready, pad[2];
        int64_t now, tapeRead, tapeWritten, readyAt;
        double cycles;
        TapeHead head[2];
    } m_s {};
};
