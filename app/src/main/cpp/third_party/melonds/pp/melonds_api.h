// PocketPlug - the Nintendo DS / DSi emulator melonDS behind a small interface
// SPDX-License-Identifier: GPL-3.0-or-later
//
// melonDS is built as a shared library of its own (libmelonds.so); only melonds_create() is
// visible outside it, so its SHA-1, AES, FAT and other helpers can't clash with other cores.
#pragma once
#include <cstddef>
#include <cstdint>
#include <string>
#include <vector>

namespace ppds {

struct Config {
    bool dsi = false;               // the DSi console; else the original DS
    std::string game;               // .nds / .dsi file; empty (DSi only): the DSi Menu
    std::string bios9i, bios7i;     // DSi: the two 64 KB boot ROMs
    std::string firmware;           // DSi: 128 KB; DS: optional 128 / 256 / 512 KB
    std::string bios9, bios7;       // DS: optional 4 KB / 16 KB boot ROMs (else the free replacement)
    std::string nand;               // DSi: 240 MB with nocash footer; only ever read
    std::string nickname = "Player";
    bool jit = true;
};

class Console {
public:
    virtual ~Console() {}
    virtual bool load(const Config& cfg, std::string& error) = 0;
    virtual void reset() = 0;
    /** keys: DS KEYINPUT order, 1 = pressed: A B Select Start Right Left Up Down R L X Y */
    virtual void setInput(uint32_t keys, bool touching, int x, int y, bool lidClosed) = 0;
    virtual void runFrame() = 0;
    /** 256 x 192 pixels each, 0xffRRGGBB */
    virtual const uint32_t* top() const = 0;
    virtual const uint32_t* bottom() const = 0;
    /** interleaved left / right; returns the number of pairs */
    virtual size_t readAudio(int16_t* out, size_t maxPairs) = 0;
    virtual void micInput(const int16_t* mono, size_t n) = 0;       // 47.6 kHz
    virtual void cameraFrame(const uint32_t* argb, int w, int h) = 0;
    /** 0: none, 1: the outer camera is running, 2: the inner one */
    virtual int cameraInUse() const = 0;
    virtual void setClock(int64_t localSeconds) = 0;
    /** true once after the machine was switched off by its software */
    virtual bool poweredOff() = 0;

    virtual const uint8_t* mainRam() const = 0;    // 16 MB (a DS uses the first 4)
    virtual const uint8_t* dtcm() const = 0;       // 16 KB

    /** save data: cartridge backup memory, a DSiWare title's files, or the DSi Menu's changes */
    virtual bool saveDirty() = 0;                  // changed since the last getSave(), and not being written right now
    virtual bool getSave(std::vector<uint8_t>& out) = 0;
    virtual bool setSave(const std::vector<uint8_t>& in) = 0;   // before the first frame; restarts the machine

    virtual bool saveState(std::vector<uint8_t>& out) = 0;
    virtual bool loadState(const std::vector<uint8_t>& in) = 0;
};

}

extern "C" __attribute__((visibility("default"))) ppds::Console* melonds_create();
