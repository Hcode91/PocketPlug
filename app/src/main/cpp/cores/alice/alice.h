// PocketPlug - Matra & Hachette Alice 32 and Alice 90
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Written after MAME's trs/mc10.cpp (BSD-3-Clause) with the EF9345 of common/ef9345.h:
//   MC6803 at 0.895 MHz, 16 KB of BASIC with an assembler, 8 KB of RAM and the 16 KB module (Alice 32) or
//   32 KB (Alice 90) from 3000 up, a one-bit speaker, an 8 x 7 keyboard in the French order, tapes.
//
// Media 0 = a tape (.k7 .cas .c10 .wav), loaded and started by itself; 1 = the tape it saves to (.wav); 2 = as 0 but the
//   machine goes on. Option 1: start the tape again; 2: tape in the recorder, 0 = the game's, 1 = yours;
//   3: rewind; 4: 1 = tapes as fast as it goes; 5: 1 = the Alice 32 without its 16 KB module; 6: 1 = start with an
//   empty machine.
// mediaActivity: 1 tape running, 2 recording, how far it is << 8.
// Keys: PB line * 8 + PA bit.
#pragma once
#include "../../core_api.h"
#include "../../common/ef9345.h"
#include "../../common/m6801.h"
#include "../../common/tapewave.h"

class AliceCore : public Core, M6801::Ports {
public:
    explicit AliceCore(bool alice90);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return EF9345::W; }
    int frameHeight() const override { return EF9345::H; }
    double refreshRate() const override { return 50.0; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t) override {}
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); out.push_back({ "low", m_cpu.state()->ram, 128 }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    uint8_t portIn(int port) override;
    void portOut(int port, uint8_t data, uint8_t ddr) override;
    uint8_t extRead(uint16_t a) override;
    void extWrite(uint16_t a, uint8_t d) override;
    void audioTo(int64_t t);
    void frame();
    void tapeOut(int level);
    void start();
    void typing();
    bool fromCas(const std::vector<uint8_t>& d);
    int row(int line) const { return m_s.keys[line] | m_s.typed[line]; }

    bool m_90, m_fast = true, m_small = false, m_quiet = false;
    int m_kind = -1;                            // the tape's first file: 0 BASIC, 2 machine code
    M6801 m_cpu;
    std::vector<uint32_t> m_frame;
    EF9345 m_vdp;
    std::vector<uint8_t> m_rom, m_charset;
    TapeWave m_tape[2];
    std::vector<int16_t> m_audio;
    float m_hpIn = 0, m_hpOut = 0;
    struct State {
        uint8_t ram[0x8000];
        uint8_t keys[8], typed[8];
        uint8_t strobe, speaker, tapeOut, deck, typeWhat, typeAt, keyboard;     // keyboard: looked at since the tape was
        int32_t typeWait, tapeIdle, line;
        int32_t running, writing;               // frames since the tape was last read / written
        int64_t tapeRead, tapeWritten, audioAt;
        double audioAcc, high, sum, cycles;
        TapeHead head[2];
    } m_s {};
};
