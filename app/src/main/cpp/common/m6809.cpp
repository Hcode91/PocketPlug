// PocketPlug - Motorola MC6809 CPU. See m6809.h.
// SPDX-License-Identifier: GPL-2.0-or-later

#include "m6809.h"

namespace {
// base cycles, page 0 (indexed modes add the postbyte's cycles; 0 = illegal)
const uint8_t kCyc[256] = {
    6,0,0,6,6,0,6,6,6,6,6,0,6,6,3,6,
    0,0,2,4,0,0,5,9,0,2,3,0,3,2,8,6,
    3,3,3,3,3,3,3,3,3,3,3,3,3,3,3,3,
    4,4,4,4,5,5,5,5,0,5,3,6,20,11,0,19,
    2,0,0,2,2,0,2,2,2,2,2,0,2,2,0,2,
    2,0,0,2,2,0,2,2,2,2,2,0,2,2,0,2,
    6,0,0,6,6,0,6,6,6,6,6,0,6,6,3,6,
    7,0,0,7,7,0,7,7,7,7,7,0,7,7,4,7,
    2,2,2,4,2,2,2,0,2,2,2,2,4,7,3,0,
    4,4,4,6,4,4,4,4,4,4,4,4,6,7,5,5,
    4,4,4,6,4,4,4,4,4,4,4,4,6,7,5,5,
    5,5,5,7,5,5,5,5,5,5,5,5,7,8,6,6,
    2,2,2,4,2,2,2,0,2,2,2,2,3,0,3,0,
    4,4,4,6,4,4,4,4,4,4,4,4,5,5,5,5,
    4,4,4,6,4,4,4,4,4,4,4,4,5,5,5,5,
    5,5,5,7,5,5,5,5,5,5,5,5,6,6,6,6,
};
}

void M6809::reset()
{
    r.dp = 0;
    r.cc |= CI | CF;
    r.nmiArmed = 0; r.nmiPending = 0; r.cwai = 0; r.sync = 0;
    r.pc = m16(0xfffe);
}

uint16_t& M6809::ireg(int n)
{
    switch (n & 3) { case 0: return r.x; case 1: return r.y; case 2: return r.u; default: return r.s; }
}

uint16_t M6809::indexed(int& cyc)
{
    uint8_t pb = fetch();
    uint16_t& R = ireg(pb >> 5);
    uint16_t ea;
    if (!(pb & 0x80)) {
        int off = pb & 0x1f; if (off & 0x10) off -= 0x20;
        cyc += 1;
        return uint16_t(R + off);
    }
    switch (pb & 0x0f) {
    case 0x0: ea = R; R++; cyc += 2; break;
    case 0x1: ea = R; R += 2; cyc += 3; break;
    case 0x2: R--; ea = R; cyc += 2; break;
    case 0x3: R -= 2; ea = R; cyc += 3; break;
    case 0x4: ea = R; break;
    case 0x5: ea = uint16_t(R + int8_t(r.b)); cyc += 1; break;
    case 0x6: ea = uint16_t(R + int8_t(r.a)); cyc += 1; break;
    case 0x8: { int8_t o = int8_t(fetch()); ea = uint16_t(R + o); cyc += 1; break; }
    case 0x9: { uint16_t o = fetch16(); ea = uint16_t(R + o); cyc += 4; break; }
    case 0xb: ea = uint16_t(R + d()); cyc += 4; break;
    case 0xc: { int8_t o = int8_t(fetch()); ea = uint16_t(r.pc + o); cyc += 1; break; }
    case 0xd: { uint16_t o = fetch16(); ea = uint16_t(r.pc + o); cyc += 5; break; }
    case 0xf: ea = fetch16(); cyc += 2; break;
    default: ea = R; break;     // illegal postbytes
    }
    if (pb & 0x10) { ea = m16(ea); cyc += 3; }
    return ea;
}

uint8_t M6809::add8(uint8_t a, uint8_t b, int c)
{
    unsigned res = unsigned(a) + b + c;
    uint8_t v = uint8_t(res);
    r.cc = uint8_t(r.cc & ~(CH | CN | CZ | CV | CC_));
    if ((a ^ b ^ v) & 0x10) r.cc |= CH;
    if (v & 0x80) r.cc |= CN;
    if (!v) r.cc |= CZ;
    if ((~(a ^ b) & (a ^ v)) & 0x80) r.cc |= CV;
    if (res & 0x100) r.cc |= CC_;
    return v;
}

uint8_t M6809::sub8(uint8_t a, uint8_t b, int c)
{
    unsigned res = unsigned(a) - b - c;
    uint8_t v = uint8_t(res);
    r.cc = uint8_t(r.cc & ~(CN | CZ | CV | CC_));
    if (v & 0x80) r.cc |= CN;
    if (!v) r.cc |= CZ;
    if (((a ^ b) & (a ^ v)) & 0x80) r.cc |= CV;
    if (res & 0x100) r.cc |= CC_;
    return v;
}

uint16_t M6809::add16(uint16_t a, uint16_t b)
{
    uint32_t res = uint32_t(a) + b;
    uint16_t v = uint16_t(res);
    r.cc = uint8_t(r.cc & ~(CN | CZ | CV | CC_));
    if (v & 0x8000) r.cc |= CN;
    if (!v) r.cc |= CZ;
    if ((~(a ^ b) & (a ^ v)) & 0x8000) r.cc |= CV;
    if (res & 0x10000) r.cc |= CC_;
    return v;
}

uint16_t M6809::sub16(uint16_t a, uint16_t b)
{
    uint32_t res = uint32_t(a) - b;
    uint16_t v = uint16_t(res);
    r.cc = uint8_t(r.cc & ~(CN | CZ | CV | CC_));
    if (v & 0x8000) r.cc |= CN;
    if (!v) r.cc |= CZ;
    if (((a ^ b) & (a ^ v)) & 0x8000) r.cc |= CV;
    if (res & 0x10000) r.cc |= CC_;
    return v;
}

// read-modify-write group (low nibble of 0x00 / 0x40 / 0x50 / 0x60 / 0x70)
uint8_t M6809::rmw(int op, uint8_t v)
{
    uint8_t res = v;
    switch (op & 0xf) {
    case 0x0: res = sub8(0, v, 0); break;                                         // NEG
    case 0x3: res = uint8_t(~v); nz8(res); r.cc = uint8_t((r.cc & ~CV) | CC_); break;    // COM
    case 0x4: r.cc = uint8_t((r.cc & ~CC_) | (v & 1)); res = v >> 1; nz8(res); break;      // LSR
    case 0x6: res = uint8_t((v >> 1) | (r.cc & CC_ ? 0x80 : 0)); r.cc = uint8_t((r.cc & ~CC_) | (v & 1)); nz8(res); break;   // ROR
    case 0x7: r.cc = uint8_t((r.cc & ~CC_) | (v & 1)); res = uint8_t((v >> 1) | (v & 0x80)); nz8(res); break;            // ASR
    case 0x8: res = uint8_t(v << 1); r.cc = uint8_t((r.cc & ~(CC_ | CV)) | (v >> 7) | (((v ^ (v << 1)) & 0x80) ? CV : 0)); nz8(res); break;  // ASL
    case 0x9: res = uint8_t((v << 1) | (r.cc & CC_)); r.cc = uint8_t((r.cc & ~(CC_ | CV)) | (v >> 7) | (((v ^ (v << 1)) & 0x80) ? CV : 0)); nz8(res); break;  // ROL
    case 0xa: res = uint8_t(v - 1); r.cc = uint8_t((r.cc & ~CV) | (v == 0x80 ? CV : 0)); nz8(res); break;   // DEC
    case 0xc: res = uint8_t(v + 1); r.cc = uint8_t((r.cc & ~CV) | (v == 0x7f ? CV : 0)); nz8(res); break;   // INC
    case 0xd: r.cc &= ~CV; nz8(v); break;                                           // TST
    case 0xf: res = 0; r.cc = uint8_t((r.cc & ~(CN | CV | CC_)) | CZ); break;      // CLR
    default: break;
    }
    return res;
}

bool M6809::cond(int c) const
{
    const uint8_t cc = r.cc;
    const bool n = cc & CN, z = cc & CZ, v = cc & CV, cy = cc & CC_;
    switch (c & 0xf) {
    case 0x0: return true;
    case 0x1: return false;
    case 0x2: return !(cy || z);
    case 0x3: return cy || z;
    case 0x4: return !cy;
    case 0x5: return cy;
    case 0x6: return !z;
    case 0x7: return z;
    case 0x8: return !v;
    case 0x9: return v;
    case 0xa: return !n;
    case 0xb: return n;
    case 0xc: return n == v;
    case 0xd: return n != v;
    case 0xe: return !z && n == v;
    default: return z || n != v;
    }
}

uint16_t M6809::tfrGet(int n)
{
    switch (n & 0xf) {
    case 0x0: return d(); case 0x1: return r.x; case 0x2: return r.y; case 0x3: return r.u;
    case 0x4: return r.s; case 0x5: return r.pc;
    case 0x8: return uint16_t(0xff00 | r.a); case 0x9: return uint16_t(0xff00 | r.b);
    case 0xa: return uint16_t(0xff00 | r.cc); case 0xb: return uint16_t(0xff00 | r.dp);
    default: return 0xffff;
    }
}

void M6809::tfrSet(int n, uint16_t v)
{
    switch (n & 0xf) {
    case 0x0: setD(v); break; case 0x1: r.x = v; break; case 0x2: r.y = v; break; case 0x3: r.u = v; break;
    case 0x4: r.s = v; r.nmiArmed = 1; break; case 0x5: r.pc = v; break;
    case 0x8: r.a = uint8_t(v); break; case 0x9: r.b = uint8_t(v); break;
    case 0xa: r.cc = uint8_t(v); break; case 0xb: r.dp = uint8_t(v); break;
    default: break;
    }
}

int M6809::psh(uint8_t pb, uint16_t& sp, bool isS)
{
    int n = 0;
    auto p8 = [&](uint8_t v) { w(--sp, v); n++; };
    auto p16 = [&](uint16_t v) { p8(uint8_t(v)); p8(uint8_t(v >> 8)); };
    if (pb & 0x80) p16(r.pc);
    if (pb & 0x40) p16(isS ? r.u : r.s);
    if (pb & 0x20) p16(r.y);
    if (pb & 0x10) p16(r.x);
    if (pb & 0x08) p8(r.dp);
    if (pb & 0x04) p8(r.b);
    if (pb & 0x02) p8(r.a);
    if (pb & 0x01) p8(r.cc);
    return n;
}

int M6809::pul(uint8_t pb, uint16_t& sp, bool isS)
{
    int n = 0;
    auto g8 = [&]() { n++; return m(sp++); };
    auto g16 = [&]() { uint16_t h = g8(); return uint16_t(h << 8 | g8()); };
    if (pb & 0x01) r.cc = g8();
    if (pb & 0x02) r.a = g8();
    if (pb & 0x04) r.b = g8();
    if (pb & 0x08) r.dp = g8();
    if (pb & 0x10) r.x = g16();
    if (pb & 0x20) r.y = g16();
    if (pb & 0x40) { uint16_t v = g16(); if (isS) r.u = v; else { r.s = v; r.nmiArmed = 1; } }
    if (pb & 0x80) r.pc = g16();
    return n;
}

void M6809::pushAll()
{
    pushS16(r.pc); pushS16(r.u); pushS16(r.y); pushS16(r.x);
    pushS(r.dp); pushS(r.b); pushS(r.a); pushS(r.cc);
}

int M6809::interrupts()
{
    if (r.nmiPending) {
        r.nmiPending = 0; r.sync = 0;
        if (!r.cwai) { r.cc |= CE; pushAll(); }
        r.cwai = 0;
        r.cc |= CI | CF;
        r.pc = m16(0xfffc);
        return 19;
    }
    if (r.firq && !(r.cc & CF)) {
        r.sync = 0;
        if (!r.cwai) { r.cc &= ~CE; pushS16(r.pc); pushS(r.cc); }
        r.cwai = 0;
        r.cc |= CI | CF;
        r.pc = m16(0xfff6);
        return 10;
    }
    if (r.irq && !(r.cc & CI)) {
        r.sync = 0;
        if (!r.cwai) { r.cc |= CE; pushAll(); }
        r.cwai = 0;
        r.cc |= CI;
        r.pc = m16(0xfff8);
        return 19;
    }
    return 0;
}

int M6809::step()
{
    if (int c = interrupts()) return c;
    if (r.cwai) return 4;
    if (r.sync) {
        if (r.irq || r.firq || r.nmiPending) r.sync = 0;
        else return 4;
    }
    uint8_t op = fetch();
    if (op == 0x10) return page1(fetch(), 1);
    if (op == 0x11) return page1(fetch(), 2);
    return page0(op);
}

int M6809::page0(uint8_t op)
{
    int cyc = kCyc[op] ? kCyc[op] : 2;
    const int hi = op >> 4;

    // memory read-modify-write: 0x (direct), 6x (indexed), 7x (extended)
    if (hi == 0x0 || hi == 0x6 || hi == 0x7) {
        uint16_t ea = hi == 0x0 ? uint16_t(r.dp << 8 | fetch()) : hi == 0x6 ? indexed(cyc) : fetch16();
        if ((op & 0xf) == 0xe) { r.pc = ea; return cyc; }        // JMP
        uint8_t v = m(ea);
        uint8_t res = rmw(op, v);
        if ((op & 0xf) != 0xd) w(ea, res);
        return cyc;
    }
    if (hi == 0x4) { r.a = rmw(op, r.a); return cyc; }
    if (hi == 0x5) { r.b = rmw(op, r.b); return cyc; }
    if (hi == 0x2) { int8_t o = int8_t(fetch()); if (cond(op)) r.pc = uint16_t(r.pc + o); return cyc; }

    if (hi >= 0x8) {
        const bool isB = hi >= 0xc;
        const int mode = (op >> 4) & 3;     // 0 imm, 1 dir, 2 idx, 3 ext
        const int lo = op & 0xf;
        const bool wide = lo == 0x3 || lo == 0xc || lo == 0xe || (isB && (lo == 0xd || lo == 0xf)) || (!isB && lo == 0xf);
        uint16_t ea = 0;
        if (mode == 0) { ea = r.pc; r.pc += wide ? 2 : 1; }
        else if (mode == 1) ea = uint16_t(r.dp << 8 | fetch());
        else if (mode == 2) ea = indexed(cyc);
        else ea = fetch16();
        uint8_t& acc = isB ? r.b : r.a;
        switch (lo) {
        case 0x0: acc = sub8(acc, m(ea), 0); break;
        case 0x1: sub8(acc, m(ea), 0); break;
        case 0x2: acc = sub8(acc, m(ea), r.cc & CC_); break;
        case 0x3: if (isB) setD(add16(d(), m16(ea))); else setD(sub16(d(), m16(ea))); break;   // ADDD / SUBD
        case 0x4: acc &= m(ea); nz8(acc); r.cc &= ~CV; break;
        case 0x5: { uint8_t t = acc & m(ea); nz8(t); r.cc &= ~CV; break; }
        case 0x6: acc = m(ea); nz8(acc); r.cc &= ~CV; break;
        case 0x7: w(ea, acc); nz8(acc); r.cc &= ~CV; break;
        case 0x8: acc ^= m(ea); nz8(acc); r.cc &= ~CV; break;
        case 0x9: acc = add8(acc, m(ea), r.cc & CC_); break;
        case 0xa: acc |= m(ea); nz8(acc); r.cc &= ~CV; break;
        case 0xb: acc = add8(acc, m(ea), 0); break;
        case 0xc:
            if (isB) { setD(m16(ea)); nz16(d()); r.cc &= ~CV; }          // LDD
            else sub16(r.x, m16(ea));                                    // CMPX
            break;
        case 0xd:
            if (isB) { w16(ea, d()); nz16(d()); r.cc &= ~CV; }           // STD
            else if (mode == 0) { int8_t o = int8_t(m(ea)); pushS16(r.pc); r.pc = uint16_t(r.pc + o); }   // BSR
            else { pushS16(r.pc); r.pc = ea; }                           // JSR
            break;
        case 0xe:
            if (isB) { r.u = m16(ea); nz16(r.u); } else { r.x = m16(ea); nz16(r.x); }
            r.cc &= ~CV; break;
        case 0xf:
            if (isB) { w16(ea, r.u); nz16(r.u); } else { w16(ea, r.x); nz16(r.x); }
            r.cc &= ~CV; break;
        }
        return cyc;
    }

    switch (op) {
    case 0x12: break;                                       // NOP
    case 0x13: r.sync = 1; break;                           // SYNC
    case 0x16: { uint16_t o = fetch16(); r.pc = uint16_t(r.pc + o); break; }                 // LBRA
    case 0x17: { uint16_t o = fetch16(); pushS16(r.pc); r.pc = uint16_t(r.pc + o); break; }  // LBSR
    case 0x19: {                                            // DAA
        uint8_t cf = 0, lsn = r.a & 0x0f, msn = r.a & 0xf0;
        if (lsn > 9 || (r.cc & CH)) cf |= 0x06;
        if (msn > 0x80 && lsn > 9) cf |= 0x60;
        if (msn > 0x90 || (r.cc & CC_)) cf |= 0x60;
        unsigned t = unsigned(r.a) + cf;
        r.a = uint8_t(t);
        nz8(r.a);
        r.cc &= ~CV;
        if (t & 0x100) r.cc |= CC_;
        break;
    }
    case 0x1a: r.cc |= fetch(); break;                      // ORCC
    case 0x1c: r.cc &= fetch(); break;                      // ANDCC
    case 0x1d: r.a = (r.b & 0x80) ? 0xff : 0; nz16(d()); r.cc &= ~CV; break;   // SEX
    case 0x1e: { uint8_t pb = fetch(); uint16_t a = tfrGet(pb >> 4), b = tfrGet(pb); tfrSet(pb >> 4, b); tfrSet(pb, a); break; }   // EXG
    case 0x1f: { uint8_t pb = fetch(); tfrSet(pb, tfrGet(pb >> 4)); break; }   // TFR
    case 0x30: r.x = indexed(cyc); r.cc = uint8_t((r.cc & ~CZ) | (r.x ? 0 : CZ)); break;   // LEAX
    case 0x31: r.y = indexed(cyc); r.cc = uint8_t((r.cc & ~CZ) | (r.y ? 0 : CZ)); break;   // LEAY
    case 0x32: r.s = indexed(cyc); r.nmiArmed = 1; break;   // LEAS
    case 0x33: r.u = indexed(cyc); break;                   // LEAU
    case 0x34: cyc += psh(fetch(), r.s, true); break;       // PSHS
    case 0x35: cyc += pul(fetch(), r.s, true); break;       // PULS
    case 0x36: cyc += psh(fetch(), r.u, false); break;      // PSHU
    case 0x37: cyc += pul(fetch(), r.u, false); break;      // PULU
    case 0x39: r.pc = pullS16(); break;                     // RTS
    case 0x3a: r.x = uint16_t(r.x + r.b); break;            // ABX
    case 0x3b:                                              // RTI
        r.cc = pullS();
        if (r.cc & CE) { r.a = pullS(); r.b = pullS(); r.dp = pullS(); r.x = pullS16(); r.y = pullS16(); r.u = pullS16(); cyc = 15; }
        r.pc = pullS16();
        break;
    case 0x3c: r.cc &= fetch(); r.cc |= CE; pushAll(); r.cwai = 1; break;   // CWAI
    case 0x3d: { uint16_t p = uint16_t(r.a * r.b); setD(p); r.cc = uint8_t((r.cc & ~(CZ | CC_)) | (p ? 0 : CZ) | (p & 0x80 ? CC_ : 0)); break; }   // MUL
    case 0x3f: r.cc |= CE; pushAll(); r.cc |= CI | CF; r.pc = m16(0xfffa); break;   // SWI
    default: break;                                         // illegal: treated as NOP
    }
    return cyc;
}

int M6809::page1(uint8_t op, int page)
{
    int cyc = (kCyc[op] ? kCyc[op] : 2) + 1;
    if (page == 1 && (op >> 4) == 0x2) {                    // long branches
        uint16_t o = fetch16();
        cyc = 5;
        if (cond(op)) { r.pc = uint16_t(r.pc + o); cyc = 6; }
        return cyc;
    }
    if (op == 0x3f) {                                       // SWI2 / SWI3
        r.cc |= CE; pushAll();
        r.pc = m16(page == 1 ? 0xfff4 : 0xfff2);
        return 20;
    }
    const int lo = op & 0xf, mode = (op >> 4) & 3;
    if (op < 0x80 || !(lo == 0x3 || lo == 0xc || lo == 0xe || lo == 0xf)) return cyc;
    uint16_t ea;
    if (mode == 0) { ea = r.pc; r.pc += 2; }
    else if (mode == 1) ea = uint16_t(r.dp << 8 | fetch());
    else if (mode == 2) ea = indexed(cyc);
    else ea = fetch16();
    const bool hiB = op >= 0xc0;
    if (page == 1) {
        switch (lo) {
        case 0x3: if (!hiB) sub16(d(), m16(ea)); break;                 // CMPD
        case 0xc: if (!hiB) sub16(r.y, m16(ea)); break;                 // CMPY
        case 0xe: if (hiB) { r.s = m16(ea); nz16(r.s); r.nmiArmed = 1; } else { r.y = m16(ea); nz16(r.y); } r.cc &= ~CV; break;   // LDS / LDY
        case 0xf: if (hiB) { w16(ea, r.s); nz16(r.s); } else { w16(ea, r.y); nz16(r.y); } r.cc &= ~CV; break;                   // STS / STY
        }
    } else if (!hiB) {
        if (lo == 0x3) sub16(r.u, m16(ea));                             // CMPU
        else if (lo == 0xc) sub16(r.s, m16(ea));                        // CMPS
    }
    return cyc;
}
