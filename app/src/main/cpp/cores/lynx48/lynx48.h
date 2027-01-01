// PocketPlug - Camputers Lynx 48K, 96K and 128K (1983)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's camputers/camplynx.cpp and formats/camplynx_cas.cpp (Robbbert, Nigel Barnes; BSD-3-Clause):
//   Z80A at 4 MHz (128K: 6 MHz), 8 colours in three banks of memory that can be written at once, a 6845, a 6-bit
//   converter for sound, tapes. The disk interface isn't in here.
//
// Media 0 = a tape (.tap .wav), loaded and started by itself; 1 = the tape it saves to (.wav); 2 = as 0 but the machine goes on.
// Option 1: start the tape again; 2: tape in the recorder, 0 = the game's, 1 = yours; 3: rewind; 4: 1 = tapes as fast as
//   it goes; 6: 1 = start with an empty machine.
// mediaActivity: 1 tape running, 2 recording, how far it is << 8. Keys: line * 8 + bit.
#pragma once
#include "../../core_api.h"
#include "../../common/tapewave.h"
#include "../../common/z80/z80.h"

class CamputersLynxCore : public Core {
public:
    explicit CamputersLynxCore(int kb);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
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
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_ram.data() + 0x10000, 0x10000 }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t read(uint16_t a) const { return m_bank[a >> 13][a & 0x1fff]; }
    void write(uint16_t a, uint8_t d);
    uint8_t in(uint8_t p);
    void out(uint8_t p, uint8_t d);

private:
    static constexpr int W = 576, H = 280, LINES = 312;
    void banks();
    void audioTo(uint64_t t);
    void frame();
    void line(int y);
    void tapeOut(int level);
    void start();
    void typing();
    bool fromTap(const std::vector<uint8_t>& d);
    void nameOnTape();
    uint8_t row(int l) const { return uint8_t(m_s.keys[l] | m_s.typed[l]); }
    double clock() const { return m_kb == 128 ? 6000000.0 : 4000000.0; }

    int m_kb;
    bool m_fast = true, m_quiet = false;
    z80 m_cpu {};
    std::vector<uint8_t> m_rom, m_ram;
    const uint8_t* m_bank[8] {};
    std::vector<uint32_t> m_frame;
    TapeWave m_tape[2];
    std::vector<int16_t> m_audio;
    float m_hpIn = 0, m_hpOut = 0;
    struct State {
        uint8_t keys[10], typed[10], crtc[18];
        uint8_t reg, port58, port80, bank, writes, dac, tapeOut, deck, typeWhat;
        char command[48], name[24];
        int32_t typeAt, typeWait, tapeIdle, machineCode, running, writing;
        uint64_t tapeRead, tapeWritten, audioAt;
        double audioAcc, sum, cycles;
        TapeHead head[2];
    } m_s {};
};
