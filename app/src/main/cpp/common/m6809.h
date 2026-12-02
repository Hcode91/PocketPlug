// PocketPlug - Motorola MC6809 CPU
// SPDX-License-Identifier: GPL-2.0-or-later
//
// A compact interpreter for the documented 6809 instruction set (pages 0,
// 10 and 11, every addressing mode including indexed indirect), with NMI,
// FIRQ and IRQ, SYNC and CWAI, and the datasheet's cycle counts (indexed
// modes add their postbyte cycles). Memory goes through two callbacks.

#pragma once
#include <cstdint>

class M6809 {
public:
    using Read = uint8_t (*)(void* ctx, uint16_t a);
    using Write = void (*)(void* ctx, uint16_t a, uint8_t d);

    struct Regs {
        uint8_t a, b, dp, cc;
        uint16_t x, y, u, s, pc;
        uint8_t nmiArmed, nmiPending, irq, firq, cwai, sync;
    } r{};

    void* ctx = nullptr;
    Read rd = nullptr;
    Write wr = nullptr;

    void reset();
    int step();                         // one instruction (or interrupt entry), returns cycles
    void setIrq(bool on) { r.irq = on; }
    void setFirq(bool on) { r.firq = on; }
    void nmi() { if (r.nmiArmed) r.nmiPending = 1; }
    uint16_t d() const { return uint16_t(r.a << 8 | r.b); }

private:
    enum : uint8_t { CE = 0x80, CF = 0x40, CH = 0x20, CI = 0x10, CN = 8, CZ = 4, CV = 2, CC_ = 1 };
    uint8_t m(uint16_t a) { return rd(ctx, a); }
    uint16_t m16(uint16_t a) { return uint16_t(m(a) << 8 | m(uint16_t(a + 1))); }
    void w(uint16_t a, uint8_t v) { wr(ctx, a, v); }
    void w16(uint16_t a, uint16_t v) { w(a, uint8_t(v >> 8)); w(uint16_t(a + 1), uint8_t(v)); }
    uint8_t fetch() { return m(r.pc++); }
    uint16_t fetch16() { uint16_t v = m16(r.pc); r.pc += 2; return v; }
    void setD(uint16_t v) { r.a = uint8_t(v >> 8); r.b = uint8_t(v); }
    void pushS(uint8_t v) { w(--r.s, v); }
    void pushS16(uint16_t v) { pushS(uint8_t(v)); pushS(uint8_t(v >> 8)); }
    uint8_t pullS() { return m(r.s++); }
    uint16_t pullS16() { uint16_t h = pullS(); return uint16_t(h << 8 | pullS()); }
    void pushAll();
    int interrupts();
    uint16_t indexed(int& cyc);
    uint16_t& ireg(int n);
    void nz8(uint8_t v) { r.cc = uint8_t((r.cc & ~(CN | CZ)) | (v & 0x80 ? CN : 0) | (v ? 0 : CZ)); }
    void nz16(uint16_t v) { r.cc = uint8_t((r.cc & ~(CN | CZ)) | (v & 0x8000 ? CN : 0) | (v ? 0 : CZ)); }
    uint8_t add8(uint8_t a, uint8_t b, int c);
    uint8_t sub8(uint8_t a, uint8_t b, int c);
    uint16_t add16(uint16_t a, uint16_t b);
    uint16_t sub16(uint16_t a, uint16_t b);
    uint8_t rmw(int op, uint8_t v);
    bool cond(int c) const;
    uint16_t tfrGet(int n);
    void tfrSet(int n, uint16_t v);
    int psh(uint8_t pb, uint16_t& sp, bool isS);
    int pul(uint8_t pb, uint16_t& sp, bool isS);
    int page0(uint8_t op);
    int page1(uint8_t op, int page);
};
