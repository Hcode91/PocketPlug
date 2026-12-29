// PocketPlug - SSD XaviX 2
// SPDX-License-Identifier: BSD-3-Clause
//
// Port of MAME's tvgames/xavix2.cpp and cpu/xavix2/xavix2.cpp (Olivier
// Galibert, David Haywood), BSD-3-Clause; the 24Cxx EEPROM after MAME's i2cmem.

#include <set>
#include <map>
#include "xavix2.h"
#include <algorithm>
#include <climits>
#include <cmath>
#include <cstring>
#include <cstdio>
#include <cstdlib>

namespace {
const double CPU_CLOCK = 98000000.0;
const uint8_t BPO[8] = { 4, 3, 3, 2, 2, 2, 2, 1 };
const int SDW = 0x800, SDH = 0x400;

inline int r1(uint32_t op) { return (op >> 22) & 7; }
inline int r2(uint32_t op) { return (op >> 19) & 7; }
inline int r3(uint32_t op) { return (op >> 16) & 7; }
inline uint32_t val24u(uint32_t op) { return op & 0x00ffffff; }
inline uint32_t val22h(uint32_t op) { return op << 10; }
inline uint32_t val19s(uint32_t op) { return op & 0x40000 ? op | 0xfff80000 : op & 0x7ffff; }
inline uint32_t val19u(uint32_t op) { return op & 0x0007ffff; }
inline uint32_t val16s(uint32_t op) { return uint32_t(int32_t(int16_t(op >> 8))); }
inline uint32_t val14h(uint32_t op) { return (op << 10) & 0xfffc0000; }
inline uint32_t val14s(uint32_t op) { return op & 0x200000 ? (op >> 8) | 0xffffc000 : (op >> 8) & 0x3fff; }
inline uint32_t val11s(uint32_t op) { return op & 0x40000 ? (op >> 8) | 0xfffff800 : (op >> 8) & 0x7ff; }
inline uint32_t val11u(uint32_t op) { return (op >> 8) & 0x000007ff; }
inline uint32_t val8s(uint32_t op) { return uint32_t(int32_t(int8_t(op >> 16))); }
inline uint32_t val6u(uint32_t op) { return (op >> 16) & 0x3f; }
inline uint32_t val6s(uint32_t op) { return op & 0x200000 ? (op >> 16) | 0xffffffc0 : (op >> 16) & 0x3f; }
inline uint32_t val3u(uint32_t op) { return (op >> 16) & 7; }
inline uint32_t val3s(uint32_t op) { return op & 0x40000 ? (op >> 16) | 0xfffffff8 : (op >> 16) & 7; }
}

Xavix2Core::Xavix2Core(const Config& c) : m_cfg(c)
{
    m_sd.assign(size_t(SDW) * SDH, 0xff000000u);
    m_out.assign(size_t(640) * frameHeight(), 0xff000000u);
    if (c.propeller) m_ax[0] = m_ay[0] = 0;
}

bool Xavix2Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (const auto& r : roms)
        if (r.name == m_cfg.romName) {
            m_rom.assign(0x1000000, 0);
            std::memcpy(m_rom.data(), r.data.data(), std::min<size_t>(r.data.size(), m_rom.size()));
            // a smaller chip repeats through the 16 MB window (the Dragon Ball
            // games jump into the upper half of an 8 MB ROM)
            if (!r.data.empty() && r.data.size() < m_rom.size() && (m_rom.size() % r.data.size()) == 0)
                for (size_t o = r.data.size(); o < m_rom.size(); o += r.data.size()) std::memcpy(m_rom.data() + o, r.data.data(), r.data.size());
        }
    if (m_rom.empty()) { error = "Missing " + m_cfg.romName; return false; }
    reset();
    return true;
}

void Xavix2Core::reset()
{
    static uint8_t keep[sizeof(m_s.eep)];
    if (m_eepInit) std::memcpy(keep, m_s.eep, sizeof(keep));
    std::memset(&m_s, 0, sizeof(m_s));
    if (m_eepInit) std::memcpy(m_s.eep, keep, sizeof(keep));
    else std::memset(m_s.eep, 0xff, sizeof(m_s.eep));
    m_eepInit = true;
    m_s.sdar = 1;
    m_s.pc = 0x40000000;
    m_s.focal = 0x1c0; m_s.zFar = 0x7fff; m_s.gMode = 0x14; m_s.ambient = 4; m_s.hscale = 0x10; m_s.vmode = 0x240;
    m_s.light[0] = m_s.light[1] = m_s.light[2] = -18918;
    m_s.orgX = 0x400 - 320; m_s.orgY = 0x200 - 224;
    std::fill(m_sd.begin(), m_sd.end(), 0xff000000u);
}

// ---------------------------------------------------------------- memory

static int x2Frame = 0;

uint8_t Xavix2Core::rd8(uint32_t a)
{
#ifdef XAVIX_DEBUG
    static int wlo = -2, whi = 0;
    if (wlo == -2) { const char* e = getenv("X2RW"); if (e) sscanf(e, "%x-%x", &wlo, &whi); else wlo = -1; }
    if (wlo >= 0 && a >= uint32_t(wlo) && a <= uint32_t(whi)) { static std::set<uint64_t> seen; if (seen.insert((uint64_t(a) << 32) | m_s.pc).second) fprintf(stderr, "rd %04x pc %08x\n", a, m_s.pc); }
#endif
    if (a < 0x10000) return m_s.ram[a];
    if (m_cacheLeft && a - m_cacheAt < 8 && (m_cacheHas >> (a - m_cacheAt) & 1)) return m_cache[a - m_cacheAt];
    if (a < 0x01000000) return m_rom[a];
    if (a >= 0x40000000 && a < 0x41000000) return m_rom[a - 0x40000000];
    if (a >= 0xc0000000 && a < 0xc0000800 && !m_cfg.full) return uint8_t(m_s.palette[(a & 0x7ff) >> 2] >> ((a & 3) * 8));
    if (a >= 0xc0000000 && a < 0xc0020000) return m_s.vram[a - 0xc0000000];
    if (a >= 0xffffe000) return uint8_t(ioRead(a, 1));
    return 0;
}

void Xavix2Core::wr8(uint32_t a, uint8_t d)
{
#ifdef XAVIX_DEBUG
    static int wlo = -2, whi = 0;
    if (wlo == -2) { const char* e = getenv("X2WW"); if (e) sscanf(e, "%x-%x", &wlo, &whi); else wlo = -1; }
    if (wlo >= 0 && a >= uint32_t(wlo) && a <= uint32_t(whi)) { static std::set<uint64_t> seen; if (seen.insert((uint64_t(a) << 32) | m_s.pc).second) fprintf(stderr, "wr %04x = %02x pc %08x\n", a, d, m_s.pc); }
#endif
    if (a < 0x10000) { m_s.ram[a] = d; return; }
    if (a < 0x01000000 && m_cfg.full) {   // Muscle Stadium writes a pointer over one in its ROM and reads it straight back: the CPU's cache still has it
        if (!m_cacheLeft || a - m_cacheAt >= 8) { m_cacheAt = a; m_cacheHas = 0; }
        m_cache[a - m_cacheAt] = d; m_cacheHas |= uint8_t(1 << (a - m_cacheAt)); m_cacheLeft = 200;
        return;
    }
#ifdef XAVIX_DEBUG
    if (const char* e = getenv("X2SNDV")) { uint32_t v = atoi(e), b = 0xc0010000 + v * 64; if (a >= b && a < b + 64) fprintf(stderr, "f%d vw +%02x = %02x\n", x2Frame, a - b, d); }
#endif
    if (a >= 0xc0000800 && a < 0xc0020000) { m_s.vram[a - 0xc0000000] = d; return; }
    if (a >= 0xffffe000) ioWrite(a, d, 1);
}

// One colour to four bytes. The games read them back to fade them, so the value itself is kept too (the start of the video RAM)
void Xavix2Core::setPalette(uint32_t a, uint16_t d)
{
    const uint32_t i = (a & 0x7ff) >> 2;
#ifdef XAVIX_DEBUG
    if (getenv("X2PALS") && x2Frame >= atoi(getenv("X2PALS"))) fprintf(stderr, "sp f%d %03x=%04x pc %08x\n", x2Frame, i, d, m_s.pc);
#endif
    m_s.vram[i * 4] = uint8_t(d); m_s.vram[i * 4 + 1] = uint8_t(d >> 8);
    m_s.palette[i] = (d & 0x8000) ? 0 : (rgb555(d) | 0xff000000u);
    // a colour with the top bit set is light added to what is behind it; $8421, one step of each, is the games' "nothing here"
    if (m_cfg.full && (d & 0x8000)) {
        const uint32_t cr = d & 31, cg = d >> 5 & 31, cb = d >> 10 & 31;
        const uint32_t v = (cr > 1 ? cr - 1 : 0) << 19 | (cg > 1 ? cg - 1 : 0) << 11 | (cb > 1 ? cb - 1 : 0) << 3;
        m_s.palette[i] = v ? v | 0x01000000 : 0;
    }
}

void Xavix2Core::wr16(uint32_t a, uint16_t d)
{
    if (a >= 0xc0000000 && a < 0xc0000800) { setPalette(a, d); return; }
    if (a >= 0xffffe000) { ioWrite(a, d, 2); return; }
    wr8(a, uint8_t(d)); wr8(a + 1, uint8_t(d >> 8));
}

void Xavix2Core::wr32(uint32_t a, uint32_t d)
{
#ifdef XAVIX_DEBUG
    if (getenv("X2PAL") && x2Frame == atoi(getenv("X2PAL")) && a >= 0xc0000000 && a < 0xc0000800) fprintf(stderr, "pal %03x=%08x pc %08x\n", (a & 0x7ff) >> 2, d, m_s.pc);
#endif
    if (a >= 0xc0000000 && a < 0xc0000800) { setPalette(a, uint16_t(d)); return; }
    if (a >= 0xffffe000) { ioWrite(a, d, 4); return; }
    if (m_cfg.full && a < 0x10000) a &= ~3u;      // the RAM is 32 bits wide: a clearing loop of Muscle Stadium's steps by two past its end
    wr16(a, uint16_t(d)); wr16(a + 2, uint16_t(d >> 16));
}

uint32_t Xavix2Core::rgb555(uint16_t c)
{
    uint32_t r = c & 31, g = (c >> 5) & 31, b = (c >> 10) & 31;
    r = (r << 3) | (r >> 2); g = (g << 3) | (g >> 2); b = (b << 3) | (b >> 2);
    return (r << 16) | (g << 8) | b;
}

#ifdef XAVIX_DEBUG
static uint32_t* x2Pch = nullptr;
static uint32_t x2Tr[4096], x2Ti = 0;
#endif

uint32_t Xavix2Core::ioRead(uint32_t a, int size)
{
#ifdef XAVIX_DEBUG
    if (getenv("X2IO") && x2Frame >= atoi(getenv("X2IO"))) { static std::set<uint64_t> seen; if (seen.insert((uint64_t(a) << 32) | m_s.pc).second) fprintf(stderr, "R%d %08x pc %08x\n", size, a, m_s.pc); }
#endif
    switch (a & ~(size == 4 ? 3u : 0u)) {
    case 0xffffe010: return (m_s.intActive & (1 << IRQ_DMA)) ? 6 : 0;
    case 0xffffe200: return m_s.pioMode[0];
    case 0xffffe204: return m_s.pioMode[1];
    case 0xffffe208: {
        const uint32_t v = pioRead();
        return size == 4 ? v : (v >> ((a & 3) * 8)) & (size == 2 ? 0xffff : 0xff);
    }
    case 0xffffe209: case 0xffffe20a: case 0xffffe20b: return (pioRead() >> ((a & 3) * 8)) & (size == 2 ? 0xffff : 0xff);
    case 0xffffe804: return uint32_t(m_s.mtx[1]);
    case 0xffffe844: return m_s.zNear;
    case 0xffffe846: return m_s.zFar;
    case 0xffffe85c: return m_s.gDone;
    case 0xffffe650: return m_s.hscale;
    case 0xffffe656: return m_s.orgX;
    case 0xffffe658: return m_s.orgY;
    case 0xffffe859: {
#ifdef XAVIX_DEBUG
        if (const char* e = getenv("X2CAMST")) return uint32_t(strtoul(e, 0, 16));
#endif
        return 0;
    }
    case 0xffffe244: return m_s.linkStart;
    case 0xffffe246: return m_s.linkEnd;
    case 0xffffe248: return m_s.linkLen;
    case 0xffffe24a: case 0xffffe24b: return m_s.linkStart;   // receive pointer: back at the start once a packet is in
    case 0xffffe270: case 0xffffe271: return m_s.e270;
    case 0xffffea00: case 0xffffea04: case 0xffffea05: case 0xffffea06: case 0xffffea07: case 0xffffea08: if (m_cfg.full) return m_s.sndReg[a & 15]; break;
    case 0xffffea10: case 0xffffea11: case 0xffffea12: case 0xffffea13: case 0xffffea14: case 0xffffea15: case 0xffffea16: case 0xffffea17: {
        if (!m_cfg.full) break;
        uint32_t v = 0;   // a bit for every voice still sounding
        for (int i = 0; i < size * 8; i++) if (int k = int(a - 0xffffea10) * 8 + i; k < 64 && m_s.fv[k].on) v |= 1u << i;
        return v;
    }
    case 0xffffec48: if (m_cfg.full) return uint32_t(m_s.battery & 3) | 4; break;   // the batteries are above the level asked for
    case 0xffffe238: return 0;
    case 0xffffe239: return 2;
    case 0xffffe600: return m_s.gpu0bAdr;
    case 0xffffe602: return m_s.gpu0bCount;
    case 0xffffe604: return m_s.gpu1bAdr;
    case 0xffffe606: return m_s.gpu1bCount;
    case 0xffffe60a: return m_cfg.full ? m_s.vmode : 0x240;           // NTSC
    case 0xffffe630: case 0xffffe632: return 0x210;
    case 0xfffffc00: for (int i = 0; i <= 12; i++) if (m_s.intActive & (1 << i)) return uint32_t(i); return 0xff;
    case 0xfffffc08: return m_s.intNmi;
    case 0xfffffc0a: return m_s.intEnabled;
    }
    return 0;
}

void Xavix2Core::ioWrite(uint32_t a, uint32_t d, int size)
{
#ifdef XAVIX_DEBUG
    if (getenv("X2SND") && a >= 0xffffea00 && a < 0xffffec00) fprintf(stderr, "f%d snd W%d %08x = %08x pc %08x\n", x2Frame, size, a, d, m_s.pc);
    if (getenv("X2IO") && x2Frame >= atoi(getenv("X2IO"))) { static std::set<uint64_t> seen; if (seen.insert((uint64_t(a) << 32) | m_s.pc).second) fprintf(stderr, "W%d %08x = %08x pc %08x\n", size, a, d, m_s.pc); }
#endif
    auto combine32 = [&](uint32_t& reg) {
        if (size == 4) reg = d;
        else { int sh = (a & 3) * 8; uint32_t m = (size == 2 ? 0xffffu : 0xffu) << sh; reg = (reg & ~m) | ((d << sh) & m); }
    };
    auto combine16 = [&](uint16_t& reg) {
        if (size >= 2) reg = uint16_t(d);
        else { int sh = (a & 1) * 8; uint16_t m = uint16_t(0xff << sh); reg = uint16_t((reg & ~m) | ((d << sh) & m)); }
    };
    uint32_t base = a;
    if (a >= 0xffffe000 && a < 0xffffe004) base = 0xffffe000;
    else if (a >= 0xffffe200 && a < 0xffffe204) base = 0xffffe200;
    else if (a >= 0xffffe204 && a < 0xffffe208) base = 0xffffe204;
    else if (a >= 0xffffe208 && a < 0xffffe20c) base = 0xffffe208;
    else if ((a & 1) && size == 1) base = a & ~1u;
#ifdef XAVIX_DEBUG
    if (a == 0xffffe858) if (const char* e = getenv("X2CAMIRQ")) { static int n = 0; if (n++ < 3) fprintf(stderr, "cam cmd %02x\n", d & 0xff); irqRaise(atoi(e)); }
#endif
    if (a >= 0xffffe800 && a < 0xffffe830) {   // the matrix: 16.16, or 8.8 written as words
        if (size == 4) m_s.mtx[(a - 0xffffe800) / 4] = int32_t(d);
        else if (!(a & 3)) m_s.mtx[(a - 0xffffe800) / 4] = int16_t(d);
        return;
    }
    if (m_cfg.full) {
        if (a >= 0xffffea00 && a < 0xffffea09) { m_s.sndReg[a & 15] = uint8_t(d); if (size > 1) m_s.sndReg[(a & 15) + 1] = uint8_t(d >> 8); return; }
        if (a >= 0xffffea18 && a < 0xffffea1f) { for (int i = 0; i < size; i++) m_s.sndUpd[(a - 0xffffea18 + i) & 7] = uint8_t(d >> (8 * i)); return; }
        if (a == 0xffffea0a) { fullSoundCommand(uint16_t(d)); return; }
        if (a >= 0xffffe210 && a < 0xffffe220) {   // two timers: how many cycles
            uint32_t& t = m_s.timerLen[a >> 3 & 1];
            for (int i = 0; i < size; i++) { const int sh = int((a + i) & 3) * 8; t = (t & ~(0xffu << sh)) | (d >> (8 * i) & 255) << sh; }
            return;
        }
        if (a == 0xffffe220 || a == 0xffffe221) {   // and their control: bit 0 runs it, any write answers its interrupt
            const int t = a & 1;
            if ((d & 1) && !(m_s.timerCtl[t] & 1)) m_s.timerLeft[t] = m_s.timerLen[t];
            m_s.timerCtl[t] = uint8_t(d);
            irqClear(1u << (t ? IRQ_TIMERB : IRQ_LINKPOLL));
            if (m_cfg.gloves && !t && (d & 0xff) == 0x0f) {   // the glove unit is asked for a packet with it
                buildPacket();
                for (int i = 0; i < 16; i++) m_s.ram[(m_s.linkStart + i) & 0xffff] = m_pkt[i];
                m_s.linkLeft = 20000;
            }
            return;
        }
    }
    switch (base) {
    case 0xffffe840: combine16(m_s.focal); break;
    case 0xffffe844: combine16(m_s.zNear); break;
    case 0xffffe846: combine16(m_s.zFar); break;
    case 0xffffe848: if (m_cfg.full) midX() = d & 0xffff; break;
    case 0xffffe84a: if (m_cfg.full) midY() = d & 0xffff; break;
    case 0xffffe84c: if (a == base) m_s.gMode = uint8_t(d); break;
    case 0xffffe850: case 0xffffe852: case 0xffffe854: if (size >= 2) m_s.light[(base - 0xffffe850) / 2] = int16_t(d); break;
    case 0xffffe856: if (a == base) m_s.ambient = uint8_t(d); break;
    case 0xffffe858: if (a == base) geometry(uint8_t(d)); break;
    case 0xffffe85a: combine16(m_s.gCount); break;
    case 0xffffe860: combine16(m_s.gSrc); break;
    case 0xffffe862: combine16(m_s.gDst); break;
    case 0xffffe864: combine16(m_s.gOut); break;
    case 0xffffe646: if (a == base) m_s.lines240 = (d & 0xff) == 3; break;   // 3: 240 lines, $15: 480 interlaced
    case 0xffffe650: if (a == base) m_s.hscale = uint8_t(d); break;
    case 0xffffec48: if (a == base) m_s.battery = uint8_t(d); break;
    case 0xffffe656: combine16(m_s.orgX); break;
    case 0xffffe658: combine16(m_s.orgY); break;
    case 0xffffea0a: if (size >= 2) soundCommand(uint16_t(d)); break;
    case 0xffffea18: combine16(m_s.sndVol); break;
    case 0xffffea1c: if (a == 0xffffea1c) m_s.sndPanL = uint8_t(d); else m_s.sndPanR = uint8_t(d); break;   // $EA1D folds into here as a byte write
    case 0xffffe244: combine16(m_s.linkStart); break;
    case 0xffffe246: combine16(m_s.linkEnd); break;
    case 0xffffe248: combine16(m_s.linkLen); break;
    case 0xffffe270: combine16(m_s.e270); break;
    case 0xffffe234: if (a == 0xffffe235) irqClear((1u << IRQ_LINKPOLL) | (1u << IRQ_LINKDONE)); break;   // the link's interrupts are acknowledged here
    case 0xffffe220:
        if ((d & 0xff) == 0x0f) {   // request a packet from the unit
            buildPacket();
            for (int i = 0; i < 16; i++) m_s.ram[(m_s.linkStart + i) & 0xffff] = m_pkt[i];
            m_s.linkLeft = 20000;
        }
        break;
    case 0xffffe000: combine32(m_s.dmaSrc); break;
    case 0xffffe004: combine16(m_s.dmaDst); break;
    case 0xffffe008: combine16(m_s.dmaCount); break;
    case 0xffffe00c: {
        uint8_t v = uint8_t(d);
        if (v == 3 || v == 7) {
            uint32_t s = m_s.dmaSrc | (v == 3 ? 0 : 0x40000000);
            for (uint32_t i = 0; i < m_s.dmaCount; i++) wr8(m_s.dmaDst + i, rd8(s + i));
            m_s.dmaLeft = m_s.dmaCount ? m_s.dmaCount : 1;
        }
        break; }
    case 0xffffe010: if ((d & 0xff) == 2) irqClear(1u << IRQ_DMA); break;
    case 0xffffe200: case 0xffffe204: {
        combine32(m_s.pioMode[base == 0xffffe200 ? 0 : 1]);
        m_s.pioMaskOut = 0;
        for (int i = 0; i < 32; i++)
            if (((m_s.pioMode[i / 16] >> ((i % 16) * 2)) & 3) == 3) m_s.pioMaskOut |= 1u << i;
        pioUpdate();
        break; }
    case 0xffffe208: combine32(m_s.pioData); pioUpdate(); break;
    case 0xffffe400: combine16(m_s.gpu0Adr); break;
    case 0xffffe404: combine16(m_s.gpu0Count); break;
    case 0xffffe408: gpuUpdate(m_s.gpu0Count, m_s.gpu0Adr); break;
    case 0xffffe40c: combine16(m_s.gpu1Adr); break;
    case 0xffffe410: combine16(m_s.gpu1Count); break;
    case 0xffffe414: gpuUpdate(m_s.gpu1Count, m_s.gpu1Adr); break;
    case 0xffffe600: combine16(m_s.gpu0bAdr); break;
    case 0xffffe602: combine16(m_s.gpu0bCount); break;
    case 0xffffe604: combine16(m_s.gpu1bAdr); break;
    case 0xffffe606: combine16(m_s.gpu1bCount); break;
    case 0xffffe608: combine16(m_s.descSizeAdr); break;
    case 0xffffe60a: combine16(m_s.vmode); break;
    case 0xffffe60e: combine16(m_s.bgColor); break;
    case 0xffffe622: combine16(m_s.descDataAdr); break;
    case 0xfffffc04: m_s.intActive &= ~uint32_t(uint16_t(d)); updateIrqLine(); break;
    case 0xfffffc08: combine16(m_s.intNmi); break;
    case 0xfffffc0a: { uint16_t v = m_s.intEnabled; combine16(v); irqClear(~uint32_t(v)); m_s.intEnabled = v; break; }
    }
}

void Xavix2Core::irqRaise(int level)
{
    uint32_t line = 1u << level;
    if ((m_s.intEnabled | m_s.intNmi) & line) { m_s.intActive |= line; updateIrqLine(); }
}

void Xavix2Core::irqClear(uint32_t mask) { m_s.intActive &= ~mask; updateIrqLine(); }

// ---------------------------------------------------------------- GPU

static inline void plot(uint32_t& dst, uint32_t c)
{
    if (c & 0x80000000u) { dst = c; return; }
    uint32_t v = 0xff000000u;
    for (int sh = 0; sh < 24; sh += 8) v |= std::min<uint32_t>((dst >> sh & 255) + (c >> sh & 255), 255) << sh;
    dst = v;
}

void Xavix2Core::drawSprite(uint64_t cmd)
{
    uint32_t idx = (cmd >> 30) & 0x3f, idx2 = (cmd >> 58) & 0x3f;
    uint32_t descsize = rd32(m_s.descSizeAdr + 4 * idx);
    uint16_t descdata = rd16(m_s.descDataAdr + 2 * idx2);
    uint32_t sadr = (uint32_t(descdata) << 14) + ((cmd >> 43) & 0x7fe0);
    uint32_t x = cmd & 0x7ff, y = (cmd >> 11) & 0x3ff;
    if (m_cfg.full && (m_s.vmode & 4)) { x = 0x200 + (cmd & 0x3ff); y = 0x100 + ((cmd >> 10) & 0x1ff); }   // shorter coordinates and four window bits
    uint32_t sx = 1 + (descsize & 0xff), sy = 1 + ((descsize >> 8) & 0xff);
    // sizes in sixteenths: $10 is one to one
    const uint32_t scalex = (cmd >> 36) & 0x3f, scaley = (cmd >> 42) & 0x3f;
    const uint32_t bpp = 1 + ((descsize >> 24) & 7), mask = (1u << bpp) - 1, palette = ((descsize >> 27) & 0x1f) << bpp;
    const uint32_t words = 1 + (sx - 1) / (64 / bpp);   // every row starts on a new 8 bytes
    if (!scalex || !scaley) return;
    uint32_t row[256];
    const uint32_t outw = (sx * scalex + 15) / 16, outh = (sy * scaley + 15) / 16;
    uint32_t have = ~0u;
    for (uint32_t oy = 0; oy < outh && y + oy < uint32_t(SDH); oy++) {
        const uint32_t line = oy * 16 / scaley;
        if (line >= sy) break;
        if (line != have) {
            have = line;
            uint32_t a = sadr + line * words * 8, avail = 0;
            uint64_t v = 0;
            for (uint32_t xx = 0; xx < sx; xx++) {
                if (avail < bpp) { v = rd64(a); a += 8; avail = 64; }
                row[xx] = m_s.palette[(palette | (v & mask)) & 511];
                v >>= bpp;
                avail -= bpp;
            }
        }
        uint32_t* dst = &m_sd[size_t(y + oy) * SDW + x];
        for (uint32_t ox = 0; ox < outw && x + ox < uint32_t(SDW); ox++) {
            const uint32_t c = ox * 16 / scalex;
            if (c < sx && row[c]) plot(dst[ox], row[c]);
        }
    }
}

void Xavix2Core::gpuUpdate(uint16_t count, uint16_t adr)
{
    if (m_cfg.full) return;   // this only sorts the list; composePicture draws the ones on show
    std::vector<int> list(count);
    for (uint32_t i = 0; i < count; i++) list[i] = int((rd64(adr + 8 * i) & 0x1fe00000) | i);
    std::sort(list.begin(), list.end(), std::greater<int>());
    for (uint32_t i = 0; i < count; i++) drawSprite(rd64(adr + 8 * (list[i] & 0xffff)));
}

// Both display lists, from the back to the front. A polygon's 12-bit depth goes with a sprite's 8-bit one, sixteen steps to one;
// of two sprites at the same depth, one with bit 29 set lies behind (Naruto's scenery)
void Xavix2Core::composePicture()
{
    const uint32_t np = std::min<uint32_t>(m_s.gpu0bCount, 4096), ns = std::min<uint32_t>(m_s.gpu1bCount, 4096);
    std::vector<uint32_t> list;
    list.reserve(np + ns);
    for (uint32_t i = 0; i < ns; i++) list.push_back((m_s.vmode & 4 ? (rd32(m_s.gpu1bAdr + 8 * i) >> 19 & 0x7f) << 5 : (rd32(m_s.gpu1bAdr + 8 * i) >> 21 & 0xff) << 4 | (rd32(m_s.gpu1bAdr + 8 * i) >> 29 & 1)) << 16 | 0x8000 | i);
    for (uint32_t i = 0; i < np; i++) list.push_back((rd32(m_s.gpu0bAdr + 16 * i + 12) >> 15 & 0xfff) << 16 | i);
    std::sort(list.begin(), list.end(), [](uint32_t a, uint32_t b) { return (a >> 16) != (b >> 16) ? (a >> 16) > (b >> 16) : (a & 0xffff) > (b & 0xffff); });
#ifdef XAVIX_DEBUG
    if (const char* e = getenv("X2DL")) if (x2Frame == atoi(e)) {
        fprintf(stderr, "f%d polys %u at %04x sprites %u at %04x scale %02x org %03x %03x bg %04x\n", x2Frame, np, m_s.gpu0bAdr, ns, m_s.gpu1bAdr, m_s.hscale, m_s.orgX, m_s.orgY, m_s.bgColor);
        for (uint32_t v : list) if (v & 0x8000) { uint64_t c = rd64(m_s.gpu1bAdr + 8 * (v & 0x7fff)); uint32_t ds = rd32(m_s.descSizeAdr + 4 * ((c >> 30) & 0x3f));
            uint32_t sa = (uint32_t(rd16(m_s.descDataAdr + 2 * (c >> 58))) << 14) + ((c >> 43) & 0x7fe0);
            fprintf(stderr, "S z%03x %016llx x%x y%x desc %08x adr %x:", v >> 16, (unsigned long long)c, unsigned(c & 0x7ff), unsigned(c >> 11 & 0x3ff), ds, sa); for (int i = 0; i < 8; i++) fprintf(stderr, " %02x", rd8(sa + i)); fprintf(stderr, "\n"); }
          else { fprintf(stderr, "P z%03x", v >> 16); for (int k = 0; k < 4; k++) fprintf(stderr, " %08x", rd32(m_s.gpu0bAdr + 16 * (v & 0x7fff) + 4 * k)); fprintf(stderr, "\n"); }
        for (int i = 0; i < 512; i++) fprintf(stderr, "%s%04x", i % 16 ? " " : "\n", m_s.vram[i * 4] | m_s.vram[i * 4 + 1] << 8); fprintf(stderr, "\n");
    }
#endif
    for (uint32_t e : list) {
        if (e & 0x8000) { drawSprite(rd64(m_s.gpu1bAdr + 8 * (e & 0x7fff))); continue; }
        uint32_t w[4];
        for (int k = 0; k < 4; k++) w[k] = rd32(m_s.gpu0bAdr + 16 * (e & 0x7fff) + 4 * k);
        drawPolygon(w);
    }
}

// A triangle of the display list (the Doraemon games' own code writes some, which gives the layout): corner A is the texture's
// origin, B is along its rows and C down its columns; for the perspective it carries depth A / depth B and depth A / depth C
void Xavix2Core::drawPolygon(const uint32_t* w)
{
    const float x[3] = { float(w[0] >> 11 & 0x7ff), float(w[1] & 0x7ff), float(w[1] >> 21) };
    const float y[3] = { float(w[0] >> 1 & 0x3ff), float(w[0] >> 22), float(w[1] >> 11 & 0x3ff) };
    const float area = (x[1] - x[0]) * (y[2] - y[0]) - (x[2] - x[0]) * (y[1] - y[0]);
    if (area == 0) return;
    const bool smooth = w[0] & 1;
    uint32_t col[3] = { w[2] & 0x7fff, w[2] >> 16 & 0x7fff, w[3] & 0x7fff };
    uint32_t tadr = 0, bpp = 1, palette = 0; int tw = 1, th = 1, light = 31; float rb = 1, rc = 1;
    if (!smooth) {
        const uint32_t desc = rd32(m_s.descSizeAdr + 4 * (w[3] & 0x3f)), t = w[2] >> 16;
        tadr = (uint32_t(rd16(m_s.descDataAdr + 2 * (t >> 10))) << 14) + ((t & 0x3ff) << 5);
        tw = 1 + int(desc & 0xff); th = 1 + int(desc >> 8 & 0xff); bpp = 1 + (desc >> 24 & 7); palette = (desc >> 27) << bpp;
        light = int(w[2] >> 10 & 31);
#ifdef XAVIX_DEBUG
        if (getenv("X2TX")) { static std::set<uint64_t> u; if (u.insert(uint64_t(tadr) << 32 | desc).second) fprintf(stderr, "tex %x %08x f%d\n", tadr, desc, x2Frame); }
#endif
        rb = float(w[2] & 0xff) / 64.0f; rc = float(w[3] >> 7 & 0xff) / 64.0f;
        if (rb == 0) rb = 1 / 128.0f;
        if (rc == 0) rc = 1 / 128.0f;
    }
    const int y0 = std::max(m_clip[1], int(std::ceil(std::min({ y[0], y[1], y[2] }) - 0.5f))), y1 = std::min(m_clip[3], int(std::ceil(std::max({ y[0], y[1], y[2] }) - 0.5f)));
    for (int py = y0; py < y1; py++) {
        const float cy = float(py) + 0.5f;
        float xl = 1e9f, xr = -1e9f;
        for (int e = 0; e < 3; e++) {
            const int f = (e + 1) % 3;
            if ((y[e] <= cy) == (y[f] <= cy)) continue;
            const float cx = x[e] + (cy - y[e]) * (x[f] - x[e]) / (y[f] - y[e]);
            xl = std::min(xl, cx); xr = std::max(xr, cx);
        }
        const int x0 = std::max(m_clip[0], int(std::ceil(xl - 0.5f))), x1 = std::min(m_clip[2], int(std::ceil(xr - 0.5f)));
        uint32_t* dst = &m_sd[size_t(py) * SDW];
        for (int px = x0; px < x1; px++) {
            const float dx = float(px) + 0.5f - x[0], dy = cy - y[0];
            float b = (dx * (y[2] - y[0]) - dy * (x[2] - x[0])) / area, c = (dy * (x[1] - x[0]) - dx * (y[1] - y[0])) / area;
            uint32_t r, g, bl, top = 0xff000000u;
            if (smooth) {
                const float a = 1 - b - c;
                auto mix = [&](int sh) { return uint32_t(std::clamp((a * float(col[0] >> sh & 31) + b * float(col[1] >> sh & 31) + c * float(col[2] >> sh & 31)) * 8.226f, 0.0f, 255.0f)); };
                r = mix(0); g = mix(5); bl = mix(10);
            } else {
                b *= rb; c *= rc;
                const float q = 1.0f - (b / rb + c / rc) + b + c;
                if (q > 0) { b /= q; c /= q; }
                uint32_t p = texel(tadr, bpp, tw, th, b, c);
                const uint32_t color = m_s.palette[(palette | p) & 511];
                if (!color) continue;
                top = color & 0xff000000u;
                r = (color >> 16 & 255) * uint32_t(light) / 31; g = (color >> 8 & 255) * uint32_t(light) / 31; bl = (color & 255) * uint32_t(light) / 31;
            }
            plot(dst[px], top | r << 16 | g << 8 | bl);
        }
    }
}

// The triangular textures (worked out from the pictures in the ROMs)
uint32_t Xavix2Core::texel(uint32_t adr, uint32_t bpp, int tw, int th, float b, float c)
{
    int u = std::clamp(int(b * float(tw)), 0, tw - 1), v = std::clamp(int(c * float(th)), 0, th - 1);
    // stored in squares of eight bytes, eight pixels wide; the lower half of the triangle is turned round into the empty corner
    // of the upper half, so the whole of it fills a rectangle half as high
    const int wide = (tw + 2 + 7) & ~7, high = th + 2;
    if (v >= high / 2) { u = wide - 1 - u; v = high - 1 - v; }
    const int bw = bpp >= 3 ? 4 : 8, bh = std::max(1, int(64 / (uint32_t(bw) * bpp)));
    const uint32_t square = uint32_t((v / bh) * (wide / bw) + u / bw), bit = uint32_t((v % bh) * bw + u % bw) * bpp;
    const uint32_t a = adr + square * 8 + (bit >> 3);
    return (uint32_t(rd8(a)) | uint32_t(rd8(a + 1)) << 8) >> (bit & 7) & ((1u << bpp) - 1);
}

// ---------------------------------------------------------------- geometry unit
//
// Worked out from the games' library (MAME leaves it out). Vertices and normals are packed 10.10.10.2 (x at the top); a matrix has
// three rows of four, 16.16, or 8.8 for the turning part when it is applied. Commands at $E858:
//   $0C vertices * matrix, projected: 8 bytes each (depth 16.16, y * 2, x * 2)   $0E / $0F normals to brightness, into polygons / a table
//   $0B colours of smooth polygons by that table   $0D / $4D corner numbers to a display list ($4D drops those facing away)
//   $10 matrix * matrix   $11 square root

static inline int32_t packed(uint32_t v, int sh) { return int32_t(v << (22 - sh)) >> 22; }

void Xavix2Core::geometry(uint8_t cmd)
{
    const uint32_t n = uint32_t(m_s.gCount) + 1;
    const int32_t* m = m_s.mtx;
    const int64_t unit = m_cfg.bar == 1 ? 32 : 4;   // how large one step of a packed point is: the first Sasuke game uses a larger one
    const float mx = float(midX() ? midX() : 0x800), my = float(midY() ? midY() : 0x400);
    auto brightness = [&](uint32_t nrm) -> int {
        if (!(m_s.gMode & 0x10)) return 31;
        const float x = float(packed(nrm, 22)), y = float(packed(nrm, 12)), z = float(packed(nrm, 2));
        float d = 0;
        for (int i = 0; i < 3; i++) d += (x * float(m[i * 3]) + y * float(m[i * 3 + 1]) + z * float(m[i * 3 + 2])) * float(m_s.light[i]);
        float len = 0;   // the matrix may carry a scale
        for (int i = 0; i < 3; i++) { const float v = x * float(m[i * 3]) + y * float(m[i * 3 + 1]) + z * float(m[i * 3 + 2]); len += v * v; }
        d = len > 0 ? d / (std::sqrt(len) * 32768.0f) : 0;
        return std::clamp(int(float(m_s.ambient) + (31.0f - float(m_s.ambient)) * std::max(0.0f, d) + 0.5f), 0, 31);
    };
#ifdef XAVIX_DEBUG
    if (getenv("X2G") && x2Frame == atoi(getenv("X2G"))) { fprintf(stderr, "geo %02x mode %02x %02x n%u src %x dst %x out %x:", cmd, m_s.gMode, m_s.ambient, n, m_s.gSrc, m_s.gDst, m_s.gOut); for (int i = 0; i < 12; i++) fprintf(stderr, " %.3f", double(m[i]) / ((i & 3) == 3 || (cmd & 0x3f) == 0x10 ? 65536 : 256)); 
      if ((cmd & 0x3f) == 0x0c || cmd == 1) for (uint32_t i = 0; i < std::min(n, 3u); i++) { uint32_t v = rd32(m_s.gSrc + 4 * i); fprintf(stderr, " (%d %d %d)", packed(v, 22), packed(v, 12), packed(v, 2)); }
      if ((cmd & 0x3f) == 0x10) for (int i = 0; i < 12; i++) fprintf(stderr, " a%.3f", int32_t(rd32(m_s.gSrc + 4 * i)) / 65536.0); fprintf(stderr, "\n"); }
#endif
    switch (cmd & 0x3f) {
    case 0x0c:
        for (uint32_t i = 0; i < n; i++) {
            const uint32_t v = rd32(m_s.gSrc + 4 * i);
            const int64_t p[3] = { packed(v, 22), packed(v, 12), packed(v, 2) };
            int64_t t[3];
            for (int k = 0; k < 3; k++) t[k] = ((p[0] * m[k * 4] + p[1] * m[k * 4 + 1] + p[2] * m[k * 4 + 2]) * unit >> 3) + m[k * 4 + 3];
            const uint32_t out = m_s.gDst + 8 * i;
            const float z = float(t[2]);
            float sx = 0, sy = 0;
            if (z > 0) { sx = float(t[0]) / z * float(m_s.focal); sy = float(t[1]) / z * float(m_s.focal); }
            wr32(out, uint32_t(int32_t(t[2])));
            wr16(out + 4, uint16_t(int(std::clamp(sy * 2 + my, -30000.0f, 30000.0f))));
            wr16(out + 6, uint16_t(int(std::clamp(sx * 2 + mx, -30000.0f, 30000.0f))));
        }
        break;
    case 0x01:                  // points as 0x0c moves them, but not projected: z, y, x
        for (uint32_t i = 0; i < n; i++) {
            const uint32_t v = rd32(m_s.gSrc + 4 * i);
            const int64_t p[3] = { packed(v, 22), packed(v, 12), packed(v, 2) };
            for (int k = 0; k < 3; k++)
                wr32(m_s.gDst + 12 * i + 8 - 4 * k, uint32_t(int32_t(((p[0] * m[k * 4] + p[1] * m[k * 4 + 1] + p[2] * m[k * 4 + 2]) * unit >> 3) + m[k * 4 + 3])));
        }
        break;
    case 0x02:                  // only projected, z, y, x in and as 0x0c out, but counted from the middle of the picture
        for (uint32_t i = 0; i < n; i++) {
            int32_t t[3];
            for (int k = 0; k < 3; k++) t[k] = int32_t(rd32(m_s.gSrc + 12 * i + 8 - 4 * k));
            const float z = float(t[2]), f = z > 0 ? float(m_s.focal) / z : 0;
            const uint32_t out = m_s.gDst + 8 * i;
            wr32(out, uint32_t(t[2]));
#ifdef XAVIX_DEBUG
            if (getenv("X2G") && x2Frame == atoi(getenv("X2G"))) fprintf(stderr, "proj %.3f %.3f %.3f focal %x\n", t[0] / 65536.0, t[1] / 65536.0, t[2] / 65536.0, m_s.focal);
#endif
            wr16(out + 4, uint16_t(int(std::clamp(float(t[1]) * f * 2, -30000.0f, 30000.0f))));
            wr16(out + 6, uint16_t(int(std::clamp(float(t[0]) * f * 2, -30000.0f, 30000.0f))));
        }
        break;
    case 0x03:                  // what 0x02 leaves, moved to where the middle of the picture is
        for (uint32_t i = 0; i < n; i++) {
            const uint32_t in = m_s.gSrc + 8 * i, out = m_s.gDst + 8 * i;
            const uint32_t z = rd32(in); const int y = int16_t(rd16(in + 4)), x = int16_t(rd16(in + 6));
            wr32(out, z);
            wr16(out + 4, uint16_t(std::clamp(int(my) + y, -30000, 30000)));
            wr16(out + 6, uint16_t(std::clamp(int(mx) + x, -30000, 30000)));
        }
        break;
    case 0x07:                  // directions turned by the matrix, as the light registers want them: z, y, x
        for (uint32_t i = 0; i < n; i++) {
            const uint32_t v = rd32(m_s.gSrc + 4 * i);
            const int64_t p[3] = { packed(v, 22), packed(v, 12), packed(v, 2) };
            for (int k = 0; k < 3; k++)
                wr16(m_s.gDst + 6 * i + 4 - 2 * k, uint16_t(std::clamp<int64_t>((p[0] * m[k * 4] + p[1] * m[k * 4 + 1] + p[2] * m[k * 4 + 2]) >> 2, -32767, 32767)));
        }
        break;
    case 0x0f:
        for (uint32_t i = 0; i < n; i++) wr8(m_s.gDst + i, uint8_t(brightness(rd32(m_s.gSrc + 4 * i))));
        break;
    case 0x0e:
        for (uint32_t i = 0; i < n; i++) {
            const uint32_t a = m_s.gOut + 16 * i + 8;
            wr16(a, uint16_t((rd16(a) & 0x83ff) | brightness(rd32(m_s.gSrc + 4 * i)) << 10));
        }
        break;
    case 0x0b:
        for (uint32_t i = 0; i < n; i++)
            for (int k = 0; k < 3; k++) {
                const uint32_t a = m_s.gOut + 16 * i;
                const uint32_t l = rd8(m_s.gSrc + (rd16(a + 2 + 2 * k) & 0x7fff));
                const uint32_t c = rd16(a + 8 + 2 * k);
                wr16(a + 8 + 2 * k, uint16_t((c & 0x8000) | (c & 31) * l / 31 | ((c >> 5 & 31) * l / 31) << 5 | ((c >> 10 & 31) * l / 31) << 10));
            }
        break;
    case 0x0d: {
        uint32_t done = 0;
        for (uint32_t i = 0; i < n; i++) {
            const uint32_t a = m_s.gOut + 16 * i;
            int32_t z[3]; int x[3], y[3];
            for (int k = 0; k < 3; k++) {
                const uint32_t v = m_s.gSrc + 8 * (rd16(a + 2 + 2 * k) & 0x7fff);
                z[k] = int32_t(rd32(v)); y[k] = int16_t(rd16(v + 4)) >> 1; x[k] = int16_t(rd16(v + 6)) >> 1;
            }
            const int32_t zn = std::max<int32_t>(int32_t(m_s.zNear) << 8, 0x1000);
#ifdef XAVIX_DEBUG
            if (getenv("X2G") && x2Frame == atoi(getenv("X2G"))) fprintf(stderr, "tri cmd %02x %d,%d z%x  %d,%d z%x  %d,%d z%x near %x far %x focal %x src %x\n", cmd, x[0], y[0], z[0], x[1], y[1], z[1], x[2], y[2], z[2], m_s.zNear, m_s.zFar, m_s.focal, m_s.gSrc);
#endif
            if (z[0] < zn || z[1] < zn || z[2] < zn) continue;
            if (int64_t(z[0]) > int64_t(m_s.zFar) << 16) continue;
            if (std::min({ x[0], x[1], x[2] }) < 0 || std::max({ x[0], x[1], x[2] }) > 0x7ff || std::min({ y[0], y[1], y[2] }) < 0 || std::max({ y[0], y[1], y[2] }) > 0x3ff) continue;
            const int area = (x[1] - x[0]) * (y[2] - y[0]) - (x[2] - x[0]) * (y[1] - y[0]);
            if ((cmd & 0x40) && area < (m_cfg.bar == 1 ? -1 : 0)) continue;   // the first Sasuke game sends one-dot triangles that way round to place their sprites
            uint32_t w0 = rd32(a), w2 = rd32(a + 8), w3 = rd32(a + 12);
            // depth: a small floating number, four bits of size and eight of the value, as the games work it out for their sprites
            uint32_t d = uint32_t((int64_t(z[0]) + z[1] + z[2]) / 3) >> (m_cfg.bar == 2 ? 7 : 3);   // Muscle Stadium fades the far part of its course by it, from $200 to $350
            int top = 31; while (top > 8 && !(d >> top)) top--;
            int depth = std::clamp((top - 8) << 8 | int(d >> (top - 8) & 0xff), 0, 0xfff) + (int32_t(w3 << 5) >> 20);
#ifdef XAVIX_DEBUG
            if (getenv("X2G") && x2Frame == atoi(getenv("X2G"))) fprintf(stderr, "dep %x w0 %08x w2 %08x w3 %08x\n", unsigned(depth), w0, w2, w3);
#endif
            if (!(w0 & 1)) {
                const uint32_t rb = uint32_t(std::clamp<int64_t>(int64_t(z[0]) * 64 / z[1], 1, 255)), rc = uint32_t(std::clamp<int64_t>(int64_t(z[0]) * 64 / z[2], 1, 255));
                w2 = (w2 & ~0xffu) | rb;
                w3 = (w3 & ~0x7f80u) | rc << 7;
            }
            w3 = (w3 & ~(0xfffu << 15)) | uint32_t(std::clamp(depth, 0, 0xfff)) << 15;
            const uint32_t o = m_s.gOut + 16 * done++;
            wr32(o, (w0 & 1) | uint32_t(y[0]) << 1 | uint32_t(x[0]) << 11 | uint32_t(y[1]) << 22);
            wr32(o + 4, uint32_t(x[1]) | uint32_t(y[2]) << 11 | uint32_t(x[2]) << 21);
            wr32(o + 8, w2); wr32(o + 12, w3);
        }
        m_s.gDone = uint16_t(done);
        break; }
    case 0x10: {
        int64_t a[12];
        for (int i = 0; i < 12; i++) a[i] = int32_t(rd32(m_s.gSrc + 4 * i));
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 4; j++) {
                int64_t v = a[i * 4] * m[j] + a[i * 4 + 1] * m[4 + j] + a[i * 4 + 2] * m[8 + j];
                wr32(m_s.gDst + 4 * (i * 4 + j), uint32_t(int32_t(v >> 16) + (j == 3 ? int32_t(a[i * 4 + 3]) : 0)));
            }
        break; }
    case 0x11: m_s.mtx[1] = int32_t(std::sqrt(double(uint32_t(m_s.mtx[0])))); break;
#ifdef XAVIX_DEBUG
    default: { static std::set<int> u; if (u.insert(cmd).second) fprintf(stderr, "geometry command %02x pc %08x\n", cmd, m_s.pc); break; }
#endif
    }
}

// ---------------------------------------------------------------- PIO / EEPROM

// The unit's camera finds the two reflective stickers on the gloves itself and
// sends their positions: 43 bits (header 101, then x, y and size of each spot in
// 6 bits, then footer 101), coded with a variable-length bit code that the game
// unpacks through a 16-entry table (sign = output bit, size = input bits used).
static const int8_t kNaruCode[16] = { 2, -1, -2, -2, 2, 2, 1, -3, 3, -1, -2, -2, 2, -1, 1, -2 };

void Xavix2Core::buildPacket()
{
    uint64_t v = 5;
    for (int g = 0; g < 2; g++) {
        int x = std::clamp(int((m_ax[g] + 1.0f) * 31.5f), 0, 63);
        int y = std::clamp(int((1.0f - m_ay[g]) * 31.5f), 0, 63);   // the unit counts y upwards
        int size = 10 + int(m_reach[g] * 40.0f);                      // the game ignores sizes of 56 and up
#ifdef XAVIX_DEBUG
        if (getenv("X2HIDE") && (m_inputs >> (9 + g) & 1)) size = 0;   // experiment: hand turned away
#endif
        v |= uint64_t(x) << (3 + g * 18) | uint64_t(y) << (9 + g * 18) | uint64_t(size) << (15 + g * 18);
    }
    v |= uint64_t(5) << 39;
#ifdef XAVIX_DEBUG
    if (const char* e = getenv("X2FUZZ")) {   // random walk of both spots, a new step every N packets
        static uint32_t seed = 12345, n = 0; static int f[6] = { 20, 30, 12, 44, 30, 12 };
        if (n++ % uint32_t(atoi(e)) == 0) for (int i = 0; i < 6; i++) { seed = seed * 1103515245u + 12345u; int r = (seed >> 16) % 100;
            if (i % 3 == 2) f[i] = r < 15 ? 0 : 4 + r % 50; else f[i] = std::clamp(f[i] + (r % 21) - 10, 0, 63); }
        v = 5 | uint64_t(5) << 39; for (int i = 0; i < 6; i++) v |= uint64_t(f[i] & 63) << (3 + 6 * i);
    }
    if (const char* e = getenv("X2FIELDS")) { unsigned f[6]; if (sscanf(e, "%u,%u,%u,%u,%u,%u", &f[0], &f[1], &f[2], &f[3], &f[4], &f[5]) == 6) { v = 5 | uint64_t(5) << 39; for (int i = 0; i < 6; i++) v |= uint64_t(f[i] & 63) << (3 + 6 * i); } }
#endif
    // encode: pick for each output bit a 4-bit window whose table entry gives that bit,
    // looking ahead (by a backwards pass) so the bits it leaves behind can still work
    const int N = 43;
    bool ok[N + 1][4][8];
    for (int k = 0; k < 4; k++) for (int p = 0; p < 8; p++) ok[N][k][p] = true;
    auto fits = [&](int n, int k, int pref, int bit) { return (n & ((1 << k) - 1)) == pref && ((kNaruCode[n] < 0) == bool(bit)); };
    for (int i = N - 1; i >= 0; i--)
        for (int k = 0; k < 4; k++)
            for (int p = 0; p < (1 << k); p++) {
                ok[i][k][p] = false;
                for (int n = 0; n < 16 && !ok[i][k][p]; n++)
                    if (fits(n, k, p, int(v >> i & 1))) { int l = std::abs(kNaruCode[n]); if (ok[i + 1][4 - l][n >> l]) ok[i][k][p] = true; }
            }
    std::memset(m_pkt, 0, sizeof(m_pkt));
    int out = 0, k = 0, pref = 0;
    for (int i = 0; i < N; i++)
        for (int n = 0; n < 16; n++) {
            if (!fits(n, k, pref, int(v >> i & 1))) continue;
            int l = std::abs(kNaruCode[n]);
            if (!ok[i + 1][4 - l][n >> l]) continue;
            for (int j = k; j < 4; j++, out++) if (out < 128 && (n >> j & 1)) m_pkt[out >> 3] |= uint8_t(1 << (out & 7));
            k = 4 - l; pref = n >> l;
            break;
        }
}

void Xavix2Core::setInputs(uint32_t pressed)
{
    if (m_cfg.book) { m_pad = std::min(int(pressed >> 24 & 0x7f) - 1, 65); pressed &= 0xffffff; }
    if (m_cfg.propeller || m_cfg.bar) { m_tilt = int(pressed >> 24 & (m_cfg.bar ? 31 : 15)); pressed &= 0xffffff; }
    m_inputs = pressed;
}

uint32_t Xavix2Core::pioRead()
{
    uint32_t in = m_inputs;
    if (m_cfg.i2cSize) {
        in &= ~((1u << m_cfg.sdaBit) | (1u << m_cfg.sclBit));
        in |= uint32_t(m_s.est == 0 ? m_s.sdaw : m_s.sdar) << m_cfg.sdaBit;
    }
    uint32_t v = (in & ~m_s.pioMaskOut) | (m_s.pioData & m_s.pioMaskOut);
    // the book: touching a square of its page joins two of lines 0-12, and the game drives one line at a time
    if (m_cfg.book && m_pad >= 0) {
        int hi = 1, n = m_pad;
        while (n >= hi) n -= hi++;
        if ((m_s.pioMaskOut >> hi & 1) && (m_s.pioData >> hi & 1)) v |= 1u << n;
        if ((m_s.pioMaskOut >> n & 1) && (m_s.pioData >> n & 1)) v |= 1u << hi;
    }
    return v;
}

void Xavix2Core::pioUpdate()
{
    if (!m_cfg.i2cSize) return;
    i2cSda((m_s.pioMaskOut >> m_cfg.sdaBit & 1) ? (m_s.pioData >> m_cfg.sdaBit & 1) : 1);
    i2cScl((m_s.pioMaskOut >> m_cfg.sclBit & 1) ? (m_s.pioData >> m_cfg.sclBit & 1) : 0);
}

enum { E_IDLE, E_DEVSEL, E_ADDRHIGH, E_ADDRLOW, E_DATAIN, E_READSELACK, E_DATAOUT, E_RESET };

void Xavix2Core::i2cSda(int st)
{
    st &= 1;
    if (m_s.sdaw == st) return;
    m_s.sdaw = uint8_t(st);
    if (m_s.scl && m_s.sdar) {
        if (m_s.sdaw) {
            if (m_s.pageWritten > 0) {
                int mask = m_cfg.i2cSize - 1, base = m_s.byteaddr & mask, root = base & ~(m_cfg.i2cPage - 1);
                for (int i = 0; i < m_s.pageWritten; i++)
                    m_s.eep[(root | ((base + i) & (m_cfg.i2cPage - 1))) & mask] = m_s.page[i];
                m_s.pageWritten = 0;
            }
            m_s.est = E_IDLE;
        } else { m_s.est = E_DEVSEL; m_s.bits = 0; }
    }
}

void Xavix2Core::i2cScl(int st)
{
    st &= 1;
    if (m_s.scl == st) return;
    m_s.scl = uint8_t(st);
    int mask = m_cfg.i2cSize - 1;
    switch (m_s.est) {
    case E_DEVSEL: case E_ADDRHIGH: case E_ADDRLOW: case E_DATAIN:
        if (m_s.bits < 8) {
            if (m_s.scl) { m_s.shift = uint8_t((m_s.shift << 1) | m_s.sdaw); m_s.bits++; }
        } else if (m_s.scl) {
            m_s.bits++;
        } else if (m_s.bits == 8) {
            switch (m_s.est) {
            case E_DEVSEL: {
                m_s.devsel = m_s.shift;
                int amask = 0xfe & ~(mask >> 7);
                if (m_s.devsel == 0) m_s.est = E_RESET;
                else if ((m_s.devsel & amask) != (0xa0 & amask)) m_s.est = E_IDLE;
                else if (!(m_s.devsel & 1)) m_s.est = E_ADDRLOW;
                else m_s.est = E_READSELACK;
                break; }
            case E_ADDRLOW:
                m_s.byteaddr = m_s.shift | (((m_s.devsel & 0xfe) << 7) & mask);
                m_s.pageOffset = 0; m_s.pageWritten = 0;
                m_s.est = E_DATAIN;
                break;
            case E_DATAIN:
                m_s.page[m_s.pageOffset] = m_s.shift;
                if (++m_s.pageOffset == m_cfg.i2cPage) m_s.pageOffset = 0;
                if (++m_s.pageWritten > m_cfg.i2cPage) m_s.pageWritten = m_cfg.i2cPage;
                break;
            }
            if (m_s.est != E_IDLE) m_s.sdar = 0;
        } else { m_s.bits = 0; m_s.sdar = 1; }
        break;
    case E_READSELACK: m_s.bits = 0; m_s.est = E_DATAOUT; break;
    case E_DATAOUT:
        if (m_s.bits < 8) {
            if (m_s.scl) m_s.bits++;
            else {
                if (m_s.bits == 0) { m_s.shift = m_s.eep[m_s.byteaddr & mask]; m_s.byteaddr++; }
                m_s.sdar = (m_s.shift >> 7) & 1;
                m_s.shift = uint8_t(m_s.shift << 1);
            }
        } else {
            if (m_s.scl) { if (m_s.sdaw) m_s.est = E_IDLE; m_s.bits = 0; }
            else m_s.sdar = 1;
        }
        break;
    case E_RESET:
        if (m_s.scl) { if (m_s.bits > 8) { m_s.est = E_IDLE; m_s.sdar = 1; } m_s.bits++; }
        break;
    }
}

// ---------------------------------------------------------------- CPU

uint32_t Xavix2Core::doAdd(uint32_t v1, uint32_t v2)
{
    uint32_t r = v1 + v2, f = 0;
    if (!r) f |= F_Z;
    if (r & 0x80000000) f |= F_N;
    if (((v1 & v2) | ((~r) & (v1 | v2))) & 0x80000000) f |= F_C;
    if (((v1 ^ r) & (v2 ^ r)) & 0x80000000) f |= F_V;
    m_s.hr[4] = (m_s.hr[4] & ~F_MASK) | f;
    return r;
}

uint32_t Xavix2Core::doSub(uint32_t v1, uint32_t v2)
{
    uint32_t r = v1 - v2, f = 0;
    if (!r) f |= F_Z;
    if (r & 0x80000000) f |= F_N;
    if (((v2 & r) | ((~v1) & (v2 | r))) & 0x80000000) f |= F_C;
    if (((v1 ^ v2) & (v1 ^ r)) & 0x80000000) f |= F_V;
    m_s.hr[4] = (m_s.hr[4] & ~F_MASK) | f;
    return r;
}

uint32_t Xavix2Core::doAdc(uint32_t v1, uint32_t v2)
{
    const uint64_t t = uint64_t(v1) + v2 + (m_s.hr[4] & F_C ? 1 : 0);
    const uint32_t r = uint32_t(t);
    m_s.hr[4] = (m_s.hr[4] & ~F_MASK) | (r ? 0 : F_Z) | (r & 0x80000000 ? F_N : 0) | (t >> 32 ? F_C : 0) | (((v1 ^ r) & (v2 ^ r)) & 0x80000000 ? F_V : 0);
    return r;
}

uint32_t Xavix2Core::doSbc(uint32_t v1, uint32_t v2)
{
    const uint64_t t = uint64_t(v1) - v2 - (m_s.hr[4] & F_C ? 1 : 0);
    const uint32_t r = uint32_t(t);
    m_s.hr[4] = (m_s.hr[4] & ~F_MASK) | (r ? 0 : F_Z) | (r & 0x80000000 ? F_N : 0) | (t >> 32 ? F_C : 0) | (((v1 ^ v2) & (v1 ^ r)) & 0x80000000 ? F_V : 0);
    return r;
}

uint32_t Xavix2Core::snz(uint32_t r)
{
    uint32_t f = 0;
    if (!r) f |= F_Z;
    if (r & 0x80000000) f |= F_N;
    m_s.hr[4] = (m_s.hr[4] & ~F_MASK) | f;
    return r;
}

uint32_t Xavix2Core::doLsl(uint32_t v1, uint32_t s)
{
    uint32_t& h = m_s.hr[4];
    if (!s) { h = (h & ~F_MASK) | (v1 ? (v1 & 0x80000000 ? F_N : 0) : F_Z); return v1; }
    if (s < 32) {
        uint32_t r = v1 << s, f = r ? (r & 0x80000000 ? F_N : 0) : F_Z;
        if (v1 & (1u << (32 - s))) f |= F_C;
        h = (h & ~F_MASK) | f; return r;
    }
    if (s == 32) { h = (h & ~F_MASK) | (v1 & 1 ? F_C | F_Z : F_Z); return 0; }
    h = (h & ~F_MASK) | F_Z; return 0;
}

uint32_t Xavix2Core::doLsr(uint32_t v1, uint32_t s)
{
    uint32_t& h = m_s.hr[4];
    if (!s) { h = (h & ~F_MASK) | (v1 ? (v1 & 0x80000000 ? F_N : 0) : F_Z); return v1; }
    if (s < 32) {
        uint32_t r = v1 >> s, f = r ? 0 : F_Z;
        if (v1 & (1u << (s - 1))) f |= F_C;
        h = (h & ~F_MASK) | f; return r;
    }
    if (s == 32) { h = (h & ~F_MASK) | (v1 & 0x80000000 ? F_C | F_Z : F_Z); return 0; }
    h = (h & ~F_MASK) | F_Z; return 0;
}

uint32_t Xavix2Core::doAsr(uint32_t v1, uint32_t s)
{
    uint32_t& h = m_s.hr[4];
    if (!s) { h = (h & ~F_MASK) | (v1 ? (v1 & 0x80000000 ? F_N : 0) : F_Z); return v1; }
    if (s < 32) {
        uint32_t r = uint32_t(int32_t(v1) >> s), f = r ? (r & 0x80000000 ? F_N : 0) : F_Z;
        if (v1 & (1u << (s - 1))) f |= F_C;
        h = (h & ~F_MASK) | f; return r;
    }
    if (v1 & 0x80000000) { h = (h & ~F_MASK) | F_C; return 0xffffffff; }
    h = (h & ~F_MASK) | F_Z; return 0;
}

uint32_t Xavix2Core::checkInterrupt(uint32_t cpc)
{
    if (m_s.intLine && ((m_s.hr[4] & F_I) || m_s.wait)) {
        m_s.ilr1 = m_s.wait ? cpc + 1 : cpc;
        m_s.wait = 0;
        m_s.eiCount = 0;
        m_s.if1 = uint8_t(m_s.hr[4]);
        m_s.hr[4] &= ~F_I;
        return 0x40000010;
    }
    return cpc;
}

void Xavix2Core::execute(int64_t cycles)
{
    m_icount += cycles;
    uint32_t* r = m_s.r;
    uint32_t* hr = m_s.hr;
    if (m_s.wait) {
        // halted until an interrupt
        uint32_t npc = checkInterrupt(m_s.pc);
        if (m_s.wait) { m_icount = 0; return; }
        m_s.pc = npc;
    }
    if (!m_s.eiCount) m_s.pc = checkInterrupt(m_s.pc);
    while (m_icount > 0) {
        if (m_s.eiCount) {
            if (!--m_s.eiCount) m_s.pc = checkInterrupt(m_s.pc);
        } else if (m_s.intLine && (hr[4] & F_I)) {
            m_s.pc = checkInterrupt(m_s.pc);
        }
        uint32_t pc = m_s.pc;
#ifdef XAVIX_DEBUG
        if (x2Pch) x2Pch[(pc & 0xffffff) >> 4]++;
        if ((pc > 0x5c0 && pc < 0x40000000) || (pc >> 24) == 0x40 && pc > 0x40001000) x2Tr[x2Ti++ & 4095] = pc;
        { static int bp = getenv("X2BP") ? int(strtoul(getenv("X2BP"), 0, 16)) : 0, bf = getenv("X2BF") ? atoi(getenv("X2BF")) : 0; if (bp && (pc & 0xffffff) == uint32_t(bp) && x2Frame >= bf) fprintf(stderr, "bp f%d %06x r %x %x %x %x %x %x sp %x lr %x\n", x2Frame, pc, m_s.r[0], m_s.r[1], m_s.r[2], m_s.r[3], m_s.r[4], m_s.r[5], m_s.r[6], m_s.r[7]); }
        { static int wa = -2; static uint8_t last; if (wa == -2) { const char* e = getenv("X2CHG"); wa = e ? int(strtoul(e, 0, 16)) : -1; if (wa >= 0) last = m_s.ram[wa]; }
          if (wa >= 0 && m_s.ram[wa] != last) { fprintf(stderr, "chg %04x %02x->%02x before pc %08x prev %08x f%d\n", wa, last, m_s.ram[wa], pc, m_prevPc, x2Frame); last = m_s.ram[wa]; } m_prevPc = pc; }
        { // X2IRQTR=n: print the PCs of the first n instructions after each of the first interrupts
            static int n = -1, left = 0, shown = 0;
            if (n < 0) n = getenv("X2IRQTR") ? atoi(getenv("X2IRQTR")) : 0;
            if (n && pc == 0x40000010 && shown < 3) { left = n; shown++; fprintf(stderr, "\nirq f%d act=%04x:", x2Frame, m_s.intActive); }
            if (left > 0) { left--; fprintf(stderr, " %x", pc); }
        }
        { // X2TRAP: when execution leaves ROM / RAM, print the last PCs before it
            static int on = -1; static uint32_t ring[256]; static unsigned ri;
            if (on < 0) on = getenv("X2TRAP") ? 1 : 0;
            if (on == 1) {
                ring[ri++ & 255] = pc;
                bool ok = (pc < 0x00800000 || (pc >= 0x40000000 && pc < 0x40800000)) && !(pc >= 0x10000 && pc < 0x10000 + 0x10 && 0);
                if (!ok) {
                    on = 2;
                    fprintf(stderr, "trap: pc %08x frame %d\n", pc, x2Frame);
                    for (unsigned k = ri - 64; k != ri; k++) fprintf(stderr, " %08x", ring[k & 255]);
                    fprintf(stderr, "\n r:"); for (int k = 0; k < 8; k++) fprintf(stderr, " %08x", r[k]); fprintf(stderr, "\n");
                }
            }
        }
        { static int brk = -2; if (brk == -2) { const char* e = getenv("X2BRK"); brk = e ? int(strtoul(e, 0, 16)) : -1; }
          if (brk >= 0 && (pc & 0xffffff) == uint32_t(brk)) { static std::set<uint32_t> seen; if (seen.insert(r[7]).second) fprintf(stderr, "brk %08x from lnk %08x r0=%08x r6=%08x ram1a0=%02x%02x f%d\n", pc, r[7], r[0], r[6], m_s.ram[0x1a1], m_s.ram[0x1a0], x2Frame); } }
#endif
        // code in the low 64 KB is fetched from the ROM image there: the DBZ games point their timer callback at a
        // routine whose RAM copy their start-up code wipes (and then fills with a table), which only works this way
        uint32_t fpc = pc < 0x10000 ? pc | 0x40000000 : pc;
        uint32_t op;
        uint8_t nb;
        const uint8_t* code = fpc >= 0x40000000 && fpc < 0x40fffffc ? m_rom.data() + (fpc - 0x40000000) : flat(fpc);
        if (code) {
            nb = BPO[code[0] >> 5];
            op = uint32_t(code[0]) << 24 | uint32_t(code[1]) << 16 | uint32_t(code[2]) << 8 | code[3];
            op &= 0xffffffffu << (32 - 8 * nb);
        } else {
            op = uint32_t(rd8(fpc)) << 24;
            nb = BPO[op >> 29];
            for (uint8_t i = 1; i != nb; i++) op |= uint32_t(rd8(fpc + i)) << (24 - 8 * i);
        }
        uint32_t npc = pc + nb;
        m_icount -= nb;
        if (m_cacheLeft) m_cacheLeft--;
        if (m_s.dmaLeft > 0 && (m_s.dmaLeft -= nb) <= 0) { m_s.dmaLeft = 0; irqRaise(IRQ_DMA); }
        switch (op >> 24) {
        case 0x00: case 0x01: r[r1(op)] = doAdd(r[r2(op)], val19s(op)); break;
        case 0x02: case 0x03: r[r1(op)] = val22h(op); break;
        case 0x04: case 0x05: r[r1(op)] = doSub(r[r2(op)], val19s(op)); break;
        case 0x06: case 0x07: r[r1(op)] = uint32_t(int32_t(op << 13) >> 13); break;   // nineteen bits with a sign (MAME: 22)
        case 0x08: npc = val24u(op) | (pc & 0xff000000); break;
        case 0x09: r[7] = npc; npc = val24u(op) | (pc & 0xff000000);
#ifdef XAVIX_DEBUG
            if (getenv("X2JSR") && x2Frame >= atoi(getenv("X2JSR"))) { static std::map<uint64_t, int> cnt; static int lf = -1; cnt[(uint64_t(npc) << 32) | pc]++;
                if (x2Frame != lf && lf >= 0) { for (auto& kv : cnt) fprintf(stderr, "jsr %08x from %08x x%d\n", uint32_t(kv.first >> 32), uint32_t(kv.first), kv.second); cnt.clear(); fprintf(stderr, "---- f%d\n", x2Frame); } lf = x2Frame; }
#endif
            break;
        case 0x0a: case 0x0b: r[r1(op)] = snz(r[r2(op)] & val19u(op)); break;
        case 0x0c: case 0x0d: r[r1(op)] = snz(r[r2(op)] | val19u(op)); break;
        case 0x0e: case 0x0f: r[r1(op)] = snz(r[r2(op)] ^ val19u(op)); break;
        case 0x10: case 0x11: r[r1(op)] = uint32_t(int32_t(int8_t(rd8(r[r2(op)] + val19s(op))))); break;
        case 0x12: case 0x13: r[r1(op)] = rd8(r[r2(op)] + val19s(op)); break;
        case 0x14: case 0x15: r[r1(op)] = uint32_t(int32_t(int16_t(rd16(r[r2(op)] + val19s(op))))); break;
        case 0x16: case 0x17: r[r1(op)] = rd16(r[r2(op)] + val19s(op)); break;
        case 0x18: case 0x19: r[r1(op)] = rd32(r[r2(op)] + val19s(op)); break;
        case 0x1a: case 0x1b: wr8(r[r2(op)] + val19s(op), uint8_t(r[r1(op)])); break;
        case 0x1c: case 0x1d: wr16(r[r2(op)] + val19s(op), uint16_t(r[r1(op)])); break;
        case 0x1e: case 0x1f: wr32(r[r2(op)] + val19s(op), r[r1(op)]); break;
        case 0x20: case 0x21: r[r1(op)] = doAdd(r[r2(op)], val11s(op)); break;
        case 0x22: case 0x23: r[r1(op)] = val14h(op); break;
        case 0x24: case 0x25: r[r1(op)] = doSub(r[r2(op)], val11s(op)); break;
        case 0x26: case 0x27: doSub(r[r1(op)], m_cfg.full ? val11s(op) : val14s(op)); break;   // (eleven bits: a menu waits for a count to reach -$30, written $07D0)
        case 0x28: npc = pc + val16s(op); break;
        case 0x29: r[7] = npc; npc = pc + val16s(op); break;
        case 0x2a: case 0x2b: r[r1(op)] = snz(r[r2(op)] & (m_cfg.full ? val11s(op) : val11u(op))); break;   // the number has a sign: the speech decoder's & $780 has to keep the upper bits, ^ $7ff is not
        case 0x2c: case 0x2d: r[r1(op)] = snz(r[r2(op)] | (m_cfg.full ? val11s(op) : val11u(op))); break;
        case 0x2e: case 0x2f: r[r1(op)] = snz(r[r2(op)] ^ (m_cfg.full ? val11s(op) : val11u(op))); break;
        case 0x30: case 0x31: r[r1(op)] = uint32_t(int32_t(int8_t(rd8(r[6] + val14s(op))))); break;
        case 0x32: case 0x33: r[r1(op)] = rd8(r[6] + val14s(op)); break;
        case 0x34: case 0x35: r[r1(op)] = uint32_t(int32_t(int16_t(rd16(r[6] + val14s(op))))); break;
        case 0x36: case 0x37: r[r1(op)] = rd16(r[6] + val14s(op)); break;
        case 0x38: case 0x39: r[r1(op)] = rd32(r[6] + val14s(op)); break;
        case 0x3a: case 0x3b: wr8(r[6] + val14s(op), uint8_t(r[r1(op)])); break;
        case 0x3c: case 0x3d: wr16(r[6] + val14s(op), uint16_t(r[r1(op)])); break;
        case 0x3e: case 0x3f: wr32(r[6] + val14s(op), r[r1(op)]); break;
        case 0x40: case 0x41: r[r1(op)] = uint32_t(int32_t(int8_t(rd8(r[r2(op)] + val11s(op))))); break;
        case 0x42: case 0x43: r[r1(op)] = rd8(r[r2(op)] + val11s(op)); break;
        case 0x44: case 0x45: r[r1(op)] = uint32_t(int32_t(int16_t(rd16(r[r2(op)] + val11s(op))))); break;
        case 0x46: case 0x47: r[r1(op)] = rd16(r[r2(op)] + val11s(op)); break;
        case 0x48: case 0x49: r[r1(op)] = rd32(r[r2(op)] + val11s(op)); break;
        case 0x4a: case 0x4b: wr8(r[r2(op)] + val11s(op), uint8_t(r[r1(op)])); break;
        case 0x4c: case 0x4d: wr16(r[r2(op)] + val11s(op), uint16_t(r[r1(op)])); break;
        case 0x4e: case 0x4f: wr32(r[r2(op)] + val11s(op), r[r1(op)]); break;
        case 0x50: case 0x51: r[r1(op)] = uint32_t(int32_t(int8_t(rd8(val14s(op))))); break;
        case 0x52: case 0x53: r[r1(op)] = rd8(val14s(op)); break;
        case 0x54: case 0x55: r[r1(op)] = uint32_t(int32_t(int16_t(rd16(val14s(op))))); break;
        case 0x56: case 0x57: r[r1(op)] = rd16(val14s(op)); break;
        case 0x58: case 0x59: r[r1(op)] = rd32(val14s(op)); break;
        case 0x5a: case 0x5b: wr8(val14s(op), uint8_t(r[r1(op)])); break;
        case 0x5c: case 0x5d: wr16(val14s(op), uint16_t(r[r1(op)])); break;
        case 0x5e: case 0x5f: wr32(val14s(op), r[r1(op)]); break;
        case 0x60: case 0x61: r[r1(op)] = doAdd(r[r1(op)], val6s(op)); break;
        case 0x62: case 0x63: r[r1(op)] = val6s(op); break;
        case 0x64: case 0x65: r[r1(op)] = doSub(r[r1(op)], val6s(op)); break;
        case 0x66: case 0x67: doSub(r[r1(op)], val6s(op)); break;
        case 0x68: case 0x69: if (m_cfg.full && (hr[4] & F_V)) r[r1(op)] = hr[4] & F_N ? 0x7fffffff : 0x80000000; break;   // after a sum that overflowed: the limit instead
        case 0x6a: case 0x6b: r[r1(op)] = doAsr(r[r2(op)], val3u(op)); break;
        case 0x6c: case 0x6d: r[r1(op)] = doLsr(r[r2(op)], val3u(op)); break;
        case 0x6e: case 0x6f: r[r1(op)] = doLsl(r[r2(op)], val3u(op)); break;
        case 0x70: case 0x71: r[r1(op)] = uint32_t(int32_t(int8_t(rd8(r[6] + val6s(op))))); break;
        case 0x72: case 0x73: r[r1(op)] = rd8(r[6] + val6s(op)); break;
        case 0x74: case 0x75: r[r1(op)] = uint32_t(int32_t(int16_t(rd16(r[6] + val6s(op))))); break;
        case 0x76: case 0x77: r[r1(op)] = rd16(r[6] + val6s(op)); break;
        case 0x78: case 0x79: r[r1(op)] = rd32(r[6] + val6s(op)); break;
        case 0x7a: case 0x7b: wr8(r[6] + val6s(op), uint8_t(r[r1(op)])); break;
        case 0x7c: case 0x7d: wr16(r[6] + val6s(op), uint16_t(r[r1(op)])); break;
        case 0x7e: case 0x7f: wr32(r[6] + val6s(op), r[r1(op)]); break;
        case 0x80: case 0x81: r[r1(op)] = doAdd(r[r2(op)], r[r3(op)]); break;
        // 82 / 86 carry on a 64-bit sum or difference; MAME doesn't know them (the Doraemon games' matrix code uses them)
        case 0x82: case 0x83: r[r1(op)] = doAdc(r[r2(op)], r[r3(op)]); break;
        case 0x84: case 0x85: r[r1(op)] = doSub(r[r2(op)], r[r3(op)]); break;
        case 0x86: case 0x87: r[r1(op)] = doSbc(r[r2(op)], r[r3(op)]); break;
        case 0x88: npc = r[r2(op)]; break;
        case 0x8a: case 0x8b: r[r1(op)] = snz(r[r2(op)] & r[r3(op)]); break;
        case 0x8c: case 0x8d: r[r1(op)] = snz(r[r2(op)] | r[r3(op)]); break;
        case 0x8e: case 0x8f: r[r1(op)] = snz(r[r2(op)] ^ r[r3(op)]); break;
        case 0x90: case 0x91: r[r1(op)] = uint32_t(int32_t(int8_t(rd8(r[r2(op)] + val3s(op))))); break;
        case 0x92: case 0x93: r[r1(op)] = rd8(r[r2(op)] + val3s(op)); break;
        case 0x94: case 0x95: r[r1(op)] = uint32_t(int32_t(int16_t(rd16(r[r2(op)] + val3s(op))))); break;
        case 0x96: case 0x97: r[r1(op)] = rd16(r[r2(op)] + val3s(op)); break;
        case 0x98: case 0x99: r[r1(op)] = rd32(r[r2(op)] + val3s(op)); break;
        case 0x9a: case 0x9b: wr8(r[r2(op)] + val3s(op), uint8_t(r[r1(op)])); break;
        case 0x9c: case 0x9d: wr16(r[r2(op)] + val3s(op), uint16_t(r[r1(op)])); break;
        case 0x9e: case 0x9f: wr32(r[r2(op)] + val3s(op), r[r1(op)]); break;
        case 0xa0: case 0xa1: r[r1(op)] = ~r[r2(op)]; break;
        case 0xa2: case 0xa3: r[r1(op)] = r[r2(op)]; break;
        case 0xa4: case 0xa5: r[r1(op)] = uint32_t(-int32_t(r[r2(op)])); break;
        case 0xa6: case 0xa7: doSub(r[r1(op)], r[r2(op)]); break;
        case 0xa8: { uint32_t t = r[r2(op)]; r[7] = npc; npc = t; break; }
        case 0xaa: case 0xab: r[r1(op)] = doAsr(r[r2(op)], r[r3(op)]); break;
        case 0xac: case 0xad: r[r1(op)] = doLsr(r[r2(op)], r[r3(op)]); break;
        case 0xae: case 0xaf: r[r1(op)] = doLsl(r[r2(op)], r[r3(op)]); break;
        case 0xb0: case 0xb1: hr[0] = r[r1(op)] * r[r2(op)]; break;
        case 0xb2: case 0xb3: hr[0] = uint32_t(int32_t(r[r1(op)]) * int32_t(r[r2(op)])); break;
        // the Doraemon games' vector code multiplies signed numbers with b4; MAME has b4 / b6 the other way round, and the
        // Bandai games have only been tried that way
        case 0xb4: case 0xb5: case 0xb6: case 0xb7:
            if (((op >> 25 & 1) == 0) == m_cfg.full) { int64_t res = int64_t(int32_t(r[r1(op)])) * int32_t(r[r2(op)]); hr[0] = uint32_t(res); hr[1] = uint32_t(uint64_t(res) >> 32); }
            else { uint64_t res = uint64_t(r[r1(op)]) * r[r2(op)]; hr[0] = uint32_t(res); hr[1] = uint32_t(res >> 32); }
            break;
        case 0xbc: case 0xbd: { int32_t a = int32_t(r[r1(op)]), b = int32_t(r[r2(op)]);
            if (b && !(a == INT32_MIN && b == -1)) { hr[2] = uint32_t(a / b); hr[3] = uint32_t(a % b); } break; }
        case 0xbe: case 0xbf: { uint32_t a = r[r1(op)], b = r[r2(op)]; if (b) { hr[2] = a / b; hr[3] = a % b; } break; }
        case 0xc8: case 0xc9: if (m_cfg.full && val6u(op) < 4) r[r1(op)] = snz(hr[val6u(op)]); else r[r1(op)] = hr[val6u(op)]; break;   // a result fetched sets the sign and zero flags
        case 0xca: case 0xcb: hr[val6u(op)] = r[r1(op)]; break;
        case 0xd0: if (hr[4] & F_V) npc = pc + val8s(op); break;
        case 0xd1: if (hr[4] & F_C) npc = pc + val8s(op); break;
        case 0xd2: if (hr[4] & F_Z) npc = pc + val8s(op); break;
        case 0xd3: if ((hr[4] & F_Z) || (hr[4] & F_C)) npc = pc + val8s(op); break;
        case 0xd4: if (hr[4] & F_N) npc = pc + val8s(op); break;
        case 0xd5: npc = pc + val8s(op); break;
        case 0xd6: if (bool(hr[4] & F_N) != bool(hr[4] & F_V)) npc = pc + val8s(op); break;
        case 0xd7: if ((hr[4] & F_Z) || bool(hr[4] & F_N) != bool(hr[4] & F_V)) npc = pc + val8s(op); break;
        case 0xd8: if (!(hr[4] & F_V)) npc = pc + val8s(op); break;
        case 0xd9: if (!(hr[4] & F_C)) npc = pc + val8s(op); break;
        case 0xda: if (!(hr[4] & F_Z)) npc = pc + val8s(op); break;
        case 0xdb: if (!(hr[4] & F_Z) && !(hr[4] & F_C)) npc = pc + val8s(op); break;
        case 0xdc: if (!(hr[4] & F_N)) npc = pc + val8s(op); break;
        case 0xdd: break;
        case 0xde: if (bool(hr[4] & F_N) == bool(hr[4] & F_V)) npc = pc + val8s(op); break;
        case 0xdf: if (!(hr[4] & F_Z) && bool(hr[4] & F_N) == bool(hr[4] & F_V)) npc = pc + val8s(op); break;
        case 0xe0: npc = r[7]; break;
        case 0xe1: hr[4] = m_s.if1; npc = m_s.ilr1; break;
        case 0xe3: break;
        case 0xf0: hr[4] &= ~F_C; break;
        case 0xf1: hr[4] |= F_C; break;
        // the game's own routines return yes / no with f7 / f6 and the callers test Z,
        // so f6 / f7 are the Z ops and f2 / f3 the V ops (MAME has them the other way)
        case 0xf2: hr[4] &= ~F_V; break;
        case 0xf3: hr[4] |= F_V; break;
        case 0xf4: hr[4] &= ~F_N; break;
        case 0xf5: hr[4] |= F_N; break;
        case 0xf6: hr[4] &= ~F_Z; break;
        case 0xf7: hr[4] |= F_Z; break;
        case 0xf8: hr[4] &= ~F_I; break;
        case 0xf9: hr[4] |= F_I; m_s.eiCount = 2; break;
        case 0xfc: break;
#ifdef XAVIX_DEBUG
        default: { static std::set<uint32_t> u; if (u.insert(op >> 24).second) { fprintf(stderr, "unknown op %08x at %08x f%d\n", op, pc, x2Frame); if (getenv("X2TR") && x2Frame > atoi(getenv("X2TR"))) { for (int i = 0; i < 4096; i++) fprintf(stderr, "%06x ", x2Tr[(x2Ti + i) & 4095]); fprintf(stderr, "\n"); } } break; }
#endif
        case 0xfe:
            m_s.wait = 1;
            npc = checkInterrupt(npc - 1);
            if (m_s.wait) { m_s.pc = npc; m_icount = 0; return; }
            break;
        }
        m_s.pc = npc;
    }
}

// ---------------------------------------------------------------- frame

void Xavix2Core::showPicture()
{
    // show the window, clear the surface to the background colour
    const int height = frameHeight();
    const int hx = m_cfg.full && m_s.hscale == 0x10 ? 1 : 0, hy = m_cfg.full && m_s.lines240 ? 1 : 0;   // 320 across, 240 down
    const int dx = m_cfg.full && m_s.orgX ? std::min<int>(m_s.orgX, SDW - 640) : 0x400 - (320 >> hx), dy = std::clamp((hy ? m_s.orgY + 120 : 0x200) - ((height / 2) >> hy), 0, SDH - height);
    m_clip[0] = dx; m_clip[1] = dy; m_clip[2] = dx + (640 >> hx); m_clip[3] = dy + (height >> hy);
    if (m_cfg.full) composePicture();
#ifdef XAVIX_DEBUG
    if (const char* e = getenv("X2DL")) if (x2Frame == atoi(e)) { FILE* f = fopen("/tmp/b9/sd.ppm", "wb"); fprintf(f, "P6 2048 1024 255\n"); for (uint32_t v : m_sd) { fputc(v >> 16, f); fputc(v >> 8, f); fputc(v, f); } fclose(f); }
#endif
    for (int y = 0; y < height; y++)
        for (int x = 0; x < 640; x++) {
            uint32_t c = m_sd[size_t((y >> hy) + dy) * SDW + (x >> hx) + dx];
            m_out[size_t(y) * 640 + x] = c | 0xff000000u;
        }
    uint32_t bg = rgb555(m_s.bgColor) | 0xff000000u;
    std::fill(m_sd.begin(), m_sd.end(), bg);
}

void Xavix2Core::runFrame()
{
    for (int g = 0; g < 2; g++) {
        float target = ((m_inputs >> (9 + g)) & 1) ? 1.0f : 0.0f;
        m_reach[g] += std::clamp(target - m_reach[g], -0.25f, 0.25f);
    }
    // the propeller on the player's head sends its four tilt switches by infra-red, over and over; the game's receiver leaves
    // them in these two bytes, so they are put there directly
    if (m_cfg.propeller && (m_s.intEnabled & 0x404) == 0x404) {
        const bool on = std::fabs(m_ax[0]) < 1.5f && std::fabs(m_ay[0]) < 1.5f;
        uint8_t id = 0;
        if ((m_tilt & 1) || (on && m_ay[0] < -0.35f)) id |= 0x01;
        if ((m_tilt & 2) || (on && m_ay[0] > 0.35f)) id |= 0x04;
        if ((m_tilt & 4) || (on && m_ax[0] < -0.35f)) id |= 0x10;
        if ((m_tilt & 8) || (on && m_ax[0] > 0.35f)) id |= 0x40;
        m_s.ram[0x2e0] = id; m_s.ram[0x2e1] = 1;
    }
    // the bar the same way: the first game looks the thirty bits it has received up in a table of its own, the second one's
    // decoder leaves the switches in a byte
    if (m_cfg.bar == 1 && (m_s.intEnabled & 0x404) == 0x404) {
        std::memcpy(m_s.ram + 0xd8, m_rom.data() + 0x10600 + m_tilt * 4, 4);
        m_s.ram[0xd5] = 1;
    } else if (m_cfg.bar == 2 && (m_s.intEnabled & 0x404) == 0x404) m_s.ram[0x1b] = uint8_t(m_tilt);
    const int64_t perFrame = int64_t(CPU_CLOCK / 60.0);
    const int64_t slice = perFrame / 64;
    for (int i = 0; i < 64; i++) {
        execute(slice);
        if (m_cfg.full && i == 2) showPicture();      // once the vertical blank's interrupt has turned the lists and their tables over
        if (m_cfg.full) {
            for (int t = 0; t < 2; t++)
                if ((m_s.timerCtl[t] & 5) == 5 && m_s.timerLen[t] && (m_s.timerLeft[t] -= slice) <= 0) {
                    m_s.timerLeft[t] = std::max<int64_t>(m_s.timerLeft[t] + m_s.timerLen[t], 0);
                    irqRaise(t ? IRQ_TIMERB : IRQ_LINKPOLL);
                }
            fullMix((i + 1) * 800 / 64 - i * 800 / 64);
        }
        if (m_s.linkLeft > 0) { m_s.linkLeft -= slice; if (m_s.linkLeft <= 0) { m_s.linkLeft = 0; irqRaise(IRQ_LINKDONE); } }
        if (m_s.wait && m_s.dmaLeft > 0) { m_s.dmaLeft -= slice; if (m_s.dmaLeft <= 0) { m_s.dmaLeft = 0; irqRaise(IRQ_DMA); } }
    }
    if (!m_cfg.full) showPicture();
#ifdef XAVIX_DEBUG
    if (!(getenv("X2NOTIMER") && x2Frame < atoi(getenv("X2NOTIMER"))))
#endif
    irqRaise(IRQ_TIMER);
    if (!m_cfg.full) mixAudio(800);
#ifdef XAVIX_DEBUG
    x2Frame++;
#ifdef XAVIX_DEBUG
    if (const char* e = getenv("X2PCH")) {   // "from-to": count executed PCs (16-byte buckets) between those frames
        int a = 0, b = 0; sscanf(e, "%d-%d", &a, &b);
        if (x2Frame == a) x2Pch = (uint32_t*)calloc(1 << 20, 4);
        if (x2Frame == b && x2Pch) { FILE* f = fopen("/tmp/x2pch.txt", "w"); for (int i = 0; i < (1 << 20); i++) if (x2Pch[i]) fprintf(f, "%06x %u\n", i << 4, x2Pch[i]); fclose(f); free(x2Pch); x2Pch = nullptr; }
    }
    if (const char* e = getenv("X2DUMP")) if (x2Frame == atoi(e)) { FILE* f = fopen("/tmp/x2ram.bin", "wb"); fwrite(m_s.ram, 1, sizeof(m_s.ram), f); fclose(f); f = fopen("/tmp/x2vram.bin", "wb"); fwrite(m_s.vram, 1, sizeof(m_s.vram), f); fclose(f); }
#endif
    if (const char* e = getenv("X2IRQ")) { static int fr2 = 0; if ((++fr2 % 4) == 0) irqRaise(atoi(e)); }
#endif
#ifdef XAVIX_DEBUG
    static int fr = 0;
    if (getenv("X2DBG") && (++fr % atoi(getenv("X2DBG"))) == 0) fprintf(stderr, "f%d hr4=%02x en=%04x nmi=%04x act=%04x pc=%08x pio mode %08x %08x data %08x\n", fr, m_s.hr[4], m_s.intEnabled, m_s.intNmi, m_s.intActive, m_s.pc, m_s.pioMode[0], m_s.pioMode[1], m_s.pioData);
#endif
}

size_t Xavix2Core::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy(m_audio.begin(), m_audio.begin() + n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + n);
    if (m_audio.size() > 24000) m_audio.clear();
    return n;
}

// ---------------------------------------------------------------- sound
//
// Worked out from the game (MAME has no sound for this chip). Each voice is 16
// registers at $C0010000 + voice * 64, a 16-bit value in the top half of each word:
//   0/1 start address (high, low)   3/4 loop address   5 volume   7 mode ($72 = 8-bit)
//   8 pitch (4-bit octave, 12-bit fraction)   12 pan (left byte, right byte)
// Samples are signed 8-bit, ended by $80. Commands at $EA0A, voice in the low 6 bits:
//   $40 start   $240 start, looping to the loop address at the end   $80 stop
//   $C0 set volume / pan from $EA18 / $EA1C / $EA1D

void Xavix2Core::soundCommand(uint16_t cmd)
{
    int v = cmd & 0x3f;
    auto& vc = m_s.voice[v];
    const uint8_t* r = &m_s.vram[0x10000 + v * 64];
    auto w = [&](int i) { return uint16_t(r[i * 4 + 2] | (r[i * 4 + 3] << 8)); };
#ifdef XAVIX_DEBUG
    if (getenv("X2VC")) { static std::set<uint32_t> u; uint32_t k = (cmd & 0x3c0) << 8 | (w(7) & 0xff); if (((cmd & 0x3c0) == 0x40 || (cmd & 0x3c0) == 0x240) && u.size() < 60 && u.insert(k << 4 | (x2Frame / 700)).second) { fprintf(stderr, "f%d cmd %03x v%d:", x2Frame, cmd & 0x3c0, v); for (int i = 0; i < 16; i++) fprintf(stderr, " %04x", w(i)); fprintf(stderr, " lo"); for (int i = 0; i < 16; i++) fprintf(stderr, " %02x%02x", r[i * 4 + 1], r[i * 4]); fprintf(stderr, "\n"); }
        static std::set<int> uc; if (uc.insert(cmd & 0xffc0).second) fprintf(stderr, "snd cmd %04x\n", cmd); }
#endif
    switch (cmd & 0x3c0) {
    case 0x040: case 0x240: {
        if ((w(7) & 0xff) != 0x72) { vc.on = 0;   // other modes aren't understood yet
            break; }
        vc.pos = (uint32_t(w(0)) << 16) | w(1);
        vc.loop = (uint32_t(w(3)) << 16) | w(4);
        vc.frac = 0;
        uint16_t p = w(8);
        vc.step = uint32_t(std::ldexp(1.0 + (p & 0xfff) / 4096.0, (p >> 12) - 5) * 65536.0);
        vc.vol = uint8_t(w(5));
        vc.panL = r[0x32]; vc.panR = r[0x33];
        vc.looping = (cmd & 0x200) ? 1 : 0;
        vc.on = 1;
        break;
    }
    case 0x080: vc.on = 0; break;
    case 0x0c0: vc.vol = uint8_t(m_s.sndVol); vc.panL = m_s.sndPanL; vc.panR = m_s.sndPanR; break;
    }
}

void Xavix2Core::mixAudio(int n)
{
    for (int i = 0; i < n; i++) {
        int32_t acc = 0;
        for (auto& vc : m_s.voice) {
            if (!vc.on) continue;
            uint8_t b = vc.pos < m_rom.size() ? m_rom[vc.pos] : 0x80;
            if (b == 0x80) {
                if (vc.looping && vc.loop < m_rom.size() && m_rom[vc.loop] != 0x80) { vc.pos = vc.loop; b = m_rom[vc.pos]; }
                else { vc.on = 0; continue; }
            }
            acc += int32_t(int8_t(b)) * vc.vol * (vc.panL + vc.panR) / 2;
            vc.frac += vc.step;
            vc.pos += vc.frac >> 16;
            vc.frac &= 0xffff;
        }
        acc >>= 5;
        m_audio.push_back(int16_t(std::clamp(acc, -32768, 32767)));
    }
}

// The same chip after the Epoch games' library, which shows what the registers are. A voice at $C0010000 + voice * 64:
//   +$02 / +$06 start address (high, low)   +$0E / +$12 loop address   +$16 speed, $10000 = one sample a tick
//   +$1B bit 1: the sample is a ring of 128 bytes in RAM that the program keeps filling (speech), bit 0: let go
//   +$1E / +$22 address of the envelope: steps of (ticks, change), sixteen ticks to a frame   +$32 / +$33 left, right
//   +$36 what is left of the level after each tick once let go, in 256ths
// Samples are signed 8-bit, ended by $80. The speed's ticks are clock / (($EA05) + 1) / (($EA00) + 1)
void Xavix2Core::fullSoundCommand(uint16_t cmd)
{
    const int v = cmd & 0x3f;
    auto& vc = m_s.fv[v];
    uint8_t* r = &m_s.vram[0x10000 + v * 64];
    auto w = [&](int o) { return uint32_t(r[o] | (r[o + 1] << 8)); };
    switch (cmd & 0x3c0) {
    case 0x040: case 0x240:
        vc = {};
        vc.pos = w(0x02) << 16 | w(0x06);
        vc.loop = w(0x0e) << 16 | w(0x12);
        vc.env = w(0x1e) << 16 | w(0x22);
        vc.looping = cmd & 0x200 ? 1 : 0;
        vc.on = 1;
        break;
    case 0x080: vc.on = 0; break;
    case 0x0c0: std::memcpy(r + 0x16, m_s.sndUpd, 2); std::memcpy(r + 0x1a, m_s.sndUpd + 2, 2); std::memcpy(r + 0x32, m_s.sndUpd + 4, 2); break;
    }
}

void Xavix2Core::fullMix(int n)
{
    const double rate = CPU_CLOCK / ((m_s.sndReg[5] + 1.0) * (m_s.sndReg[0] + 1.0)) / 48000.0;
    const uint32_t ring = uint32_t(m_s.sndReg[6]) << 8;
    int32_t left[16] = {}, right[16] = {};
    for (int v = 0; v < 64; v++) {
        auto& vc = m_s.fv[v];
        if (!vc.on) continue;
        uint8_t* r = &m_s.vram[0x10000 + v * 64];
        const bool stream = r[0x1b] & 2;
        const uint32_t step = uint32_t((r[0x16] | (r[0x17] << 8)) * rate);
        for (int i = 0; i < n && vc.on; i++) {
            vc.tick += 960;
            if (vc.tick >= 48000) {
                vc.tick -= 48000;
                if (r[0x1b] & 1) { vc.level = vc.level * r[0x36] >> 8; if (vc.level < 0x100) { vc.on = 0; break; } }
                else {
                    if (!vc.left) { vc.left = uint16_t(rd16(vc.env)); vc.change = int16_t(rd16(vc.env + 2)); vc.env += 4; }
                    if (vc.left != 0xffff) vc.left--;
                    vc.level = std::clamp(vc.level + vc.change, 0, 0xffff);
                }
            }
            uint8_t b;
            if (stream) b = m_s.ram[(ring + v * 128 + (vc.pos & 0x7f)) & 0xffff];
            else b = m_rom[vc.pos & 0xffffff];
            if (b == 0x80) {
                if (!stream && vc.looping && m_rom[vc.loop & 0xffffff] != 0x80) { vc.pos = vc.loop; b = m_rom[vc.pos & 0xffffff]; }
                else { vc.on = 0; break; }
            }
            const int32_t s = int32_t(int8_t(b)) * (vc.level >> 4) >> 4;
            left[i] += s * r[0x32] >> 8; right[i] += s * r[0x33] >> 8;
            vc.frac += step;
            // walk over the samples one by one so that the end mark isn't stepped over
            for (uint32_t k = vc.frac >> 16; k; k--) {
                vc.pos++;
                if (k > 1 && (stream ? m_s.ram[(ring + v * 128 + (vc.pos & 0x7f)) & 0xffff] : m_rom[vc.pos & 0xffffff]) == 0x80) break;
            }
            vc.frac &= 0xffff;
        }
        r[0x06] = uint8_t(vc.pos);
    }
    for (int i = 0; i < n; i++) m_audio.push_back(int16_t(std::clamp((left[i] + right[i]) / 2, -32768, 32767)));
}

// the 24Cxx's contents, for the app to keep
bool Xavix2Core::mediaInsert(int slot, const std::string& path, std::string& error)
{
    if (slot != 0 || !m_cfg.i2cSize) { error = "No save memory"; return false; }
    FILE* f = fopen(path.c_str(), "rb");
    if (!f) { error = "Can't open the save"; return false; }
    std::vector<uint8_t> d(size_t(m_cfg.i2cSize) + 1);
    const size_t n = fread(d.data(), 1, d.size(), f); fclose(f);
    if (n != size_t(m_cfg.i2cSize)) { error = "Not a save of this game"; return false; }
    std::memcpy(m_s.eep, d.data(), n);
    m_eepInit = true;
    return true;
}

bool Xavix2Core::mediaSave(int slot, const std::string& path)
{
    if (slot != 0 || !m_cfg.i2cSize) return false;
    FILE* f = fopen(path.c_str(), "wb");
    if (!f) return false;
    const bool ok = fwrite(m_s.eep, 1, size_t(m_cfg.i2cSize), f) == size_t(m_cfg.i2cSize);
    return fclose(f) == 0 && ok;
}

bool Xavix2Core::saveState(std::vector<uint8_t>& out)
{
    out.resize(sizeof(m_s));
    std::memcpy(out.data(), &m_s, sizeof(m_s));
    return true;
}

bool Xavix2Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != sizeof(m_s)) return false;
    std::memcpy(&m_s, in.data(), sizeof(m_s));
    return true;
}
