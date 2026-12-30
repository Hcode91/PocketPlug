// PocketPlug - Epoch TV Globe (LSI Logic / Koto ZEVIO chip: ARM926, 3D graphics, 64 voices)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Interrupts, timers and the NAND controller follow what Hackspire documents for the ZEVIO in the TI-Nspire; the graphics, the
// sound, the pen, the dial and the globe's sensor were worked out from the program of the TV Globe. The CPU is DidjDroid's
// ARM926 interpreter (cores/gpl32/arm926.*).

#pragma once
#include "../../core_api.h"
#include "../../common/i2cmem24.h"
#include "../gpl32/arm926.h"
#include "zevio_gpu.h"
#include "globe_english.h"
#include <deque>
#include <map>

class ZevioCore : public Core, private didj::Bus {
public:
    struct Config {
        std::string bootName, nandName, eepromName;
        uint32_t idleLoop = 0;            // the last instruction of the main loop ...
        uint32_t idleTable = 0;           // ... which calls the four functions listed here; none = nothing to do until an interrupt
    };
    explicit ZevioCore(const Config& c) : m_cfg(c), m_cpu(this) { if (c.nandName.empty()) { m_w = 320; m_h = 240; m_fb.assign(320 * 240, 0xff000000); } }
    ~ZevioCore() override;

    bool wantsRomPaths() const override { return true; }
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_fb.data(); }
    int frameWidth() const override { return m_w; }
    int frameHeight() const override { return m_h; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 44100; }
    int audioChannels() const override { return 2; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_in = pressed; }
    void setAnalog(int stick, float x, float y) override { if (stick >= 0 && stick < 2) { m_handX[stick] = x; m_handY[stick] = y; } }     // the toys' hands, 0-1 over the picture
    void keyEvent(int code, bool down) override;              // the pen on a dot code (0-FFFh)
    void setOption(int id, int value) override;               // CHANNEL, ANGLE
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_ram.data(), m_ram.size() }); out.push_back({ "save", m_eeprom.data, sizeof m_eeprom.data }); }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    int mediaActivity() override { return m_s.channel | m_s.angle << 8; }   // for the globe on the screen
    bool translate(const std::string* text, std::string& error) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    static constexpr int W = 480, H = 360;
    static constexpr int CPU_HZ = 90000000, TIMER_HZ = 33000000;
    // bits of setInputs; the first twelve are pads the pen touches
    enum : uint32_t { UP = 1, DOWN = 2, LEFT = 4, RIGHT = 8, OK = 0x10, BACK = 0x20, NEAR = 0x40, FAR = 0x80, OPTIONS = 0x100, HERITAGE = 0x200, DINOSAUR = 0x400, BEETLE = 0x800,
        CHANNEL_UP = 0x1000, CHANNEL_DOWN = 0x2000, SPIN_LEFT = 0x4000, SPIN_RIGHT = 0x8000 };
    enum : uint32_t { HAND0 = 1, HAND1 = 2 };      // the toys: hands in front of the camera
    enum { OPT_CHANNEL = 100, OPT_ANGLE = 101 };

private:
    bool start();
    uint8_t* page_ptr(uint32_t a) override;
    bool page_readonly(uint32_t a) override { return a < 0x800000; }
    uint32_t read32(uint32_t a) override;
    uint16_t read16(uint32_t a) override;
    uint8_t read8(uint32_t a) override;
    void write32(uint32_t a, uint32_t v) override;
    void write16(uint32_t a, uint16_t v) override;
    void write8(uint32_t a, uint8_t v) override;

    uint32_t in(uint32_t a);
    void out(uint32_t a, uint32_t v);
    uint32_t& reg(uint32_t a);
    void line(int n, bool on);
    uint32_t pending() const { return ((m_s.sticky & m_s.stuck) | (~m_s.sticky & (m_s.raw ^ ~m_s.invert))) & m_s.enable; }
    int current() const;
    void irq();
    void tick(int n, uint32_t clocks);
    void nand();
    uint32_t pins();
    void pinsChanged();
    void penClock(bool clock, bool released);
    void inputs();
    void voice(int n, int reg, uint32_t v);
    void keyOn(uint32_t mask, int first);
    void keyOff(uint32_t mask, int first);
    void block(int n);
    void mix(int n);
    void picture();
    void camera();
    size_t gpuState() const;
    bool toy() const { return m_cfg.nandName.empty(); }

    struct Timer { uint32_t v, div, ctl, v2, div2, ctl2, cmp[6], load, acc, acc2; };
    struct Voice { uint32_t start, end, loop, ctl, pitch, env, release, volume; uint32_t at, frac; int32_t pred, index, a, b, level; uint8_t state, nibble; };
    struct Cpu { uint32_t r[16], cpsr, spsr, r13[6], r14[6], sp[6], fiq[5], usr[5], cp15[8]; uint64_t cycles; };

    Config m_cfg;
    didj::ARM926 m_cpu;
    std::vector<uint8_t> m_boot, m_ram = std::vector<uint8_t>(0x2000000), m_sram = std::vector<uint8_t>(0x20000), m_fast = std::vector<uint8_t>(0x100000);
    uint8_t* m_nand = nullptr;
    size_t m_nandLen = 0, m_mapLen = 0;
    std::string m_nandPath;
    GlobeEnglish m_english;
    int m_strings = 0;                        // frames until the program's strings are looked at again; 0 = nothing to write
    zevio::Gpu m_gpu;
    int m_w = W, m_h = H;                     // the toys without NAND show 320 x 240
    std::vector<uint32_t> m_fb = std::vector<uint32_t>(W * H, 0xff000000);
    std::vector<int16_t> m_audio;
    I2cMem24C16 m_eeprom;
    uint32_t m_in = 0, m_lastIn = 0;
    bool m_eepromDirty = false;
    float m_handX[2] = { 0.35f, 0.65f }, m_handY[2] = { 0.5f, 0.5f };
    std::deque<uint8_t> m_serial;             // the camera's bytes on their way
    int m_serialAcc = 0, m_serialReady = 0;
    int m_beam = 0;                           // cycles since the picture began
    std::deque<int> m_touches;                // codes to be touched one after another
    int m_down = -1, m_hold = 0, m_gap = 0;

    struct State {
        uint32_t blocks[17][0x400];           // registers of the devices, 4 KB of each
        Timer t[3];
        uint32_t tStatus[3], tMask[3];
        uint32_t raw, enable, sticky, stuck, invert, threshold, previous, prio[32];
        uint32_t gpuStatus, adcStatus, adcDue;
        Voice voice[64];
        int32_t envTick;
        // pen
        uint64_t penAt;
        uint32_t penWord, penBits, penQueue[4];
        int32_t penCount, penCode;
        uint8_t penClock_, penReading, penWriting, penBit;
        int32_t channel, angle;
        uint32_t frame;
    } m_s {};
};
