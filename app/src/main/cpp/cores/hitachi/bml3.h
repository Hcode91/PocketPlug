// PocketPlug - Hitachi Basic Master Level 3 (MB-6890 / Mark II MB-6891 / Mark 5 MB-6892)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Port of MAME's hitachi/bml3.cpp (Angelo Salese, Jonathan Edwards,
// Christopher Edwards, Robbbert; GPL-2.0+): a 6809 at 1.008 MHz, 32 KB of
// RAM plus RAM under the 24 KB BASIC ROM (banked through a 6821 PIA), 16 KB
// of VRAM with a 5-bit colour/attribute plane (6 bits and the 3-plane IG
// character RAM on the Mark 5) shown by an HD6845, the 40/80-column and
// interlace mode registers, the keyboard scanner (IRQ) and the vblank timer
// (FIRQ), the one-bit speaker and the optional kanji ROM card. The cassette
// ACIA answers "ready" but no tape is emulated.
//
// keyEvent(code, down): code = MAME's scancode (X0 0x00-0x1f, X1 0x20-0x3f,
// X2 0x40-0x5f); 0x60 = BREAK (NMI when the keyboard allows it).
// Option 0: 0 = 80 columns (default), 1 = 40 columns. Option 1: interlace (1 = on, default).

#pragma once
#include "../../core_api.h"
#include "../../common/m6809.h"
#include "../../common/pia6821.h"
#include <string>
#include <vector>

class Bml3Core : public Core, PIA6821::Host {
public:
    explicit Bml3Core(bool mk5);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_fb; }
    int frameWidth() const override { return 640; }
    int frameHeight() const override { return 400; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { (void)pressed; }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    void outA(uint8_t v) override;

private:
    static uint8_t rdT(void* c, uint16_t a) { return static_cast<Bml3Core*>(c)->read(a); }
    static void wrT(void* c, uint16_t a, uint8_t d) { static_cast<Bml3Core*>(c)->write(a, d); }
    uint8_t read(uint16_t a);
    void write(uint16_t a, uint8_t d);
    uint8_t io(uint8_t off);
    void ioW(uint8_t off, uint8_t d);
    void keyboardTick();
    void render();

    bool m_mk5;
    uint8_t m_rom[0x6000];
    uint8_t m_font[0x1000];
    std::vector<uint8_t> m_kanji;
    M6809 m_cpu;
    PIA6821 m_pia;
    uint32_t m_keys[3] = {};
    bool m_break = false;
    uint8_t m_dip = 0x07;
    uint32_t m_fb[640 * 400];
    std::vector<int16_t> m_audio;
    double m_kbCarry = 0, m_cycCarry = 0;
    uint32_t m_frameNo = 0;

    struct State {
        uint8_t ram[0x10000];          // 0000-03FF, 4400-FFFF (and the RAM under the ROMs)
        uint8_t vram[0x4000], aram[0x4000];
        uint8_t ig[0x800 * 3];
        uint8_t crtc[32], crtcIndex;
        uint8_t hres, vres, attrLatch, igView, igen;
        uint8_t bankA, bankC, bankE, bankF, bankG;   // 1 = RAM reads
        uint8_t kbScancode, kbEmpty, kbIntEnabled, kbNmiDisabled, kbCounterOff;
        uint16_t kbt;
        uint8_t firqMask, firqStatus, nmi, speaker, baud;
        uint16_t kanjiAddr;
    } m_s;
};
