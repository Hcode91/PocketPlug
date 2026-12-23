// PocketPlug - Matsushita MN1400. See mn1400.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "mn1400.h"

bool MN1400::setRom(const std::vector<uint8_t>& rom, const std::string& outputPla)
{
    if (rom.size() != sizeof(m_rom)) return false;
    std::memcpy(m_rom, rom.data(), sizeof(m_rom));
    return m_opla.parse(outputPla, 5, 8);
}

void MN1400::reset()
{
    s.pc = 0;
    s.status = s.ec = 0;
    outC(0);
    outD(0);
    m_io->writeE(0);
}

void MN1400::outD(uint8_t index)
{
    uint32_t v = m_opla.read(index);
    auto b = [&](int n) { return v >> n & 1; };
    v = b(7) << 7 | b(6) << 6 | b(5) << 5 | b(3) << 4 | b(1) << 3 | b(2) << 2 | b(0) << 1 | b(4);
    if (m_28) v = (b(5) << 3 | b(3) << 2 | b(2) << 1 | b(1)) | 0xf0;     // DO0-DO3 are bonded to D1, D2, D3, D5
    m_io->writeD(uint8_t(~v));
}

int MN1400::run(int cycles)
{
    int done = 0;
    while (done < cycles) { int n = step(); done += n; s.total += uint64_t(n); }
    return done;
}

int MN1400::step()
{
    uint16_t prev = s.pc;
    uint8_t op = m_rom[s.pc], param = 0;
    s.pc = (s.pc + 1) & 0x3ff;
    int cyc = 1;
    if ((op & 0xf8) == 0x38 || (op & 0xf0) == 0x40 || (op & 0xf0) == 0xe0) {
        param = m_rom[s.pc];
        s.pc = (s.pc + 1) & 0x3ff;
        cyc = 2;
    }
    uint8_t* m = &s.ram[(s.x << 4 | s.y) & 0x3f];
    const uint8_t n = op & 0xf;
    auto store = [&](uint8_t v) { *m = v & 0xf; };
    auto incY = [&](int d) { s.y = uint8_t(s.y + d) & 0xf; setZ(s.y); };
    auto loadA = [&](uint8_t v) { s.a = v & 0xf; setZ(s.a); };
    auto sum = [&](int v) { setCZ(uint8_t(v)); s.a = uint8_t(v) & 0xf; };
    auto branch = [&](uint8_t mask) { if (bool(op & 1) == bool(mask)) s.pc = uint16_t((prev & ~0xff) | param); };

    switch (op >> 4) {
    case 0x5: loadA(n); return cyc;                                       // LI
    case 0x6: s.y = n; return cyc;                                        // LY
    case 0x7: loadA(s.a & n); return cyc;                                 // ANDI
    case 0x8: sum(s.a + n); return cyc;                                   // AI
    case 0x9: setCZ(uint8_t(s.a + (~n & 0xf) + 1)); return cyc;           // CI
    case 0xa: setZ(s.y ^ n); return cyc;                                  // CY
    case 0xb: store(*m | n); return 2;                                    // SM
    case 0xc: store(*m & ~n); return 2;                                   // RM
    case 0xd: setZ(s.a & n); return cyc;                                  // TB
    case 0xe: branch(uint8_t(s.status & (op >> 1 & 7))); return cyc;      // B(N)P / C / Z
    case 0xf: m_io->writeE(n); return cyc;                                // OTIE
    case 0x4:
        if (op & 8) { s.stack[s.sp] = s.pc; s.sp ^= 1; }                  // CAL
        s.pc = uint16_t((op & 7) << 8 | param) & 0x3ff;                   // JMP
        return cyc;
    case 0x3:
        if (op & 8) branch(uint8_t(m_io->readSns() & (op >> 1 & 3)));     // BS(N)0 / 1
        else s.x = op & 7;                                                // LX
        return cyc;
    default: break;
    }
    switch (op) {
    case 0x01: s.x = s.a; break;                                          // TAX
    case 0x02: loadA(s.y); break;                                         // TYA
    case 0x03: s.y = s.a; break;                                          // TAY
    case 0x04: loadA(s.a & *m); break;
    case 0x05: loadA(s.a | *m); break;
    case 0x06: loadA(s.a ^ *m); break;
    case 0x07: sum(s.a + *m + ((s.status & FC) ? 1 : 0)); break;          // A
    case 0x08: loadA(s.a ^ 0xf); break;                                   // CPL
    case 0x09: setCZ(uint8_t((s.a ^ 0xf) + *m + 1)); break;               // C
    case 0x0a: store(s.a); break;
    case 0x0b: store(s.a); incY(1); return 2;
    case 0x0c: store(s.a); incY(-1); return 2;
    case 0x0d: loadA(*m); break;
    case 0x0e: loadA(*m); incY(1); return 2;
    case 0x0f: loadA(*m); incY(-1); return 2;
    case 0x10: m_io->writeE(s.a); break;                                  // OTE
    case 0x11: outD(uint8_t(((s.status & FP) ? 0x10 : 0) | *m)); break;   // OTMD
    case 0x12: outD(uint8_t(((s.status & FP) ? 0x10 : 0) | s.a)); break;  // OTD
    case 0x13: outC(0); break;
    case 0x14: loadA(m_io->readA()); break;
    case 0x15: loadA(m_io->readB()); break;
    case 0x16: outC(uint16_t(s.c & ~(1 << s.y))); break;
    case 0x17: outC(uint16_t(s.c | (1 << s.y))); break;
    case 0x18: s.counter = uint8_t((s.counter & 0xf0) | s.a); break;
    case 0x19: s.counter = uint8_t((s.counter & 0xf) | s.a << 4); break;
    case 0x1a: loadA(s.counter); break;
    case 0x1b: loadA(s.counter >> 4); break;
    case 0x1c: s.ec = 0; break;
    case 0x1d: s.ec = 1; break;
    case 0x1e: sum(s.a + s.a); break;                                     // SL
    case 0x1f: s.sp ^= 1; s.pc = s.stack[s.sp] & 0x3ff; break;            // RET
    case 0x20: case 0x21: case 0x22: case 0x23: loadA(s.ram[op & 3]); break;
    case 0x24: case 0x25: case 0x26: case 0x27: s.ram[op & 3] = s.a; break;
    case 0x28: s.status &= uint8_t(~FC); break;
    case 0x29: s.status &= uint8_t(~FP); break;
    case 0x2a: s.status |= FC; break;
    case 0x2b: s.status |= FP; break;
    case 0x2c: incY(1); break;
    case 0x2d: incY(-1); break;
    case 0x2e: { uint8_t v = uint8_t(*m + 1); store(v); setCZ(v); return 2; }
    case 0x2f: { uint8_t v = uint8_t(*m + 0xf); store(v); setCZ(v); return 2; }
    default: break;                                                       // NOP
    }
    return cyc;
}
