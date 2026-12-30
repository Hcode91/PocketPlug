// PocketPlug - ZEVIO graphics: display list interpreter and software 3D
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Worked out from the program of the Epoch TV Globe; no documentation of this chip is public. Video memory is 8 MB of main RAM,
// 1024 halfwords to a line; both picture buffers, the textures and the palettes live there. Colours are 555 with red lowest.
//
// Numbers in the lists are 16-bit floats of the chip's own kind: sign, 6 bits of exponent (bias 31), 9 bits of fraction.

#pragma once
#include <cstdint>
#include <cstring>
#include <vector>

namespace zevio {

float fromHalf(uint32_t h);
uint32_t toHalf(float f);
inline float asFloat(uint32_t v) { float f; std::memcpy(&f, &v, 4); return f; }
inline uint32_t asBits(float f) { uint32_t v; std::memcpy(&v, &f, 4); return v; }

class Gpu {
public:
    static constexpr int PITCH = 1024, LINES = 4096, DEPTH_LINES = 720;

    void attach(uint8_t* ram, uint32_t mask, uint32_t vram) { m_ram = ram; m_mask = mask; m_vram = reinterpret_cast<uint16_t*>(ram + vram); }
    void reset();
    uint32_t run(uint32_t list);              // draws a list, returns its closing token

    struct State {                            // everything a save state needs besides the RAM
        uint32_t reg[32];
        uint16_t half[0x200];
        uint32_t mode;
        int32_t upX, upY, upW, upH, upN;
        uint32_t up32;
        uint32_t table;                       // the corners that numbered models use
        uint32_t outTo;                       // where turned corners go
    } s {};
    void refresh() { apply(); }               // after a state was loaded
    std::vector<float> depth = std::vector<float>(size_t(PITCH) * DEPTH_LINES);

private:
    struct Vtx { float x, y, z, w, u, v, c[3]; };
    struct Tex { int wl, hl, bx, by, px, py, fmt; bool alpha, solid; };

    uint32_t word(uint32_t a) const { uint32_t v; std::memcpy(&v, m_ram + (a & m_mask & ~3u), 4); return v; }
    float num(uint32_t v) const { return fromHalf(v & 0xffff); }
    void apply();
    void view(float x, float y, float z, Vtx& o) const;
    void light(float x, float y, float z, float* c) const;
    void project(Vtx& v) const;
    void prim(int kind, const std::vector<Vtx>& v);
    void tri(const Vtx& a, const Vtx& b, const Vtx& c);
    void fill(const Vtx& a, const Vtx& b, const Vtx& c, bool box = false);
    void poly(uint32_t cmd, uint32_t& p);
    void model(uint32_t cmd, uint32_t& p);
    void transform(uint32_t cmd, uint32_t& p);
    void upload(uint32_t from, uint32_t count);

    uint8_t* m_ram = nullptr;
    uint32_t m_mask = 0;
    uint16_t* m_vram = nullptr;
    std::vector<Vtx> m_v;
    bool m_textured = false, m_space = false;
    float m_fade = 1;
    int m_x0 = 0, m_y0 = 0, m_x1 = 1023, m_y1 = 1023, m_ox = 0, m_oy = 0;
    float m_m[9] = {}, m_t[3] = {}, m_vm[9] = {}, m_vt[3] = {}, m_f[2] = {}, m_sc[3] = {}, m_l[3][3] = {}, m_lc[3][3] = {}, m_amb[3] = {};
};

}
