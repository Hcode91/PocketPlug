#include <algorithm>
#include <string>
// PocketPlug - GeneralPlus GPL32600 games (work in progress). See gpl32.h.
// SPDX-License-Identifier: GPL-3.0-or-later

#include "gpl32.h"
#include <cstdio>
#include <cstdlib>
#include <cstring>

namespace {
constexpr int PAGE = 2048, SPARE = 64, PAGES_PER_BLOCK = 64;
bool dbg() { static int v = getenv("GPLDBG") ? 1 : 0; return v; }
}

GplCore::GplCore() : m_ram(RAM_SIZE, 0), m_fb(W * H, 0xff000000u) {}
GplCore::~GplCore()
{
    delete m_cpu;
}

bool GplCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (auto& r : roms) if (r.data.size() >= 0x100 && !std::memcmp(r.data.data(), "GPNV", 4)) { m_spi = r.data; m_gpnv = true; }
    if (m_gpnv) {
        // the boot ROM copies the boot loader (flash 0x800, 0x2800 bytes) to 0x1f8000 and jumps there
        m_app.clear();
        m_lcdLog = getenv("GPLLCD") != nullptr;
        // 100 MHz rather than 200: the firmware redraws the panel as often as the CPU allows, so this is
        // the same picture for less work
        if (const char* w = getenv("GPLWALL")) { m_pendingWall = atoll(w); }   // testing: the phone's local time
        m_cpuHz = getenv("GPLMHZ") ? uint64_t(atoi(getenv("GPLMHZ"))) * 1000000u : 100000000u;
        if (m_spi.size() == 0x400000) m_adc[0] = 0xb000;      // Rilu Rilu Fairilu Camera: the battery, 16-bit (0x8727 and below is "low")
        W = 128; H = 128;
        m_fb.assign(size_t(W) * H, 0xff000000u);
        delete m_cpu;
        m_cpu = new didj::ARM926(this);
        reset();
        return true;
    }
    for (auto& r : roms) if (r.data.size() >= 0x100 && !std::memcmp(r.data.data(), "PGpssiipps", 10)) m_spi = r.data;
    if (!m_spi.empty()) {
        // SPI boot: the boot ROM copies (header +0x10) 512-byte sectors from flash offset 0x80 to SDRAM 0
        uint32_t sectors = uint32_t(m_spi[0x10] | m_spi[0x11] << 8);
        size_t n = std::min(m_spi.size() - 0x80, size_t(sectors) * 512);
        m_app.assign(m_spi.begin() + 0x80, m_spi.begin() + long(0x80 + n));
        if (dbg()) fprintf(stderr, "SPI image: %zu bytes\n", m_app.size());
        {   // the quadrature mouse driver keeps its pin table { 0x55, 0x2a, 0x58, 0x59 }
            static const uint8_t pins[16] = { 0x55, 0, 0, 0, 0x2a, 0, 0, 0, 0x58, 0, 0, 0, 0x59, 0, 0, 0 };
            m_quad = std::search(m_app.begin(), m_app.end(), pins, pins + 16) != m_app.end();
        }
        W = 480; H = 272;
        m_adc[4] = getenv("GPLBATT") ? uint32_t(strtoul(getenv("GPLBATT"), 0, 16)) : 0xb000;   // channel 4: battery (16-bit; 0x8ff7 and below is "low")
        m_fb.assign(size_t(W) * H, 0xff000000u);
        delete m_cpu;
        m_cpu = new didj::ARM926(this);
        reset();
        return true;
    }
    for (auto& r : roms) if (r.data.size() == 0x8400000) m_nand = r.data;
    if (m_nand.empty()) { error = "Missing tc58nvg0s3eta00.u3 (the 132 MB NAND dump)"; return false; }
    // find the APP header: the second block starting with "GPNandTag2"; the image follows in the next block
    const size_t blockBytes = size_t(PAGE + SPARE) * PAGES_PER_BLOCK;
    int tags = 0; size_t appBlock = 0; uint32_t appPages = 0;
    for (size_t b = 0; b * blockBytes < m_nand.size() && b < 64; b++) {
        const uint8_t* p = &m_nand[b * blockBytes];
        if (!std::memcmp(p, "GPNandTag2", 10)) {
            if (++tags == 2) { appBlock = b + 1; appPages = uint32_t(p[16] | p[17] << 8); break; }
            b++;   // the boot area's tag repeats in its next page; skip on
        }
    }
    if (!appBlock || !appPages) { error = "No application found in the NAND"; return false; }
    m_app.clear();
    for (uint32_t i = 0; i < appPages; i++) {
        size_t off = (appBlock * PAGES_PER_BLOCK + i) * size_t(PAGE + SPARE);
        if (off + PAGE > m_nand.size()) break;
        m_app.insert(m_app.end(), m_nand.begin() + long(off), m_nand.begin() + long(off + PAGE));
    }
    if (dbg()) fprintf(stderr, "app at block %zu, %u pages (%zu bytes)\n", appBlock, appPages, m_app.size());
    delete m_cpu;
    m_cpu = new didj::ARM926(this);
    reset();
    return true;
}

void GplCore::reset()
{
    std::fill(m_ram.begin(), m_ram.end(), 0);
    std::memcpy(m_ram.data(), m_app.data(), std::min(m_app.size(), m_ram.size()));
    m_regs.clear();
    m_camDma = -1; m_camOn = false; m_dacDma[0] = DacDma(); m_dacDma[1] = DacDma();
    std::fill(m_ppuRam.begin(), m_ppuRam.end(), 0u);
    m_spu.reset();
    m_spu.mainVolumeScale = m_spi.empty() ? 1 : 8;
    m_spu.readWord = [this](uint32_t w) -> uint16_t {
        uint32_t a = w * 2;
        if (a + 2 > RAM_SIZE) return 0xffff;
        uint16_t v; std::memcpy(&v, &m_ram[a], 2); return v;
    };
    // The start-up check at 0x9a730 probes a part on the keypad/camera lines with a handshake
    // that isn't emulated; on the real board it passes, so make it return "present".
    static const uint32_t probe[4] = { 0xe92d4010u, 0xeb0230d5u, 0xe1a04000u, 0xebfffd76u };
    if (m_ram.size() > 0x9a740 && std::memcmp(&m_ram[0x9a730], probe, sizeof probe) == 0) {
        static const uint32_t ret1[2] = { 0xe3a00001u, 0xe12fff1eu };   // mov r0, #1; bx lr
        std::memcpy(&m_ram[0x9a730], ret1, sizeof ret1);
    }
    if (const char* pt = getenv("GPLPATCH")) {      // debugging: "addr=word,addr=word"
        std::string spec(pt);
        size_t i = 0;
        while (i < spec.size()) {
            size_t e = spec.find(',', i); if (e == std::string::npos) e = spec.size();
            std::string item = spec.substr(i, e - i);
            size_t q = item.find('=');
            if (q != std::string::npos) {
                uint32_t a = uint32_t(strtoul(item.substr(0, q).c_str(), nullptr, 16));
                uint32_t w = uint32_t(strtoul(item.substr(q + 1).c_str(), nullptr, 16));
                if (a + 4 <= RAM_SIZE) std::memcpy(&m_ram[a], &w, 4);
            }
            i = e + 1;
        }
    }
    m_cpu->reset();
    if (getenv("GPLBRK")) {
        m_cpu->hle_watch_pc = uint32_t(strtoul(getenv("GPLBRK"), nullptr, 16));
        m_cpu->hle_user = this;
        m_cpu->hle_hook = [](didj::ARM926* c, uint32_t pc, void* u) -> bool {
            auto* self = static_cast<GplCore*>(u);
            fprintf(stderr, "BRK %08x r0 %08x r1 %08x r2 %08x r3 %08x r4 %08x r5 %08x r6 %08x r7 %08x r8 %08x sp %08x lr %08x i%llu :", pc, c->r[0], c->r[1], c->r[2], c->r[3], c->r[4], c->r[5], c->r[6], c->r[7], c->r[8], c->r[13], c->r[14], (unsigned long long)c->insn_count);
            uint32_t m = getenv("GPLBRKMEM") ? uint32_t(strtoul(getenv("GPLBRKMEM"), nullptr, 16)) : c->r[0];
            for (int i = 0; i < 32; i++) fprintf(stderr, " %02x", self->read8(m + uint32_t(i)));
            fprintf(stderr, "\n  bt:");
            for (uint32_t fp = c->r[11], i = 0; i < 8 && fp > 8 && fp < 0x1000000; i++) { fprintf(stderr, " %08x", self->read32(fp)); fp = self->read32(fp - 4); }
            fprintf(stderr, "\n");
            return false;
        };
    }
    m_lastSync = m_cpu->insn_count;
    m_cpu->r[15] = 0;
    if (m_gpnv && m_pendingWall) setWallClock(m_pendingWall);
    if (m_gpnv && m_spi.size() >= 0x3000) {
        // the buttons on GPIO 0x38 / 0x39 / 0x3a / 0x3c read high until pressed; none of the
        // learning laptops' other lines are wired here
        for (int i = 0; i < 8; i++) { m_gpioLow[i] = 0; m_gpioPull[i] = 0; }
        m_gpioPull[3] = 0x1700u;
        m_i2c = I2cDev(); m_i2c.addr = 0x32;
        m_sccb = I2cDev(); m_sccb.addr = 0x80;
        m_adc[1] = 0x9000;      // battery (averaged *100/108: above 33000 is "full", below 32000 "low")
        std::memcpy(&m_ram[0x1f8000], &m_spi[0x800], 0x2800);
        m_cpu->r[15] = 0x1f8000;
    }
}

static uint32_t watchAddr()
{
    static uint32_t a = getenv("GPLWATCH") ? uint32_t(strtoul(getenv("GPLWATCH"), nullptr, 16)) : 0xffffffffu;
    return a;
}

uint8_t* GplCore::page_ptr(uint32_t pa)
{
    if ((pa >> 12) == (watchAddr() >> 12)) return nullptr;
    if (pa < RAM_SIZE) return m_ram.data() + (pa & ~0xfffu);
    if ((pa & 0xfff00000u) == 0xf8000000u) return m_sram.data() + (pa & 0xff000u);
    return nullptr;
}

static bool rwatch(uint32_t pa)
{
    static const bool on = getenv("GPLRWATCH") != nullptr;
    static const uint32_t a = on ? uint32_t(strtoul(getenv("GPLRWATCH"), nullptr, 16)) : 0;
    return on && pa - a < 0x100u;
}

uint32_t GplCore::read32(uint32_t pa)
{
    if (rwatch(pa)) fprintf(stderr, "RWATCH %08x pc %08x lr %08x\n", pa, m_cpu->r[15] - 8, m_cpu->r[14]);
    if (pa < RAM_SIZE) { uint32_t v; std::memcpy(&v, &m_ram[pa & ~3u], 4); return v; }
    if ((pa & 0xfff00000u) == 0xf8000000u) { uint32_t v; std::memcpy(&v, &m_sram[pa & 0xffffcu], 4); return v; }
    return ioRead(pa & ~3u);
}

void GplCore::write32(uint32_t pa, uint32_t v)
{
    if ((pa & ~3u) == (watchAddr() & ~3u) && v != m_lastWatch && (m_lastWatch = v, true)) fprintf(stderr, "WATCH w32 %08x = %08x pc %08x lr %08x i%llu\n", pa, v, m_cpu->r[15] - 8, m_cpu->r[14], (unsigned long long)m_cpu->insn_count);
    if (pa < RAM_SIZE) { std::memcpy(&m_ram[pa & ~3u], &v, 4); return; }
    if ((pa & 0xfff00000u) == 0xf8000000u) { std::memcpy(&m_sram[pa & 0xffffcu], &v, 4); return; }
    ioWrite(pa & ~3u, v, 0xffffffffu);
}
void GplCore::write16(uint32_t pa, uint16_t v)
{
    if ((pa & ~3u) == (watchAddr() & ~3u)) fprintf(stderr, "WATCH w16 %08x = %04x pc %08x lr %08x\n", pa, v, m_cpu->r[15] - 8, m_cpu->r[14]);
    if (pa < RAM_SIZE) { std::memcpy(&m_ram[pa & ~1u], &v, 2); return; }
    if ((pa & 0xfff00000u) == 0xf8000000u) { std::memcpy(&m_sram[pa & 0xffffeu], &v, 2); return; }
    int sh = (pa & 2) * 8;
    ioWrite(pa & ~3u, uint32_t(v) << sh, 0xffffu << sh);
}
void GplCore::write8(uint32_t pa, uint8_t v)
{
    if ((pa & ~3u) == (watchAddr() & ~3u)) fprintf(stderr, "WATCH w8 %08x = %02x pc %08x lr %08x i%llu\n", pa, v, m_cpu->r[15] - 8, m_cpu->r[14], (unsigned long long)m_cpu->insn_count);
    if (pa < RAM_SIZE) { m_ram[pa] = v; return; }
    if ((pa & 0xfff00000u) == 0xf8000000u) { m_sram[pa & 0xfffffu] = v; return; }
    int sh = (pa & 3) * 8;
    ioWrite(pa & ~3u, uint32_t(v) << sh, 0xffu << sh);
}

static int traceLeft()
{
    static int n = getenv("GPLTRACE") ? atoi(getenv("GPLTRACE")) : 0;
    return n > 0 ? n-- : 0;
}
static uint32_t s_lastTraceR = 0;

uint32_t GplCore::ioRead(uint32_t pa)
{
    if (m_gpnv && pa == 0xd0500140 && !m_lcdLog) return m_lcdCtrl;
    if (m_gpnv && (pa == 0xf60040acu || pa == 0xf60040b0u)) {
        // the divider: operation at a8, operands at a0 and a4, quotient at ac and remainder at b0
        // (4 / 5: the first operand times 65536, signed / unsigned; 6 / 7: whole numbers, signed / unsigned)
        const uint32_t op = m_regs[0xf60040a8u], a = m_regs[0xf60040a0u], b = m_regs[0xf60040a4u];
        if (!b) return pa == 0xf60040acu ? 0xffffffffu : a;
        int64_t n = op & 1 ? int64_t(a) : int64_t(int32_t(a));
        const int64_t d = op & 1 ? int64_t(b) : int64_t(int32_t(b));
        if ((op & 6) == 4) n *= 65536;
        return uint32_t(pa == 0xf60040acu ? n / d : n % d);
    }
    if (pa >= 0xd0400000u && pa < 0xd0402000u) return m_spu.read(pa - 0xd0400000u);
    if (pa >= 0xd0501000u && pa < 0xd0510000u) return m_ppuRam[(pa & 0xffff) >> 2];
    if (ioReads.size() < 20000) ioReads[pa]++;
    if (pa != s_lastTraceR && traceLeft()) {
        fprintf(stderr, "T R %08x @%08x = %08x lr %08x\n", pa, m_cpu->r[15] - 8, m_regs.count(pa) ? m_regs[pa] : 0, m_cpu->r[14]);
    }
    s_lastTraceR = pa;
    if ((pa & 0xffffff1fu) == 0xc0020010u && pa < 0xc00200e0u) syncPeripherals();   // timer counters
    if (m_gpnv && (pa & 0xffffff3fu) == 0xd0300000u) {
        // DMA control: bit 1 reads as "busy" while a paced transfer (sound DAC, camera) is still running
        int ch = int((pa >> 6) & 3);
        bool busy = m_camDma == ch || m_dacDma[0].ch == ch || m_dacDma[1].ch == ch;
        return ((m_regs.count(pa) ? m_regs[pa] : 0) & ~2u) | (busy ? 2u : 0u);
    }
    switch (pa) {
    case 0xd000003c: return 1;          // PLL / clock change done (polled after setting the clock)
    case 0xd0900140: return (m_regs.count(pa) ? m_regs[pa] : 0) | 0x8000;    // controller ready
    case 0xc0000000: case 0xc0000020: case 0xc0000040: case 0xc0000060:
    case 0xc0000080: case 0xc00000a0: case 0xc00000c0: case 0xc00000e0:
    {
        uint32_t v = gpioRead(int((pa >> 5) & 7));
        static const bool logGpio = getenv("GPLGPIO") != nullptr;
        if (logGpio) fprintf(stderr, "GPIO %08x = %08x pc %08x lr %08x\n", pa, v, m_cpu->r[15] - 8, m_cpu->r[14]);
        return v;
    }
    case 0xc00e01cc: return (m_regs.count(pa) ? m_regs[pa] : 0) & ~1u;       // USB PHY access done
    case 0xd0900000: return (m_regs.count(pa) ? m_regs[pa] : 0) & ~1u;       // start bit self-clears
    case 0xd0900150: {                  // NAND data port (one byte per read)
        if (m_nstatus) return 0xe0;     // ready, not write-protected
        if (!m_nid.empty()) { uint8_t b = m_nid.front(); m_nid.erase(m_nid.begin()); return b; }
        return m_nptr < m_nbuf.size() ? m_nbuf[m_nptr++] : 0xff;
    }
    case 0xd0900160: return 0;          // ECC: no errors
    case 0xd0100028: return pendingVector();
    case 0xd0500320: case 0xd0500324: case 0xd0500328: case 0xd050032c: case 0xd0500330:
        if (!m_spi.empty()) {
            // sprite geometry helper: four corners (centre origin, Y up) at 0x300-0x31c give the
            // sprite's centre (slots 1 / 2) and its transform words (slots 5-7; identity here)
            int xs[4], ys[4];
            for (int i = 0; i < 4; i++) { xs[i] = int32_t(m_regs[0xd0500300u + uint32_t(i) * 8]); ys[i] = int32_t(m_regs[0xd0500304u + uint32_t(i) * 8]); }
            int xmin = std::min({ xs[0], xs[1], xs[2], xs[3] }), xmax = std::max({ xs[0], xs[1], xs[2], xs[3] });
            int ymin = std::min({ ys[0], ys[1], ys[2], ys[3] }), ymax = std::max({ ys[0], ys[1], ys[2], ys[3] });
            if (pa == 0xd0500320) return uint32_t((xmin + xmax + 1) >> 1) & 0x3ff;
            if (pa == 0xd0500324) return uint32_t((ymin + ymax + 1) >> 1) & 0x3ff;
            return 0;
        }
        break;
    case 0xc00d0008: case 0xc00d0028:
        if (!m_spi.empty()) return ((m_regs.count(pa) ? m_regs[pa] : 0) & ~0x8000u) | (m_dacFifo[pa == 0xc00d0028].size() >= 16 ? 0x8000u : 0u);
        break;
    case 0xc00c000c: if (!m_spi.empty()) return ((m_regs.count(pa) ? m_regs[pa] : 0) & ~0xfu) | (adcAuto() ? 8u : 0u); break;
    case 0xc00c0010: if (!m_spi.empty()) return adcAuto() ? 0x200u : 0u; break;
    case 0xc008000c: if (!m_spi.empty()) return ((m_regs.count(pa) ? m_regs[pa] : 0) & ~7u) | uint32_t(std::min<size_t>(m_spiRx.size(), 7)); break;
    case 0xc0080010: if (!m_spi.empty()) { if (m_spiRx.empty()) return 0xff; uint8_t b = m_spiRx.front(); m_spiRx.erase(m_spiRx.begin()); return b; } break;
    case 0xd010002c: return 0;          // no FIQ
    case 0xc0080000:
        // GP327902: bit 15 tells the boot loader to load from the SPI flash rather than an SD card
        if (m_gpnv) return (m_regs.count(pa) ? m_regs[pa] : 0) | 0x8000;
        break;
    default: break;
    }
    auto it = m_regs.find(pa);
    uint32_t v = it == m_regs.end() ? 0 : it->second;
    return v;
}

void GplCore::ioWrite(uint32_t pa, uint32_t v, uint32_t mask)
{
    if (m_gpnv && (pa == 0xd050016c || pa == 0xd0500140) && !m_lcdLog) {
        // the panel's byte port and strobe: the firmware pushes every pixel through these, so skip the
        // general register bookkeeping
        if (pa == 0xd050016c) { m_lcd.data = uint8_t(v & mask); return; }
        m_lcdCtrl = (m_lcdCtrl & ~mask) | (v & mask);
        if (v & mask & 0x80) lcdByte(m_lcd.data, (v & 0x20) != 0);
        return;
    }
    if (m_gpnv && (pa & 0xffffff00u) == 0xd0300000u && getenv("GPLDACDMA") && ((pa >> 6) & 3) == uint32_t(atoi(getenv("GPLDACDMA")))) fprintf(stderr, "DW %02x = %08x f%llu dac%d left %u pc %08x lr %08x st %x\n", pa & 0xff, v & mask, (unsigned long long)m_frame, m_dacDma[0].ch, m_dacDma[0].left, m_cpu->r[15] - 8, m_cpu->r[14], m_regs[0xd03001fc]);
    if (pa >= 0xd0400000u && pa < 0xd0402000u) {
        uint32_t off = pa - 0xd0400000u;
        uint32_t old = m_spu.read(off);
        m_spu.write(off, (old & ~mask) | (v & mask));
        return;
    }
    if (pa >= 0xd0501000u && pa < 0xd0510000u) { uint32_t& r = m_ppuRam[(pa & 0xffff) >> 2]; r = (r & ~mask) | (v & mask); return; }
    if (ioWrites.size() < 20000) ioWrites[pa]++;
    s_lastTraceR = 0;
    if (m_gpnv && (pa == 0xd0500140 || pa == 0xd050016c || pa == 0xd05001e0 || pa == 0xd05001f0) && getenv("GPLLCD"))
        fprintf(stderr, "LCD %08x = %08x/%08x pc %08x f%llu\n", pa, v, mask, m_cpu->r[15] - 8, (unsigned long long)m_frame);
    if (m_gpnv && pa == 0xd050016c) m_lcd.data = uint8_t(v & mask);
    if (m_gpnv && pa == 0xd0500140 && (v & mask & 0x80)) lcdByte(m_lcd.data, (v & 0x20) != 0);   // bit 7 sends the byte, bit 5: data (else command)
    if (pa == 0xc0060000 && (mask & 0xff)) {                           // debug UART
        static const bool show = getenv("GPLUART") != nullptr;
        if (show) fputc(int(v & 0xff), stderr);
    }
    if (traceLeft()) fprintf(stderr, "T W %08x @%08x = %08x/%08x\n", pa, m_cpu->r[15] - 8, v, mask);
    if ((pa & 0xffffff00u) == 0xc0030000u && pa < 0xc003000cu) {     // time bases: bit 15 is write-1-to-clear
        uint32_t& r = m_regs[pa];
        uint32_t nv = (r & ~mask) | (v & mask);
        uint32_t flag = (r & 0x8000) && !(v & mask & 0x8000) ? 0x8000 : 0;
        r = (nv & ~0x8000u) | flag;
        bool any = false;
        for (int n = 0; n < 3; n++) { uint32_t q = m_regs[0xc0030000u + uint32_t(n) * 4]; if ((q & 0xc000) == 0xc000) any = true; }
        setIrq(2, any);
        return;
    }
    if (pa == 0xc0040054 || pa == 0xc0040058) {
        uint32_t& r = m_regs[pa];
        if (pa == 0xc0040054) r &= ~(v & mask); else r = (r & ~mask) | (v & mask);
        setIrq(1, (m_regs[0xc0040054] & m_regs[0xc0040058]) != 0);
        return;
    }
    if (m_gpnv && pa == 0xd060007c) {                                  // scaler status: write 1 to clear
        m_regs[pa] &= ~(v & mask);
        setIrq(22, (m_regs[pa] & 1) != 0);
        return;
    }
    if (m_gpnv && pa == 0xd0600000) {                                  // scaler control: bit 8 starts a job
        uint32_t& r = m_regs[pa];
        r = (r & ~mask) | (v & mask);
        if (r & 0x100) { r &= ~0x100u; scalerRun(); }
        return;
    }
    if (m_gpnv && (pa & 0xffffff3fu) == 0xd0300004u) {
        // a new source written while a sound transfer runs is the next block: the channel moves on to it
        int ch = int((pa >> 6) & 3);
        for (auto& d : m_dacDma) if (d.ch == ch) d.next = true;
    }
    if (pa == 0xd03001fc) {                                             // DMA status: write 1 to clear
        m_regs[pa] &= ~(v & mask);
        setIrq(24, (m_regs[pa] & 0xff) != 0);
        return;
    }
    if (pa >= 0xd0300000 && pa < 0xd0300100 && (pa & 0x3f) == 0) {    // DMA channel control
        uint32_t& r = m_regs[pa];
        r = (r & ~mask) | (v & mask);
        if (r & 1) dmaRun(int((pa >> 6) & 3));
        return;
    }
    if (pa == 0xd050018c) { m_regs[pa] &= ~(v & mask); ppuIrq(); return; }   // PPU IRQ status: write 1 to clear
    if (pa == 0xd0500188) { m_regs[pa] = (m_regs[pa] & ~mask) | (v & mask); ppuIrq(); return; }
    if (pa == 0xd05001c8) {                                             // PPU video DMA into PPU RAM:
        m_regs[pa] = (m_regs[pa] & ~mask) | (v & mask);                 // 16-bit units, one per 32-bit slot
        uint32_t src = m_regs[0xd05001c0], dst = m_regs[0xd05001c4] & 0xfffc, count = m_regs[pa] & 0xffff;
        uint32_t n = count >= 0x800 ? count : count + 1;
        if (getenv("GPLDBG")) fprintf(stderr, "PPUDMA %08x -> %04x x%u\n", src, dst, n);
        for (uint32_t i = 0; i < n; i++) m_ppuRam[((dst + i * 4) & 0xffff) >> 2] = read16(src + i * 2);
        m_regs[0xd050018c] |= 4;
        ppuIrq();
        return;
    }
    if (pa == 0xd05001f0 && (v & mask & 1)) {                           // PPU_GO: render a frame into the frame buffer
        if (getenv("GPLDBG")) fprintf(stderr, "PPU_GO fb %08x\n", m_regs[0xd05001e0]);
        ppuRender();
        m_regs[0xd050018c] |= 0x4000;
        ppuIrq();
        return;
    }
    if (!m_spi.empty() && pa == 0xc00c000c) {                          // ADC sample FIFO: bit 15 flag (w1c), 14 its IRQ
        uint32_t& r = m_regs[pa];
        uint32_t clr = v & mask & 0x8000;
        r = ((r & ~mask) | (v & mask & ~0x8000u)) | (r & 0x8000);
        r &= ~clr;
        adcFifoIrq();
        return;
    }
    if (pa == 0xc00c0004) {                                             // SAR ADC manual conversion
        uint32_t& r = m_regs[pa];
        if (!m_spi.empty()) {                                           // GPL32612: bit 15 (done) is write-1-to-clear
            uint32_t clr = v & mask & 0x8000;
            r = ((r & ~mask) | (v & mask & ~0x8000u)) | (r & 0x8000);
            r &= ~clr;
            if (clr) setIrq(29, false);
        } else
        r = (r & ~mask) | (v & mask);
        if ((v & mask & 0x40) && (r & 0x4000)) {
            int ch = int(r & 7);
            m_regs[0xc00c0008] = m_adc[ch];
            r = (r & ~0x70u) | 0x8000 | 0x80;
            setIrq(29, (m_regs[0xc00c0000] & (m_spi.empty() ? 0x4000u : 0x4400u)) != 0);   // the GPL32612 enables it with bit 10
            if (getenv("GPLADC")) fprintf(stderr, "ADC ch%d -> %03x\n", ch, m_adc[ch]);
        }
        return;
    }
    if (pa == 0xc00c0000) {
        uint32_t& r = m_regs[pa];
        r = (r & ~mask) | (v & mask);
        if (v & mask & 0x8000) { m_regs[0xc00c0004] &= ~0x8000u; r &= ~0x8000u; }
        setIrq(29, (r & (m_spi.empty() ? 0x4000u : 0x4400u)) && (m_regs[0xc00c0004] & 0x8000));
        return;
    }
    if (pa == 0xc00a0014) { m_regs[pa] &= ~(v & mask); return; }       // SD status: write 1 to clear
    if (pa == 0xc00a0008 && (v & mask & 0x80)) {                        // SD command start: no card, so
        m_regs[pa] = (m_regs[pa] & ~mask) | (v & mask);                 // it completes with a timeout
        m_regs[0xc00a0014] = (m_regs[0xc00a0014] & ~1u) | 0x40 | 0x10 | (m_spi.empty() ? 0u : 0x100u);  // 0x100: command done
        return;
    }
    if ((pa & 0xffffff1fu) == 0xc0020000u && pa < 0xc00200e0u) {      // timer control: bit 15 write-1-to-clear
        uint32_t& r = m_regs[pa];
        uint32_t nv = (r & ~mask) | (v & mask);
        uint32_t flag = (r & 0x8000) && !(v & mask & 0x8000) ? 0x8000 : 0;
        r = (nv & ~0x8000u) | flag;
        updateTimerIrqs();
        return;
    }
    if (!m_spi.empty() && (pa == 0xc00d0004 || pa == 0xc00d0024)) {
        auto& f = m_dacFifo[pa == 0xc00d0024];
        if (f.size() < 16) f.push_back(int16_t(v & 0xffff));
        dacIrq();
        return;
    }
    if (!m_spi.empty() && (pa == 0xc00d0000 || pa == 0xc00d0020)) {
        uint32_t& r = m_regs[pa];
        uint32_t clr = v & mask & 0x8000;
        r = ((r & ~mask) | (v & mask & ~0x8000u)) | (r & 0x8000);
        r &= ~clr;
        dacIrq();
        return;
    }
    if (!m_spi.empty() && pa == 0xc0080008) { m_spiRx.push_back(spiXfer(uint8_t(v & mask))); if (m_spiRx.size() > 64) m_spiRx.erase(m_spiRx.begin()); return; }
    uint32_t& r = m_regs[pa];
    r = (r & ~mask) | (v & mask);
    if (m_gpnv && (pa == 0xc0000044 || pa == 0xc0000048 || pa == 0xc00000c4 || pa == 0xc00000c8)) i2cLines();
    if (m_gpnv && pa == 0xc0090000 && (v & mask & 1)) rtcMacro();
    if (!m_spi.empty() && !m_gpnv && (pa == 0xc00000a4 || pa == 0xc00000a8)) mouseGpio(m_regs[0xc00000a4], m_regs[0xc00000a8]);
    if (!m_spi.empty() && pa == 0xc00000a4) {        // flash chip select
        bool cs = !(r & 2);
        if (cs != m_spiCs) {
            if (!cs && m_gpnv) spiEnd();
            m_spiCs = cs; m_spiCmd.clear();
        }
    }
    if (pa == 0xd0100030 || pa == 0xd0100038) updateIrq();
    switch (pa) {
    case 0xd0900000: if (r & 1) nandDma(); break;
    case 0xd0900144: nandCommand(uint8_t(r)); break;
    case 0xd0900148: m_ncol = r; m_nptr = r < 2112 ? r : 0; break;
    case 0xd090014c: m_nrow = r; break;
    default: break;
    }
}

// A SPI NOR flash: 9f id, 05 status (never busy), 03 read, 0b fast read; writes are ignored.
uint8_t GplCore::spiXfer(uint8_t tx)
{
    static const bool log = getenv("GPLSPI") != nullptr;
    if (m_spiCmd.size() < 8) m_spiCmd.push_back(tx);
    const uint8_t cmd = m_spiCmd[0];
    const size_t n = m_spiCmd.size();
    uint8_t rx = 0xff;
    switch (cmd) {
    case 0x9f: { static const uint8_t id[3] = { 0xc2, 0x20, 0x17 }; rx = n >= 2 && n <= 4 ? id[n - 2] : 0xff; break; }
    case 0x05: rx = m_spiWel ? 0x02 : 0x00; break;      // status: never busy; write enable latch
    case 0x06: m_spiWel = true; break;
    case 0x04: m_spiWel = false; break;
    case 0x02:                                           // page program (bits can only go 1 -> 0)
        if (!m_gpnv) break;
        if (n == 4) m_spiAddr = uint32_t(m_spiCmd[1]) << 16 | uint32_t(m_spiCmd[2]) << 8 | m_spiCmd[3];
        else if (n >= 5 && m_spiWel) {
            if (m_spiAddr < m_spi.size()) { m_spi[m_spiAddr] &= tx; m_flashDirty = true; }
            m_spiAddr = (m_spiAddr & ~0xffu) | ((m_spiAddr + 1) & 0xffu);
        }
        break;
    case 0x03: case 0x0b: {
        const size_t hdr = cmd == 0x03 ? 4 : 5;
        if (n == 4) { m_spiAddr = uint32_t(m_spiCmd[1]) << 16 | uint32_t(m_spiCmd[2]) << 8 | m_spiCmd[3]; if (log) fprintf(stderr, "SPI read %06x f%llu lr %08x\n", m_spiAddr, (unsigned long long)m_frame, m_cpu->r[14]); }
        if (n >= hdr + 1 || (n == 8)) { rx = m_spiAddr < m_spi.size() ? m_spi[m_spiAddr] : 0xff; m_spiAddr++; }
        break;
    }
    default: break;
    }
    if (log && n == 1) fprintf(stderr, "SPI cmd %02x pc %08x\n", tx, m_cpu->r[15] - 8);
    return rx;
}

void GplCore::rtcMacro()
{
    uint32_t a = m_regs[0xc0090008];
    unsigned r = (a >> 3) & 15;
    if (a & 1) {
        uint8_t v = uint8_t(m_regs[0xc009000c]);
        if (r == 9) m_rtc[9] &= uint8_t(~v);       // acknowledge
        else m_rtc[r] = v;
        if (getenv("GPLRTC")) fprintf(stderr, "RTC w%u = %02x f%llu\n", r, v, (unsigned long long)m_frame);
    } else {
        m_regs[0xc0090010] = m_rtc[r];
    }
    setIrq(3, (m_rtc[9] & m_rtc[10]) != 0);
}

void GplCore::rtcSecond()
{
    // status: bit 0 a second, 1 a minute, 2 an hour, 5 a new day (the one the firmware enables, to turn
    // its calendar over)
    uint8_t* t = m_rtc;
    t[9] |= 0x01;
    if (++t[0] >= 60) { t[0] = 0; t[9] |= 0x02; if (++t[1] >= 60) { t[1] = 0; t[9] |= 0x04; if (++t[2] >= 24) { t[2] = 0;
        unsigned d = (t[3] | (t[4] & 15) << 8) + 1; t[3] = uint8_t(d); t[4] = uint8_t((d >> 8) & 15); t[9] |= 0x20; } } }
    setIrq(3, (t[9] & t[10]) != 0);
}

void GplCore::setWallClock(int64_t localSeconds)
{
    if (!m_gpnv) return;
    int64_t days = localSeconds / 86400, secs = localSeconds % 86400;
    // the day count: 366 is 2024-01-01, so day 0 is 2022-12-31 (19357 days after 1970-01-01)
    int64_t d = days - 19357;
    if (d < 0) d = 0;
    m_rtc[0] = uint8_t(secs % 60); m_rtc[1] = uint8_t(secs / 60 % 60); m_rtc[2] = uint8_t(secs / 3600);
    m_rtc[3] = uint8_t(d); m_rtc[4] = uint8_t((d >> 8) & 15);
    // a clock that kept running on its battery: set (control 0x18) with the new-day interrupt on, as the
    // firmware leaves it once the date has been entered
    m_rtc[8] = 0x18; m_rtc[10] = 0x20;
}

// ---- GP327902 camera (GC6133 over SPI0) ----
void GplCore::cameraFrame(const uint32_t* argb, int w, int h)
{
    // fit the picture to the 240 x 240 the firmware asks of the sensor, cropping the longer side
    m_camImg.resize(size_t(CAM_W) * CAM_H);
    float sx = float(w) / CAM_W, sy = float(h) / CAM_H, s = std::min(sx, sy);
    float ox = (float(w) - s * CAM_W) / 2, oy = (float(h) - s * CAM_H) / 2;
    for (int y = 0; y < CAM_H; y++) {
        int yy = std::min(h - 1, int(oy + (float(y) + 0.5f) * s));
        const uint32_t* row = argb + size_t(yy) * size_t(w);
        for (int x = 0; x < CAM_W; x++) {
            uint32_t p = row[std::min(w - 1, int(ox + (float(x) + 0.5f) * s))];
            m_camImg[size_t(y) * CAM_W + size_t(x)] = uint16_t(((p >> 8) & 0xf800) | ((p >> 5) & 0x07e0) | ((p >> 3) & 0x001f));
        }
    }
}

void GplCore::camBuild()
{
    // the picture size comes from the sensor's own registers: 240 x 240 for photos and the arcade's camera
    // game, 128 x 128 for the monster hunt (whose buffers are only that big)
    int W = m_sccb.regs[0x3b] << 8 | m_sccb.regs[0x3c], H = m_sccb.regs[0x3d] << 8 | m_sccb.regs[0x3e];
    if (W < 16 || W > CAM_W || H < 16 || H > 320) { W = CAM_W; H = CAM_H; }
    m_camStream.clear();
    m_camStream.reserve(size_t(W) * size_t(H) * 2 + size_t(H) * 6 + 16);
    const uint8_t start[8] = { 0xff, 0xff, 0xff, 0x01, 0, 0, 0, 0 };
    m_camStream.insert(m_camStream.end(), start, start + 8);
    for (int y = 0; y < H; y++) {
        const uint8_t line[6] = { 0xff, 0xff, 0xff, 0x40, uint8_t(y), uint8_t(y >> 8) };
        m_camStream.insert(m_camStream.end(), line, line + 6);
        for (int x = 0; x < W; x++) {
            uint16_t p;
            if (!m_camImg.empty()) p = m_camImg[size_t(y * CAM_H / H) * CAM_W + size_t(x * CAM_W / W)];
            else {
                // no camera: colour bars with a bar of white sweeping down
                static const uint16_t bars[8] = { 0xffff, 0xffe0, 0x07ff, 0x07e0, 0xf81f, 0xf800, 0x001f, 0x0000 };
                p = bars[x * 8 / W];
                if (std::abs(y - int(m_camFrames * 6 % H)) < H / 40) p = 0xffff;
            }
            // the firmware's pictures are BGR565 (the panel runs with MADCTL BGR), sent low byte first
            // (it stores them as little-endian halfwords); never FF FF FF in a row
            p = uint16_t((p >> 11) | (p & 0x07e0) | (p << 11));
            uint8_t hi = uint8_t(p >> 8), lo = uint8_t(p);
            if (hi == 0xff && lo == 0xff) lo = 0xdf;
            m_camStream.push_back(lo); m_camStream.push_back(hi);
        }
    }
    const uint8_t end[4] = { 0xff, 0xff, 0xff, 0x00 };
    m_camStream.insert(m_camStream.end(), end, end + 4);
    // the gap before the next frame
    m_camStream.insert(m_camStream.end(), 64, 0x00);
    m_camPos = 0;
    m_camFrames++;
}

uint8_t GplCore::camByte()
{
    if (m_camPos >= m_camStream.size()) camBuild();
    return m_camStream[m_camPos++];
}

// The image scaler (d0600000): reads a packed RGB565 picture at 0x28, resamples it to (0x08+1)x(0x0c+1)
// with 16.16 steps in 0x10/0x14 starting at 0x18/0x1c, and writes it to 0x34. Done sets 0x7c bits 0-1 (bit 0 alone means
// "strip done, continue") and,
// with control bit 11, vector 22. The camera uses it to shrink each 240-wide frame for the 128x128 screen.
void GplCore::scalerRun()
{
    auto R = [&](uint32_t o) { return m_regs.count(0xd0600000u + o) ? m_regs[0xd0600000u + o] : 0u; };
    uint32_t inW = (R(0x20) & 0x1fff) + 1, inH = (R(0x24) & 0x1fff) + 1;
    uint32_t outW = (R(0x08) & 0x1fff) + 1, outH = (R(0x0c) & 0x1fff) + 1;
    uint32_t sx = R(0x10), sy = R(0x14), ox = R(0x18), oy = R(0x1c);
    uint32_t src = R(0x28), dst = R(0x34);
    uint32_t stride = R(0x70) ? R(0x70) : inW * 2;
    if (getenv("GPLSCL")) fprintf(stderr, "SCALER pc %08x lr %08x f%llu %ux%u -> %ux%u step %x/%x src %x dst %x ctrl %x\n", m_cpu->r[15], m_cpu->r[14], (unsigned long long)m_frame, inW, inH, outW, outH, sx, sy, src, dst, R(0));
    if (src && dst && outW <= 2048 && outH <= 2048) {
        for (uint32_t y = 0; y < outH; y++) {
            uint32_t iy = std::min(inH - 1, uint32_t((uint64_t(y) * sy + oy) >> 16));
            for (uint32_t x = 0; x < outW; x++) {
                uint32_t ix = std::min(inW - 1, uint32_t((uint64_t(x) * sx + ox) >> 16));
                write16(dst + (y * outW + x) * 2, read16(src + iy * stride + ix * 2));
            }
        }
    }
    m_regs[0xd060007c] |= 3;                                           // bit 0 interrupt, bit 1 whole picture done
    if (m_regs[0xd0600000] & 0x800) setIrq(22, true);
}

// the sensor only sends once the firmware switches its output on, its last step after setting it up; the
// firmware starts listening well before that, so bytes sent early would fill its buffers out of step
void GplCore::camSensorWrite(uint8_t reg, uint8_t v)
{
    bool on = m_camOn;
    if (reg == 0xfe && (v & 0x80)) on = false;                  // reset
    else if (reg == 0xf1 && v == 0) on = false;                 // pads off
    else if (reg == 0x01 && m_sccb.regs[0xfe] == 2) on = (v & 3) == 3;
    if (on && !m_camOn) { m_camStream.clear(); m_camPos = 0; }  // starts with a whole picture
    m_camOn = on;
}

void GplCore::camDmaDone()
{
    int ch = m_camDma;
    m_camDma = -1;
    uint32_t base = 0xd0300000u + uint32_t(ch) * 0x40;
    uint32_t ctrl = m_regs[base], dst = m_regs[base + 8], cnt = m_regs[base + 0xc];
    if (getenv("GPLCAM")) fprintf(stderr, "CAM dma%d done ctrl %08x f%llu\n", ch, ctrl, (unsigned long long)m_frame);
    if (!(ctrl & 1)) return;   // cancelled
    // this chunk goes where the destination pointed when it started; while it ran the firmware already
    // wrote the next buffer's address, which the channel carries on into (double buffering)
    uint32_t d = m_camDst;
    for (uint32_t i = 0; i < cnt; i++) { write8(d, camByte()); if (!(ctrl & 0x40)) d++; }
    m_regs[0xd03001fc] |= 1u << ch;
    setIrq(24, true);
    // it stops when the firmware clears bit 0 or takes the SPI port out of camera mode
    if (m_regs[0xc0080000] & 0x100) {
        m_camDma = ch;
        m_camDst = dst;
        m_camDmaLeft = int64_t(uint64_t(cnt) * m_cpuHz / camRate());
    } else {
        m_regs[base] &= ~1u;
    }
}

// GP327902: chip select went high, so an erase command finishes (program and the latches act as they go)
void GplCore::spiEnd()
{
    if (m_spiCmd.empty()) return;
    uint8_t cmd = m_spiCmd[0];
    uint32_t size = cmd == 0x20 ? 0x1000u : cmd == 0x52 ? 0x8000u : cmd == 0xd8 ? 0x10000u : 0;
    if (size && m_spiCmd.size() >= 4 && m_spiWel) {
        uint32_t a = (uint32_t(m_spiCmd[1]) << 16 | uint32_t(m_spiCmd[2]) << 8 | m_spiCmd[3]) & ~(size - 1);
        if (a + size <= m_spi.size() && a >= 0x3000u) { std::fill(m_spi.begin() + long(a), m_spi.begin() + long(a + size), 0xff); m_flashDirty = true; }
    }
    if ((cmd == 0x60 || cmd == 0xc7) && m_spiWel) {
        // chip erase: keep the boot loader and the program, the firmware can't mean those
        if (getenv("GPLSPI")) fprintf(stderr, "SPI chip erase ignored\n");
    }
    if (cmd == 0x02 || size || cmd == 0x60 || cmd == 0xc7) m_spiWel = false;
}

bool GplCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (!m_gpnv || drive != 0) { error = "No drives"; return false; }
    // the toy's own flash as it was last saved (settings, progress, photos); none yet = factory state
    FILE* f = fopen(path.c_str(), "rb");
    if (!f) return true;
    std::vector<uint8_t> d(m_spi.size());
    size_t got = fread(d.data(), 1, d.size(), f);
    fclose(f);
    if (got == d.size() && !std::memcmp(d.data(), "GPNV", 4)) { m_spi.swap(d); m_flashDirty = false; }
    return true;
}

bool GplCore::mediaSave(int drive, const std::string& path)
{
    if (!m_gpnv || drive != 0 || !m_flashDirty) return false;
    std::string tmp = path + ".tmp";
    FILE* f = fopen(tmp.c_str(), "wb");
    if (!f) return false;
    bool ok = fwrite(m_spi.data(), 1, m_spi.size(), f) == m_spi.size();
    ok = fclose(f) == 0 && ok;
    if (ok) ok = rename(tmp.c_str(), path.c_str()) == 0;
    if (ok) m_flashDirty = false;
    return ok;
}

// The controller has a command latch (0x144), column/row address latches (0x148/0x14c),
// a byte data port (0x150) and a DMA engine (0x000 start, 0x004 SDRAM address, 0x008 length).
void GplCore::nandCommand(uint8_t cmd)
{
    static constexpr uint32_t PAGE = 2112;
    m_nstatus = false;
    switch (cmd) {
    case 0xff: m_nid.clear(); break;                                   // reset
    case 0x70: m_nstatus = true; break;                                // read status
    case 0x90: m_nid = { 0x98, 0xd1, 0x90, 0x15, 0x76 }; break;        // TC58NVG0S3E id
    case 0x00: m_nid.clear(); break;                                   // read, 1st cycle
    case 0x30: {                                                        // read, 2nd cycle
        size_t off = size_t(m_nrow) * PAGE;
        if (off + PAGE <= m_nand.size()) std::memcpy(m_nbuf.data(), &m_nand[off], PAGE);
        else std::fill(m_nbuf.begin(), m_nbuf.end(), 0xff);
        m_nptr = m_ncol < PAGE ? m_ncol : 0;
        break;
    }
    case 0x60: break;                                                   // erase setup
    case 0xd0: {                                                        // erase confirm (row in 0x148)
        size_t off = size_t(m_ncol & ~63u) * PAGE;
        if (off + PAGE * 64 <= m_nand.size()) std::fill(m_nand.begin() + long(off), m_nand.begin() + long(off + PAGE * 64), 0xff);
        break;
    }
    case 0x80: std::fill(m_nbuf.begin(), m_nbuf.end(), 0xff); m_nptr = 0; break;
    case 0x10: {                                                        // program confirm
        size_t off = size_t(m_nrow) * PAGE;
        if (off + PAGE <= m_nand.size()) for (uint32_t i = 0; i < PAGE; i++) m_nand[off + i] &= m_nbuf[i];
        break;
    }
    default: break;
    }
    m_ncmd = cmd;
}

// System DMA, 4 channels at 0xd0300000 + n*0x40: +0 control, +4 source, +8 destination,
// +0xc count. Control bit 0 starts; bit 8 selects 32-bit units; bit 7 holds the source
// address (fills). Completion sets status bit n at 0xd03001fc and raises vector 24.
// Buttons. The direction pad, A, B, L and R go through an encoder that puts a 6-bit code on
// pins 0x21-0x23 (low bits) and 0x56-0x58 (high bits); the application turns the code into
// key bits with a 64-entry table (code 1 = up, 2 = down, 3 = left, 4 = right, 5 = B, 6 = R,
// 7 = A, 8 = L, higher codes = pairs). MENU, VOL+ and VOL- have their own pins, active low.
uint32_t GplCore::keypadLines(int port) const
{
    if (!m_spi.empty()) {
        // keyboard matrix: the scan selects one row pin at a time (its direction bit set, output 1;
        // pins are numbered 16 to a port) and reads the columns on port 1
        static const uint8_t rowPin[8] = { 0x79, 0x56, 0x7b, 0x7c, 0x7d, 0x14, 0x65, 0x66 };
        if (port != 1) return 0;
        uint32_t cols = 0;
        if (getenv("GPLKBD")) { static int n = 0; if (n++ < 40) { fprintf(stderr, "kbd read:"); for (int r = 0; r < 8; r++) { int p = rowPin[r] >> 4; uint32_t base = 0xc0000000u + uint32_t(p) * 0x20; auto d = m_regs.find(base + 8); auto o = m_regs.find(base + 4); auto c = m_regs.find(base + 0xc); fprintf(stderr, " r%d d%d o%d c%d", r, d != m_regs.end() ? int(d->second >> (rowPin[r] & 15) & 1) : -1, o != m_regs.end() ? int(o->second >> (rowPin[r] & 15) & 1) : -1, c != m_regs.end() ? int(c->second >> (rowPin[r] & 15) & 1) : -1); } fprintf(stderr, " pc %08x\n", m_cpu->r[15]); } }
        for (int r = 0; r < 8; r++) {
            int p = rowPin[r] >> 4; uint32_t bit = 1u << (rowPin[r] & 15);
            uint32_t base = 0xc0000000u + uint32_t(p) * 0x20;
            auto d = m_regs.find(base + 8);
            if (d != m_regs.end() && (d->second & bit)) cols |= m_kbd[r];
        }
        return cols;
    }
    // application key bits for each PocketPlug input bit (see the MachineDef)
    static const uint32_t keyBit[8] = { 0x001, 0x020, 0x002, 0x040, 0x400, 0x200, 0x800, 0x080 };
    static const uint16_t codeTable[53] = {
        0x000, 0x001, 0x020, 0x002, 0x040, 0x200, 0x080, 0x400, 0x800, 0x003, 0x041, 0x201,
        0x081, 0x401, 0x801, 0x022, 0x060, 0x220, 0x0a0, 0x420, 0x820, 0x202, 0x082, 0x402,
        0x802, 0x240, 0x0c0, 0x440, 0x840, 0x600, 0xa00, 0x480, 0x880, 0x203, 0x083, 0x403,
        0x803, 0x241, 0x0c1, 0x441, 0x841, 0x222, 0x0a2, 0x422, 0x822, 0x260, 0x0e0, 0x460,
        0x860, 0x603, 0xa03, 0x622, 0xa22 };
    uint32_t want = 0;
    for (int i = 0; i < 8; i++) if (m_keys & (1u << i)) want |= keyBit[i];
    int code = 0;
    if (want) {
        int best = 0, bestBits = 0;
        for (int c = 1; c < 53; c++) {
            if ((codeTable[c] & ~want) != 0) continue;
            int bits = __builtin_popcount(codeTable[c]);
            if (bits > bestBits) { best = c; bestBits = bits; }
        }
        code = best;
    }
    if (port == 2) return uint32_t(code & 7) << 1;
    if (port == 5) return uint32_t((code >> 3) & 7) << 6;
    return 0;
}

// GPIO ports at 0xc0000000 + n*0x20: +0 input, +4 output data, +8 direction (1 = output).
// Input pins idle high (pull-ups); m_gpioLow[n] holds pins pulled low from outside.
void GplCore::lcdByte(uint8_t b, bool data)
{
    auto& l = m_lcd;
    if (!data) {
        l.cmd = b; l.nargs = 0; l.half = 0;
        if (b == 0x2c) { l.x = l.xs; l.y = l.ys; static const bool cnt = getenv("GPLLCDCNT") != nullptr; if (cnt) fprintf(stderr, "RAMWR f%llu win %d-%d x %d-%d px %u\n", (unsigned long long)m_frame, l.xs, l.xe, l.ys, l.ye, l.npx); l.npx = 0; }
        return;
    }
    switch (l.cmd) {
    case 0x2a: case 0x2b:                       // column / row address set: start, end (16-bit, high first)
        if (l.nargs < 4) l.args[l.nargs++] = b;
        if (l.nargs == 4) {
            uint16_t s0 = uint16_t(l.args[0] << 8 | l.args[1]), e0 = uint16_t(l.args[2] << 8 | l.args[3]);
            if (l.cmd == 0x2a) { l.xs = std::min<uint16_t>(s0, 131); l.xe = std::min<uint16_t>(e0, 131); }
            else { l.ys = std::min<uint16_t>(s0, 161); l.ye = std::min<uint16_t>(e0, 161); }
        }
        break;
    case 0x36: l.madctl = b; break;
    case 0x2c: case 0x3c:                       // memory write (continue): RGB565, high byte first
        if (!l.half) { l.hi = b; l.half = 1; break; }
        l.half = 0;
        l.npx++;
        if (l.x < 132 && l.y < 162) l.ram[l.y * 132 + l.x] = uint16_t(l.hi << 8 | b);
        if (++l.x > l.xe) { l.x = l.xs; if (++l.y > l.ye) l.y = l.ys; }
        break;
    default: break;
    }
}

// The panel shows columns 2-129 and rows 3-130 of its memory (the firmware's window); with MADCTL's BGR bit
// the 565 word is blue-green-red.
void GplCore::lcdShow()
{
    if (const uint32_t at = m_spi.size() == 0x400000 ? m_regs[0xd050033c] : 0) {     // the Fairilu camera's panel is fed from a picture in memory
        if (at + 0x8000 <= RAM_SIZE)
            for (uint32_t i = 0; i < 128 * 128; i++) {
                const uint32_t p = m_ram[at + i * 2] | uint32_t(m_ram[at + i * 2 + 1]) << 8, a = p >> 11, g = p >> 5 & 63, c = p & 31;
                m_fb[i] = 0xff000000u | (a << 3 | a >> 2) << 16 | (g << 2 | g >> 4) << 8 | (c << 3 | c >> 2);
            }
        return;
    }
    bool bgr = (m_lcd.madctl & 8) != 0;
    for (int y = 0; y < 128; y++)
        for (int x = 0; x < 128; x++) {
            uint16_t p = m_lcd.ram[(y + 3) * 132 + x + 2];
            uint32_t a = (p >> 11) & 31, g = (p >> 5) & 63, c = p & 31;
            uint32_t r = bgr ? c : a, bl = bgr ? a : c;
            m_fb[size_t(y) * 128 + size_t(x)] = 0xff000000u | (((r << 3) | (r >> 2)) << 16) | (((g << 2) | (g >> 4)) << 8) | ((bl << 3) | (bl >> 2));
        }
}

uint8_t GplCore::i2cReadReg(uint8_t r)
{
    r &= 0x7f;
    if (r == 0x0f) return 0x11;                     // WHO_AM_I: SC7A20
    if (r == 0x27) return 0x0f;                     // STATUS: new X / Y / Z data
    if (r >= 0x28 && r <= 0x2d) {
        // 12-bit left-justified, +-2 g: 1 g = 0x4000
        float g = r < 0x2a ? m_tiltX : r < 0x2c ? m_tiltY : m_tiltZ;
        int v = int(g * 16384.0f);
        v = std::max(-32768, std::min(32767, v)) & 0xfff0;
        return uint8_t((r & 1) ? (v >> 8) : v);
    }
    return m_i2c.regs[r];
}

// The master's lines: an output pin drives its data bit, an input pin floats high (pulled up) unless the
// device holds SDA low.
void GplCore::i2cLines()
{
    {
        uint32_t dir = m_regs[0xc0000048], out = m_regs[0xc0000044];
        i2cBus(m_i2c, (dir & 0x40) ? uint8_t((out >> 6) & 1) : 1, (dir & 0x80) ? uint8_t((out >> 7) & 1) : 1);
    }
    {
        uint32_t dir = m_regs[0xc00000c8], out = m_regs[0xc00000c4];
        i2cBus(m_sccb, (dir & 0x100) ? uint8_t((out >> 8) & 1) : 1, (dir & 0x80) ? uint8_t((out >> 7) & 1) : 1);
    }
}

uint8_t GplCore::i2cRead(I2cDev& c)
{
    uint8_t v;
    if (&c == &m_i2c) {
        // the accelerometer: register bit 7 asks for auto-increment
        v = i2cReadReg(c.reg);
        if (c.reg & 0x80) c.reg = uint8_t(0x80 | ((c.reg + 1) & 0x7f));
    } else {
        v = c.reg == 0xf0 ? 0xba : c.reg == 0xf1 ? 0x00 : c.regs[c.reg];
        c.reg++;
    }
    return v;
}

void GplCore::i2cWrite(I2cDev& c, uint8_t v)
{
    if (&c == &m_i2c) {
        c.regs[c.reg & 0x7f] = v;
        if (c.reg & 0x80) c.reg = uint8_t(0x80 | ((c.reg + 1) & 0x7f));
    } else {
        if (getenv("GPLSCCB")) fprintf(stderr, "SCCB %02x = %02x f%llu\n", c.reg, v, (unsigned long long)m_frame);
        if (&c == &m_sccb) camSensorWrite(c.reg, v);
        c.regs[c.reg] = v;
        c.reg++;
    }
}

void GplCore::i2cBus(I2cDev& c, uint8_t mSda, uint8_t scl)
{
    uint8_t sda = uint8_t(mSda & c.out);
    if (scl && c.scl && sda != c.sda) {
        if (!sda) { c.state = 1; c.nbits = 0; c.shift = 0; c.sending = 0; c.out = 1; }   // start
        else { c.state = 0; c.out = 1; }                                                     // stop
        c.sda = sda; c.scl = scl;
        return;
    }
    if (scl && !c.scl && c.state) {
        // rising edge: the receiver samples
        if (c.sending) {
            if (c.nbits == 8) { if (mSda) c.state = 0; }        // master NAK: done
        } else if (c.nbits < 8) {
            c.shift = uint8_t(c.shift << 1 | mSda);
        }
        c.nbits++;
    } else if (!scl && c.scl && c.state) {
        // falling edge: the next bit goes on the line
        if (!c.sending) {
            if (c.nbits == 8) {
                // byte received: acknowledge it
                bool ack = true;
                if (c.state == 1) {
                    ack = (c.shift & 0xfe) == c.addr;
                    if (ack) { c.rd = c.shift & 1; c.state = c.rd ? 4 : 2; }
                    else c.state = 0;
                } else if (c.state == 2) { c.reg = c.shift; c.state = 3; }
                else if (c.state == 3) i2cWrite(c, c.shift);
                c.out = ack ? 0 : 1;
            } else if (c.nbits == 9) {
                c.out = 1;
                c.nbits = 0; c.shift = 0;
                if (c.state == 4) { c.sending = 1; c.shift = i2cRead(c); c.out = uint8_t(c.shift >> 7); }
            }
        } else {
            if (c.nbits < 8) c.out = uint8_t((c.shift >> (7 - c.nbits)) & 1);
            else if (c.nbits == 8) c.out = 1;                   // let the master acknowledge
            else if (c.nbits == 9) {
                c.nbits = 0;
                c.shift = i2cRead(c);
                c.out = uint8_t(c.shift >> 7);
            }
        }
    }
    c.scl = scl; c.sda = uint8_t(mSda & c.out);
}

uint32_t GplCore::gpioRead(int port)
{
    uint32_t base = 0xc0000000u + uint32_t(port) * 0x20;
    uint32_t dir = m_regs[base + 8], out = m_regs[base + 4];
    uint32_t low = m_gpioLow[port];
    if (port == 7 && (m_keys & 0x100)) low |= 1u << 5;     // MENU
    if (port == 4 && (m_keys & 0x200)) low |= 1u << 2;     // VOL+
    if (port == 4 && (m_keys & 0x400)) low |= 1u << 3;     // VOL-
    uint32_t ext = (~low & m_gpioPull[port]) | keypadLines(port);
    if (!m_spi.empty() && !m_gpnv && port == 5) {
        ext = (ext & ~0x108u) | (m_mouse.sdo ? 0x100u : 0u);
        if (m_quad) {
            static const uint8_t seq[4] = { 0, 1, 3, 2 };   // bit 0 = B, bit 1 = A; counting up
            uint8_t x = seq[m_quadPhase[0] & 3], y = seq[m_quadPhase[1] & 3];
            ext = (ext & ~0x320u) | ((x & 2) ? 0x20u : 0u) | ((y & 2) ? 0x100u : 0u) | ((y & 1) ? 0x200u : 0u);
        }
        if (!(m_keys & 1)) ext |= 0x8;              // the mouse button (input bit 0), low while pressed
    }
    if (m_quad && port == 2) {
        static const uint8_t seq[4] = { 0, 1, 3, 2 };
        ext = (ext & ~0x400u) | ((seq[m_quadPhase[0] & 3] & 1) ? 0x400u : 0u);
    }
    if (!m_spi.empty() && !m_gpnv && port == 1 && getenv("GPLKLOW")) ext = 0xffff & ~keypadLines(port);
    if (const char* e = getenv("GPLPOKE")) {   // debugging: "port:mask:from:to" flips those input lines for a while
        unsigned pp, mk, f0, f1;
        if (sscanf(e, "%u:%x:%u:%u", &pp, &mk, &f0, &f1) == 4 && int(pp) == port && m_frame >= f0 && m_frame < f1) ext ^= mk;
    }
    if (m_gpnv && port == 2) ext = (ext & ~0x40u) | (m_i2c.out ? 0x40u : 0u);   // the accelerometer's SDA
    if (m_gpnv && port == 6) ext = (ext & ~0x100u) | (m_sccb.out ? 0x100u : 0u); // the image sensor's SDA
    if (m_gpnv && m_spi.size() == 0x400000) {
        // Rilu Rilu Fairilu Camera: power on GPIO 0x2a, three buttons on 0x38-0x3a (all low while pressed), and a touch panel
        // of three by three: 0x27-0x29 drive its columns, 0x3b-0x3d read its rows
        if (port == 2) ext = (ext & ~0x400u) | (m_keys & 8 ? 0 : 0x400u);
        if (port == 3) {
            ext = (ext & ~0x3f00u) | (~m_keys & 7) << 8;
            const uint32_t drive = m_regs[0xc0000044] & m_regs[0xc0000048];
            for (int c = 0; c < 3; c++) if (drive >> (7 + c) & 1) ext |= ((m_keys >> 16 | touchPads()) >> (c * 3) & 7) << 11;
        }
        return (out & dir) | (ext & ~dir);
    }
    if (m_gpnv && port == 3) {
        // buttons, low while pressed: input bits 0-2 on GPIO 0x38 / 0x39 / 0x3a, bit 3 the power button on
        // 0x3c (held for the first three seconds, as when switching the toy on)
        uint32_t k = m_keys | (m_frame < 180 ? 8u : 0u);
        if (k & 1) ext &= ~0x100u;
        if (k & 2) ext &= ~0x200u;
        if (k & 4) ext &= ~0x400u;
        if (k & 8) ext &= ~0x1000u;
    }
    return (out & dir) | (ext & ~dir);
}

void GplCore::ppuIrq()
{
    setIrq(27, (m_regs[0xd050018c] & m_regs[0xd0500188]) != 0);
}

void GplCore::dmaRun(int ch)
{
    uint32_t base = 0xd0300000u + uint32_t(ch) * 0x40;
    uint32_t ctrl = m_regs[base], src = m_regs[base + 4], dst = m_regs[base + 8], cnt = m_regs[base + 0xc];
    int unit = (ctrl & 0x100) ? 4 : (ctrl & 0x200) ? 2 : 1;
    bool srcFixed = ctrl & 0x80, dstFixed = ctrl & 0x40;
    if (getenv("GPLDBG")) { fprintf(stderr, "DMA%d ctrl %08x %08x -> %08x x%u:", ch, ctrl, src, dst, cnt); for (int i = 0; i < 12 && src < RAM_SIZE; i++) fprintf(stderr, " %08x", read32(src + uint32_t(i) * 4)); fprintf(stderr, "\n"); }
    if (m_gpnv && src == 0xc0080010u && srcFixed && (m_regs[0xc0080000] & 0x100)) {
        // the camera sensor clocks its bytes in: about 15 frames a second
        m_camDma = ch;
        m_camDst = dst;
        m_camDmaLeft = int64_t(uint64_t(cnt) * m_cpuHz / camRate());
        if (getenv("GPLCAM")) fprintf(stderr, "CAM dma%d start %08x x%u ctrl %08x f%llu\n", ch, dst, cnt, ctrl, (unsigned long long)m_frame);
        return;
    }
    if (m_gpnv && dstFixed && (dst == 0xc00d0004u || dst == 0xc00d0024u)) {
        // the sound DAC takes its 16-bit samples at its timer's rate, so the transfer lasts as long as the
        // sound does: the firmware's decoder is timed by its end
        int k = dst == 0xc00d0024u;
        m_dacDma[k] = { ch, src, cnt, 2, srcFixed, false };
        dacDmaFill(k);
        return;
    }
    if (!m_spi.empty() && src == 0xc0080010u && srcFixed) {   // SPI receive: runs alongside the transmit
        m_spiRxDma = ch;
        return;
    }
    if (!m_spi.empty() && dst == 0xc0080008u && dstFixed) {   // SPI transmit (with the receive channel, if any)
        static const int bytesPerWord = getenv("GPLSPIW") ? atoi(getenv("GPLSPIW")) : 1;
        static const bool spiBytes = true;   // the SPI FIFO moves bytes whatever the width bits say
        if (spiBytes) unit = 1;
        uint32_t rb = 0, rctrl = 0, rdst = 0; int runit = 1;
        if (m_spiRxDma >= 0) { rb = 0xd0300000u + uint32_t(m_spiRxDma) * 0x40; rctrl = m_regs[rb]; rdst = m_regs[rb + 8]; runit = spiBytes ? 1 : (rctrl & 0x100) ? 4 : (rctrl & 0x200) ? 2 : 1; }
        for (uint32_t i = 0; i < cnt; i++) {
            uint32_t val = unit == 4 ? read32(src) : unit == 2 ? read16(src) : read8(src);
            uint32_t got = 0;
            for (int k = 0; k < (unit == 1 ? 1 : bytesPerWord); k++) got |= uint32_t(spiXfer(uint8_t(val >> (8 * k)))) << (8 * k);
            if (m_spiRxDma >= 0) {
                if (runit == 4) write32(rdst, got); else if (runit == 2) write16(rdst, uint16_t(got)); else write8(rdst, uint8_t(got));
                if (!(rctrl & 0x40)) rdst += uint32_t(runit);
            }
            if (!srcFixed) src += uint32_t(unit);
        }
        m_regs[base] &= ~1u;
        m_regs[0xd03001fc] |= 1u << ch;
        if (m_spiRxDma >= 0) { m_regs[rb] &= ~1u; m_regs[0xd03001fc] |= 1u << m_spiRxDma; m_spiRxDma = -1; }
        setIrq(24, true);
        return;
    }
    if (m_gpnv && (ctrl & 0x30000)) cnt /= uint32_t(unit);     // GP327902 burst copies: the count is in bytes
    for (uint32_t i = 0; i < cnt; i++) {
        uint32_t val = unit == 4 ? read32(src) : unit == 2 ? read16(src) : read8(src);
        if (unit == 4) write32(dst, val); else if (unit == 2) write16(dst, uint16_t(val)); else write8(dst, uint8_t(val));
        if (!srcFixed) src += uint32_t(unit);
        if (!dstFixed) dst += uint32_t(unit);
    }
    m_regs[base] &= ~1u;
    m_regs[0xd03001fc] |= 1u << ch;
    setIrq(24, true);
}

void GplCore::nandDma()
{
    uint32_t addr = m_regs[0xd0900004], len = m_regs[0xd0900008] & 0xffff;
    bool toNand = (m_regs[0xd0900000] & 2) != 0;
    for (uint32_t i = 0; i < len && m_nptr < m_nbuf.size(); i++, addr++, m_nptr++) {
        if (addr >= RAM_SIZE) break;
        if (toNand) m_nbuf[m_nptr] = m_ram[addr]; else m_ram[addr] = m_nbuf[m_nptr];
    }
    m_regs[0xd0900000] &= ~1u;
}

void GplCore::debugDump()
{
    if (const char* f = getenv("GPLRAM")) { FILE* fp = fopen(f, "wb"); if (fp) { fwrite(m_ram.data(), 1, 0x1000000, fp); fclose(fp); } }
    if (dbg()) {
        fprintf(stderr, "pc %08x lr %08x sp %08x cpsr %08x insns %llu\n", m_cpu ? m_cpu->r[15] : 0, m_cpu ? m_cpu->r[14] : 0, m_cpu ? m_cpu->r[13] : 0, m_cpu ? m_cpu->cpsr : 0, m_cpu ? (unsigned long long)m_cpu->insn_count : 0ull);
        if (m_cpu) fprintf(stderr, "cp15 ctrl %08x ttb %08x\n", m_cpu->cp15_control, m_cpu->cp15_ttb);
        { uint32_t v; std::memcpy(&v, &m_sram[0x20c], 4); fprintf(stderr, "irqvec %08x\n", v);
          for (int i = 0; i < 32; i++) { std::memcpy(&v, &m_ram[0x17eadc + i * 4], 4); if (v) fprintf(stderr, "irq%d -> %08x\n", i, v); } }
        for (auto& kv : ioReads) fprintf(stderr, "R %08x x%u = %08x\n", kv.first, kv.second, m_regs.count(kv.first) ? m_regs[kv.first] : 0);
        for (auto& kv : ioWrites) fprintf(stderr, "W %08x x%u = %08x\n", kv.first, kv.second, m_regs[kv.first]);
    }
}

void GplCore::setIrq(int vector, bool on)
{
    uint32_t bit = 1u << (32 - vector);
    m_irqRaw = on ? (m_irqRaw | bit) : (m_irqRaw & ~bit);
    updateIrq();
}

uint32_t GplCore::pendingVector()
{
    uint32_t p = m_irqRaw & ~m_regs[0xd0100030];
    if (!p) return 0;
    int b = 31;
    while (!(p & (1u << b))) b--;
    if (getenv("GPLVEC")) { static uint32_t cnt[33]; static uint64_t lf = 0; cnt[32 - b]++; if (m_frame / 300 != lf) { lf = m_frame / 300; fprintf(stderr, "f%llu vectors:", (unsigned long long)m_frame); for (int i = 0; i < 33; i++) if (cnt[i]) fprintf(stderr, " %d:%u", i, cnt[i]); fprintf(stderr, "\n"); } }
    return uint32_t(32 - b);
}

// Timer interrupts: timer 0 on vector 25 (the OS tick), 1 on 17, 2 on 10, 3 on 9.
void GplCore::updateTimerIrqs()
{
    static const int vec[7] = { 25, 17, 10, 9, 0, 0, 0 };
    for (int t = 0; t < 7; t++) {
        if (!vec[t]) continue;
        uint32_t c = m_regs[0xc0020000u + uint32_t(t) * 0x20];
        setIrq(vec[t], (c & 0xc000) == 0xc000);
    }
}

void GplCore::updateIrq()
{
    bool on = !(m_regs[0xd0100038] & 1) && pendingVector() != 0;
    m_irqOut = on;
    m_cpu->set_irq(on);
}

// CPU clock 200 MHz. Timers count at 375 kHz (the app's 1 ms timeouts are 375 counts of
// timer 3). Time bases tick at 100 Hz and raise vector 2.
void GplCore::tickPeripherals(uint64_t cycles)
{
    static constexpr uint64_t TIMER = 375000, TB = 100;
    const uint64_t CPU = m_cpuHz;
    if (m_camDma >= 0 && !(m_regs[0xd0300000u + uint32_t(m_camDma) * 0x40] & 1)) m_camDma = -1;   // stopped
    if (m_camDma >= 0 && m_camOn) { m_camDmaLeft -= int64_t(cycles); if (m_camDmaLeft <= 0) camDmaDone(); }
    if (!m_spi.empty()) {
        // each channel's samples are clocked by its own timer (4 and 5), which counts at half of 96 MHz
        uint64_t rate[2];
        for (int ch = 0; ch < 2; ch++) {
            const uint32_t t = 0xc0020080u + uint32_t(ch) * 0x20;
            const uint32_t pre = m_gpnv ? m_regs[t + 8] & 0xffff : 0;
            rate[ch] = pre ? std::min<uint64_t>(48000000 / (0x10000 - pre), 96000) : 16000;
        }
        m_dacOutAcc += cycles * 44100;
        while (m_dacOutAcc >= CPU) {
            m_dacOutAcc -= CPU;
            for (int ch = 0; ch < 2; ch++) {
                m_dacAcc[ch] += rate[ch];
                while (m_dacAcc[ch] >= 44100) { m_dacAcc[ch] -= 44100; dacTick(ch); }
            }
            if (m_dacOut.size() < 44100) m_dacOut.push_back(int16_t(std::clamp(int(m_dacCur[0]) + int(m_dacCur[1]), -32768, 32767)));
        }
    }
    if (m_quad) {   // at most 3000 quadrature steps a second per axis, so the sampler sees each one
        m_quadAcc += cycles * 3000;
        while (m_quadAcc >= CPU) {
            m_quadAcc -= CPU;
            if (m_mouseAccX >= 1.0f) { m_quadPhase[0]++; m_mouseAccX -= 1.0f; } else if (m_mouseAccX <= -1.0f) { m_quadPhase[0]--; m_mouseAccX += 1.0f; }
            if (m_mouseAccY >= 1.0f) { m_quadPhase[1]++; m_mouseAccY -= 1.0f; } else if (m_mouseAccY <= -1.0f) { m_quadPhase[1]--; m_mouseAccY += 1.0f; }
        }
    }
    m_tmAcc += cycles * TIMER;
    uint64_t slowTicks = m_tmAcc / CPU;
    m_tmAcc %= CPU;
    // On the SPI laptops (96 MHz system clock) control bit 0 picks sysclk/256 (375 kHz);
    // with it clear the timer runs at sysclk/2 (48 MHz), used for the 1 ms tick.
    uint64_t fastTicks = 0;
    if (!m_spi.empty()) { m_tmAccFast += cycles * 48000000ull; fastTicks = m_tmAccFast / CPU; m_tmAccFast %= CPU; }
    for (int t = 0; t < 7; t++) {
        uint32_t base = 0xc0020000u + uint32_t(t) * 0x20;
        uint32_t& ctrl = m_regs[base];
        if (!(ctrl & 0x2000)) continue;
        uint64_t ticks = (!m_spi.empty() && !(ctrl & 1)) ? fastTicks : slowTicks;
        if (!ticks) continue;
        uint32_t& cnt = m_regs[base + 0x10];
        uint64_t c = cnt + ticks;
        while (c > 0xffff) {
            c = c - 0x10000 + (m_regs[base + 8] & 0xffff);
            ctrl |= 0x8000;
        }
        cnt = uint32_t(c);
    }
    updateTimerIrqs();
    // RTC periodic interrupt (0xc0040050 bits 0-2 select the rate, bit 8 enables it): status bit 8
    {
        uint32_t ctl = m_regs[0xc0040050];
        if (ctl & 0x100) {
            uint32_t sel = ctl & 7;
            uint64_t hz = sel ? (32768u >> (sel - 1)) : 32768u;
            m_rtcAcc += cycles * hz;
            if (m_rtcAcc >= CPU) {
                m_rtcAcc %= CPU;
                m_regs[0xc0040054] |= 0x100;
                setIrq(1, (m_regs[0xc0040054] & m_regs[0xc0040058]) != 0);
            }
        }
    }
    if (m_gpnv) {
        m_rtcSecAcc += cycles;
        while (m_rtcSecAcc >= CPU) { m_rtcSecAcc -= CPU; rtcSecond(); }
    }
    m_tbAcc += cycles * TB;
    if (m_tbAcc >= CPU) {
        m_tbAcc %= CPU;
        bool any = false;
        for (int n = 0; n < 3; n++) {
            uint32_t& r = m_regs[0xc0030000u + uint32_t(n) * 4];
            if ((r & 0x2000) == 0) continue;
            r |= 0x8000;
            if (r & 0x4000) any = true;
        }
        if (any) setIrq(2, true);
    }
}

// The SPI laptops sample ADC channel 4 continuously into a FIFO (the microphone / sound level, read once a
// frame); here the FIFO is never empty while sampling is on, at mid-scale.
bool GplCore::adcAuto() const
{
    auto it = m_regs.find(0xc00c0004);
    return it != m_regs.end() && (it->second & 0x4020) == 0x4020;
}

void GplCore::adcFifoIrq()
{
    uint32_t& r = m_regs[0xc00c000c];
    if (adcAuto()) r |= 0x8000;
    setIrq(28, (r & 0xc000) == 0xc000);
}

uint8_t GplCore::mouseReg(uint8_t r)
{
    switch (r) {
    case 0x00: return 0x30;                     // product id
    case 0x01: return 0x50;
    case 0x02: {                                // motion status: latch the deltas
        int dx = int(m_mouseAccX), dy = int(m_mouseAccY);
        dx = std::clamp(dx, -127, 127); dy = std::clamp(dy, -127, 127);
        m_mouseAccX -= float(dx); m_mouseAccY -= float(dy);
        m_mouse.addr = 0x80;                    // (reused as the latched-delta flag)
        m_dx = int8_t(dx); m_dy = int8_t(dy);
        return (dx || dy) ? 0x80 : 0x00;
    }
    case 0x03: return uint8_t(m_dx);
    case 0x04: return uint8_t(m_dy);
    default: return 0;
    }
}

// The host sets each bit with SCLK high and drops SCLK (the sensor samples on that falling edge);
// for a read it releases SDIO, raises SCLK and reads the bit the sensor put out on that rising edge.
void GplCore::mouseGpio(uint32_t out, uint32_t dir)
{
    uint8_t clk = (out >> 9) & 1;
    bool hostDrives = (dir >> 8) & 1;
    if (clk == m_mouse.sclk) return;
    m_mouse.sclk = clk;
    if (m_mouse.phase == 2) {                       // reply: a bit out on each rising edge
        if (clk) { m_mouse.sdo = (m_mouse.reply >> 7) & 1; m_mouse.reply <<= 1; }
        else if (++m_mouse.nbits == 8) { m_mouse.phase = 0; m_mouse.nbits = 0; }
        return;
    }
    if (clk || !hostDrives) return;                 // falling edge with the host driving: take a bit
    m_mouse.shift = uint8_t(m_mouse.shift << 1 | ((out >> 8) & 1));
    if (++m_mouse.nbits < 8) return;
    m_mouse.nbits = 0;
    if (m_mouse.phase == 0) {
        uint8_t a = m_mouse.shift;
        if (a & 0x80) { m_mouse.phase = 1; if (getenv("GPLMOUSE")) fprintf(stderr, "mouse wr %02x\n", a); }   // write: data byte follows
        else { m_mouse.phase = 2; m_mouse.reply = mouseReg(a); if (getenv("GPLMOUSE")) fprintf(stderr, "mouse rd %02x -> %02x f%llu\n", a, m_mouse.reply, (unsigned long long)m_frame); }
    } else m_mouse.phase = 0;                       // write data: ignored
}

void GplCore::dacIrq()
{
    for (int ch = 0; ch < 2; ch++) {
        uint32_t& r = m_regs[0xc00d0000u + uint32_t(ch) * 0x20];
        if (m_dacFifo[ch].size() < 8) r |= 0x8000;
        setIrq(ch ? 30 : 31, (r & 0xc000) == 0xc000);
    }
}

// one output sample per DAC tick; the result goes out resampled to 44.1 kHz
void GplCore::dacTick(int ch)
{
    auto& f = m_dacFifo[ch];
    if (!f.empty()) { m_dacCur[ch] = f.front(); f.erase(f.begin()); }
    else m_dacCur[ch] = 0;
    if (m_dacDma[ch].ch >= 0) dacDmaFill(ch);
    dacIrq();
}

// top the DAC FIFO up from its DMA channel; the channel finishes once its last sample is in
void GplCore::dacDmaFill(int k)
{
    DacDma& d = m_dacDma[k];
    auto& f = m_dacFifo[k];
    if (!(m_regs[0xd0300000u + uint32_t(d.ch) * 0x40] & 1)) { d.ch = -1; return; }   // stopped by the firmware
    while (d.left && f.size() < 16) {
        uint32_t v = d.unit == 4 ? read32(d.src) : d.unit == 2 ? read16(d.src) : read8(d.src);
        f.push_back(int16_t(v & 0xffff));
        if (!d.srcFixed) d.src += uint32_t(d.unit);
        d.left--;
    }
    if (!d.left) {
        uint32_t base = 0xd0300000u + uint32_t(d.ch) * 0x40;
        m_regs[0xd03001fc] |= 1u << d.ch;
        setIrq(24, true);
        if (d.next) {   // double buffering: carry straight on into the block queued meanwhile
            d.next = false;
            d.src = m_regs[base + 4];
            d.left = m_regs[base + 0xc];
        } else {
            m_regs[base] &= ~1u;
            d.ch = -1;
        }
    }
}

void GplCore::syncPeripherals()
{
    uint64_t now = m_cpu->insn_count;
    if (now > m_lastSync) tickPeripherals(now - m_lastSync);
    m_lastSync = now;
}

// Busy-wait loops that only poll RAM variables advanced by interrupt handlers (the frame
// limiters wait on the RTC tick count). Such a loop is a short block ending in a backward
// branch whose instructions are only literal loads, loads from RAM through those literals,
// arithmetic and compares. While the CPU sits in one, nothing changes until an interrupt, so
// the slice can be skipped. Results are cached per loop address.
bool GplCore::inWaitLoop(uint32_t pc)
{
    auto it = m_waitLoops.find(pc);
    if (it != m_waitLoops.end() && it->second.first == m_cpu->debug_read32(pc)) return it->second.second;
    bool result = false;
    // find a backward branch at or after pc that jumps to at or before pc
    for (uint32_t b = pc; b < pc + 48 && !result; b += 4) {
        uint32_t w = m_cpu->debug_read32(b);
        if ((w & 0x0f000000u) != 0x0a000000u || (w >> 28) == 0xf) continue;     // B / Bcc only
        int32_t off = int32_t(w << 8) >> 6;
        uint32_t target = b + 8 + uint32_t(off);
        if (target > pc || b - target > 48) break;
        bool ok = true;
        uint32_t known[16] = {}; bool isKnown[16] = {};
        // registers written anywhere in the loop; reading one before this iteration wrote it
        // means state carries between iterations, which a pure poll does not have
        uint32_t writtenAnywhere = 0;
        for (uint32_t a = target; a < b; a += 4) {
            uint32_t i = m_cpu->debug_read32(a);
            if ((i & 0x0c000000u) == 0x04000000u || (i & 0x0c000000u) == 0) writtenAnywhere |= 1u << ((i >> 12) & 15);
        }
        uint32_t written = 0;
        auto readable = [&](uint32_t r) { return r == 15 || (written & (1u << r)) || !(writtenAnywhere & (1u << r)); };
        for (uint32_t a = target; a < b && ok; a += 4) {
            uint32_t i = m_cpu->debug_read32(a);
            uint32_t rd = (i >> 12) & 15, rn = (i >> 16) & 15, rm = i & 15;
            if ((i & 0x0f000000u) == 0x0a000000u) {                                 // branch inside the loop
                int32_t o = int32_t(i << 8) >> 6;
                uint32_t t = a + 8 + uint32_t(o);
                bool conditional = (i >> 28) != 0xe;
                if (!conditional && (t < target || t > b)) ok = false;              // only exits may leave
                continue;
            }
            if ((i & 0x0e500000u) == 0x04100000u && !(i & (1u << 25))) {           // LDR/LDRB imm
                if (rd == 15 || (i & (1u << 21)) || !(i & (1u << 24))) { ok = false; break; }
                uint32_t imm = i & 0xfff;
                bool up = i & (1u << 23);
                if (rn == 15) {
                    uint32_t lit = a + 8 + (up ? imm : uint32_t(-int32_t(imm)));
                    known[rd] = m_cpu->debug_read32(lit); isKnown[rd] = true;
                } else if (isKnown[rn] && known[rn] + imm < RAM_SIZE) {
                    isKnown[rd] = false;
                } else { ok = false; break; }
                written |= 1u << rd;
                continue;
            }
            if ((i & 0x0e5000f0u) == 0x005000b0u) {                                 // LDRH imm
                if (!isKnown[rn] || known[rn] >= RAM_SIZE || (i & (1u << 21)) || !(i & (1u << 24))) { ok = false; break; }
                isKnown[rd] = false;
                written |= 1u << rd;
                continue;
            }
            if ((i & 0x0c000000u) == 0) {                                           // data processing
                uint32_t op = (i >> 21) & 15;
                bool isCompare = op >= 8 && op <= 11;
                if ((i & 0x90) == 0x90 && !(i & (1u << 25))) { ok = false; break; }  // multiply / extra loads
                if (!isCompare && (rd == 15 || (i & (1u << 20)))) { ok = false; break; }
                bool usesRn = op != 13 && op != 15;                                 // MOV/MVN ignore Rn
                if (usesRn && !readable(rn)) { ok = false; break; }
                if (!(i & (1u << 25)) && !readable(rm)) { ok = false; break; }
                if (!(i & (1u << 25)) && (i & 0x10) && !readable((i >> 8) & 15)) { ok = false; break; }
                if (!isCompare) { isKnown[rd] = false; written |= 1u << rd; }
                continue;
            }
            ok = false;
        }
        result = ok;
    }
    m_waitLoops[pc] = { m_cpu->debug_read32(pc), result };
    return result;
}

void GplCore::runFrame()
{
    static const long sampleFrom = getenv("GPLSAMPLE") ? atol(getenv("GPLSAMPLE")) : -1;
    const bool sample = sampleFrom >= 0 && long(m_frame) >= sampleFrom;
    const int SLICES = sample ? 5000 : 100;
    const int sliceCycles = int(m_cpuHz / 60 / uint64_t(SLICES));
    m_mouseAccX += m_mouseVx * 6.0f; m_mouseAccY += m_mouseVy * 6.0f;   // the stick moves the mouse
    for (int i = 0; i < SLICES; i++) {
        // The RTOS idle task spins on "b ."; while it does and no interrupt is due, skip the
        // CPU and only advance the peripherals.
        bool irqTaken = m_irqOut && !(m_cpu->cpsr & 0x80);
        if (!irqTaken && (m_cpu->debug_read32(m_cpu->r[15]) == 0xeafffffeu || inWaitLoop(m_cpu->r[15]))) {
            if (sample) fprintf(stderr, "SKIP %08x\n", m_cpu->r[15]);
            tickPeripherals(uint64_t(sliceCycles));
            m_lastSync = m_cpu->insn_count;
            continue;
        }
        m_cpu->run(sliceCycles);
        syncPeripherals();
        if (sample && m_cpu->r[15] != 0xd1fd0) fprintf(stderr, "S %llu %08x %08x %02x\n", (unsigned long long)m_frame, m_cpu->r[15], m_cpu->r[14], m_cpu->cpsr & 0xff);
    }
    m_frame++;
    if (m_gpnv) lcdShow();
    m_regs[0xd050018c] |= m_spi.empty() ? 0x0801 : 0x2801;   // vertical blank (+ the LCD frame end on the SPI laptops)
    ppuIrq();
    m_audioPending = 735;
    if (getenv("GPLDUMP") && m_frame == (uint64_t)atoi(getenv("GPLDUMP"))) debugDump();
}

size_t GplCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min<size_t>(maxSamples, m_audioPending);
    m_spu.render(out, int(n), 44100);
    if (!m_spi.empty()) {
        // the SPI laptops have both the sound unit and the DAC FIFO: mix them
        for (size_t i = 0; i < n; i++) {
            int d = i < m_dacOut.size() ? m_dacOut[i] : (m_dacOut.empty() ? 0 : m_dacOut.back());
            out[i] = int16_t(std::clamp(int(out[i]) + d, -32768, 32767));
        }
        m_dacOut.erase(m_dacOut.begin(), m_dacOut.begin() + long(std::min(n, m_dacOut.size())));
    }
    m_audioPending -= n;
    return n;
}
