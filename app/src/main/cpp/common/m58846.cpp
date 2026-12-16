// PocketPlug - Mitsubishi M58846 (MELPS 4). Port of MAME's devices/cpu/melps4 (hap). See m58846.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "m58846.h"

static const uint16_t SP_MASK = 0x7 << 4;    // SP opcode location (middle 4 bits)
static const uint16_t BA_OP = 0x01;
static const uint8_t SM_PAGE = 2, INT_PAGE = 1;
static const uint16_t D_MASK = 0xfff;        // 12 D pins

void M58846::reset()
{
    s.sm = s.sms = 0;
    s.baFlag = 0;
    s.skip = 0;
    s.op = s.prevOp = 0;
    s.pc = s.prevPc = 0;
    opLcps();       // CPS = 0 (op is 0)
    s.inte = 0;
    s.intp = 1;
    writeV(0);
    s.w = 0;
    s.irqflag[0] = s.irqflag[1] = s.irqflag[2] = 0;
    s.prohibitIrq = 0;
    s.possibleIrq = 0;
    writeDPin(16, 0);
    writeGenPort(PORT_S, 0);
    writeGenPort(PORT_F, 0);
    writeGenPort(PORT_G, 0);
    writeGenPort(PORT_U, 0);
    m_io->writeT(0); s.portT = 0;
    // m58846_device::reset_timer: the timer restarts (its counts are kept, as on MAME)
}

void M58846::setInt(int state)
{
    state = state ? 1 : 0;
    if (state != s.intState && state == s.intp) { s.irqflag[0] = 1; s.possibleIrq = 1; }
    s.intState = uint8_t(state);
}

void M58846::popPc()
{
    s.pc = s.stack[0];
    s.stack[0] = s.stack[1];
    s.stack[1] = s.stack[2];
}

void M58846::pushPc()
{
    s.stack[2] = s.stack[1];
    s.stack[1] = s.stack[0];
    s.stack[0] = s.pc;
}

uint8_t M58846::readGenPort(int port)
{
    if (port == PORT_S) return uint8_t(s.portS | m_io->readS());
    if (port == PORT_F) return uint8_t(s.portF | (m_io->readF() & 0xf));
    return 0;
}

void M58846::writeGenPort(int port, uint8_t data)
{
    switch (port) {
    case PORT_S: s.portS = data; m_io->writePort(PORT_S, data); break;
    case PORT_F: s.portF = data & 0xf; m_io->writePort(PORT_F, data & 0xf); break;
    case PORT_G: m_io->writePort(PORT_G, data & 0xf); break;
    case PORT_U: m_io->writePort(PORT_U, data & 1); break;
    }
}

int M58846::readDPin(int bit)
{
    bit &= 0xf;
    uint16_t d = (s.portD | m_io->readD()) & D_MASK;
    return d >> bit & 1;
}

void M58846::writeDPin(int bit, int state)
{
    if (bit == 16) { s.portD = 0; m_io->writeD(0); return; }
    bit &= 0xf;
    s.portD = uint16_t(((s.portD & ~(1 << bit)) | (state << bit)) & D_MASK);
    m_io->writeD(s.portD);
}

void M58846::doInterrupt(int which)
{
    s.inte = 0;
    s.irqflag[which] = 0;
    m_cycles++;
    pushPc();
    s.sms = s.sm;
    s.sm = 0;
    s.op = 0;      // fake nop
    s.pc = uint16_t(INT_PAGE << 7 | (which * 2));
}

void M58846::checkInterrupt()
{
    if (!s.inte) return;
    int which;
    if (s.irqflag[0]) which = 0;
    else if (s.irqflag[1] && s.tmrIrqEnabled[0]) which = 1;
    else if (s.irqflag[2] && s.tmrIrqEnabled[1]) which = 2;
    else return;
    doInterrupt(which);
}

void M58846::timerTick()
{
    // m58846_device::timer_update, every 6 oscillator clocks (one machine cycle)
    if (++s.tmrCount[0] == 127) {
        s.tmrCount[0] = 0;
        s.irqflag[1] = 1;
        s.possibleIrq = 1;
    }
    if ((s.v & 8) && ++s.tmrCount[1] == 0) {
        s.tmrCount[1] = s.tmrReload;
        s.irqflag[2] = 1;
        s.possibleIrq = 1;
        s.portT ^= 1;
        m_io->writeT(s.portT);
    }
}

int M58846::step()
{
    m_cycles = 0;
    s.prevOp = s.op;
    s.prevPc = s.pc;
    if (s.possibleIrq && !s.prohibitIrq && !s.skip) {
        s.possibleIrq = 0;
        checkInterrupt();
    }
    s.prohibitIrq = 0;
    m_cycles++;
    uint16_t a = uint16_t(s.pc & 0x7ff);
    s.op = uint16_t((m_rom[a * 2] | m_rom[a * 2 + 1] << 8) & 0x1ff);
    s.bitmask = uint8_t(1 << (s.op & 3));
    s.pc = uint16_t((s.pc & ~0x7f) | ((s.pc + 1) & 0x7f));    // stays in the same page
    if (s.skip) {
        if (s.op != BA_OP && (s.op & ~0xf) != SP_MASK) {
            s.skip = 0;
            s.op = 0;    // fake nop
        }
    } else {
        execute();
    }
    for (int i = 0; i < m_cycles; i++) timerTick();
    return m_cycles;
}

void M58846::opLcps()
{
    if ((s.op & 1) != s.cps) {
        s.cps = s.op & 1;
        uint8_t x = s.x, y = s.y, z = s.z, cy = s.cy;
        s.x = s.x2; s.y = s.y2; s.z = s.z2; s.cy = s.cy2;
        s.x2 = x; s.y2 = y; s.z2 = z; s.cy2 = cy;
    }
}

void M58846::opXam()
{
    uint8_t a = s.a;
    s.a = ramR();
    ramW(a);
    s.x ^= s.op & 3;
}

void M58846::opDey()
{
    s.y = (s.y - 1) & 0xf;
    s.skip = (s.y == 0xf);
}

void M58846::opAmc()
{
    s.a = uint8_t(s.a + ramR() + s.cy);
    s.cy = s.a >> 4 & 1;
    s.a &= 0xf;
}

void M58846::opB()
{
    s.prohibitIrq = 1;
    uint8_t page = uint8_t(s.pc >> 7);
    if ((s.prevOp & ~0xf) == SP_MASK) {
        s.sm = 0;
        page = s.spParam;
    } else if (s.sm) {
        page = uint8_t(SM_PAGE | (s.op >> 7 & 1));
    }
    s.pc = uint16_t(page << 7 | (s.op & 0x7f));
    if (s.baFlag) {
        s.baFlag = 0;
        s.pc = uint16_t((s.pc & ~0xf) | s.a);
    }
}

void M58846::opRt()
{
    s.prohibitIrq = 1;
    s.sm = 0;
    popPc();
}

void M58846::execute()
{
    const uint16_t op = s.op;
    switch (op & 0x1f0) {
    case 0x30: s.skip = (s.y == (op & 0xf)); return;                       // SEY
    case 0x70: s.prohibitIrq = 1; s.spParam = op & 0xf; return;            // SP
    case 0xa0: {                                                           // A
        uint8_t n = op & 0xf;
        s.a = uint8_t(s.a + n);
        s.skip = !((s.a & 0x10) || n == 6);
        s.a &= 0xf;
        return;
    }
    case 0xb0:                                                             // LA
        s.prohibitIrq = 1;
        if ((op & ~0xf) != (s.prevOp & ~0xf)) s.a = op & 0xf;
        return;
    case 0xc0: case 0xd0: case 0xe0: case 0xf0:                            // LXY
        s.prohibitIrq = 1;
        if ((op & ~0x3f) != (s.prevOp & ~0x3f)) { s.x = op >> 4 & 3; s.y = op & 0xf; }
        return;
    }
    switch (op & 0x1fc) {
    case 0x20: s.skip = !(ramR() & s.bitmask); return;                      // SZB
    case 0x4c: ramW(ramR() | s.bitmask); return;                            // SB
    case 0x58: s.skip = !(m_io->readK() & s.bitmask); return;               // SZK
    case 0x5c: ramW(ramR() & ~s.bitmask); return;                           // RB
    case 0x60: opXam(); return;                                             // XAM
    case 0x64: s.a = ramR(); s.x ^= op & 3; return;                         // TAM
    case 0x68: opXam(); opDey(); return;                                    // XAMD
    case 0x6c: opXam(); s.skip = ((s.y & 0xf) == 0xf); s.y = (s.y + 1) & 0xf; return;   // XAMI
    }
    switch (op) {
    case 0x06: case 0x07: writeGenPort(PORT_U, op & 1); return;            // SU
    case 0x40: case 0x41: opLcps(); return;                                // LCPS
    case 0x4a: case 0x4b: s.z = op & 1; return;                            // LZ
    case 0x54: case 0x55: s.a = readGenPort(PORT_S) >> ((op & 1) ? 0 : 4) & 0xf; return;   // IAS
    case 0x00: return;                                                     // NOP
    case 0x01: s.prohibitIrq = 1; s.baFlag = 1; return;                    // BA
    case 0x02: s.y = (s.y + 1) & 0xf; s.skip = (s.y == 0); return;         // INY
    case 0x03: opDey(); return;                                            // DEY
    case 0x04: s.prohibitIrq = 1; s.inte = 0; return;                      // DI
    case 0x05: s.prohibitIrq = 1; s.possibleIrq = 1; s.inte = 1; return;   // EI
    case 0x09: s.a = s.e & 0xf; s.b = s.e >> 4; return;                    // TABE (undocumented)
    case 0x0a: s.a = (s.a + ramR()) & 0xf; return;                         // AM
    case 0x0b: writeGenPort(PORT_S, s.e); return;                          // OSE
    case 0x0c: s.y = s.a; return;                                          // TYA
    case 0x0f: s.a ^= 0xf; return;                                         // CMA
    case 0x10: writeGenPort(PORT_S, 0); return;                            // CLS
    case 0x11: writeDPin(16, 0); writeGenPort(PORT_S, 0); return;          // CLDS
    case 0x13: writeDPin(16, 0); return;                                   // CLD
    case 0x14: writeDPin(s.y, 0); return;                                  // RD
    case 0x15: writeDPin(s.y, 1); return;                                  // SD
    case 0x16: return;                                                     // TEPA (illegal here)
    case 0x17: return;                                                     // OSPA (illegal here)
    case 0x18: { uint8_t c = s.a >> 3 & 1; s.a = (s.a << 1 | s.cy) & 0xf; s.cy = c; return; }   // RL
    case 0x19: { uint8_t c = s.a & 1; s.a = uint8_t(s.a >> 1 | s.cy << 3); s.cy = c; return; } // RR
    case 0x1a: s.e = uint8_t(s.b << 4 | s.a); return;                      // TEAB
    case 0x1b: writeGenPort(PORT_S, uint8_t(s.b << 4 | s.a)); return;      // OSAB
    case 0x1c: s.b = s.a; return;                                          // TBA
    case 0x1d: s.a = s.y; return;                                          // TAY
    case 0x1e: s.a = s.b; return;                                          // TAB
    case 0x26: s.skip = (s.a == ramR()); return;                           // SEAM
    case 0x2b: s.skip = !readDPin(s.y); return;                            // SZD
    case 0x2f: s.skip = !s.cy; return;                                     // SZC
    case 0x43: opAmc(); return;                                            // AMC
    case 0x44: opRt(); return;                                             // RT
    case 0x45: opRt(); s.skip = 1; return;                                 // RTS
    case 0x46: opRt(); s.sm = s.sms; return;                               // RTI
    case 0x48: s.cy = 0; return;                                           // RC
    case 0x49: s.cy = 1; return;                                           // SC
    case 0x53: opAmc(); s.skip = (s.cy != 0); return;                      // AMCS
    case 0x57: s.a = m_io->readK() & 0xf; return;                          // IAK
    case 0x81: writeGenPort(PORT_F, s.a); return;                          // OFA
    case 0x82: s.skip = s.irqflag[1]; s.irqflag[1] = 0; return;            // SNZ1
    case 0x83: s.skip = s.irqflag[2]; s.irqflag[2] = 0; return;            // SNZ2
    case 0x84: writeGenPort(PORT_G, s.a); return;                          // OGA
    case 0x85: s.tmrReload = s.tmrCount[1] = uint8_t(s.b << 4 | s.a); return;   // T2AB
    case 0x86: writeV(s.a); return;                                        // TVA
    case 0x8a: s.a = s.tmrCount[1] & 0xf; s.b = s.tmrCount[1] >> 4; return;    // TAB2
    case 0x8c: s.a = readGenPort(PORT_F); return;                          // IAF
    }
    if (op >= 0x180) {                                                     // B
        opB();
    } else if (op >= 0x100) {                                              // BM
        if (!s.sm || (s.prevOp & ~0xf) == SP_MASK) pushPc();
        s.sm = 1;
        opB();
    }
}
