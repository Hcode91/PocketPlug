// PocketPlug - General Instrument AY-3-8910 programmable sound generator
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Three square-wave tone channels (12-bit periods, counted at clock / 16), a
// 17-bit LFSR noise source (5-bit period), the mixer, the 16-level volume or
// the shared envelope (16-bit period, counted at clock / 256, the eight
// shapes of register 13), and the two 8-bit I/O ports. clock() advances one
// input clock and returns the mixed output (0 .. 3.0, about 1.0 per channel).

#pragma once
#include <cstdint>
#include <cstring>
#include <functional>

class Ay8910 {
public:
    std::function<uint8_t()> inA = [] { return uint8_t(0xff); }, inB = [] { return uint8_t(0xff); };
    std::function<void(uint8_t)> outA = [](uint8_t) {}, outB = [](uint8_t) {};

    struct State {
        uint8_t regs[16];
        uint8_t latch;
        uint16_t toneCnt[3];
        uint8_t toneOut[3];
        uint16_t noiseCnt;
        uint32_t lfsr;
        uint8_t noiseOut;
        uint32_t envCnt;
        uint8_t envStep, envHold, envAlt, envAttack, envHolding;
        uint8_t prescale;           // counts input clocks: 16 per tone / noise step
        uint16_t envPrescale;
    } s;

    Ay8910() { reset(); }

    void reset()
    {
        std::memset(&s, 0, sizeof(s));
        s.lfsr = 1;
        s.regs[7] = 0xff;
        startEnvelope();
    }

    void address(uint8_t a) { s.latch = a & 0x0f; }

    void write(uint8_t d)
    {
        static const uint8_t mask[16] = { 0xff, 0x0f, 0xff, 0x0f, 0xff, 0x0f, 0x1f, 0xff, 0x1f, 0x1f, 0x1f, 0xff, 0xff, 0x0f, 0xff, 0xff };
        uint8_t r = s.latch;
        s.regs[r] = d & mask[r];
        if (r == 13) startEnvelope();
        if (r == 14 && (s.regs[7] & 0x40)) outA(s.regs[14]);
        if (r == 15 && (s.regs[7] & 0x80)) outB(s.regs[15]);
        if (r == 7) { if (d & 0x40) outA(s.regs[14]); if (d & 0x80) outB(s.regs[15]); }
    }

    uint8_t read()
    {
        uint8_t r = s.latch;
        if (r == 14) return (s.regs[7] & 0x40) ? s.regs[14] : inA();
        if (r == 15) return (s.regs[7] & 0x80) ? s.regs[15] : inB();
        return s.regs[r];
    }

    float clock()
    {
        if (++s.prescale >= 8) {
            // tone and noise counters toggle every period x 8 clocks (a full wave = period x 16)
            s.prescale = 0;
            for (int c = 0; c < 3; c++) {
                uint16_t per = uint16_t(s.regs[c * 2] | (s.regs[c * 2 + 1] << 8));
                if (per == 0) per = 1;
                if (++s.toneCnt[c] >= per) { s.toneCnt[c] = 0; s.toneOut[c] ^= 1; }
            }
            uint16_t np = s.regs[6] ? s.regs[6] : 1;
            if (++s.noiseCnt >= uint16_t(np * 2)) {
                s.noiseCnt = 0;
                uint32_t bit = (s.lfsr ^ (s.lfsr >> 3)) & 1;
                s.lfsr = (s.lfsr >> 1) | (bit << 16);
                s.noiseOut = uint8_t(s.lfsr & 1);
            }
        }
        if (++s.envPrescale >= 8) {
            s.envPrescale = 0;
            uint32_t ep = uint32_t(s.regs[11] | (s.regs[12] << 8));
            if (ep == 0) ep = 1;
            if (++s.envCnt >= ep * 2) { s.envCnt = 0; stepEnvelope(); }
        }
        static const float vol[16] = { 0.0f, 0.0137f, 0.0205f, 0.0291f, 0.0423f, 0.0618f, 0.0847f, 0.1369f,
                                       0.1691f, 0.2647f, 0.3527f, 0.4499f, 0.5704f, 0.6873f, 0.8482f, 1.0f };
        uint8_t env = uint8_t(s.envAttack ? s.envStep : 15 - s.envStep);
        float out = 0;
        uint8_t mix = s.regs[7];
        for (int c = 0; c < 3; c++) {
            bool t = (mix >> c & 1) || s.toneOut[c];
            bool n = (mix >> (c + 3) & 1) || s.noiseOut;
            if (t && n) {
                uint8_t a = s.regs[8 + c];
                out += (a & 0x10) ? vol[env] : vol[a & 0x0f];
            }
        }
        return out;
    }

private:
    void startEnvelope()
    {
        uint8_t shape = s.regs[13];
        s.envAttack = (shape & 4) ? 1 : 0;
        if (!(shape & 8)) { s.envHold = 1; s.envAlt = s.envAttack; }
        else { s.envHold = shape & 1; s.envAlt = (shape >> 1) & 1; }
        s.envStep = 0;
        s.envHolding = 0;
        s.envCnt = 0;
    }

    void stepEnvelope()
    {
        if (s.envHolding) return;
        if (s.envStep < 15) { s.envStep++; return; }
        // end of a ramp
        if (s.envHold) {
            if (s.envAlt) s.envAttack ^= 1;
            s.envHolding = 1;
            s.envStep = 15;
            // continue = 0 shapes end at 0: attack = 0 there means the level holds at 0
            if (!(s.regs[13] & 8)) { s.envAttack = 0; }
            return;
        }
        if (s.envAlt) s.envAttack ^= 1;
        s.envStep = 0;
    }
};
