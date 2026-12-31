// PocketPlug - Texas Instruments SN76477 complex sound generator
// SPDX-License-Identifier: BSD-3-Clause
//
// After MAME's sound/sn76477.cpp (Zsolt Vasvari, Derrick Renaud; BSD-3-Clause), whose measured voltages and
// times these are. Give it the parts around it, then the pins; next() is one sample at `rate`.
#pragma once
#include <algorithm>
#include <cmath>
#include <cstdint>

class SN76477 {
public:
    struct Parts { double noiseClockR, noiseFilterR, noiseFilterC, decayR, attackC, attackR, ampR, feedbackR, vcoC, vcoR, slfC, slfR, shotC, shotR; };
    struct State {
        double shot, slf, vco, noise, ad, vcoVolts;
        uint32_t rng, noiseCount;
        uint8_t enable, vcoMode, mixer, envelope, shotOn, slfOut, vcoOut, alt, real, filtered;     // enable: 1 = silent
    } s {};

    void setParts(const Parts& p, double rate)
    {
        m_rate = rate;
        m_shotUp = 2.5 / (0.8024 * p.shotR * p.shotC + 0.002079) / rate; m_shotDown = 2.5 / (854.7 * p.shotC + 0.00001795) / rate;
        m_slfUp = 2.04 / (0.5885 * p.slfR * p.slfC + 0.0013) / rate; m_slfDown = 2.04 / (0.5413 * p.slfR * p.slfC + 0.001343) / rate;
        m_vco = 1.28 * (VMAX - VMIN) / (p.vcoR * p.vcoC) / rate;
        m_noiseHz = uint32_t(339100000 * std::pow(p.noiseClockR, -0.8849));
        m_noiseUp = 5 / (0.1571 * p.noiseFilterR * p.noiseFilterC + 0.0000143) / rate; m_noiseDown = 5 / (0.1331 * p.noiseFilterR * p.noiseFilterC + 0.00001734) / rate;
        m_adUp = 4.44 / (p.attackR * p.attackC) / rate; m_adDown = 4.44 / (p.decayR * p.attackC) / rate;
        m_peak = 3.818 * (p.feedbackR / p.ampR) + 0.03;
        s.slf = s.vco = VMIN; s.enable = 1;
    }
    void enable(int silent) { if (silent != s.enable) { s.enable = uint8_t(silent); if (!silent) { s.ad = 0; s.shotOn = 1; } } }

    // -1 .. 1
    double next()
    {
        s.shot = s.shotOn ? std::min(s.shot + m_shotUp, 2.5) : std::max(s.shot - m_shotDown, 0.0);
        if (s.shot >= 2.5) s.shotOn = 0;
        s.slf = s.slfOut ? std::max(s.slf - m_slfDown, 0.33) : std::min(s.slf + m_slfUp, 2.37);
        if (s.slf >= 2.37) s.slfOut = 1; else if (s.slf <= 0.33) s.slfOut = 0;
        double top = (s.vcoMode ? s.slf : s.vcoVolts) + 0.35;
        s.vco = s.vcoOut ? std::max(s.vco - m_vco, VMIN) : std::min(s.vco + m_vco, top);
        if (s.vco >= top) { if (!s.vcoOut) s.alt ^= 1; s.vcoOut = 1; } else if (s.vco <= VMIN) s.vcoOut = 0;
        while (s.noiseCount <= m_noiseHz) {
            s.noiseCount += uint32_t(m_rate);
            uint32_t b = (s.rng & 0x1000001f) == 0 ? 1 : (s.rng >> 28 ^ s.rng) & 1;
            s.rng = s.rng >> 1 | b << 30; s.real = uint8_t(b);
        }
        s.noiseCount -= m_noiseHz;
        s.noise = s.real ? std::min(s.noise + m_noiseUp, 5.0) : std::max(s.noise - m_noiseDown, 0.0);
        if (s.noise >= 3.35) s.filtered = 0; else if (s.noise <= 0.74) s.filtered = 1;
        bool up = s.envelope == 0 ? s.vcoOut : s.envelope == 1 ? s.shotOn : s.envelope == 2 ? true : s.vcoOut && s.alt;
        s.ad = up ? std::min(s.ad + m_adUp, 4.44) : std::max(s.ad - m_adDown, 0.0);
        if (s.enable || s.vco > VMAX) return 0;
        static const uint8_t use[8] = { 1, 2, 4, 5, 6, 7, 3, 0 };       // VCO, SLF, noise
        int m = use[s.mixer & 7], in = s.vcoOut | s.slfOut << 1 | s.filtered << 2;
        double g = s.ad < 1.0 ? 0.03 * std::max(0.0, s.ad - 0.8) : std::min(1.0, 0.08 + (s.ad - 1.0) * 0.268);
        double v = m && (in & m) == m ? std::min(m_peak * g, 0.94) : -std::min(m_peak * g * 0.84, 1.855);
        return v / 1.855;
    }
private:
    static constexpr double VMIN = 0.33, VMAX = 2.72;
    double m_rate = 44100, m_shotUp = 0, m_shotDown = 0, m_slfUp = 0, m_slfDown = 0, m_vco = 0, m_noiseUp = 0, m_noiseDown = 0, m_adUp = 0, m_adDown = 0, m_peak = 0;
    uint32_t m_noiseHz = 0;
};
