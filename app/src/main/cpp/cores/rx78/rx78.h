// PocketPlug - Bandai RX-78 Gundam (1983)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's bandai/rx78.cpp (Angelo Salese, Robbbert; BSD-3-Clause):
//   Z80 at 4.09 MHz, six bit planes of 192 x 184 with a colour each, an SN76489A, a keyboard, two joysticks and a tape.
//
// Media 0 = a cartridge (.bin .rom) or a tape (.wav); 1 = the tape it saves to (.wav); 2 = a tape, the machine goes on.
// Option 1: start again; 2: tape in the recorder, 0 = the one put in, 1 = yours; 3: rewind; 4: 1 = tapes as fast as it goes.
// mediaActivity: 1 tape running, 2 recording, how far it is << 8.
// Keys: line * 8 + bit, lines 1-9 as the machine reads them. Inputs: bits 0-5 player 1's up, down, left, right and
// the two buttons; 16-21 player 2's.
#pragma once
#include "../../core_api.h"
#include "../../common/sn76489.h"
#include "../../common/tapewave.h"
#include "../../common/z80/z80.h"

class Rx78Core : public Core {
public:
    Rx78Core();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 28636363.0 / 4 / 442 / 263; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override { m_in = in; }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t read(uint16_t a) const;
    void write(uint16_t a, uint8_t d);
    uint8_t in(int port);
    void out(int port, uint8_t d);

private:
    static constexpr int W = 224, H = 208, CYCLES = 66426;
    uint8_t line(int l) const;
    uint8_t keys() const;
    void frame();
    void draw();

    z80 m_z;
    Sn76489 m_psg;
    std::vector<uint8_t> m_rom, m_cart;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    TapeWave m_tape[2];
    bool m_fast = true;
    uint32_t m_in = 0;
    float m_hpIn = 0, m_hpOut = 0;
    struct State {
        uint8_t ram[0x9000];                    // 6000-ebff
        uint8_t vram[0xc000];
        uint8_t keys[10], pal[7], readBank, writeBank, mask, mux, bg, border, irqOn, slow, count, deck, level;
        int32_t running, writing;
        int64_t now, frameAt, tapeRead, tapeWritten, psgAt;
        double sample, sum; int32_t n;
        TapeHead head[2];
    } m_s {};
    void sound(int64_t t);
};
