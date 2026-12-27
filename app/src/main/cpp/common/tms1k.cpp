// PocketPlug - TMS1000 / TMS1100 (port of MAME's tms1k_base / tms1000 / tms1100, Wilbert Pol, hap)
// SPDX-License-Identifier: BSD-3-Clause

#include "tms1k.h"
#include <sstream>

namespace {
enum : uint32_t {
    M_15TN = 1u << 0, M_ATN = 1u << 1, M_AUTA = 1u << 2, M_AUTY = 1u << 3, M_C8 = 1u << 4, M_CIN = 1u << 5,
    M_CKM = 1u << 6, M_CKN = 1u << 7, M_CKP = 1u << 8, M_MTN = 1u << 9, M_MTP = 1u << 10, M_NATN = 1u << 11,
    M_NE = 1u << 12, M_STO = 1u << 13, M_STSL = 1u << 14, M_YTP = 1u << 15,
    // TMS1980
    M_NDMTP = 1u << 16, M_DMTP = 1u << 17, M_SSE = 1u << 18, M_SSS = 1u << 19, M_CME = 1u << 20, M_RSTR = 1u << 21,
};
enum : uint64_t {
    F_BR = 1ull << 0, F_CALL = 1ull << 1, F_CLO = 1ull << 2, F_COMC = 1ull << 3, F_COMX = 1ull << 4, F_COMX8 = 1ull << 5,
    F_LDP = 1ull << 6, F_LDX = 1ull << 7, F_RBIT = 1ull << 8, F_RETN = 1ull << 9, F_RSTR = 1ull << 10, F_SBIT = 1ull << 11,
    F_SETR = 1ull << 12, F_TDO = 1ull << 13, F_TPC = 1ull << 14,
    F_OFF = 1ull << 15, F_REAC = 1ull << 16, F_SAL = 1ull << 17, F_SBL = 1ull << 18, F_SEAC = 1ull << 19, F_XDA = 1ull << 20,
};
}

bool Pla::parse(const std::string& text, int inputs, int outputs)
{
    struct Term { uint32_t care, val, out; };
    std::vector<Term> terms;
    std::istringstream in(text);
    std::string line;
    while (std::getline(in, line)) {
        if (line.empty() || line[0] == '#' || line[0] == '.') continue;
        std::istringstream ls(line);
        std::string a, o;
        ls >> a >> o;
        if ((int)a.size() != inputs || (int)o.size() != outputs) continue;
        Term t{0, 0, 0};
        bool inhibit = false;
        for (int i = 0; i < inputs; i++) {
            if (a[i] == '0') t.care |= 1u << i;
            else if (a[i] == '1') { t.care |= 1u << i; t.val |= 1u << i; }
            else if (a[i] == '~') inhibit = true;
        }
        for (int f = 0; f < outputs; f++) if (o[f] == '1') t.out |= 1u << f;
        if (!inhibit) terms.push_back(t);
    }
    if (terms.empty()) return false;
    m_cache.assign(size_t(1) << inputs, 0);
    for (uint32_t v = 0; v < m_cache.size(); v++) {
        uint32_t s = 0;
        for (auto& t : terms) if ((v & t.care) == t.val) s |= t.out;
        m_cache[v] = s;
    }
    return true;
}

void TMS1K::configure(Type t, Io* io)
{
    m_type = t;
    m_io = io ? io : &m_null;
    m_1400 = t == TMS1400 || t == TMS1670;
    m_0970 = t == TMS0970;
    m_0980 = t == TMS0980;
    m_1980 = t == TMS1980 || m_0980;
    m_1100 = (t == TMS1100 || t == TMS1300 || t == TMS1170 || t == TMS1370 || m_1400);
    m_oPins = (t == TMS1070 || t == TMS1270) ? (t == TMS1270 ? 10 : 8) : 8;
    m_rPins = (t == TMS1200 || t == TMS1270) ? 13 : (t == TMS1300 || t == TMS1370 || t == TMS1670) ? 16 : 11;
    m_pcBits = 6;
    m_xBits = m_1100 ? 3 : 2;
    m_romMask = m_1400 ? 0xfff : m_1100 ? 0x7ff : 0x3ff;
    m_ramMask = m_1100 ? 0x7f : 0x3f;
    if (m_1980) { m_oPins = 7; m_rPins = 10; m_pcBits = 7; m_xBits = 4; m_romMask = 0x7ff; }
    if (m_0980) { m_oPins = 8; m_rPins = 9; }
    if (t == TMS1700) m_rPins = 9;        // a TMS1000 with half the ROM (mirrored) and half the RAM
    m_oMask = (1u << m_oPins) - 1;
    m_rMask = (1u << m_rPins) - 1;
    m_pcMask = (1u << m_pcBits) - 1;
    m_xMask = (1u << m_xBits) - 1;
    std::memset(&s, 0, sizeof(s));
}

bool TMS1K::setPlas0970(const std::string& instrPla, const std::string& segmentPla, std::string& error)
{
    if (!m_ipla.parse(instrPla, 8, 15)) { error = "The instructions PLA could not be read"; return false; }
    if (!m_spla.parse(segmentPla, 3, 8)) { error = "The segment PLA could not be read"; return false; }
    return true;
}

bool TMS1K::setRom(const std::vector<uint8_t>& rom, const std::string& microPla, const std::string& outputPla, std::string& error)
{
    if (m_1980) {
        if (rom.size() < 0x1000) { error = "The program ROM is too small"; return false; }
        m_rom = rom;
        if (!m_mpla.parse(microPla, 6, m_0980 ? 20 : 22)) { error = "The microinstructions PLA could not be read"; return false; }
        if (!(m_0980 ? m_opla.parse(outputPla, 4, 8) : m_opla.parse(outputPla, 5, 7))) { error = "The output PLA could not be read"; return false; }
        decode1980();
        return true;
    }
    m_rom.assign(size_t(m_romMask) + 1, 0);
    for (size_t i = 0; i < m_rom.size(); i++) if (m_type == TMS1700 && rom.size() >= 0x200) m_rom[i] = rom[i & 0x1ff]; else if (i < rom.size()) m_rom[i] = rom[i];
    if (m_0970) {
        // MAME tms0970_cpu_device::device_reset
        if (!m_mpla.parse(microPla, 5, 15)) { error = "The microinstructions PLA could not be read"; return false; }
        if (!m_opla.parse(outputPla, 4, 8)) { error = "The output PLA could not be read"; return false; }
        const uint32_t md[15] = { M_CKM, M_CKP, M_YTP, M_MTP, M_ATN, M_NATN, M_MTN, M_15TN, M_CKN, M_NE, M_C8, M_CIN, M_AUTA, M_AUTY, M_STO };
        const uint64_t id[8] = { F_LDP, F_TDO, F_COMX, F_LDX, F_SBIT, F_RBIT, F_SETR, F_RETN };
        for (uint32_t op = 0; op < 256; op++) {
            m_fixedDecode[op] = (op & 0x80) ? ((op & 0x40) ? F_CALL : F_BR) : 0;
            uint32_t imask = m_ipla.read(op);
            uint32_t msel = imask & 0x1f;
            // term 1 active and output bit 5 clear: the opcode picks the microinstruction itself
            if ((imask & 0x40) && !(imask & 0x20)) msel = (op & 0xf) | (op >> 1 & 0x10);
            msel = (msel & 1) << 4 | (msel & 2) << 2 | (msel & 4) | (msel & 8) >> 2 | (msel & 16) >> 4;
            uint32_t mmask = m_mpla.read(msel) ^ 0x09fe;
            uint32_t d = 0;
            for (int b = 0; b < 15; b++) if (mmask >> b & 1) d |= md[b];
            m_microDecode[op] = d;
            for (int b = 0; b < 8; b++) if (imask & (0x80u << b)) m_fixedDecode[op] |= id[b];
        }
        return true;
    }
    if (!m_mpla.parse(microPla, 8, 16)) { error = "The microinstructions PLA could not be read"; return false; }
    int oouts = (m_type == TMS1070 || m_type == TMS1270) ? 10 : 8;
    if (!m_otable && !m_opla.parse(outputPla, 5, oouts)) { error = "The output PLA could not be read"; return false; }

    const uint32_t md[16] = { M_STSL, M_AUTY, M_AUTA, M_CIN, M_C8, M_NE, M_CKN, M_15TN, M_MTN, M_NATN, M_ATN, M_MTP, M_YTP, M_CKP, M_CKM, M_STO };
    for (int op = 0; op < 256; op++) {
        uint32_t mask = m_mpla.read(uint32_t(op)) ^ 0x3fc8;
        uint32_t d = 0;
        for (int b = 0; b < 16; b++) if (mask >> b & 1) d |= md[b];
        m_microDecode[op] = d;
    }
    std::memset(m_fixedDecode, 0, sizeof(m_fixedDecode));
    m_fixedDecode[0x00] = F_COMX;
    m_fixedDecode[0x0a] = F_TDO;
    m_fixedDecode[0x0b] = F_CLO;
    m_fixedDecode[0x0c] = F_RSTR;
    m_fixedDecode[0x0d] = F_SETR;
    m_fixedDecode[0x0f] = F_RETN;
    for (int i = 0x10; i < 0x20; i++) m_fixedDecode[i] = F_LDP;
    for (int i = 0x30; i < 0x34; i++) m_fixedDecode[i] = F_SBIT;
    for (int i = 0x34; i < 0x38; i++) m_fixedDecode[i] = F_RBIT;
    for (int i = 0x3c; i < 0x40; i++) m_fixedDecode[i] = F_LDX;
    for (int i = 0x80; i < 0xc0; i++) m_fixedDecode[i] = F_BR;
    for (int i = 0xc0; i < 0x100; i++) m_fixedDecode[i] = F_CALL;
    if (m_1100) {
        m_fixedDecode[0x00] = 0;
        m_fixedDecode[0x09] = F_COMX8;
        m_fixedDecode[0x0b] = F_COMC;
        for (int i = 0x28; i < 0x30; i++) m_fixedDecode[i] = F_LDX;
        for (int i = 0x3c; i < 0x40; i++) m_fixedDecode[i] = 0;
    }
    if (m_1400) m_fixedDecode[0x0b] = F_TPC;
    return true;
}

bool TMS1K::setSegmentPla(const std::string& segmentPla, std::string& error)
{
    if (!m_spla.parse(segmentPla, 3, 8)) { error = "The segment PLA could not be read"; return false; }
    return true;
}

bool TMS1K::setInstrPla1980(const std::string& instrPla, std::string& error)
{
    if (!m_ipla.parse(instrPla, 9, 22)) { error = "The instructions PLA could not be read"; return false; }
    return true;
}

// MAME tms0980_cpu_device::decode_micro
uint32_t TMS1K::micro1980(uint32_t i) const
{
    i = (i & 1) << 5 | (i & 2) << 3 | (i & 4) << 1 | (i & 8) >> 1 | (i & 16) >> 3 | (i & 32) >> 5;
    const uint32_t mask = m_mpla.read(i) ^ 0x43fc3;
    const uint32_t md[21] = { M_NDMTP, M_DMTP, M_AUTY, M_AUTA, M_CKM, M_SSE, M_CKP, M_YTP, M_MTP, M_ATN, M_NATN, M_MTN, M_15TN, M_CKN,
        M_NE, M_C8, M_SSS, M_CME, M_CIN, M_STO, M_RSTR };
    uint32_t d = 0;
    for (int b = 0; b < 21; b++) if (mask >> b & 1) d |= md[b];
    return d;
}

// MAME tms0980_cpu_device::device_reset
void TMS1K::decode1980()
{
    const uint64_t id[15] = { F_LDP, F_SBL, F_OFF, F_RBIT, F_SAL, F_XDA, F_REAC, F_SETR, F_RETN, F_SBIT, F_TDO, F_COMX8, F_COMX, F_LDX, F_SEAC };
    m_fixed9.assign(0x200, 0); m_micro9.assign(0x200, 0); m_direct9.assign(0x40, 0);
    for (uint32_t op = 0; op < 0x200; op++) {
        const uint32_t im = m_ipla.read(op);
        if (op & 0x100) m_fixed9[op] = (op & 0x80) ? F_CALL : F_BR;
        for (int b = 0; b < 15; b++) if (im >> (7 + b) & 1) m_fixed9[op] |= id[b];
        m_micro9[op] = op < 0x40 ? 0 : micro1980(im & 0x3f);     // the first 64 go through m_direct9
    }
    for (uint32_t op = 0; op < 0x40; op++) m_direct9[op] = micro1980(op);
}

// one of the six clocks of a TMS1980 instruction (MAME tms1k_base execute_one with the TMS0980 parts)
void TMS1K::execOne1980(int sub)
{
    const uint32_t op = s.sr3, m = s.micro;
    const uint64_t f = s.fixed;
    switch (sub) {
    case 0:
        if ((f & F_BR) && s.status) { if (!s.clatch) s.pa = s.pb; s.pc = op & m_pcMask; }
        if ((f & F_CALL) && s.status) {
            const uint16_t prevPa = s.pa;
            if (!s.clatch) { s.clatch = 1; s.sr = s.pc; s.pa = s.pb; }
            s.pb = prevPa; s.pc = op & m_pcMask;
        }
        if (f & F_RETN) { if (s.clatch) { s.clatch = 0; s.pc = s.sr; } s.add = 0; s.bl = 0; s.pa = s.pb; }
        switch (op & 0x1f8) {
        case 0x008: { const uint8_t k = m_io->readK(); s.cki = uint8_t((k & 0xf) | (k & 0x10 ? 3 : 0)); break; }
        case 0x020: case 0x0a0: s.cki = uint8_t((1 << (s.c4 >> 2)) ^ 0xf); break;
        default: s.cki = (op & 0x140) == 0x040 ? s.c4 : 0; break;
        }
        s.ramIn = s.ram[ram1980(s.ramAddress)] & 0xf;
        s.damIn = s.ram[ram1980(s.ramAddress | 0x80)] & 0xf;
        s.p = 0; s.n = 0; s.carryIn = 0;
        break;
    case 1:
        s.romAddress = uint16_t(s.pa << m_pcBits | s.pc);
        if (m & M_15TN) s.n |= 0xf;
        if (m & M_ATN) s.n |= s.a;
        if (m & M_NATN) s.n |= (~s.a & 0xf);
        if (m & M_CKN) s.n |= s.cki;
        if (m & M_MTN) s.n |= s.ramIn;
        if (m & M_CKP) s.p |= s.cki;
        if (m & M_MTP) s.p |= s.ramIn;
        if (m & M_YTP) s.p |= s.y;
        if (m & M_DMTP) s.p |= s.damIn;
        if (m & M_NDMTP) s.p |= (~s.damIn & 0xf);
        if (m & M_CIN) s.carryIn |= 1;
        if (m & M_SSS) s.carryIn |= s.eac;
        break;
    case 2: {
        s.adderOut = uint8_t(s.p + s.n + s.carryIn);
        const int carry = s.adderOut >> 4 & 1;
        int status = 1;
        s.ramOut = -1;
        if (m & M_C8) status &= carry;
        if (m & M_NE) status &= (s.n != s.p);
        if (m & M_CKM) s.ramOut = s.cki;
        if (m & M_SSE) { s.eac = s.carryOut; if (s.add) s.eac |= uint8_t(carry); }
        s.carryOut = uint8_t(carry);
        if ((m & M_STO) || ((m & M_CME) && s.eac == s.add)) s.ramOut = s.a;
        if (f & F_SBIT) { if (s.ramOut == -1) s.ramOut = s.ramIn; s.ramOut = int16_t(s.ramOut | (s.cki ^ 0xf)); }
        if (f & F_RBIT) { if (s.ramOut == -1) s.ramOut = s.ramIn; s.ramOut = int16_t(s.ramOut & s.cki); }
        if ((f & F_SETR) && m_0980) {
            uint32_t ddig = (~m_opla.read(s.a) & s.o & 0xff) ? 0 : 1;      // as the TMS0970; it goes out with TDO
            s.r = (s.r & ~(1u << s.y)) | (ddig << s.y);
        } else if (f & F_SETR) { s.r |= 1u << s.y; m_io->writeR(s.r & m_rMask); }
        if (f & F_RSTR) { s.r &= ~(1u << s.y); m_io->writeR(s.r & m_rMask); }
        if ((f & F_TDO) && m_0980) { writeOReg(uint8_t(s.a & 7)); m_io->writeR(s.r & m_rMask); }
        else if (f & F_TDO) writeOReg(uint8_t(s.status << 4 | s.a));      // the live status, not a latch
        if (f & F_LDX) s.x = s.c4;
        if (f & F_COMX) s.x ^= m_xMask >> 1;                         // all but the top bit
        if (f & F_COMX8) s.x ^= 8;
        if (f & F_LDP) s.pb = s.c4;
        if (f & F_SEAC) s.eac = 1;
        if (f & F_REAC) s.eac = 0;
        if (f & F_SAL) s.add = 1;
        if (f & F_SBL) s.bl = 1;
        if (f & F_XDA) s.ramAddress |= 0x80;
        s.status = uint8_t(status);
        if (s.ramOut != -1) s.ram[ram1980(s.ramAddress)] = uint8_t(s.ramOut & 0xf);
        if (f & F_OFF) m_io->powerOff();
        break;
    }
    case 4: {
        if (m & M_AUTA) s.a = s.adderOut & 0xf;
        if (m & M_AUTY) s.y = s.adderOut & 0xf;
        const uint32_t o = (m_rom[(s.romAddress & 0x7ff) * 2] << 8 | m_rom[(s.romAddress & 0x7ff) * 2 + 1]) & 0x1ff;
        s.sr3 = o; s.opcode = uint8_t(o);
        s.c4 = uint8_t((o & 1) << 3 | (o & 2) << 1 | (o & 4) >> 1 | (o & 8) >> 3);
        const int r0 = o >> 8 & 1;
        // instructions PLA term 0: the opcode picks the microinstruction itself while R0, or R0 ^ BL, is 0
        s.micro = (m_ipla.read(o) & 0x40) && !((r0 & s.bl) ^ r0) ? m_direct9[o & 0x3f] : m_micro9[o];
        s.fixed = m_fixed9[o];
        if (s.micro & M_RSTR) s.fixed |= F_RSTR;
        nextPc();
        s.ramAddress = uint16_t(s.x << 4 | s.y);
        break;
    }
    default: break;
    }
}

void TMS1K::reset()
{
    s.pa = 0xf; s.pb = 0xf; s.pc = 0;
    s.ca = s.cb = s.cs = 0; s.ps = 0; s.sr3 = 0;
    s.eac = s.bl = s.add = s.status = s.clatch = 0;
    s.opcode = 0; s.micro = 0; s.fixed = 0; s.subcycle = 0;
    s.r = 0;
    m_io->writeR(0);
    writeOReg(0);
    m_io->writeR(0);
}

void TMS1K::nextPc()
{
    int high = 1 << (m_pcBits - 1);
    int fb = (s.pc << 1 & high) == (s.pc & high);
    if (s.pc == (m_pcMask >> 1)) fb = 1;
    else if (s.pc == m_pcMask) fb = 0;
    s.pc = uint16_t((s.pc << 1 | fb) & m_pcMask);
}

void TMS1K::readOpcode()
{
    s.opcode = m_rom[s.romAddress & m_romMask];
    uint8_t o = s.opcode;
    s.c4 = uint8_t((o & 1) << 3 | (o & 2) << 1 | (o & 4) >> 1 | (o & 8) >> 3);
    s.fixed = m_fixedDecode[o];
    s.micro = m_microDecode[o];
    nextPc();
}

void TMS1K::writeOReg(uint8_t index)
{
    s.oIndex = index;
    if (m_0970 || m_0980) { s.o = uint16_t(m_spla.read(index & 7)); m_io->writeO(uint16_t(s.o & m_oMask)); return; }
    s.o = uint16_t(m_otable ? m_otable[index & 0x1f] : m_opla.read(index & 0x1f));
    m_io->writeO(uint16_t(s.o & m_oMask));
}

void TMS1K::setCki()
{
    switch (s.opcode & 0xf8) {
    case 0x08: s.cki = m_io->readK() & 0xf; break;
    case 0x30: case 0x38: s.cki = uint8_t((1 << (s.c4 >> 2)) ^ 0xf); break;
    case 0x00: case 0x40: case 0x48: case 0x50: case 0x58: case 0x60: case 0x68: case 0x70: case 0x78: s.cki = s.c4; break;
    default: s.cki = 0; break;
    }
}

int TMS1K::run(int clocks)
{
    m_icount = clocks;
    while (m_icount > 0) {
        m_icount--;
        s.total++;
        if (m_1980) execOne1980(s.subcycle); else execOne(s.subcycle);
        s.subcycle = uint8_t((s.subcycle + 1) % 6);
    }
    return clocks - m_icount;
}

void TMS1K::execOne(int sub)
{
    switch (sub) {
    case 0: {
        if (m_1400) {   // MAME op_brn / op_calln / op_retnn: a 3-level stack
            if ((s.fixed & F_BR) && s.status) { s.pa = s.pb; s.ca = s.cb; s.pc = s.opcode & m_pcMask; }
            if (s.fixed & F_CALL) {
                if (s.status) {
                    s.clatch = uint8_t((s.clatch << 1 | 1) & 7);
                    s.sr3 = (s.sr3 << m_pcBits | s.pc) & 0x3ffff; s.pc = s.opcode & m_pcMask;
                    s.ps = uint16_t((s.ps << 4 | s.pa) & 0xfff); s.pa = s.pb;
                    s.cs = uint16_t((s.cs << 2 | s.ca) & 0x3f); s.ca = s.cb;
                } else { s.pb = s.pa; s.cb = s.ca; }
            }
            if ((s.fixed & F_RETN) && (s.clatch & 1)) {
                s.clatch >>= 1;
                s.pc = uint16_t(s.sr3 & m_pcMask); s.sr3 >>= m_pcBits;
                s.pa = s.pb = s.ps & 0xf; s.ps >>= 4;
                s.ca = s.cb = s.cs & 3; s.cs >>= 2;
            }
            setCki();
            s.ramIn = s.ram[s.ramAddress & m_ramMask] & 0xf;
            s.damIn = s.ram[(s.ramAddress | (0x10 << (m_xBits - 1))) & m_ramMask] & 0xf;
            s.p = 0; s.n = 0; s.carryIn = 0;
            break;
        }
        // branch / call / return (one stack level)
        if (s.fixed & F_BR) {
            if (s.status) { if (s.clatch == 0) s.pa = s.pb; s.ca = s.cb; s.pc = s.opcode & m_pcMask; }
        }
        if (s.fixed & F_CALL) {
            if (s.status) {
                uint16_t prevPa = s.pa;
                if (!s.clatch) { s.clatch = 1; s.sr = s.pc; s.pa = s.pb; s.cs = s.ca; }
                s.ca = s.cb; s.pb = prevPa; s.pc = s.opcode & m_pcMask;
            }
        }
        if (s.fixed & F_RETN) {
            if (s.clatch) { s.clatch = 0; s.pc = s.sr; s.ca = s.cs; }
            s.add = 0; s.bl = 0; s.pa = s.pb;
        }
        setCki();
        s.ramIn = s.ram[s.ramAddress & m_ramMask] & 0xf;
        s.damIn = s.ram[(s.ramAddress | (0x10 << (m_xBits - 1))) & m_ramMask] & 0xf;
        s.p = 0; s.n = 0; s.carryIn = 0;
        break;
    }
    case 1: {
        s.romAddress = uint16_t((s.ca << (m_pcBits + 4)) | (s.pa << m_pcBits) | s.pc);
        uint32_t m = s.micro;
        if (m & M_15TN) s.n |= 0xf;
        if (m & M_ATN) s.n |= s.a;
        if (m & M_NATN) s.n |= (~s.a & 0xf);
        if (m & M_CKN) s.n |= s.cki;
        if (m & M_MTN) s.n |= s.ramIn;
        if (m & M_CKP) s.p |= s.cki;
        if (m & M_MTP) s.p |= s.ramIn;
        if (m & M_YTP) s.p |= s.y;
        if (m & M_CIN) s.carryIn |= 1;
        break;
    }
    case 2: {
        uint32_t m = s.micro;
        s.adderOut = uint8_t(s.p + s.n + s.carryIn);
        int carryOut = s.adderOut >> 4 & 1;
        int status = 1;
        s.ramOut = -1;
        if (m & M_C8) status &= carryOut;
        if (m & M_NE) status &= (s.n != s.p);
        if (m & M_CKM) s.ramOut = s.cki;
        s.carryOut = uint8_t(carryOut);
        if (m & M_STO) s.ramOut = s.a;
        uint64_t f = s.fixed;
        if (f & F_SBIT) { if (s.ramOut == -1) s.ramOut = s.ramIn; s.ramOut = int16_t(s.ramOut | (s.cki ^ 0xf)); }
        if (f & F_RBIT) { if (s.ramOut == -1) s.ramOut = s.ramIn; s.ramOut = int16_t(s.ramOut & s.cki); }
        if (m_0970 && (f & F_SETR)) {
            // the digit line is a coincidence between the output PLA and segment PLA rows; it goes out with TDO
            uint32_t ddig = (~m_opla.read(s.a) & s.o & 0xff) ? 0 : 1;
            s.r = (s.r & ~(1u << s.y)) | (ddig << s.y);
        } else if (f & (F_SETR | F_RSTR)) {
            int index = m_1100 ? ((s.x >> (m_xBits - 1) & 1) << 4 | s.y) : s.y;
            if (f & F_SETR) s.r |= (1u << index); else s.r &= ~(1u << index);
            m_io->writeR(s.r & m_rMask);
        }
        if ((f & F_TDO) && m_0970) { writeOReg(uint8_t(s.a & 7)); m_io->writeR(s.r & m_rMask); }
        else if (f & F_TDO) writeOReg(uint8_t(s.statusLatch << 4 | s.a));
        if (f & F_CLO) writeOReg(0);
        if (f & F_LDX) s.x = uint8_t(s.c4 >> (4 - m_xBits));
        if (f & F_COMX) s.x ^= m_xMask;
        if (f & F_COMX8) s.x ^= uint8_t(1 << (m_xBits - 1));
        if (f & F_LDP) s.pb = s.c4;
        if (f & F_COMC) s.cb ^= 1;
        if (f & F_TPC) s.cb = s.pb & 3;
        s.status = uint8_t(status);
        if (s.ramOut != -1 && !(m_type == TMS1700 && s.ramAddress & 8)) s.ram[s.ramAddress & m_ramMask] = uint8_t(s.ramOut & 0xf);   // TMS1700: Y 8-15 isn't there
        break;
    }
    case 4: {
        uint32_t m = s.micro;
        if (m & M_AUTA) s.a = s.adderOut & 0xf;
        if (m & M_AUTY) s.y = s.adderOut & 0xf;
        if (m & M_STSL) s.statusLatch = s.status;
        readOpcode();
        s.ramAddress = uint16_t(s.x << 4 | s.y);
        break;
    }
    default: break;
    }
}
