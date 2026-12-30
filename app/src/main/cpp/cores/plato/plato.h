// PocketPlug - PLATO terminal: 512 x 512 orange plasma screen, keyset and touch panel
// SPDX-License-Identifier: GPL-3.0-only
//
// Speaks the "PLATO ASCII" protocol of a CDC / CYBIS host over TCP, after DtCyber's web
// terminal (webterm/www/js/pterm.js, Copyright (c) 2019 Kevin Jordan, GPL-3.0).
//
// Media 0: "host:port" connects to that system (an empty path hangs up).
// Media 1: a script that signs on and starts a lesson, one command a line (see runScript);
//   a key pressed by the player ends it. Media 2: text to show while nothing is connected.
// keyEvent(code, down): sends a byte to the host: ASCII, or a function key's code (PlatoKeys).
// Analog stick 0: x, y (0..1 from the top left) touches the panel there.

#pragma once
#include "../../core_api.h"
#include <atomic>
#include <string>
#include <vector>

class PlatoCore : public Core {
public:
    PlatoCore();
    ~PlatoCore() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_fb.data(); }
    int frameWidth() const override { return 512; }
    int frameHeight() const override { return 512; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 22050; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t) override {}
    void keyEvent(int code, bool down) override;
    void setAnalog(int stick, float x, float y) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    // bit 0: connected, bit 1: connecting, bit 2: the host wants touches, bit 3: a script is running
    int mediaActivity() override;
    bool saveState(std::vector<uint8_t>&) override { return false; }   // the game runs on the host
    bool loadState(const std::vector<uint8_t>&) override { return false; }

    // bytes from the host, without the line's escapes
    void receive(uint8_t b);

private:
    enum State { TTY, TTY_ESC, PLATO, ESC, COORD, SSF, EXT, ADDRESS, ECHO, FG, BG, PAINT, GREY };
    enum Draw { NONE, ALPHA, POINT, LINE, BLOCK, LOAD_MEM, LOAD_CHARS };
    enum Mode { WRITE, ERASE, REWRITE, INVERSE };
    void enter();
    void escape(uint8_t b);
    void data(uint8_t b);
    bool word(uint8_t b);
    bool coordinate(uint8_t b);
    void putChar(uint8_t ch);
    void step(int n);
    void dot(int x, int y, bool on);
    void line(int x0, int y0, int x1, int y1);
    void paint(int chr);
    void clear();
    void send(const uint8_t* p, size_t n);
    void sendKey(int k);
    void hangUp(const char* why);
    void say(const char* s);

    std::vector<uint32_t> m_fb;
    uint32_t m_fg = 0, m_bg = 0;
    State m_state = TTY;
    Draw m_draw = NONE;
    Mode m_mode = WRITE;
    int m_set = 0, m_x = 0, m_y = 0, m_marginX = 0, m_marginY = 0, m_cx = 0, m_cy = 0;
    bool m_big = false, m_vertical = false, m_reverse = false, m_touch = false, m_highX = false;
    int m_n = 0; uint32_t m_word = 0;
    bool m_haveLast = false; int m_lastX = 0, m_lastY = 0;
    int m_addr = 0;
    uint16_t m_chars[128][8];
    int m_beep = 0; double m_beepPhase = 0;
    double m_audioAcc = 0; std::vector<int16_t> m_audio;

    int m_fd = -1; bool m_connecting = false; int m_rx = 0;
    std::vector<uint8_t> m_out;

    // the script, and the plain text the host wrote for it to look at
    void runScript();
    void note(char c);
    void key(uint8_t b);
    bool dial(const std::string& to, std::string& error);
    std::vector<std::string> m_script;
    size_t m_line = 0, m_typed = 0;
    int m_wait = 0, m_found = 0, m_idle = 0;
    std::vector<int> m_loops;
    std::string m_text;
};
