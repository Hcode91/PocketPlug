// PocketPlug - Heathkit H11: see lsi11.h
// SPDX-License-Identifier: BSD-3-Clause
#include "lsi11.h"
#include <algorithm>
#include <cmath>
#include <cstring>

namespace {
enum { C = 1, V = 2, Z = 4, N = 8 };
constexpr uint16_t CSR = 0177170;
// where logical sector n (0 - 2001) lies: two to one, six further on each track, the first track last
size_t place(int n) { const int t = n / 26, k = n % 26; return size_t((t + 1) % 77) * 26 + size_t((k * 2 + (k > 12 ? 1 : 0) + 6 * t) % 26); }
}

void Lsi11::reset() { s = State(); s.xdone = 1; s.odt = 1; s.cs = 0x20; s.two = disk[0].data.size() > 300000; say("\r\n" + octal(s.r[7]) + "\r\n@"); }

bool Lsi11::take(std::vector<uint8_t> d, Disk& out)
{
    if (d.size() == 256000) d.resize(256256, 0);
    if (d.size() != 256256 && d.size() != 512512) return false;
    // block by block rather than as on the disk? Then it begins with its boot block (NOP), and the home block is at 01000
    const size_t n = d.size() / 2002;
    auto home = [&](bool straight) {
        uint8_t b[512]; for (size_t i = 0; i < 512; i += n) { const int k = int((512 + i) / n); std::copy_n(&d[(straight ? size_t(k) : place(k)) * n], n, b + i); }
        return !memcmp(b + 0x1f0, "DECRT11A", 8);
    };
    if (!home(false) && (home(true) || (d[0] == 0xa0 && d[1] == 0))) {
        std::vector<uint8_t> o(d.size());
        for (int k = 0; k < 2002; k++) std::copy_n(&d[size_t(k) * n], n, &o[place(k) * n]);
        d.swap(o);
    }
    out.data.swap(d); out.dirty = false;
    return true;
}

// what the bootstrap does: block 0 to address 0, and off it goes with the drive's number in R0
void Lsi11::boot()
{
    const auto& d = disk[0].data;
    if (d.empty()) { say("\r\n?NO DISK\r\n@"); s.odt = 1; return; }
    s.two = d.size() > 300000;
    const size_t n = d.size() / 2002;
    for (size_t i = 0; i < 512; i += n) std::copy_n(&d[place(int(i / n)) * n], n, s.ram + i);
    std::fill_n(s.r, 6, uint16_t(0)); s.r[1] = CSR; s.r[6] = 01000; s.r[7] = 0; s.ps = 0; s.odt = s.wait = s.clock = s.line = 0; s.lamp = 20;
}

// ---- memory and the devices at the top ----
uint16_t Lsi11::rd(uint16_t a) { a &= 0xfffe; m_cost += 2; return a < 0xe000 ? uint16_t(s.ram[a] | s.ram[a + 1] << 8) : device(a); }
void Lsi11::wr(uint16_t a, uint16_t d) { a &= 0xfffe; m_cost += 2; if (a < 0xe000) { s.ram[a] = uint8_t(d); s.ram[a + 1] = uint8_t(d >> 8); } else device(a, d, 3); }
uint8_t Lsi11::rdb(uint16_t a) { m_cost += 2; return a < 0xe000 ? s.ram[a] : uint8_t(device(a & 0xfffe) >> (a & 1 ? 8 : 0)); }
void Lsi11::wrb(uint16_t a, uint8_t d) { m_cost += 2; if (a < 0xe000) s.ram[a] = d; else device(a & 0xfffe, uint16_t(d | d << 8), a & 1 ? 2 : 1); }

uint16_t Lsi11::device(uint16_t a)
{
    switch (a) {
    case 0177560: return uint16_t((s.rcsr & 0x40) | (s.rdone ? 0x80 : 0));
    case 0177562: s.rdone = s.rirq = 0; return s.rbuf;
    case 0177564: return uint16_t((s.xcsr & 0x40) | (s.xdone ? 0x80 : 0));
    case 0177566: return 0;
    case 0177546: return s.line ? 0x40 : 0;
    case CSR: return s.cs & (s.two ? 0xbff0 : 0x80e0);                // (what was asked for isn't shown)
    case CSR + 2:
        if (s.phase == 2) { const uint8_t v = s.buf[s.at & 127]; s.cs &= uint16_t(~0x80); if (++s.at == 128) { s.phase = 0; s.due = 60; } else s.cs |= 0x80; return v; }
        return s.db;
    }
    throw Fault { 4 };
}
void Lsi11::device(uint16_t a, uint16_t d, int lane)
{
    switch (a) {
    case 0177560: if (lane & 1) { if (d & 0x40 && !(s.rcsr & 0x40) && s.rdone) s.rirq = 1; s.rcsr = d & 0x40; if (!s.rcsr) s.rirq = 0; } return;
    case 0177562: return;
    case 0177564: if (lane & 1) { if (d & 0x40 && !(s.xcsr & 0x40) && s.xdone) s.xirq = 1; s.xcsr = d & 0x40; if (!s.xcsr) s.xirq = 0; } return;
    case 0177566: if (lane & 1) { s.xbuf = d & 0x7f; s.xdone = s.xirq = 0; s.sent = 1; } return;
    case 0177546: if (lane & 1) { s.line = d & 0x40 ? 1 : 0; if (!s.line) s.clock = 0; } return;
    case CSR: if (lane == 3) floppy(d); else floppy(lane == 1 ? uint16_t(d & 0xff) : uint16_t((d & 0xff00) | (s.cs & 0x5e))); return;
    case CSR + 2: feed(d); return;
    }
    throw Fault { 4 };
}

// ---- floppy drives: the controller holds one sector ----
void Lsi11::floppy(uint16_t d)
{
    if (d & 0x4000) { s.cs = uint16_t(0x20 | (s.two ? 0x800 : 0)); s.es = uint16_t(4 | (disk[0].data.empty() ? 0 : 0x80)); s.db = s.es; s.phase = 0; s.due = 0; s.dirq = 0; return; }
    const bool was = s.cs & 0x40;
    if (d & 0x40 && !was && s.cs & 0x20 && !(d & 1)) s.dirq = 1;
    if (!(d & 0x40)) s.dirq = 0;
    s.cs = uint16_t((s.cs & 0xa0) | (d & (s.two ? 0x3750 : 0x50)) | (s.two ? 0x800 : 0) | (d & 0x0e));
    if (!(d & 1) || s.due) return;
    s.cs &= uint16_t(~0x80a0); s.dirq = 0; s.fn = d >> 1 & 7; s.unit = d >> 4 & 1; s.at = 0; s.es = 0;
    switch (s.fn) {
    case 0: if (!s.two) { s.phase = 1; s.cs |= 0x80; break; } s.phase = 5; s.cs |= 0x80; break;
    case 1: if (!s.two) { s.phase = 2; s.cs |= 0x80; break; } s.phase = 5; s.cs |= 0x80; break;
    case 2: case 3: case 6: s.phase = 3; s.cs |= 0x80; break;
    case 4: if (s.two) { s.phase = 7; s.cs |= 0x80; } else { s.phase = 0; s.due = 60; } break;
    case 5: s.phase = 0; s.due = 400; break;
    default: if (s.two) { s.phase = 8; s.cs |= 0x80; } else { s.phase = 0; s.due = 60; } break;
    }
}
void Lsi11::feed(uint16_t d)
{
    s.db = d; if (!(s.cs & 0x80)) return;
    s.cs &= uint16_t(~0x80);
    switch (s.phase) {
    case 1: s.buf[s.at & 127] = uint8_t(d); if (++s.at == 128) { s.phase = 0; s.due = 60; } else s.cs |= 0x80; break;
    case 3: s.sector = d & 31; s.phase = 4; s.cs |= 0x80; break;
    case 4: s.track = d & 127; s.phase = 0; s.due = 12000; s.lamp = 20; break;        // (about 6 ms: a real drive takes twenty times that)
    case 5: s.wc = d; s.phase = 6; s.cs |= 0x80; break;
    case 6: s.ba = d; s.phase = 0; s.due = 300; break;
    case 7: s.phase = 0; s.due = 2000; if ((d & 0xff) != 'I') s.es = 0x40; break;
    case 8: s.ba = d; s.phase = 0; s.due = 60; break;
    }
}
void Lsi11::done(uint16_t error)
{
    const auto& d = disk[s.unit].data;
    s.es = uint16_t((s.es & 0x40) | error | (d.empty() ? 0 : 0x80) | (s.two && d.size() > 300000 ? 0x20 : 0) | (s.two && s.unit ? 0x100 : 0));
    if (error & 0x3c1f) s.cs |= 0x8000;
    s.cs |= 0x20; s.db = s.es; if (s.cs & 0x40) s.dirq = 1;
}

// ---- the processor ----
void Lsi11::trap(int vector)
{
    for (int tries = 0; ; tries++) {
        try {
            const uint16_t pc = s.r[7], ps = s.ps;
            s.r[6] = uint16_t(s.r[6] - 2); wr(s.r[6], ps); s.r[6] = uint16_t(s.r[6] - 2); wr(s.r[6], pc);
            s.r[7] = rd(uint16_t(vector)); s.ps = uint8_t(rd(uint16_t(vector + 2))); s.wait = 0;
            return;
        } catch (const Fault&) { if (tries) { s.odt = 1; say("\r\n" + octal(s.r[7]) + "\r\n@"); return; } s.r[6] = 4; }
    }
}
bool Lsi11::interrupt()
{
    if (s.ps & 0x80) return false;
    if (s.clock) { s.clock = 0; trap(0100); return true; }
    if (s.dirq) { s.dirq = 0; trap(0264); return true; }
    if (s.rirq) { s.rirq = 0; trap(060); return true; }
    if (s.xirq) { s.xirq = 0; trap(064); return true; }
    return false;
}

int Lsi11::step()
{
    if (s.due > 0) {
        s.due -= 8;
        if (s.due <= 0) {
            s.due = 0;
            Disk& d = disk[s.unit]; const size_t n = d.data.size() / 2002; const bool dd = s.cs & 0x100;
            const size_t at = (size_t(s.track) * 26 + size_t(s.sector) - 1) * n;
            uint16_t bad = 0;
            if (s.fn == 2 || s.fn == 3 || s.fn == 6) {
                if (d.data.empty() || s.track > 76 || s.sector < 1 || s.sector > 26) bad = s.two ? 0x8000 : 1;
                else if (dd != (n == 256)) bad = 0x10;
                else if (s.fn == 3) std::copy_n(&d.data[at], n, s.buf);
                else { std::copy_n(s.buf, n, &d.data[at]); d.dirty = true; }
                if (bad == 0x8000) { bad = 0; s.cs |= 0x8000; }
            } else if (s.two && s.fn < 2) {
                const unsigned most = dd ? 128 : 64;
                if (s.wc > most) bad = 0x400;
                else try {
                    if (!s.fn) std::fill_n(s.buf, 256, uint8_t(0));
                    for (unsigned i = 0; i < s.wc; i++) {
                        const uint16_t a = uint16_t(s.ba + i * 2); if (a >= 0xe000) throw Fault { 0 };
                        if (!s.fn) { s.buf[i * 2] = s.ram[a & 0xfffe]; s.buf[i * 2 + 1] = s.ram[a | 1]; } else { s.ram[a & 0xfffe] = s.buf[i * 2]; s.ram[a | 1] = s.buf[i * 2 + 1]; }
                    }
                } catch (const Fault&) { bad = 0x800; }
            } else if (s.fn == 4 && s.two && !d.data.empty() && !(s.es & 0x40)) { d.data.assign(dd ? 512512 : 256256, 0); d.dirty = true; }
            else if (s.fn == 7 && s.two && s.ba < 0xdff8) { const uint16_t v[4] = { 0, uint16_t(s.track | s.track << 8), uint16_t(s.sector << 8), 0 }; memcpy(s.ram + (s.ba & 0xfffe), v, 8); }
            s.es &= 0x40; if (s.fn != 4) s.es = 0;
            done(bad);
        }
    }
    if (s.odt) { odt(); return 40; }
    if (interrupt()) return 30;
    if (s.wait) return 8;
    m_cost = 5;
    const bool t = s.ps & 0x10;
    try { const uint16_t op = fetch(); execute(op); if (t && op != 6) trap(014); } catch (const Fault& f) { trap(f.vector); m_cost += 15; }
    return m_cost;
}

// the address an operand is at (modes 1 to 7)
uint16_t Lsi11::address(int mode, int reg, bool byte)
{
    uint16_t& r = s.r[reg]; const int n = byte && reg < 6 ? 1 : 2; uint16_t a;
    switch (mode) {
    case 1: return r;
    case 2: a = r; r = uint16_t(r + n); return a;
    case 3: a = r; r = uint16_t(r + 2); return rd(a);
    case 4: r = uint16_t(r - n); return r;
    case 5: r = uint16_t(r - 2); return rd(r);
    case 6: a = fetch(); return uint16_t(a + r);
    default: a = fetch(); return rd(uint16_t(a + r));
    }
}

void Lsi11::execute(uint16_t op)
{
    uint16_t* const r = s.r; uint8_t& ps = s.ps;
    auto flags = [&](int mask, int f) { ps = uint8_t((ps & ~mask) | f); };
    auto nz = [](int v, bool byte) { return (v & (byte ? 0x80 : 0x8000) ? N : 0) | (v & (byte ? 0xff : 0xffff) ? 0 : Z); };
    const int top = op >> 12, sm = op >> 9 & 7, sr = op >> 6 & 7, dm = op >> 3 & 7, dr = op & 7; const bool byte = op & 0x8000;

    if ((top & 7) >= 1 && (top & 7) <= 6) {                     // two operands
        const int kind = top & 7; const bool b = byte && kind != 6;
        int a, d = 0; uint16_t at = 0;
        if (sm == 0) a = b ? r[sr] & 0xff : r[sr]; else { at = address(sm, sr, b); a = b ? rdb(at) : rd(at); }
        if (dm) { at = address(dm, dr, b); if (kind != 1) d = b ? rdb(at) : rd(at); } else d = b ? r[dr] & 0xff : r[dr];
        const int top1 = b ? 0x80 : 0x8000, all = b ? 0xff : 0xffff; int v = 0; bool keep = true;
        switch (kind) {
        case 1: v = a; flags(N | Z | V, nz(v, b)); if (b && !dm) { r[dr] = uint16_t(int8_t(a)); return; } break;
        case 2: v = a - d; flags(15, nz(v, b) | ((a ^ d) & (a ^ v) & top1 ? V : 0) | (a < d ? C : 0)); keep = false; break;
        case 3: v = a & d; flags(N | Z | V, nz(v, b)); keep = false; break;
        case 4: v = d & ~a; flags(N | Z | V, nz(v, b)); break;
        case 5: v = d | a; flags(N | Z | V, nz(v, b)); break;
        default:
            if (!byte) { v = a + d; flags(15, nz(v, false) | (~(a ^ d) & (a ^ v) & 0x8000 ? V : 0) | (v > 0xffff ? C : 0)); }
            else { v = d - a; flags(15, nz(v, false) | ((a ^ d) & (d ^ v) & 0x8000 ? V : 0) | (d < a ? C : 0)); }
        }
        if (!keep) return;
        v &= all;
        if (!dm) r[dr] = uint16_t(b ? (r[dr] & 0xff00) | v : v); else if (b) wrb(at, uint8_t(v)); else wr(at, uint16_t(v));
        return;
    }
    if (top == 7) {                                             // extended
        const int k = sm; uint16_t* R = &r[sr];
        if (k == 7) { *R = uint16_t(*R - 1); if (*R) r[7] = uint16_t(r[7] - (op & 63) * 2); return; }
        if (k == 5) { if ((op & 0x1e0) == 0) floating(op); else throw Fault { 010 }; return; }
        if (k == 6) throw Fault { 010 };
        uint16_t at = 0; int a; if (dm) { at = address(dm, dr, false); a = rd(at); } else a = r[dr];
        if (k == 4) { const int v = a ^ *R; flags(N | Z | V, nz(v, false)); if (dm) wr(at, uint16_t(v)); else r[dr] = uint16_t(v); return; }
        m_cost += 50; uint16_t& lo = r[sr | 1]; const int16_t x = int16_t(a);
        if (k == 0) { const int32_t v = int32_t(int16_t(*R)) * x; *R = uint16_t(v >> 16); lo = uint16_t(v); flags(15, (v < 0 ? N : 0) | (v ? 0 : Z) | (v < -32768 || v > 32767 ? C : 0)); }
        else if (k == 1) {
            const int32_t v = int32_t(uint32_t(*R) << 16 | lo);
            if (!x) { flags(15, V | C); return; }
            const int64_t q = int64_t(v) / x, m = int64_t(v) % x;
            if (q < -32768 || q > 32767) { flags(15, V | (q < 0 ? N : 0)); return; }
            *R = uint16_t(q); lo = uint16_t(m); flags(15, (q < 0 ? N : 0) | (q ? 0 : Z));
        } else {
            const int n = a & 31 ? (a & 32 ? (a & 63) - 64 : a & 63) : (a & 32 ? -32 : 0); const bool wide = k == 3;
            int64_t v = wide ? int64_t(int32_t(uint32_t(*R) << 16 | lo)) : int64_t(int16_t(*R)); const int bits = wide ? 32 : 16;
            int f = ps & C;
            if (n > 0) {
                const bool neg = v < 0; bool over = false;
                for (int i = 0; i < n; i++) { f = int(v >> (bits - 1) & 1); v = wide ? int64_t(int32_t(uint32_t(v) << 1)) : int64_t(int16_t(uint16_t(v) << 1)); if ((v < 0) != neg) over = true; }
                if (over) f |= V;
            } else if (n < 0) { f = int(v >> (-n - 1) & 1); v >>= -n; }
            if (wide) { *R = uint16_t(uint32_t(v) >> 16); lo = uint16_t(v); } else *R = uint16_t(v);
            flags(15, f | (v < 0 ? N : 0) | (v ? 0 : Z));
        }
        return;
    }
    if (top == 15) throw Fault { 010 };                          // no floating point processor

    // what is left: 000xxx and 100xxx
    const int hi = op >> 8 & 0x87;
    if ((op & 0x7800) == 0 && (hi & 0x87) && !((op & 0xff00) == 0)) {
        const bool n = ps & N, z = ps & Z, v = ps & V, c = ps & C; bool go = false;
        switch (hi) {
        case 1: go = true; break; case 2: go = !z; break; case 3: go = z; break; case 4: go = n == v; break; case 5: go = n != v; break;
        case 6: go = !z && n == v; break; case 7: go = z || n != v; break; case 0x80: go = !n; break; case 0x81: go = n; break; case 0x82: go = !c && !z; break;
        case 0x83: go = c || z; break; case 0x84: go = !v; break; case 0x85: go = v; break; case 0x86: go = !c; break; case 0x87: go = c; break;
        }
        if (go) r[7] = uint16_t(r[7] + int8_t(op) * 2);
        return;
    }
    if ((op & 0xfe00) == 0x0800) {                              // JSR
        if (!dm) throw Fault { 4 };
        const uint16_t to = address(dm, dr, false); r[6] = uint16_t(r[6] - 2); wr(r[6], r[sr]); r[sr] = r[7]; r[7] = to; return;
    }
    if ((op & 0xff00) == 0x8800) { m_cost += 10; throw Fault { 030 }; }       // EMT
    if ((op & 0xff00) == 0x8900) { m_cost += 10; throw Fault { 034 }; }       // TRAP
    const int k = op >> 6 & 0x3ff;                              // with the byte bit on top
    if (k == 0) switch (op) {
        case 0: s.odt = 1; say("\r\n" + octal(r[7]) + "\r\n@"); return;
        case 1: s.wait = 1; return;
        case 2: case 6: { const uint16_t pc = rd(r[6]); r[6] = uint16_t(r[6] + 2); ps = uint8_t(rd(r[6])); r[6] = uint16_t(r[6] + 2); r[7] = pc; return; }
        case 3: throw Fault { 014 };
        case 4: throw Fault { 020 };
        case 5: s.rcsr = s.xcsr = s.rirq = s.xirq = s.rdone = s.clock = s.line = 0; s.xdone = 1; s.sent = 0; floppy(0x4000); m_cost += 200; return;
        default: throw Fault { 010 };
    }
    if (k == 1) { if (!dm) throw Fault { 4 }; r[7] = address(dm, dr, false); return; }
    if (k == 2) {
        if (op < 0210) { r[7] = r[dr]; r[dr] = rd(r[6]); r[6] = uint16_t(r[6] + 2); return; }
        if (op < 0240) throw Fault { 010 };
        if (op & 16) ps |= op & 15; else ps &= uint8_t(~(op & 15)); return;
    }
    const int kind = k & 0x1ff;
    if (kind == 064 && !byte) { r[6] = uint16_t(r[7] + (op & 63) * 2); r[7] = r[5]; r[5] = rd(r[6]); r[6] = uint16_t(r[6] + 2); return; }    // MARK
    const bool b = byte; uint16_t at = 0;
    const bool known = (kind >= 050 && kind <= 063) || (kind == 3 && !byte) || (kind == 067) || (kind == 064 && byte);
    if (!known) throw Fault { 010 };
    if (dm) at = address(dm, dr, b);
    if (kind == 064) { const uint8_t v = dm ? rdb(at) : uint8_t(r[dr]); ps = uint8_t((ps & 0x10) | (v & 0xef)); return; }                       // MTPS
    if (kind == 067) {
        if (byte) { const uint8_t v = ps; flags(N | Z | V, nz(v, true)); if (dm) wrb(at, v); else r[dr] = uint16_t(int8_t(v)); }                // MFPS
        else { const uint16_t v = ps & N ? 0xffff : 0; flags(Z | V, v ? 0 : Z); if (dm) wr(at, v); else r[dr] = v; }                         // SXT
        return;
    }
    int d = 0; if (kind != 050) d = dm ? (b ? rdb(at) : rd(at)) : (b ? r[dr] & 0xff : r[dr]);
    const int sign = b ? 0x80 : 0x8000, all = b ? 0xff : 0xffff, c = ps & C; int v = 0, f = 0;
    switch (kind) {
    case 3: v = (d >> 8 | d << 8) & 0xffff; flags(15, nz(v, true)); break;
    case 050: flags(15, Z); break;
    case 051: v = ~d & all; flags(15, nz(v, b) | C); break;
    case 052: v = (d + 1) & all; flags(N | Z | V, nz(v, b) | (v == sign ? V : 0)); break;
    case 053: v = (d - 1) & all; flags(N | Z | V, nz(v, b) | (d == sign ? V : 0)); break;
    case 054: v = -d & all; flags(15, nz(v, b) | (v == sign ? V : 0) | (v ? C : 0)); break;
    case 055: v = (d + c) & all; flags(15, nz(v, b) | (c && v == sign ? V : 0) | (c && !v ? C : 0)); break;
    case 056: v = (d - c) & all; flags(15, nz(v, b) | (c && d == sign ? V : 0) | (c && !d ? C : 0)); break;
    case 057: flags(15, nz(d, b)); return;
    case 060: v = d >> 1 | (c ? sign : 0); f = d & 1; flags(15, nz(v, b) | f | (((v & sign) != 0) != (f != 0) ? V : 0)); break;
    case 061: v = (d << 1 | c) & all; f = d & sign ? 1 : 0; flags(15, nz(v, b) | f | (((v & sign) != 0) != (f != 0) ? V : 0)); break;
    case 062: v = d >> 1 | (d & sign); f = d & 1; flags(15, nz(v, b) | f | (((v & sign) != 0) != (f != 0) ? V : 0)); break;
    default: v = (d << 1) & all; f = d & sign ? 1 : 0; flags(15, nz(v, b) | f | (((v & sign) != 0) != (f != 0) ? V : 0)); break;
    }
    if (dm) { if (b) wrb(at, uint8_t(v)); else wr(at, uint16_t(v)); } else r[dr] = uint16_t(b ? (r[dr] & 0xff00) | v : v);
}

// FADD, FSUB, FMUL, FDIV on a stack of two numbers: DEC's format, 1/2 <= fraction < 1 with the exponent over 128
void Lsi11::floating(uint16_t op)
{
    uint16_t& sp = s.r[op & 7]; const uint16_t at = sp; m_cost += 100;
    auto get = [&](int k) { const uint32_t w = uint32_t(rd(uint16_t(at + k))) << 16 | rd(uint16_t(at + k + 2)); const int e = w >> 23 & 255; return e ? std::ldexp(double((w & 0x7fffff) | 0x800000), e - 152) * (w >> 31 ? -1 : 1) : 0.0; };
    const double b = get(0), a = get(4); double v = 0;
    switch (op >> 3 & 3) {
    case 0: v = a + b; break; case 1: v = a - b; break; case 2: v = a * b; break;
    default: if (b == 0) { s.ps = uint8_t((s.ps & ~15) | N | V | C); throw Fault { 0244 }; } v = a / b;
    }
    uint32_t w = 0;
    if (v != 0) {
        int e; const double m = std::frexp(std::fabs(v), &e); uint32_t q = uint32_t(std::floor(m * 16777216.0 + 0.5)); if (q >> 24) { q >>= 1; e++; }
        e += 128;
        if (e > 255) { s.ps = uint8_t((s.ps & ~15) | V); throw Fault { 0244 }; }
        if (e <= 0) { s.ps = uint8_t((s.ps & ~15) | N | V); throw Fault { 0244 }; }
        w = uint32_t(v < 0) << 31 | uint32_t(e) << 23 | (q & 0x7fffff);
    }
    wr(uint16_t(at + 4), uint16_t(w >> 16)); wr(uint16_t(at + 6), uint16_t(w)); sp = uint16_t(at + 4);
    s.ps = uint8_t((s.ps & ~15) | (w >> 31 ? N : 0) | (w ? 0 : Z));
}

// ---- the console debugger: open a place with /, close it with Return, G goes and P proceeds ----
std::string Lsi11::octal(uint16_t v) const { std::string t; for (int i = 15; i >= 0; i -= 3) t += char('0' + (v >> i & 7)); return t; }
void Lsi11::say(const std::string& t)
{
    if (s.outAt >= s.outN) s.outAt = s.outN = 0;
    for (char c : t) if (s.outN < sizeof(s.out)) s.out[s.outN++] = c;
    s.odtIn = 0; s.digits = 0; s.value = 0;
}
void Lsi11::odt()
{
    if (s.outAt < s.outN) { if (s.xdone) { s.xbuf = uint8_t(s.out[s.outAt++]); s.xdone = 0; s.sent = 1; } return; }
    s.odtIn = 1;
    if (!s.rdone) return;
    s.rdone = s.rirq = 0; const char c = char(s.rbuf & 0x7f);
    auto look = [&]() -> uint16_t { if (s.reg) return s.open < 8 ? s.r[s.open] : s.ps; try { return rd(s.open); } catch (const Fault&) { s.opened = 2; return 0; } };
    auto show = [&]() { const uint16_t v = look(); if (s.opened == 2) { s.opened = 0; say("?\r\n@"); } else { s.opened = 1; say(octal(v) + " "); } };
    auto store = [&]() { if (!s.opened || !s.digits) return; if (s.reg) { if (s.open < 8) s.r[s.open] = s.value; else s.ps = uint8_t(s.value); } else try { wr(s.open, s.value); } catch (const Fault&) { } };
    if (c >= '0' && c <= '7') { const uint16_t v = uint16_t(s.value << 3 | (c - '0')); const uint8_t n = uint8_t(s.digits + 1); say(std::string(1, c)); s.value = v; s.digits = std::min<uint8_t>(n, 200); return; }
    switch (c) {
    case 'R': case 'r': case '$': say(std::string(1, c)); s.reg = 2; return;
    case 'S': case 's': say("S"); s.reg = 2; s.value = 8; s.digits = 1; return;
    case '/': { const uint16_t a = s.value; const bool any = s.digits; say("/"); if (any) { s.open = s.reg == 2 ? a & 15 : uint16_t(a & 0xfffe); s.reg = s.reg == 2; } show(); return; }
    case '\r': store(); s.opened = s.reg = 0; say("\r\n@"); return;
    case '\n': if (!s.opened) break; store(); s.open = uint16_t(s.reg ? (s.open + 1) & 7 : s.open + 2); { const std::string t = s.reg ? "R" + std::string(1, char('0' + s.open)) : octal(s.open); say("\r\n" + t + "/"); } show(); return;
    case 'G': case 'g': {
        const uint16_t a = s.value; say("G"); s.opened = s.reg = 0;
        s.rcsr = s.xcsr = s.rirq = s.xirq = s.clock = s.line = 0; floppy(0x4000);
        if (a == 0173000) { boot(); return; }
        s.r[7] = a; s.ps = 0; s.odt = 0; s.outN = s.outAt = 0; return;
    }
    case 'P': case 'p': s.opened = s.reg = 0; s.odt = 0; s.outN = s.outAt = 0; return;
    }
    s.opened = s.reg = 0; say("?\r\n@");
}
