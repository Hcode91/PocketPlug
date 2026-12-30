// PocketPlug - Hudson / Konami "PLAY-POEMS" plug and plays (POEMS chip, Tensilica Xtensa CPU)
// SPDX-License-Identifier: BSD-3-Clause
//
// After MAME's tvgames/hudson_poems.cpp (David Haywood): memory map, tile layers, sprites, DMA, serial channels with the
// stand-in for the e-walkeylife2 pedometer, interrupt controller. The CPU is a port of MAME's Xtensa core (xtensa.*).
//
// Inputs are the bits of the port at 0x04002040 (1 = pressed; the port itself is active low); STEP is a step for the pedometer.

#pragma once
#include "../../core_api.h"
#include "xtensa.h"
#include <vector>

class PoemsCore : public Core, private poems::XtensaBus {
public:
    struct Config {
        std::string romName;
        uint32_t romSize = 0x400000;
        bool pedometer = false;
        bool swing = false;            // Soukai Golf Champ's club sensor
        std::string eepromName;        // a 24C08 on serial channel 3; its dump is what a new one starts with
    };
    explicit PoemsCore(const Config& c) : m_cfg(c) {}

    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_fb.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 44100; }
    int audioChannels() const override { return 2; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_in = pressed; }
    void setAnalog(int stick, float x, float y) override { if (stick == 0) { m_swX = x; m_swY = y; } }    // the swing: x -1 to 1 = pulled left to pushed right, y 0 to 1 = speed
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_ramv.data(), m_ramv.size() }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    // the pedometer keeps its memory and its clock between sessions
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void setWallClock(int64_t localSeconds) override;

    static constexpr uint32_t STEP = 1u << 17;
    static constexpr uint32_t SWING_KEYS = 7u << 19;             // the same: soft, medium, hard, straight on
    static constexpr uint32_t SWING = 1u << 18;                  // the club passes over the sensor
    static constexpr int W = 320, H = 224, LINES = 262, TOP = 20;       // TOP: the counter's line where the picture begins
    static constexpr int CLOCK = 27000000;

private:
    uint32_t read32(uint32_t a) override;
    void write32(uint32_t a, uint32_t d, uint32_t mask) override;

    uint32_t& reg(uint32_t a) { return m_s.regs[a >> 2 & 0x7ff]; }       // 0x0800xxxx, the first 8 KB
    void intcUpdate() { m_cpu.set_input(2, (m_s.intStatus & ~m_s.intMask) != 0); }
    void dma(uint32_t v);
    void serialStart(int ch, uint32_t v);
    void serialRaise(int ch);
    int outRate() const { const uint32_t d = m_s.snd[0x404 / 4] & 0xffff; return d ? int(54000000 / d) : 22050; }        // its divider
    void swingStart();
    void swingRun(int cycles);
    void eeprom(uint32_t start);
    void serialWord(int ch, uint8_t b);
    void pedoByte(int ch, uint8_t b);
    void pedoPacket(int ch);
    void pedoSend(int ch, const uint8_t* d, int n);
    void pedoFrame();
    void pedoTick(int64_t seconds);
    void pedoHour();
    void timers(int cycles);
    void render(int to);
    struct Voice;
    void voiceStart(int n);
    void voiceStep(Voice& v);
    void mix(int n);
    void layer(int n);
    void sprites();
    void tile(uint32_t addr, int bpp, int pal, bool fx, bool fy, int x, int y, int alpha);

    Config m_cfg;
    poems::xtensa_device m_cpu;
    std::vector<uint8_t> m_romv, m_ramv, m_eeprom;
    std::vector<uint32_t> m_fb;
    std::vector<int16_t> m_audio;
    uint32_t m_in = 0;
    uint32_t m_pal[0x200] = {};
    int m_y0 = 0, m_y1 = H;           // the lines being drawn
    int m_drawn = 0;
    float m_swX = 0, m_swY = 0.7f;

    struct Serial { uint32_t ctrl, ring, data, status; int32_t txLeft; uint8_t rx; };
    struct Pedo {
        uint8_t mem[0x20000]; uint8_t rx[128], tx[128]; uint8_t rxLen, txLen, txPos, wrLen; uint32_t wrAddr; int32_t left;
        int64_t wall; int32_t frames, sinceStep; uint32_t lastIn;
    };
    struct Voice { uint32_t addr, end, pos, frac; int32_t pcm, last; uint8_t index, on; };
    struct State {
        uint32_t regs[0x800];
        uint16_t pal[0x400];
        uint32_t snd[0x1000];
        Serial ser[4];
        uint32_t serEnable;
        uint32_t dmaMode, dmaSrc, dmaDst, dmaLen, dmaFill;
        uint32_t vidStatus, intStatus, intMask, unk0c;
        int32_t adcLeft;
        uint32_t count;
        int32_t line;
        uint8_t displayOn;
        Pedo pedo;
        Voice voice[32];
        uint16_t steps[64];
        uint32_t stepAt;
        uint32_t eeCtrl[4];            // the EEPROM's address, its two buffers and the length
        uint32_t eePos;
        uint32_t swIn;                 // the club sensor: the entries still to come, and what the two channels do
        struct { uint8_t ch; uint8_t flag; uint16_t time; } sw[4];
        int32_t swAt, swLeft;
        uint8_t capOn[2], capPos[2];
        uint8_t sndStatus;             // the sound's timer: every register 8400 output samples
        int64_t sndLeft;
    } m_s {};
};
