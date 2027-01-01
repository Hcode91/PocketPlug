// PocketPlug - Acorn Atom (1980)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's acorn/atom.cpp and formats/atom_tap.cpp (Nathan Woods, Nigel Barnes; BSD-3-Clause):
//   6502 at 1 MHz, the MC6847 of common/mc6847.h, an 8255 for keyboard, tape and speaker, a 6522, 38 KB of RAM.
//   The disc pack isn't in here.
//
// Media 0 = a tape (.uef .tap .wav) or a program (.atm), loaded and started by itself; 1 = the tape it saves to (.wav);
//   2 = as 0 but the machine goes on. Option 1: start again; 2: tape in the recorder, 0 = the game's, 1 = yours; 3: rewind;
//   4: 1 = tapes as fast as it goes; 5: 1 = black and white, as without the colour card; 6: 1 = start with an empty machine.
// mediaActivity: 1 tape running, 2 recording, how far it is << 8.
// Keys: line * 8 + bit; CTRL 86, SHIFT 87, REPT 94, BREAK 96.
#pragma once
#include "../../core_api.h"
#include "../../common/i8255.h"
#include "../../common/m6502.h"
#include "../../common/mc6847.h"
#include "../../common/tapewave.h"
#include "../../common/via6522.h"

class AtomCore : public Core, MC6847::Host {
public:
    AtomCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return MC6847::WIDTH; }
    int frameHeight() const override { return MC6847::HEIGHT; }
    double refreshRate() const override { return 59.92; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t) override {}
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    uint8_t vdgInput(uint16_t address) override;
    void vdgFsync(int state) override { m_s.fs = uint8_t(state); }
    int64_t vdgNow() override { return clocks(m_s.now); }
    static int64_t clocks(int64_t cycles) { return cycles * 3579545 / 1000000; }
    uint8_t read(uint16_t a);
    void write(uint16_t a, uint8_t d);
    void portC(uint8_t d);
    uint8_t line(int l) const { return uint8_t(m_s.keys[l] | m_s.typed[l]); }
    void audioTo(int64_t t);
    void frame();
    void tapeOut(int64_t t, int level);
    void start();
    void typing();
    bool fromUef(std::vector<uint8_t> d, std::string& error);
    void fromTap(const std::vector<uint8_t>& d);
    void bits(int byte);
    void firstName(const std::vector<uint8_t>& bytes);
    void bytesOfWave();

    bool m_fast = true, m_quiet = false, m_mono = false;
    M6502 m_cpu;
    MC6847 m_vdg;
    I8255 m_ppi;
    Via6522 m_via;
    std::vector<uint8_t> m_rom, m_atm;
    std::vector<uint32_t> m_frame;
    TapeWave m_tape[2];
    std::vector<int16_t> m_audio;
    float m_hpIn = 0, m_hpOut = 0;
    struct State {
        uint8_t ram[0xa000];
        uint8_t keys[12], typed[12];
        uint8_t fs, pa, pc, level, deck, typeWhat;
        char command[48], name[16];
        int32_t typeAt, typeWait, tapeIdle, basic, running, writing;
        int64_t now, nextHsync, tapeRead, tapeWritten, tone, audioAt;
        double audioAcc, high;
        TapeHead head[2];
    } m_s {};
};
