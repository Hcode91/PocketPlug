// PocketPlug - Atari 8-bit computers (400 to 130XE) and the 5200 SuperSystem
// SPDX-License-Identifier: GPL-2.0-or-later
//
// The machine is Atari800 (GPL-2+, the Atari800 development team), built as
// its "libatari800" library in ./a800. This class is the glue to PocketPlug's
// Core interface. Atari800 keeps its state in globals, so only one of these
// may exist at a time.

#pragma once
#include "../../core_api.h"

class Atari800Core : public Core {
public:
    enum Model { k1200XL, k130XE, k400, k400PAL, k800, k800PAL, k600XL, k800XL, k800XLPAL, k65XE, k800XE, k5200 };
    explicit Atari800Core(Model m);
    ~Atari800Core() override;

    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return fb_.data(); }
    int frameWidth() const override { return kW; }
    int frameHeight() const override { return kH; }
    double refreshRate() const override;
    int sampleRate() const override { return kRate; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    // joystick 1: bit 0 up, 1 down, 2 left, 3 right, 4 fire
    void setInputs(uint32_t pressed) override;
    // The 5200: bit 5 the second fire button (the keypad's and it are shared by both controllers), 8-12 controller 2;
    // keys 0-11 are the keypad's 1 2 3 4 5 6 7 8 9 * 0 #, 12 START, 13 PAUSE, 14 RESET; setAnalog: the two sticks.
    void setAnalog(int stick, float x, float y) override;
    void memory(std::vector<MemRegion>& out) override;
    // keys: see Key below; 0..63 are POKEY keyboard codes
    void keyEvent(int code, bool down) override;
    // option 1: 1200XL BASIC cartridge (built-in Altirra BASIC) in / out
    void setOption(int id, int value) override;
    // drive 0: D1:, drive 1: D2:, drive 2: "load anything" (disk / program /
    // cartridge / cassette, detected from the file; the machine restarts),
    // eject 2 = pull the cartridge.
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    // bit 0: disk drive busy, bit 4 / 5: 1200XL keyboard lights L1 / L2
    int mediaActivity() override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    enum Key {
        kShift = 64, kControl = 65, kStart = 66, kSelect = 67, kOption = 68,
        kBreak = 69, kReset = 70,
    };
    static const int kW = 336, kH = 240;
    static const int kRate = 44100;

    // debugging (desktop harness)
    uint16_t pc() const;

private:
    void render();
    bool insert5200(const std::string& path, const std::vector<uint8_t>& data, std::string& error);
    int pot_[4] = { -1, -1, -1, -1 };
    int pickKey() const;
    // BASIC in the machine: built into the 130XE, a cartridge on the 1200XL
    bool basicFitted() const { return basicBuiltIn_ || basicCart_; }
    bool basicBuiltIn_ = false;
    bool basicCart_ = false;

    Model model_;
    std::vector<uint32_t> fb_;
    std::vector<int16_t> audio_;
    std::string osPath_, basicPath_;
    bool loaded_ = false;
    bool keys_[72] = {};
    std::vector<int> held_;   // most recent last
    uint32_t joy_ = 0;
    int busy_ = 0;
};
