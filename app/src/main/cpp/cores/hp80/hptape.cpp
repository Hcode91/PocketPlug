// PocketPlug - the HP-85's tape drive: see hptape.h
// SPDX-License-Identifier: BSD-3-Clause
#include "hptape.h"
#include <cmath>
#include <cstring>

namespace {
uint32_t le32(const uint8_t* p) { return uint32_t(p[0] | p[1] << 8 | p[2] << 16) | uint32_t(p[3]) << 24; }
// the holes near both ends, in thousandths of an inch
constexpr double HOLES[] = { 23.891, 24.109, 35.891, 36.109, 47.891, 48.109, 72, 1752, 1776, 1788, 1800 };
}

bool HpTape::isImage(const std::vector<uint8_t>& d) { return d.size() >= 12 && (!memcmp(d.data(), "HTI0", 4) || !memcmp(d.data(), "TACO", 4)); }

HpTape::Pos HpTape::wordLength(uint16_t w) { Pos n = 0; for (int i = 0; i < 16; i++) n += bitLength(w >> i & 1); return n; }

bool HpTape::take(const std::vector<uint8_t>& d)
{
    if (!isImage(d)) return false;
    const bool old = d[0] == 'T';                               // (words had a 17th bit there, always 1)
    Track t[2]; size_t i = 4;
    for (int n = 0; n < 2; n++) {
        Pos delta = 0, last = 0;
        for (;;) {
            if (i + 4 > d.size()) return false;
            const uint32_t words = le32(&d[i]); i += 4;
            if (words == 0xffffffff) break;
            if (i + 4 > d.size() || words > (d.size() - i - 4) / 2) return false;
            Pos p = Pos(le32(&d[i])) + delta; i += 4;
            for (uint32_t k = 0; k < words; k++, i += 2) {
                uint16_t w = uint16_t(d[i] | d[i + 1] << 8);
                if (p < 0 || p > LENGTH) return false;
                if (old && !k && !w && p - last > 16384) w = 1;     // the word a record begins with
                t[n][p] = w; p += wordLength(w);
                if (old) { last = p; delta -= ONE; }
            }
        }
    }
    m_track[0].swap(t[0]); m_track[1].swap(t[1]); dirty = false;
    return true;
}

std::vector<uint8_t> HpTape::image() const
{
    std::vector<uint8_t> o { 'H', 'T', 'I', '0' };
    auto put = [&](uint32_t v) { for (int i = 0; i < 4; i++) o.push_back(uint8_t(v >> (i * 8))); };
    for (auto& t : m_track) {
        for (auto it = t.begin(); it != t.end();) {
            auto e = it; uint32_t n = 0; Pos p = it->first;
            while (e != t.end() && e->first == p) { p += wordLength(e->second); ++e; n++; }
            put(n); put(uint32_t(it->first));
            for (; it != e; ++it) { o.push_back(uint8_t(it->second)); o.push_back(uint8_t(it->second >> 8)); }
        }
        put(0xffffffff);
    }
    return o;
}

void HpTape::reset() { const uint8_t in = s.in, locked = s.locked; s = State(); s.pos = 80.0 * INCH; s.rwPos = s.gap = NONE; s.stopped = 1; s.in = in; s.locked = locked; }
void HpTape::insert(bool in, bool locked)
{
    if (s.op != IDLE) s.op = IDLE;
    s.in = in; s.locked = locked; s.status &= uint8_t(~1); s.speed = s.set = 0; s.stopped = 1; s.accel = 0; s.pos = 80.0 * INCH; s.gap = s.rwPos = NONE; s.cmd = C_IDLE;
}

HpTape::Track::iterator HpTape::at(Track& t, Pos p) const
{
    auto it = t.lower_bound(p);
    if (it != t.begin()) { auto b = std::prev(it); if (b->first + wordLength(b->second) > p) return b; }
    return it;
}

// ---- the controller's two registers ----
void HpTape::write(int reg, uint8_t d)
{
    if (reg) { s.data = d; return; }
    s.control = d;
    const bool go = (d & 6) == 6;
    s.cmd = go ? C_STARTING : C_STOPPING;
    setOp(IDLE);
    if ((d & 1) != s.track) s.track = d & 1;
    if (s.in) {
        const double to = !go ? 0 : (d & 0x10 ? FAST : SLOW) * (d & 8 ? 1 : -1);
        if (to != s.set) { s.set = to; s.accel = 1; if (s.stopped) { s.stopped = 0; s.gap = Pos(s.pos); } }
    }
    motion();
}
uint8_t HpTape::read(int reg)
{
    if (reg) return s.data;
    if (s.cmd == C_IDLE) s.status |= 0x80; else if (s.cmd == C_STOPPING || s.cmd == C_MOVE || s.cmd == C_GAP) s.status &= 0x7f;
    if (s.control & 0xc0 && (!s.in || !s.locked)) s.status |= 8; else s.status &= uint8_t(~8);
    if (s.cmd == C_IDLE || gapHere()) s.status |= 0x20;
    const uint8_t v = s.status;
    s.status &= uint8_t(~0xf0);
    if (s.in) s.status |= 1;
    return v;
}
bool HpTape::gapHere()
{
    if (s.gap == NONE || std::abs(s.gap - Pos(s.pos)) < TICK) return false;
    const Pos p = Pos(s.pos), a = forward() ? p - TICK : p, b = a + TICK;
    auto it = at(track(), a);
    return it == track().end() || it->first >= b;
}

// what the speed allows now
void HpTape::motion()
{
    const double v = std::fabs(s.speed); const bool fast = v >= SLOW * 0.999999;
    if (s.cmd == C_STOPPING) { if (v < GO) s.cmd = C_IDLE; }
    else if (s.cmd == C_STARTING) switch (s.control & 0xf0) {
        case 0x00: if (fast) { s.cmd = C_RD_SYNC; setOp(READ); } break;
        case 0x10: case 0x80: case 0xa0: s.cmd = C_MOVE; break;
        case 0x20: if (fast) { s.cmd = C_WR_SYNC; setOp(READ); } break;
        case 0x40: if (fast) { loadByte(); s.cmd = C_WR_PRE; setOp(WRITE); } break;
        case 0xc0: if (fast) { s.cmd = C_GAP; setOp(ERASE); } break;
    }
}

void HpTape::bitRead(bool b)
{
    if (s.cmd == C_RD_SYNC) { if (b) { s.cmd = C_RD; s.idx = 7; s.shift = 0; } }
    else if (s.cmd == C_RD) {
        if (b) s.shift |= uint8_t(1 << s.idx);
        if (s.idx) s.idx--; else { s.data = s.shift; s.idx = 7; s.shift = 0; s.status |= 0x80; }
    } else if (s.cmd == C_WR_SYNC) { s.cmd = C_WR_PRE; loadByte(); setOp(WRITE); }
}
bool HpTape::bitWrite()
{
    const bool b = s.cmd != C_WR_PRE && s.shift >> s.idx & 1;
    if (s.idx) s.idx--; else { if (s.cmd == C_WR) loadByte(); s.cmd = C_WR; s.idx = 7; }
    return b;
}

// ---- the head ----
void HpTape::stopOp()
{
    if (s.op == WRITE) storeWord();
    else if (s.op == ERASE) {
        Pos a = s.rwPos, b = Pos(s.pos); if (a > b) std::swap(a, b);
        auto& t = track(); t.erase(at(t, a), t.lower_bound(b)); dirty = true;
    }
    s.op = IDLE; s.gap = NONE;
}
void HpTape::setOp(Op op)
{
    if (!s.in || s.stopped || op == s.op) return;
    const uint8_t was = s.op; const uint16_t word = s.word; const int8_t bit = s.bit;
    stopOp();
    s.op = op;
    if (op == IDLE) s.gap = Pos(s.pos);
    else if (op == READ) {
        auto& t = track(); auto it = t.lower_bound(Pos(s.pos));
        if (forward()) { s.reading = it != t.end(); if (s.reading) s.key = it->first; }
        else { s.reading = 0; while (it != t.begin()) { --it; if (it->first + wordLength(it->second) <= Pos(s.pos)) { s.reading = 1; s.key = it->first; break; } } }
        loadWord(); if (s.op == READ) s.gap = Pos(s.pos);
    } else if (op == WRITE) {
        if (was == READ && s.reading) {                          // goes on within the word that is under the head
            s.reading = 0;
            if (forward()) { s.bit = int8_t(bit - 1); s.word = uint16_t(word & 0xffff << (s.bit + 1)); s.rwPos = s.key; if (s.bit < 0) { s.bit = 15; s.word = 0; s.rwPos = s.next; } }
            else { s.bit = int8_t(bit + 1); s.word = uint16_t(s.bit < 16 ? word & 0xffff >> (16 - s.bit) : 0); s.rwPos = s.key + wordLength(word); if (s.bit > 15) { s.bit = 0; s.rwPos = s.next; } }
        } else { s.word = 0; s.bit = forward() ? 15 : 0; s.next = s.rwPos = Pos(s.pos); }
    } else s.rwPos = Pos(s.pos);
}
void HpTape::loadWord()
{
    if (!s.reading) { stopOp(); s.gap = Pos(s.pos); return; }
    auto it = track().find(s.key); if (it == track().end()) { s.reading = 0; stopOp(); s.gap = Pos(s.pos); return; }
    s.word = it->second;
    if (forward()) { s.bit = 15; s.next = s.key + bitLength(s.word >> 15 & 1); } else { s.bit = 0; s.next = s.key + wordLength(s.word) - bitLength(s.word & 1); }
}
void HpTape::storeWord()
{
    const bool fwd = forward();
    if (fwd ? s.bit == 15 : s.bit == 0) return;
    const Pos n = wordLength(s.word); if (!fwd) s.rwPos -= n;
    auto& t = track(); const Pos end = s.rwPos + n;
    t.erase(at(t, s.rwPos), t.lower_bound(end));
    auto after = t.lower_bound(end);
    // a word of zeros after it if there is room: no false gap within a record that is written again
    if (fwd && after != t.end() && after->first - end >= ZERO * 16) t[end] = 0;
    t[s.rwPos] = s.word; dirty = true; s.word = 0;
    if (fwd) { s.bit = 15; s.rwPos = end; } else s.bit = 0;
}

void HpTape::step(int cycles)
{
    if (!s.in || s.stopped) return;
    const double was = s.speed, before = s.pos;
    if (s.accel) {
        const double d = ACCEL * cycles;
        if (std::fabs(s.set - s.speed) <= d) { s.speed = s.set; s.accel = 0; } else s.speed += s.set > s.speed ? d : -d;
        if (was * s.speed < 0 && s.gap != NONE) s.gap = Pos(s.pos);
    }
    s.pos += (was + s.speed) / 2 * cycles;
    if (s.pos < 0) s.pos = 0; else if (s.pos > LENGTH) s.pos = LENGTH;
    if (Pos(before) / TICK != Pos(s.pos) / TICK) s.status |= 0x40;
    for (double h : HOLES) { const double p = h * INCH; if ((before < p) != (s.pos < p)) s.status |= 0x10; }
    if (s.op == READ || s.op == WRITE) {
        const bool fwd = forward();
        for (int guard = 0; guard < 64 && (s.op == READ || s.op == WRITE) && (fwd ? s.pos >= s.next : s.pos <= s.next); guard++) {
            if (s.op == READ) {
                const bool b = s.word >> s.bit & 1; bitRead(b);
                if (s.op != READ) continue;
                if (fwd ? --s.bit >= 0 : ++s.bit < 16) { const Pos n = bitLength(s.word >> s.bit & 1); s.next += fwd ? n : -n; continue; }
                auto& t = track(); auto it = t.find(s.key);
                if (it == t.end()) s.reading = 0;
                else if (fwd) { ++it; s.reading = it != t.end(); if (s.reading) s.key = it->first; }
                else { s.reading = it != t.begin(); if (s.reading) { --it; s.key = it->first; } }
                loadWord();
            } else {
                const bool b = bitWrite(); if (b) s.word |= uint16_t(1 << s.bit);
                const Pos n = bitLength(b); s.next += fwd ? n : -n;
                if (fwd ? --s.bit < 0 : ++s.bit > 15) storeWord();
            }
        }
    }
    if (s.accel || was != s.speed || s.cmd == C_STOPPING || s.cmd == C_STARTING) {
        if (s.speed == 0 && s.set == 0 && !s.accel) { stopOp(); s.stopped = 1; }
        motion();
    }
}
