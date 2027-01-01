// PocketPlug - Fujitsu MB8877 / Western Digital FD179x with disks kept sector by sector (.d77 .d88)
// SPDX-License-Identifier: BSD-3-Clause
//
// For the Japanese computers whose copy protections live in odd sectors: any numbers and sizes, deleted ones, ones with bad
// checksums, in the order they come round. Where on the track the head is counts; the datasheet's commands and status bits.
#pragma once
#include <algorithm>
#include <cstdint>
#include <cstring>
#include <fstream>
#include <iterator>
#include <string>
#include <vector>

struct D88Disk {
    struct Sector { uint8_t c, h, r, n, density, deleted, status; std::vector<uint8_t> data; int pos = 0; };
    using Track = std::vector<Sector>;
    std::vector<Track> track = std::vector<Track>(164);
    uint8_t head[0x20] {};
    bool in = false, readOnly = false, dirty = false;

    void clear() { for (auto& t : track) t.clear(); in = dirty = readOnly = false; std::memset(head, 0, sizeof(head)); }

    // the which-th image of a file that may hold several
    bool load(const std::vector<uint8_t>& d, int which, std::string& error)
    {
        clear();
        auto u32 = [&](size_t p) { return p + 4 <= d.size() ? uint32_t(d[p] | d[p + 1] << 8 | d[p + 2] << 16) | uint32_t(d[p + 3]) << 24 : 0u; };
        size_t base = 0;
        for (int i = 0; ; i++) {
            const size_t n = u32(base + 0x1c);
            if (base + 0x2b0 > d.size() || n < 0x2a0) { error = i ? "There's no such disk in this file" : "Not a disk image of this kind (.d77, .d88)"; return false; }
            if (i == which) break;
            base += n;
        }
        const size_t end = std::min(d.size(), base + u32(base + 0x1c));
        std::copy_n(&d[base], 0x20, head); readOnly = head[0x1a] & 0x10;
        const size_t first = u32(base + 0x20) ? u32(base + 0x20) : 0x2b0, tracks = std::min<size_t>(164, (std::min<size_t>(first, 0x2b0) - 0x20) / 4);
        for (size_t t = 0; t < tracks; t++) {
            size_t p = u32(base + 0x20 + t * 4); if (!p) continue;
            p += base;
            int n = -1;
            for (int i = 0; p + 16 <= end && (n < 0 || i < n) && i < 128; i++) {
                if (n < 0) n = d[p + 4] | d[p + 5] << 8;
                if (!n) break;
                const size_t size = size_t(d[p + 14] | d[p + 15] << 8);
                if (p + 16 + size > end || size > 0x4000) break;
                track[t].push_back({ d[p], d[p + 1], d[p + 2], d[p + 3], d[p + 6], d[p + 7], d[p + 8], { d.begin() + long(p + 16), d.begin() + long(p + 16 + size) } });
                p += 16 + size;
            }
            place(track[t]);
        }
        in = true;
        return true;
    }
    static int count(const std::vector<uint8_t>& d)
    {
        int n = 0;
        for (size_t b = 0; b + 0x2b0 <= d.size(); n++) { size_t s = size_t(d[b + 0x1c] | d[b + 0x1d] << 8 | d[b + 0x1e] << 16); if (s < 0x2a0) break; b += s; }
        return n;
    }
    void blank() { clear(); in = true; dirty = false; }

    std::vector<uint8_t> save() const
    {
        std::vector<uint8_t> o(0x2b0, 0); std::copy_n(head, 0x20, o.data());
        auto put = [&](size_t p, size_t v) { for (int i = 0; i < 4; i++) o[p + size_t(i)] = uint8_t(v >> (i * 8)); };
        for (size_t t = 0; t < 164; t++) {
            if (track[t].empty()) continue;
            put(0x20 + t * 4, o.size());
            for (auto& s : track[t]) {
                const uint8_t h[16] = { s.c, s.h, s.r, s.n, uint8_t(track[t].size()), uint8_t(track[t].size() >> 8), s.density, s.deleted, s.status, 0, 0, 0, 0, 0, uint8_t(s.data.size()), uint8_t(s.data.size() >> 8) };
                o.insert(o.end(), h, h + 16); o.insert(o.end(), s.data.begin(), s.data.end());
            }
        }
        put(0x1c, o.size());
        return o;
    }

    // where the sectors stand on a track of 6250 bytes
    static void place(Track& t)
    {
        int all = 146; for (auto& s : t) all += 62 + int(s.data.size());
        const int gap = t.empty() ? 0 : std::clamp((6250 - 200 - all) / int(t.size()), 0, 84);
        const double squeeze = all > 6200 ? 6200.0 / all : 1; double p = 146;
        for (auto& s : t) { s.pos = int(p * squeeze); p += 62 + double(s.data.size()) + gap; }
    }
};

class D88Fdc {
public:
    static constexpr int TURN = 6250;
    struct State {
        uint8_t status, track, sector, data, cmd, intrq, drq, phase, dirIn, typeI, side, drive, motor;
        uint8_t head[4];
        int32_t wait, pos, len, late, index; int64_t clock; double light;
        uint8_t buf[0x4000 + 16];
    } s {};
    D88Disk* disk[4] {};
    double perByte = 57;                        // the caller's clocks for 32 microseconds

    void reset() { uint8_t h[4]; std::memcpy(h, s.head, 4); s = State(); std::memcpy(s.head, h, 4); s.typeI = 1; s.sector = 1; }
    bool light() const { return s.light > 0; }
    bool ready() const { return disk[s.drive & 3] && disk[s.drive & 3]->in; }

    uint8_t read(int r)
    {
        switch (r & 3) {
        case 0: {
            uint8_t v = s.status; s.intrq = 0;
            if (!ready()) v |= 0x80;
            if (s.typeI) {
                v &= uint8_t(~0x06);
                if (!s.head[s.drive & 3]) v |= 4;
                if (ready() && turn() < 120) v |= 2;
                if (ready() && disk[s.drive & 3]->readOnly) v |= 0x40;
            } else v = uint8_t((v & ~2) | (s.drq ? 2 : 0));
            return v;
        }
        case 1: return s.track;
        case 2: return s.sector;
        default: if (s.phase == READ) s.drq = 0; return s.data;
        }
    }
    void write(int r, uint8_t d)
    {
        switch (r & 3) {
        case 0: command(d); break;
        case 1: s.track = d; break;                 // also while it seeks: Wizardry does
        case 2: s.sector = d; break;
        default: s.data = d; if (s.phase == WRITE || s.phase == FORMAT) s.drq = 0; break;
        }
    }
    void tick(int clocks)
    {
        s.clock += clocks;
        if (s.light > 0) s.light -= clocks;
        if (!s.phase || (s.wait -= clocks) > 0) return;
        switch (s.phase) {
        case SEEK: done(s.cmd & 4 && !matches() ? 0x10 : 0); break;
        case MISSING: done(uint8_t(s.late)); break;
        case READ:
            if (s.drq && s.late < 4) { s.late++; s.wait = int(perByte); return; }            // a slow program gets a little longer than it really would
            if (s.drq) s.status |= 4;
            s.late = 0;
            if (s.pos < s.len) { s.data = s.buf[s.pos++]; s.drq = 1; s.wait += int(perByte); return; }
            s.drq = 0;
            if (s.cmd >> 4 == 9 && !(s.status & 0x18)) { s.sector++; find(); } else done(s.status & 0x3c);
            break;
        case WRITE: case FORMAT:
            if (s.drq && s.late < 4) { s.late++; s.wait = int(perByte); return; }
            if (s.drq) s.status |= 4;
            s.late = 0; s.buf[s.pos++] = s.data;
            if (s.pos < s.len) { s.drq = 1; s.wait += int(perByte); return; }
            s.drq = 0;
            if (s.phase == FORMAT) { format(); done(s.status & 4); break; }
            if (auto* q = at(s.index)) { std::memcpy(q->data.data(), s.buf, std::min(q->data.size(), size_t(s.len))); q->deleted = s.cmd & 1 ? 0x10 : 0; q->status = 0; disk[s.drive & 3]->dirty = true; }
            if (s.cmd >> 4 == 11) { s.sector++; find(); } else done(s.status & 4);
            break;
        }
    }

private:
    enum { IDLE, SEEK, READ, WRITE, FORMAT, MISSING };
    int turn() const { return int(int64_t(double(s.clock) / perByte) % TURN); }
    D88Disk::Track* here() const
    {
        int t = s.head[s.drive & 3] * 2 + (s.side & 1);
        return ready() && t < 164 ? &disk[s.drive & 3]->track[size_t(t)] : nullptr;
    }
    D88Disk::Sector* at(int i) const { auto* t = here(); return t && i >= 0 && i < int(t->size()) ? &(*t)[size_t(i)] : nullptr; }
    bool matches() const { auto* t = here(); if (t) for (auto& q : *t) if (q.c == s.track && q.status != 0xa0) return true; return false; }
    void done(uint8_t st) { s.status = st; s.phase = IDLE; s.intrq = 1; s.drq = 0; }
    void give_up(uint8_t st, int turns = 5) { s.phase = MISSING; s.late = st; s.wait = int(perByte * TURN * turns); }
    int until(int pos) const { int d = pos - turn(); return d < 0 ? d + TURN : d; }

    // the sector with this number, as it comes round next
    void find()
    {
        auto* t = here(); int best = -1, near = TURN * 2; bool bad = false;
        if (t) for (int i = 0; i < int(t->size()); i++) {
            auto& q = (*t)[size_t(i)];
            if (q.c != s.track || q.r != s.sector || (s.cmd & 2 && (q.h & 1) != (s.cmd >> 3 & 1))) continue;
            if (q.status == 0xa0) { bad = true; continue; }
            if (q.status == 0xe0 || q.status == 0xf0) continue;
            int d = until(q.pos); if (d < near) { near = d; best = i; }
        }
        if (best < 0) { give_up(bad ? 0x18 : 0x10); return; }
        auto& q = (*t)[size_t(best)];
        s.index = best; s.pos = 0; s.len = 128 << (q.n & 3); s.late = 0;
        if (s.len > int(q.data.size()) && !q.data.empty()) s.len = int(q.data.size());
        s.status = uint8_t(1 | (q.status == 0xb0 ? 8 : 0));
        if (!(s.cmd & 0x20)) {
            if (q.deleted) s.status |= 0x20;
            std::memset(s.buf, 0, size_t(s.len)); std::memcpy(s.buf, q.data.data(), std::min(q.data.size(), size_t(s.len)));
            s.phase = READ; s.wait = int(perByte * (near + 60));
        } else { s.phase = WRITE; s.drq = 1; s.wait = int(perByte * (near + 40)); }
    }

    void command(uint8_t c)
    {
        uint8_t& h = s.head[s.drive & 3];
        if (c >> 4 == 13) {
            const bool busy = s.phase; s.phase = IDLE; s.drq = 0; s.status &= uint8_t(~1);
            if (!busy) { s.typeI = 1; s.status = 0; }
            s.intrq = c & 8 ? 1 : 0; return;
        }
        if (s.phase) return;
        s.cmd = c; s.intrq = 0; s.drq = 0; s.status = 1; s.light = perByte * TURN * 2; s.typeI = !(c & 0x80); s.late = 0;
        if (!(c & 0x80)) {
            const int from = h;
            auto go = [&](int t) { h = uint8_t(std::clamp(t, 0, 81)); };
            switch (c >> 5) {
            case 0: if (c & 0x10) { int d = s.data - s.track; if (d) s.dirIn = d > 0; go(h + d); s.track = s.data; } else { go(0); s.track = 0; } break;
            case 1: go(h + (s.dirIn ? 1 : -1)); if (c & 0x10) s.track = uint8_t(s.track + (s.dirIn ? 1 : -1)); break;
            case 2: s.dirIn = 1; go(h + 1); if (c & 0x10) s.track++; break;
            case 3: s.dirIn = 0; go(h - 1); if (c & 0x10) s.track--; break;
            }
            s.phase = SEEK; s.wait = int(perByte * (20 + std::abs(from - h) * 94));
            return;
        }
        if (!ready()) { give_up(0x80, 1); return; }
        if (((c & 0xe0) == 0xa0 || (c & 0xf0) == 0xf0) && disk[s.drive & 3]->readOnly) { done(0x40); return; }
        switch (c >> 4) {
        case 8: case 9: case 10: case 11: find(); break;
        case 12: {
            auto* t = here(); int best = -1, near = TURN * 2;
            if (t) for (int i = 0; i < int(t->size()); i++) { int d = until((*t)[size_t(i)].pos); if (d < near) { near = d; best = i; } }
            if (best < 0) { give_up(0x10); return; }
            auto& q = (*t)[size_t(best)];
            uint8_t id[6] = { q.c, q.h, q.r, q.n, 0, 0 }; crc(id, 4, id + 4);
            std::memcpy(s.buf, id, 6); s.sector = q.c; s.len = 6; s.pos = 0; s.phase = READ; s.wait = int(perByte * (near + 16));
            if (q.status == 0xa0) s.status |= 8;
            break;
        }
        case 14: whole(); s.pos = 0; s.len = TURN; s.phase = READ; s.wait = int(perByte * until(0)); break;
        default: s.pos = 0; s.len = TURN; s.phase = FORMAT; s.drq = 1; s.wait = int(perByte * (until(0) + 1)); break;
        }
    }

    static void crc(const uint8_t* d, int n, uint8_t* out, uint8_t mark = 0xfe)
    {
        uint16_t c = 0xcdb4;                                    // after three A1s
        auto add = [&](uint8_t v) { c ^= uint16_t(v << 8); for (int i = 0; i < 8; i++) c = uint16_t(c & 0x8000 ? c << 1 ^ 0x1021 : c << 1); };
        add(mark); for (int i = 0; i < n; i++) add(d[i]);
        out[0] = uint8_t(c >> 8); out[1] = uint8_t(c);
    }
    // everything on the track, gaps and marks too
    void whole()
    {
        std::memset(s.buf, 0x4e, TURN);
        auto* t = here(); if (!t) return;
        for (auto& q : *t) {
            int p = q.pos; auto put = [&](uint8_t v) { if (p < TURN) s.buf[p] = v; p++; };
            for (int i = 0; i < 12; i++) put(0);
            for (int i = 0; i < 3; i++) put(0xa1);
            uint8_t id[6] = { q.c, q.h, q.r, q.n, 0, 0 }; crc(id, 4, id + 4);
            put(0xfe); for (uint8_t v : id) put(v);
            for (int i = 0; i < 22; i++) put(0x4e);
            for (int i = 0; i < 12; i++) put(0);
            for (int i = 0; i < 3; i++) put(0xa1);
            put(q.deleted ? 0xf8 : 0xfb); for (uint8_t v : q.data) put(v);
            uint8_t e[2]; crc(q.data.data(), int(q.data.size()), e, q.deleted ? 0xf8 : 0xfb); put(e[0]); put(e[1]);
        }
    }
    // a track as a formatting program writes it
    void format()
    {
        auto* t = here(); if (!t) return;
        D88Disk::Track n;
        for (int i = 0; i + 5 < s.len; i++) {
            if (s.buf[i] == 0xfe && i && s.buf[i - 1] == 0xf5) { n.push_back({ s.buf[i + 1], s.buf[i + 2], s.buf[i + 3], s.buf[i + 4], 0, 0, 0, {} }); i += 4; }
            else if ((s.buf[i] == 0xfb || s.buf[i] == 0xf8) && i && s.buf[i - 1] == 0xf5 && !n.empty() && n.back().data.empty()) {
                auto& q = n.back(); const int size = 128 << (q.n & 3); q.deleted = s.buf[i] == 0xf8 ? 0x10 : 0;
                for (int k = 1; k <= size; k++) q.data.push_back(i + k < s.len ? s.buf[i + k] : 0xe5);
                i += size;
            }
        }
        n.erase(std::remove_if(n.begin(), n.end(), [](auto& q) { return q.data.empty(); }), n.end());
        D88Disk::place(n); *t = n; disk[s.drive & 3]->dirty = true;
    }
};
