// PocketPlug - see translate.h
// SPDX-License-Identifier: GPL-2.0-or-later
#include "translate.h"
#include "translate_font.h"
#include <algorithm>
#include <cstdlib>
#include <sstream>

namespace {
inline int lum(uint32_t p) { return (int(p >> 16 & 255) * 77 + int(p >> 8 & 255) * 151 + int(p & 255) * 28) >> 8; }
inline uint32_t rgb(uint32_t p) { return p & 0xffffff; }
inline bool grey(uint32_t p) { int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255; return std::max({ r, g, b }) - std::min({ r, g, b }) <= 12; }
inline bool brown(uint32_t p) { return int(p >> 16 & 255) > int(p >> 8 & 255) + 10; }   // what lies on a board, not its text
inline void hash(uint32_t& h, uint32_t v) { h = (h ^ v) * 16777619u; }
std::string trim(const std::string& s) { size_t a = s.find_first_not_of(" \t\r"), b = s.find_last_not_of(" \t\r"); return a == std::string::npos ? "" : s.substr(a, b - a + 1); }
std::vector<std::string> split(const std::string& s)
{
    std::vector<std::string> r; std::stringstream ss(s); std::string p;
    while (std::getline(ss, p, '/')) r.push_back(trim(p));
    return r;
}
}

bool Translator::parse(const std::string& text, std::string& error)
{
    std::stringstream in(text); std::string line; int n = 0;
    while (std::getline(in, line)) {
        n++; line = trim(line);
        if (line.empty() || line[0] == '#') continue;
        std::stringstream s(line); std::string key; s >> key;
        bool ok = false;
        if (key == "pointer") { std::string a; ok = bool(s >> a); m_pointer = int(strtol(a.c_str(), nullptr, 16)); }
        else if (key == "board") {
            Board b{}; ok = bool(s >> b.x0 >> b.y0 >> b.x1 >> b.y1 >> b.l2 >> b.y2);
            int x, y; char c; while (s >> x >> c >> y) b.probes.push_back({ x, y });
            ok = ok && !b.probes.empty(); m_boards.push_back(b);
        } else if (key == "at") {
            std::string a, rest; int l = 0; ok = bool(s >> a >> l); std::getline(s, rest);
            m_captions[uint16_t(strtol(a.c_str(), nullptr, 16))] = { l, split(trim(rest)) }; ok = ok && !trim(rest).empty();
        } else if (key == "slot") {
            Slot t{ 0, 0, 0, 0, 99 }; ok = bool(s >> t.x0 >> t.y0 >> t.x1 >> t.y1); int z; if (s >> z) t.size = z; m_slots.push_back(t);
        } else if (key == "word") {
            std::string a, rest; ok = bool(s >> a); std::getline(s, rest); rest = trim(rest);
            m_words[uint32_t(strtoul(a.c_str(), nullptr, 16))] = rest; ok = ok && !rest.empty();
        }
        if (!ok) { error = "translation line " + std::to_string(n) + ": " + line; return false; }
    }
    return true;
}

int Translator::width(const std::string& s, int z)
{
    int w = 0; for (unsigned char c : s) if (c >= 32 && c < 127) w += TF_ADV[z][c - 32]; return w;
}

// the largest size (index into TF_SIZE, big to small) that fits, or the smallest
int Translator::fit(const std::string& s, int w, int h, int most)
{
    for (int z = 0; z < TF_SIZES; z++) if (TF_SIZE[z] <= most && TF_CAP[z] + 2 <= h && width(s, z) <= w) return z;
    return TF_SIZES - 1;
}

// y = the baseline
void Translator::draw(const Fb& f, const std::string& s, int z, int x, int y, uint32_t ink)
{
    for (unsigned char c : s) {
        if (c < 32 || c >= 127) continue;
        const TfGlyph& g = TF_GLYPH[z][c - 32];
        for (int j = 0; j < g.h; j++) for (int i = 0; i < g.w; i++) {
            int k = j * g.w + i, a = TF_BITS[g.at + k / 2] >> (k & 1 ? 0 : 4) & 15;
            int px = x + g.dx + i, py = y + g.dy + j;
            if (!a || px < 0 || py < 0 || px >= f.w || py >= f.h) continue;
            uint32_t& d = f.p[py * f.w + px]; uint32_t o = 0xff000000u;
            for (int q = 0; q < 24; q += 8) { int b = d >> q & 255, t = ink >> q & 255; o |= uint32_t(b + (t - b) * a / 15) << q; }
            d = o;
        }
        x += TF_ADV[z][c - 32];
    }
}

void Translator::caption(const Fb& f, Board& b, uint16_t addr)
{
    if (b.x1 > f.w || b.y2 > f.h) return;
    uint32_t bg = rgb(f.p[b.probes[0].second * f.w + b.probes[0].first]);
    for (auto& q : b.probes) if (rgb(f.p[q.second * f.w + q.first]) != bg) return;
    // the first line's ink
    int lb = lum(bg), best = 0; uint32_t ink = bg;
    for (int y = b.y0; y < b.y1; y++) for (int x = b.x0; x < b.x1; x++) { uint32_t p = rgb(f.p[y * f.w + x]); int d = abs(lum(p) - lb); if (d > best && grey(p)) { best = d; ink = p; } }
    if (best < 10) { b.seen = 0; return; }
    uint32_t h = 2166136261u; int n = 0;
    for (int y = b.y0; y < b.y1; y++) for (int x = b.x0; x < b.x1; x++) if (abs(lum(f.p[y * f.w + x]) - lb) * 2 > best) { hash(h, uint32_t(y << 9 | x)); n++; }
    if (n < 12 || n > (b.x1 - b.x0) * (b.y1 - b.y0) / 2) { b.seen = 0; return; }
    // the pointer moves on a little before the old caption has faded out: the same picture keeps its meaning
    if (h != b.seen) { b.seen = h; b.addr = addr; }
    auto it = m_captions.find(b.addr);
    if (it == m_captions.end()) return;
    const Caption& c = it->second;
    int two = std::max(c.lines, int(c.text.size()));
    for (int y = b.y0; y < (c.lines > 1 ? b.y2 : b.y1); y++) for (int x = b.x0; x < b.x1; x++) { uint32_t& p = f.p[y * f.w + x]; if (rgb(p) != bg && !brown(p)) p = 0xff000000u | bg; }
    // one size for both lines
    int z = 0; for (auto& t : c.text) z = std::max(z, fit(t, b.x1 - b.x0 - 4, b.y1 - b.y0, 99));
    for (size_t i = 0; i < c.text.size() && i < 2; i++) {
        int y0 = i ? b.l2 : b.y0, y1 = i ? b.y2 : b.y1;
        draw(f, c.text[i], z, b.x0 + 2, y0 + (y1 - y0 + TF_CAP[z]) / 2 - (i && two > 1 ? 1 : 0), ink);
    }
}

void Translator::word(const Fb& f, const Slot& s)
{
    if (s.x1 > f.w || s.y1 > f.h) return;
    int w = s.x1 - s.x0, hh = s.y1 - s.y0;
    auto at = [&](int x, int y) -> uint32_t& { return f.p[(s.y0 + y) * f.w + s.x0 + x]; };
    // the ground: the commonest colour round the slot's rim
    uint32_t bg = 0; int c = 0;
    auto vote = [&](uint32_t p) { p = rgb(p); if (!c) { bg = p; c = 1; } else c += p == bg ? 1 : -1; };
    for (int x = 0; x < w; x++) { vote(at(x, 0)); vote(at(x, hh - 1)); }
    for (int y = 0; y < hh; y++) { vote(at(0, y)); vote(at(w - 1, y)); }
    c = 0; int lb = lum(bg), best = 0;
    for (int y = 0; y < hh; y++) for (int x = 0; x < w; x++) { uint32_t p = rgb(at(x, y)); if (p == bg) c++; else best = std::max(best, abs(lum(p) - lb)); }
    if (c * 10 < w * hh * 3 || best < 10) return;
    // the ink, without the upright edges of a frame round the chosen word
    static thread_local std::vector<uint8_t> m; m.assign(size_t(w * hh), 0);
    static thread_local std::vector<uint8_t> bar; bar.assign(size_t(w), 1);
    uint32_t ink = bg; int x0 = w, x1 = -1, y0 = hh, y1 = -1, n = 0, top = 0;
    for (int x = 0; x < w; x++) for (int y = 0; y < hh; y++) { m[size_t(y * w + x)] = abs(lum(at(x, y)) - lb) * 2 > best; if (!m[size_t(y * w + x)]) bar[size_t(x)] = 0; }
    for (int y = 0; y < hh; y++) for (int x = 0; x < w; x++) {
        if (bar[size_t(x)]) m[size_t(y * w + x)] = 0;
        if (!m[size_t(y * w + x)]) continue;
        x0 = std::min(x0, x); x1 = std::max(x1, x); y0 = std::min(y0, y); y1 = std::max(y1, y); n++;
        int d = abs(lum(at(x, y)) - lb); if (d > top) { top = d; ink = rgb(at(x, y)); }
    }
    if (n < 12) return;
    uint32_t h = 2166136261u; hash(h, uint32_t(x1 - x0 + 1)); hash(h, uint32_t(y1 - y0 + 1));
    for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x += 8) { uint32_t b = 0; for (int i = 0; i < 8; i++) b = b << 1 | (x + i <= x1 ? m[size_t(y * w + x + i)] : 0); hash(h, b); }
    auto it = m_words.find(h);
    if (it == m_words.end()) return;
    for (int y = std::max(0, y0 - 1); y <= std::min(hh - 1, y1 + 1); y++) for (int x = std::max(0, x0 - 2); x <= std::min(w - 1, x1 + 2); x++) if (!bar[size_t(x)]) at(x, y) = 0xff000000u | bg;
    auto t = split(it->second); int z = 0, room = w - 2;
    for (auto& q : t) z = std::max(z, fit(q, room, hh / int(t.size()), s.size));
    for (size_t i = 0; i < t.size(); i++) {
        int tw = width(t[i], z), mid = (s.x0 + s.x1) / 2, cy = t.size() == 1 ? (s.y0 * 2 + y0 + y1 + 1) / 2 : s.y0 + hh * int(2 * i + 1) / int(2 * t.size());
        int x = std::max(s.x0, std::min(mid - tw / 2, s.x1 - tw));
        draw(f, t[i], z, x, cy + (TF_CAP[z] + 1) / 2, ink);
    }
}

void Translator::apply(uint32_t* fb, int w, int h, const std::vector<MemRegion>& mem)
{
    Fb f{ fb, w, h };
    if (m_pointer >= 0 && !mem.empty() && size_t(m_pointer) + 1 < mem[0].size) {
        uint16_t a = uint16_t(mem[0].ptr[m_pointer] | mem[0].ptr[m_pointer + 1] << 8);
        for (auto& b : m_boards) caption(f, b, a);
    }
    for (auto& s : m_slots) word(f, s);
}
