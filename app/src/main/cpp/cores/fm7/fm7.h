// PocketPlug - Fujitsu FM-7 (1982) and FM77AV (1985)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's fujitsu/fm7.cpp and fm7_v.cpp (Barry Rodewald; BSD-3-Clause):
//   two 68B09s, one for the programs and one for the picture, talking through 128 bytes; 640 x 200 points in eight colours,
//   on the FM77AV also 320 x 200 in 4096 and a chip that draws lines; an AY-3-8913 and the YM2203 (on the FM-7 its FM sound
//   card), an MB8877 with two drives, tapes, and the Kanji ROM.
//
// Media 0 and 2 = a tape (.t77 .wav), 1 = the tape it saves to, 4 and 5 = disks (.d77 .d88).
// Options, lights: see common/homecore.h. Option 7: 1 = start in DOS mode instead of BASIC's; 9: 1 = a direction let go presses
//   5, which stops most games' heroes (the keyboard never tells that a key is up); 20 and 21 = which disk of a file with several.
// Keys: the number in keys.inc; 96 = CTRL, 97 = SHIFT, 99 = CAP, 100 = GRAPH, 101 = kana; 128 = RESET.
// Inputs: left, right, up, down, buttons 1 and 2 in bits 0-5: the keypad's 4 6 8 2, SPACE and RETURN, and the joystick on the
//   sound chip's port; player 2's joystick in 8-13.
#pragma once
#include "../../common/ay8910.h"
#include "../../common/d88fdc.h"
#include "../../common/homecore.h"
#include "../../common/m6809.h"
#include "../../common/ymfm/ymfm_opn.h"

class Fm7Core : public HomeCore {
public:
    explicit Fm7Core(bool av);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return 640; }
    int frameHeight() const override { return 400; }
    double refreshRate() const override { return 16128000.0 / 1024 / 262; }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    int mediaActivity() override { return HomeCore::mediaActivity() | (m_fdc.light() ? 4 : 0); }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.main, sizeof(m_s.main) }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

protected:
    void blocks(Blocks& b) override;
    void loaded() override { m_opn.invalidate_caches(); }
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;
    bool ready() override;

private:
    static constexpr double CLOCK = 1794000, SUB = 2016000;
    struct Opn : ymfm::ymfm_interface {
        Fm7Core* c;
        explicit Opn(Fm7Core* p) : c(p) {}
        void ymfm_set_timer(uint32_t t, int32_t d) override { c->m_s.timer[t & 1] = d < 0 ? -1 : int32_t(d * (CLOCK / 1228800)); }
        void expired(int t) { m_engine->engine_timer_expired(uint32_t(t)); }
        void ymfm_update_irq(bool on) override { c->m_s.opnIrq = on; c->lines(); }
        uint8_t ymfm_external_read(ymfm::access_class, uint32_t a) override { return a ? 0xff : c->stick(); }
        void ymfm_external_write(ymfm::access_class, uint32_t a, uint8_t d) override { if (a) c->m_s.joySelect = d; }
    };
    static uint8_t mr(void* c, uint16_t a) { return static_cast<Fm7Core*>(c)->mainRead(a); }
    static void mw(void* c, uint16_t a, uint8_t d) { static_cast<Fm7Core*>(c)->mainWrite(a, d); }
    static uint8_t sr(void* c, uint16_t a) { return static_cast<Fm7Core*>(c)->subRead(a); }
    static void sw(void* c, uint16_t a, uint8_t d) { static_cast<Fm7Core*>(c)->subWrite(a, d); }
    uint8_t mainRead(uint16_t a);
    void mainWrite(uint16_t a, uint8_t d);
    uint32_t place(uint16_t a) const;
    uint8_t ioRead(int r);
    void ioWrite(int r, uint8_t d);
    uint8_t subRead(uint16_t a);
    void subWrite(uint16_t a, uint8_t d);
    uint8_t vram(uint16_t a, int write);
    int spot(uint32_t a) const;
    void alu(uint32_t a);
    void drawLine();
    void encoder(uint8_t d);
    void chip(int select, bool opn);
    uint8_t stick() const;
    void lines();
    void send(uint16_t code);
    void keys();
    void audioTo(uint64_t t);
    void line(int y);

    const bool m_av;
    M6809 m_main, m_sub;
    Ay8910 m_ay;
    Opn m_host;
    ymfm::ym2203 m_opn;
    D88Fdc m_fdc;
    D88Disk m_disk[2];
    std::vector<uint8_t> m_file[2];
    int m_which[2] {};
    std::vector<uint8_t> m_basic, m_init, m_boot, m_subC, m_subA, m_subB, m_cg, m_kanji;
    std::vector<uint32_t> m_frame;
    std::string m_script;
    bool m_dosMode = false, m_stop = true;
    int m_opnDiv = 0;
    float m_ayOut = 0;
    struct State {
        uint8_t main[0x30000];                  // FM77AV: 00000 extended, 10000 (20000) more, 20000 (30000) the usual 64 KB. FM-7: 20000
        uint8_t vram[0x18000], sub[0x2000], shared[0x80], resident[0x400], vectors[16];
        uint8_t basic, initRom, mmr[8][16], segment, window, mode;
        uint8_t irqMask, timerIrq, keyIrq, attn, breakKey, breakIrq, opnIrq, tapeMotor, tapeOut, speaker, beep;
        uint8_t halt, busy, cancel, crt, page, showPage, fine, nmiMask, mode320, subBank, cg, wasReset, multi;
        uint16_t offset[2], kanji, code, analogAt, analog[4096];
        uint8_t pal[8], psgSelect, psgData, joySelect;
        uint8_t aCmd, aColour, aMask, aCompare[8], aResult, aOff, aTile[3]; uint16_t aAddr, aStyle, aX0, aY0, aX1, aY1; int32_t aBusy;
        uint8_t eBuf[16], eAt, eLeft, eGot, eLatch, scanMode;
        uint8_t held[14], pad; int32_t repeatKey, repeatLeft, repeatDelay, repeatRate;
        int32_t beepLeft, y, timer[2], vsync; double timerLeft, nmiLeft, subAhead, opnAcc, beepAt; float opnOut;
        uint64_t now; uint8_t yen;
    } m_s {};
};
