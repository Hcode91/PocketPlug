// PocketPlug - Western Digital WD1770 / FD179x working on images of whole sectors
// SPDX-License-Identifier: BSD-3-Clause
//
// The command and status behaviour of MAME's wd_fdc (Olivier Galibert; BSD-3-Clause) where programs can see it, without
// bit-level timing: a byte is never lost when the processor is late. The machine says where a sector is and keeps the disk.
#pragma once
#include <cstdint>
#include <cstring>
#include <vector>

class Wd1770Sectors {
public:
    struct Disk {
        std::vector<uint8_t> data;
        int tracks = 80, sides = 2, sectors = 9, size = 512, first = 1;
        bool dirty = false, changed = false, readOnly = false;
        bool empty() const { return data.empty(); }
        long offset(int t, int s, int n) const
        {
            if (t < 0 || t >= tracks || s >= sides || n < first || n >= first + sectors) return -1;
            long o = ((long(t) * sides + s) * sectors + n - first) * size;
            return o + size <= long(data.size()) ? o : -1;
        }
    };
    // (the heads are the drives', and stay where they are when another is selected)
    struct State {
        uint8_t status, track, sector, data, cmd, intrq, drq, phase, dirIn, typeI;
        uint8_t head[4];
        int32_t wait, pos, len, light, turn;
        uint8_t buf[6400];
    } s {};
    Disk* disk = nullptr;
    int drive = 0, side = 0;
    bool wd1770 = true;                 // its motor bit in the status, otherwise "head loaded" and "ready"
    int perByte = 64;                   // clocks of tick() from one byte to the next

    void reset() { uint8_t h[4]; std::memcpy(h, s.head, 4); s = State(); std::memcpy(s.head, h, 4); s.sector = 1; s.typeI = 1; }

    uint8_t read(int r)
    {
        switch (r & 3) {
        case 0: {
            s.intrq = 0;
            uint8_t v = s.status;
            if (s.typeI) {
                v &= uint8_t(~0x06);
                if (!s.head[drive & 3]) v |= 0x04;
                if (disk && !disk->empty() && s.turn < perByte * 200) v |= 0x02;
                if (disk && disk->readOnly) v |= 0x40;
            } else v = uint8_t((v & ~0x02) | (s.drq ? 0x02 : 0));
            if (wd1770) { if (s.light > 0) v |= 0x80; } else if (!disk || disk->empty()) v |= 0x80;
            return v;
        }
        case 1: return s.track;
        case 2: return s.sector;
        default: if (s.drq && (s.phase == READ)) s.drq = 0; return s.data;
        }
    }
    void write(int r, uint8_t d)
    {
        switch (r & 3) {
        case 0: command(d); break;
        case 1: if (!(s.status & 1)) s.track = d; break;
        case 2: s.sector = d; break;
        default: s.data = d; if (s.drq && (s.phase == WRITE || s.phase == FORMAT)) s.drq = 0; break;
        }
    }
    void tick(int clocks)
    {
        s.turn += clocks; if (s.turn >= perByte * 6250) s.turn -= perByte * 6250;
        if (!s.phase) { if (s.light > 0) s.light -= clocks; return; }
        s.light = perByte * 60000;
        if ((s.wait -= clocks) > 0) return;
        switch (s.phase) {
        case SEEK: finish(0); break;
        case MISSING: finish(0x10); break;
        case READ:
            if (s.drq) { s.wait = 1; return; }
            if (s.pos < s.len) { s.data = s.buf[s.pos++]; s.drq = 1; s.wait = perByte; }
            else if (s.cmd >> 4 == 9) { s.sector++; sector(); }
            else finish(0);
            break;
        case WRITE: case FORMAT:
            if (s.drq) { s.wait = 1; return; }
            s.buf[s.pos++] = s.data;
            if (s.pos < s.len) { s.drq = 1; s.wait = perByte; }
            else if (s.phase == FORMAT) { format(); finish(0); }
            else { long o = at(); if (o >= 0) { std::memcpy(&disk->data[size_t(o)], s.buf, size_t(s.len)); disk->dirty = true; }
                   if (s.cmd >> 4 == 11) { s.sector++; sector(); } else finish(0); }
            break;
        }
    }
    bool light() const { return s.light > 0 && s.phase; }

private:
    enum { IDLE, SEEK, READ, WRITE, FORMAT, MISSING };
    long at() const { return disk && !disk->empty() && s.track == s.head[drive & 3] ? disk->offset(s.track, side, s.sector) : -1; }
    void finish(uint8_t st) { s.status = st; s.phase = IDLE; s.intrq = 1; s.drq = 0; }
    void sector()
    {
        long o = at();
        if (o < 0) { s.phase = MISSING; s.wait = perByte * 12500; return; }
        s.len = disk->size; s.pos = 0; s.wait = perByte * 300;
        if ((s.cmd & 0xe0) == 0x80) { s.phase = READ; std::memcpy(s.buf, &disk->data[size_t(o)], size_t(s.len)); }
        else { s.phase = WRITE; s.drq = 1; s.wait = perByte * 2; }
    }
    void command(uint8_t c)
    {
        uint8_t& h = s.head[drive & 3];
        if (c >> 4 == 13) {
            bool busy = s.phase; s.phase = IDLE; s.status = 0; s.drq = 0; if (!busy) s.typeI = 1;
            s.intrq = c & 15 ? 1 : 0; return;
        }
        if (s.phase) return;
        s.cmd = c; s.intrq = 0; s.drq = 0; s.status = 1; s.light = perByte * 60000;
        s.typeI = !(c & 0x80);
        if (!(c & 0x80)) {
            int from = h;
            auto go = [&](int t) { h = uint8_t(t < 0 ? 0 : t > 83 ? 83 : t); if (disk && !disk->empty()) disk->changed = false; };
            switch (c >> 5) {
            case 0: if (c & 0x10) { int d = s.data - s.track; if (d) s.dirIn = d > 0; go(h + d); s.track = s.data; } else { go(0); s.track = 0; } break;
            case 1: go(h + (s.dirIn ? 1 : -1)); if (c & 0x10) s.track = uint8_t(s.track + (s.dirIn ? 1 : -1)); break;
            case 2: s.dirIn = 1; go(h + 1); if (c & 0x10) s.track++; break;
            case 3: s.dirIn = 0; go(h - 1); if (c & 0x10) s.track--; break;
            }
            int n = from > h ? from - h : h - from;
            s.phase = SEEK; s.wait = perByte * (100 + n * 190);
            if (c & 4 && (!disk || disk->empty() || s.track != h)) { s.phase = MISSING; s.wait = perByte * 12500; }
            return;
        }
        if (!disk || disk->empty()) { s.phase = MISSING; s.wait = perByte * 12500; return; }
        if ((c & 0xa0) == 0xa0 && (c & 0xf0) != 0xe0 && disk->readOnly) { s.phase = IDLE; s.status = 0x40; s.intrq = 1; return; }
        switch (c >> 4) {
        case 8: case 9: case 10: case 11: sector(); break;
        case 12: {                                                          // the next sector's address
            int n = disk->first + (s.turn / perByte) * disk->sectors / 6250 % disk->sectors, code = disk->size == 128 ? 0 : disk->size == 256 ? 1 : disk->size == 512 ? 2 : 3;
            if (h >= disk->tracks) { s.phase = MISSING; s.wait = perByte * 12500; return; }
            const uint8_t id[6] = { h, uint8_t(side), uint8_t(n), uint8_t(code), 0, 0 };
            std::memcpy(s.buf, id, 6); s.sector = h; s.len = 6; s.pos = 0; s.phase = READ; s.wait = perByte * 300; break;
        }
        case 15: s.len = 6250; s.pos = 0; s.phase = FORMAT; s.drq = 1; s.wait = perByte * 2; break;
        default: s.phase = MISSING; s.wait = perByte * 6250; break;
        }
    }
    // a track as it's written by a formatting program: the sectors' addresses and what's in them
    void format()
    {
        int t = 0, sd = 0, n = -1;
        for (int i = 0; i + 5 < s.len; i++) {
            if (s.buf[i] == 0xfe) { t = s.buf[i + 1]; sd = s.buf[i + 2]; n = s.buf[i + 3]; i += 5; }
            else if (s.buf[i] == 0xfb && n >= 0) {
                long o = disk->offset(t, sd, n);
                if (o >= 0 && t == s.head[drive & 3] && i + disk->size < s.len) { std::memcpy(&disk->data[size_t(o)], &s.buf[i + 1], size_t(disk->size)); disk->dirty = true; }
                i += disk->size; n = -1;
            }
        }
    }
};
