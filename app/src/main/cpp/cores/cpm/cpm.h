// PocketPlug - a CP/M 2.2 computer that needs no ROMs or system disk
// SPDX-License-Identifier: GPL-2.0-or-later
//
// A Z80 with 64 KB of RAM and an 80 x 24 terminal. No maker's software is in here: the calls a program makes to the
// operating system (the BDOS at 0005 and the BIOS jump table) are answered by this code, and its files are ordinary
// files in a folder, one folder for each drive. After a program ends there is an A> prompt with the usual commands
// (DIR, TYPE, ERA, REN, SAVE, d:, names of .COM and .SUB files).
//
// The terminal understands the ADM-3A / Kaypro / TeleVideo codes and the ANSI ones together, as they hardly overlap.
// VT52 / Heath H19 has a few codes that mean something else there; a program that sends one only it has gets that one.
//
// Frame: 80 x 25 status block.
//   rows 0-23   characters: ASCII | 0x100 reverse | 0x200 bold | 0x400 underline | 0x800 dim | 0x1000 blinking
//   row 24      [0] cursor x, [1] cursor y, [2] cursor shown, [3] drive A light, [4] drive B light,
//               [5] bell count, [6] a program is running, [7] it waits for a key
// keyEvent(code, down): ASCII, sent on key down.
// mediaInsert: 0 / 1 = the folder that is drive A / B; 9 = a command line to run, as typed at the prompt.
// setOption: 0 = terminal (0 by what the program sends, 1 VT52, 2 ADM-3A + ANSI), 1 = Z80 clock in units of 100 kHz.

#pragma once
#include "../../core_api.h"
#include "../../common/z80/z80.h"
#include <cstdio>
#include <deque>
#include <map>
#include <string>
#include <vector>

class CpmCore : public Core {
public:
    CpmCore() { m_out.assign(80 * 25, 0); }
    ~CpmCore() override { closeAll(); }
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_out.data(); }
    int frameWidth() const override { return 80; }
    int frameHeight() const override { return 25; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t) override {}
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void mediaEject(int drive) override;
    int mediaActivity() override { return (m_light[0] > 0 ? 1 : 0) | (m_light[1] > 0 ? 2 : 0); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    static constexpr uint16_t BDOS = 0xf806, ALV = 0xf900, DPB = 0xfa00, DPH = 0xfa10, BIOS = 0xfe00, BIOSCODE = 0xfe80;
    static uint8_t rd(void* c, uint16_t a) { return static_cast<CpmCore*>(c)->m_s.ram[a]; }
    static void wr(void* c, uint16_t a, uint8_t d) { static_cast<CpmCore*>(c)->m_s.ram[a] = d; }
    static uint8_t in(z80*, uint8_t) { return 0xff; }
    static void out(z80*, uint8_t, uint8_t) {}

    // the operating system
    void lowMemory();
    void warmBoot();
    bool bdos();                         // false: it waits for a key
    bool bios(int fn);
    void ret(uint16_t hl);
    int key() const { return m_s.nkeys ? m_s.keys[0] : -1; }
    int takeKey();
    void echo(uint8_t c);
    int readLine(uint8_t* buf, int max);  // -1 not finished, -2 ^C at its start, else the length

    // files: a CP/M name is 8 + 3 capitals, padded with spaces
    struct Entry { std::string name, host; long size; };
    std::vector<Entry> dir(int drive);
    static bool match(const uint8_t* pattern, const std::string& name);
    int driveOf(uint16_t fcb) const;
    std::string find(int drive, const uint8_t* name, long* size = nullptr);
    FILE* file(int drive, uint16_t fcb, bool create = false);
    void closeAll();
    void closeFile(const std::string& path);
    static long record(const uint8_t* f) { return f[32] + (f[12] & 31) * 128L + (f[14] & 63) * 4096L; }
    static void setRecord(uint8_t* f, long r) { f[32] = r & 127; f[12] = r >> 7 & 31; f[14] = uint8_t(r >> 12 & 63); }
    int readRec(uint16_t fcb, long r);
    int writeRec(uint16_t fcb, long r);
    void extent(uint8_t* f, long size);
    int search(bool first);

    // the prompt
    void prompt();
    void ccp();
    void command(std::string line);
    bool program(int drive, const std::string& name, const std::string& tail);
    void say(const std::string& s);
    void typeMore();

    // the terminal
    void put(uint8_t c);
    void csi(uint8_t f);
    void clear(int r0, int c0, int r1, int c1);
    void scroll(int top, int dir);
    void lf();
    void render();

    z80 m_cpu {};
    std::vector<uint32_t> m_out;
    std::string m_folder[2];
    std::map<std::string, FILE*> m_files;
    std::vector<Entry> m_found; size_t m_foundAt = 0; long m_foundExt = 0; bool m_foundAll = false;
    std::deque<std::string> m_batch;      // lines of a .SUB file
    std::vector<uint8_t> m_text; size_t m_textAt = 0;
    int m_light[2] = {};
    uint32_t m_audioDue = 0, m_phase = 0;

    struct State {
        uint8_t ram[0x10000];
        uint8_t mode;                     // 0 the prompt, 1 a program, 2 TYPE waits at the end of a page
        uint8_t waiting;
        uint16_t dma;
        uint8_t line[256]; int32_t lineLen, lineCol;
        uint8_t keys[256]; int32_t nkeys;
        uint8_t screen[24][80]; uint16_t attr[24][80];
        int32_t cx, cy, top, bottom, saveX, saveY, cur, cursorOn;
        int32_t esc, escRow, par[8], npar, priv;
        int32_t terminal, vt52, known, clock, bell; uint32_t bells;
        double due;
    } m_s {};
};
