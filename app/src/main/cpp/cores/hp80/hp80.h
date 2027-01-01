// PocketPlug - HP-85 (1980) and HP-86B (1983), two of HP's Series 80 computers
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's hp/hp80.cpp (F. Ulivi; BSD-3-Clause): the "Capricorn" processor at 613 kHz, 32 KB of ROM with BASIC and
// further ROMs in drawers, interrupts, four timers, keyboard, beeper, and
//   HP-85: 16 KB + the 16 KB module, a screen of 32 x 16 letters or 256 x 192 dots, a tape drive (hptape.h), a thermal printer;
//   HP-86B: 128 KB behind a memory controller, 80 x 16 / 24 letters or up to 544 x 240 dots.
// Both with HP's floppy drives (amigo.h), for which the HP-85 needs the card's ROM and the Mass Storage ROM.
//
// Media 0 = a disk (LIF), a tape (.hti) or a BASIC program as text, which is typed in, and started; 2 = the same, put in only;
//   1 = the user's own tape; 4 and 5 = disks, 5 is the user's own (an empty one is formatted).
// Option 1: start again, 6: 1 = with an empty machine, 10: the phosphor (0 white / green, 1 green, 2 amber), 11: 1 = the paper stays, 12: starts the n-th BASIC program of the disk.
// Keys: row * 8 + column as in MAME; 80 SHIFT, 81 SHIFT LOCK, 82 CTRL.
#pragma once
#include "../../common/homecore.h"
#include "amigo.h"
#include "capricorn.h"
#include "hptape.h"

class Hp80Core : public HomeCore, private Capricorn::Bus {
public:
    enum Kind { HP85, HP86B };
    explicit Hp80Core(Kind k);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return m_kind == HP85 ? 256 : 640; }
    int frameHeight() const override { return m_kind == HP85 ? 192 : 240; }
    double refreshRate() const override { return m_kind == HP85 ? 9808000.0 / 2 / 312 / 256 : 12260000.0 / 784 / 261; }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    void type80(const std::string& t);                      // \r = END LINE
    static std::vector<std::string> programs(const std::vector<uint8_t>& disk);
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_ram.data(), m_ram.size() }); }

protected:
    void blocks(Blocks& b) override;
    void frame() override;
    void start() override;
    bool press(char, uint8_t*) override { return false; }

private:
    static constexpr int HZ = 613000, NONE = 10;
    uint8_t capRead(uint16_t a) override;
    void capWrite(uint16_t a, uint8_t d) override;
    uint8_t capFetch(uint16_t a) override { return a < 0x6000 ? m_sys[a] : a < 0x8000 ? optional(a) : a < 0xff00 ? ram(a) : capRead(a); }
    void capLma(bool lmard) override;
    void capOpcode(uint8_t op) override;
    uint8_t capIntack() override;
    uint8_t optional(uint16_t a) const { const auto& r = m_opt[m_s.bank]; return r.empty() ? 0xff : r[a & 0x1fff]; }
    uint8_t ram(uint16_t a) const { const size_t i = a - 0x8000u; return i < m_low ? m_ram[i] : 0xff; }
    uint8_t io(uint16_t a);
    void io(uint16_t a, uint8_t d);

    void irq(int n, bool on);
    void irqEnable(int n, bool on);
    void release(int n);
    void sortIrqs();
    void line();
    void clockTick();
    void keyboard();
    void keyCode(uint8_t c) { m_s.code = c; irq(0, true); m_s.kbFree = 0; }
    void events(int cycles);
    uint64_t videoWait() const;
    uint16_t videoLimit() const { return m_s.crtSts & 0x80 ? 0x4000 : m_s.crtSts & 0x40 ? 0x3fc0 : 0x10e0; }
    void videoDone();
    uint8_t vget(uint16_t a, uint16_t mask) const;
    void vput(uint16_t a, uint16_t mask, uint8_t d);
    uint32_t& ptr() { return m_s.mode & 4 ? m_s.ptr2 : m_s.ptr1; }
    void back() { ptr() -= m_s.mult ? m_s.disp : 1u; }
    uint8_t emc(uint16_t a);
    void emc(uint16_t a, uint8_t d);
    uint8_t printFont(uint8_t c, int column) const { return uint8_t(m_printFont[(c & 0x7f) * 8 + column] | (c >> 7)); }
    void print();
    void draw();
    bool program(const std::vector<uint8_t>& d, bool run, std::string& error);

    Kind m_kind;
    Capricorn m_cpu;
    HpTape m_tape2;
    Hp82937 m_hpib;
    uint8_t m_sys[0x6000] {}, m_font[0x500] {}, m_printFont[0x400] {};
    std::vector<uint8_t> m_opt[256], m_ram, m_video;
    size_t m_low = 0;                                       // how much of it the processor sees itself
    std::vector<uint32_t> m_frame;
    std::string m_text; size_t m_at = 0; int m_pause = 0, m_idle = 0;   // what is typed
    std::string m_first;                                    // what is typed after the start
    bool m_ownTape = false;
    int m_ink = 0;
    bool m_paperStays = false;
    struct State {
        uint64_t now, frameAt, tickAt, keyAt, busyTo, videoAt, printAt;
        double soundAt; float tone;
        uint16_t serv, en, acked; uint8_t topAcked, topPending, global;
        uint8_t held[11], was[11], code, kbFree, kbPressed, flipped, lock, dac, beep, bank, halted;
        struct Timer { uint8_t cnt[4], reg[4], on, clear, digit; } timer[4]; uint8_t timerAt;
        // HP-85 screen and printer
        uint16_t sad, bad; uint8_t crtSts, crtCtl, crtIn, crtOut, blank;
        uint8_t prtLen, prtAt, chrIn, chrOut, prtSts, prtCtl, line[192], paper[72][28]; int32_t paperAge;
        // HP-86
        uint32_t ptr1, ptr2; uint8_t disp, mult, mode, emc, lmard, readRq, runLight;
    } m_s {};
};
