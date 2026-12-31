// PocketPlug - a cassette as the times between its edges, with WAV files in and out
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Used by the computers whose tape input is a comparator: Alice 32 / 90, Apple I, ABC 80.
#pragma once
#include <algorithm>
#include <cstdint>
#include <cstring>
#include <fstream>
#include <iterator>
#include <string>
#include <vector>

class TapeWave {
public:
    static constexpr uint32_t UNIT = 10000000;          // tenths of a microsecond
    std::vector<uint32_t> len;                          // level 0, 1, 0, 1 ...
    bool dirty = false;

    bool empty() const { return len.empty(); }
    void clear() { len.clear(); dirty = false; }
    void add(uint32_t t) { len.push_back(t); }
    // no edge for this long
    void silence(uint32_t t) { if (len.empty()) len.push_back(t); else len.back() += t; }
    int endLevel() const { return len.size() & 1 ? 0 : 1; }

    static std::vector<uint8_t> file(const std::string& path)
    {
        std::ifstream f(path, std::ios::binary);
        return { std::istreambuf_iterator<char>(f), {} };
    }

    static bool isWav(const std::vector<uint8_t>& d) { return d.size() > 44 && !std::memcmp(d.data(), "RIFF", 4) && !std::memcmp(&d[8], "WAVE", 4); }

    bool fromWav(const std::vector<uint8_t>& d, std::string& error)
    {
        auto u32 = [&](size_t p) { return uint32_t(d[p] | d[p + 1] << 8 | d[p + 2] << 16) | uint32_t(d[p + 3]) << 24; };
        clear();
        if (!isWav(d)) { error = "Not a WAV recording"; return false; }
        int ch = 0, bits = 0; uint32_t rate = 0; size_t data = 0, size = 0;
        for (size_t p = 12; p + 8 <= d.size();) {
            uint32_t n = u32(p + 4);
            if (!std::memcmp(&d[p], "fmt ", 4) && p + 24 <= d.size()) {
                if ((d[p + 8] | d[p + 9] << 8) != 1) { error = "Only plain (PCM) WAV recordings work"; return false; }
                ch = d[p + 10] | d[p + 11] << 8; rate = u32(p + 12); bits = d[p + 22] | d[p + 23] << 8;
            }
            if (!std::memcmp(&d[p], "data", 4)) { data = p + 8; size = std::min<size_t>(n, d.size() - data); break; }
            p += 8 + size_t(n) + (n & 1);
        }
        if (!data || ch < 1 || ch > 2 || rate < 4000 || rate > 200000 || (bits != 8 && bits != 16)) { error = "This WAV recording can't be read"; return false; }
        size_t frame = size_t(ch * bits / 8), n = size / frame;
        // follow the middle of the wave and ask for a little swing past it, so that hiss makes no edges
        auto at = [&](size_t i) { size_t p = data + i * frame; return bits == 8 ? (d[p] - 128) * 256 : int(int16_t(d[p] | d[p + 1] << 8)); };
        int peak = 1; for (size_t i = 0; i < n; i++) peak = std::max(peak, std::abs(at(i)));
        double mid = 0, step = double(UNIT) / rate, t = 0; int level = 0, h = std::max(peak / 40, 260), prev = 0;
        for (size_t i = 0; i < n; i++) {
            int v = at(i); mid += (v - mid) * 0.002;
            double y = v - mid;
            t += step;
            if (level ? y < -h : y > h) {
                double back = std::abs(v - prev) > 0 ? std::min(1.0, std::max(0.0, y / (v - prev))) * step : 0;   // where it crossed the middle
                double l = std::max(1.0, t - back);
                len.push_back(uint32_t(l)); t -= uint32_t(l); level ^= 1;
            }
            prev = v;
        }
        len.push_back(uint32_t(t) + UNIT);
        return len.size() > 100 || (error = "Nothing recorded on it", false);
    }

    bool toWav(const std::string& path)
    {
        const uint32_t rate = 22050;
        std::vector<uint8_t> o;
        double t = 0; int level = 0; double step = double(UNIT) / rate;
        // the last half wave gets its end, as it does when a recorder comes to rest
        std::vector<uint32_t> all = len;
        all.push_back(5000); all.push_back(UNIT / 4); all.push_back(UNIT / 4);
        for (uint32_t l : all) {
            uint32_t left = std::min<uint32_t>(l, UNIT * 4);
            for (t += left; t >= step; t -= step) o.push_back(level ? 208 : 48);
            level ^= 1;
        }
        std::ofstream f(path, std::ios::binary);
        auto w32 = [&](uint32_t v) { char b[4] = { char(v), char(v >> 8), char(v >> 16), char(v >> 24) }; f.write(b, 4); };
        f.write("RIFF", 4); w32(uint32_t(o.size() + 36)); f.write("WAVEfmt ", 8); w32(16); w32(0x00010001); w32(rate); w32(rate); w32(0x00080001);
        f.write("data", 4); w32(uint32_t(o.size())); f.write(reinterpret_cast<const char*>(o.data()), long(o.size()));
        if (!f.good()) return false;
        dirty = false;
        return true;
    }
};

// Where the head is. It only moves while the computer is looking at the tape, so nothing is missed.
struct TapeHead {
    uint32_t at = 0, into = 0;
    void rewind() { at = into = 0; }
    int level(const TapeWave& t) const { return at < t.len.size() ? int(at & 1) : 0; }
    bool atEnd(const TapeWave& t) const { return at >= t.len.size(); }
    void move(const TapeWave& t, uint32_t d)
    {
        while (at < t.len.size()) {
            uint32_t left = t.len[at] - std::min(into, t.len[at]);
            if (d < left) { into += d; return; }
            d -= left; at++; into = 0;
        }
    }
    int percent(const TapeWave& t) const { return t.len.empty() ? 0 : int(uint64_t(std::min<size_t>(at, t.len.size())) * 100 / t.len.size()); }
};
