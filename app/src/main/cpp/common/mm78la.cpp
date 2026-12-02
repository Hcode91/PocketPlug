// PocketPlug - Rockwell MM78LA. Port of MAME's cpu/pps41; see mm78la.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "mm78la.h"
#include <cstring>
#include <sstream>

namespace {
constexpr uint16_t PRGMASK = 0x7ff;
constexpr int D_PINS = 12, R_PINS = 14;
constexpr uint16_t D_MASK = (1 << D_PINS) - 1;
inline int bit(uint32_t v, int n) { return (v >> n) & 1; }
}

void MM78LA::setRom(const uint8_t* rom, size_t n)
{
    std::memset(m_rom, 0, sizeof(m_rom));
    std::memcpy(m_rom, rom, n < sizeof(m_rom) ? n : sizeof(m_rom));
}

bool MM78LA::setPla(const std::string& text)
{
    // .i 4 / .o 28: each product term is "iiii oooo...": input char k = input bit k, output
    // char f = output bit f. MAME ORs the outputs of every matching term.
    std::memset(m_pla, 0, sizeof(m_pla));
    std::istringstream in(text);
    std::string line;
    int terms = 0;
    while (std::getline(in, line)) {
        if (line.empty() || line[0] == '#' || line[0] == '.') continue;
        std::istringstream ls(line);
        std::string ins, outs;
        if (!(ls >> ins >> outs) || ins.size() != 4 || outs.size() != 28) continue;
        uint32_t o = 0;
        for (int f = 0; f < 28; f++) if (outs[f] == '1') o |= 1u << f;
        for (int v = 0; v < 16; v++) {
            bool match = true;
            for (int k = 0; k < 4; k++) {
                char ch = ins[k];
                if ((ch == '1' && !bit(v, k)) || (ch == '0' && bit(v, k)) || ch == '~') { match = false; break; }
            }
            if (match) m_pla[v] |= o;
        }
        terms++;
    }
    return terms > 0;
}

void MM78LA::reset()
{
    uint8_t ram[128];
    std::memcpy(ram, s.ram, sizeof(ram));
    std::memset(&s, 0, sizeof(s));
    std::memcpy(s.ram, ram, sizeof(ram));
    s.pc = (PRGMASK >> 1) & ~0x3f;
    s.intLine[0] = s.intLine[1] = 1;     // GND = 1
    s.rOutput = 0; m_h->writeR(0);       // the LA's R mask is 0 at reset
    s.dOutput = 0; m_h->writeD(0);
    s.toneCount = 1; s.spkOutput = 2;
    m_h->writeSpk(s.spkOutput);
}

void MM78LA::toggleSpeaker()
{
    s.spkOutput ^= 3;
    m_h->writeSpk(s.spkOutput);
}

void MM78LA::cycle()
{
    m_icount--;
    s.toneCount++;
    if (s.toneOn && s.toneCount == s.toneFreq) { toggleSpeaker(); s.toneCount = 1; }
}

void MM78LA::incPc()
{
    // the low part is an LFSR
    int feed = ((s.pc & 0x3e) == 0) ? 1 : 0;
    feed ^= (s.pc >> 1 ^ s.pc) & 1;
    s.pc = uint16_t((s.pc & ~0x3f) | (s.pc >> 1 & 0x1f) | (feed << 5));
}

void MM78LA::popPc() { s.pc = s.stack[0] & PRGMASK; s.stack[0] = s.stack[1]; }
void MM78LA::pushPc() { s.stack[1] = s.stack[0]; s.stack[0] = s.pc; }

int MM78LA::run(int cycles)
{
    m_icount = cycles;
    while (m_icount > 0) {
        s.prev3Op = s.prev2Op; s.prev2Op = s.prevOp; s.prevOp = s.op;
        s.prevPc = s.pc;
        s.prev2B = s.prevB; s.prevB = s.b;
        s.prevC = s.c;
        s.op = m_rom[s.pc & PRGMASK];
        incPc();
        cycle();
        if (s.skip) {
            s.skip = isTr(s.op);     // still skip through prefix(es)
            s.op = 0;
        } else if (s.skipCount) {
            s.skipCount--;
            s.op = s.prevOp; s.prevOp = s.prev2Op; s.prev2Op = s.prev3Op;
        } else {
            executeOne();
        }
        s.ramAddr = s.b;
        if (s.ramDelay) { s.ramAddr = uint8_t((s.ramAddr & ~0xf) | (s.prevB & 0xf)); s.ramDelay = 0; }
        if (s.sag) { s.ramAddr = uint8_t((s.ramAddr & 0xf) | 0x30); s.sag = 0; }
        s.cIn = s.cDelay ? s.prevC : s.c;
        s.cDelay = 0;
    }
    return cycles - m_icount;
}

void MM78LA::opX()
{
    uint8_t a = s.a;
    s.a = ramR();
    ramW(a);
    s.b ^= s.op << 4 & 0x30;
}

void MM78LA::opAc()
{
    s.a = uint8_t(s.a + ramR() + s.cIn);
    s.c = s.a >> 4 & 1;
    s.a &= 0xf;
    s.cDelay = 1;
}

void MM78LA::opTl()
{
    cycle();
    s.pc = uint16_t((~s.prevOp & 0xf) << 6 | (~s.op & 0x3f));
}

void MM78LA::opTml()
{
    cycle();
    pushPc();
    s.pc = uint16_t((~s.prevOp & 0xf) << 6 | (~s.op & 0x3f));
}

void MM78LA::executeOne()
{
    const uint8_t op = s.op;
    const uint16_t subMask = PRGMASK & ~0x7f;
    if (isTr(s.prevOp) && isTr(s.prev2Op)) {
        // 3-byte opcodes: TMLB / TLB
        if (op >= 0x80 && op < 0xc0) { opTml(); s.pc |= 0x400; }
        else if (op >= 0xc0) { opTl(); s.pc |= 0x400; }
    } else if (isTr(s.prevOp)) {
        switch (op & 0xf0) {
        case 0x30: break;                                                    // TR
        case 0x40: s.skip = (s.b & 0xf) == (op & 0xf); break;               // SKBEI
        case 0x60: if (op != 0x60) s.skip = s.a == (~op & 0xf); break;      // SKAEI
        case 0x80: case 0x90: case 0xa0: case 0xb0: opTml(); break;          // TML
        case 0xc0: case 0xd0: case 0xe0: case 0xf0: opTl(); break;          // TL
        default: break;
        }
    } else {
        switch (op & 0xf0) {
        case 0x10:      // LB x (successive LB/EOB are ignored)
            if (!(isLb(s.prevOp) && !isTr(s.prev2Op)) && !isEob(s.prevOp)) s.b = op & 0xf;
            break;
        case 0x30: break;                                                     // TR
        case 0x40:      // LAI x (successive LAI are ignored)
            if (!(isLai(s.prevOp) && !isTr(s.prev2Op))) s.a = op & 0xf;
            break;
        case 0x60:
            if (op != 0x60) {    // AISK x (no skip for x = 6)
                s.a = uint8_t(s.a + (op & 0xf));
                s.skip = !(s.a & 0x10);
                s.a &= 0xf;
                if ((op & 0xf) == 6) s.skip = 0;
            } else {             // I1SK
                s.a = uint8_t(s.a + (m_h->readP() & 0xf));
                s.skip = !(s.a & 0x10);
                s.a &= 0xf;
            }
            break;
        case 0x80: case 0x90: case 0xa0: case 0xb0:      // TM x
            cycle();
            if ((s.pc & subMask) != subMask) pushPc();
            s.pc = uint16_t((PRGMASK & ~0x3f) | (~op & 0x3f));
            break;
        case 0xc0: case 0xd0: case 0xe0: case 0xf0:      // T x
            cycle();
            if ((s.pc & subMask) == subMask) s.pc &= ~0x40;
            s.pc = uint16_t((s.pc & ~0x3f) | (~op & 0x3f));
            break;
        default:
            switch (op & 0xfc) {
            case 0x08: case 0x0c: {     // EOB x
                bool firstLb = (isLb(s.prevOp) && !isTr(s.prev2Op)) && !(isLb(s.prev2Op) && !isTr(s.prev3Op)) && !isEob(s.prev2Op);
                if ((!(isLb(s.prevOp) && !isTr(s.prev2Op)) && !isEob(s.prevOp)) || firstLb) s.b ^= (op << 4) & 0x7f;
                break;
            }
            case 0x20: ramW(uint8_t(ramR() | (1 << (op & 3)))); break;             // SB
            case 0x24: ramW(uint8_t(ramR() & ~(1 << (op & 3)))); break;            // RB
            case 0x28: s.skip = !bit(ramR(), op & 3); break;                       // SKBF
            case 0x50: s.a = ramR(); s.b ^= op << 4 & 0x30; break;                 // L
            case 0x54: opX(); s.b = uint8_t((s.b & ~0xf) | ((s.b + 1) & 0xf)); s.skip = (s.b & 0xf) == 0; s.ramDelay = 1; break;    // XNSK
            case 0x58: opX(); s.b = uint8_t((s.b & ~0xf) | ((s.b - 1) & 0xf)); s.skip = (s.b & 0xf) == 0xf; s.ramDelay = 1; break;  // XDSK
            case 0x5c: opX(); break;                                               // X
            default:
                switch (op) {
                case 0x00: break;                                                  // NOP
                case 0x01: {                                                       // SKISL
                    if (s.ramAddr & 0x40) break;
                    uint8_t bl = s.ramAddr & 0xf;
                    if (bl < D_PINS) s.skip = !bit((s.dOutput | m_h->readD()) & D_MASK, bl);
                    break;
                }
                case 0x02: s.skip = !s.cIn; break;                                 // SKNC
                case 0x03: toggleSpeaker(); break;                                 // INT0H: the LA toggles the speaker
                case 0x04: break;                                                  // INT1L: unknown on the LA
                case 0x05: s.c = 0; break;                                         // RC
                case 0x06: s.c = 1; break;                                         // SC
                case 0x07: s.sag = 1; break;                                       // SAG
                case 0x2c: break;                                                  // TAB (delayed, below)
                case 0x2d:                                                         // IOS: tone frequency
                    s.toneFreq = uint8_t(s.toneFreq >> 4 | (s.a << 4));
                    if (s.iosState == 1) { s.toneOn = 1; s.toneCount = 1; } else s.toneOn = 0;
                    s.iosState = uint8_t((s.iosState + 1) % 3);
                    break;
                case 0x2e: cycle(); popPc(); s.skip = 1; break;                    // RTSK
                case 0x2f: cycle(); popPc(); break;                                // RT
                case 0x70: case 0x71: {                                            // SOS / ROS
                    if (s.ramAddr & 0x40) break;
                    uint8_t bl = s.ramAddr & 0xf;
                    if (bl < D_PINS) {
                        if (op == 0x70) s.dOutput = uint16_t((s.dOutput | (1 << bl)) & D_MASK);
                        else s.dOutput = uint16_t(s.dOutput & ~(1 << bl));
                        m_h->writeD(s.dOutput);
                    }
                    break;
                }
                case 0x72: {                                                       // IX: A+carry through the PLA
                    uint32_t out = ~m_pla[s.a & 0xf] & 0x0fffffff;
                    static const int order[28] = { 26,22,18,14,10,6,2,1,5,9,13,17,21,25, 27,23,19,15,11,7,3,0,4,8,12,16,20,24 };
                    uint32_t sw = 0;
                    for (int i = 0; i < 28; i++) sw |= uint32_t(bit(out, order[i])) << (27 - i);
                    s.rOutput = uint16_t(sw >> (s.cIn ? 0 : 14) & 0x3fff);
                    m_h->writeR(s.rOutput);
                    break;
                }
                case 0x73: {                                                       // OX: A+carry to the upper RO half
                    uint16_t mask = (1 << (R_PINS / 2)) - 1;
                    s.rOutput = uint16_t((s.rOutput & mask) | (s.cIn << 4 | s.a) << (R_PINS / 2));
                    m_h->writeR(s.rOutput);
                    break;
                }
                case 0x74: { uint8_t a = s.a; s.a = s.s; s.s = a; break; }        // XAS
                case 0x75: s.x = s.a; break;                                       // LXA
                case 0x76: s.b = uint8_t((s.b & ~0xf) | s.a); break;               // LBA (no RAM delay on the MM78)
                case 0x77: s.a ^= 0xf; break;                                      // COM
                case 0x78: s.a = uint8_t(~m_h->readP() >> 4 & 0xf); break;         // I2C
                case 0x79: { uint8_t a = s.a; s.a = s.x; s.x = a; break; }        // XAX
                case 0x7a: { uint8_t a = s.a; s.a = s.b & 0xf; s.b = uint8_t((s.b & ~0xf) | a); s.ramDelay = 1; break; }   // XAB
                case 0x7b: {                                                       // IOA: A+carry to the lower RO half
                    uint16_t mask = (1 << (R_PINS / 2)) - 1;
                    s.rOutput = uint16_t((s.rOutput & ~mask) | (s.cIn << 4 | s.a));
                    m_h->writeR(s.rOutput);
                    break;
                }
                case 0x7c: opAc(); break;                                          // AC
                case 0x7d: opAc(); s.skip = s.c; break;                            // ACSK (inverted on the MM78)
                case 0x7e: s.a = uint8_t((s.a + ramR()) & 0xf); break;             // A
                case 0x7f: s.skip = s.a == ramR(); break;                          // SKMEA
                default: break;
                }
                break;
            }
            break;
        }
    }
    // TAB is delayed by one opcode (including a single TR)
    if (s.prevOp == 0x2c) { s.skipCount = uint8_t(s.a + 1); s.a = 0xf; }
}
