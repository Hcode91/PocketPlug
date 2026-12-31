// PocketPlug - NEC uPD765 floppy disk controller, without DMA, and the .dsk images it reads
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Written from the chip's data sheet and the public description of the (extended) CPC disk image format:
// sectors of any size and number, error flags, and several copies of a sector that never reads the same twice.
// A byte waits for the processor instead of being lost; the end of the transfer is the terminal count or the last sector.
#pragma once
#include <algorithm>
#include <cstdint>
#include <cstring>
#include <string>
#include <vector>

struct DskImage {
    struct Sector { uint8_t c, h, r, n, st1, st2; uint32_t size; std::vector<uint8_t> data; int copy = 0; };   // size: of one copy
    struct Track { std::vector<Sector> s; uint8_t gap = 0x4e, fill = 0xe5, n = 2; };
    std::vector<Track> track;                           // cylinder * sides + side
    int cyls = 0, sides = 1;
    bool dirty = false;
    bool empty() const { return track.empty(); }
    Track* at(int c, int h) { return c < cyls && h < sides && c >= 0 ? &track[size_t(c * sides + h)] : nullptr; }
    void clear() { track.clear(); cyls = 0; dirty = false; }

    bool load(const std::vector<uint8_t>& d, std::string& error)
    {
        clear();
        bool ext = d.size() > 0x100 && !std::memcmp(d.data(), "EXTENDED", 8);
        if (!ext && (d.size() <= 0x100 || std::memcmp(d.data(), "MV - CPC", 8))) { error = "Not a disk image of this kind (.dsk)"; return false; }
        int c = d[0x30], h = std::max(1, std::min(2, int(d[0x31])));
        size_t p = 0x100;
        std::vector<Track> t(size_t(c * h));
        for (int i = 0; i < c * h; i++) {
            size_t len = ext ? size_t(d[size_t(0x34 + i)]) << 8 : size_t(d[0x32] | d[0x33] << 8);
            if (!len) continue;
            if (p + 0x100 > d.size() || std::memcmp(&d[p], "Track-Info", 10)) break;
            Track& k = t[size_t(i)];
            int n = d[p + 0x15]; k.n = d[p + 0x14]; k.gap = d[p + 0x16]; k.fill = d[p + 0x17];
            size_t q = p + 0x100;
            for (int s = 0; s < n && s < 29; s++) {
                const uint8_t* e = &d[p + 0x18 + size_t(s) * 8];
                Sector x { e[0], e[1], e[2], e[3], e[4], e[5], 0, {}, 0 };
                uint32_t want = 128u << std::min<int>(x.n & 7, 6), have = ext ? uint32_t(e[6] | e[7] << 8) : 128u << (k.n & 7);
                if (!have && !ext) have = want;
                size_t got = q < d.size() ? std::min<size_t>(have, d.size() - q) : 0;
                x.data.assign(d.begin() + long(std::min(q, d.size())), d.begin() + long(std::min(q, d.size()) + got));
                x.data.resize(have, k.fill);
                x.size = have > want && have % want == 0 && x.n < 6 ? want : have;
                q += have;
                k.s.push_back(x);
            }
            p += len;
        }
        cyls = c; sides = h; track = t;
        return true;
    }

    std::vector<uint8_t> save() const
    {
        std::vector<uint8_t> o(0x100, 0);
        std::memcpy(o.data(), "EXTENDED CPC DSK File\r\nDisk-Info\r\n", 34);
        std::memcpy(&o[0x22], "PocketPlug", 10);
        o[0x30] = uint8_t(cyls); o[0x31] = uint8_t(sides);
        for (size_t i = 0; i < track.size() && i < 204; i++) {
            const Track& k = track[i];
            if (k.s.empty()) continue;
            size_t p = o.size(); o.resize(p + 0x100, 0);
            std::memcpy(&o[p], "Track-Info\r\n", 12);
            o[p + 0x10] = uint8_t(int(i) / sides); o[p + 0x11] = uint8_t(int(i) % sides);
            o[p + 0x14] = k.n; o[p + 0x15] = uint8_t(k.s.size()); o[p + 0x16] = k.gap; o[p + 0x17] = k.fill;
            for (size_t s = 0; s < k.s.size(); s++) {
                const Sector& x = k.s[s];
                const uint8_t e[8] = { x.c, x.h, x.r, x.n, x.st1, x.st2, uint8_t(x.data.size()), uint8_t(x.data.size() >> 8) };
                std::memcpy(&o[p + 0x18 + s * 8], e, 8);
                o.insert(o.end(), x.data.begin(), x.data.end());
            }
            o.resize((o.size() + 0xff) & ~size_t(0xff), 0);
            o[0x34 + i] = uint8_t((o.size() - p) >> 8);
        }
        return o;
    }

    void format(int c, int h, int sectors, int first)
    {
        clear(); cyls = c; sides = h; track.resize(size_t(c * h));
        for (int i = 0; i < c * h; i++) for (int s = 0; s < sectors; s++)
            track[size_t(i)].s.push_back({ uint8_t(i / h), uint8_t(i % h), uint8_t(first + s), 2, 0, 0, 512, std::vector<uint8_t>(512, 0xe5), 0 });
    }
};

class Upd765 {
public:
    struct Drive { DskImage disk; int cylinders = 42; bool present = true; } drive[2];
    struct State {
        uint8_t cmd[9], res[7], id[4], buf[4];
        int32_t phase, count, need, wait, resAt, resLen;    // phase 0 command, 1 to the processor, 2 from it, 3 result, 4 looking
        int32_t cyl[2], target[2], step[2], seekEnd[2];     // seekEnd: 1 = waiting to be asked about, 2 = failed
        int32_t sec, pos, spin, sectorsDone, light;
        uint8_t st0, st1, st2, unit, head, irq, motor, ready, formatN, formatAt, tc, between;                  // between: 1 = another sector comes, 2 = that was the last
    } s {};
    int msTicks = 4000;                                     // processor cycles in a millisecond

    void reset() { int c0 = s.cyl[0], c1 = s.cyl[1]; uint8_t m = s.motor; s = State(); s.cyl[0] = c0; s.cyl[1] = c1; s.motor = m; }
    bool irq() const { return s.irq; }

    uint8_t status() const
    {
        uint8_t v = uint8_t((s.step[0] ? 1 : 0) | (s.step[1] ? 2 : 0));
        switch (s.phase) {
        case 0: v |= 0x80; if (s.count) v |= 0x10; break;
        case 1: v |= uint8_t(0x70 | (s.ready ? 0x80 : 0)); break;
        case 2: v |= uint8_t(0x30 | (s.ready ? 0x80 : 0)); break;
        case 3: v |= 0xd0; break;
        case 4: v |= 0x30; break;
        }
        return v;
    }

    uint8_t read()
    {
        if (s.phase == 3) {
            s.irq = 0;
            uint8_t v = s.res[s.resAt++];
            if (s.resAt >= s.resLen) { s.phase = 0; s.count = 0; }
            return v;
        }
        if (s.phase == 1 && s.ready) { uint8_t v = byteOut(); s.ready = 0; s.irq = 0; s.wait = BYTE; if (s.phase == 1) next(false); return v; }
        return 0xff;
    }

    void write(uint8_t d)
    {
        if (s.phase == 0) {
            if (!s.count) { s.cmd[0] = d; s.need = length(d); }
            else s.cmd[s.count] = d;
            if (++s.count >= s.need) begin();
        } else if (s.phase == 2 && s.ready) { s.ready = 0; s.irq = 0; s.wait = BYTE; byteIn(d); }
    }

    // the terminal count
    void tc(bool on)
    {
        if (on && !s.tc && (s.phase == 1 || s.phase == 2)) {
            if (s.phase == 2 && (s.cmd[0] & 31) == 0x0d) { finish(0, 0, 0); s.tc = on; return; }
            advance(); finish(0, 0, 0);
        }
        // between two sectors, or just after the last
        else if (on && !s.tc && s.phase == 4 && s.between) finish(0, 0, 0);
        s.tc = on;
    }

    void tick(int cycles)
    {
        if (s.light > 0) s.light -= cycles;
        for (int d = 0; d < 2; d++) if (s.step[d]) {
            s.step[d] -= cycles;
            if (s.step[d] > 0) continue;
            if (s.cyl[d] == s.target[d]) { s.step[d] = 0; s.seekEnd[d] = 1; s.irq = 1; continue; }
            s.cyl[d] += s.cyl[d] < s.target[d] ? 1 : -1;
            s.step[d] = msTicks * 2 + s.step[d];
            s.light = msTicks * 60;
        }
        if (s.wait > 0) {
            s.wait -= cycles;
            if (s.wait <= 0) {
                if (s.phase == 4) { if (s.between == 2) finish(0x40, 0x80, 0); else search(); }
                else if (s.phase == 1 || s.phase == 2) { s.ready = 1; s.irq = 1; }
            }
        }
    }

private:
    static constexpr int BYTE = 80;
    static int length(uint8_t c)
    {
        switch (c & 31) { case 0x02: case 0x05: case 0x06: case 0x09: case 0x0c: case 0x11: case 0x19: case 0x1d: return 9; case 0x03: case 0x0f: return 3; case 0x04: case 0x07: case 0x0a: return 2; case 0x0d: return 6; }
        return 1;
    }
    DskImage& disk() { return drive[s.unit & 1].disk; }
    bool isReady(int u) const { return u < 2 && drive[u].present && !drive[u].disk.empty() && s.motor; }
    // a drive of eighty cylinders passes a disk of forty at every other step
    int physical() const { const Drive& d = drive[s.unit & 1]; int c = s.cyl[s.unit & 1]; return d.cylinders > 45 && d.disk.cyls <= 45 ? c / 2 : c; }
    DskImage::Track* track() { return disk().at(physical(), s.head); }

    void result(int n) { s.phase = 3; s.resAt = 0; s.resLen = n; s.ready = 0; s.wait = 0; }
    void finish(int bad0, int st1, int st2)
    {
        s.res[0] = uint8_t(bad0 | s.head << 2 | s.unit); s.res[1] = uint8_t(st1); s.res[2] = uint8_t(st2);
        std::memcpy(s.res + 3, s.id, 4);
        result(7); s.irq = 1;
    }

    void begin()
    {
        int op = s.cmd[0] & 31;
        s.count = 0;
        if (op != 8 && op != 3 && length(s.cmd[0]) > 1) { s.unit = s.cmd[1] & 3; s.head = s.cmd[1] >> 2 & 1; }
        switch (op) {
        case 0x03: return;                                  // specify
        case 0x04: {                                        // sense drive
            int u = s.unit; bool r = u < 2 && drive[u].present;
            uint8_t v = uint8_t(s.cmd[1] & 7);
            if (r) { if (!s.cyl[u]) v |= 0x10; if (isReady(u)) v |= 0x20; if (drive[u].cylinders > 45) v |= 0x08; if (drive[u].disk.empty()) v |= 0x40; }
            s.res[0] = v; result(1); return;
        }
        case 0x07: case 0x0f: {                             // recalibrate, seek
            int u = s.unit;
            if (u > 1 || !drive[u].present) { s.seekEnd[u & 1] = 2 | u << 4; s.irq = 1; return; }
            s.target[u] = op == 7 ? 0 : std::min<int>(s.cmd[2], drive[u].cylinders);
            s.step[u] = msTicks; s.seekEnd[u] = 0;
            return;
        }
        case 0x08:                                          // what the last interrupt was for
            for (int d = 0; d < 2; d++) if (s.seekEnd[d]) {
                s.res[0] = uint8_t(s.seekEnd[d] & 2 ? 0x68 | s.seekEnd[d] >> 4 : 0x20 | d); s.res[1] = uint8_t(s.cyl[d]);
                s.seekEnd[d] = 0; s.irq = s.seekEnd[d ^ 1] != 0;
                result(2); return;
            }
            s.res[0] = 0x80; result(1); return;
        case 0x02: case 0x05: case 0x06: case 0x09: case 0x0a: case 0x0c: case 0x0d: case 0x11: case 0x19: case 0x1d: break;
        default: s.res[0] = 0x80; result(1); return;
        }
        if (op == 0x0a) std::memset(s.id, 0, 4); else std::memcpy(s.id, s.cmd + 2, 4);
        if (!isReady(s.unit)) { finish(0x48, 0, 0); return; }
        s.light = msTicks * 60; s.sectorsDone = 0; s.between = 0;
        s.phase = 4; s.wait = msTicks * (op == 0x02 ? 4 : 2);
    }

    void search()
    {
        int op = s.cmd[0] & 31;
        auto t = track();
        if (op == 0x0d) {
            if (!t) { finish(0x40, 1, 0); return; }
            s.formatN = s.cmd[3]; s.formatAt = 0; t->s.clear(); t->n = s.cmd[2]; t->fill = s.cmd[5]; t->gap = s.cmd[4];
            disk().dirty = true;
            if (!s.formatN) { finish(0, 0, 0); return; }
            s.phase = 2; s.wait = BYTE; return;
        }
        if (!t || t->s.empty()) { finish(0x40, 1, 0); return; }
        if (op == 0x0a) {
            const auto& x = t->s[size_t(s.spin++) % t->s.size()];
            s.id[0] = x.c; s.id[1] = x.h; s.id[2] = x.r; s.id[3] = x.n;
            finish(0, 0, 0); return;
        }
        bool deleted = op == 0x0c || op == 0x09, writes = op == 0x05 || op == 0x09;
        for (;;) {
            size_t n = t->s.size(), k; int wrong = 0;
            if (op == 0x02) { k = size_t(s.sectorsDone); if (k >= n) { finish(0x40, 1, 0); return; } }
            else {
                for (k = 0; k < n; k++) {
                    const auto& x = t->s[(k + size_t(s.spin)) % n];
                    if (x.r == s.id[2] && x.n == s.id[3] && x.c == s.id[0] && x.h == s.id[1]) break;
                    if (x.r == s.id[2] && x.c != s.id[0]) wrong = x.c == 0xff ? 2 : 0x10;
                }
                if (k == n) { finish(0x40, 4, wrong); return; }
                k = (k + size_t(s.spin)) % n; s.spin = int(k + 1);
            }
            const auto& x = t->s[k];
            if (!writes && op != 2 && (s.cmd[0] & 0x20) && !!(x.st2 & 0x40) != deleted) {       // passed over
                if (s.id[2] == s.cmd[6]) { finish(0x40, 0x80, 0); return; }
                s.id[2]++; continue;
            }
            s.sec = int(k); s.pos = 0;
            break;
        }
        s.phase = writes ? 2 : 1; s.wait = BYTE;
    }

    int bytes() const { return s.id[3] ? 128 << std::min<int>(s.id[3], 7) : s.cmd[8] ? std::min<int>(s.cmd[8], 128) : 128; }

    uint8_t byteOut()
    {
        auto& x = track()->s[size_t(s.sec)];
        size_t copies = x.size ? std::max<size_t>(1, x.data.size() / x.size) : 1, at = size_t(x.copy) % copies * x.size + size_t(s.pos);
        s.light = msTicks * 60;
        return uint32_t(s.pos) < x.size && at < x.data.size() ? x.data[at] : 0x4e;
    }

    // a byte has gone by; at the end of the sector the next one, or the end
    void next(bool wrote)
    {
        if (++s.pos < bytes()) return;
        auto& x = track()->s[size_t(s.sec)];
        x.copy++;
        int op = s.cmd[0] & 31, st1 = x.st1 & 0x25, st2 = x.st2 & 0x21;
        bool mark = !wrote && !!(x.st2 & 0x40) != (op == 0x0c);
        if (wrote) st1 = st2 = 0;
        if (op == 0x02) { if (++s.sectorsDone >= s.cmd[6]) { finish(0, 0, 0); return; } s.phase = 4; s.wait = BYTE * 60; return; }
        if ((st1 & 0x20) || mark) { finish(0x40, st1, st2 | (mark ? 0x40 : 0)); return; }
        if (s.id[2] == s.cmd[6]) {
            if ((s.cmd[0] & 0x80) && !s.head && drive[s.unit & 1].disk.sides > 1) { s.head = 1; s.id[1] ^= 1; s.id[2] = 1; }
            else { s.id[0]++; s.id[2] = 1; s.between = 2; s.phase = 4; s.wait = BYTE * 20; return; }
        } else s.id[2]++;
        s.between = 1; s.phase = 4; s.wait = BYTE * 60;
    }
    // stopped in the middle or right after a sector: which one comes next
    void advance()
    {
        if (s.pos == 0) return;
        if (s.id[2] == s.cmd[6]) { s.id[0]++; s.id[2] = 1; } else s.id[2]++;
    }

    void byteIn(uint8_t d)
    {
        int op = s.cmd[0] & 31;
        s.light = msTicks * 60;
        if (op == 0x0d) {
            s.buf[s.formatAt++] = d;
            if (s.formatAt < 4) return;
            s.formatAt = 0;
            uint32_t n = 128u << std::min<int>(s.cmd[2] & 7, 6);
            track()->s.push_back({ s.buf[0], s.buf[1], s.buf[2], s.buf[3], 0, 0, n, std::vector<uint8_t>(n, s.cmd[5]), 0 });
            if (!--s.formatN) finish(0, 0, 0);
            return;
        }
        auto& x = track()->s[size_t(s.sec)];
        if (!s.pos) { x.data.resize(x.size); x.st1 = 0; x.st2 = op == 0x09 ? 0x40 : 0; disk().dirty = true; }
        if (uint32_t(s.pos) < x.size) x.data[size_t(s.pos)] = d;
        next(true);
    }
};
