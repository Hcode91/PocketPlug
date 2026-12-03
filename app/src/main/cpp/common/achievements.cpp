// PocketPlug - achievements: rules over a machine's memory, checked once per frame
// SPDX-License-Identifier: GPL-2.0-or-later

#include "achievements.h"
#include <cstdlib>

static std::string trim(const std::string& s)
{
    size_t a = s.find_first_not_of(" \t\r\n"), b = s.find_last_not_of(" \t\r\n");
    return a == std::string::npos ? std::string() : s.substr(a, b - a + 1);
}

static std::vector<std::string> split(const std::string& s, const std::string& sep)
{
    std::vector<std::string> out;
    size_t p = 0;
    for (;;) {
        size_t q = s.find(sep, p);
        if (q == std::string::npos) { out.push_back(s.substr(p)); return out; }
        out.push_back(s.substr(p, q - p));
        p = q + sep.size();
    }
}

static bool number(const std::string& s, int64_t& v)
{
    if (s.empty()) return false;
    char* end = nullptr;
    v = (int64_t)strtoll(s.c_str(), &end, 0);
    return end && *end == 0;
}

bool Achievements::parse(const std::string& text, std::string& error)
{
    m_defs.clear(); m_rules.clear(); m_frames = 0;
    int lineNo = 0;
    for (const std::string& raw : split(text, "\n")) {
        lineNo++;
        std::string line = trim(raw);
        if (line.empty() || line[0] == '#') continue;
        // id | title | description | xp | rule (the rule may contain "||")
        std::vector<std::string> f;
        size_t p = 0;
        for (int k = 0; k < 4; k++) {
            size_t q = line.find('|', p);
            if (q == std::string::npos) break;
            f.push_back(line.substr(p, q - p));
            p = q + 1;
        }
        f.push_back(line.substr(p));
        if (f.size() != 5) { error = "line " + std::to_string(lineNo) + ": needs 5 fields"; return false; }
        Def d;
        d.id = trim(f[0]); d.title = trim(f[1]); d.desc = trim(f[2]);
        int64_t xp = 0;
        if (!number(trim(f[3]), xp)) { error = "line " + std::to_string(lineNo) + ": bad xp"; return false; }
        d.xp = (int)xp;
        Rule r;
        std::string err;
        if (!parseRule(trim(f[4]), r, err)) { error = "line " + std::to_string(lineNo) + ": " + err; return false; }
        m_defs.push_back(d);
        m_rules.push_back(r);
    }
    return true;
}

bool Achievements::parseRule(const std::string& s, Rule& r, std::string& err)
{
    for (std::string altText : split(s, "||")) {
        Alt alt;
        altText = trim(altText);
        size_t at = altText.rfind('@');
        if (at != std::string::npos) {
            int64_t n;
            if (!number(trim(altText.substr(at + 1)), n) || n < 1) { err = "bad @frames"; return false; }
            alt.hold = (int)n;
            altText = trim(altText.substr(0, at));
        }
        for (std::string c : split(altText, "&&")) {
            c = trim(c);
            static const char* ops[] = { "==", "!=", "<=", ">=", "<", ">" };
            size_t pos = std::string::npos; int op = -1;
            for (int i = 0; i < 6 && op < 0; i++) {
                size_t p = c.find(ops[i]);
                if (p != std::string::npos) { pos = p; op = i; }
            }
            if (op < 0) { err = "no comparison in '" + c + "'"; return false; }
            Cond cond;
            cond.op = op;
            size_t len = op < 4 ? 2 : 1;
            if (!parseTerm(trim(c.substr(0, pos)), cond.a, err) || !parseTerm(trim(c.substr(pos + len)), cond.b, err)) return false;
            alt.conds.push_back(cond);
        }
        r.alts.push_back(alt);
    }
    return true;
}

bool Achievements::parseTerm(std::string s, Term& t, std::string& err)
{
    if (number(s, t.num)) { t.kind = Term::NUM; return true; }
    if (s == "frames") { t.kind = Term::FRAMES; return true; }
    if (s.compare(0, 5, "prev.") == 0) { t.prev = true; s = s.substr(5); }
    size_t amp = s.find('&');
    if (amp != std::string::npos) {
        int64_t m;
        if (!number(trim(s.substr(amp + 1)), m)) { err = "bad mask in '" + s + "'"; return false; }
        t.mask = (uint32_t)m;
        s = trim(s.substr(0, amp));
    }
    size_t lb = s.find('['), rb = s.rfind(']');
    if (lb == std::string::npos || rb == std::string::npos || rb < lb) { err = "bad value '" + s + "'"; return false; }
    std::string type = s.substr(0, lb);
    size_t colon = type.find(':');
    if (colon != std::string::npos) { t.regionName = type.substr(colon + 1); type = type.substr(0, colon); t.region = -1; }
    static const struct { const char* n; Term::Kind k; } kinds[] = {
        { "u8", Term::U8 }, { "u16", Term::U16 }, { "u16be", Term::U16BE }, { "u32", Term::U32 }, { "bcd", Term::BCD },
        { "bcd16", Term::BCD16 }, { "bcd16be", Term::BCD16BE }, { "nib", Term::NIB }, { "dig", Term::DIG } };
    bool found = false;
    for (auto& k : kinds) if (type == k.n) { t.kind = k.k; found = true; }
    if (!found) { err = "unknown type '" + type + "'"; return false; }
    for (const std::string& a : split(s.substr(lb + 1, rb - lb - 1), ",")) {
        int64_t v;
        if (!number(trim(a), v) || v < 0) { err = "bad address in '" + s + "'"; return false; }
        t.addr.push_back((uint32_t)v);
    }
    if (t.addr.empty() || (t.kind != Term::DIG && t.addr.size() != 1)) { err = "bad address list in '" + s + "'"; return false; }
    return true;
}

int64_t Achievements::read(Term& t, const std::vector<MemRegion>& mem)
{
    if (t.kind == Term::NUM) return t.num;
    if (t.kind == Term::FRAMES) return (int64_t)m_frames;
    if (t.region < 0) {
        for (size_t i = 0; i < mem.size(); i++) if (mem[i].name == t.regionName) t.region = (int)i;
        if (t.region < 0) return 0;
    }
    if ((size_t)t.region >= mem.size()) return 0;
    const MemRegion& r = mem[t.region];
    auto b = [&](uint32_t a) -> uint32_t { return a < r.size ? r.ptr[a] : 0; };
    uint32_t a = t.addr[0];
    int64_t v = 0;
    switch (t.kind) {
    case Term::U8: v = b(a); break;
    case Term::U16: v = b(a) | b(a + 1) << 8; break;
    case Term::U16BE: v = b(a) << 8 | b(a + 1); break;
    case Term::U32: v = (int64_t)(b(a) | b(a + 1) << 8 | b(a + 2) << 16 | (uint32_t)b(a + 3) << 24); break;
    case Term::BCD: v = (b(a) >> 4) * 10 + (b(a) & 15); break;
    case Term::BCD16: v = ((b(a + 1) >> 4) * 10 + (b(a + 1) & 15)) * 100 + (b(a) >> 4) * 10 + (b(a) & 15); break;
    case Term::BCD16BE: v = ((b(a) >> 4) * 10 + (b(a) & 15)) * 100 + (b(a + 1) >> 4) * 10 + (b(a + 1) & 15); break;
    case Term::NIB: v = b(a) & 15; break;
    case Term::DIG: for (uint32_t d : t.addr) v = v * 10 + ((b(d) & 15) % 10); break;
    default: break;
    }
    if (t.mask != 0xffffffffu) v &= t.mask;
    if (t.prev) {
        int64_t cur = v;
        v = t.haveLast ? t.last : cur;
        t.last = cur; t.haveLast = true;
    }
    return v;
}

void Achievements::setUnlocked(const std::string& id)
{
    for (size_t i = 0; i < m_defs.size(); i++) if (m_defs[i].id == id) m_rules[i].done = true;
}

void Achievements::reset()
{
    m_frames = 0;
    for (Rule& r : m_rules) {
        r.armed = false;
        for (Alt& a : r.alts) {
            a.run = 0;
            for (Cond& c : a.conds) { c.a.haveLast = false; c.b.haveLast = false; }
        }
    }
}

std::vector<int> Achievements::check(const std::vector<MemRegion>& mem)
{
    std::vector<int> hits;
    m_frames++;
    for (size_t i = 0; i < m_rules.size(); i++) {
        Rule& r = m_rules[i];
        if (r.done) continue;
        bool any = false;
        for (Alt& alt : r.alts) {
            bool all = true;
            // every term is read, so the prev. values stay one frame behind
            for (Cond& c : alt.conds) {
                int64_t x = read(c.a, mem), y = read(c.b, mem);
                bool ok = false;
                switch (c.op) {
                case 0: ok = x == y; break;
                case 1: ok = x != y; break;
                case 2: ok = x <= y; break;
                case 3: ok = x >= y; break;
                case 4: ok = x < y; break;
                case 5: ok = x > y; break;
                }
                all = all && ok;
            }
            alt.run = all ? alt.run + 1 : 0;
            if (alt.run >= alt.hold) any = true;
        }
        if (!any) { r.armed = true; continue; }
        if (r.armed) { r.done = true; hits.push_back((int)i); }
    }
    return hits;
}
