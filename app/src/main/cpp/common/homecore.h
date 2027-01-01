// PocketPlug - what the simple home computers with a tape recorder share
// SPDX-License-Identifier: BSD-3-Clause
//
// Two tapes (0 = the game's, 1 = the one it saves to), typing for the user, tapes as fast as the phone goes, sound and
// save states. Used by the Jupiter Ace, Galaksija, Aquarius, Sorcerer, Dragon and FM-7.
//
// Media 0 = a program, loaded and started by itself; 1 = the tape it saves to (.wav); 2 = as 0 but the machine goes on.
// Option 1: start the tape again; 2: tape in the recorder, 0 = the game's, 1 = yours; 3: rewind; 4: 1 = tapes as fast as
//   it goes; 6: 1 = start with an empty machine.
// mediaActivity: 1 tape running, 2 recording, 4 a disk drive, how far the tape is << 8.
#pragma once
#include "../core_api.h"
#include "tapewave.h"
#include <chrono>
#include <utility>

class HomeCore : public Core {
public:
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override
    {
        size_t n = std::min(maxSamples, m_audio.size());
        std::copy_n(m_audio.begin(), n, out); m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
        return n;
    }
    void setInputs(uint32_t in) override { m_in = in; }
    void setOption(int id, int value) override
    {
        if (id == 1) start();
        else if (id == 2) h.deck = uint8_t(value & 1);
        else if (id == 3) h.head[h.deck].rewind();
        else if (id == 4) m_fast = value != 0;
        else if (id == 6) m_quiet = value != 0;
    }
    bool mediaSave(int drive, const std::string& path) override { return drive == 1 && m_tape[1].dirty && h.writing > 100 && m_tape[1].toWav(path); }
    void mediaEject(int drive) override { if (drive < 2) { m_tape[drive == 1].clear(); h.head[drive == 1].rewind(); } }
    int mediaActivity() override { return (h.running < 25 ? 1 : 0) | (h.writing < 25 ? 2 : 0) | h.head[h.deck].percent(m_tape[h.deck]) << 8; }

    void runFrame() override
    {
        oneFrame();
        if (!m_fast) return;
        auto t0 = std::chrono::steady_clock::now();
        size_t keep = m_audio.size();
        while ((h.running < 3 || h.writing < 3) && std::chrono::steady_clock::now() - t0 < std::chrono::milliseconds(12)) oneFrame();
        m_audio.resize(std::min(keep, m_audio.size()));
    }

    bool saveState(std::vector<uint8_t>& out) override
    {
        out.assign(m_mark, m_mark + 4);
        Blocks b; blocks(b); b.push_back({ &h, sizeof(h) });
        for (auto& x : b) { auto p = static_cast<const uint8_t*>(x.first); out.insert(out.end(), p, p + x.second); }
        return true;
    }
    bool loadState(const std::vector<uint8_t>& in) override
    {
        Blocks b; blocks(b); b.push_back({ &h, sizeof(h) });
        size_t n = 4; for (auto& x : b) n += x.second;
        if (in.size() != n || std::memcmp(in.data(), m_mark, 4)) return false;
        uint8_t keys[16]; std::memcpy(keys, h.keys, 16);
        n = 4; for (auto& x : b) { std::memcpy(x.first, &in[n], x.second); n += x.second; }
        std::memcpy(h.keys, keys, 16); m_audio.clear();
        loaded();
        return true;
    }

protected:
    using Blocks = std::vector<std::pair<void*, size_t>>;
    explicit HomeCore(const char* mark) { std::memcpy(m_mark, mark, 4); h.running = h.writing = 1000; }
    virtual void blocks(Blocks& b) = 0;             // what a save state holds
    virtual void loaded() {}                        // pointers to be set again
    virtual void frame() = 0;
    virtual void start() = 0;
    virtual bool press(char c, uint8_t* rows) = 0;  // the keys for a character
    virtual bool ready() { return true; }           // BASIC waits for a command

    // keeps what the user holds and where the tapes are
    void fresh()
    {
        Common n {}; std::memcpy(n.keys, h.keys, 16); n.head[0] = h.head[0]; n.head[1] = h.head[1]; n.deck = h.deck;
        n.running = n.writing = 1000; h = n;
    }
    void key(int code, bool down)
    {
        if (code < 0 || code > 127) return;
        uint8_t b = uint8_t(1 << (code & 7));
        if (down) h.keys[code >> 3] |= b; else h.keys[code >> 3] &= uint8_t(~b);
    }
    uint8_t row(int i) const { return h.keys[i] | h.typed[i]; }

    // text: characters, \x01 = until the tape has stopped, \x02 n = n * 5 frames, \x03 = until ready()
    void type(const std::string& text, int wait)
    {
        size_t n = std::min(text.size(), sizeof(h.command) - 1);
        std::memset(h.command, 0, sizeof(h.command)); std::memcpy(h.command, text.data(), n);
        h.length = int32_t(n); h.at = 0; h.phase = 0; h.wait = wait; h.tapeIdle = 0;
    }
    void typing()
    {
        if (h.at >= h.length) return;
        std::memset(h.typed, 0, sizeof(h.typed));
        if (h.wait > 0) { h.wait--; return; }
        char c = h.command[h.at];
        if (c == 1) {
            bool moved = h.head[h.deck].at != h.seen;
            if (h.running < 12) { h.tapeIdle = 0; return; }
            if (++h.tapeIdle < (moved ? 14 : 400)) return;
            h.seen = h.head[h.deck].at; h.tapeIdle = 0; h.at++; h.wait = 10; return;
        }
        if (c == 3) { if (ready()) { h.tapeIdle = 0; h.at++; h.wait = 10; } else if (++h.tapeIdle > 1500) h.at = h.length; return; }
        if (c == 2) { h.wait = uint8_t(h.command[h.at + 1]) * 5; h.at += 2; return; }
        if (h.phase < m_hold) press(c, h.typed);
        else if (h.at + 1 < h.length) {                 // the next one's SHIFT goes down before its key
            press(h.command[h.at + 1], h.typed);
            for (int i = 0; i < 16; i++) h.typed[i] &= m_mods[i];
        }
        if (++h.phase >= m_hold * 2) { h.phase = 0; h.at++; if (c == '\r') h.wait = 10; }
    }
    void clockFrame() { typing(); if (h.running < 1000) h.running++; if (h.writing < 1000) h.writing++; h.flash++; }

    // the tape only moves while the computer looks at it: where the keys are read at the same place, many times in a row
    int tapeLevel(uint64_t now, double clock, int often = 0)
    {
        uint64_t d = now - h.tapeRead; h.tapeRead = now;
        const TapeWave& t = m_tape[h.deck]; TapeHead& p = h.head[h.deck];
        if (d > 20000 || (often && d > 400 && h.streak < often)) h.streak = 0;
        if (!t.empty() && d <= 20000 && (!often || ++h.streak > often)) { p.move(t, uint32_t(double(d) * (TapeWave::UNIT / clock))); if (!p.atEnd(t)) h.running = 0; }
        return p.level(t);
    }
    void tapeOut(int level, uint64_t now, double clock)
    {
        TapeWave& t = m_tape[1];
        double d = double(now - h.tapeWritten) * (TapeWave::UNIT / clock);
        h.tapeWritten = now; h.writing = 0;
        if (d > TapeWave::UNIT / 4) { t.silence(TapeWave::UNIT / 2); if (t.endLevel() == level) t.add(1000); return; }
        t.add(uint32_t(d)); t.dirty = true;
    }

    // one input clock's worth of sound, every so often a sample of it
    void mix(float v, double per)
    {
        h.sum += v;
        if ((h.audioAcc += 1) < per) return;
        h.audioAcc -= per;
        float a = float(h.sum / per), o = a - h.hpIn + 0.995f * h.hpOut;
        h.hpIn = a; h.hpOut = o; h.sum = 0;
        if (m_audio.size() < 44100) m_audio.push_back(int16_t(std::clamp(o, -32000.f, 32000.f)));
    }

    struct Common {
        uint8_t keys[16], typed[16], deck;
        char command[200];
        int32_t length, at, phase, wait, tapeIdle, running, writing, flash, streak;
        uint32_t seen;
        uint64_t tapeRead, tapeWritten, audioAt;
        double audioAcc, sum, cycles;
        float hpIn, hpOut;
        TapeHead head[2];
    } h {};
    uint32_t m_in = 0;
    bool m_fast = true, m_quiet = false;
    int m_hold = 4;
    uint8_t m_mods[16] {};                          // which keys are SHIFT and the like
    TapeWave m_tape[2];
    std::vector<int16_t> m_audio;

private:
    void oneFrame() { clockFrame(); frame(); }
    char m_mark[4];
};
