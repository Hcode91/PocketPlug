// PocketPlug - see translate.h
// SPDX-License-Identifier: GPL-2.0-or-later
#include "translate.h"
#include "translate_font.h"
#include "dot_font.h"
#include <algorithm>
#include <cstdlib>
#include <sstream>

namespace {
inline int lum(uint32_t p) { return (int(p >> 16 & 255) * 77 + int(p >> 8 & 255) * 151 + int(p & 255) * 28) >> 8; }
inline uint32_t rgb(uint32_t p) { return p & 0xffffff; }
inline bool grey(uint32_t p) { int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255; return std::max({ r, g, b }) - std::min({ r, g, b }) <= 12; }
inline bool brown(uint32_t p) { return int(p >> 16 & 255) > int(p >> 8 & 255) + 10; }   // what lies on a board, not its text
inline void hash(uint32_t& h, uint32_t v) { h = (h ^ v) * 16777619u; }
const uint16_t BLANK = 0xfffe, NAME = 0xfffd;       // in a 'msg'
std::string trim(const std::string& s) { size_t a = s.find_first_not_of(" \t\r"), b = s.find_last_not_of(" \t\r"); return a == std::string::npos ? "" : s.substr(a, b - a + 1); }
std::vector<std::string> split(const std::string& s)
{
    std::vector<std::string> r; std::stringstream ss(s); std::string p;
    while (std::getline(ss, p, '/')) r.push_back(trim(p));
    return r;
}
// the letters of a UTF-8 text
std::vector<std::string> letters(const std::string& s)
{
    std::vector<std::string> r;
    for (size_t i = 0; i < s.size();) { unsigned char c = (unsigned char)s[i]; size_t n = c < 0x80 ? 1 : c < 0xe0 ? 2 : c < 0xf0 ? 3 : 4; r.push_back(s.substr(i, n)); i += n; }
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
        else if (key == "script") { std::string a; ok = bool(s >> a); m_script = int(strtol(a.c_str(), nullptr, 16)); ok = ok && m_script >= 6; }
        else if (key == "page") {
            std::string a, rest; Page g{}; ok = bool(s >> a >> g.lines >> g.wide); std::getline(s, rest); g.text = trim(rest);
            m_pages[uint16_t(strtol(a.c_str(), nullptr, 16))] = g; ok = ok && !g.text.empty();
        }
        else if (key == "tiles") {
            std::string a, b, c; ok = bool(s >> a >> b >> m_tiles.pitch >> c >> m_tiles.c0 >> m_tiles.c1 >> m_tiles.r0 >> m_tiles.r1) && m_tiles.c0 > 0;
            m_tiles.lo = int(strtol(a.c_str(), nullptr, 16)); m_tiles.hi = int(strtol(b.c_str(), nullptr, 16)); m_tiles.base = int(strtol(c.c_str(), nullptr, 16));
        } else if (key == "icon" || key == "label" || key == "name" || key == "talk") {
            std::string k, a, rest; ok = key != "name" || bool(s >> k); ok = ok && bool(s >> a); std::getline(s, rest); rest = trim(rest);
            Codes c; for (size_t i = 0; i + 2 < a.size(); i += 3) c.push_back(a[i] == '*' ? uint16_t(0x8000 | uint8_t(a[i + 1])) : uint16_t(strtol(a.substr(i, 3).c_str(), nullptr, 16)));
            if (key == "icon") m_icons = c; else ok = ok && !rest.empty() && !c.empty();
            if (key == "label") m_labels.push_back({ c, rest });
            if (key == "name") m_names[k[0]].push_back({ c, rest });
            if (key == "talk") m_talks.push_back({ c, rest });
        }
        else if (key == "mark") {
            Mark m{}; std::string a, p, e; ok = bool(s >> m.x0 >> m.y0 >> m.x1 >> m.y1 >> a); m.paper = m.edge = -1;
            std::stringstream l(a); while (std::getline(l, p, ',')) m.inks.push_back(uint32_t(strtoul(p.c_str(), nullptr, 16)));
            if (s >> p >> e) { m.paper = int64_t(strtoul(p.c_str(), nullptr, 16)); m.edge = int64_t(strtoul(e.c_str(), nullptr, 16)); }
            ok = ok && !m.inks.empty() && m.x0 >= 0 && m.y0 >= 0; m_marks.push_back(m);
        } else if (key == "sign") {
            std::string a, rest; ok = bool(s >> a); std::getline(s, rest); rest = trim(rest);
            m_signs[uint32_t(strtoul(a.c_str(), nullptr, 16))] = rest; ok = ok && !rest.empty();
        }
        else if (key == "tile") { std::string a; ok = bool(s >> a); m_msgTiles.push_back(uint32_t(strtoul(a.c_str(), nullptr, 16))); }
        else if (key == "msg") {
            std::string jp, en; ok = bool(s >> jp); std::getline(s, en); en = trim(en);
            Msg m{ {}, en }; m.lines.emplace_back();
            for (auto& l : letters(jp)) {
                if (l == "\\") { m.lines.emplace_back(); continue; }
                if (l == "_") { m.lines.back().push_back(BLANK); continue; }
                if (l == "%") { m.lines.back().push_back(NAME); continue; }
                auto c = m_code.find(l); if (c == m_code.end()) { ok = false; break; }
                m.lines.back().push_back(uint16_t(c->second));
            }
            auto first = [](const Codes& l) { size_t i = 0; while (i < l.size() && l[i] == BLANK) i++; return i < l.size() ? int(l[i]) : -1; };
            ok = ok && !en.empty() && first(m.lines[0]) >= 0;
            // (a box with fewer rows than the message has lines shows the later ones on their own)
            if (ok) for (size_t k = 0; k < std::min<size_t>(m.lines.size(), 4); k++) { int c = first(m.lines[k]); if (c >= 0) m_msgBy[c].push_back({ int(m_msgs.size()), int(k) }); }
            if (ok) m_msgs.push_back(m);
        }
        else if (key == "line") {
            std::string a; ok = bool(s >> a >> m_line.n >> m_line.x0 >> m_line.y0 >> m_line.x1 >> m_line.y1) && m_line.n > 0 && m_line.n <= 64;
            m_line.addr = int(strtol(a.c_str(), nullptr, 16));
        } else if (key == "chars") {
            std::string a, t; ok = bool(s >> a >> t); int c = int(strtol(a.c_str(), nullptr, 16));
            for (auto& l : letters(t)) { m_code.emplace(l, c); m_chars[c++] = l == "_" ? " " : l; }
        } else if (key == "say") {
            std::string jp, en; ok = bool(s >> jp); std::getline(s, en); en = trim(en);
            std::vector<uint8_t> codes;
            for (auto& l : letters(jp)) { int c = -1; for (auto& q : m_chars) if (q.second == l && (c < 0 || q.first < c)) c = q.first; if (c < 0) ok = false; codes.push_back(uint8_t(c)); }
            m_say.push_back({ codes, en }); ok = ok && !en.empty();
        }
        if (!ok) { error = "translation line " + std::to_string(n) + ": " + line; return false; }
    }
    std::stable_sort(m_say.begin(), m_say.end(), [](auto& a, auto& b) { return a.first.size() > b.first.size(); });
    return true;
}

// A scrolling line of text codes. The phrases are read from everything that has scrolled in, so one stays readable until
// its last letter has gone, and one that's still arriving waits until it's whole.
void Translator::textLine(const Fb& f, const uint8_t* codes)
{
    if (m_line.x1 > f.w || m_line.y1 > f.h) return;
    size_t n = size_t(m_line.n);
    uint8_t now[64]; for (size_t i = 0; i < n; i++) now[i] = codes[i] & 0x7f;      // bit 7 marks a letter, it isn't one
    // caught in the middle of moving its letters along: wait for the next picture
    bool settled = m_raw.size() == n && std::equal(now, now + n, m_raw.begin());
    m_raw.assign(now, now + n);
    if (!settled && m_was.size() == n) std::copy(m_was.begin(), m_was.end(), now);
    m_still++;
    if (m_was.size() != n) { m_was.assign(now, now + n); m_said = m_was; }
    else if (!std::equal(now, now + n, m_was.begin())) {
        size_t k = 1; while (k < n && !std::equal(m_was.begin() + long(k), m_was.end(), now)) k++;
        // (a shift that only lines up a letter or two is a new line, not a scroll)
        if (k + 2 >= n) m_said.assign(now, now + n); else m_said.insert(m_said.end(), now + (n - k), now + n);
        m_was.assign(now, now + n); m_still = 0;
        if (m_said.size() > 256) m_said.erase(m_said.begin(), m_said.end() - 128);
    }
    // is the line lit at all?
    bool any = false;
    for (int y = m_line.y0; y < m_line.y1 && !any; y++) for (int x = m_line.x0; x < m_line.x1; x++) if (lum(f.p[y * f.w + x]) < 128) { any = true; break; }
    std::string out; size_t from = m_said.size() - std::min(m_said.size(), n);
    for (size_t i = 0; i < m_said.size();) {
        size_t len = 1, left = m_said.size() - i; std::string t;
        // the start of a longer phrase, with more letters on the way
        if (m_still < 60 && std::any_of(m_say.begin(), m_say.end(), [&](auto& p) { return p.first.size() > left && std::equal(m_said.begin() + long(i), m_said.end(), p.first.begin()); })) break;
        for (auto& p : m_say) if (p.first.size() <= left && std::equal(p.first.begin(), p.first.end(), m_said.begin() + long(i))) { len = p.first.size(); t = p.second; break; }
        bool word = !t.empty();
        if (!word) { auto c = m_chars.find(m_said[i]); if (c != m_chars.end() && c->second.size() == 1) t = c->second;
            // the long-vowel mark is also the minus sign
            if (t == "-") { auto d = i + 1 < m_said.size() ? m_chars.find(m_said[i + 1]) : m_chars.end(); if (d == m_chars.end() || !isdigit((unsigned char)d->second[0])) t.clear(); } }
        i += len;
        if (i <= from || t.empty()) continue;
        if (t == " ") { if (!out.empty() && out.back() != ' ') out += ' '; continue; }
        if (word && !out.empty() && out.back() != ' ') out += ' ';
        out += t; if (word) out += ' ';
    }
    out = trim(out);
    if (!any && out.empty()) return;
    for (int y = m_line.y0; y < m_line.y1; y++) for (int x = m_line.x0; x < m_line.x1; x++) f.p[y * f.w + x] = 0xffffffffu;
    if (!any) return;
    int room = m_line.x1 - m_line.x0, w[2] = { -1, -1 };
    for (int z = 0; z < 2; z++) for (unsigned char c : out) w[z] += DOT_FONT[z][c < 127 && c >= 32 ? c - 32 : 0].w + 1;
    int z = w[0] <= room ? 0 : 1, x = m_line.x0 + (w[z] <= room ? 0 : room - w[z]), y = m_line.y0 + (m_line.y1 - m_line.y0 - 7) / 2;
    for (unsigned char c : out) {
        const DotGlyph& g = DOT_FONT[z][c < 127 && c >= 32 ? c - 32 : 0];
        if (x >= m_line.x0) for (int j = 0; j < 7; j++) for (int i = 0; i < g.w; i++) if (g.row[j] >> i & 1) f.p[(y + j) * f.w + x + i] = 0xff000000u;
        x += g.w + 1;
    }
}

int Translator::size(int z) { return TF_SIZE[z]; }
int Translator::cap(int z) { return TF_CAP[z]; }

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
void Translator::draw(const Fb& f, const std::string& s, int z, int x, int y, uint32_t ink, int sx, int sy)
{
    for (unsigned char c : s) {
        if (c < 32 || c >= 127) continue;
        const TfGlyph& g = TF_GLYPH[z][c - 32];
        for (int j = 0; j < g.h; j++) for (int i = 0; i < g.w; i++) {
            int k = j * g.w + i, a = TF_BITS[g.at + k / 2] >> (k & 1 ? 0 : 4) & 15;
            if (a) for (int e = 0; e < sx * sy; e++) {
                int px = x + (g.dx + i) * sx + e % sx, py = y + (g.dy + j) * sy + e / sx;
                if (px < 0 || py < 0 || px >= f.w || py >= f.h) continue;
                uint32_t& d = f.p[py * f.w + px]; uint32_t o = 0xff000000u;
                for (int q = 0; q < 24; q += 8) { int b = d >> q & 255, t = ink >> q & 255; o |= uint32_t(b + (t - b) * a / 15) << q; }
                d = o;
            }
        }
        x += TF_ADV[z][c - 32] * sx;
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

// words into lines, at the largest size that fits
void Translator::block(const Fb& f, const std::string& text, int x0, int y0, int x1, int y1, uint32_t ink, int lines, int pitch, bool centre, int most)
{
    std::vector<std::string> out; int z = 0, step = 0;
    for (;; z++) {
        if (TF_SIZE[z] > most && z + 1 < TF_SIZES) continue;
        step = TF_CAP[z] + (TF_CAP[z] < 7 ? 4 : 5); out.clear();
        for (auto& part : split(text)) {
            std::stringstream ss(part); std::string w, l;
            while (ss >> w) { if (!l.empty() && width(l + " " + w, z) > x1 - x0 - 3) { out.push_back(l); l = w; } else l += (l.empty() ? "" : " ") + w; }
            out.push_back(l);
        }
        if (z + 1 >= TF_SIZES || int(out.size()) * step + 1 <= y1 - y0) break;
    }
    // a short text stands where the original's lines were
    if (int(out.size()) <= lines && pitch > step) step = pitch;
    int y = y0 + std::max(0, (y1 - y0 - int(out.size()) * step) / 2) + (step + TF_CAP[z]) / 2;
    for (auto& l : out) { draw(f, l, z, centre ? std::max(x0 + 1, (x0 + x1 - width(l, z)) / 2) : x0 + 1, y, ink); y += step; }
}

// 2 = the whole talk stands there, 1 = the start of it, 0 = something else; got collects the names
int Translator::match(const Codes& t, size_t i, const Codes& s, size_t j, std::string& got) const
{
    for (; i < t.size(); i++) {
        if (j >= s.size()) return 1;
        if (!(t[i] & 0x8000)) { if (t[i] != s[j++]) return 0; continue; }
        auto it = m_names.find(t[i] & 0xff); if (it == m_names.end()) return 0;
        int best = 0;
        for (auto& n : it->second) {
            size_t k = 0; while (k < n.first.size() && j + k < s.size() && n.first[k] == s[j + k]) k++;
            if (j + k == s.size() && k < n.first.size()) { best = std::max(best, 1); continue; }
            if (k < n.first.size()) continue;
            std::string g; int r = match(t, i + 1, s, j + k, g);
            if (r > best) { best = r; got = std::string(1, char(t[i])) + n.second + "\n" + g; }
            if (r == 2) return 2;
        }
        return best;
    }
    return j == s.size() ? 2 : 0;
}

// A window of letter tiles: the message it shows is looked up as a whole, its buttons one by one.
void Translator::window(const Fb& f, const std::vector<MemRegion>& mem)
{
    auto& w = m_tiles; const uint8_t* r = mem[0].ptr;
    if (size_t(w.hi + w.pitch * (w.r1 + 1)) > mem[0].size) return;
    auto code = [&](int c, int y) { int t = r[w.lo + y * w.pitch + c] | r[w.hi + y * w.pitch + c] << 8; return t < w.base || t >= w.base + 0x1d00 || (t & 15) ? -1 : (t - w.base) >> 4; };
    auto icon = [&](int c) { return std::find(m_icons.begin(), m_icons.end(), uint16_t(c)) != m_icons.end(); };
    Codes s; int top = -1, bot = -1, keys = -1;
    for (int y = w.r0; y <= w.r1; y++) {
        bool k = false; for (int c = w.c0; c <= w.c1; c++) k |= code(c, y) >= 0 && icon(code(c, y));
        if (k) { keys = y; continue; }
        for (int c = w.c0; c <= w.c1; c++) { int v = code(c, y); if (v < 0) continue; s.push_back(uint16_t(v)); if (top < 0) top = y; bot = y; }
    }
    if (s.size() < 2) { m_talkWas = s; m_talkHit = -1; return; }
    if (s != m_talkWas) {
        m_talkWas = s; m_talkHit = -1; bool start = false; std::string got;
        for (size_t i = 0; i < m_talks.size() && m_talkHit < 0; i++) {
            got.clear(); int q = match(m_talks[i].codes, 0, s, 0, got);
            if (q == 2) { m_talkHit = int(i); break; }
            start |= q == 1 && s.size() >= 3;
        }
        // the later lines of a long one, scrolled up
        for (size_t i = 0; i < m_talks.size() && m_talkHit < 0 && !start && s.size() >= 8; i++) for (size_t j = 1; j + 8 < m_talks[i].codes.size(); j++) {
            if (m_talks[i].codes[j] != s[0]) continue;
            got.clear(); if (match(m_talks[i].codes, j, s, 0, got)) { m_talkHit = int(i); break; }
        }
        if (m_talkHit >= 0) {
            m_talkText = m_talks[size_t(m_talkHit)].text;
            std::stringstream ss(got); std::string l;
            while (std::getline(ss, l)) { size_t p = m_talkText.find(std::string("<") + l[0] + ">"); if (p != std::string::npos) m_talkText.replace(p, 3, l.substr(1)); }
            for (size_t p; (p = m_talkText.find('<')) != std::string::npos && p + 2 < m_talkText.size() && m_talkText[p + 2] == '>';) m_talkText.erase(p, 3);
        } else if (start) m_talkHit = -2;                       // still being written
    }
    if (m_talkHit == -1) return;
    int x0 = w.c0 * 16, x1 = std::min(f.w, w.c1 * 16 + 16);
    if (keys < 0) bot = w.r1;
    int y0 = top * 16, y1 = std::min(f.h, bot * 16 + 16);
    uint32_t bg = rgb(f.p[y0 * f.w + x0 - 1]); int lb = lum(bg);
    auto clear = [&](int a, int b, int c, int d) { uint32_t ink = bg; int best = 0;
        for (int y = b; y < d; y++) for (int x = a; x < c; x++) { uint32_t& p = f.p[y * f.w + x]; int e = abs(lum(p) - lb); if (e > best) { best = e; ink = rgb(p); } p = 0xff000000u | bg; }
        return ink; };
    uint32_t ink = clear(x0, y0, x1, y1);
    if (m_talkHit >= 0) block(f, m_talkText, x0, y0, x1, y1, ink, bot - top + 1, 16);
    if (keys < 0) return;
    for (int c = w.c0; c <= w.c1;) {
        int v = code(c, keys); if (v < 0 || icon(v)) { c++; continue; }
        int e = c; Codes l; while (e <= w.c1 && (v = code(e, keys)) >= 0 && !icon(v)) { l.push_back(uint16_t(v)); e++; }
        for (auto& n : m_labels) if (n.first == l) {
            uint32_t i = clear(c * 16, keys * 16, e * 16, keys * 16 + 16);
            int z = fit(n.second, (e - c) * 16, 16, 12); draw(f, n.second, z, c * 16 + 1, keys * 16 + (16 + TF_CAP[z]) / 2, i);
        }
        c = e;
    }
}

// A page of the script goes over the Japanese one, in as large letters as fit the plain ground round it.
void Translator::page(const Fb& f, const uint8_t* p)
{
    if (!p[-6]) return;
    auto it = m_pages.find(uint16_t((p[0] | p[1] << 8) + (p[2] | p[3] << 8)));
    if (it == m_pages.end()) return;
    const Page& g = it->second;
    int pitch = p[13], x0 = 24 + int8_t(p[10] - 0xa0), y0 = 199 - int8_t(p[11] - 0xa0);
    if (pitch < 12 || pitch > 24) return;
    int x1 = std::min(f.w, x0 + g.wide * p[12]), y1 = std::min(f.h, y0 + (g.lines - 1) * pitch + 12);
    if (x0 < 3 || y0 < 2 || x1 <= x0 || y1 <= y0) return;
    auto at = [&](int x, int y) -> uint32_t& { return f.p[y * f.w + x]; };
    uint32_t bg = rgb(at(x0 - 2, y0 + 6)), ink = bg; int lb = lum(bg), best = 0, plain = 0;
    for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) {
        uint32_t q = rgb(at(x, y)); if (q == bg) plain++;
        int d = abs(lum(q) - lb); if (d > best && grey(q)) { best = d; ink = q; }
    }
    if (best < 10) return;
    if (plain * 2 < (x1 - x0) * (y1 - y0)) {            // over a picture: on a panel of its own
        bg = 0; if (lum(ink) < 90) return;
        x0 -= 2; y0 -= 2; x1 = std::min(f.w, x1 + 2); y1 = std::min(f.h, y1 + 2);
    } else {                                            // the plain ground goes on to the right and further down
        auto col = [&](int x) { for (int y = y0; y < y1; y++) if (rgb(at(x, y)) != bg) return false; return true; };
        auto row = [&](int y) { for (int x = x0; x < x1; x++) if (rgb(at(x, y)) != bg) return false; return true; };
        while (x1 < f.w - 4 && col(x1)) x1++;
        while (y1 < f.h - 2 && y1 - y0 < 58 && row(y1)) y1++;
        while (y0 > 2 && y1 - y0 < 58 && row(y0 - 1)) y0--;
    }
    for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) at(x, y) = 0xff000000u | bg;
    block(f, g.text, x0, y0, x1, y1, ink, g.lines, pitch);
}

// A drawn sign: found by the exact colour of its letters, known by their shape. Something small in front of it (a
// sparkle) doesn't matter once it has been recognised.
void Translator::sign(const Fb& f, Mark& m)
{
    if (m.x1 > f.w || m.y1 > f.h) return;
    auto at = [&](int i) { return rgb(f.p[i]); };
    uint32_t ink = 0; int n = 0;
    for (uint32_t c : m.inks) { int k = 0; for (int y = m.y0; y < m.y1; y++) for (int x = m.x0; x < m.x1; x++) k += at(y * f.w + x) == c; if (k > n) { n = k; ink = c; } }
    if (n < 14) { m.dots.clear(); return; }
    int same = 0; for (int i : m.dots) same += at(i) == ink;
    if (same != int(m.dots.size()) || n != same || !n) {      // changed: another sign, or the same one with something over a part of it
        std::vector<int> dots; int bx0 = m.x1, by0 = m.y1, bx1 = 0, by1 = 0;
        for (int y = m.y0; y < m.y1; y++) for (int x = m.x0; x < m.x1; x++) if (at(y * f.w + x) == ink) {
            dots.push_back(y * f.w + x); bx0 = std::min(bx0, x); bx1 = std::max(bx1, x + 1); by0 = std::min(by0, y); by1 = std::max(by1, y + 1); }
        uint32_t h = 2166136261u; for (int i : dots) hash(h, uint32_t((i / f.w - by0) << 9 | (i % f.w - bx0)));
        auto it = m_signs.find(h);
        if (it != m_signs.end()) { m.dots = std::move(dots); m.bx0 = bx0; m.by0 = by0; m.bx1 = bx1; m.by1 = by1; m.text = it->second; }
        else if (m.dots.empty() || same * 10 < int(m.dots.size()) * 8 || n * 10 > int(m.dots.size()) * 12) { m.dots.clear(); return; }
    }
    int x0 = m.bx0 - 3, y0 = m.by0 - 3, x1 = m.bx1 + 3, y1 = m.by1 + 3;
    auto lines = split(m.text);
    const int SX = f.w >= 512 ? 2 : 1, SY = SX == 2 && f.h > 256 ? 2 : 1;   // twice as large on the consoles with a finer picture
    if (m.paper >= 0) {                                 // as wide as the English needs
        int z = 0; for (auto& l : lines) z = std::max(z, fit(l, (m.x1 - m.x0 - 10) / SX, (y1 - y0) / int(lines.size()) / SY, 17));
        int w = 0; for (auto& l : lines) w = std::max(w, width(l, z) * SX); w += 12;
        if (w > x1 - x0) { int mid = (x0 + x1) / 2; x0 = mid - w / 2; x1 = x0 + w; }
        x0 -= 2; x1 += 2;
        if (x0 < m.x0) { x1 += m.x0 - x0; x0 = m.x0; }
        x1 = std::min(x1, m.x1);
    }
    x0 = std::max(0, x0); y0 = std::max(0, y0); x1 = std::min(f.w, x1); y1 = std::min(f.h, y1);
    uint32_t bg = uint32_t(m.paper);
    if (m.paper < 0) { std::unordered_map<uint32_t, int> c; int top = 0; for (int y = m.by0; y < m.by1; y++) for (int x = m.bx0; x < m.bx1; x++) { uint32_t p = at(y * f.w + x); if (p != ink && ++c[p] > top) { top = c[p]; bg = p; } } }
    for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) {
        const int dx = std::min(x - x0, x1 - 1 - x), dy = std::min(y - y0, y1 - 1 - y), r = m.paper < 0 ? 0 : 6;
        if (dx < r && dy < r && (r - dx) * (r - dx) + (r - dy) * (r - dy) > r * r + 6) continue;
        const bool rim = m.edge >= 0 && (dx < 2 || dy < 2 || (dx < r && dy < r && (r - dx) * (r - dx) + (r - dy) * (r - dy) > 16));
        f.p[y * f.w + x] = 0xff000000u | (rim ? uint32_t(m.edge) : bg);
    }
    int z = 0; for (auto& l : lines) z = std::max(z, fit(l, (x1 - x0 - (m.edge >= 0 ? 8 : 2)) / SX, (y1 - y0) / int(lines.size()) / SY, 17));
    for (size_t i = 0; i < lines.size(); i++) {
        int cy = y0 + (y1 - y0) * int(2 * i + 1) / int(2 * lines.size());
        draw(f, lines[i], z, (x0 + x1 - width(lines[i], z) * SX + 1) / 2, cy + (TF_CAP[z] + 1) * SY / 2, ink, SX, SY);
    }
}

// Matches one line of a message from cell c on: 2 = all of it, 1 = its start with nothing behind (part), 0 = no.
int Translator::row(const Codes& t, size_t i, const uint16_t* cells, int c, bool part, int& end, std::string& name) const
{
    for (; i < t.size(); i++, c++) {
        if (t[i] == NAME) {
            int best = 0;
            for (int n = 0; n <= 10 && c + n < 32 && (!n || m_chars.count(cells[c + n - 1])); n++) {
                int e = 0; int r = row(t, i + 1, cells, c + n, part, e, name);
                if (r > best) { best = r; end = e; name = romaji(cells + c, n); }
                if (r == 2) break;
            }
            return best;
        }
        bool letter = c < 32 && m_chars.count(cells[c]);
        if (t[i] == BLANK) { if (letter) return 0; continue; }
        if (c >= 32) return 0;
        if (cells[c] != t[i]) {
            if (letter || !part) return 0;
            for (int k = c; k < 32 && k < c + 4; k++) if (m_chars.count(cells[k])) return 0;
            end = c; return 1;
        }
        end = c + 1;
    }
    return c < 32 && m_chars.count(cells[c]) ? 0 : 2;
}

// a name typed in kana, in English letters
std::string Translator::romaji(const uint16_t* cells, int n) const
{
    static const char* const K[] = { "a","i","u","e","o","ka","ki","ku","ke","ko","sa","shi","su","se","so","ta","chi","tsu","te","to","na","ni","nu","ne","no",
        "ha","hi","fu","he","ho","ma","mi","mu","me","mo","ya","yu","yo","ra","ri","ru","re","ro","wa","o","n","ga","gi","gu","ge","go","za","ji","zu","ze","zo",
        "da","ji","zu","de","do","ba","bi","bu","be","bo","pa","pi","pu","pe","po","a","i","u","e","o","ya","yu","yo","" };
    static const std::string kana = "あいうえおかきくけこさしすせそたちつてとなにぬねのはひふへほまみむめもやゆよらりるれろわをんがぎぐげござじずぜぞだぢづでどばびぶべぼぱぴぷぺぽぁぃぅぇぉゃゅょっ";
    std::string o; bool twice = false;
    for (int i = 0; i < n; i++) {
        auto it = m_chars.find(cells[i]); if (it == m_chars.end()) continue;
        std::string l = it->second;
        if (l.size() == 1) { o += l; continue; }
        if (l.size() != 3) continue;
        unsigned u = unsigned((l[0] & 15) << 12 | (l[1] & 63) << 6 | (l[2] & 63));
        if (u >= 0x30a1 && u <= 0x30f3) { u -= 0x60; l = { char(0xe0 | u >> 12), char(0x80 | (u >> 6 & 63)), char(0x80 | (u & 63)) }; }
        size_t p = kana.find(l); if (p == std::string::npos) continue;
        p /= 3; std::string r = K[p];
        if (r.empty()) { twice = true; continue; }
        if (p >= 74 && p < 77 && o.size() > 1 && o.back() == 'i') { o.pop_back(); if (o.back() == 'h' || o.back() == 'j') r = r.substr(1); }   // shi + ya = sha
        else if (p >= 69 && p < 74 && !o.empty()) o.pop_back();                                                                                // fu + a = fa
        if (twice) { o += r[0]; twice = false; }
        o += r;
    }
    if (!o.empty() && o[0] >= 'a' && o[0] <= 'z') o[0] = char(o[0] - 32);
    return o;
}

// Whole messages on the tile maps. One that is still being written is left blank until it's all there.
void Translator::maps(const Fb& f, const std::vector<MemRegion>& mem)
{
    auto word = [](const uint8_t* p) { return uint16_t(p[0] | p[1] << 8); };
    for (int n = 0; n < 4; n++) {
        const uint8_t* q = mem[1].ptr + n * 12; auto& s = m_maps[n];
        const size_t at = size_t(word(q)) * 2;
        int sx = word(q + 2) & 511, sy = word(q + 4) & 255;
        const uint32_t tiles = uint32_t(word(q + 10) & 0x7fff) << 16 | word(q + 8);
        if (!(word(q + 6) & 8) || at + 1024 > mem[0].size || (!m_msgTiles.empty() && std::find(m_msgTiles.begin(), m_msgTiles.end(), tiles) == m_msgTiles.end())) { s.cells.clear(); s.found.clear(); continue; }
        std::vector<uint16_t> now(512); for (size_t i = 0; i < 512; i++) now[i] = word(mem[0].ptr + at + i * 2);
        s.still = now == s.cells ? s.still + 1 : 0;
        if (s.still == 0 || s.still == 40) {
            s.cells = now; s.found.clear();
            std::vector<uint8_t> used(512, 0);
            for (int r = 0; r < 16; r++) for (int c = 0; c < 32; c++) {
                const uint16_t* row0 = &now[size_t(r * 32)];
                if (used[size_t(r * 32 + c)] || !m_chars.count(row0[c]) || (c && m_chars.count(row0[c - 1]))) continue;
                int hit = -1, most = -1; Found w{};
                // whole ones first, then those whose first lines fill the box, then those still being written
                for (int pass = 0; pass < (s.still < 40 ? 3 : 2) && hit < 0; pass++) for (int key : { int(row0[c]), int(NAME) }) {
                    auto it = m_msgBy.find(key); if (it == m_msgBy.end()) continue;
                    if (pass == 1 && s.still < 40) continue;
                    for (auto& q : it->second) {
                        const Msg& g = m_msgs[size_t(q.first)]; const size_t k0 = size_t(q.second), rows = g.lines.size() - k0;
                        int lead = 0; while (g.lines[k0][size_t(lead)] == BLANK) lead++;
                        const int c0 = c - lead; if (c0 < 0 || r + int(rows) > 16) continue;
                        int c1 = c, r1 = r, letters = 0; bool over = false, cut = false, ok = true; std::string name;
                        for (size_t l = 0; l < rows && ok; l++) {
                            const uint16_t* t = &now[size_t((r + int(l)) * 32)]; int e = c0;
                            if (over) { for (int k = c0; k < std::min(32, c0 + 4); k++) if (m_chars.count(t[k])) ok = false; continue; }
                            std::string nm; int v = row(g.lines[k0 + l], 0, t, c0, pass > 0, e, nm);
                            if (!nm.empty()) name = nm;
                            if (v == 1) { over = true; if (e > c0 + int(l ? 0 : lead)) cut = true; }
                            if (!v) ok = false;
                            else if (e > c0) { c1 = std::max(c1, e); r1 = r + int(l); letters += e - c0; }
                        }
                        if (!ok || (over && pass == 0) || (cut && pass == 1) || (k0 && letters < 3)) continue;
                        letters = letters * 2 - (k0 ? 1 : 0);
                        if (letters <= most) continue;
                        most = letters; hit = q.first; w = { pass == 2 ? -1 : hit, r, c0, r1 + 1, c1, name };
                    }
                }
                if (hit < 0) continue;
                for (int y = w.r; y < w.r1; y++) for (int x = w.c; x < w.c1; x++) used[size_t(y * 32 + x)] = 1;
                s.found.push_back(w);
            }
        }
        for (auto& w : s.found) {
            // room: the blank cells to the right, and to the left of a centred line
            auto blank = [&](int c) { if (c < 0 || c > 31) return false; for (int y = w.r; y < w.r1; y++) if (now[size_t(y * 32 + c)] != 0xdf) return false; return true; };
            bool centre = false; int c0 = w.c, c1 = w.c1;
            if (w.msg >= 0) { auto& g = m_msgs[size_t(w.msg)].lines; centre = g[0][0] == BLANK && (g.size() == 1 || g[0][1] == BLANK); }
            while (blank(c1)) c1++;
            if (centre) while (blank(c0 - 1)) c0--;
            int r1 = w.r1; if (w.msg >= 0) for (; r1 < 16; r1++) { bool b = true; for (int c = c0; c < c1; c++) b &= now[size_t(r1 * 32 + c)] == 0xdf; if (!b) break; }
            if (c0 * 16 - sx <= -256) sx -= 512;
            if (w.r * 16 - sy <= -128) sy -= 256;
            int x0 = std::max(0, c0 * 16 - sx), x1 = std::min(f.w, c1 * 16 - sx), y0 = std::max(0, w.r * 16 - sy), y1 = std::min(f.h, r1 * 16 - sy);
            if (x1 - x0 < 8 || y1 - y0 < 8) continue;
            std::unordered_map<uint32_t, int> hist; for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) hist[rgb(f.p[y * f.w + x])]++;
            uint32_t bg = 0; int top = 0; for (auto& h : hist) if (h.second > top) { top = h.second; bg = h.first; }
            if (top * 10 < (x1 - x0) * (y1 - y0) * 3) continue;                 // no plain ground (yet)
            uint32_t ink = bg; int best = 0;
            for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) { uint32_t& p = f.p[y * f.w + x]; int d = abs(lum(p) - lum(bg)); if (d > best) { best = d; ink = rgb(p); } p = 0xff000000u | bg; }
            if (w.msg < 0) continue;
            std::string t = m_msgs[size_t(w.msg)].text; size_t p = t.find('%'); if (p != std::string::npos) t.replace(p, 1, w.name);
            if (!t.empty() && t[0] == ',') t = t.substr(2);
            block(f, t, x0, y0, x1, y1, ink, w.r1 - w.r, 16, centre, 16);
        }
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
    for (auto& s : m_marks) sign(f, s);
    if (!m_msgs.empty() && mem.size() > 1 && mem[1].name == "maps") maps(f, mem);
    if (m_tiles.lo >= 0 && !mem.empty()) window(f, mem);
    if (m_script >= 0 && !mem.empty() && size_t(m_script) + 14 <= mem[0].size) page(f, mem[0].ptr + m_script);
    if (m_line.addr >= 0 && !mem.empty() && size_t(m_line.addr + m_line.n) <= mem[0].size) textLine(f, mem[0].ptr + m_line.addr);
}
