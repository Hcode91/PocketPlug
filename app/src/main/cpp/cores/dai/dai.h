// PocketPlug - DAI Personal Computer (1979)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's dai/dai.cpp, dai_m.cpp, dai_v.cpp and dai_snd.cpp (Nathan Woods, Krzysztof Strzecha, Robbbert;
// BSD-3-Clause):
//   8080 at 2 MHz, 48 KB of RAM, 24 KB of ROM, a picture made of lines that each have their own mode, 16 colours, three
//   square waves and noise in stereo, a TMS5501, tapes. The paddles and the arithmetic chip aren't in here.
//
// Media 0 = a tape (.wav), loaded and started by itself; 1 = the tape it saves to (.wav); 2 = as 0 but the machine goes on.
// Option 1: start the tape again; 2: tape in the recorder, 0 = the game's, 1 = yours; 3: rewind; 4: 1 = tapes as fast as
//   it goes; 6: 1 = start with an empty machine.
// mediaActivity: 1 tape running, 2 recording, how far it is << 8. Keys: line * 8 + bit, as in MAME. Inputs: up, down, left,
//   right, fire in bits 0-4 are the cursor keys and the space bar; fire is the first paddle's button as well.
#pragma once
#include "../../common/i8080.h"
#include "../../common/i8255.h"
#include "../../common/screentext.h"
#include "../../common/tapewave.h"
#include "../../common/tms5501.h"
#include "../../core_api.h"

class DaiCore : public Core {
public:
    DaiCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 50.0; }
    int sampleRate() const override { return 44100; }
    int audioChannels() const override { return 2; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override { m_in = in; }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }
    bool translate(const std::string* text, std::string& error) override { m_english = text && m_text.parse(*text, error); return true; }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t read(uint16_t a);
    void write(uint16_t a, uint8_t d);

private:
    static constexpr int W = 1056, H = 302, LINES = 312;
    static constexpr double CLOCK = 2000000.0;
    void wire();
    void frame();
    void draw();
    void soundTo(int64_t t);
    void tapeTo(int64_t t);
    void start();
    void typing();

    bool m_fast = true, m_quiet = false;
    uint32_t m_in = 0;
    I8080 m_cpu;
    Tms5501 m_tms;
    I8255 m_ppi;                            // the DCE bus, with nothing on it
    uint8_t m_rom[0x6000] {}, m_font[0x1000] {};
    std::vector<uint32_t> m_frame;
    bool m_english = false;             // the screen in English: its letters, changed
    ScreenText m_text;
    TapeWave m_tape[2];
    std::vector<int16_t> m_audio;
    float m_hp[4] {};
    struct State {
        uint8_t ram[0xc000], stack[0x100], keys[8], typed[8], pal[4];
        uint8_t shadow, port6, scan, blank, deck, typeWhat;
        char command[24];
        int32_t typeAt, typeWait, idle, running, writing, cycles;
        int64_t now, soundAt, tapeAt, tapeWritten;
        struct { uint16_t reload, count, latch; uint8_t mode, out, flip, latched, half; int32_t left; } pit[3];
        uint8_t vol[4], noise;
        uint32_t lfsr;
        double pos, sumL, sumR; int32_t n;
        TapeHead head[2];
    } m_s {};
};
