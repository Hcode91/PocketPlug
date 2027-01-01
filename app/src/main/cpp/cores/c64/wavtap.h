// PocketPlug - a recording (.wav) of a Commodore tape turned into the .tap VICE reads
// SPDX-License-Identifier: GPL-2.0-or-later
#pragma once
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <vector>

// 8 or 16-bit PCM of any rate; the time from one falling edge of the datasette's output to the next, in eighths of the
// computer's cycles. system: 2 = C16 and Plus/4, 3 = PET
inline std::vector<uint8_t> wavToTap(const std::vector<uint8_t>& w, int system, double clock)
{
    auto le = [&](size_t o, int n) { uint32_t v = 0; for (int i = 0; i < n; i++) v |= uint32_t(w[o + size_t(i)]) << (8 * i); return v; };
    if (w.size() < 44 || std::memcmp(&w[0], "RIFF", 4) || std::memcmp(&w[8], "WAVE", 4)) return {};
    size_t data = 0, size = 0; int ch = 1, bits = 8; uint32_t rate = 0;
    for (size_t o = 12; o + 8 <= w.size();) {
        uint32_t n = le(o + 4, 4);
        if (!std::memcmp(&w[o], "fmt ", 4) && o + 24 <= w.size()) {
            int f = int(le(o + 8, 2)); ch = int(le(o + 10, 2)); rate = le(o + 12, 4); bits = int(le(o + 22, 2));
            if (f != 1 && f != 0xfffe) return {};
        }
        if (!std::memcmp(&w[o], "data", 4)) { data = o + 8; size = std::min<size_t>(n, w.size() - data); break; }
        o += 8 + size_t(n) + (n & 1);
    }
    if (!data || rate < 4000 || rate > 400000 || ch < 1 || ch > 8 || (bits != 8 && bits != 16)) return {};
    const size_t step = size_t(ch) * size_t(bits / 8), count = size / step;
    auto at = [&](size_t i) { size_t o = data + i * step; return bits == 8 ? (int(w[o]) - 128) / 128.0f : float(int16_t(le(o, 2))) / 32768.0f; };
    std::vector<uint8_t> out(20, 0);
    std::memcpy(out.data(), system == 2 ? "C16-TAPE-RAW" : "C64-TAPE-RAW", 12);
    out[12] = 1; out[13] = uint8_t(system);
    const double k = clock / rate;
    const float slow = 1.0f - std::exp(-1.0f / (float(rate) * 0.02f)), fall = std::exp(-1.0f / (float(rate) * 0.01f));
    float dc = 0, peak = 0.01f, before = 0; bool high = false; double last = 0;
    for (size_t i = 0; i < count; i++) {
        float v = -at(i); dc += (v - dc) * slow; v -= dc;
        peak = std::max(std::fabs(v), peak * fall);
        float level = std::max(peak * 0.2f, 0.01f);
        if (high && v < -level) high = false;
        else if (!high && v > level) {
            high = true;
            // where the line between the two samples crosses the level
            double t = double(i) - (v > before ? double((v - level) / (v - before)) : 0.0), cyc = (t - last) * k;
            last = t;
            long n = std::lround(cyc / 8);
            if (n > 0 && n < 256) out.push_back(uint8_t(n));
            else { uint32_t c = uint32_t(std::min(cyc, 16777215.0)); out.insert(out.end(), { 0, uint8_t(c), uint8_t(c >> 8), uint8_t(c >> 16) }); }
        }
        before = v;
    }
    uint32_t n = uint32_t(out.size() - 20);
    if (n < 1000) return {};
    for (int i = 0; i < 4; i++) out[16 + size_t(i)] = uint8_t(n >> (8 * i));
    return out;
}
