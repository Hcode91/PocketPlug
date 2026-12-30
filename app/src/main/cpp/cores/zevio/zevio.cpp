// PocketPlug - Epoch TV Globe (see zevio.h)
// SPDX-License-Identifier: GPL-2.0-or-later

#include "zevio.h"
#include <algorithm>
#include <cmath>
#include <cstring>
#include <cstddef>
#include <fcntl.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>

using zevio::asBits; using zevio::asFloat; using zevio::fromHalf; using zevio::toHalf;

namespace {

constexpr int FRAME_CYCLES = ZevioCore::CPU_HZ / 60, SLICE = 256, RATE = 44100, PER_FRAME = RATE / 60;
constexpr uint32_t VRAM = 0xa00000;
constexpr int TOY_SCL = 17, TOY_SDA = 18, EEPROM_SCL = 23, EEPROM_SDA = 24, PEN_CLOCK = 8, PEN_DATA = 9;

// interrupt lines
constexpr int I_SERIAL = 1, I_TIMER0 = 5, I_PINS = 7, I_GPU = 8, I_VIDEO = 21, I_ADC = 23, I_NAND = 26;

// the dial's four contacts for the channels 1 to 15 (all open = off)
constexpr uint8_t DIAL[16] = { 15, 1, 9, 13, 5, 7, 3, 11, 10, 8, 12, 14, 6, 2, 0, 4 };

// the pads the pen touches, in the order of the input bits
constexpr int PADS[12] = { 0x3ec, 0x3ed, 0x3ef, 0x3ee, 0x3e8, 0x3e9, 0x3ea, 0x3eb, 0x42c, 0x42d, 0x42f, 0x430 };

const int16_t STEPS[89] = {
    7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45, 50, 55, 60, 66, 73, 80, 88, 97, 107, 118, 130, 143, 157, 173, 190, 209, 230, 253, 279, 307, 337, 371, 408, 449, 494,
    544, 598, 658, 724, 796, 876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066, 2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487,
    12635, 13899, 15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767 };

int slot(uint32_t a)
{
    switch (a >> 12) {
    case 0x90000: return 0; case 0x90020: return 1; case 0x90030: return 2; case 0x900a0: return 3; case 0x900b0: return 4; case 0xa8000: return 5;
    case 0xb0000: return 6; case 0xb0001: return 7; case 0xb8000: return 8; case 0xb8002: return 9; case 0xc4000: return 10; case 0xd4000: return 11;
    case 0xdc000: return 12; case 0xa4000: return 13; case 0x90080: return 14; case 0x900d0: return 11; case 0x8fff0: return 15;
    }
    return 16;
}

}

ZevioCore::~ZevioCore() { if (m_nand) munmap(m_nand, m_mapLen); }

bool ZevioCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (auto& f : roms) {
        if (!m_cfg.eepromName.empty() && f.name == m_cfg.eepromName) {          // what the toy's memory held when it was read out
            if (FILE* e = std::fopen(f.path.c_str(), "rb")) { if (std::fread(m_eeprom.data, 1, sizeof m_eeprom.data, e) != sizeof m_eeprom.data) std::memset(m_eeprom.data, 0xff, sizeof m_eeprom.data); std::fclose(e); }
            continue;
        }
        if (f.name != m_cfg.bootName && f.name != m_cfg.nandName) continue;
        const int fd = open(f.path.c_str(), O_RDONLY);
        struct stat st {};
        if (fd < 0 || fstat(fd, &st) || st.st_size <= 0) { if (fd >= 0) close(fd); error = "Can't open " + f.name; return false; }
        const size_t n = size_t(st.st_size);
        if (f.name == m_cfg.bootName) {
            m_boot.resize(n);
            const bool ok = ::read(fd, m_boot.data(), n) == ssize_t(n);
            close(fd);
            if (!ok) { error = "Can't read " + f.name; return false; }
        } else {
            m_nandPath = f.path;
            void* p = mmap(nullptr, n, PROT_READ | PROT_WRITE, MAP_PRIVATE, fd, 0);
            close(fd);
            if (p == MAP_FAILED) { error = "Can't open " + f.name; return false; }
            if (m_nand) munmap(m_nand, m_mapLen);
            m_nand = static_cast<uint8_t*>(p); m_mapLen = m_nandLen = n;
        }
    }
    if (m_boot.size() < 0x20000) { error = "Missing " + m_cfg.bootName; return false; }
    if (m_cfg.nandName.empty()) return start();
    if (m_nandLen < 0x8000000) { error = "Missing " + m_cfg.nandName; return false; }
    m_boot.resize(0x20000);
    return start();
}

bool ZevioCore::start()
{
    m_gpu.attach(m_ram.data(), uint32_t(m_ram.size() - 1), VRAM);
    m_cpu.hle_user = this;
    if (m_cfg.idleLoop) {
        m_cpu.hle_watch_pc = m_cfg.idleLoop;
        m_cpu.hle_hook = [](didj::ARM926* c, uint32_t, void* u) {
            auto* z = static_cast<ZevioCore*>(u);
            const uint8_t* t = z->m_ram.data() + (z->m_cfg.idleTable & 0x1fffffc);
            for (int i = 0; i < 4; i++) { uint32_t f; std::memcpy(&f, t + i * 8, 4); if (f) return false; }
            c->halt();
            return false;
        };
    }
    m_s.channel = 5;
    reset();
    return true;
}

bool ZevioCore::translate(const std::string* text, std::string& error)
{
    // the original flash again (a private map: what is written to it never reaches the file)
    const int fd = open(m_nandPath.c_str(), O_RDONLY);
    void* p = fd < 0 ? MAP_FAILED : mmap(nullptr, m_mapLen, PROT_READ | PROT_WRITE, MAP_PRIVATE, fd, 0);
    if (fd >= 0) close(fd);
    if (p == MAP_FAILED) { error = "Can't open " + m_cfg.nandName; return true; }
    munmap(m_nand, m_mapLen);
    m_nand = static_cast<uint8_t*>(p);
    m_english = GlobeEnglish();
    if (text && !m_english.apply(m_nand, m_nandLen, *text, error)) m_english = GlobeEnglish();
    reset();
    return true;
}

void ZevioCore::reset()
{
    const int channel = m_s.channel, angle = m_s.angle;
    m_s = State();
    m_s.channel = channel; m_s.angle = angle; m_s.invert = ~0u; m_s.threshold = m_s.previous = 8; m_s.penBit = 1; m_s.penCode = -1;
    std::fill(m_ram.begin(), m_ram.end(), uint8_t(0));
    std::fill(m_sram.begin(), m_sram.end(), uint8_t(0));
    std::fill(m_fast.begin(), m_fast.end(), uint8_t(0));
    if (m_cfg.nandName.empty()) for (uint32_t i = 0; i < 4; i++) reg(0x90000010 + i * 0x40) = reg(0x900d0010 + i * 0x40) = 0xff;       // the pins start as inputs
    m_touches.clear(); m_down = -1; m_hold = m_gap = 0;
    m_audio.clear(); m_serial.clear(); m_serialAcc = m_serialReady = 0;
    m_strings = m_english.strings.empty() ? 0 : 1;
    m_gpu.reset();
    m_cpu.reset(); m_cpu.wake(); m_cpu.set_irq(false);
    m_cpu.total_cycles = 0;
}

// ---- memory ----

uint8_t* ZevioCore::page_ptr(uint32_t a)
{
    if (a < 0x800000 && a + 0xfff < m_boot.size()) return &m_boot[a & 0x7ff000];
    if (a >> 25 == 8) return &m_ram[a & 0x1fff000];
    if (a >> 20 == 0xa40 && a >= 0xa4001000) return &m_sram[a & 0x1f000];
    if (a >> 20 == 0xd00) return &m_fast[a & 0xff000];
    return nullptr;
}

uint32_t ZevioCore::read32(uint32_t a)
{
    uint32_t v = ~0u;
    if (a < 0x800000) { if ((a | 3) < m_boot.size()) std::memcpy(&v, &m_boot[a & ~3u], 4); return v; }
    if (const uint8_t* p = page_ptr(a)) { std::memcpy(&v, p + (a & 0xffc), 4); return v; }
    return in(a & ~3u);
}
uint16_t ZevioCore::read16(uint32_t a) { return uint16_t(read32(a & ~3u) >> 8 * (a & 2)); }
uint8_t ZevioCore::read8(uint32_t a) { return uint8_t(read32(a & ~3u) >> 8 * (a & 3)); }

void ZevioCore::write32(uint32_t a, uint32_t v)
{
    if (a < 0x800000) return;
    if (uint8_t* p = page_ptr(a)) { std::memcpy(p + (a & 0xffc), &v, 4); return; }
    out(a & ~3u, v);
}
void ZevioCore::write16(uint32_t a, uint16_t v)
{
    if (a < 0x800000) return;
    if (uint8_t* p = page_ptr(a)) { std::memcpy(p + (a & 0xffe), &v, 2); return; }
    const int s = 8 * (a & 2);
    out(a & ~3u, (reg(a) & ~(0xffffu << s)) | uint32_t(v) << s);
}
void ZevioCore::write8(uint32_t a, uint8_t v)
{
    if (a < 0x800000) return;
    if (uint8_t* p = page_ptr(a)) { p[a & 0xfff] = v; return; }
    const int s = 8 * (a & 3);
    out(a & ~3u, (reg(a) & ~(0xffu << s)) | uint32_t(v) << s);
}

uint32_t& ZevioCore::reg(uint32_t a) { return m_s.blocks[slot(a)][a >> 2 & 0x3ff]; }

// ---- interrupts and timers ----

int ZevioCore::current() const
{
    int best = -1;
    const uint32_t p = pending();
    for (int i = 0; i < 32; i++) if ((p >> i & 1) && (best < 0 || m_s.prio[i] < m_s.prio[best])) best = i;
    return best;
}

void ZevioCore::irq()
{
    const int c = current();
    m_cpu.set_irq(c >= 0 && m_s.prio[c] < m_s.threshold);
    if (toy()) m_cpu.set_fiq((m_s.raw & reg(0xdc000108)) != 0);
}

void ZevioCore::line(int n, bool on)
{
    const uint32_t old = m_s.raw;
    if (on) m_s.raw |= 1u << n; else m_s.raw &= ~(1u << n);
    if (m_s.raw == old) return;
    m_s.stuck |= m_s.raw & ~old;
    irq();
}

void ZevioCore::tick(int n, uint32_t clocks)
{
    Timer& q = m_s.t[n];
    if (!(q.ctl & 0x10)) {
        q.acc += clocks;
        const uint32_t d = q.div + 1;
        while (q.acc >= d) {
            q.acc -= d;
            const uint32_t m = q.ctl & 7;
            q.v = (q.v + (q.ctl & 8 ? 1 : ~0u)) & 0xffff;
            for (int i = 0; i < 6; i++) if (q.v == (q.cmp[i] & 0xffff)) m_s.tStatus[n] |= 1u << i;
            if (m == 0) { if (q.v == 0) { q.ctl |= 0x10; break; } }
            else if (m < 7 && q.v == (q.cmp[m - 1] & 0xffff)) q.v = q.load;
        }
    }
    if (!(q.ctl2 & 0x10)) {
        q.acc2 += clocks;
        const uint32_t k = q.acc2 / (q.div2 + 1);
        q.acc2 -= k * (q.div2 + 1);
        q.v2 = (q.v2 + (q.ctl2 & 8 ? k : 0u - k)) & 0xffff;
    }
    line(I_TIMER0 + n, (m_s.tStatus[n] & m_s.tMask[n]) != 0);
}

// ---- NAND flash ----

void ZevioCore::nand()
{
    auto R = [&](uint32_t a) { return reg(0xd4000000 | a); };
    const uint32_t op = R(0xc), cmd = op & 255, len = std::min(R(0x24), 0x4000u), to = R(0x28), col = R(0x10) | R(0x14) << 8, row = R(0x18) | R(0x1c) << 8;
    const uint32_t mask = uint32_t(m_ram.size() - 1);
    if (cmd == 0 || cmd == 5) {
        const size_t from = size_t(row & 0xffff) * 2112 + col;
        for (uint32_t i = 0; i < len; i++) m_ram[(to + i) & mask] = from + i < m_nandLen ? m_nand[from + i] : 0xff;
        // the controller's 22-bit parity of each 256 bytes
        for (uint32_t k = 0; k < 4 && (k + 1) * 256 <= len; k++) {
            uint32_t e = 0;
            for (uint32_t i = 0; i < 256; i++) {
                const uint32_t b = m_ram[(to + k * 256 + i) & mask];
                for (uint32_t j = 0; j < 8; j++) if (b >> j & 1) { const uint32_t p = i << 3 | j; for (int n = 0; n < 11; n++) e ^= (p >> n & 1 ? 2u : 1u) << 2 * n; }
            }
            reg(0xd4000044 + 4 * k) = ~e & 0x3fffff;
        }
    } else if (cmd == 0x90) {
        static const uint8_t ID[5] = { 0xec, 0xf1, 0x00, 0x95, 0x40 };
        for (uint32_t i = 0; i < len && i < 5; i++) m_ram[(to + i) & mask] = ID[i];
    } else if (cmd == 0x70 && (op >> 22 & 1)) m_ram[to & mask] = 0xe0;
    reg(0xd400003c) |= 1;
    line(I_NAND, (reg(0xd400003c) & reg(0xd4000038)) != 0);
}

// ---- devices ----

uint32_t ZevioCore::in(uint32_t a)
{
    const uint32_t page = a >> 12, low = a & 0xfff;
    if (page == 0x900d0 && m_cfg.nandName.empty()) {                        // a second bank of pins instead of the third timer
        if ((low & 0x3f) != 0x18) return reg(a);
        const uint32_t dir = reg(0x900d0010 | (low & 0xc0)), drive = reg(0x900d0014 | (low & 0xc0));
        uint32_t v = 0xffffffff;
        if (!m_eeprom.read()) v &= ~(1u << TOY_SDA);
        v = v >> 8 * (low >> 6 & 3) & 0xff;
        return (v & dir) | (drive & ~dir & 0xff);
    }
    if (page == 0xa4000) {                                                  // converts between number formats
        const uint32_t v = reg(a);
        switch (low) {
        case 0x00: return toHalf(asFloat(v));
        case 0x04: return asBits(fromHalf(v));
        case 0x08: return toHalf(float(int32_t(v)) / 65536.f);
        case 0x0c: return uint32_t(int32_t(fromHalf(v) * 65536.f));
        case 0x18: return toHalf(float(int32_t(v)) / 4096.f);
        case 0x1c: return uint32_t(int32_t(fromHalf(v) * 4096.f));
        }
        return 0;
    }
    if (page == 0x90010 || page == 0x900c0 || page == 0x900d0) {
        const Timer& q = m_s.t[page == 0x90010 ? 0 : page == 0x900c0 ? 1 : 2];
        switch (low) { case 0: return q.v; case 4: return q.div; case 8: return q.ctl; case 0xc: return q.v2; case 0x10: return q.div2; case 0x14: return q.ctl2; }
        return low >= 0x18 && low < 0x30 ? q.cmp[(low - 0x18) / 4] : 0;
    }
    if ((a & 0xffffff3f) == 0x90000018) return pins() >> 8 * (a >> 6 & 3) & 0xff;
    if (page == 0xb0000 && (a & 0x3f) == 0x34) { const Voice& v = m_s.voice[a >> 6 & 63]; return v.state ? uint32_t(v.state) << 16 | uint32_t(std::max(1, v.level >> 9)) : 0; }
    switch (a) {
    case 0x900a002c: return m_s.tStatus[0]; case 0x900a0030: return m_s.tStatus[1];
    case 0x900a0034: return m_s.tMask[0]; case 0x900a0038: return m_s.tMask[1];
    case 0x900b0014: return m_cfg.nandName.empty() ? 3 : 2;
    case 0x90000040: case 0x90000044: if (toy()) return m_s.penBits; break;      // which of the pins 8-15 have changed
    case 0x90020000: if (m_serialReady) { const uint8_t b = m_serial.front(); m_serial.pop_front(); m_serialReady--; line(I_SERIAL, m_serialReady > 0); return b; } return 0;
    case 0x90020008: if (toy()) return m_serialReady ? 0xc4 : 0xc1; break;
    case 0x90020014: if (m_serialReady) return 0x61; [[fallthrough]];
    case 0x90030014: return 0x60;                         // serial ports: nothing to send, nothing came
    case 0xdc000000: return pending();
    case 0xdc000004: return (m_s.sticky & m_s.stuck) | (~m_s.sticky & (m_s.raw ^ ~m_s.invert));
    case 0xdc000008: case 0xdc00000c: return m_s.enable;
    case 0xdc000020: return uint32_t(std::max(0, current()));
    case 0xdc000024: { const int k = current(); m_s.previous = m_s.threshold; if (k >= 0) m_s.threshold = m_s.prio[k]; irq(); return uint32_t(std::max(0, k)); }
    case 0xdc000028: return m_s.previous;
    case 0xdc00002c: return m_s.threshold;
    case 0xd4000008: return 0;
    case 0xd4000034: return 0xe0;
    case 0xc4000000: return m_s.adcStatus;
    case 0xa8000014: return m_s.gpuStatus;
    case 0xb8000024: return uint32_t(uint64_t(m_beam) * 262 / uint32_t(FRAME_CYCLES)) << 16;       // the line being drawn
    }
    if (a >> 8 == 0x900a02) return reg(0x8fff0000 | (a & 0xff));             // the boot's scratch registers, seen from the other side
    return reg(a);
}

void ZevioCore::out(uint32_t a, uint32_t v)
{
    const uint32_t page = a >> 12, low = a & 0xfff;
    if (page == 0x900d0 && toy()) { reg(a) = v; if ((a & 0x3f) == 0x14 || (a & 0x3f) == 0x10) pinsChanged(); return; }
    if (page == 0x90010 || page == 0x900c0 || page == 0x900d0) {
        Timer& q = m_s.t[page == 0x90010 ? 0 : page == 0x900c0 ? 1 : 2];
        switch (low) {
        case 0: q.v = q.load = v & 0xffff; break; case 4: q.div = v & 0xffff; break; case 8: q.ctl = v; break;
        case 0xc: q.v2 = v & 0xffff; break; case 0x10: q.div2 = v & 0xffff; break; case 0x14: q.ctl2 = v; break;
        default: if (low >= 0x18 && low < 0x30) q.cmp[(low - 0x18) / 4] = v;
        }
        return;
    }
    if (page == 0xdc000 && low >= 0x300 && low < 0x380) { m_s.prio[(low & 0x7f) / 4] = v; irq(); return; }
    switch (a) {
    case 0x90000044: if (toy()) { m_s.penBits &= ~v; line(I_PINS, (m_s.penBits & reg(0x90000048)) != 0); return; } break;
    case 0x90000048: if (toy()) { reg(a) = v; line(I_PINS, (m_s.penBits & v) != 0); return; } break;
    case 0x900a002c: m_s.tStatus[0] &= ~v; tick(0, 0); return;
    case 0x900a0030: m_s.tStatus[1] &= ~v; tick(1, 0); return;
    case 0x900a0034: m_s.tMask[0] = v; tick(0, 0); return;
    case 0x900a0038: m_s.tMask[1] = v; tick(1, 0); return;
    case 0xdc000004: m_s.stuck &= ~v; irq(); return;
    case 0xdc000008: m_s.enable |= v; irq(); return;
    case 0xdc00000c: m_s.enable &= ~v; irq(); return;
    case 0xdc000108: reg(a) |= v; irq(); return;                              // the fast interrupt has its own switches
    case 0xdc00010c: reg(0xdc000108) &= ~v; irq(); return;
    case 0xdc00002c: m_s.threshold = v; irq(); return;
    case 0xdc000200: m_s.invert = v; irq(); return;
    case 0xdc000204: m_s.sticky = v; irq(); return;
    case 0xb8000000: reg(a) &= ~v; line(I_VIDEO, (reg(a) & reg(0xb8000004)) != 0); return;
    case 0xc4000000: case 0xc4000004: m_s.adcStatus &= ~v; line(I_ADC, m_s.adcStatus != 0); return;
    case 0xa8000014: m_s.gpuStatus &= ~v; line(I_GPU, (m_s.gpuStatus & reg(0xa8000010)) != 0); return;
    }
    reg(a) = v;
    if (page == 0xb0000) voice(int(low >> 6), int(low & 0x3f), v);
    else if (page == 0x90000) { if ((a & 0x3f) == 0x14 || (a & 0x3f) == 0x10) pinsChanged(); }
    else if (page == 0xc4000 && (a & 0xffffff1f) == 0xc4000100 && (v & 2)) {   // measure one input several times into memory
        const int ch = int(a >> 5 & 7);
        const uint32_t to = reg(a + 0xc), n = std::min(reg(a + 8), 0x1000u), at = uint32_t(m_s.angle - (ch == 1 ? 0x800 : 0)) & 0xfff;
        // the globe's axis turns two wipers half a turn apart; each has a gap where the track ends
        const uint16_t val = ch > 1 ? 0 : uint16_t(at >= 3868 ? 1023 : at * 1023 / 3868);
        for (uint32_t i = 0; i < n; i++) std::memcpy(&m_ram[(to + i * 2) & 0x1fffffe], &val, 2);
        m_s.adcDue |= 1u << ch;
    } else switch (a) {
    case 0xb0001010: keyOn(v, 0); break; case 0xb0001014: keyOn(v, 32); break;
    case 0xb0001018: keyOff(v, 0); break; case 0xb000101c: keyOff(v, 32); break;
    case 0xb8000004: line(I_VIDEO, (reg(0xb8000000) & v) != 0); break;
    case 0xa8000000:
        if (v != 1) break;
        m_s.gpuStatus = (m_gpu.run(reg(0xa8000028)) & 0xff00) | 8;
        line(I_GPU, (m_s.gpuStatus & reg(0xa8000010)) != 0);
        break;
    case 0xa8000010: line(I_GPU, (m_s.gpuStatus & v) != 0); break;
    case 0xd4000008: if (v & 1) nand(); break;
    case 0xd4000038: line(I_NAND, (reg(0xd400003c) & v) != 0); break;
    case 0xd4000040: reg(0xd400003c) &= ~v; line(I_NAND, (reg(0xd400003c) & reg(0xd4000038)) != 0); break;
    }
}

// ---- pins: the dial, the pen, the memory for settings ----

uint32_t ZevioCore::pins()
{
    uint32_t dir = 0, drive = 0;                                           // 1 = input
    for (uint32_t i = 0; i < 4; i++) { dir |= (reg(0x90000010 + i * 0x40) & 255) << 8 * i; drive |= (reg(0x90000014 + i * 0x40) & 255) << 8 * i; }
    uint32_t v = 0xfff0ffff | uint32_t(DIAL[m_s.channel & 15]) << 16;
    if (m_cfg.nandName.empty()) {
        v = ~0u;
        return (v & dir) | (drive & ~dir);
    }
    if (!m_eeprom.read()) v &= ~(1u << EEPROM_SDA);
    if (m_s.penReading ? !m_s.penBit : m_s.penCount && !m_s.penWriting) v &= ~(1u << PEN_DATA);
    return (v & dir) | (drive & ~dir);
}

void ZevioCore::pinsChanged()
{
    uint32_t dir = 0, drive = 0;
    if (toy()) {
        const uint32_t w = (reg(0x900d0094) | reg(0x900d0090)) << 16;
        m_eeprom.scl_(int(w >> TOY_SCL & 1));
        m_eeprom.sda(int(w >> TOY_SDA & 1));
        return;
    }
    for (uint32_t i = 0; i < 4; i++) { dir |= (reg(0x90000010 + i * 0x40) & 255) << 8 * i; drive |= (reg(0x90000014 + i * 0x40) & 255) << 8 * i; }
    const uint32_t v = drive | dir;                                        // a released pin is pulled up
    m_eeprom.scl_(int(v >> EEPROM_SCL & 1));
    m_eeprom.sda(int(v >> EEPROM_SDA & 1));
    penClock((drive & ~dir) >> PEN_CLOCK & 1, dir >> PEN_DATA & 1);
}

// The pen's sensor (Sonix OID): two wires. After a pause the console clocks 16 bits out of it if it holds the data line low when
// it starts, or 8 bits of a command into it. A word is a dot code if bit 12 is clear.
void ZevioCore::penClock(bool clock, bool released)
{
    if (clock == bool(m_s.penClock_)) return;
    m_s.penClock_ = clock;
    const uint64_t now = m_cpu.total_cycles;
    if (now - m_s.penAt > 400000) { m_s.penReading = m_s.penWriting = 0; m_s.penBits = 0; }
    m_s.penAt = now;
    if (clock) return;
    if (!m_s.penReading && !m_s.penWriting) {
        m_s.penBits = 0; m_s.penWord = 0;
        if (released) m_s.penWriting = 1; else m_s.penReading = 1;
        return;
    }
    if (m_s.penReading) {
        if (m_s.penBits < 16) { m_s.penBit = uint8_t((m_s.penCount ? m_s.penQueue[0] : 0xffff) >> (15 - m_s.penBits) & 1); m_s.penBits++; }
        return;
    }
    m_s.penWord = m_s.penWord << 1 | (released ? 1 : 0);
    if (++m_s.penBits == 8 && (m_s.penWord & 0xff) == 0x30 && m_s.penCount < 4) m_s.penQueue[m_s.penCount++] = 0xfff8;      // "awake"
}

void ZevioCore::keyEvent(int code, bool down)
{
    if (code < 0 || code > 0xfff) return;
    if (down) { if (m_touches.size() < 8) m_touches.push_back(code); m_down = code; }
    else if (m_down == code) m_down = -1;
}

void ZevioCore::setOption(int id, int value)
{
    if (id == OPT_CHANNEL) m_s.channel = std::max(1, std::min(15, value));
    else if (id == OPT_ANGLE) m_s.angle = value & 0xfff;
}

void ZevioCore::inputs()
{
    const uint32_t hit = m_in & ~m_lastIn;
    m_lastIn = m_in;
    if (hit & CHANNEL_UP) m_s.channel = m_s.channel >= 14 ? 1 : m_s.channel + 1;
    if (hit & CHANNEL_DOWN) m_s.channel = m_s.channel <= 1 ? 14 : m_s.channel - 1;
    if (m_in & SPIN_LEFT) m_s.angle = (m_s.angle - 24) & 0xfff;
    if (m_in & SPIN_RIGHT) m_s.angle = (m_s.angle + 24) & 0xfff;

    // one touch at a time, long enough to be seen, with a short lift before the next
    int pad = -1;
    for (int i = 0; i < 12; i++) if (m_in >> i & 1) { pad = PADS[i]; break; }
    if (m_s.penCode >= 0) {
        if (m_hold > 0) m_hold--;
        if (!m_hold && m_s.penCode != m_down && m_s.penCode != pad) { m_s.penCode = -1; m_gap = 10; }
    } else if (m_gap > 0) m_gap--;
    else if (!m_touches.empty()) { m_s.penCode = m_touches.front(); m_touches.pop_front(); m_hold = 10; }
    else if (pad >= 0) { m_s.penCode = pad; m_hold = 10; }

    if (m_cpu.total_cycles - m_s.penAt > 400000) {
        if (m_s.penReading) {
            if (m_s.penBits >= 16 && m_s.penCount) { m_s.penCount--; for (int i = 0; i < 3; i++) m_s.penQueue[i] = m_s.penQueue[i + 1]; }
            m_s.penReading = 0;
        }
        m_s.penWriting = 0; m_s.penBits = 0;
        if (m_s.penCode >= 0 && !m_s.penCount && m_s.frame % 6 == 0) m_s.penQueue[m_s.penCount++] = uint32_t(m_s.penCode);
    }
    if (m_s.adcDue) {
        for (int c = 0; c < 8; c++) if (m_s.adcDue >> c & 1) m_s.adcStatus |= 2u << 4 * c;
        m_s.adcDue = 0;
        line(I_ADC, true);
    }
}

// ---- sound: 64 voices ----
//
// A voice's registers: start, last byte, loop start, format, pitch, envelope, release, -, volume (left and right in the low bytes).
// Format bit 1: Apple's IMA ADPCM (blocks of 34 bytes: a big-endian word with the level in the top 9 bits and the step's number in
// the low 7, then 64 half bytes, low half first), else 16-bit samples; bits 2-3: play 1, 2 or 4 times slower; bit 4: loop.
// Pitch 1000h = 44100 Hz. Envelope: attack in the low half, then what remains each step while decaying, then the level to hold; the
// time of a step is a guess. The chip's reverb isn't played.

void ZevioCore::voice(int n, int r, uint32_t v)
{
    Voice& q = m_s.voice[n];
    switch (r) {
    case 0x00: q.start = v; break; case 0x04: q.end = v; break; case 0x08: q.loop = v; break; case 0x0c: q.ctl = v; break;
    case 0x10: q.pitch = v & 0x1fff; break; case 0x14: q.env = v; break; case 0x18: q.release = v; break; case 0x20: q.volume = v; break;
    }
}

void ZevioCore::keyOn(uint32_t mask, int first)
{
    for (int i = 0; i < 32; i++) if (mask >> i & 1) {
        Voice& q = m_s.voice[first + i];
        q.at = q.start; q.frac = 0; q.nibble = 0; q.pred = q.index = q.a = q.b = 0;
        q.level = q.env >> 24 == 0xff ? 0xffffff : std::min<int32_t>(0xffffff, int32_t(q.env & 0xffff) << 8);
        q.state = 1;
        if (q.ctl & 2) { block(first + i); }
    }
}

void ZevioCore::keyOff(uint32_t mask, int first)
{
    for (int i = 0; i < 32; i++) if ((mask >> i & 1) && m_s.voice[first + i].state == 1) m_s.voice[first + i].state = 4;
}

// the head of an ADPCM block
void ZevioCore::block(int n)
{
    Voice& q = m_s.voice[n];
    const uint32_t m = uint32_t(m_ram.size() - 1), h = uint32_t(m_ram[q.at & m]) << 8 | m_ram[(q.at + 1) & m];
    q.pred = int16_t(h & 0xff80);
    q.index = int32_t(std::min(88u, h & 127));
    q.at += 2; q.nibble = 0;
}

void ZevioCore::mix(int n)
{
    static const int8_t MOVE[8] = { -1, -1, -1, -1, 2, 4, 6, 8 };
    const uint32_t mask = uint32_t(m_ram.size() - 1);
    std::vector<int32_t> sum(size_t(n) * 2, 0);
    // envelopes move about a hundred times a second
    m_s.envTick += n;
    int steps = 0;
    while (m_s.envTick >= 441) { m_s.envTick -= 441; steps++; }
    for (int i = 0; i < 64; i++) {
        Voice& q = m_s.voice[i];
        if (!q.state) continue;
        for (int k = 0; k < steps; k++) {
            if (q.state == 4) { q.level = int32_t(int64_t(q.level) * (q.release >> 16) >> 16); if (q.level < 0x8000 || q.release == 0xffff0000) q.state = 0; }
            else { const int32_t hold = int32_t(q.env >> 24) * 0x10101; if (q.level > hold) q.level = std::max(hold, int32_t(int64_t(q.level) * (q.env >> 16 & 255) >> 8)); }
        }
        const uint32_t step = (q.pitch << 4) >> (q.ctl >> 2 & 3);
        const int l = int(int64_t(q.volume & 255) * q.level >> 16), r = int(int64_t(q.volume >> 8 & 255) * q.level >> 16);
        for (int k = 0; k < n && q.state; k++) {
            q.frac += step;
            while (q.frac >= 0x10000) {
                q.frac -= 0x10000;
                if (q.at > q.end) {
                    if ((q.ctl & 0x10) && q.loop < q.end) { q.at = q.loop; if (q.ctl & 2) block(i); }
                    else { q.state = 0; break; }
                }
                q.a = q.b;
                if (q.ctl & 2) {
                    const int c = m_ram[q.at & mask] >> 4 * (q.nibble & 1) & 15, st = STEPS[q.index];
                    const int d = (st >> 3) + (c & 1 ? st >> 2 : 0) + (c & 2 ? st >> 1 : 0) + (c & 4 ? st : 0);
                    q.pred = std::max(-32768, std::min(32767, q.pred + (c & 8 ? -d : d)));
                    q.index = std::max(0, std::min(88, q.index + MOVE[c & 7]));
                    q.b = q.pred;
                    if (q.nibble & 1) q.at++;
                    if (++q.nibble == 64 && q.at <= q.end) block(i);
                } else { int16_t v; std::memcpy(&v, &m_ram[q.at & mask & ~1u], 2); q.b = v; q.at += 2; }
            }
            const int s = q.a + int(int64_t(q.b - q.a) * q.frac >> 16);
            sum[size_t(k) * 2] += s * l >> 16; sum[size_t(k) * 2 + 1] += s * r >> 16;
        }
    }
    const size_t at = m_audio.size();
    m_audio.resize(at + sum.size());
    for (size_t k = 0; k < sum.size(); k++) m_audio[at + k] = int16_t(std::max(-32768, std::min(32767, sum[k] * 3 / (toy() ? 8 : 4))));
    if (m_audio.size() > RATE * 2) m_audio.erase(m_audio.begin(), m_audio.end() - RATE / 5);
}

size_t ZevioCore::readAudio(int16_t* out, size_t maxSamples)
{
    const size_t n = std::min(maxSamples, m_audio.size());
    std::copy(m_audio.begin(), m_audio.begin() + long(n), out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

// ---- a frame ----

void ZevioCore::picture()
{
    const uint32_t base = reg(0xb8000160);
    if (base >> 25 != 8) { std::fill(m_fb.begin(), m_fb.end(), 0xff000000); return; }
    // the address counts halves of a pixel's byte: 16 to a pixel
    const uint32_t x0 = (base & 0x3fff) >> 4, line0 = ((base & 0x1ffc000) - VRAM) >> 14;
    const uint16_t* v = reinterpret_cast<const uint16_t*>(m_ram.data() + VRAM);
    const size_t from = m_cfg.nandName.empty() ? (line0 + (reg(0xa8000094) >> 16)) % zevio::Gpu::DEPTH_LINES : 0;      // the graphics chip draws from that line on
    for (int y = 0; y < m_h; y++) {
        const uint16_t* s = v + (size_t(y) + from) * zevio::Gpu::PITCH + (x0 & 1023);
        uint32_t* d = &m_fb[size_t(y) * m_w];
        for (int x = 0; x < m_w; x++) {
            const uint32_t c = s[x], r = c & 31, g = c >> 5 & 31, b = c >> 10 & 31;
            d[x] = 0xff000000 | (r << 3 | r >> 2) << 16 | (g << 3 | g >> 2) << 8 | (b << 3 | b >> 2);
        }
    }
}

// The toys' camera: it looks for infrared light coming back from what the player wears, 32 x 32 points of 16 levels, mirrored, and
// sends each picture as FF 00 and 512 bytes while pin 19 is high.
void ZevioCore::camera()
{
    uint32_t dir = 0, drive = 0;
    for (uint32_t i = 0; i < 4; i++) { dir |= (reg(0x90000010 + i * 0x40) & 255) << 8 * i; drive |= (reg(0x90000014 + i * 0x40) & 255) << 8 * i; }
    if (!((drive & ~dir) >> 19 & 1)) { m_serial.clear(); m_serialReady = 0; line(I_SERIAL, false); return; }
    if (m_serial.size() > 1024) return;
    uint8_t p[512] = {};
    for (int h = 0; h < 2; h++) if (m_in >> h & 1) {
        // the picture shows the middle three quarters of what the camera sees, and the program straightens the lens: a point at a
        // distance r from the middle is moved to r * (0.83 + 1.93 r * r)
        const float sx = m_handX[h] - 0.5f, sy = (m_handY[h] - 0.5f) * 0.75f, want = std::sqrt(sx * sx + sy * sy);
        float r = want;
        for (int i = 0; i < 6; i++) r -= (r * (0.83f + 1.93f * r * r) - want) / (0.83f + 5.79f * r * r);
        const float k0 = want > 0.001f ? r / want : 1.f;
        const float cx = std::clamp((0.5f + sx * k0) * 32, 4.f, 28.6f), cy = std::clamp((0.5f + sy * k0) * 32, 3.f, 29.f);
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
            const float dx = float(x) + 0.5f - cx, dy = float(y) + 0.5f - cy, d = dx * dx + dy * dy;
            if (d > 6) continue;
            const int v = d < 3.5f ? 15 : 9, k = y * 16 + (31 - x) / 2, s = x & 1 ? 0 : 4;
            if ((p[k] >> s & 15) < v) p[k] = uint8_t((p[k] & ~(15 << s)) | v << s);
        }
    }
    m_serial.push_back(0xff); m_serial.push_back(0);
    m_serial.insert(m_serial.end(), p, p + 512);
}

void ZevioCore::runFrame()
{
    if (toy()) camera(); else inputs();
    if (m_strings && --m_strings == 0 && !m_english.applyRam(m_ram.data(), m_ram.size())) m_strings = 1;
    picture();
    reg(0xb8000000) |= 3;
    line(I_VIDEO, (reg(0xb8000000) & reg(0xb8000004)) != 0);
    constexpr uint32_t CLOCKS = uint32_t(int64_t(ZevioCore::TIMER_HZ) * SLICE / ZevioCore::CPU_HZ);
    for (int c = 0; c < FRAME_CYCLES; c += SLICE) {
        m_beam = c;
        m_cpu.run(SLICE);
        if (!m_serial.empty()) {                                            // 390600 baud
            m_serialAcc += SLICE;
            while (m_serialAcc >= CPU_HZ / 39060) { m_serialAcc -= CPU_HZ / 39060; if (m_serialReady < 16 && m_serialReady < int(m_serial.size())) m_serialReady++; }
            line(I_SERIAL, m_serialReady > 0);
        }
        tick(0, CLOCKS); tick(1, CLOCKS); tick(2, CLOCKS);
    }
    mix(PER_FRAME);
    m_s.frame++;
}

// ---- the memory for settings, and states ----

bool ZevioCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    (void)error;
    if (drive) return false;
    FILE* f = path.empty() ? nullptr : std::fopen(path.c_str(), "rb");
    if (f) { if (std::fread(m_eeprom.data, 1, sizeof m_eeprom.data, f) != sizeof m_eeprom.data) std::memset(m_eeprom.data, 0xff, sizeof m_eeprom.data); std::fclose(f); }
    return true;
}

bool ZevioCore::mediaSave(int drive, const std::string& path)
{
    if (drive || path.empty()) return false;
    FILE* f = std::fopen(path.c_str(), "wb");
    if (!f) return false;
    const bool ok = std::fwrite(m_eeprom.data, 1, sizeof m_eeprom.data, f) == sizeof m_eeprom.data;
    std::fclose(f);
    return ok;
}

// what the globe's lists never use isn't in its states
size_t ZevioCore::gpuState() const { return toy() ? sizeof m_gpu.s : offsetof(zevio::Gpu::State, table); }

static const char MAGIC[8] = { 'Z', 'E', 'V', 'I', 'O', 0, 0, 1 };

bool ZevioCore::saveState(std::vector<uint8_t>& o)
{
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); o.insert(o.end(), b, b + n); };
    Cpu c {};
    std::memcpy(c.r, m_cpu.r, 64); c.cpsr = m_cpu.cpsr; c.spsr = m_cpu.spsr;
    std::memcpy(c.r13, m_cpu.bank_r13, 24); std::memcpy(c.r14, m_cpu.bank_r14, 24); std::memcpy(c.sp, m_cpu.bank_spsr, 24);
    std::memcpy(c.fiq, m_cpu.fiq_r8_12, 20); std::memcpy(c.usr, m_cpu.usr_r8_12, 20);
    c.cp15[0] = m_cpu.cp15_control; c.cp15[1] = m_cpu.cp15_ttb; c.cp15[2] = m_cpu.cp15_dacr; c.cp15[3] = m_cpu.cp15_fcse_pid;
    c.cycles = m_cpu.total_cycles;
    o.clear();
    put(MAGIC, 8); put(&c, sizeof c); put(&m_s, sizeof m_s); put(&m_gpu.s, gpuState()); put(&m_eeprom, sizeof m_eeprom);
    put(m_ram.data(), m_ram.size()); put(m_sram.data(), m_sram.size()); put(m_fast.data(), m_fast.size());
    return true;
}

bool ZevioCore::loadState(const std::vector<uint8_t>& i)
{
    Cpu c;
    const size_t need = 8 + sizeof c + sizeof m_s + gpuState() + sizeof m_eeprom + m_ram.size() + m_sram.size() + m_fast.size();
    if (i.size() != need || std::memcmp(i.data(), MAGIC, 8)) return false;
    size_t at = 8;
    auto get = [&](void* p, size_t n) { std::memcpy(p, i.data() + at, n); at += n; };
    get(&c, sizeof c); get(&m_s, sizeof m_s); get(&m_gpu.s, gpuState()); get(&m_eeprom, sizeof m_eeprom);
    get(m_ram.data(), m_ram.size()); get(m_sram.data(), m_sram.size()); get(m_fast.data(), m_fast.size());
    m_cpu.reset(); m_cpu.wake();
    std::memcpy(m_cpu.r, c.r, 64); m_cpu.cpsr = c.cpsr; m_cpu.spsr = c.spsr;
    std::memcpy(m_cpu.bank_r13, c.r13, 24); std::memcpy(m_cpu.bank_r14, c.r14, 24); std::memcpy(m_cpu.bank_spsr, c.sp, 24);
    std::memcpy(m_cpu.fiq_r8_12, c.fiq, 20); std::memcpy(m_cpu.usr_r8_12, c.usr, 20);
    m_cpu.cp15_control = c.cp15[0]; m_cpu.cp15_ttb = c.cp15[1]; m_cpu.cp15_dacr = c.cp15[2]; m_cpu.cp15_fcse_pid = c.cp15[3];
    m_cpu.flush_tlb();
    m_cpu.total_cycles = c.cycles;
    std::fill(m_gpu.depth.begin(), m_gpu.depth.end(), 0.f);
    m_gpu.refresh();
    m_touches.clear(); m_down = -1; m_hold = m_gap = 0; m_lastIn = m_in;
    m_audio.clear();
    irq();
    picture();
    m_strings = m_english.strings.empty() ? 0 : 1;
    return true;
}
