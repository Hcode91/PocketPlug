// PocketPlug - host for emulators that come as libretro cores (see third_party/libretro_api/pp_retro.h)
// SPDX-License-Identifier: GPL-3.0-or-later
//
// The picture is drawn into the top left of a frame of fixed size; mediaActivity() says how much of it is used now, and
// how wide it should look: bits 0-10 the width, 11-20 the height, 21-28 the width to height x 100. Media 0 is what the game saves.
// Inputs: libretro's joypad buttons as bits 0-15 for player 1, 16-31 for player 2 (Pad).

#pragma once
#include "../core_api.h"
#include <map>
#include <string>
#include <vector>

struct PpRetro;

class RetroHost : public Core {
public:
    enum Pad { B, Y, SELECT, START, UP, DOWN, LEFT, RIGHT, A, X, L, R, L2, R2, L3, R3 };   // bit numbers
    ~RetroHost() override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return m_fw; }
    int frameHeight() const override { return m_fh; }
    double refreshRate() const override { return m_fps; }
    int sampleRate() const override { return m_rate; }
    int audioChannels() const override { return 2; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_in = pressed; }
    void setAnalog(int stick, float x, float y) override { if (!stick) { m_touch = x <= 1; if (m_touch) { m_x = x; m_y = y; } } }
    int mediaActivity() override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

protected:
    RetroHost(const PpRetro* api, int frameW, int frameH);
    bool start(const std::string& path, const std::vector<uint8_t>* data, std::string& error);
    void stop();
    void set(const std::string& key, const std::string& value);
    std::string option(const std::string& key) const { auto i = m_options.find(key); return i == m_options.end() ? "" : i->second; }
    virtual int16_t input(unsigned port, unsigned device, unsigned index, unsigned id);
    // another of its kind was made since: the library's one machine isn't ours any more
    bool mine() const;
    void* mem(unsigned id, size_t& size) const;
    // pieces of the machine's own address space, for the cores that tell
    struct Piece { size_t start, size; const uint8_t* ptr; };
    std::vector<Piece> m_map;
    float m_x = 0, m_y = 0; bool m_touch = false;      // a light gun, -1 to 1 over the picture (setAnalog 0; x 4 = not on it)

    const PpRetro* m_api;
    std::string m_system, m_saves;     // directories, "" = none
    bool m_running = false;
    uint32_t m_in = 0;

private:
    friend struct RetroCalls;
    int m_fw, m_fh, m_w, m_h;
    double m_aspect = 0, m_baseAspect = 4 / 3.0, m_fps = 60;
    int m_rate = 44100, m_format = 0;
    bool m_changed = false;
    std::map<std::string, std::string> m_options;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    std::vector<uint8_t> m_saved;      // the save as last read or written
};
