// PocketPlug - Philips CD-i. See cdi.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "cdi.h"
#include "../unixpc/freebee/m68k_bus.h"
#include "../unixpc/freebee/musashi/m68k.h"
#include <cmath>
#include <ctime>

namespace {
CdiCore* g_core = nullptr;
int g_wait = 0;                 // cycles the processor stood still in this slice
bool g_running = false;

inline void even(unsigned int a) { if (a & 1) m68k_pulse_address_error(a); }
unsigned int r16(unsigned int a) { even(a); return g_core->read16(a & ~1u, 0xffff); }
unsigned int r8(unsigned int a) { return a & 1 ? g_core->read16(a & ~1u, 0x00ff) & 0xff : g_core->read16(a, 0xff00) >> 8; }
unsigned int r32(unsigned int a) { uint32_t h = r16(a); return h << 16 | r16(a + 2); }
void w16(unsigned int a, unsigned int v) { even(a); g_core->write16(a & ~1u, uint16_t(v), 0xffff); }
void w8(unsigned int a, unsigned int v) { v &= 0xff; g_core->write16(a & ~1u, uint16_t(v << 8 | v), a & 1 ? 0x00ff : 0xff00); }
void w32(unsigned int a, unsigned int v) { w16(a, v >> 16); w16(a + 2, v & 0xffff); }
int ack(int level) { return g_core->intAck(level); }
const M68kBus kBus = { r8, r16, r32, w8, w16, w32, ack };

const unsigned char* cycles()
{
    static std::vector<unsigned char> t;
    if (t.empty()) {
        t.assign(0x10000, 4);
        static const struct { uint16_t word, mask; uint8_t n; } rows[] = {
#include "scc68070_cycles.inc"
        };
        std::vector<uint8_t> bits(0x10000, 0);
        for (auto& r : rows) {
            int b = 0; for (int m = r.mask; m; m &= m - 1) b++;
            for (uint32_t open = uint16_t(~r.mask), v = open;; v = (v - 1) & open) { if (b >= bits[r.word | v]) { bits[r.word | v] = uint8_t(b); t[r.word | v] = r.n; } if (!v) break; }
        }
    }
    return t.data();
}

enum { PLANE = 0x40000, MORE = 0x80000 };           // words: a plane, and where the cartridge's RAM starts in m_mem
}

CdiCore::CdiCore()
{
    m_mem.assign(PLANE * 2 + PLANE + MORE, 0);      // (the two blocks: 512 KB at 500000 and 1 MB at d00000)
    m_out.assign(size_t(Mcd212::WIDTH) * 624, 0xff000000u); m_shown = m_out;
    m_vid.plane[0] = &m_mem[0]; m_vid.plane[1] = &m_mem[PLANE];
    m_vid.irq = [this](int on) {
        if (on && !m_s.int1 && !(m_s.lir & 0x80)) { m_s.lir |= 0x80; m_s.int1 = 1; updateIpl(); }
        m_s.int1 = uint8_t(on);
    };
    m_cdic.irq = [this](int on) { m_s.in4 = uint8_t(on); updateIpl(); };
    m_cdic.disc = &m_disc;
    m_cdic.readMem = [](uint32_t a) { return uint16_t(r16(a)); };
    m_cdic.writeMem = [](uint32_t a, uint16_t d) { w16(a, d); };
    m_cdic.dma = [this](uint32_t& addr, uint32_t& count) {
        auto& d = m_s.dma[0];
        addr = d.mac & 0xfffffe; count = d.mtc; d.mac += uint32_t(d.mtc) * 2;
        return (d.ocr & 0x80) != 0;
    };
    m_cdic.play = [this](const int16_t* l, const int16_t* r, int n, double rate) { play(l, r, n, rate); };
}

CdiCore::~CdiCore()
{
    if (m_loaded) saveMemory();
    if (g_core == this) { m68k_bus_set(nullptr); g_core = nullptr; }
}

void CdiCore::bind() { g_core = this; m68k_bus_set(&kBus); }

bool CdiCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    std::string disc;
    for (const char* want : { "cdi220b.rom", "cdi200.rom", "cdi220.rom" })
        for (auto& r : roms) {
            if (r.name != want || !m_rom.empty()) continue;
            std::vector<uint8_t> d = r.data;
            if (d.empty()) if (FILE* f = fopen(r.path.c_str(), "rb")) { d.resize(0x80000); d.resize(fread(d.data(), 1, d.size(), f)); fclose(f); }
            if (d.size() == 0x80000) m_rom = d;
        }
    for (auto& r : roms) {
        std::string e = r.name.size() > 4 ? r.name.substr(r.name.size() - 4) : "";
        for (char& c : e) c = char(tolower(c));
        if (e == ".cue" || e == ".chd" || e == ".iso" || (e == ".bin" && r.name.compare(0, 2, "zx") && disc.empty())) disc = r.path;
    }
    if (m_rom.empty()) { error = "Missing cdi220b.rom, cdi200.rom or cdi220.rom (from the cdimono1 zip)"; return false; }
    if (!disc.empty() && !m_disc.open(disc, error)) return false;
    if (!m_dir.empty()) if (FILE* f = fopen((m_dir + "/memory.bin").c_str(), "rb")) { if (fread(m_nv, 1, sizeof m_nv, f) != sizeof m_nv) memset(m_nv, 0, sizeof m_nv); fclose(f); }
    memcpy(m_nvSaved, m_nv, sizeof m_nv);
    m_loaded = true;
    bind();
    m68k_init();
    m68k_set_cpu_type(M68K_CPU_TYPE_SCC68070);
    m68k_set_cycle_table(cycles());
    reset();
    return true;
}

void CdiCore::saveMemory()
{
    if (m_dir.empty() || !memcmp(m_nv, m_nvSaved, sizeof m_nv)) return;
    if (FILE* f = fopen((m_dir + "/memory.bin").c_str(), "wb")) { if (fwrite(m_nv, 1, sizeof m_nv, f) == sizeof m_nv) memcpy(m_nvSaved, m_nv, sizeof m_nv); fclose(f); }
}

bool CdiCore::mediaSave(int drive, const std::string&) { if (drive != 8) return false; saveMemory(); return true; }

bool CdiCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 8) { m_dir = path; return true; }
    if (drive != 0) { error = "No such drive"; return false; }
    if (path.empty()) m_disc.close(); else if (!m_disc.open(path, error)) { reset(); return false; }
    reset();
    return true;
}

void CdiCore::setOption(int id, int value)
{
    if (id == 1) m_ntscNext = value != 0;
    if (id == 2) m_speed = std::clamp(value, 1, 9);
    if (id == 3) m_auto = value != 0;
    if (id == 1 && !m_loaded) m_ntsc = m_ntscNext;
}

void CdiCore::setAnalog(int stick, float x, float y)
{
    if (stick == 9) { m_dx += x; m_dy += y; }
    if (stick == 0) { m_sx = x; m_sy = y; }
}

void CdiCore::reset()
{
    bind();
    m_ntsc = m_ntscNext;
    m_s = State();
    std::fill(m_mem.begin(), m_mem.end(), 0);
    for (int i = 0; i < 4; i++) m_mem[size_t(i)] = uint16_t(m_rom[size_t(i) * 2] << 8 | m_rom[size_t(i) * 2 + 1]);     // the start vectors
    m_vid.reset(); m_cdic.reset();
    m_q = Queue();
    m_rows = m_ntsc ? 480 : 560;
    setTimer0();
    m_s.sectorAt = int64_t(clock() / 75);
    m68k_set_irq(0);
    m68k_pulse_reset();
    m_restart = false;
}

// ---- memory

int64_t CdiCore::now() const { return g_running ? m_s.now + m68k_cycles_run() + g_wait : m_s.now; }

// the video chip comes first at its RAM while it draws
void CdiCore::wait(int p)
{
    int n = 2;
    int64_t t = now();
    if ((m_vid.m_dcr[0] & 0x8000) && (m_vid.m_dcr[p] & 0x0200)) {
        int x = int(t - m_s.lineAt);                                            // about 961 to a line, of which the last fifth is free
        bool shown = x < 770 && (m_s.line >= m_vid.firstLine() || m_vid.m_ica_height == 0);
        if (shown || (x < 940 && (m_vid.m_dcr[p] & 0x0100)) || (m_s.line < m_vid.firstLine() && x < 770)) {
            int slot = int(t * 2 & 15);
            if (slot < 11) n += std::max((11 - slot) >> 1, 1);
        }
    }
    if (!g_running) return;
    g_wait += n;
    m68k_modify_timeslice(-n);
}

uint16_t CdiCore::read16(uint32_t a, uint16_t mask)
{
    if (a < 0x80000) { wait(0); return m_mem[a >> 1]; }
    if (a - 0x200000 < 0x80000) { wait(1); return m_mem[PLANE + ((a - 0x200000) >> 1)]; }
    if (a - 0x400000 < 0x80000 && a < 0x4fffe0) { g_wait += 2; m68k_modify_timeslice(-2); a -= 0x400000; return uint16_t(m_rom[a] << 8 | m_rom[a + 1]); }
    if (a - 0x4fffe0 < 0x20) return m_vid.read(a - 0x4fffe0, mask);
    if (a - 0x300000 < 0x3c00) return m_cdic.ram_r((a - 0x300000) >> 1);
    if (a - 0x303c00 < 0x400) return m_cdic.regs_r((a - 0x303c00) >> 1);
    if (a - 0x310000 < 0x8000) return slave_r((a >> 1) & 0x3fff);
    if (a - 0x318000 < 0x8000) return 0;
    if (a - 0x320000 < 0x4000) { int i = int(a - 0x320000) >> 1; return uint16_t((i >= 0x1ff8 ? clockByte(i & 7) : m_nv[i]) << 8); }
    if (a - 0x500000 < 0x80000) return m_mem[PLANE * 2 + ((a - 0x500000) >> 1)];
    if (a - 0xd00000 < 0x100000) return m_mem[PLANE * 3 + ((a - 0xd00000) >> 1)];
    if (a < 0x1000000) { m68k_set_bus_error_address(a + (mask == 0x00ff)); m68k_pulse_bus_error(); return 0xff; }
    if ((a & 0xffff0000) == 0x80000000) return scc_r(a & 0xffff, mask);
    return 0;
}

void CdiCore::write16(uint32_t a, uint16_t d, uint16_t mask)
{
    auto put = [&](uint16_t& w) { w = uint16_t((w & ~mask) | (d & mask)); };
    if (a < 0x80000) { wait(0); put(m_mem[a >> 1]); return; }
    if (a - 0x200000 < 0x80000) { wait(1); put(m_mem[PLANE + ((a - 0x200000) >> 1)]); return; }
    if (a - 0x4fffe0 < 0x20) { m_vid.write(a - 0x4fffe0, d, mask); return; }
    if (a - 0x300000 < 0x3c00) { m_cdic.ram_w((a - 0x300000) >> 1, d, mask); return; }
    if (a - 0x303c00 < 0x400) { m_cdic.regs_w((a - 0x303c00) >> 1, d, mask); return; }
    if (a - 0x310000 < 0x8000) { slave_w((a >> 1) & 0x3fff, uint8_t(d)); return; }
    if (a - 0x318000 < 0x8000) return;
    if (a - 0x320000 < 0x4000) { int i = int(a - 0x320000) >> 1; if (mask & 0xff00) { if (i < 0x1ff8) m_nv[i] = uint8_t(d >> 8); else if (i == 0x1ff8) m_s.nvCtl = uint8_t(d >> 8); } return; }
    if (a - 0x500000 < 0x80000) { put(m_mem[PLANE * 2 + ((a - 0x500000) >> 1)]); return; }
    if (a - 0xd00000 < 0x100000) { put(m_mem[PLANE * 3 + ((a - 0xd00000) >> 1)]); return; }
    if (a < 0x1000000) { m68k_set_bus_error_address(a + (mask == 0x00ff)); m68k_pulse_bus_error(); return; }
    if ((a & 0xffff0000) == 0x80000000) scc_w(a & 0xffff, d, mask);
}

void CdiCore::setWallClock(int64_t s) { m_wall = s - int64_t(time(nullptr)); }

uint8_t CdiCore::clockByte(int reg) const
{
    time_t t = time(nullptr);
    struct tm tm;
    if (m_wall) { t += time_t(m_wall); gmtime_r(&t, &tm); } else localtime_r(&t, &tm);
    auto bcd = [](int v) { return uint8_t(v / 10 % 10 << 4 | v % 10); };
    switch (reg) {
    case 0: return m_s.nvCtl;
    case 1: return bcd(tm.tm_sec);
    case 2: return bcd(tm.tm_min);
    case 3: return bcd(tm.tm_hour);
    case 4: return uint8_t(tm.tm_wday + 1);
    case 5: return bcd(tm.tm_mday);
    case 6: return bcd(tm.tm_mon + 1);
    default: return bcd(tm.tm_year);
    }
}

void CdiCore::memory(std::vector<MemRegion>& out)
{
    out.push_back({ "ram", reinterpret_cast<const uint8_t*>(m_mem.data()), size_t(PLANE) * 4 });
}

// ---- the SCC68070's own devices

void CdiCore::updateIpl()
{
    auto dma = [&](int c) { auto& d = m_s.dma[c]; return (d.csr & 0x80) && (d.ccr & 8) ? d.ccr & 7 : 0; };
    int l = std::max({ m_s.in4 ? 4 : m_s.in2 ? 2 : 0, m_s.lir & 0x80 ? m_s.lir >> 4 & 7 : 0, m_s.lir & 8 ? m_s.lir & 7 : 0, m_s.timerInt ? m_s.picr1 & 7 : 0,
        m_s.rxInt ? m_s.picr2 >> 4 & 7 : 0, m_s.txInt ? m_s.picr2 & 7 : 0, m_s.i2cInt ? m_s.picr1 >> 4 & 7 : 0, dma(0), dma(1) });
    if (l == m_s.ipl) return;
    if (l > m_s.ipl && g_running) { int left = m68k_cycles_remaining(); if (left > 0) m68k_modify_timeslice(-left); }     // (it looks at the lines when a slice begins)
    m_s.ipl = uint8_t(l);
    m68k_set_irq(unsigned(l));
}

int CdiCore::intAck(int level)
{
    if (level == 2 && m_s.in2) return 24 + 2;
    if (level == 4 && m_s.in4) return m_cdic.intack_r();
    if ((m_s.lir & 0x80) && level == (m_s.lir >> 4 & 7)) m_s.lir &= 0x7f;
    else if ((m_s.lir & 8) && level == (m_s.lir & 7)) m_s.lir &= 0xf7;
    else if (m_s.timerInt && level == (m_s.picr1 & 7)) m_s.timerInt = false;
    else if (m_s.rxInt && level == (m_s.picr2 >> 4 & 7)) m_s.rxInt = false;
    else if (m_s.txInt && level == (m_s.picr2 & 7)) m_s.txInt = false;
    else if (m_s.i2cInt && level == (m_s.picr1 >> 4 & 7)) m_s.i2cInt = false;
    updateIpl();
    return 0x38 + level;
}

void CdiCore::setTimer0() { m_s.timerAt = now() + 96 * int64_t(0x10000 - m_s.t0); }

uint16_t CdiCore::scc_r(uint32_t a, uint16_t mask)
{
    switch (a) {
    case 0x1000: return m_s.lir & 0x77;
    case 0x2000: m_s.i2c[2] |= 0x10; m_s.i2cInt = false; updateIpl(); return m_s.i2c[0];
    case 0x2002: case 0x2004: case 0x2006: return m_s.i2c[(a - 0x2000) >> 1];
    case 0x2008: return m_s.i2c[4] | 0xe0;
    case 0x2010: return m_s.umr;
    case 0x2012: return m_s.usr;
    case 0x2014: return m_s.ucsr | 8;
    case 0x2016: return m_s.ucr | 0x80;
    case 0x2018: return m_s.uth;
    case 0x201a: m_s.usr &= 0xfe; return 0;
    case 0x2020: return uint16_t(m_s.tsr << 8 | m_s.tcr);
    case 0x2022: return m_s.reload;
    case 0x2024: return uint16_t(0x10000 - std::max<int64_t>(0, m_s.timerAt - now()) / 96);
    case 0x2026: return m_s.t1;
    case 0x2028: return m_s.t2;
    case 0x2044: return m_s.picr1 & 0x77;
    case 0x2046: return m_s.picr2 & 0x77;
    }
    if (a >= 0x4000 && a < 0x4080) {
        auto& d = m_s.dma[a >> 6 & 1];
        switch (a & 0x3e) {
        case 0x00: return uint16_t(d.csr << 8 | d.cer);
        case 0x04: return uint16_t(d.dcr << 8 | d.ocr);
        case 0x06: return uint16_t(d.scr << 8 | d.ccr);
        case 0x0a: return d.mtc;
        case 0x0c: return uint16_t(d.mac >> 16);
        case 0x0e: return uint16_t(d.mac);
        case 0x14: return uint16_t(d.dac >> 16);
        case 0x16: return uint16_t(d.dac);
        }
        return 0;
    }
    if (a >= 0x8000 && a < 0x8080) { a &= 0x7e; (void)mask; return uint16_t(m_s.mmu[a] << 8 | m_s.mmu[a + 1]); }
    return 0;
}

void CdiCore::scc_w(uint32_t a, uint16_t v, uint16_t mask)
{
    auto put = [&](uint16_t& w) { w = uint16_t((w & ~mask) | (v & mask)); };
    const uint8_t b = uint8_t(v);
    const bool low = mask & 0xff, high = mask & 0xff00;
    if (a < 0x2020 && !low) return;
    switch (a) {
    case 0x1000:
        m_s.lir = uint8_t((m_s.lir & 0x88 & ~b) | (b & 0x77)); updateIpl(); return;
    case 0x2000: m_s.i2c[0] = b; return;
    case 0x2002: m_s.i2c[1] = b; return;
    case 0x2004:                // (nothing is on the I2C bus: a start fails)
        if ((b & 0xe0) == 0xe0) { m_s.i2c[2] = uint8_t((m_s.i2c[2] | 8) & ~0x10); m_s.i2cInt = true; }
        else { m_s.i2c[2] = b; if (b & 0x10 || !(b & 0x80)) m_s.i2cInt = false; }
        updateIpl(); return;
    case 0x2006: m_s.i2c[3] = b; return;
    case 0x2008: m_s.i2c[4] = b & 0x1f; return;
    case 0x2010: m_s.umr = b & 0xdf; return;
    case 0x2014: m_s.ucsr = b; return;
    case 0x2016:
        m_s.ucr = b;
        if (b >> 4 == 2) { m_s.usr &= 0xfe; m_s.ucr &= 0xfc; m_s.rxInt = false; }
        if (b >> 4 == 3) { m_s.usr |= 0x0c; m_s.ucr &= 0xf3; m_s.uth = 0; m_s.txInt = false; }
        if (b >> 4 == 4) m_s.usr &= 0x0f;
        m_s.txInt = (m_s.ucr >> 2 & 3) == 1 && (m_s.usr & 4);
        updateIpl(); return;
    case 0x2018:                // (the serial port: sent at once, to nowhere)
        m_s.uth = b;
        m_s.usr |= 0x0c; m_s.txInt = (m_s.ucr >> 2 & 3) == 1; updateIpl(); return;
    case 0x2020: if (low) m_s.tcr = b; if (high) m_s.tsr &= uint8_t(~(v >> 8)); return;
    case 0x2022: put(m_s.reload); setTimer0(); return;
    case 0x2024: put(m_s.t0); setTimer0(); return;
    case 0x2026: put(m_s.t1); return;
    case 0x2028: put(m_s.t2); return;
    case 0x2044: m_s.picr1 = b & 0x77; if (b & 8) m_s.timerInt = false; if (b & 0x80) m_s.i2cInt = false; updateIpl(); return;
    case 0x2046: m_s.picr2 = b & 0x77; if (b & 8) m_s.txInt = false; if (b & 0x80) m_s.rxInt = false; updateIpl(); return;
    }
    if (a >= 0x4000 && a < 0x4080) {
        auto& d = m_s.dma[a >> 6 & 1];
        const uint32_t m = mask, x = v & mask;
        switch (a & 0x3e) {
        case 0x00: if (high) { d.csr &= uint8_t(~(v >> 8 & 0xb0)); updateIpl(); } break;
        case 0x04: if (low) d.ocr = b; if (high) d.dcr = uint8_t(v >> 8); break;
        case 0x06: if (high) d.scr = uint8_t(v >> 8); if (low) { d.ccr = b & 0x7f; if (b & 0x80) d.csr |= 0x80; updateIpl(); } break;
        case 0x0a: put(d.mtc); break;
        case 0x0c: d.mac = (d.mac & ~(m << 16)) | x << 16; break;
        case 0x0e: d.mac = (d.mac & ~m) | x; break;
        case 0x14: d.dac = (d.dac & ~(m << 16)) | x << 16; break;
        case 0x16: d.dac = (d.dac & ~m) | x; break;
        }
        return;
    }
    if (a >= 0x8000 && a < 0x8080) { a &= 0x7e; if (high) m_s.mmu[a] = uint8_t(v >> 8); if (low) m_s.mmu[a + 1] = b; }
}

// ---- the SLAVE microcontroller

static const uint8_t kVolume[] = {
    0xff, 0xe4, 0xcb, 0xb5, 0xa2, 0x90, 0x80, 0x72, 0x66, 0x5b, 0x51, 0x48, 0x40, 0x39, 0x33, 0x2e, 0x29, 0x24, 0x20, 0x1d, 0x1a, 0x17, 0x14, 0x12,
    0x10, 0x0e, 0x0d, 0x0b, 0x0a, 0x09, 0x08, 0x07, 0x06, 0x06, 0x05, 0x05, 0x04, 0x04, 0x03, 0x03, 0x03, 0x02, 0x02, 0x02, 0x02 };

void CdiCore::answer(double seconds, int ch, std::initializer_list<uint8_t> bytes, uint8_t cmd)
{
    Channel& c = m_s.ch[ch];
    c = Channel();
    for (uint8_t b : bytes) c.buf[c.count++] = b;
    c.cmd = cmd;
    m_s.slaveAt = seconds < 0 ? INT64_MAX : now() + int64_t(seconds * clock());
}

uint16_t CdiCore::slave_r(int n)
{
    if (n > 3) return 0xff;
    Channel& c = m_s.ch[n];
    if (!c.count) return 0xff;
    uint8_t v = c.buf[c.index];
    if (!c.index && (c.cmd == 0xb0 || c.cmd == 0xb1 || c.cmd == 0xf0 || c.cmd == 0xf3 || c.cmd == 0xf4 || c.cmd == 0xf7)) { m_s.in2 = 0; updateIpl(); }
    c.index++;
    if (!--c.count) c = Channel();
    return v;
}

void CdiCore::slave_w(int ch, uint8_t d)
{
    auto clear = [&] { memset(m_s.inBuf, 0, sizeof m_s.inBuf); m_s.inIndex = m_s.inCount = 0; };
    if (ch > 3) return;
    if (ch == 1 && !m_s.inIndex) { clear(); return; }
    m_s.inBuf[m_s.inIndex] = d;
    if (++m_s.inIndex > 16) { if (m_s.inCount != 17) { clear(); return; } }
    const uint8_t* b = m_s.inBuf;
    const bool all = m_s.inIndex > 1 && m_s.inIndex == m_s.inCount;
    if (ch == 0) {
        if (b[0] < 0xc0) { if (m_s.inIndex == 1) m_s.inIndex = 0; return; }
        if (m_s.inIndex == 1) { m_s.inCount = 3; return; }
        if (all) { if (!m_s.begun) m_s.begun = 1; m_s.mx = (b[1] & 0x70) << 3 | (b[2] & 0x7f); m_s.my = (b[1] & 0x0f) << 6 | (b[0] & 0x3f); clear(); }
        return;
    }
    if (ch == 1) { if (all) clear(); return; }      // (the display on the front)
    if (ch == 2) {
        if (m_s.inIndex > 1) {
            if (!all) return;
            if (b[0] >= 0xc0 && b[0] < 0xd0) {
                uint32_t g = 0;
                for (int i = 1; i <= 4; i++) g = g << 8 | (b[i] < sizeof kVolume ? kVolume[b[i]] : 0);
                m_cdic.atten_w(g); m_s.inIndex = m_s.inCount = 0;
            } else clear();
            return;
        }
        if (d == 0x82) { m_s.mute = true; m_s.inIndex = m_s.inCount = 0; }
        else if (d == 0x83) { m_s.mute = false; m_s.inIndex = m_s.inCount = 0; }
        else if (d == 0x8a) { m_s.inIndex = m_s.inCount = 0; m_restart = true; }
        else if (d >= 0xc0 && d < 0xd0) m_s.inCount = 5;
        else if (d == 0xf0) m_s.inCount = 17;
        else clear();
        return;
    }
    if (m_s.inIndex > 1) {
        if (!all) return;
        if (b[0] == 0xb0) {
            uint8_t type = 0;
            if (m_disc.present()) { type = 1; for (auto& t : m_disc.tracks) if (!t.audio) type = 2; }
            answer(0.25, 3, { 0xb0, 0x00, type, 0x15 }, 0xb0);
        }
        clear();
        return;
    }
    switch (d) {
    case 0x80: case 0x81: case 0xb0: case 0xb1: m_s.inCount = 4; break;
    case 0xf0: answer(0.0001, 2, { 0xf0, 0x20, 0x20 }, d); m_s.inIndex = 0; break;
    case 0xf3: answer(0.0001, 2, { 0xf3, 1 }, d); m_s.inIndex = 0; break;
    case 0xf4: answer(0.0001, 2, { 0xf4, 0 }, d); m_s.inIndex = 0; break;
    case 0xf6: answer(-1, 2, { 0xf6, uint8_t(m_ntsc ? 1 : 2) }, d); m_s.inIndex = 0; break;
    case 0xf7: case 0xfa: case 0xfe: m_s.inIndex = 0; break;
    default: clear(); break;
    }
}

void CdiCore::pollPointer()
{
    // the pad: slowly at first, then faster
    float x = m_sx, y = m_sy;
    if (m_in & 15) { x = float(int(m_in >> 3 & 1) - int(m_in >> 2 & 1)); y = float(int(m_in >> 1 & 1) - int(m_in & 1)); }
    m_ramp = x != 0 || y != 0 ? std::min(1.f, m_ramp + 0.08f) : 0.f;
    float v = float(m_speed) * 2.0f * (0.35f + 0.65f * m_ramp);
    m_dx += x * v; m_dy += y * v;
    int dx = int(m_dx), dy = int(m_dy);
    m_dx -= float(dx); m_dy -= float(dy);
    uint8_t btn = uint8_t(m_in >> 4 & 7);
    // the player's own screen puts the pointer on "Play CD-i": a disc is started there
    if (m_s.begun && m_s.begun < 60) { m_s.begun++; if (m_auto && m_disc.present() && m_s.begun > 40) btn |= 1; }
    if (!dx && !dy && btn == m_s.btn) return;
    m_s.btn = btn;
    uint8_t bits = 1;
    if (btn & 1) bits |= 2;
    if (btn & 2) bits |= 4;
    if (btn & 4) bits |= 6;
    m_s.mx = std::clamp(m_s.mx + dx, 0, 767); m_s.my = std::clamp(m_s.my + dy, 0, 559);
    answer(0, 0, { uint8_t((m_s.mx & 0x380) >> 7 | bits << 3), uint8_t(m_s.mx & 0x7f), uint8_t((m_s.my & 0x380) >> 7), uint8_t(m_s.my & 0x7f) }, 0xf7);
}

// ---- sound

void CdiCore::play(const int16_t* l, const int16_t* r, int n, double rate)
{
    m_s.mute = false;
    if (m_q.rate != rate) { m_q.rate = rate; }
    if (m_q.s.size() > 2 * 44100) { m_q.s.erase(m_q.s.begin(), m_q.s.end() - 2 * 8192); m_q.pos = 0; }
    for (int i = 0; i < n; i++) { m_q.s.push_back(l[i]); m_q.s.push_back(r[i]); }
}

void CdiCore::mixFrame()
{
    static thread_local double due = 0;
    due += 44100.0 / refreshRate();
    int n = int(due); due -= n;
    double step = m_q.rate / 44100.0;
    size_t have = m_q.s.size() / 2;
    for (int i = 0; i < n; i++) {
        size_t p = size_t(m_q.pos);
        if (p + 1 >= have) { m_audio.push_back(0); m_audio.push_back(0); continue; }
        double f = m_q.pos - double(p);
        for (int c = 0; c < 2; c++) {
            double v = m_q.s[p * 2 + size_t(c)] * (1 - f) + m_q.s[p * 2 + 2 + size_t(c)] * f;
            m_audio.push_back(m_s.mute ? int16_t(0) : int16_t(v));
        }
        m_q.pos += step;
    }
    size_t used = std::min(size_t(m_q.pos), have);
    if (used) { m_q.s.erase(m_q.s.begin(), m_q.s.begin() + ptrdiff_t(used * 2)); m_q.pos -= double(used); }
    if (m_audio.size() > 44100) m_audio.erase(m_audio.begin(), m_audio.end() - 8820);
}

size_t CdiCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples & ~size_t(1), m_audio.size());
    std::copy(m_audio.begin(), m_audio.begin() + ptrdiff_t(n), out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + ptrdiff_t(n));
    return n;
}

// ---- running

void CdiCore::runFrame()
{
    bind();
    if (m_restart) reset();
    if (m_auto && !m_s.begun && m_s.now < 15 * int64_t(clock())) for (int i = 0; i < 3; i++) run();       // (the seconds it takes to look itself over go by quicker)
    pollPointer();
    run();
    m_busy = m_busyFor > 0;
    if (m_busyFor) m_busyFor--;
    mixFrame();
}

void CdiCore::run()
{
    const int64_t end = m_s.now + int64_t(clock() / refreshRate() + 0.5);
    while (m_s.now < end && !m_restart) {
        // what comes next
        const double lineLen = clock() / (m_vid.lines() == 262 ? 59.94 : 50.0) / m_vid.lines();
        const int64_t halfAt = m_s.lineAt + int64_t(lineLen * 784 / 1920), nextAt = m_s.lineAt + int64_t(lineLen + m_s.lineFrac);
        int64_t until = std::min({ end, m_s.half ? nextAt : halfAt, m_s.sectorAt, m_s.timerAt, m_s.slaveAt });
        if (until > m_s.now) {
            g_wait = 0; g_running = true;
            int ran = m68k_execute(int(std::min<int64_t>(until - m_s.now, 2000)));
            g_running = false;
            m_s.now += std::max(ran, 0) + g_wait;
            g_wait = 0;
        }
        if (m_s.now >= m_s.timerAt) { m_s.t0 = m_s.reload; m_s.tsr |= 0x80; m_s.timerAt += 96 * int64_t(0x10000 - m_s.t0); if (!m_s.timerInt) { m_s.timerInt = true; updateIpl(); } }
        if (m_s.now >= m_s.slaveAt) { m_s.slaveAt = INT64_MAX; m_s.in2 = 1; updateIpl(); }
        if (m_s.now >= m_s.sectorAt) { m_s.sectorAt += int64_t(clock() / 75); m_cdic.audio_tick(); m_cdic.sector_tick(); if (m_cdic.reading()) m_busyFor = 8; }
        if (!m_s.half && m_s.now >= halfAt) { m_s.half = true; m_vid.line = m_s.line; m_vid.lineEnd(); }
        if (m_s.half && m_s.now >= nextAt) {
            m_s.lineFrac += lineLen - double(nextAt - m_s.lineAt); m_s.lineAt = nextAt; m_s.half = false;
            if (++m_s.line >= m_vid.lines()) {
                m_s.line = 0;
                m_rows = m_vid.height();
                std::copy(m_out.begin(), m_out.begin() + ptrdiff_t(m_rows) * Mcd212::WIDTH, m_shown.begin());
                m_vid.frameStart();
            }
            m_vid.line = m_s.line;
            int y = m_s.line - m_vid.firstLine();
            if (y >= 0) {
                uint32_t* p = &m_out[size_t(y) * 2 * Mcd212::WIDTH];
                bool second = m_vid.secondField();
                m_vid.draw(second ? p : p + Mcd212::WIDTH, second ? p + Mcd212::WIDTH : p);
            }
        }
    }
}

// ---- saved states

bool CdiCore::saveState(std::vector<uint8_t>& out)
{
    bind();
    out.clear();
    auto put = [&](const void* p, size_t n) { out.insert(out.end(), static_cast<const uint8_t*>(p), static_cast<const uint8_t*>(p) + n); };
    const char head[4] = { 'C', 'D', 'I', '1' };
    put(head, 4);
    uint8_t ntsc = m_ntsc; put(&ntsc, 1);
    std::vector<uint8_t> cpu(m68k_state_size());
    m68k_state_get(cpu.data());
    put(cpu.data(), cpu.size());
    put(&m_s, sizeof m_s);
    put(static_cast<Mcd212State*>(&m_vid), sizeof(Mcd212State));
    put(static_cast<CdicState*>(&m_cdic), sizeof(CdicState));
    put(m_mem.data(), m_mem.size() * 2);
    put(m_nv, sizeof m_nv);
    put(m_out.data(), m_out.size() * 4);
    uint32_t n = uint32_t(m_q.s.size()); put(&n, 4); put(&m_q.pos, 8); put(&m_q.rate, 8); put(m_q.s.data(), n * 2);
    return true;
}

bool CdiCore::loadState(const std::vector<uint8_t>& in)
{
    const size_t fixed = 5 + m68k_state_size() + sizeof m_s + sizeof(Mcd212State) + sizeof(CdicState) + m_mem.size() * 2 + sizeof m_nv + m_out.size() * 4 + 20;
    if (in.size() < fixed || memcmp(in.data(), "CDI1", 4)) return false;
    bind();
    size_t at = 4;
    auto get = [&](void* p, size_t n) { memcpy(p, &in[at], n); at += n; };
    uint8_t ntsc; get(&ntsc, 1); m_ntsc = ntsc;
    m68k_state_set(&in[at]); at += m68k_state_size();
    get(&m_s, sizeof m_s);
    get(static_cast<Mcd212State*>(&m_vid), sizeof(Mcd212State));
    get(static_cast<CdicState*>(&m_cdic), sizeof(CdicState));
    get(m_mem.data(), m_mem.size() * 2);
    get(m_nv, sizeof m_nv);
    get(m_out.data(), m_out.size() * 4);
    uint32_t n; get(&n, 4); get(&m_q.pos, 8); get(&m_q.rate, 8);
    if (in.size() < at + n * 2) n = 0;
    m_q.s.resize(n); if (n) get(m_q.s.data(), n * 2);
    m_rows = m_vid.height();
    m_shown = m_out;
    m_restart = false;
    return true;
}
