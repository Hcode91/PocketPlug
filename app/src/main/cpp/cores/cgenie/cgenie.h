// PocketPlug - EACA Colour Genie EG2000 (1982)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's eaca/cgenie.cpp, bus/cgenie/parallel/joystick.cpp and formats/cgen_cas.cpp (Dirk Best, Juergen
// Buchmueller; BSD-3-Clause):
//   Z80 at 2.2 MHz, 32 KB, a 6845 with coloured text, characters of one's own and 160 x 102 points in four colours, an
//   AY-3-8910, tapes, and the two joysticks with keypads. The disk interface isn't in here.
//
// Media 0 = a tape (.cas .wav), loaded and started by itself; 1 = the tape it saves to (.wav); 2 = as 0 but the machine goes on.
// Option 1: start the tape again; 2: tape in the recorder, 0 = the game's, 1 = yours; 3: rewind; 4: 1 = tapes as fast as
//   it goes; 6: 1 = start with an empty machine; 7: 1 = the German characters.
// mediaActivity: 1 tape running, 2 recording, how far it is << 8. Keys: line * 8 + bit; 64 = RST (both keys).
// Inputs: player 1's up, down, left, right, fire (every row of the keypad's bottom button) in bits 0-4, player 2's in 8-12;
//   setAnalog 0 and 1 = the two sticks.
#pragma once
#include "../../common/ay8910.h"
#include "../../common/screentext.h"
#include "../../common/tapewave.h"
#include "../../common/z80/z80.h"
#include "../../core_api.h"

class ColourGenieCore : public Core {
public:
    ColourGenieCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return CLOCK * 4 / 568 / LINES; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override { m_in = in; }
    void setAnalog(int stick, float x, float y) override { if (stick == 0 || stick == 1) { m_stick[stick * 2] = x; m_stick[stick * 2 + 1] = y; } }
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

    uint8_t read(uint16_t a) const;
    void write(uint16_t a, uint8_t d);
    uint8_t in(uint8_t p);
    void out(uint8_t p, uint8_t d);

private:
    static constexpr int W = 384, H = 240, LINES = 312;
    static constexpr double CLOCK = 17734470.0 / 8;
    void audioTo(uint64_t t);
    void frame();
    void line(int y);
    void tapeOut(int level);
    void start();
    void typing();
    bool prompt(const char* s) const;
    bool fromCas(const std::vector<uint8_t>& d);
    void nameOnTape();
    uint8_t pots();

    bool m_fast = true, m_quiet = false, m_german = false;
    uint32_t m_in = 0;
    float m_stick[4] {};
    z80 m_cpu {};
    Ay8910 m_ay;
    uint8_t m_rom[0x4000] {}, m_font[2][0x800] {};
    std::vector<uint32_t> m_frame;
    bool m_english = false;             // the screen in English: its letters, changed
    ScreenText m_text;
    std::vector<uint8_t> m_letters;
    TapeWave m_tape[2];
    std::vector<int16_t> m_audio;
    float m_hpIn = 0, m_hpOut = 0;
    struct State {
        uint8_t ram[0x8000], colour[0x400], chars[0x400], crtc[18];
        uint8_t keys[8], typed[8];
        uint8_t reg, control, select, deck, typeWhat, system;
        char command[32], name[8];
        int32_t typeAt, typeWait, tapeIdle, running, writing, flash;
        uint64_t tapeRead, tapeWritten, audioAt;
        double audioAcc, sum, cycles;
        TapeHead head[2];
    } m_s {};
};
