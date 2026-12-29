// PocketPlug - English for the Epoch TV Globe (see globe_english.h)
// SPDX-License-Identifier: GPL-2.0-or-later

#include "globe_english.h"
#include "../../common/translate.h"
#include <algorithm>
#include <cstdlib>
#include <cstring>
#include <map>
#include <set>
#include <sstream>

namespace {

constexpr uint32_t PAGE = 2048, RAW = 2112, BLOCK = 64;
constexpr uint32_t FREE = 0x4400000, FREE_END = 0x5800000;                // nothing is written there
constexpr uint32_t PANELS = 0x56490, PANELS_ROOM = 10278;                 // the program's own package with the letters of the help panels
constexpr uint32_t MAGIC = 0x474b504d;                                    // "MPKG"

uint32_t le32(const uint8_t* p) { return p[0] | p[1] << 8 | p[2] << 16 | uint32_t(p[3]) << 24; }
uint32_t le16(const uint8_t* p) { return p[0] | p[1] << 8; }
void push32(std::vector<uint8_t>& d, uint32_t v) { for (int i = 0; i < 4; i++) d.push_back(uint8_t(v >> 8 * i)); }

std::vector<uint8_t> unpacked(const std::vector<uint8_t>& d)
{
    std::vector<uint8_t> o;
    size_t p = 8; int left = 0; uint8_t bits = 0;
    auto next = [&]() -> uint8_t { return p < d.size() ? d[p++] : (p++, 0); };
    auto bit = [&] { if (!left) { bits = next(); left = 8; } return bits >> --left & 1; };
    while (p <= d.size() + 4 && o.size() < 0x400000) {
        if (bit()) { o.push_back(next()); continue; }
        int len, back;
        if (bit()) {
            const int v = next() << 8, u = v | next();
            len = u & 7; back = 0x2000 - (u >> 3);
            if (len) len += 2; else { len = next(); if (!len) break; len++; }
        } else { len = bit() << 1; len |= bit(); len += 2; back = 256 - next(); }
        if (size_t(back) > o.size()) return {};
        while (len--) o.push_back(o[o.size() - size_t(back)]);
    }
    return o;
}

std::vector<uint8_t> packed(const std::vector<uint8_t>& d)
{
    std::vector<uint8_t> o(8);
    size_t flags = 0; int left = 0;
    auto bit = [&](int b) { if (!left) { flags = o.size(); o.push_back(0); left = 8; } left--; o[flags] |= uint8_t(b << left); };
    std::vector<int> head(65536, -1), prev(d.size(), -1);
    auto key = [&](size_t i) { return size_t(d[i] | d[i + 1] << 8); };
    const int n = int(d.size());
    auto note = [&](int i) { if (i + 1 < n) { const size_t k = key(size_t(i)); prev[size_t(i)] = head[k]; head[k] = i; } };
    for (int i = 0; i < n;) {
        int best = 0, back = 0;
        if (i + 1 < n) for (int c = head[key(size_t(i))], tries = 48; c >= 0 && i - c <= 0x2000 && tries; c = prev[size_t(c)], tries--) {
            int l = 0; while (l < 256 && i + l < n && d[size_t(c + l)] == d[size_t(i + l)]) l++;
            if (l > best) { best = l; back = i - c; }
        }
        if (best >= 2 && best <= 5 && back <= 256) { bit(0); bit(0); bit((best - 2) >> 1); bit((best - 2) & 1); o.push_back(uint8_t(256 - back)); }
        else if (best >= 3) {
            const int u = (0x2000 - back) << 3 | (best <= 9 ? best - 2 : 0);
            bit(0); bit(1); o.push_back(uint8_t(u >> 8)); o.push_back(uint8_t(u)); if (best > 9) o.push_back(uint8_t(best - 1));
        } else { best = 1; bit(1); o.push_back(d[size_t(i)]); }
        while (best--) note(i++);
    }
    bit(0); bit(1); o.push_back(0); o.push_back(0); o.push_back(0);
    const uint32_t w[2] = { uint32_t(o.size() - 8), uint32_t(d.size()) };
    for (size_t i = 0; i < 8; i++) o[i] = uint8_t(w[i / 4] >> 8 * (i % 4));
    return o;
}

struct Flash {
    struct Entry { uint32_t flags, hash, offset, size; std::vector<uint8_t> data; bool changed = false; };
    struct Pack { uint32_t base, slot; bool sized; std::vector<Entry> files; bool changed = false; };      // slot = its own entry in the pack around it

    uint8_t* raw; size_t size;
    std::vector<uint32_t> blocks;         // the program leaves out blocks marked bad
    std::set<uint32_t> dirty;             // 256-byte pieces whose check bytes must be made again
    uint32_t free = FREE;
    std::vector<Pack> packs;
    std::map<uint32_t, std::vector<std::pair<size_t, size_t>>> files;     // by hash: pack, entry

    Flash(uint8_t* r, size_t n) : raw(r), size(n)
    {
        for (uint32_t b = 0; size_t(b + 1) * BLOCK * RAW <= n; b++) {
            const uint8_t* o = r + size_t(b) * BLOCK * RAW + PAGE;
            if (o[0] == 0xff && o[RAW] == 0xff) blocks.push_back(b);
        }
    }
    size_t where(uint32_t a) const { const uint32_t p = a / PAGE; return p / BLOCK < blocks.size() ? (size_t(blocks[p / BLOCK]) * BLOCK + p % BLOCK) * RAW + a % PAGE : 0; }
    std::vector<uint8_t> get(uint32_t a, uint32_t n) const
    {
        std::vector<uint8_t> v(n);
        for (uint32_t i = 0; i < n;) { const uint32_t k = std::min(n - i, PAGE - (a + i) % PAGE); std::memcpy(&v[i], raw + where(a + i), k); i += k; }
        return v;
    }
    uint32_t w(uint32_t a) const { return le32(get(a, 4).data()); }
    void put(uint32_t a, const std::vector<uint8_t>& d) { for (size_t i = 0; i < d.size(); i++) { const size_t p = where(uint32_t(a + i)); raw[p] = d[i]; dirty.insert(uint32_t(p / RAW * 8 + p % RAW / 256)); } }

    // the packages, each inside another, from the one at the start
    bool open(uint32_t base, uint32_t slot, int deep)
    {
        if (deep > 6 || packs.size() > 400) return true;
        const std::vector<uint8_t> h = get(base, 16);
        const uint32_t n = le32(&h[4]);
        if (le32(&h[0]) != MAGIC || n > 4000) return false;
        const std::vector<uint8_t> d = get(base + 16, n * 16);
        Pack p { base, slot, le32(&h[8]) != 0, {}, false };
        for (uint32_t i = 0; i < n; i++) p.files.push_back({ le32(&d[i * 16]), le32(&d[i * 16 + 4]), le32(&d[i * 16 + 8]), le32(&d[i * 16 + 12]), {}, false });
        const size_t me = packs.size();
        packs.push_back(p);
        bool leaf = true;
        for (uint32_t i = 0; i < n; i++) if (p.files[i].flags == 2 && p.files[i].size > 16 && w(base + p.files[i].offset) == MAGIC) { leaf = false; open(base + p.files[i].offset, base + 16 + i * 16, deep + 1); }
        if (leaf) for (uint32_t i = 0; i < n; i++) files[p.files[i].hash].push_back({ me, i });
        return true;
    }

    std::vector<uint8_t> read(std::pair<size_t, size_t> f) const
    {
        const Pack& p = packs[f.first]; const Entry& e = p.files[f.second];
        if (e.size > 0x200000) return {};
        const std::vector<uint8_t> d = e.changed ? e.data : get(p.base + e.offset, e.size);
        return e.flags & 1 ? unpacked(d) : d;
    }
    void write(std::pair<size_t, size_t> f, const std::vector<uint8_t>& d)
    {
        Pack& p = packs[f.first]; Entry& e = p.files[f.second];
        e.data = e.flags & 1 ? packed(d) : d;
        e.changed = p.changed = true;
    }

    // each changed package is made again in the empty part of the flash
    bool store()
    {
        for (Pack& p : packs) if (p.changed) {
            std::vector<uint8_t> d, head;
            const uint32_t start = uint32_t(16 + p.files.size() * 16);
            for (Entry& e : p.files) {
                if (!e.changed) e.data = get(p.base + e.offset, e.size);
                while (d.size() % 16) d.push_back(0);
                push32(head, e.flags); push32(head, e.hash); push32(head, start + uint32_t(d.size())); push32(head, uint32_t(e.data.size()));
                d.insert(d.end(), e.data.begin(), e.data.end());
                e.data = {};
            }
            std::vector<uint8_t> all; push32(all, MAGIC); push32(all, uint32_t(p.files.size())); push32(all, p.sized ? start + uint32_t(d.size()) : 0); push32(all, 0);
            all.insert(all.end(), head.begin(), head.end()); all.insert(all.end(), d.begin(), d.end());
            if (free + all.size() > FREE_END) return false;
            uint32_t around = 0; for (const Pack& q : packs) if (p.slot >= q.base + 16 && p.slot < q.base + 16 + q.files.size() * 16) around = q.base;
            put(free, all);
            std::vector<uint8_t> at; push32(at, free - around); push32(at, uint32_t(all.size()));
            put(p.slot + 8, at);
            free = uint32_t(free + all.size() + 31) & ~31u;
        }
        checks();
        return true;
    }

    // the Hamming code of each changed 256 bytes, as the program checks (and "mends") them
    void checks()
    {
        for (uint32_t k : dirty) {
            uint8_t* page = raw + size_t(k / 8) * RAW;
            const uint8_t* b = page + k % 8 * 256;
            uint32_t rows = 0, all = 0;
            for (uint32_t i = 0; i < 256; i++) { all ^= b[i]; if (__builtin_parity(b[i])) rows ^= i; }
            uint32_t x = rows << 3, e = 0;
            for (uint32_t j = 0; j < 8; j++) if (all >> j & 1) x ^= j;
            const uint32_t odd = uint32_t(__builtin_parity(all));
            for (int n = 0; n < 11; n++) { const uint32_t hi = x >> n & 1; e |= (hi << 1 | (hi ^ odd)) << 2 * n; }
            e = ~e & 0x3fffff;
            uint8_t* o = page + PAGE + 4 + 8 * (k % 8);
            o[0] = uint8_t(e); o[1] = uint8_t(e >> 8); o[2] = uint8_t(e >> 16);
        }
        dirty.clear();
    }
};

uint32_t hashOf(const std::string& s)
{
    uint32_t v = 0;
    if (s.size() <= 4) { for (uint8_t c : s) v = v << 8 | c; return v & 0x7ffffff; }
    v = uint32_t(s.size());
    for (uint8_t c : s) { v ^= uint32_t(c) << 8; for (int i = 0; i < 8; i++) { v <<= 1; if (v & 0x4000000) v ^= 0x1201; } }
    return v & 0x7ffffff;
}

uint32_t nameOf(const std::string& s) { return s.size() > 1 && s[0] == '#' ? uint32_t(strtoul(s.c_str() + 1, nullptr, 16)) : hashOf(s); }

// how much of each pixel the text covers, 0-255
struct Mask {
    int w, h; std::vector<uint32_t> p;
    Mask(int w_, int h_) : w(w_), h(h_), p(size_t(w_) * size_t(h_), 0xff000000u) {}
    void text(const std::string& s, int size, int x, int base) { Translator::Fb f { p.data(), w, h }; Translator::draw(f, s, size, x, base, 0xffffffffu); }
    int at(int x, int y) const { return x < 0 || y < 0 || x >= w || y >= h ? 0 : int(p[size_t(y * w + x)] & 255); }
    int around(int x, int y) const
    {
        int m = 0;
        for (int j = -2; j <= 2; j++) for (int i = -2; i <= 2; i++) { const int d = i * i + j * j; if (d <= 5) m = std::max(m, at(x + i, y + j) * (d <= 2 ? 100 : 45) / 100); }
        return m;
    }
};

// where to write one line in a box: size index of the font that fits, start and baseline
struct Spot { int z, x, base; };
Spot place(const std::string& s, int x, int y, int w, int h, int size, char align)
{
    const int z = Translator::fit(s, w, h, size), tw = Translator::width(s, z);
    return { z, align == 'l' ? x : align == 'r' ? x + w - tw : x + (w - tw) / 2, y + (h + Translator::cap(z)) / 2 };
}

uint16_t c4(uint32_t rgb, int a) { return uint16_t((rgb >> 20 & 15) | (rgb >> 12 & 15) << 4 | (rgb >> 4 & 15) << 8 | a << 12); }
uint32_t mixed(uint32_t a, uint32_t b, int t, int n)
{
    uint32_t o = 0;
    for (int q = 0; q < 24; q += 8) { const int u = int(a >> q & 255), v = int(b >> q & 255); o |= uint32_t(u + (v - u) * t / n) << q; }
    return o;
}

std::vector<uint8_t> picture16(int w, int h, const uint16_t* pal, const std::vector<uint8_t>& px)
{
    std::vector<uint8_t> d(0x4c + size_t(w * h / 2));
    auto p32 = [&](size_t at, uint32_t v) { for (int i = 0; i < 4; i++) d[at + size_t(i)] = uint8_t(v >> 8 * i); };
    uint32_t tw = 8, th = 8;
    while (tw < uint32_t(w)) tw *= 2;
    while (th < uint32_t(h)) th *= 2;
    p32(0, 0x2c); p32(8, tw | th << 16); p32(12, 4); p32(16, 1); p32(28, 0x8000002c); p32(32, uint32_t(w) | uint32_t(h) << 16); p32(36, uint32_t(w * h / 2)); p32(40, 0x8000004c);
    for (size_t i = 0; i < 16; i++) { d[0x2c + i * 2] = uint8_t(pal[i]); d[0x2d + i * 2] = uint8_t(pal[i] >> 8); }
    for (size_t i = 0; i < px.size(); i++) d[0x4c + i / 2] |= uint8_t(px[i] << (i & 1 ? 4 : 0));
    return d;
}

struct Style { uint32_t ink = 0, outline = 0; bool lined = false, keep = false; int size = 13; char align = 'c'; };

// the header of a 4- or 8-bit picture
struct Pic { int w, h; uint32_t pal, px; bool alpha, wide; };
bool parse(const std::vector<uint8_t>& d, Pic& p)
{
    if (d.size() < 0x4c) return false;
    p.w = int(le16(&d[32])); p.h = int(le16(&d[34])); p.pal = le32(&d[28]) & 0xffffff; p.px = le32(&d[40]) & 0xffffff; p.alpha = le32(&d[16]) != 0;
    p.wide = p.px - p.pal > 32;
    return p.w > 0 && p.h > 0 && p.w <= 1024 && p.h <= 1024 && p.px > p.pal && p.px + size_t(p.w) * size_t(p.h) / (p.wide ? 1 : 2) <= d.size();
}

std::vector<uint8_t> label(const Pic& o, const Style& s, const std::string& text)
{
    const int pad = s.lined ? 2 : 0, z0 = Translator::fit(text, 9999, o.h - 2 * pad + 2, s.size), need = Translator::width(text, z0) + 2 * pad + 1;
    const int w = std::min(512, s.keep ? o.w : std::max(16, (need + 7) & ~7)), h = o.h;
    Mask m(w, h);
    const Spot at = place(text, pad, pad, w - 2 * pad, h - 2 * pad, s.keep ? s.size : Translator::size(z0), s.align);
    m.text(text, at.z, at.x, at.base);
    uint16_t pal[16];
    std::vector<uint8_t> px(size_t(w * h));
    if (!s.lined) {
        for (int i = 0; i < 16; i++) pal[i] = c4(s.ink, i);
        for (size_t i = 0; i < px.size(); i++) px[i] = uint8_t((m.p[i] & 255) / 17);
    } else {
        for (int i = 0; i < 5; i++) pal[i] = c4(s.outline, o.alpha ? i * 15 / 4 : 15);
        for (int i = 5; i < 16; i++) pal[i] = c4(mixed(s.outline, s.ink, i - 4, 11), 15);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            const int a = m.at(x, y), b = m.around(x, y);
            px[size_t(y * w + x)] = uint8_t(a > 24 ? 4 + a * 11 / 255 : (b * 4 + 127) / 255);
        }
    }
    return picture16(w, h, pal, px);
}

std::vector<uint8_t> button(const Pic& o, int size, uint32_t top, uint32_t bottom, uint32_t ink, const std::string& text)
{
    const int w = o.w, h = o.h, r = std::min(12, h / 3);
    uint16_t pal[16]; pal[0] = 0; pal[1] = c4(mixed(bottom, 0, 6, 10), 15);
    for (int i = 0; i < 7; i++) pal[2 + i] = c4(mixed(top, bottom, i, 6), 15);
    for (int i = 0; i < 7; i++) pal[9 + i] = c4(mixed(mixed(top, bottom, 1, 2), ink, i + 1, 7), 15);
    Mask m(w, h);
    const Spot at = place(text, 8, 2, w - 16, h - 6, size, 'c');
    m.text(text, at.z, at.x, at.base);
    std::vector<uint8_t> px(size_t(w * h));
    for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
        auto inside = [&](int in) {
            const int x0 = std::max(in + r - x, x - (w - 1 - in - r)), y0 = std::max(in + r - y, y - (h - 1 - in - r));
            if (x < in || y < in || x >= w - in || y >= h - in) return false;
            return x0 <= 0 || y0 <= 0 || x0 * x0 + y0 * y0 <= r * r;
        };
        if (!inside(0)) continue;
        const int a = m.at(x, y);
        px[size_t(y * w + x)] = uint8_t(!inside(3) ? 1 : a > 36 ? 8 + a * 7 / 255 : 2 + std::min(6, y * 7 / h));
    }
    return picture16(w, h, pal, px);
}

uint32_t rgbOf(uint32_t c, bool alpha) { return alpha ? (c & 15) * 17 << 16 | (c >> 4 & 15) * 17 << 8 | (c >> 8 & 15) * 17 : (c & 31) << 19 | (c >> 5 & 31) << 11 | (c >> 10 & 31) << 3; }

bool edit(std::vector<uint8_t>& d, const Pic& p, const std::string& ops)
{
    std::vector<uint32_t> col; std::vector<bool> solid;
    for (uint32_t i = 0; i < (p.px - p.pal) / 2; i++) { const uint32_t c = le16(&d[p.pal + i * 2]); col.push_back(rgbOf(c, p.alpha)); solid.push_back(!p.alpha || c >> 12 == 15); }
    auto get = [&](int x, int y) -> uint32_t { const size_t i = size_t(y * p.w + x); return p.wide ? d[p.px + i] : d[p.px + i / 2] >> (i & 1 ? 4 : 0) & 15u; };
    auto set = [&](int x, int y, uint32_t v) { const size_t i = size_t(y * p.w + x); if (p.wide) d[p.px + i] = uint8_t(v); else { uint8_t& b = d[p.px + i / 2]; b = uint8_t(i & 1 ? (b & 15) | v << 4 : (b & 0xf0) | v); } };
    auto in = [&](int x, int y) { return x >= 0 && y >= 0 && x < p.w && y < p.h; };
    std::map<uint32_t, uint32_t> near;
    std::istringstream all(ops); std::string op;
    while (std::getline(all, op, ';')) {
        std::istringstream s(op); char k = 0; int x, y, w, h; s >> k >> x >> y >> w >> h;
        if (!s) return false;
        if (k == 'F') {
            int sx, sy; s >> sx >> sy; if (!s || !in(sx, sy)) return false;
            const uint32_t v = get(sx, sy);
            for (int j = y; j < y + h; j++) for (int i = x; i < x + w; i++) if (in(i, j)) set(i, j, v);
            continue;
        }
        if (k == 'P') {
            int from, period; s >> from >> period; if (!s || period < 1 || !in(from + period - 1, 0)) return false;
            for (int j = y; j < y + h; j++) for (int i = x; i < x + w; i++) if (in(i, j) && (i < from || i >= from + period)) set(i, j, get(from + ((i - from) % period + period) % period, j));
            continue;
        }
        if (k != 'T' && k != 'O') return false;
        int size; char align; std::string ink, text; s >> size >> align >> ink >> std::ws; std::getline(s, text);
        while (!text.empty() && text.back() == ' ') text.pop_back();
        const uint32_t c = uint32_t(strtoul(ink.c_str(), nullptr, 16));
        std::vector<std::string> lines; { std::istringstream t(text); std::string l; while (std::getline(t, l, '/')) lines.push_back(l); }
        if (lines.empty()) return false;
        Mask m(p.w, p.h);
        const int step = h / int(lines.size());
        for (size_t i = 0; i < lines.size(); i++) { const Spot at = place(lines[i], x, y + int(i) * step, w, step, size, align); m.text(lines[i], at.z, at.x, at.base); }
        for (int j = 0; j < p.h; j++) for (int i = 0; i < p.w; i++) {
            const int a = m.at(i, j), b = k == 'O' ? m.around(i, j) : 0; if (a < 12 && b < 40) continue;
            const uint32_t want = mixed(b ? mixed(col[get(i, j)], 0xffffff, b, 255) : col[get(i, j)], c, a, 255);
            auto it = near.find(want);
            if (it == near.end()) {
                uint32_t best = 0; int bd = 1 << 30;
                for (uint32_t q = 0; q < col.size(); q++) if (solid[q]) { int e = 0; for (int b = 0; b < 24; b += 8) { const int v = int(want >> b & 255) - int(col[q] >> b & 255); e += v * v; } if (e < bd) { bd = e; best = q; } }
                it = near.emplace(want, best).first;
            }
            set(i, j, it->second);
        }
    }
    return true;
}

// the program's half-width letters lack a few that English needs; seven cells of their picture are unused
void letters(Flash& f)
{
    const char* const NEW = "QXZ'?:!";
    auto pic = f.files.find(0x28de038), tab = f.files.find(0x355ab8a);
    if (pic == f.files.end() || tab == f.files.end()) return;
    std::vector<uint8_t> d = f.read(pic->second[0]), t = f.read(tab->second[0]);
    Pic p;
    if (!parse(d, p) || p.wide || p.w != 160 || p.h != 100) return;
    std::istringstream in(std::string(t.begin(), t.end())); std::string line, out;
    for (int i = 0; std::getline(in, line); i++) {
        const char* c = i > 32 && i < 128 ? std::strchr(NEW, i) : nullptr;
        if (c && line.compare(0, 2, "0,") == 0) line = std::to_string(73 + int(c - NEW)) + line.substr(1);
        out += line; if (!in.eof()) out += '\n';
    }
    for (int k = 0; k < 7; k++) {
        const int cx = (73 + k) % 16 * 10, cy = (73 + k) / 16 * 20; const std::string s(1, NEW[k]);
        // 14 lines tall and up to 9 wide, like the others: the large font made narrower
        Mask big(24, 24); big.text(s, 0, 2, 20);
        int x0 = 24, x1 = 0;
        for (int y = 0; y < 24; y++) for (int x = 0; x < 24; x++) if (big.at(x, y) > 40) { x0 = std::min(x0, x); x1 = std::max(x1, x + 1); }
        const int cap = Translator::cap(0), wide = std::min(9, std::max(2, (x1 - x0) * 14 / cap));
        for (int y = 0; y < 20; y++) for (int x = 0; x < 10; x++) {
            int v = 0; const int ox = (10 - wide) / 2, u = x - ox, r = y - 2;
            if (u >= 0 && u < wide && r >= 0) {
                const float gx = float(x0) + (float(u) + 0.5f) * float(x1 - x0) / float(wide) - 0.5f, gy = float(20 - cap) + (float(r) + 0.5f) * float(cap) / 14.0f - 0.5f;
                const int ix = int(gx), iy = int(gy); const float fx = gx - float(ix), fy = gy - float(iy);
                v = int((float(big.at(ix, iy)) * (1 - fx) + float(big.at(ix + 1, iy)) * fx) * (1 - fy) + (float(big.at(ix, iy + 1)) * (1 - fx) + float(big.at(ix + 1, iy + 1)) * fx) * fy);
            }
            const size_t i = size_t((cy + y) * 160 + cx + x); const int n = 14 - v * 14 / 255;          // 0 = solid, 14 = nothing
            uint8_t& b = d[p.px + i / 2]; b = uint8_t(i & 1 ? (b & 15) | n << 4 : (b & 0xf0) | n);
        }
    }
    for (const auto& e : pic->second) f.write(e, d);
    for (const auto& e : tab->second) f.write(e, std::vector<uint8_t>(out.begin(), out.end()));
}

// The help panels have letters of their own: 202 cells of 20 x 20 dots, 2 bits each, and the list of the characters in them.
// The words are drawn across as many cells as they need, and the string becomes the characters of those cells.
struct Panels {
    std::vector<uint8_t> cells, chars;
    size_t used = 1;                      // the first is the space
    std::map<std::string, std::string> done;

    bool open(Flash& f)
    {
        auto a = f.files.find(0x51f2e93), b = f.files.find(0x5312437);
        if (a == f.files.end() || b == f.files.end()) return false;
        cells = f.read(a->second[0]); chars = f.read(b->second[0]);
        return cells.size() == 32 + 202 * 2 + 340 * 64 && chars.size() >= 404;
    }
    void dot(size_t c, int x, int y, int v)
    {
        const size_t px = c % 12 * 20 + size_t(x), at = 32 + 404 + (c / 12 * 20 + size_t(y)) * 64 + px / 4; const int sh = int(px % 4 ^ 1) * 2;
        cells[at] = uint8_t((cells[at] & ~(3 << sh)) | v << sh);
    }
    void clearRest() { for (size_t c = used; c < 202; c++) for (int y = 0; y < 20; y++) for (int x = 0; x < 20; x++) dot(c, x, y, 0); }

    bool write(const std::string& text, size_t room, std::string& out)
    {
        if (text.empty()) { out.assign(chars.begin(), chars.begin() + 2); return true; }
        auto it = done.find(text);
        if (it == done.end()) {
            const int z = 1, w = Translator::width(text, z) + 1, n = (w + 19) / 20;
            if (used + size_t(n) > 202) return false;
            Mask m(n * 20, 20); m.text(text, z, 0, 15);
            std::string s;
            for (int k = 0; k < n; k++, used++) {
                const size_t c = used;
                cells[32 + c * 2] = uint8_t(k < n - 1 ? 20 : w - k * 20); cells[33 + c * 2] = 0;
                for (int y = 0; y < 20; y++) for (int x = 0; x < 20; x++) dot(c, x, y, (m.at(k * 20 + x, y) + 42) / 85);
                s += char(chars[c * 2]); s += char(chars[c * 2 + 1]);
            }
            it = done.emplace(text, s).first;
        }
        out = it->second;
        return out.size() <= room;
    }
};

std::string rest(std::istringstream& s) { std::string t; s >> std::ws; std::getline(s, t); return t; }

}  // namespace

bool GlobeEnglish::apply(uint8_t* raw, size_t size, const std::string& text, std::string& error)
{
    Flash f(raw, size);
    std::map<std::string, Style> styles;
    Panels panels;
    std::istringstream all(text); std::string line; int n = 0;
    auto bad = [&](const char* why) { error = "line " + std::to_string(n) + ": " + why; return false; };
    signAt = 0; sign.clear(); strings.clear(); m_panels.clear(); missing = 0;
    while (std::getline(all, line)) {
        n++;
        if (!line.empty() && line.back() == '\r') line.pop_back();
        if (line.empty() || line[0] == '#') continue;
        std::istringstream s(line); std::string k, name; s >> k;
        if (k == "K") {
            if (f.blocks.size() < 900 || !f.open(0, 0, 0)) return bad("not the flash this was made for");
            letters(f);
            if (!panels.open(f)) return bad("not the flash this was made for");
        } else if (k == "D") {
            Style st; std::string ink, out, width; s >> name >> ink >> out >> st.size >> st.align >> width; if (!s) return bad("style");
            st.ink = uint32_t(strtoul(ink.c_str(), nullptr, 16)); st.lined = out != "-"; st.outline = uint32_t(strtoul(out.c_str(), nullptr, 16)); st.keep = width == "k";
            styles[name] = st;
        } else if (k == "M" || k == "B" || k == "E" || k == "X") {
            std::string style; if (k == "M") s >> style;
            s >> name; if (!s) return bad("file");
            auto it = f.files.find(nameOf(name));
            if (it == f.files.end()) { missing++; continue; }
            int size = 0; std::string top, bottom, ink;
            if (k == "B") { s >> size >> top >> bottom >> ink; if (!s) return bad("button"); }
            if (k == "M" && !styles.count(style)) return bad("no such style");
            const std::string what = rest(s);
            for (const auto& e : it->second) {
                std::vector<uint8_t> d = f.read(e);
                if (k == "X") {
                    std::string page(d.begin(), d.end()), item;
                    while (!page.empty() && page.back() == 0) page.pop_back();
                    std::istringstream items(what);
                    while (std::getline(items, item, '|')) {
                        const size_t q = item.find('='); if (q == std::string::npos) return bad("tag");
                        const std::string tag = item.substr(0, q), a = "<" + tag + ">", b = "</" + tag + ">";
                        const size_t i = page.find(a), j = i == std::string::npos ? i : page.find(b, i);
                        if (j != std::string::npos) page.replace(i + a.size(), j - i - a.size(), item.substr(q + 1));
                    }
                    f.write(e, std::vector<uint8_t>(page.begin(), page.end()));
                    continue;
                }
                Pic p;
                if (!parse(d, p)) continue;
                if (k == "E") { if (!edit(d, p, what)) return bad("edit"); }
                else if (k == "M") d = label(p, styles[style], what);
                else d = button(p, size, uint32_t(strtoul(top.c_str(), nullptr, 16)), uint32_t(strtoul(bottom.c_str(), nullptr, 16)), uint32_t(strtoul(ink.c_str(), nullptr, 16)), what);
                f.write(e, d);
            }
        } else if (k == "W") {
            std::string a, b; s >> a >> b; signAt = uint32_t(strtoul(a.c_str(), nullptr, 16));
            for (size_t i = 0; i + 1 < b.size(); i += 2) sign.push_back(uint8_t(strtoul(b.substr(i, 2).c_str(), nullptr, 16)));
        } else if (k == "R") {
            Str r; std::string a; s >> a >> r.room; if (!s) return bad("string"); r.at = uint32_t(strtoul(a.c_str(), nullptr, 16)); r.text = rest(s);
            if (r.text.size() > r.room) return bad("too long");
            strings.push_back(r);
        } else if (k == "S") {
            Str r; std::string a; s >> a >> r.room; if (!s) return bad("string"); r.at = uint32_t(strtoul(a.c_str(), nullptr, 16));
            if (!panels.write(rest(s), r.room, r.text)) return bad("too long");
            strings.push_back(r);
        } else return bad("unknown");
    }
    // this file is also part of the program, and that is the one it uses
    panels.clearRest();
    m_panels = packed(panels.cells);
    if (!f.store()) return bad("no room");
    return true;
}

bool GlobeEnglish::applyRam(uint8_t* ram, size_t size) const
{
    if (sign.empty() || signAt + sign.size() > size || std::memcmp(ram + signAt, sign.data(), sign.size())) return false;
    if (!m_panels.empty() && PANELS + 0x30 + PANELS_ROOM <= size && le32(ram + PANELS) == MAGIC && le32(ram + PANELS + 20) == 0x51f2e93 && m_panels.size() <= PANELS_ROOM) {
        std::memcpy(ram + PANELS + 0x30, m_panels.data(), m_panels.size());
        const uint32_t n = uint32_t(m_panels.size());
        for (int i = 0; i < 4; i++) ram[PANELS + 28 + i] = uint8_t(n >> 8 * i);
    }
    for (const Str& s : strings) if (s.at + s.room < size) { std::memset(ram + s.at, 0, s.room); std::memcpy(ram + s.at, s.text.data(), s.text.size()); if (s.text.empty()) ram[s.at] = ' '; }   // an empty one would end the program's list
    return true;
}
