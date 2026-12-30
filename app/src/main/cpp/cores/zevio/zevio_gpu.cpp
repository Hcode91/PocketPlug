// PocketPlug - ZEVIO graphics (see zevio_gpu.h)
// SPDX-License-Identifier: GPL-2.0-or-later

#include "zevio_gpu.h"
#include <algorithm>
#include <cmath>

namespace zevio {

float fromHalf(uint32_t h)
{
    static const std::vector<float> table = [] {
        std::vector<float> t(0x10000);
        for (uint32_t i = 0; i < 0x10000; i++) {
            const int e = i >> 9 & 63;
            const float v = e ? std::ldexp(1.f + float(i & 511) / 512.f, e - 31) : 0.f;
            t[i] = i & 0x8000 ? -v : v;
        }
        return t;
    }();
    return table[h & 0xffff];
}

uint32_t toHalf(float f)
{
    const uint32_t v = asBits(f), sign = v >> 16 & 0x8000;
    const int e = int(v >> 23 & 255) - 127 + 31;
    if (e <= 0) return sign;
    if (e > 63) return sign | 0x7fff;
    return sign | uint32_t(e) << 9 | (v >> 14 & 511);
}

void Gpu::reset()
{
    s = State();
    s.reg[3] = 1023u << 12 | 1023;
    for (int i = 0; i < 3; i++) s.half[0x3c + i] = s.half[0x40 + 4 * i] = s.half[0x50 + 4 * i] = 0x3e00;
    std::fill(depth.begin(), depth.end(), 0.f);
    apply();
}

void Gpu::apply()
{
    auto H = [&](int i) { return fromHalf(s.half[i]); };
    for (int i = 0; i < 9; i++) { m_m[i] = H(0x40 + i); m_vm[i] = H(0x50 + i); }
    for (int i = 0; i < 3; i++) { m_t[i] = H(0x4c + i); m_vt[i] = H(0x5c + i); m_sc[i] = H(0x3c + i); m_amb[i] = float(s.half[0x70] >> 5 * i & 31) / 31.f; }
    m_f[0] = H(0x78); m_f[1] = H(0x79);
    for (int l = 0; l < 3; l++) for (int i = 0; i < 3; i++) { m_l[l][i] = H(0x60 + 4 * l + i); m_lc[l][i] = float(s.half[0x6c + l] >> 5 * i & 31) / 31.f; }
    m_ox = int(s.reg[1] & 0xfff); m_oy = int(s.reg[1] >> 12);
    m_x0 = int(s.reg[2] & 0xfff); m_y0 = int(s.reg[2] >> 12);
    m_x1 = std::min(PITCH - 1, int(s.reg[3] & 0xfff)); m_y1 = std::min(DEPTH_LINES - 1, int(s.reg[3] >> 12));
}

void Gpu::view(float x, float y, float z, Vtx& o) const
{
    x *= m_sc[0]; y *= m_sc[1]; z *= m_sc[2];
    float p[3], q[3];
    for (int i = 0; i < 3; i++) p[i] = m_m[i * 3] * x + m_m[i * 3 + 1] * y + m_m[i * 3 + 2] * z + m_t[i];
    for (int i = 0; i < 3; i++) q[i] = m_vm[i * 3] * p[0] + m_vm[i * 3 + 1] * p[1] + m_vm[i * 3 + 2] * p[2] + m_vt[i];
    o.x = q[0]; o.y = q[1]; o.z = q[2]; o.w = 1;
}

void Gpu::light(float x, float y, float z, float* c) const
{
    float n[3];
    for (int i = 0; i < 3; i++) n[i] = m_m[i * 3] * x + m_m[i * 3 + 1] * y + m_m[i * 3 + 2] * z;
    for (int k = 0; k < 3; k++) c[k] = m_amb[k];
    for (int l = 0; l < 3; l++) {
        const float d = n[0] * m_l[l][0] + n[1] * m_l[l][1] + n[2] * m_l[l][2];
        if (d > 0) for (int k = 0; k < 3; k++) c[k] += d * m_lc[l][k];
    }
    for (int k = 0; k < 3; k++) c[k] = std::min(1.f, c[k]);
}

void Gpu::project(Vtx& v) const
{
    v.w = 1.f / v.z;
    v.x = float(m_ox) + m_f[0] * v.x * v.w;
    v.y = float(m_oy) + m_f[1] * v.y * v.w;
}

void Gpu::tri(const Vtx& a, const Vtx& b, const Vtx& c)
{
    if (!m_space) { fill(a, b, c); return; }
    constexpr float NEAR = .1f;
    const Vtx* in[3] = { &a, &b, &c };
    Vtx o[4];
    int n = 0;
    for (int i = 0; i < 3; i++) {
        const Vtx &p = *in[i], &q = *in[(i + 1) % 3];
        const bool P = p.z >= NEAR, Q = q.z >= NEAR;
        if (P) o[n++] = p;
        if (P != Q) {
            const float t = (NEAR - p.z) / (q.z - p.z);
            Vtx& m = o[n++];
            m.x = p.x + (q.x - p.x) * t; m.y = p.y + (q.y - p.y) * t; m.z = NEAR; m.w = 1;
            m.u = p.u + (q.u - p.u) * t; m.v = p.v + (q.v - p.v) * t;
            for (int k = 0; k < 3; k++) m.c[k] = p.c[k] + (q.c[k] - p.c[k]) * t;
        }
    }
    for (int i = 0; i < n; i++) project(o[i]);
    for (int i = 2; i < n; i++) fill(o[0], o[i - 1], o[i]);
}

void Gpu::fill(const Vtx& a, const Vtx& b, const Vtx& c, bool box)
{
    const float d = (b.x - a.x) * (c.y - a.y) - (c.x - a.x) * (b.y - a.y);
    if (!(std::fabs(d) > 1e-6f)) return;
    const float lox = std::min({ a.x, b.x, c.x }), hix = std::max({ a.x, b.x, c.x }), loy = std::min({ a.y, b.y, c.y }), hiy = std::max({ a.y, b.y, c.y });
    if (!(lox < 4096 && hix > -4096 && loy < 4096 && hiy > -4096)) return;
    const int X0 = std::max(m_x0, int(std::floor(std::max(lox, -1.f)))), X1 = std::min(m_x1, int(std::ceil(std::min(hix, 4096.f))));
    const int Y0 = std::max(m_y0, int(std::floor(std::max(loy, -1.f)))), Y1 = std::min(m_y1, int(std::ceil(std::min(hiy, 4096.f))));
    if (X0 > X1 || Y0 > Y1) return;
    const float id = 1.f / d;

    // barycentric weights are linear: w = base + x * dx
    const float dx1 = (c.y - a.y) * id, dx2 = -(b.y - a.y) * id, dx0 = -dx1 - dx2;
    const float dy1 = -(c.x - a.x) * id, dy2 = (b.x - a.x) * id, dy0 = -dy1 - dy2;
    const bool ztest = m_space && (s.reg[4] & 0x10), textured = m_textured, persp = m_space || a.w != b.w || b.w != c.w;
    const uint32_t tr = s.reg[6];
    const Tex t = { int(tr & 7) + 3, int(tr >> 3 & 7) + 3, int(s.reg[7] & 0xfff), int(s.reg[7] >> 12), int(s.reg[16] & 0xfff), int(s.reg[16] >> 12), int(tr >> 9 & 3), (tr & 0x100) != 0, (tr & 0x20000) != 0 };
    const float tw = float(1 << t.wl), th = float(1 << t.hl);
    const int mu = (1 << t.wl) - 1, mv = (1 << t.hl) - 1;
    const bool add = ((s.reg[8] & 0x42) == 2 || (s.reg[8] & 6) == 6) && !(textured && t.alpha), sub = (s.reg[8] & 10) == 10 && !add && !(textured && t.alpha);      // glows add their light, shadows take it away
    const int whole = int(256.f * m_fade);
    const uint16_t* pal = m_vram + size_t(t.py % LINES) * PITCH;

    struct Attr { float u, v, w, r, g, b; };
    auto at = [&](const Vtx& q) { return Attr { q.u * tw * q.w, q.v * th * q.w, q.w, q.c[0] * q.w, q.c[1] * q.w, q.c[2] * q.w }; };
    const Attr A = at(a), B = at(b), C = at(c);
#define STEP(f) (A.f * dx0 + B.f * dx1 + C.f * dx2)
    const Attr dA = { STEP(u), STEP(v), STEP(w), STEP(r), STEP(g), STEP(b) };
#undef STEP
    for (int y = Y0; y <= Y1; y++) {
        const float px = float(X0) + .5f - a.x, py = float(y) + .5f - a.y;
        const float w1 = px * dx1 + py * dy1, w2 = px * dx2 + py * dy2, w0 = 1.f + px * dx0 + py * dy0;
        // the span where all three weights are at least 0
        float lo = 0, hi = float(X1 - X0);
        auto clip = [&](float w, float dw) {
            if (dw > 0) lo = std::max(lo, -w / dw);
            else if (dw < 0) hi = std::min(hi, -w / dw);
            else if (w < 0) hi = -1;
        };
        if (box) {
            if (w1 + dx1 * hi < 0 && w1 < 0) continue;
            if (w2 < 0 || w2 >= 1) continue;
            clip(w1, dx1); clip(1.f - w1, -dx1);
        } else { clip(w0, dx0); clip(w1, dx1); clip(w2, dx2); }
        if (!(lo <= hi)) continue;
        // a pixel right on an edge two triangles share belongs to the one on its right
        const int n0 = int(std::ceil(lo - .001f)), n1 = hi >= float(X1 - X0) ? X1 - X0 : int(std::floor(hi - .001f));
        if (n0 > n1) continue;
#define BASE(f) (w0 * A.f + w1 * B.f + w2 * C.f + float(n0) * dA.f)
        float u = BASE(u), v = BASE(v), w = BASE(w), r = BASE(r), g = BASE(g), bl = BASE(b);
#undef BASE
        uint16_t* out = m_vram + size_t(y) * PITCH + X0;
        float* z = depth.data() + size_t(y) * PITCH + X0;
        for (int n = n0; n <= n1; n++, u += dA.u, v += dA.v, w += dA.w, r += dA.r, g += dA.g, bl += dA.b) {
            if (ztest && w < z[n]) continue;
            const float k = persp ? 1.f / w : 1.f / a.w;
            int R, G, Bl, al = whole;
            if (textured) {
                const int tx = int(std::floor(u * k + .001f)) & mu, ty = int(std::floor(v * k + .001f)) & mv;
                const uint16_t* row = m_vram + size_t((t.by + ty) % LINES) * PITCH;
                uint32_t q, index = 1;
                if (t.fmt == 1) { q = row[(t.bx + (tx >> 1)) & 1023]; index = tx & 1 ? q >> 8 : q & 255; q = pal[(t.px + int(index)) & 1023]; }
                else if (t.fmt == 2) { q = row[(t.bx + (tx >> 2)) & 1023]; index = q >> 4 * (tx & 3) & 15; q = pal[(t.px + int(index)) & 1023]; }
                else q = row[(t.bx + tx) & 1023];
                float R0, G0, B0;
                if (t.alpha) {
                    al = int(q >> 12);
                    if (!al) continue;
                    al = al * 256 / 15;
                    if (m_fade < 1) al = int(float(al) * m_fade);
                    R0 = float(q & 15) * (31.f / 15.f); G0 = float(q >> 4 & 15) * (31.f / 15.f); B0 = float(q >> 8 & 15) * (31.f / 15.f);
                } else {
                    if ((q & 0x8000) && !(t.solid && index && q != 0x801f)) continue;      // a solid picture has holes only where its first colour or the key colour (pure red) is
                    R0 = float(q & 31); G0 = float(q >> 5 & 31); B0 = float(q >> 10 & 31);
                }
                R = int(r * k * R0 + .5f); G = int(g * k * G0 + .5f); Bl = int(bl * k * B0 + .5f);
            } else {
                R = int(r * k * 31.f + .5f); G = int(g * k * 31.f + .5f); Bl = int(bl * k * 31.f + .5f);
            }
            if (ztest) z[n] = w;
            const uint32_t o = out[n];
            if (add) { R += int(o & 31); G += int(o >> 5 & 31); Bl += int(o >> 10 & 31); }
            else if (sub) { R = int(o & 31) - R; G = int(o >> 5 & 31) - G; Bl = int(o >> 10 & 31) - Bl; }
            R = std::min(31, std::max(0, R)); G = std::min(31, std::max(0, G)); Bl = std::min(31, std::max(0, Bl));
            if (al < 256) {
                const int r0 = int(o & 31), g0 = int(o >> 5 & 31), b0 = int(o >> 10 & 31);
                R = r0 + (((R - r0) * al + 128) >> 8); G = g0 + (((G - g0) * al + 128) >> 8); Bl = b0 + (((Bl - b0) * al + 128) >> 8);
            }
            out[n] = uint16_t(R | G << 5 | Bl << 10);
        }
    }
}

void Gpu::prim(int kind, const std::vector<Vtx>& v)
{
    if (kind == 0) for (size_t i = 2; i < v.size(); i++) tri(v[i - 2], v[i - 1], v[i]);
    else if (kind == 1 || kind == 4) for (size_t i = 2; i < v.size(); i += 3) tri(v[i - 2], v[i - 1], v[i]);
    else if (kind == 2) for (size_t i = 2; i < v.size(); i++) tri(v[0], v[i - 1], v[i]);
}

// C0 strip, C1 triangles, C2 fan: z, x | y, [u | v], [colour], [-] for each corner
void Gpu::poly(uint32_t cmd, uint32_t& p)
{
    const int t = int(cmd >> 16 & 255), size = 3 + ((t & 5) == 5 ? 1 : 0) + (t & 8 ? 1 : 0);
    const uint32_t end = p + (cmd & 0xffff) * 4;
    m_textured = t & 1; m_space = s.mode & 0x8000;
    // register 13 is the blender's constant: nothing without blending (register 8), and a picture with transparency is faded
    // by it, not darkened
    float tint[3], top = 0;
    for (int i = 0; i < 3; i++) { tint[i] = s.reg[8] ? float(s.reg[13] >> 8 * i & 255) / 255.f : 1.f; top = std::max(top, tint[i]); }
    m_fade = (s.reg[8] & 0x40) || (m_textured && (s.reg[6] & 0x100)) ? std::min(1.f, top * (255.f / 252.f)) : 1.f;
    if (m_fade < 1) for (float& c : tint) c = top > 0 ? c / top : 0;
    m_v.clear();
    for (uint32_t q = p; q + uint32_t(size) * 4 <= end && word(q) != 0xff000000; q += uint32_t(size) * 4) {
        Vtx o {};
        const float z = num(word(q)), x = num(word(q + 4)), y = num(word(q + 4) >> 16);
        uint32_t j = q + 8;
        if (t & 1) { o.u = num(word(j)); o.v = num(word(j) >> 16); j += 4; }
        for (int i = 0; i < 3; i++) o.c[i] = tint[i];
        if ((t & 4) || !(t & 1)) for (int i = 0; i < 3; i++) o.c[i] *= float(word(j) >> 8 * i & 255) / (t & 1 ? 127.5f : 255.f);
        if (m_space) view(x, y, z, o);
        else { o.x = float(m_ox) + x; o.y = float(m_oy) + y; o.z = z; o.w = z != 0 ? 1.f / z : 1.f; }
        m_v.push_back(o);
    }
    p = end;
    if (cmd >> 24 == 0xc0 && !m_space && m_v.size() == 4 && m_v[0].y == m_v[1].y && m_v[2].y == m_v[3].y && m_v[0].x == m_v[2].x && m_v[1].x == m_v[3].x) { fill(m_v[0], m_v[1], m_v[2], true); return; }
    prim(int(cmd >> 24) - 0xc0, m_v);
}

// 40 strip, 44 triangles, layout 30: position, normal and texture place in eight floats; layout 70: 16-bit numbers of the words in
// the table of 0A where such corners start; layout 18: position, texture place and a 555 colour, without light
void Gpu::model(uint32_t cmd, uint32_t& p)
{
    const uint32_t n = cmd & 0xffff;
    m_textured = m_space = true; m_fade = 1;
    m_v.clear();
    const bool indexed = cmd >> 16 & 0x40, lit = cmd >> 16 & 0x20;
    for (uint32_t i = 0; i < n; i++) {
        Vtx o {};
        const uint32_t q = indexed ? s.table + (word(p + i / 2 * 4) >> 16 * (i & 1) & 0xffff) * 4 : p + i * 16;
        const uint32_t a = word(q), b = word(q + 4), d = word(q + 8), g = word(q + 12);
        view(num(a), num(a >> 16), num(b), o);
        if (lit) { o.u = num(g); o.v = num(g >> 16); }
        else { o.u = num(d); o.v = num(d >> 16); for (int k = 0; k < 3; k++) o.c[k] = float(g >> 5 * k & 31) / 31.f; }
        if (lit) light(num(b >> 16), num(d), num(d >> 16), o.c);
        m_v.push_back(o);
    }
    p += indexed ? (n + 1) / 2 * 4 : n * 16;
    prim(int(cmd >> 24) - 0x40, m_v);
}

// 6F, layout B0: turns and moves corners (position and normal) and writes them to the place set by 0C - a figure's limbs, which
// numbered models then put together
void Gpu::transform(uint32_t cmd, uint32_t& p)
{
    const uint32_t n = cmd & 0xffff;
    for (uint32_t i = 0; i < n; i++, p += 16) {
        const uint32_t a = word(p), b = word(p + 4), d = word(p + 8), g = word(p + 12);
        const float x = num(a) * m_sc[0], y = num(a >> 16) * m_sc[1], z = num(b) * m_sc[2], nx = num(b >> 16), ny = num(d), nz = num(d >> 16);
        float o[6];
        for (int k = 0; k < 3; k++) {
            o[k] = m_m[k * 3] * x + m_m[k * 3 + 1] * y + m_m[k * 3 + 2] * z + m_t[k];
            o[k + 3] = m_m[k * 3] * nx + m_m[k * 3 + 1] * ny + m_m[k * 3 + 2] * nz;
        }
        const uint32_t w[4] = { toHalf(o[0]) | toHalf(o[1]) << 16, toHalf(o[2]) | toHalf(o[3]) << 16, toHalf(o[4]) | toHalf(o[5]) << 16, g };
        std::memcpy(m_ram + ((s.outTo + i * 16) & m_mask & ~15u), w, 16);
    }
}

void Gpu::upload(uint32_t from, uint32_t count)
{
    const int all = s.upW * s.upH;
    for (uint32_t i = 0; i < (s.up32 ? count : count * 2) && s.upN < all; i++, s.upN++) {
        uint16_t& d = m_vram[size_t((s.upY + s.upN / s.upW) % LINES) * PITCH + size_t((s.upX + s.upN % s.upW) & 1023)];
        if (s.up32) { const uint32_t c = word(from + i * 4); d = uint16_t((c >> 3 & 31) | (c >> 11 & 31) << 5 | (c >> 19 & 31) << 10); }
        else std::memcpy(&d, m_ram + ((from + i * 2) & m_mask & ~1u), 2);
    }
}

uint32_t Gpu::run(uint32_t p)
{
    struct Frame { uint32_t p, end; };
    std::vector<Frame> st;
    uint32_t end = 0, token = 0;
    for (int n = 0; n < 400000; n++) {
        while (end && p >= end) { if (st.empty()) return token; p = st.back().p; end = st.back().end; st.pop_back(); }
        const uint32_t c = word(p), op = c >> 24;
        p += 4;
        if (op == 0x14) { token = c & 0xffff; if ((c & 0xff00) == 0xfd00) return token; }
        else if (op == 4) { if (st.empty()) return token; p = st.back().p; end = st.back().end; st.pop_back(); }
        else if (op == 8 || op == 9) {
            const uint32_t a = word(p), b = op == 8 ? word(p + 4) : 0;
            p += op == 8 ? 8 : 4;
            if (st.size() > 32) return token;
            st.push_back({ p, end }); p = a; end = b;
        }
        else if (op == 0x0a) { s.table = word(p); p += 4; }
        else if (op == 0x0c) { s.outTo = word(p); p += 4; }
        else if (op == 0x6f) { if ((c >> 16 & 0xff) != 0xb0) return token; transform(c, p); }
        else if (op == 0x1e) s.mode = c & 0xffffff;
        else if ((op & 0xf6) == 0x20) {                                     // registers, as 16-bit or as ordinary floats
            const uint32_t i = (c >> 16 & 255) | (op & 1) << 8, k = c & 0xffff;
            if (op & 8) for (uint32_t j = 0; j < k; j++, p += 4) {
                const uint32_t v = word(p), low = i & 0xff;
                s.half[(i + j) & 0x1ff] = uint16_t(low >= 0x6c && low < 0x73 ? v : toHalf(asFloat(v)));
            } else {
                for (uint32_t j = 0; j < k; j++) s.half[(i + j) & 0x1ff] = uint16_t(word(p + j / 2 * 4) >> 16 * (j & 1));
                p += (k + 1) / 2 * 4;
            }
            apply();
        }
        else if (op == 0xd0 || op == 0xd8) {                                // an upload: D0 halfwords as they are, D8 24-bit colours
            const uint32_t d = word(p), z = word(p + 4);
            p += 8;
            s.up32 = op == 0xd8;
            s.upX = int(d & 0xffff); s.upY = int(d >> 16); s.upW = std::max(1, int(z & 0xffff)); s.upH = int(z >> 16); s.upN = 0;
        }
        else if (op == 0x0e) { const uint32_t a = word(p); p += 4; upload(a, c & 0xffffff); }
        else if (op == 0xd3) {                                              // fills a box
            const uint32_t d = word(p), z = word(p + 4), v = word(p + 8), w = std::min(z & 0xffff, 1024u), x0 = d & 1023;
            p += 12;
            for (uint32_t y = d >> 16; y < (d >> 16) + (z >> 16) && y < uint32_t(LINES); y++) for (uint32_t x = x0; x < x0 + w && x < 1024; x++) {
                m_vram[size_t(y) * PITCH + x] = uint16_t(v);
            }
        }
        else if (op == 0x96) std::fill(depth.begin(), depth.end(), 0.f);      // forgets the depths
        else if (op >= 0x80 && op < 0xa0) {
            if (op >= 0x8f && op <= 0x94) s.reg[16] = c & 0xffffff;
            else s.reg[op - 0x80] = c & 0xffffff;
            if (op <= 0x83) apply();
        }
        else if (op >= 0xc0 && op <= 0xc4) poly(c, p);
        else if (op >= 0x40 && op < 0x48) { if ((c >> 16 & 0xbf) != 0x30 && (c >> 16 & 0xbf) != 0x18) return token; model(c, p); }
    }
    return token;
}

}
