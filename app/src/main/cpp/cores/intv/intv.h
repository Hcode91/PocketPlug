// PocketPlug - Mattel Electronics Intellivision (1979), Intellivision II (1982), and the Entertainment Computer System
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's mattel/intv.cpp, stic.cpp, bus/intv and bus/intv_ctrl (Nathan Woods, Frank Palazzolo, Fabio Priuli and
// others; BSD-3-Clause):
//   CP1610 at 0.89 MHz, a STIC with 20 x 12 cards and eight objects, an AY-3-8914 that also reads the two hand controllers,
//   the Intellivoice, and the ECS with its keyboard, second sound chip, 2 KB and BASIC.
//
// Media 0 = a cartridge: its chips one after the other (.bin .int .itv) or an Intellicart file (.rom).
// Option 10: 1 = player 1 has the right-hand controller.
// Inputs: player 1's left, right, up, down, upper, lower left, lower right buttons in bits 0-6, player 2's in 8-14;
//   setAnalog 0 and 1 = the discs. Keys: player * 16 + 0-9, 10 = CLEAR, 11 = ENTER; the ECS's keyboard 64 + row * 8 + bit.
#pragma once
#include "../../common/ay8910.h"
#include "../../common/cp1610.h"
#include "../../common/sp0256.h"
#include "../../core_api.h"

class IntellivisionCore : public Core {
public:
    enum Model { INTV, INTV2, ECS };
    explicit IntellivisionCore(Model m);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return CLOCK / FRAME; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override { m_in = in; }
    void setAnalog(int stick, float x, float y) override { if (stick >= 0 && stick < 2) { m_stick[stick * 2] = x; m_stick[stick * 2 + 1] = y; } }
    void setOption(int id, int value) override { if (id == 10) m_swap = value & 1; }
    void keyEvent(int code, bool down) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void mediaEject(int) override { m_segs.clear(); m_data.clear(); m_ramAt = m_ramEnd = 0; m_second = false; reset(); }
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    static constexpr int W = 176, H = 208, FRAME = 14934;
    static constexpr double CLOCK = 3579545.0 / 4;
    struct Seg { uint32_t at, words; };
    static uint16_t rd(void* c, uint16_t a) { return static_cast<IntellivisionCore*>(c)->read(a); }
    static void wr(void* c, uint16_t a, uint16_t d) { static_cast<IntellivisionCore*>(c)->write(a, d); }
    uint16_t read(uint16_t a);
    void write(uint16_t a, uint16_t d);
    uint16_t stic(int r);
    void map();
    void draw();
    uint8_t hand(int p) const;
    void spend(int cycles);

    const Model m_model;
    Cp1610 m_cpu;
    Ay8910 m_ay, m_ay2;
    Sp0256 m_voice;
    std::vector<uint16_t> m_exec;
    uint8_t m_grom[0x800] {};
    std::vector<uint16_t> m_ecsRom[3];
    std::vector<uint16_t> m_data;               // the cartridge, and where it stands
    std::vector<Seg> m_segs;
    uint32_t m_ramAt = 0, m_ramEnd = 0;
    bool m_second = false;                      // World Series Major League Baseball's second page at F000
    std::vector<uint8_t> m_rom;                 // 1 = there's something at this address, 2 = RAM of 8 bits
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    uint32_t m_in = 0;
    int m_swap = 0;
    float m_stick[4] {};
    uint16_t m_keys[2] {};
    uint8_t m_board[8] {};
    struct State {
        uint32_t mem[0x10000];                  // a word each, as RetroAchievements looks at it
        uint16_t cards[240];
        uint8_t gram[0x200], stack, shake, copy, page[16];
        int32_t at, row; double acc, voiceAcc; float sum, voice, hpIn, hpOut;
    };
    State m_s {};
};
