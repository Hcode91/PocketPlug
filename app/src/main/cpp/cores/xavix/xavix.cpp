// PocketPlug - SSD XaviX plug-and-play TV games
// SPDX-License-Identifier: BSD-3-Clause
//
// Port of MAME's tvgames/xavix.cpp, xavix_m.cpp, xavix_v.cpp, xavix_math.cpp,
// xavix_adc.cpp (David Haywood, ramacat), BSD-3-Clause.

#include "xavix.h"
#include <cstddef>
#include <cmath>
#include <algorithm>
#include <set>
#include <cstdio>
#include <cstdlib>

namespace {
const double MAIN_CLOCK = 21477272.0;
const int LINES = 256;
const double CYC_PER_LINE = MAIN_CLOCK / 60.0 / LINES;
const int OUT_RATE = 48000;
}

// ---------------------------------------------------------------- setup

bool XavixCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    const std::vector<uint8_t>* second = nullptr;
    for (const auto& r : roms) {
        if (r.name == m_cfg.romName) {
            if (r.data.size() < m_cfg.romSize) { error = m_cfg.romName + " is too small"; return false; }
            m_romData.assign(r.data.begin(), r.data.begin() + m_cfg.romSize);
        } else if (r.name == m_cfg.romName2) {
            second = &r.data;
        } else if (m_cfg.ekara || m_cfg.bow) {
            // a song cartridge: a plain ROM of up to 4 MB, repeated over its space
            const size_t n = r.data.size();
            if (n < 0x10000 || n > 0x400000 || (n & (n - 1))) { error = r.name + " isn't a song cartridge"; return false; }
            m_cartData = r.data;
            m_cartLen = uint32_t(n);
        }
    }
    if (m_romData.empty()) { error = "Missing " + m_cfg.romName; return false; }
    if (!m_cfg.romName2.empty()) {
        if (!second) { error = "Missing " + m_cfg.romName2; return false; }
        size_t n = 0x10000;
        while (n < m_cfg.romAt2 + second->size()) n *= 2;
        m_romData.resize(n, 0);
        std::memcpy(m_romData.data() + m_cfg.romAt2, second->data(), second->size());
    }
    m_rom = m_romData.data();
    m_romLen = uint32_t(m_romData.size());
    m_snd.setCallbacks(this, sndRegs, sndRegsW, sndSamples);
    reset();
    return true;
}

void XavixCore::reset()
{
    // the EEPROM keeps its contents over a reset
    static uint8_t keep[sizeof(m_s.i2c.data)];
    bool had = m_eepromInit;
    if (had) std::memcpy(keep, m_s.i2c.data, sizeof(keep));
    // and so does battery-backed work RAM
    std::vector<uint8_t> backup(m_romLen > 1 && had ? m_s.ram + sizeof(m_s.ram) - m_cfg.backupRam : m_s.ram, m_romLen > 1 && had ? m_s.ram + sizeof(m_s.ram) : m_s.ram);
    std::memset(&m_s, 0, sizeof(m_s));
    m_s.serIdx = -1;
    std::memset(m_s.ram, 0xff, sizeof(m_s.ram));
    if (!backup.empty()) std::memcpy(m_s.ram + sizeof(m_s.ram) - backup.size(), backup.data(), backup.size());
    m_s.soundRegbase = 0x02;
    m_bow = {}; m_bow.at = m_cycle;
    m_s.timerLeft = -1;
    m_s.adcLatch = 0xff;
    m_s.rng = 0x12345678;
    if (had) std::memcpy(m_s.i2c.data, keep, sizeof(keep));
    else std::memset(m_s.i2c.data, 0xff, sizeof(m_s.i2c.data));
    m_eepromInit = true;
    m_s.i2c.sdar = 1;
    for (auto& p : m_pens) p = 0xff000000;
    std::fill(std::begin(m_out), std::end(m_out), 0xff000000u);
    m_snd.reset(0x80);

    std::memset(&m_cpu, 0, sizeof(m_cpu));
    std::memset(&m_scan, 0, sizeof(m_scan));
    std::memset(&m_ek, 0, sizeof(m_ek));
    std::memset(&m_ir, 0, sizeof(m_ir)); m_ir.level = 1; std::memset(&m_rod, 0, sizeof(m_rod)); std::memset(&m_swipe, 0, sizeof(m_swipe)); std::memset(&m_dial, 0, sizeof(m_dial)); std::memset(&m_eye, 0, sizeof(m_eye)); std::memset(m_ball, 0, sizeof(m_ball)); if (m_piano) m_piano->reset();
    m_mic.clear(); m_micPos = 0; m_micCycle = 0;
    m_cpu.sstackpos = 0xff;
    m_cpu.s = 0xfd;
    m_cpu.p = 0x34;
    m_cpu.pc = fetch(0xfffc) | (fetch(0xfffd) << 8);
    m_audio.clear();
    m_cycle = 0;
    m_foodExcite = false; m_foodStart = -1;
}

// ---------------------------------------------------------------- low bus

uint8_t XavixCore::txarray(uint16_t o) const
{
    if (o < 0x100) { o &= 0xff; return uint8_t((o >> 4) | (o << 4)); }
    if (o < 0x200) { o &= 0xff; return uint8_t((o >> 4) | (~o << 4)); }
    if (o < 0x300) { o &= 0xff; return uint8_t(((~o >> 4) & 0x0f) | (o << 4)); }
    if (o < 0x400) { o &= 0xff; return uint8_t(((~o >> 4) & 0x0f) | (~o << 4)); }
    if (o < 0x800) return m_s.txarray[0];
    if (o < 0xc00) return m_s.txarray[1];
    if (o < 0x1000) return m_s.txarray[2];
    return 0xff;
}

uint8_t XavixCore::lowBypass(uint16_t a)
{
    a &= 0x7fff;
#ifdef XAVIX_DEBUG
    static int wlo = -2, whi = 0;
    if (wlo == -2) { const char* e = getenv("XRDW"); if (e) { sscanf(e, "%x-%x", &wlo, &whi); } else wlo = -1; }
    if (wlo >= 0 && a >= wlo && a <= whi) { static std::set<uint32_t> seen; uint32_t k = (m_cpu.codebank << 16) | m_cpu.pc; if (seen.insert(k).second) fprintf(stderr, "read %04x pc %02x:%04x\n", a, m_cpu.codebank, m_cpu.pc); }
#endif
    if (a < 0x4000) return m_s.ram[a];
    if (a < 0x5000) return txarray(a & 0xfff);
    if (a >= 0x6000 && a < 0x6800) return m_s.sprite[a & 0x7ff];
    if (a >= 0x6800 && a < 0x6900) return m_s.palSh[a & 0xff];
    if (a >= 0x6900 && a < 0x6a00) return m_s.palL[a & 0xff];
    if (a >= 0x6a00 && a < 0x6a20) return m_s.segment[a & 0x1f];
    return 0;
}

uint8_t XavixCore::readBypass(uint32_t a)
{
    uint8_t bank = uint8_t(a >> 16);
    if (bank >= 0x80 || (a & 0xffff) >= 0x8000) return keysAt(a) ? busKeys() : rom(a);
    return lowBypass(uint16_t(a));
}

// ---------------------------------------------------------------- 24Cxx EEPROM (MAME i2cmem)

enum { I2C_IDLE, I2C_DEVSEL, I2C_ADDRHIGH, I2C_ADDRLOW, I2C_DATAIN, I2C_READSELACK, I2C_DATAOUT, I2C_RESET };

void XavixCore::i2cSda(int st)
{
    I2c& e = m_s.i2c;
    st &= 1;
    if (e.sdaw == st) return;
    e.sdaw = uint8_t(st);
    if (e.scl && e.sdar) {
        if (e.sdaw) {
            if (e.pageWritten > 0) {
                int mask = m_cfg.i2cSize - 1;
                int base = e.byteaddr & mask;
                int root = base & ~(m_cfg.i2cPage - 1);
                for (int i = 0; i < e.pageWritten; i++)
                    e.data[(root | ((base + i) & (m_cfg.i2cPage - 1))) & mask] = e.page[i];
                e.pageWritten = 0;
            }
            e.state = I2C_IDLE;
        } else {
            e.state = I2C_DEVSEL;
            e.bits = 0;
        }
    }
}

void XavixCore::i2cScl(int st)
{
    I2c& e = m_s.i2c;
    st &= 1;
    if (e.scl == st) return;
    e.scl = uint8_t(st);
    int mask = m_cfg.i2cSize - 1;
    switch (e.state) {
    case I2C_DEVSEL: case I2C_ADDRHIGH: case I2C_ADDRLOW: case I2C_DATAIN:
        if (e.bits < 8) {
            if (e.scl) { e.shift = uint8_t((e.shift << 1) | e.sdaw); e.bits++; }
        } else if (e.scl) {
            e.bits++;
        } else if (e.bits == 8) {
            switch (e.state) {
            case I2C_DEVSEL: {
                e.devsel = e.shift;
                int amask = 0xfe & ~(mask >> 7);
                if (e.devsel == 0) e.state = I2C_RESET;
                else if ((e.devsel & amask) != (0xa0 & amask)) e.state = I2C_IDLE;
                else if (!(e.devsel & 1)) e.state = I2C_ADDRLOW;   // parts up to 2 KB: no high address byte
                else e.state = I2C_READSELACK;
                break; }
            case I2C_ADDRHIGH:
                e.addresshigh = e.shift; e.state = I2C_ADDRLOW; break;
            case I2C_ADDRLOW:
                e.byteaddr = (e.shift | (((e.devsel & 0xfe) << 7) & mask));
                e.pageOffset = 0; e.pageWritten = 0;
                e.state = I2C_DATAIN;
                break;
            case I2C_DATAIN:
                e.page[e.pageOffset] = e.shift;
                if (++e.pageOffset == m_cfg.i2cPage) e.pageOffset = 0;
                if (++e.pageWritten > m_cfg.i2cPage) e.pageWritten = m_cfg.i2cPage;
                break;
            }
            if (e.state != I2C_IDLE) e.sdar = 0;
        } else {
            e.bits = 0;
            e.sdar = 1;
        }
        break;
    case I2C_READSELACK:
        e.bits = 0; e.state = I2C_DATAOUT;
        break;
    case I2C_DATAOUT:
        if (e.bits < 8) {
            if (e.scl) e.bits++;
            else {
                if (e.bits == 0) { e.shift = e.data[e.byteaddr & mask]; e.byteaddr++; }
                e.sdar = (e.shift >> 7) & 1;
                e.shift = uint8_t(e.shift << 1);
            }
        } else {
            if (e.scl) { if (e.sdaw) e.state = I2C_IDLE; e.bits = 0; }
            else e.sdar = 1;
        }
        break;
    case I2C_RESET:
        if (e.scl) { if (e.bits > 8) { e.state = I2C_IDLE; e.sdar = 1; } e.bits++; }
        break;
    }
}

// Bistro Kids' chopping board (MAME xavix_io_bistro_sensor.cpp, MagikalUnicorn): when the drive line falls,
// the food on the board answers with sixteen transitions whose spacing says what it is.
uint8_t XavixCore::foodSense()
{
    static const uint8_t half[10] = { 0x00, 0x77, 0x92, 0x85, 0x98, 0x5b, 0x43, 0x68, 0x4f, 0x38 };   // in CPU cycles
    int food = m_inputs >> 16 & 0xf;
    if (m_foodStart < 0 || food < 1 || food > 9) return 0;
    int64_t n = (m_cycle - m_foodStart) / half[food];
    return n >= 16 ? 0 : uint8_t(n & 1);
}

// ---------------------------------------------------------------- the card scanner

void XavixCore::scanSetup()
{
    uint8_t driven = m_s.io0Data & m_s.io0Dir;
    if ((driven & 0x80) && !(m_scan.setupBus & 0x80) && (m_scan.control & 1)) {
        scanTo(m_cycle);
        switch (driven & 0x70) {
        case 0x10: m_scan.regSel = driven & 0x0f; break;
        case 0x20: m_scan.regData = driven & 0x0f; break;
        case 0x40: if (!m_scan.running) { m_scan.running = 1; m_scan.status = 0; m_scan.next = m_cycle + 2048; } break;
        case 0x50: m_scan.running = m_scan.status = m_scan.pixel = m_scan.row = m_scan.column = 0; break;
        }
    }
    m_scan.setupBus = driven;
}

void XavixCore::scanControl()
{
    uint8_t c = m_s.io1Data & m_s.io1Dir & 0x21;
    if (c == m_scan.control) return;
    scanTo(m_cycle);
    if (!(c & 1) && (m_scan.control & 1)) m_scan.running = m_scan.status = m_scan.pixel = m_scan.row = m_scan.column = m_scan.regSel = m_scan.regData = 0;
    m_scan.control = c;
}

void XavixCore::scanTo(int64_t cycle)
{
    // frame sync on bit 1, pixel clock on bit 2 (64 cycles low, 64 high), 33 pixels a row, 2048 cycles between frames
    while (m_scan.running && m_scan.next <= cycle) {
        if (!(m_scan.status & 2)) {
            scanCapture();
            m_scan.row = m_scan.column = 0;
            m_scan.pixel = m_scan.image[0];
            m_scan.status = 2;
        } else if (!(m_scan.status & 4)) {
            m_scan.pixel = m_scan.image[m_scan.row * 32 + std::min<int>(m_scan.column, 31)];
            m_scan.status |= 4;
        } else {
            m_scan.status &= ~4;
            if (++m_scan.column == 33) {
                m_scan.column = 0;
                if (++m_scan.row == 32) { m_scan.status = 0; m_scan.next += 2048; continue; }
            }
        }
        m_scan.next += 64;
    }
}

void XavixCore::scanCapture()
{
    uint8_t* im = m_scan.image;
    if (!(m_scan.control & 0x20)) { std::memset(im, 0, 1024); return; }      // the slot is dark
    if (m_card < 1 || m_card > 120) {
        std::memset(im, 160, 1024);
        static const uint8_t marks[4][2] = { { 8, 6 }, { 24, 6 }, { 8, 24 }, { 24, 24 } };
        for (auto& k : marks) for (int y = k[1] - 1; y <= k[1] + 1; y++) for (int x = k[0] - 1; x <= k[0] + 1; x++) im[y * 32 + x] = 40;
        return;
    }
    std::memset(im, 48, 1024);
    im[0] = 1;
    for (int y = 0; y < 24; y++) for (int x = 0; x < 24; x++) {
        int v = int8_t(rom(uint32_t(0x20000 + m_card * 64 + (y / 3) * 8 + x / 3)));
        im[(y + 3) * 32 + x + 4] = uint8_t(std::max(17, std::min(55, int(std::floor(32 + 0.5 * v + 0.5)))));
    }
}

void XavixCore::io1Lines()
{
    if (m_cfg.cardScanner) scanControl();
    if (m_cfg.camTimed) eyeControl();
    if (m_cfg.foodSensor) {
        bool ex = m_s.io1Data & m_s.io1Dir & 1;
        if (ex != m_foodExcite) { m_foodExcite = ex; m_foodStart = ex ? -1 : m_cycle; }
    }
    if (!m_cfg.i2cSize) return;
    uint8_t dir = m_s.io1Dir, d = m_s.io1Data;
    if (m_mascot) m_mascot->write((dir & 0x20) ? (d >> 5 & 1) : 1, (dir & 0x40) ? (d >> 6 & 1) : 0);
    if (m_cfg.superXavix) {
        // SSD 2002 boards: undriven lines float high
        uint8_t v = uint8_t(d | ~dir);
        i2cSda(v >> m_cfg.sdaBit & 1);
        i2cScl(v >> m_cfg.sclBit & 1);
        return;
    }
    if (m_cfg.sclBit < 2) {        // the mahjong board pulls both lines up
        const uint8_t v = uint8_t(d | ~dir);
        i2cSda(v >> m_cfg.sdaBit & 1); i2cScl(v >> m_cfg.sclBit & 1);
        return;
    }
    i2cSda((dir & 0x08) ? (d >> 3 & 1) : 1);
    i2cScl((dir & 0x10) ? (d >> 4 & 1) : 0);
}

// ---- e-kara (MAME xavix_ekara_state): IO0 picks a matrix row, which is also a segment of the display; the digits are on IO1 ----

void XavixCore::ekaraIo0()
{
    const uint8_t select = m_s.io0Data & m_s.io0Dir, segment = select & 0x7f;
    m_ek.pending = segment && !(segment & (segment - 1)) && segment != (m_ek.select & 0x7f);
    m_ek.select = select;
}

void XavixCore::ekaraIo1()
{
    if (!m_ek.pending) return;
    const uint8_t segment = m_ek.select & 0x7f, d = m_s.io1Data & m_s.io1Dir;
    for (int i = 0; i < 2; i++)
        m_ek.digits[i] = uint8_t((d >> (3 - i) & 1) ? m_ek.digits[i] | segment : m_ek.digits[i] & ~segment);
    m_ek.pending = 0;
}

// ---- evio (MAME xavix_evio_state, xavix_io_evio_bow): a bow drawn over two optical sensors, a quarter turn of their pattern every 250 us ----

void XavixCore::bowTo(int64_t t)
{
    static const int64_t STEP = int64_t(MAIN_CLOCK / 4000);
    while (m_bow.at + STEP <= t) {
        m_bow.at += STEP;
        for (int i = 0; i < 2; i++) {
            int32_t& left = m_bow.left[i];
            if (left > 0) { m_bow.phase[i] = (m_bow.phase[i] + 1) & 3; left--; }
            else if (left < 0) { m_bow.phase[i] = (m_bow.phase[i] - 1) & 3; left++; }
        }
    }
}

void XavixCore::bowFrame()
{
    bowTo(m_cycle);
    for (int i = 0; i < 2; i++) {
        const int keys = int(m_inputs >> (17 + i * 2) & 1) - int(m_inputs >> (16 + i * 2) & 1);
        const float x = keys ? keys * 0.6f : std::max(-1.0f, std::min(1.0f, m_ax[i]));
        m_bow.left[i] = std::max(-255, std::min(255, m_bow.left[i] + int(std::lround(x * 64))));
    }
}

void XavixCore::micInput(const int16_t* mono, size_t n, int rate)
{
    if (!(m_cfg.ekara || m_cfg.voices) || rate <= 0) return;
    m_micRate = rate;
    m_mic.insert(m_mic.end(), mono, mono + n);
    // no more than a tenth of a second behind the singer
    const size_t most = size_t(rate / 10);
    if (m_mic.size() > most) { m_mic.erase(m_mic.begin(), m_mic.end() - most); m_micPos = 0; }
}

uint8_t XavixCore::micSample() const
{
    const size_t i = size_t(m_micPos + double(m_cycle - m_micCycle) * m_micRate / MAIN_CLOCK);
    return i < m_mic.size() ? uint8_t(0x80 + (m_mic[i] >> 8)) : 0x80;
}

// ---- infra-red motion controllers (MAME xavix_io_ir_motion, xavix_io_crok_controllers) ----

void XavixCore::ioEvent(int n)
{
    if (!(m_s.ioeventEnable >> n & 1)) return;
    m_s.ioeventActive |= uint8_t(1 << n);
    m_s.irqSource |= 0x08;
    updateIrqs();
}

void XavixCore::irFrame()
{
    // [controller][guard][strength]
    static const uint8_t report[2][2][4] = { { { 0x75, 0x5d, 0x4b, 0x2d }, { 0x69, 0x57, 0x37, 0x15 } }, { { 0x73, 0x59, 0x45, 0x2b }, { 0x65, 0x51, 0x31, 0x13 } } };
    if (m_ir.phase) return;
    const uint32_t in = m_inputs >> 16;
    if (m_cfg.irKind == 3) {
        // the ball: its keys and the strength of the throw, then the same turned over; the bat: still, swung (the game starts and hits on this one, MAME has it as the bunt) or held out
        static const uint8_t bat[3] = { 0x43, 0x4a, 0x51 };
        const uint32_t v = (in & 15) << 2 | (in & 0x40 ? 3 : in & 0x20 ? 2 : in & 0x10 ? 1 : 0);
        m_ir.code[0] = v << 8 | (v ^ 0x7f) << 1 | 0x80000000u;
        m_ir.code[1] = 1u | uint32_t(bat[in & 0x80 ? 1 : in >> 7 & 2]) << 1 | 0x80000000u;
    } else if (m_cfg.irKind == 4) {
        const uint32_t was = m_swung; m_swung = in & 1;
        m_ir.code[0] = (in & 1) && !was ? 0x100 : 0; m_ir.code[1] = 0;
    } else if (m_cfg.irKind == 5) {
        // both rackets always report (MAME xavix_io_tfit_rackets): which one, the swing's strength, the two buttons, odd parity
        for (int i = 0; i < 2; i++) {
            const uint32_t b = in >> (5 * i) & 0x1f;
            const uint32_t strength = b & 0x10 ? 3 : b & 8 ? 2 : b & 4 ? 1 : 0;
            uint32_t d = 0x80 | uint32_t(i) | strength << 1 | (b & 1) << 6 | (b & 2) << 4;
            d |= __builtin_popcount(d & 0x67) & 1 ? 0x08 : 0x10;
            m_ir.code[i] = (d ^ 0xff) << 5 | (d & 1) << 4 | 0x0f;
        }
    } else for (int i = 0; i < 2; i++) {
        const bool swing = in >> i & 1, guard = in >> (2 + i) & 1, soft = in >> (4 + i) & 1;
        const int strength = m_cfg.irKind == 0 ? 3 : m_cfg.irKind == 1 ? (swing ? 1 : 0) : swing ? 3 : soft ? 1 : 0;
        m_ir.code[i] = swing || guard || (soft && m_cfg.irKind == 2) ? report[i][guard][strength] : 0;
    }
    if (!m_ir.code[0] && !m_ir.code[1]) return;
    m_ir.phase = 1;
    m_ir.left = int32_t(MAIN_CLOCK / 500);     // 2 ms after the picture
}

void XavixCore::irTick()
{
    const int32_t BIT_TIME = m_cfg.irBit;
    const int top = m_cfg.irKind == 5 ? 12 : 7;
    const bool framed = m_cfg.irKind == 3;       // a start cell, then the bits from the lowest up, then a stop cell
    auto start = [&](int from) {
        while (from < 2 && !m_ir.code[from]) from++;
        if (from > 1) { m_ir.phase = 0; m_ir.level = 1; return; }
        m_ir.report = uint8_t(from); m_ir.shift = m_ir.code[from]; m_ir.bits = uint8_t(framed ? (from ? 8 : 15) + 1 : m_cfg.irKind == 4 ? 9 : m_cfg.irKind == 5 ? 13 : 8);
        m_ir.phase = 2;
        if (framed) { m_ir.level = 0; m_ir.left += 0x83 * 64 * 2; }
        else { m_ir.level = m_ir.shift >> top & 1; m_ir.left += BIT_TIME; }
        ioEvent(0);
    };
    if (m_ir.phase == 1) start(0);
    else if (m_ir.phase == 3) start(m_ir.report + 1);
    else if (--m_ir.bits) {
        if (framed) { m_ir.level = m_ir.shift & 1; m_ir.shift >>= 1; }
        else { m_ir.shift <<= 1; m_ir.level = m_ir.shift >> top & 1; }
        m_ir.left += BIT_TIME;
    } else {
        m_ir.level = 1;
        if (framed || (m_ir.report == 0 && m_ir.code[1])) { m_ir.phase = 3; m_ir.left += BIT_TIME; } else m_ir.phase = 0;
    }
}

// ---- the card slot of Excite Stage (MAME xavix_io_card): dark and light stripes, an event at every edge ----

void XavixCore::swipe(int card)
{
    // raw patterns, and in bits 24-25 how many edges end them: the game's own tables at $00e749 and $00e7c5, turned round (MAME)
    static const uint32_t CARDS[0x7c] = {
        0x023a00a0, 0x02390050, 0x033c8000, 0x02378140, 0x02384028, 0x012f41f4, 0x0232c0f0, 0x0235c014,
        0x023421a4, 0x02352130, 0x012ea1f4, 0x0233a098, 0x02346098, 0x012d61f4, 0x0230e154, 0x012fe1e0,
        0x02381050, 0x02331168, 0x02329154, 0x012d91f4, 0x02365050, 0x012d51f4, 0x012cd1f4, 0x0231d188,
        0x02343098, 0x012d31f4, 0x0230b078, 0x0233b028, 0x02347014, 0x012b71f4, 0x0232f028, 0x012df0f0,
        0x023608c4, 0x02330968, 0x02348988, 0x012d89f4, 0x02344930, 0x012d49f4, 0x012cc9f4, 0x012fc8f0,
        0x023228b4, 0x02352828, 0x012ca9f4, 0x0233a850, 0x023468a0, 0x02376800, 0x012ee9a4, 0x0231e940,
        0x023618a0, 0x02351940, 0x02389800, 0x02339940, 0x02345814, 0x012b59f4, 0x0232d828, 0x012dd8f0,
        0x023038f0, 0x023138c4, 0x012ab9f4, 0x012fb898, 0x023078c4, 0x012979f4, 0x012ef988, 0x012bf968,
        0x023005f4, 0x02350530, 0x023284f0, 0x012d85f4, 0x02364428, 0x02334498, 0x012cc5f4, 0x012fc478,
        0x023225a4, 0x02352450, 0x012ea5d8, 0x012ba5f4, 0x02346450, 0x02316498, 0x012ae5f4, 0x0231e414,
        0x02361414, 0x012d15f4, 0x02349428, 0x012f94f0, 0x023054b4, 0x012b55f4, 0x0232d428, 0x0231d450,
        0x023034f0, 0x02333504, 0x012cb5d8, 0x0129b5f4, 0x012e74f0, 0x02317428, 0x0230f414, 0x0027f5f4,
        0x02340c98, 0x02310d54, 0x02308de0, 0x012b8df4, 0x02344c28, 0x012b4df4, 0x012ecde0, 0x0129cdf4,
        0x02322c98, 0x02312d88, 0x012aadf4, 0x0231ad04, 0x02306c98, 0x02316c14, 0x0128edf4, 0x012fec50,
        0x02341c50, 0x012f1da4, 0x012c9dd8, 0x01299df4, 0x012e5c78, 0x012f5c98, 0x0128ddf4, 0x012fdc28,
        0x012e3c78, 0x012d3cf0, 0x012cbc78, 0x0027bdf4,
    };
    if (m_cfg.cardCode) {
        // a one, the code from its low bit and how many bits it lacks to a multiple of eight; an extra stripe ends the light ones
        if (card < 1 || card > 172 || m_swipe.count) return;
        const int ones = __builtin_popcount(unsigned(card));
        m_swipe.pattern = uint32_t((8 - ones) & 7) << 10 | 0x2000;
        for (int b = 0; b < 8; b++) m_swipe.pattern |= uint32_t(card >> (7 - b) & 1) << (b + 2);
        m_swipe.count = ones <= 2 ? 17 : 16; m_swipe.index = 0; m_swipe.left = 1;
        return;
    }
    if (card < 0 || card >= 0x7c || m_swipe.count) return;
    m_swipe.pattern = CARDS[card] & 0xffffff; m_swipe.count = uint8_t(23 + (CARDS[card] >> 24 & 3));
    m_swipe.index = 0; m_swipe.left = 1;
}

void XavixCore::swipeTick()
{
    ioEvent(m_cfg.cardCode ? 3 : 2);
    if (++m_swipe.index >= m_swipe.count) { m_swipe.count = 0; return; }
    if (m_cfg.cardCode) { m_swipe.left += int32_t(MAIN_CLOCK * 2 * (m_swipe.pattern >> (m_swipe.index - 1) & 1 ? 0.004 : 0.002)); return; }   // (the SSD 2002 counts twice as fast)
    const int n = m_swipe.index, bit = n - 1;
    m_swipe.left += n == 1 ? int32_t(MAIN_CLOCK * 0.016) : (n == 2 ? 0x1800 : bit < 24 && (m_swipe.pattern >> bit & 1) ? 0x2000 : 0x1000) * 34 * 2;
}

// ---- dials, keyboards and a golf club ----

void XavixCore::dialFrame()
{
    const uint32_t k = m_inputs >> 16;
    if (m_cfg.dialSpins) {
        const float s = std::fabs(m_ax[0]) > 0.15f && m_analogSet ? std::max(-1.0f, std::min(1.0f, m_ax[0])) * 24.0f : 0.0f;
        m_dial.count = uint8_t(m_dial.count + int(s) + (k & 2 ? 10 : 0) + (k & 4 ? 24 : 0) - (k & 1 ? 10 : 0));
        return;
    }
    const uint8_t way = uint8_t(k & 3);
    if (!way || way == 3) { m_dial.held = 0; m_dial.wait = 0; return; }
    if (way != m_dial.held) { m_dial.held = way; m_dial.wait = 18; }
    else if (--m_dial.wait) return;
    else m_dial.wait = 6;
    m_dial.count = uint8_t(m_dial.count + (way == 2 ? m_cfg.dialStep : -m_cfg.dialStep));
}

// a club key plays a whole stroke: the head at the ball, drawn back towards the player (down the picture) and swung through towards the TV.
// A finger on the picture is the club head itself, at its own speed.
void XavixCore::swingClub()
{
    const uint32_t k = m_inputs >> 16 & 7;
    if (!m_dial.held && k) { m_dial.held = k & 4 ? 3 : k & 2 ? 2 : 1; m_dial.swing = 0; }
    if (!m_dial.held) return;
    static const float SPEEDS[2][4] = { { 0, 0.20f, 0.32f, 0.6f }, { 0, 0.36f, 0.68f, 0.9f } };   // the later game wants a brisker one
    const float* SPEED = SPEEDS[m_cfg.camTimed ? 1 : 0];
    enum { AT_BALL = 14, BACK = 12 };
    const int t = m_dial.swing;
    float y = t < AT_BALL ? 0.1f : t < AT_BALL + BACK ? 0.1f + 0.1f * (t - AT_BALL) : 1.3f - SPEED[m_dial.held] * (t - AT_BALL - BACK);
    if (y < -1.4f) { m_bx[0] = m_by[0] = 4.0f; if (!k) m_dial.held = 0; return; }
    m_dial.swing++;
    m_bx[0] = 0; m_by[0] = y;
}

// Mail Cot's rows: IO0 picks the first eight and IO1 bit 0 the ninth (MAME xavix_epo_mail_state)
uint8_t XavixCore::busKeys() const
{
    const int key = int(m_inputs >> 24 & 0x7f) - 1;
    const uint32_t rows = uint32_t(m_s.io0Data & m_s.io0Dir) | uint32_t(m_s.io1Data & m_s.io1Dir & 1) << 8;
    uint8_t v = 0;
    if (key >= 0 && key < 72 && (rows >> (key >> 3) & 1)) v |= uint8_t(1 << (key & 7));
    if ((m_inputs >> 16 & 1) && (rows >> 6 & 1)) v |= 1;
    return v;
}

// Hello Kitty's sheet: a key joins two of twelve lines, IO0 and then IO1 bits 0-2 and 4 (MAME superxavix_epo_kabj_state)
uint16_t XavixCore::keySheet() const
{
    static const uint8_t JOIN[60][2] = {
        { 2, 4 }, { 3, 4 }, { 0, 5 }, { 1, 5 }, { 2, 5 }, { 4, 5 }, { 0, 6 }, { 1, 6 }, { 2, 6 }, { 3, 6 }, { 5, 6 }, { 0, 7 }, { 1, 7 }, { 2, 7 }, { 3, 7 }, { 5, 7 },
        { 6, 7 }, { 0, 8 }, { 1, 8 }, { 2, 8 }, { 4, 8 }, { 5, 8 }, { 6, 8 }, { 7, 8 }, { 0, 9 }, { 2, 9 }, { 3, 9 }, { 4, 9 }, { 5, 9 }, { 6, 9 }, { 8, 9 }, { 0, 10 },
        { 1, 10 }, { 2, 10 }, { 3, 10 }, { 5, 10 }, { 1, 9 }, { 7, 10 }, { 7, 9 }, { 9, 10 }, { 1, 11 }, { 2, 11 }, { 3, 11 }, { 4, 11 }, { 5, 11 }, { 7, 11 }, { 8, 11 }, { 9, 11 },
        { 10, 11 }, { 0, 11 }, { 6, 10 }, { 8, 10 }, { 6, 11 }, { 3, 8 }, { 4, 10 }, { 0, 1 }, { 1, 2 }, { 1, 3 }, { 1, 4 }, { 4, 6 } };
    uint16_t v = uint16_t(m_s.io0Data & m_s.io0Dir);
    const uint8_t d = m_s.io1Data & m_s.io1Dir;
    v |= uint16_t((d & 7) << 8 | (d >> 4 & 1) << 11);
    const int key = int(m_inputs >> 24 & 0x7f) - 1;
    if (key >= 0 && key < 60) { const uint16_t a = uint16_t(1 << JOIN[key][0]), b = uint16_t(1 << JOIN[key][1]); if (v & (a | b)) v |= a | b; }
    return v;
}

// ---- the camera of Ryo Ishikawa Excite Golf (MAME xavix_analog_image_sensor_device) ----

#ifdef XAVIX_DEBUG
static int xFrameNo2 = 0;
#endif
void XavixCore::eyeSetup()
{
    const uint8_t driven = uint8_t((m_s.io0Data & m_s.io0Dir) | (m_s.sxOut[0] & m_s.sxDir[0]));
    if ((driven & 0x80) && !(m_eye.bus & 0x80) && (m_eye.control & 1)) {
        if ((driven & 0x70) == 0x40 && !m_eye.running) { m_eye.running = 1; m_eye.status = 4; m_eye.left = 2048; }
        if ((driven & 0x70) == 0x50) m_eye.running = m_eye.status = m_eye.pixel = 0;
    }
    m_eye.bus = driven;
}

void XavixCore::eyeControl()
{
    const uint8_t c = uint8_t(((m_s.io1Data & m_s.io1Dir) | (m_s.sxOut[1] & m_s.sxDir[1])) & 0x21);
    if (!(c & 1) && (m_eye.control & 1)) m_eye.running = m_eye.status = m_eye.pixel = 0;
    m_eye.control = c;
}

void XavixCore::eyeTick()
{
    const auto look = [&] { return cameraPixel(m_eye.row, std::min<int>(m_eye.column, 31), m_eye.led); };
    if (!(m_eye.status & 2)) {
        m_eye.row = m_eye.column = 0; m_eye.led = m_eye.control >> 5 & 1; m_eye.status = 2; m_eye.pixel = look();
    } else if (!(m_eye.status & 4)) {
        m_eye.pixel = look(); m_eye.status |= 4;
    } else {
        m_eye.status &= ~4;
        if (++m_eye.column == 33) {
            m_eye.column = 0;
#ifdef XAVIX_DEBUG
            if (m_eye.row == 31 && getenv("XEYE") && xFrameNo2 > atoi(getenv("XEYE"))) { int mx = 0, sum = 0; for (int r = 0; r < 32; r++) for (int c = 0; c < 32; c++) { int v = cameraPixel(r, c, m_eye.led); mx = std::max(mx, v); sum += v; } fprintf(stderr, "eye f%d led %d max %d sum %d at %.2f %.2f\n", xFrameNo2, m_eye.led, mx, sum, m_bx[0], m_by[0]); }
#endif
            if (++m_eye.row == 32) { m_eye.status = 4; m_eye.left += 2048; ioEvent(1); return; }
        }
    }
    m_eye.left += 40;
}

void XavixCore::rollBalls()
{
    const uint32_t k = m_cfg.balls == 1 ? m_inputs >> 16 : 0;
    for (int b = 0; b < (m_cfg.balls == 1 ? 2 : 1); b++) {
        const int at = m_cfg.balls == 1 ? b * 2 : 2, d = int(k >> (b * 4) & 15);
        float x = m_ax[b], y = m_ay[b];
        if (const int n = int(m_inputs >> 24 & 0x7f); m_cfg.balls == 2 && n >= 76 && n < 80) { x = n == 78 ? -0.3f : n == 79 ? 0.3f : 0; y = n == 76 ? -0.3f : n == 77 ? 0.3f : 0; }   // a gamepad's cross moves the mouse
        if (d) { x = float(d >> 3 & 1) - float(d >> 2 & 1); y = float(d >> 1 & 1) - float(d & 1); }
        const float most = m_cfg.balls == 1 ? 40.0f : 14.0f;
        m_ball[at] = uint8_t(m_ball[at] + int(std::lround(std::max(-1.0f, std::min(1.0f, x)) * most)));
        m_ball[at + 1] = uint8_t(m_ball[at + 1] + int(std::lround(std::max(-1.0f, std::min(1.0f, y)) * most)) * -1);
    }
}

void XavixCore::pianoLines()
{
    // the piano's keys from F3 up, and where each sits in the word its controller sends
    static const uint8_t AT[24] = { 23, 8, 22, 7, 21, 9, 20, 0, 5, 1, 6, 4, 3, 14, 2, 12, 15, 13, 16, 19, 10, 18, 11, 17 };
    uint32_t held = 0;
    for (int i = 0; i < 24; i++) if (m_inputs >> i & 1) held |= 1u << AT[i];
    const uint8_t d = m_s.sxOut[0], on = m_s.sxDir[0];
    m_piano->serial(d >> 6 & 1, on >> 6 & 1, d >> 7 & 1, on >> 7 & 1);
    m_piano->pianoLine(d >> 5 & 1, on >> 5 & 1, held);
    const uint8_t v = uint8_t(m_s.sxOut[2] | ~m_s.sxDir[2]);
    m_piano->i2c(v >> 4 & 1, v >> 5 & 1);
}

uint8_t XavixCore::ioRead(int port)
{
    uint8_t in = port ? uint8_t((m_inputs >> 8) | m_cfg.in1Default) : uint8_t(m_cfg.camPointer ? m_inputs & 0xe0 : m_inputs);   // (a camera sword's buttons are cuts)
    if (port && m_mat2) in |= 0x02;
    if (m_cfg.ekara) {
        in = 0;
        if (port) for (int row = 0; row < 7; row++) if (m_ek.select >> row & 1) in |= uint8_t(m_inputs >> (row * 2) & 3);
    }
    if (port && m_cfg.bow) {
        static const uint8_t GRAY[4] = { 0, 2, 3, 1 };
        bowTo(m_cycle);
        in = uint8_t((in & 0xe0) | 0x10 | GRAY[m_bow.phase[0]] | GRAY[m_bow.phase[1]] << 2);
    }
    if (port && m_cfg.irMotion) in = uint8_t((in & ~0x01) | m_ir.level);
    if (!port && m_cfg.reel) in = uint8_t((in & ~0x04) | (m_rod.phase & 1) << 2);
    if (m_cfg.cardSwipe) {
        const uint8_t sel = m_s.io1Data & m_s.io1Dir;
        in = port ? 0 : uint8_t((sel & 1 ? m_inputs & 0xff : 0) | (sel & 2 ? m_inputs >> 8 & 0xff : 0));
    }
    if (m_cfg.keyboard == 2) { const uint16_t v = keySheet(); in = port ? uint8_t((v >> 8 & 7) | (v >> 11 & 1) << 4 | (m_inputs >> 8 & 0xe0)) : uint8_t(v); }
    if (m_cfg.exPad || m_cfg.piano) in = 0;
    if (port && m_cfg.camTimed) in = uint8_t((in & ~0x06) | m_eye.status);
    if (port && m_mascot) in = m_mascot->port();
    if (port && m_cfg.lotrIo) {
        m_s.rng = m_s.rng * 1103515245u + 12345u;
        in = uint8_t((in & ~0x06) | ((m_s.rng >> 16) & 0x06));
    }
    if (port && m_cfg.camera && !m_cfg.camOnEx && !m_cfg.camTimed) in = uint8_t((in & ~0x06) | cameraClock());
    if (port && m_cfg.cardScanner) { scanTo(m_cycle); in = uint8_t((in & ~0x06) | m_scan.status); }
    if (port && m_cfg.foodSensor) in = uint8_t((in & ~0x02) | (foodSense() << 1));
    if (port && m_cfg.drumSerial) in = uint8_t((in & ~0x01) | m_s.serLine);
    if (port && m_cfg.i2cSize) {
        int sda = (m_s.i2c.state == I2C_IDLE) ? m_s.i2c.sdaw : m_s.i2c.sdar;
        in = uint8_t((in & ~(1 << m_cfg.sdaBit)) | (sda << m_cfg.sdaBit));
    }
    uint8_t dir = port ? m_s.io1Dir : m_s.io0Dir;
    uint8_t data = port ? m_s.io1Data : m_s.io0Data;
    return uint8_t((in & ~dir) | (data & dir));
}

#ifdef XAVIX_DEBUG
static int xFrameNo = 0;
#endif
uint8_t XavixCore::lowRead(uint16_t a)
{
    a &= 0x7fff;
#ifdef XAVIX_DEBUG
    static int wlo = -2, whi = 0;
    if (wlo == -2) { const char* e = getenv("XRDW"); if (e) { sscanf(e, "%x-%x", &wlo, &whi); } else wlo = -1; }
    if (wlo >= 0 && a >= wlo && a <= whi) { static std::set<uint32_t> seen; uint32_t k = (m_cpu.codebank << 16) | m_cpu.pc; if (seen.insert(k).second) fprintf(stderr, "read %04x pc %02x:%04x\n", a, m_cpu.codebank, m_cpu.pc); }
#endif
    if (a < 0x4000) return m_s.ram[a];
    if (a < 0x5000) return txarray(a & 0xfff);
    if (a < 0x6000) return 0;
    if (a < 0x6800) return m_s.sprite[a & 0x7ff];
    if (a < 0x6900) return m_s.palSh[a & 0xff];
    if (a < 0x6a00) return m_s.palL[a & 0xff];
    if (a < 0x6a20) return m_s.segment[a & 0x1f];
    if (a >= 0x7400 && a < 0x7580) return m_s.soundRam[a - 0x7400];
    if (m_cfg.superXavix) {
        if (a >= 0x6f78 && a <= 0x6f7f) return sxPalRead(a - 0x6f78);
        if ((a >= 0x6a40 && a < 0x6a80) || (a >= 0x6c00 && a < 0x6e00) || (a >= 0x6f60 && a < 0x6fc8)) return m_s.sxRam[a - 0x6a00];
        if (a >= 0x7a10 && a <= 0x7a12) return m_s.sxDir[a - 0x7a10];
        if (a >= 0x7a20 && a <= 0x7a22) return m_s.sxOut[a - 0x7a20];
        if (a >= 0x7a30 && a <= 0x7a32) {
            int i = a - 0x7a30;
            uint8_t in = uint8_t(m_cfg.exDefault[i] | (i == 0 && !m_cfg.keyboard && !m_cfg.exPad && !m_cfg.piano ? (m_inputs >> 16) : 0));
            if (m_cfg.keyboard == 2) in = uint8_t(m_cfg.exDefault[i] | (i == 1 ? m_inputs >> 8 & 0xe0 : i == 2 ? m_inputs >> 16 & 1 : 0));
            if (m_cfg.exPad && i == 2) in = uint8_t(m_inputs & 0x3f);
            if (m_cfg.exPad && i == 1 && m_cfg.i2cSize) in = uint8_t(ioRead(1));
            if (m_cfg.piano) in = i == 0 ? uint8_t(m_piano->data << 7 | ((m_inputs >> 24 & 0x7f) == 75 ? 0x10 : 0)) : i == 1 ? m_piano->pianoData : uint8_t((m_piano->state ? m_piano->out : 1) << 5);
#ifdef XAVIX_DEBUG
            { static const char* ex[3] = { getenv("XEX0"), getenv("XEX1"), getenv("XEX2") }; static int from = getenv("XEXF") ? atoi(getenv("XEXF")) : 0;
              if (ex[i] && xFrameNo >= from && xFrameNo < from + 15) in ^= uint8_t(strtoul(ex[i], 0, 16)); }
#endif
            if (i == 1 && m_cfg.camera && m_cfg.camOnEx) in = uint8_t((in & ~0x04) | (cameraClock() & 0x04));
            return uint8_t((in & ~m_s.sxDir[i]) | (m_s.sxOut[i] & m_s.sxDir[i]));
        }
    }
    switch (a) {
    case 0x6fc8: case 0x6fc9: case 0x6fca: case 0x6fcb: case 0x6fcc: case 0x6fcd: case 0x6fce: case 0x6fcf:
        return m_s.tmap1[a & 7];
    case 0x6fd0: case 0x6fd1: case 0x6fd2: case 0x6fd3: case 0x6fd4: case 0x6fd5: case 0x6fd6: case 0x6fd7:
        return m_s.tmap2[a & 7];
    case 0x6fd8: return m_s.spritereg;
    case 0x6fe0: return 0;
    case 0x6fe8: return m_s.arenaStart;
    case 0x6fe9: return m_s.arenaEnd;
    case 0x6fea: m_s.arenaControl ^= 0x40; return m_s.arenaControl;
    case 0x6ff0: return m_s.colmixSh;
    case 0x6ff1: return m_s.colmixL;
    case 0x6ff2: return m_s.colmixCtrl;
    case 0x6ff8: return m_s.videoCtrl;
    case 0x6ff9: return 0x00;           // NTSC
    case 0x6ffa: return m_s.posirqX;
    case 0x6ffb: return m_s.posirqY;
    case 0x6ffc: case 0x6ffd: case 0x6ffe: case 0x6fff: case 0x7b18: case 0x7b19: case 0x7b1a: case 0x7b1b: {
        if (!m_cfg.lightGuns) return 0xff;
        const int g = a >= 0x7b00;
        const float v = (a & 2) ? m_ay[g] : m_ax[g];
        return (a & 1) ? 0 : uint8_t(std::max(0.0f, std::min(255.0f, 128.0f + v * 127.0f))); }
    case 0x75f0: case 0x75f1: return m_s.soundStartStop[a & 1];
    case 0x75f2: case 0x75f3: return 0;
    case 0x75f4: case 0x75f5: {
        soundSync();
        uint8_t r = 0;
        for (int i = 0; i < 8; i++) if (m_snd.voiceEnabled((a & 1) * 8 + i)) r |= 1 << i;
        return r; }
    case 0x75f6: return m_snd.volumeR();
    case 0x75f7: return m_s.soundRegbase & 0x3f;
    case 0x75f8: return m_s.cyclerate;
    case 0x75f9: return m_snd.mixerR();
    case 0x75fa: case 0x75fb: case 0x75fc: case 0x75fd: return m_s.tp[a - 0x75fa];
    case 0x75fe: return m_s.soundIrqStatus;
    case 0x75ff: return m_snd.dacR();
    case 0x7900: case 0x7901: case 0x7902: return m_s.extbus[a - 0x7900];
    case 0x7980: return 0;
    case 0x7981: case 0x7982: case 0x7983: return m_s.dmaSrc[a - 0x7981];
    case 0x7984: case 0x7985: return m_s.dmaDst[a - 0x7984];
    case 0x7986: case 0x7987: return m_s.dmaLen[a - 0x7986];
    case 0x7a00: return ioRead(0);
    case 0x7a01: return ioRead(1);
    case 0x7a02: return m_s.io0Dir;
    case 0x7a03: return m_s.io1Dir;
    case 0x7a80: return m_s.ioeventEnable;
    case 0x7a81: return m_s.ioeventActive;
    case 0x7b00: case 0x7b01: case 0x7b10: case 0x7b11: if (m_cfg.balls && (m_cfg.balls == 1 || (a & 0x10))) return m_ball[(a >> 3 & 2) | (a & 1)]; return m_cfg.dial == int((a >> 3 & 2) | (a & 1)) ? m_dial.count : 0xff;
    case 0x7b80: return m_s.adcLatch;
    case 0x7b81: m_s.rng = m_s.rng * 1103515245u + 12345u; return uint8_t(m_s.rng >> 16);
    case 0x7c00: return m_s.timerControl;
    case 0x7c01: return m_s.timerBase;
    case 0x7c02: return m_s.timerFreq;
    case 0x7c03:
        // left free-running from $FF and used as a stopwatch for the chopping board's pulses
        if (m_cfg.foodSensor) return uint8_t(0xff - (m_cycle >> ((m_s.timerFreq & 0x0f) + 1)));
        return m_s.timerCur;
    case 0x7ff0: return uint8_t((m_s.sgnMpd ? 0x80 : 0) | (m_s.mpr & 0x40) | (m_s.mpr & 0x07));
    case 0x7ff1: return (m_s.mpr & 0x40) ? uint8_t(m_s.mult[1] ^ m_s.mult[0]) : (m_s.mpr & 0x08) ? m_s.mult[1] : m_s.mult[0];
    case 0x7ff2: return uint8_t(m_s.mad | (m_s.sgnMpd ? 2 : 0) | m_s.sgnMpr);
    case 0x7ff3: return m_s.mpd;
    case 0x7ff4: return m_s.mpr;
    case 0x7ff5: case 0x7ff6: return m_s.mult[a - 0x7ff5];
    case 0x7ffa: return m_s.nmiLo;
    case 0x7ffb: return m_s.nmiHi;
    case 0x7ffc: return m_s.irqSource;
    case 0x7ffe: return m_s.irqLo;
    case 0x7fff: return m_s.irqHi;
    }
    return 0;
}

void XavixCore::lowWrite(uint16_t a, uint8_t d)
{
    a &= 0x7fff;
#ifdef XAVIX_DEBUG
    static int wlo = -2, whi = 0;
    if (wlo == -2) { const char* e = getenv("XWRW"); if (e) { sscanf(e, "%x-%x", &wlo, &whi); } else wlo = -1; }
    if (wlo >= 0 && a >= wlo && a <= whi) { static std::set<uint32_t> seen; uint32_t k = (m_cpu.codebank << 16) | m_cpu.pc; if (getenv("XWALL") || seen.insert(k).second) fprintf(stderr, "write %04x=%02x pc %02x:%04x\n", a, d, m_cpu.codebank, m_cpu.pc); }
#endif
    if (a < 0x4000) { m_s.ram[a] = d; return; }
    if (a < 0x5000) {
        uint16_t o = a & 0xfff;
        if (o >= 0x400) m_s.txarray[(o - 0x400) >> 10] = d;
        return;
    }
    if (a < 0x6000) return;
    if (a < 0x6800) { spriteramWrite(a & 0x7ff, d); return; }
    if (a < 0x6900) { m_s.palSh[a & 0xff] = d; updatePen(a & 0xff); renderUpTo(m_vpos); return; }
    if (a < 0x6a00) { m_s.palL[a & 0xff] = d; updatePen(a & 0xff); renderUpTo(m_vpos); return; }
    if (a < 0x6a20) { m_s.segment[a & 0x1f] = d; return; }
    if (a >= 0x7400 && a < 0x7580) { m_s.soundRam[a - 0x7400] = d; return; }
    if (m_cfg.superXavix) {
        if (a >= 0x6f78 && a <= 0x6f7f) { sxPalWrite(a - 0x6f78, d); renderUpTo(m_vpos); return; }
        if ((a >= 0x6a40 && a < 0x6a80) || (a >= 0x6c00 && a < 0x6e00) || (a >= 0x6f60 && a < 0x6fc8)) {
            m_s.sxRam[a - 0x6a00] = d;
            if (a >= 0x6c00 && a < 0x6e00) { updatePen(0x100 + (a & 0xff)); renderUpTo(m_vpos); }
            return;
        }
        if (a >= 0x7a10 && a <= 0x7a12) { m_s.sxDir[a - 0x7a10] = d; if (m_piano) pianoLines(); if (m_cfg.camTimed) { eyeControl(); eyeSetup(); } return; }
        if (a >= 0x7a20 && a <= 0x7a22) { m_s.sxOut[a - 0x7a20] = d; if (m_piano) pianoLines(); if (m_cfg.camTimed) { eyeControl(); eyeSetup(); } return; }
    }
    switch (a) {
    case 0x6fc8: case 0x6fc9: case 0x6fca: case 0x6fcb: case 0x6fcc: case 0x6fcd: case 0x6fce: case 0x6fcf:
        m_s.tmap1[a & 7] = d; break;
    case 0x6fd0: case 0x6fd1: case 0x6fd2: case 0x6fd3: case 0x6fd4: case 0x6fd5: case 0x6fd6: case 0x6fd7:
        m_s.tmap2[a & 7] = d; break;
    case 0x6fd8: m_s.spritereg = d; break;
    case 0x6fe0: spriteDma(d); break;
    case 0x6fe1: case 0x6fe2: m_s.sfDma1[a - 0x6fe1] = d; break;
    case 0x6fe5: case 0x6fe6: m_s.sfDma2[a - 0x6fe5] = d; break;
    case 0x6fe8: m_s.arenaStart = d; break;
    case 0x6fe9: m_s.arenaEnd = d; break;
    case 0x6fea: m_s.arenaControl = d & 0x7f; break;
    case 0x6ff0: m_s.colmixSh = d; break;
    case 0x6ff1: m_s.colmixL = d; break;
    case 0x6ff2: m_s.colmixCtrl = d; break;
    case 0x6ff8: videoCtrlWrite(d); break;
    case 0x6ffa: m_s.posirqX = d; break;
    case 0x6ffb: m_s.posirqY = d; m_s.posArmed = 1; break;
    case 0x75f0: case 0x75f1: {
        soundSync();
        int o = a & 1;
        for (int i = 0; i < 8; i++) {
            int now = d >> i & 1, old = m_s.soundStartStop[o] >> i & 1;
            if (now != old) { if (now) m_snd.startVoice(o * 8 + i); else m_snd.disableVoice(o * 8 + i); }
        }
        m_s.soundStartStop[o] = d;
        break; }
    case 0x75f2: case 0x75f3:
        soundSync();
        for (int i = 0; i < 8; i++) if (d >> i & 1) m_snd.enableVoice((a & 1) * 8 + i, true);
        break;
    case 0x75f6: soundSync(); m_snd.volumeW(d); break;
    case 0x75f7: m_s.soundRegbase = d & 0x3f; break;
    case 0x75f8: soundSync(); m_s.cyclerate = d; m_snd.setCyclerate(d); break;
    case 0x75f9: soundSync(); m_snd.mixerW(d); break;
    case 0x75fa: case 0x75fb: case 0x75fc: case 0x75fd: {
        int i = a - 0x75fa;
        soundSync();
        m_s.tp[i] = d;
        m_snd.setTempo(i, d);
        reprogramSoundTimer(i);
        break; }
    case 0x75fe: soundIrqStatusWrite(d); break;
    case 0x75ff: soundSync(); m_snd.dacW(d); break;
    case 0x7900: case 0x7901: case 0x7902: m_s.extbus[a - 0x7900] = d; break;
    case 0x7980: romDma(d); break;
    case 0x7981: case 0x7982: case 0x7983: m_s.dmaSrc[a - 0x7981] = d; break;
    case 0x7984: case 0x7985: m_s.dmaDst[a - 0x7984] = d; break;
    case 0x7986: case 0x7987: m_s.dmaLen[a - 0x7986] = d; break;
    case 0x7b00: case 0x7b01: case 0x7b10: case 0x7b11: if (m_cfg.balls) m_ball[(a >> 3 & 2) | (a & 1)] = d; if (m_cfg.dial == int((a >> 3 & 2) | (a & 1))) m_dial.count = d; break;
    case 0x7a00: m_s.io0Data = d; if (m_cfg.cardScanner) scanSetup(); if (m_cfg.camTimed) eyeSetup(); if (m_cfg.ekara) ekaraIo0(); if (m_cfg.bow && (m_s.io0Dir & 0x7f) == 0x7f) m_bow.digit = d & 0x7f; break;
    case 0x7a01: m_s.io1Data = d; io1Lines(); if (m_cfg.ekara) ekaraIo1(); break;
    case 0x7a02: m_s.io0Dir = d; if (m_cfg.cardScanner) scanSetup(); if (m_cfg.camTimed) eyeSetup(); break;
    case 0x7a03: m_s.io1Dir = d; io1Lines(); break;
    case 0x7a80:
        m_s.ioeventEnable = d;
        if (m_cfg.irMotion || m_cfg.lightGuns || m_cfg.cardSwipe || m_cfg.cardCode || m_cfg.camTimed || m_cfg.piano) { m_s.ioeventActive &= d; if (!(m_s.ioeventActive & 0x0f)) m_s.irqSource &= ~0x08; updateIrqs(); }
        if (!(d & 0x01) && m_cfg.drumSerial) { m_s.ioeventActive &= ~0x01; if (!(m_s.ioeventActive & 0x0f)) m_s.irqSource &= ~0x08; updateIrqs(); }
        if (m_cfg.drumSerial && (d & 0x01)) drumKick();
        break;
    case 0x7a81:
        m_s.ioeventActive &= ~(d & 0x0f);
        if (!(m_s.ioeventActive & 0x0f)) m_s.irqSource &= ~0x08;
        updateIrqs();
        break;
    case 0x7b81:
#ifdef XAVIX_DEBUG
        if (getenv("XADC")) { static uint32_t n = 0; if ((n++ % 500) == 0) fprintf(stderr, "adc %02x pc %02x:%04x n=%u\n", d, m_cpu.codebank, m_cpu.pc, n); }
#endif
        m_s.adcControl = d;
        m_s.adcLatch = 0;          // the analogue inputs are unused (0)
        if (m_cfg.bow && !(d & 6) && (m_inputs >> (20 + (d & 1)) & 1)) m_s.adcLatch = 0x80;
        if (m_cfg.ekara && !(d & 0x13)) m_s.adcLatch = micSample();
        if (m_cfg.voices && !(d & 0x12))       // a shout by button is a 1 kHz tone, as in MAME
            m_s.adcLatch = (m_inputs >> (16 + (d & 1)) & 1) ? uint8_t((m_cycle / int64_t(MAIN_CLOCK / 2000)) & 1 ? 0xc0 : 0x40) : micSample();
        if (m_cfg.reel && !(d & 7)) m_s.adcLatch = m_rod.swing;
        if (m_cfg.cardScanner) {      // channel 0 the sensor, 5 the batteries, 7 the reference
            int ch = d & 7;
            if (ch == 0) { scanTo(m_cycle); m_s.adcLatch = m_scan.pixel; }
            else m_s.adcLatch = ch == 5 || ch == 7 ? 0xff : 0;
        }
        if (m_cfg.padAdc) { static const int8_t CH[8] = { 16, 18, -1, -1, 19, -1, 17, -1 }; const int b = CH[d & 7]; m_s.adcLatch = b >= 0 && (m_inputs >> b & 1) ? 0x80 : 0; }
        if (m_cfg.camTimed && !(d & 7)) m_s.adcLatch = m_eye.pixel;
        if (m_cfg.camera && !m_cfg.camTimed && !(d & 0x13)) {
            // each row: one conversion to start, then 32 pixels
            uint32_t c = m_s.camCount++;
#ifdef XAVIX_DEBUG
            if (getenv("XCAM") && c % 66 == 0) fprintf(stderr, "conv %u clock %u\n", c, m_s.camClock % 4010);
#endif
            int row = int(c / 33), col = int(c % 33) - 1;
            m_s.adcLatch = (col < 0 || row > 31) ? 0 : cameraPixel(row, col, m_s.camLed);
        }
        break;
    case 0x7c00: timerControlWrite(d); break;
    case 0x7c01: m_s.timerBase = d; break;
    case 0x7c02: m_s.timerFreq = d & 0x0f; break;
    case 0x7ff0:
        m_s.mad = 0; m_s.sgnMpd = d & 0x80; m_s.sgnMpr = 0; m_s.mpr = d;
        mathDo(true);
        break;
    case 0x7ff1: m_s.mpd = d; break;
    case 0x7ff2: m_s.mad = d & 0x80; m_s.sgnMpd = d & 0x02; m_s.sgnMpr = d & 0x01; break;
    case 0x7ff3: m_s.mpd = d; break;
    case 0x7ff4: m_s.mpr = d; mathDo(false); break;
    case 0x7ff5: case 0x7ff6: m_s.mult[a - 0x7ff5] = d; break;
    case 0x7ff9: m_s.vectorEnable = d; break;
    case 0x7ffa: m_s.nmiLo = d; break;
    case 0x7ffb: m_s.nmiHi = d; break;
    case 0x7ffe: m_s.irqLo = d; break;
    case 0x7fff: m_s.irqHi = d; break;
    }
}

void XavixCore::mathDo(bool mulShf)
{
    uint16_t result;
    uint8_t mpd = m_s.mpd;
    uint8_t mulinp = mulShf ? uint8_t(1 << (m_s.mpr & 7)) : m_s.mpr;
    if (m_s.sgnMpd && (mpd & 0x80) && m_s.sgnMpr && (mulinp & 0x80)) result = uint16_t(mpd * mulinp - (mpd << 8) - (mulinp << 8));
    else if (m_s.sgnMpd && (mpd & 0x80)) result = uint16_t(mpd * mulinp - (mulinp << 8));
    else if (m_s.sgnMpr && (mulinp & 0x80)) result = uint16_t(mpd * mulinp - (mpd << 8));
    else result = uint16_t(mpd * mulinp);
    if (m_s.mad) result = uint16_t(((m_s.mult[1] << 8) | m_s.mult[0]) + result);
    m_s.mult[1] = result >> 8;
    m_s.mult[0] = result & 0xff;
}

// ---------------------------------------------------------------- camera

// the camera streams frames continuously: a sync (clock held high for 8 reads),
// then the pixel clock toggling on every read; pixels count from the sync and
// the LEDs' state at the sync decides whether the stickers light up
uint8_t XavixCore::cameraClock()
{
    // bit 1: frame sync, high for the 8 reads of the sync; bit 2: pixel clock,
    // held high through the sync and toggling on every read after it
    const uint32_t FRAME = 2 + 8 + 4000;
    uint32_t p = m_s.camClock++ % FRAME;
    if (p < 2) return 0;
    if (p < 10) {
        if (p == 2) {
            m_s.camCount = 0;
            m_s.camLed = m_cfg.camOnEx ? (m_s.sxOut[1] >> 5 & 1) : (m_s.io1Data >> 5 & 1);
#ifdef XAVIX_DEBUG
            if (getenv("XCAM")) fprintf(stderr, "sync led=%d io1=%02x pc=%04x\n", m_s.camLed, m_s.io1Data, m_cpu.pc);
#endif
        }
        return 0x06;
    }
    return (p & 1) ? 0x04 : 0;
}

// two reflective stickers (the gloves / the sword) as soft round blobs that only
// show while the LEDs are lit; a punch brings the sticker closer, so it grows
uint8_t XavixCore::cameraPixel(int row, int col, bool led)
{
    int v = 0x18 + ((row * 7 + col * 13) & 7);
    if (!led) return uint8_t(v);
    // hands held together read as one shape (a short bar between them); apart, two spots
    if (m_cfg.camBar && std::hypot((m_bx[0] - m_bx[1]) * 14.0f, (m_by[0] - m_by[1]) * 13.0f) < 7.0f) {
        float ax = 15.5f + m_bx[0] * 14.0f, ay = 15.0f + m_by[0] * 13.0f;
        float bx = 15.5f + m_bx[1] * 14.0f, by = 15.0f + m_by[1] * 13.0f;
        float dx = bx - ax, dy = by - ay, l2 = dx * dx + dy * dy;
        float t = l2 > 0 ? ((col - ax) * dx + (row - ay) * dy) / l2 : 0;
        t = std::max(0.0f, std::min(1.0f, t));
        float ex = col - (ax + t * dx), ey = row - (ay + t * dy);
        float d2 = ex * ex + ey * ey;
        if (d2 < 2.25f) v += int(200 * (1.0f - d2 / 3.6f));
        return uint8_t(v > 255 ? 255 : v);
    }
    for (int g = 0; g < m_cfg.camBlobs; g++) {
        float px = m_bx[g], py = m_by[g] - (m_cfg.camBlobs == 1 ? 0.0f : 0.6f) * m_reach[g];   // the arm reaches up and out
        if (m_cfg.camBall || m_cfg.camMirror) px = -px;                                   // the camera on the floor looks at the player
        if (m_cfg.camPointer) { px *= -0.575f; py = py * 0.6f - 0.03f; }   // the camera faces the player and sees more than the picture
        float cx = 15.5f + px * 14.0f;
        float cy = 15.0f + py * 13.0f;
        // a sword sticker seen from across the room covers only a few pixels: Onmyou Taisenki
        // takes 16+ lit pixels for half a second as the drive held up to the unit (its menu);
        // there the punch input stands for that, growing the spot
        float r = m_cfg.camBlobs == 1 ? 1.3f + 2.2f * m_reach[g] : 2.5f + m_reach[g];
        float dx = col - cx, dy = row - cy;
        float d2 = dx * dx + dy * dy;
        if (d2 < r * r) v += int(200 * (1.0f - d2 / (r * r * 1.6f)));
    }
    return uint8_t(v > 255 ? 255 : v);
}

// ---------------------------------------------------------------- drum unit

// The drum unit sends a byte per stick while a hit lasts; the game decodes bits 6-1
// through a table into a code whose low bit is the stick, and wants each code
// twice in a row before it counts. Head hits send 0x1x codes, rim hits 0xEx.
// (Worked out from the game: MAME has no drum unit, so the battles stall there.)
void XavixCore::drumFrame()
{
    // bit 1 of a code marks a real strike (0x10 / 0x11 alone don't count); bit 2 a hard one
    static uint8_t headByte[2] = { 0x2d, 0x2b };   // codes 0x16 / 0x17
    static uint8_t rimByte[2]  = { 0x15, 0x13 };   // codes 0xe6 / 0xe7
#ifdef XAVIX_DEBUG
    if (const char* e = getenv("XDRUM")) { unsigned a, b; if (sscanf(e, "%x,%x", &a, &b) == 2) { headByte[0] = a; headByte[1] = b; } }
#endif
    if (m_s.serQLen == 0 && m_s.serIdx < 0) {
        // stick 0 = left (head 0x02, rim 0x08), stick 1 = right (head 0x01, rim 0x04)
        for (int g = 0; g < 2; g++) {
            bool head = m_inputs & (g == 0 ? 0x02 : 0x01), rim = m_inputs & (g == 0 ? 0x08 : 0x04);
            if (head) m_s.serQueue[m_s.serQLen++] = headByte[g];
            else if (rim) m_s.serQueue[m_s.serQLen++] = rimByte[g];
        }
    }
    drumKick();
}

void XavixCore::drumKick()
{
    if (m_s.serIdx >= 0 || m_s.serQLen == 0 || !(m_s.ioeventEnable & 0x01)) return;
    m_s.serByte = m_s.serQueue[0];
    for (int i = 1; i < m_s.serQLen; i++) m_s.serQueue[i - 1] = m_s.serQueue[i];
    m_s.serQLen--;
    m_s.serIdx = 0;
    m_s.serLine = 0;                       // the start edge
    m_s.ioeventActive |= 0x01;
    m_s.irqSource |= 0x08;
    updateIrqs();
}

// ---------------------------------------------------------------- devices

void XavixCore::updateIrqs() { m_cpu.irqLine = m_s.irqSource != 0; }

void XavixCore::romDma(uint8_t data)
{
    if ((data & 0x80) && (m_s.irqSource & 0x20)) { m_s.irqSource &= ~0x20; updateIrqs(); }
    if (data & 0x01) {
        uint32_t src = (m_s.dmaSrc[2] << 16) | (m_s.dmaSrc[1] << 8) | m_s.dmaSrc[0];
        uint16_t dst = (m_s.dmaDst[1] << 8) | m_s.dmaDst[0];
        uint16_t len = (m_s.dmaLen[1] << 8) | m_s.dmaLen[0];
        for (int i = 0; i < len; i++) {
            uint8_t d = readBypass(src + i);
            uint32_t ad = uint32_t(dst) + i;
            writeFull(uint8_t(ad >> 16), uint16_t(ad), d);
        }
        if (data & 0x40) { m_s.irqSource |= 0x20; updateIrqs(); }
        m_s.dmaLen[0] = m_s.dmaLen[1] = 0;
    }
}

void XavixCore::spriteramHighX(uint16_t o, uint8_t d)
{
    o &= 0xff;
    m_s.sprite[o] = uint8_t((m_s.sprite[o] & 0xfe) | (d ? 1 : 0));
    m_s.sprite[0x400 + o] = d ? 1 : 0;
}

void XavixCore::spriteramWrite(uint16_t o, uint8_t d)
{
    if (o < 0x100) { m_s.sprite[o] = d & 0xfe; spriteramHighX(o, d & 1); }
    else if (o < 0x300) m_s.sprite[o] = d;
    else if (o < 0x400) { m_s.sprite[o] = d; spriteramHighX(o, d & 0x80); }
    else if (o < 0x500) spriteramHighX(o, d & 1);
    else m_s.sprite[o] = d;
}

void XavixCore::spriteDma(uint8_t data)
{
    uint16_t len = data & 7;
    uint16_t src = (m_s.sfDma1[1] << 8) | m_s.sfDma1[0];
    uint16_t dst = m_s.sfDma2[0] << 8;
    uint8_t blk = uint8_t(m_s.sfDma2[1] - 1);
    if (len == 0) len = 8;
    len <<= 8;
    if (data & 0x40) {
        int ra = 0;
        for (int i = 0; i < len; i++) {
            if ((i & 0xff) > blk) continue;
            spriteramWrite((dst + i) & 0x7ff, readBypass(uint16_t(src + ra)));
            ra++;
        }
    }
}

void XavixCore::videoCtrlWrite(uint8_t data)
{
    // bits 7 and 6 say that the picture and the line interrupt are waiting, 5 and 4 let them through. Writing a waiting
    // bit or turning its interrupt off answers it, and any other write leaves it standing
    m_s.videoCtrl = (m_s.videoCtrl & 0xc0) | (data & 0x3f);
    if ((data & 0x40) || !(data & 0x10)) { m_s.videoCtrl &= ~0x40; m_s.irqSource &= ~0x40; updateIrqs(); }
    if ((data & 0x80) || !(data & 0x20)) { m_s.videoCtrl &= ~0x80; m_cpu.nmiLine = 0; }
}

void XavixCore::posIrq()
{
    if (m_s.videoCtrl & 0x10) {
        m_s.videoCtrl |= 0x40;
        m_s.irqSource |= 0x40;
        updateIrqs();
        renderUpTo(m_vpos);
    }
}

void XavixCore::timerStart() { m_s.timerLeft = int64_t(1) << ((m_s.timerFreq & 0x0f) + (m_cfg.slowTimer ? 2 : 1)); }

void XavixCore::timerControlWrite(uint8_t data)
{
    m_s.timerControl = m_cfg.slowTimer ? uint8_t((data & (m_piano ? 0x7d : 0x7f)) | (m_s.timerControl & ~data & 0x80)) : data;
    if ((data & 0x80) && (m_s.irqSource & 0x10)) { m_s.irqSource &= ~0x10; updateIrqs(); }
    if ((data & 0x01) && m_piano && !(data & 0x02) && m_s.timerLeft >= 0) return;   // already running: only bit 1 reloads it
    if (data & 0x01) { m_s.timerCur = m_s.timerBase; timerStart(); }
    else m_s.timerLeft = -1;
}

void XavixCore::timerDone()
{
    m_s.timerCur--;
    m_s.timerLeft = -1;
    if (m_s.timerCur == 0xff) {
        if (m_cfg.drumSerial && m_s.serIdx >= 0) {
            // the game samples one bit per timer interrupt: start 0, six data bits, stop 1
            m_s.serLine = (m_s.serByte >> (7 - m_s.serIdx)) & 1;
            if (++m_s.serIdx >= 8) m_s.serIdx = -1;
        }
        if (m_s.timerControl & 0x40) {
            m_s.irqSource |= 0x10;
            m_s.timerControl |= 0x80;
            updateIrqs();
        }
        if (m_piano) { m_s.timerCur = m_s.timerBase; timerStart(); }   // it goes round and round
    } else timerStart();
}

void XavixCore::refreshSoundIrq()
{
    uint8_t en = m_s.soundIrqStatus & 0x0f, pend = m_s.soundIrqStatus >> 4;
    if (en & pend) m_s.irqSource |= 0x80; else m_s.irqSource &= ~0x80;
}

void XavixCore::soundIrqStatusWrite(uint8_t data)
{
    uint8_t oldEn = m_s.soundIrqStatus & 0x0f;
    uint8_t clr = data >> 4;
    if (clr) m_s.soundIrqStatus &= ~(clr << 4);
    uint8_t newEn = data & 0x0f;
    m_s.soundIrqStatus = (m_s.soundIrqStatus & 0xf0) | newEn;
    uint8_t changed = oldEn ^ newEn;
    for (int t = 0; t < 4; t++) if (changed & (1 << t)) reprogramSoundTimer(t);
    refreshSoundIrq();
    updateIrqs();
}

void XavixCore::reprogramSoundTimer(int i)
{
    m_s.soundTimerPeriod[i] = 0;
    if (!(m_s.soundIrqStatus & (1 << i)) || m_s.tp[i] == 0) return;
    double f = m_snd.tempoTickHz(m_s.tp[i]);
    if (f <= 0) return;
    m_s.soundTimerPeriod[i] = int64_t((m_cfg.superXavix ? 2 : 1) * MAIN_CLOCK / f * 65536.0);
    m_s.soundTimerLeft[i] = m_s.soundTimerPeriod[i];
}

void XavixCore::soundTimerDone(int i)
{
    if (!(m_s.soundIrqStatus >> i & 1)) return;
    m_s.soundIrqStatus |= 0x10 << i;
    refreshSoundIrq();
    updateIrqs();
}

void XavixCore::advance(int cycles)
{
    m_cycle += cycles;
    m_s.sndCycles += cycles;
    if (m_ir.phase) { m_ir.left -= cycles; if (m_ir.left <= 0) irTick(); }
    if (m_eye.running) { m_eye.left -= cycles; while (m_eye.running && m_eye.left <= 0) eyeTick(); }
    if (m_piano) for (int i = 0; i < 2; i++) if (m_piano->event[i]) { m_piano->event[i] -= cycles; if (m_piano->event[i] <= 0) { m_piano->event[i] = 0; ioEvent(1 + i); } }
    if (m_swipe.count) { m_swipe.left -= cycles; if (m_swipe.left <= 0) swipeTick(); }
    if (m_s.timerLeft >= 0) {
        m_s.timerLeft -= cycles;
        if (m_s.timerLeft <= 0) timerDone();
    }
    for (int i = 0; i < 4; i++) {
        if (!m_s.soundTimerPeriod[i]) continue;
        m_s.soundTimerLeft[i] -= int64_t(cycles) << 16;
        while (m_s.soundTimerPeriod[i] && m_s.soundTimerLeft[i] <= 0) {
            m_s.soundTimerLeft[i] += m_s.soundTimerPeriod[i];
            soundTimerDone(i);
        }
    }
}

// ---------------------------------------------------------------- sound glue

uint8_t XavixCore::sndRegs(void* c, uint32_t a)
{
    XavixCore* x = static_cast<XavixCore*>(c);
    uint8_t page = x->m_s.soundRegbase & 0x3f;
    if (!page) return 0;
    return x->m_s.ram[((page << 8) + (a & 0xff)) & 0x3fff];
}

void XavixCore::sndRegsW(void* c, uint32_t a, uint8_t d)
{
    XavixCore* x = static_cast<XavixCore*>(c);
    uint8_t page = x->m_s.soundRegbase & 0x3f;
    if (page) x->m_s.ram[((page << 8) + (a & 0xff)) & 0x3fff] = d;
}

uint8_t XavixCore::sndSamples(void* c, uint32_t a) { return static_cast<XavixCore*>(c)->readBypass(a); }

// the sequencer runs at master clock / 128; its samples are averaged down to 48 kHz
void XavixCore::soundSync()
{
    const int div = m_cfg.superXavix ? 256 : 128;
    while (m_s.sndCycles >= div) {
        m_s.sndCycles -= div;
        int32_t l, r;
        m_snd.tick(l, r);
        m_s.outAccL += (l + r) / 2;
        m_s.outAccN++;
        m_s.outPhase += OUT_RATE;
        if (m_s.outPhase >= XavixSound::RATE_HZ) {
            m_s.outPhase -= XavixSound::RATE_HZ;
            int32_t v = m_s.outAccN ? m_s.outAccL / m_s.outAccN : 0;
            m_audio.push_back(int16_t(std::max(-32768, std::min(32767, v))));
            m_s.outAccL = 0; m_s.outAccN = 0;
        }
    }
}

size_t XavixCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy(m_audio.begin(), m_audio.begin() + n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + n);
    if (m_audio.size() > OUT_RATE / 2) m_audio.clear();
    return n;
}

// ---------------------------------------------------------------- frame

// Buttons for a camera sword: up, down, left and right cut that way (two at once: slantwise), the next one
// means "go on". Without a button the sword is where the finger is.
void XavixCore::swordCuts()
{
    if (!m_analogSet) { m_ax[0] = m_ay[0] = 4.0f; m_analogSet = true; }          // nobody holds the sword up yet
    const uint32_t keys = m_inputs & 0x1f;
    if (m_cutT < 0 && keys && !m_cutWas) { m_cutT = 0; m_cutKeys = 0; }
    m_cutWas = keys;
    if (m_inputs & 0x200 && m_cutT < 0 && std::fabs(m_ax[0]) > 1.5f) { m_bx[0] = m_by[0] = 0; return; }          // pointing straight ahead
    if (m_cutT < 0) {
        // the sticker comes into the camera's sight at once, it doesn't fly in from the edge
        if (std::fabs(m_ax[0]) > 1.5f || std::fabs(m_bx[0]) > 1.5f) { m_bx[0] = m_ax[0]; m_by[0] = m_ay[0]; }
        return;
    }
    if (m_cutT < 3) m_cutKeys |= keys;
    if (m_cutT < 3) { m_bx[0] = m_by[0] = 4.0f; m_cutT++; return; }
    if (m_cutKeys & 0x10) {
        // Dragon Quest's speech window (0x2722: 2 = still writing, 3 = waits, 5 = the last page, or a caption in a menu) wants
        // its button touched, everything else the cut that means "yes"
        const uint8_t window = m_s.ram[0x2722];
        if (m_cutT == 3 && window == 2) { m_cutT = -1; return; }
        if ((m_cutT == 3 && window != 3 && window != 5) || (m_cutT == 24 && window == 5)) { m_cutKeys = 2; m_cutT = 3; }
        else {
            m_bx[0] = m_cutT < 15 ? 0.62f : 4.0f; m_by[0] = m_cutT < 15 ? 0.4f : 4.0f;
            if (++m_cutT > 24) { m_cutT = -1; m_ax[0] = m_ay[0] = 4.0f; }
            return;
        }
    }
    float dx = float(m_cutKeys >> 3 & 1) - float(m_cutKeys >> 2 & 1), dy = float(m_cutKeys >> 1 & 1) - float(m_cutKeys & 1);
    if (dx != 0 && dy != 0) { dx *= 0.9f; dy *= 0.9f; }
    constexpr int AIM = 14;                                         // take aim, then cut in 8 frames
    const float t = std::max(-1.0f, std::min(1.0f, float(m_cutT - AIM) / 4.0f - 1.0f));
    if (m_cutT == 3) { m_bx[0] = -dx; m_by[0] = -dy; }
    m_bx[0] += std::max(-0.31f, std::min(0.31f, dx * t - m_bx[0]));
    m_by[0] += std::max(-0.31f, std::min(0.31f, dy * t - m_by[0]));
    if (++m_cutT > AIM + 14 || (dx == 0 && dy == 0)) { m_cutT = -1; m_bx[0] = m_ax[0] = 4.0f; m_by[0] = m_ay[0] = 4.0f; }
}

// The ball in front of the camera (m_bx/m_by[0], off the picture = 4). It is under the finger while that is down; a flick rolls on at
// the same speed until it leaves the camera's view. Bits 16 / 17 are a gentle and a hard straight throw for a gamepad
void XavixCore::rollBall()
{
    const uint32_t keys = m_inputs >> 16 & 3;
    constexpr float STEP = 0.5f;   // 7 camera pixels a frame; the game loses the ball if it goes any faster
    if (keys && !m_ballT && std::fabs(m_ax[0]) > 1.5f) { m_ballT = 1; m_bx[0] = 0; m_by[0] = 1.0f; m_ballVx = 0; m_ballVy = keys & 2 ? -0.45f : -0.25f; return; }
    if (m_ballT >= 1 && m_ballT < 6) { m_ballT++; return; }     // a thrown ball lies there for a moment, so that the camera has seen it
    const bool away = std::fabs(m_bx[0]) > 1.5f || std::fabs(m_by[0]) > 1.5f;
    if (std::fabs(m_ax[0]) <= 1.5f) {
        m_ballT = 0;
        if (away) { m_bx[0] = m_ax[0]; m_by[0] = m_ay[0]; m_ballVx = m_ballVy = 0; return; }
        const float dx = std::max(-STEP, std::min(STEP, m_ax[0] - m_bx[0])), dy = std::max(-STEP, std::min(STEP, m_ay[0] - m_by[0]));
        m_bx[0] += dx; m_by[0] += dy;
        m_ballVx = m_ballVx * 0.6f + dx * 0.4f; m_ballVy = m_ballVy * 0.6f + dy * 0.4f;
        return;
    }
    if (away) { m_bx[0] = m_by[0] = 4.0f; if (!keys) m_ballT = 0; return; }
    if (std::hypot(m_ballVx, m_ballVy) < 0.02f) { m_bx[0] = m_by[0] = 4.0f; return; }   // let go standing still: no throw
    m_bx[0] += m_ballVx; m_by[0] += m_ballVy;
}

void XavixCore::runFrame()
{
#ifdef XAVIX_DEBUG
    xFrameNo++; xFrameNo2++;
    { extern int g_xpcs; if (const char* e = getenv("XPCS")) { if (xFrameNo2 == atoi(e)) g_xpcs = 1; if (xFrameNo2 == atoi(e) + 20) g_xpcs = 2; } }
#endif
    double frameCycles = 0;
    double done = 0;
    m_rendered = -1;
    if (m_cfg.drumSerial) drumFrame();
    m_micCycle = m_cycle;
    // a punch glides out over a few frames: the games track the sticker from
    // frame to frame and throw away any jump of five camera pixels or more
    if (m_cfg.reel) {
        const uint32_t k = m_inputs >> 16;
        if ((k & 1) || ((k & 2) && ++m_rod.wait >= 3)) { m_rod.phase ^= 1; m_rod.wait = 0; }
        const int most = k & 8 ? 0x7f : k & 4 ? 0x40 : 0;     // it takes an arm a few pictures
        m_rod.swing = uint8_t(m_rod.swing < most ? std::min(most, m_rod.swing + 16) : std::max(most, m_rod.swing - 16));
    }
    if (m_cfg.camBall) rollBall();
    else for (int g = 0; g < 2; g++) {
        float target = (m_inputs >> (9 + g) & 1) ? 1.0f : 0.0f;
        if (m_reach[g] < target) m_reach[g] = std::min(target, m_reach[g] + 0.2f);
        else if (m_reach[g] > target) m_reach[g] = std::max(target, m_reach[g] - 0.2f);
        // a real sticker moves at arm speed: chase the finger at most ~2.5 camera pixels a frame
        const float STEP = m_cfg.camSwing ? 4.0f : m_cfg.camPointer ? 0.31f : 0.18f;
        m_bx[g] += std::max(-STEP, std::min(STEP, m_ax[g] - m_bx[g]));
        m_by[g] += std::max(-STEP, std::min(STEP, m_ay[g] - m_by[g]));
    }
    if (m_cfg.camPointer) swordCuts();
    if (m_cfg.camSwing) swingClub();
    if (m_cfg.dial >= 0) dialFrame();
    if (m_cfg.bow) bowFrame();
    if (m_cfg.balls) rollBalls();
    for (int line = 0; line < LINES; line++) {
        m_vpos = line;
        if (line == 240) {
            renderUpTo(239);
            if (m_cfg.irMotion) irFrame();
            if (m_piano) {
                const int k = int(m_inputs >> 24 & 0x7f);
                m_piano->scan((k >= 1 && k <= 64 ? uint64_t(1) << (k - 1) : 0) | (m_inputs >> 31 ? 4u : 0u), uint8_t(k >= 65 && k < 70 ? 1 << (k - 65) : 0), uint8_t(k >= 70 && k < 75 ? 1 << (k - 70) : 0));
            }
            if (m_cfg.lightGuns) { ioEvent(0); ioEvent(1); }
            // vblank: the picture interrupt (NMI) when it is enabled
            if (m_s.videoCtrl & 0x20) {
                if (!m_cpu.nmiLine) m_cpu.nmiPending = 1;
                m_cpu.nmiLine = 1;
                m_s.videoCtrl |= 0x80;
            }
        }
        double cpl = m_cfg.superXavix ? CYC_PER_LINE * 2 : CYC_PER_LINE;   // the SSD 2002 runs at twice the clock
        double lineStart = line * cpl;
        double lineEnd = (line + 1) * cpl;
        if (m_s.posArmed && line == m_s.posirqY) {
            double at = lineStart + cpl * m_s.posirqX / 256.0;
            while (done < at) { int c = cpuStep(); advance(c); done += c; }
            posIrq();
        }
        while (done < lineEnd) { int c = cpuStep(); advance(c); done += c; }
    }
    frameCycles = done;
#ifdef XAVIX_DEBUG
    if (const char* w = getenv("XWATCH")) {   // "addr,addr,..": print those RAM bytes every frame
        static int wf = 0; wf++;
        fprintf(stderr, "%d:", wf);
        std::string ws(w); size_t p0 = 0;
        while (p0 < ws.size()) { size_t p1 = ws.find(',', p0); if (p1 == std::string::npos) p1 = ws.size(); fprintf(stderr, " %02x", m_s.ram[strtoul(ws.substr(p0, p1 - p0).c_str(), 0, 16) & 0x3fff]); p0 = p1 + 1; }
        fprintf(stderr, "\n");
    }
    if (getenv("XAVIX_PCALL")) { static int f2 = 0; if ((++f2 % (getenv("XPCN") ? atoi(getenv("XPCN")) : 150)) == 0) fprintf(stderr, "frame %d pc %02x:%04x\n", f2, m_cpu.codebank, m_cpu.pc); }
    if (const char* dumpAt = getenv("XAVIX_RAMDUMP")) {   // debugging aid for the headless runner
        static int dbgFrame = 0;
        if (++dbgFrame == atoi(dumpAt)) { FILE* f = fopen("/tmp/xram.bin", "wb"); if (f) { fwrite(m_s.ram, 1, 0x4000, f); fclose(f); } }
        if (getenv("XAVIX_PC")) fprintf(stderr, "frame %d pc %02x:%04x\n", dbgFrame, m_cpu.codebank, m_cpu.pc);
    }
#endif
    (void)frameCycles;
    soundSync();
    // what this frame has heard is used up
    if (m_cfg.ekara || m_cfg.voices) {
        m_micPos = std::min(m_micPos + double(m_cycle - m_micCycle) * m_micRate / MAIN_CLOCK, double(m_mic.size()));
        m_mic.erase(m_mic.begin(), m_mic.begin() + size_t(m_micPos));
        m_micPos -= double(size_t(m_micPos));
    }
}

// ---------------------------------------------------------------- save states

bool XavixCore::mediaInsert(int slot, const std::string& path, std::string& error)
{
    if (slot == 1 && m_mascot) {        // the mascot chosen with option 2; no path = a new, empty one
        if (m_mascotNext < 1 || m_mascotNext > 12) { error = "No mascot chosen"; return false; }
        const size_t want = size_t(XavixMascot::sizeOf(m_mascotNext - 1));
        std::vector<uint8_t> d(want + 1, 0xff);
        if (!path.empty()) {
            FILE* f = fopen(path.c_str(), "rb");
            if (!f) { error = "Can't open the mascot"; return false; }
            const size_t n = fread(d.data(), 1, d.size(), f); fclose(f);
            if (n != want) { error = "Not this mascot's memory"; return false; }
        }
        m_mascot->plug(m_mascotNext);
        std::memcpy(m_mascot->mem, d.data(), want);
        return true;
    }
    const size_t size = m_piano ? sizeof(m_piano->mem) : size_t(m_cfg.i2cSize ? m_cfg.i2cSize : m_cfg.backupRam);
    if (slot != 0 || !size) { error = "No save memory"; return false; }
    FILE* f = fopen(path.c_str(), "rb");
    if (!f) { error = "Can't open the save"; return false; }
    std::vector<uint8_t> d(size + 1);
    const size_t n = fread(d.data(), 1, d.size(), f); fclose(f);
    if (n != size) { error = "Not a save of this game"; return false; }
    if (m_piano) std::memcpy(m_piano->mem, d.data(), n);
    else if (m_cfg.i2cSize) { std::memcpy(m_s.i2c.data, d.data(), n); m_eepromInit = true; }
    else std::memcpy(m_s.ram + sizeof(m_s.ram) - n, d.data(), n);
    return true;
}

bool XavixCore::mediaSave(int slot, const std::string& path)
{
    if (slot == 1 && m_mascot && m_mascot->who) {
        FILE* f = fopen(path.c_str(), "wb");
        if (!f) return false;
        const bool ok = fwrite(m_mascot->mem, 1, size_t(m_mascot->size()), f) == size_t(m_mascot->size());
        return fclose(f) == 0 && ok;
    }
    const size_t size = m_piano ? sizeof(m_piano->mem) : size_t(m_cfg.i2cSize ? m_cfg.i2cSize : m_cfg.backupRam);
    if (slot != 0 || !size) return false;
    FILE* f = fopen(path.c_str(), "wb");
    if (!f) return false;
    const bool ok = fwrite(m_piano ? m_piano->mem : m_cfg.i2cSize ? m_s.i2c.data : m_s.ram + sizeof(m_s.ram) - size, 1, size, f) == size;
    return fclose(f) == 0 && ok;
}

bool XavixCore::saveState(std::vector<uint8_t>& out)
{
    out.resize(sizeof(m_s) + sizeof(m_cpu) + sizeof(m_snd.s) + scanSize());
    uint8_t* p = out.data();
    std::memcpy(p, &m_s, sizeof(m_s)); p += sizeof(m_s);
    std::memcpy(p, &m_cpu, sizeof(m_cpu)); p += sizeof(m_cpu);
    std::memcpy(p, &m_snd.s, sizeof(m_snd.s)); p += sizeof(m_snd.s);
    if (m_cfg.ekara) std::memcpy(p, &m_ek, sizeof(m_ek));
    if (m_cfg.bow) { Bow t = m_bow; t.at -= m_cycle; std::memcpy(p, &t, sizeof(t)); }
    if (m_cfg.irMotion) std::memcpy(p, &m_ir, sizeof(m_ir));
    if (m_cfg.reel) std::memcpy(p, &m_rod, sizeof(m_rod));
    if (m_cfg.cardSwipe || m_cfg.cardCode) std::memcpy(p, &m_swipe, sizeof(m_swipe));
    if (m_cfg.dial >= 0 || m_cfg.camSwing) { std::memcpy(p, &m_dial, sizeof(m_dial)); if (m_cfg.camTimed) std::memcpy(p + sizeof(m_dial), &m_eye, sizeof(m_eye)); }
    if (m_cfg.balls) { std::memcpy(p, m_ball, sizeof(m_ball)); if (m_piano) std::memcpy(p + sizeof(m_ball), m_piano.get(), sizeof(XavixPiano)); }
    if (m_mascot) std::memcpy(p, m_mascot.get(), sizeof(XavixMascot));
    if (m_cfg.cardScanner) { Scan t = m_scan; t.next -= m_cycle; std::memcpy(p, &t, sizeof(t)); }
    return true;
}

bool XavixCore::loadState(const std::vector<uint8_t>& in)
{
    const size_t base = sizeof(m_s) + sizeof(m_cpu) + sizeof(m_snd.s);
    const bool noMascot = m_mascot && in.size() == base;      // saved before mascots could be plugged in
    if (in.size() != base + scanSize() && !noMascot) return false;
    const uint8_t* p = in.data();
    std::memcpy(&m_s, p, sizeof(m_s)); p += sizeof(m_s);
    std::memcpy(&m_cpu, p, sizeof(m_cpu)); p += sizeof(m_cpu);
    std::memcpy(&m_snd.s, p, sizeof(m_snd.s)); p += sizeof(m_snd.s);
    if (m_cfg.ekara) std::memcpy(&m_ek, p, sizeof(m_ek));
    if (m_cfg.bow) { std::memcpy(&m_bow, p, sizeof(m_bow)); m_bow.at += m_cycle; }
    if (m_cfg.irMotion) std::memcpy(&m_ir, p, sizeof(m_ir));
    if (m_cfg.reel) std::memcpy(&m_rod, p, sizeof(m_rod));
    if (m_cfg.cardSwipe || m_cfg.cardCode) std::memcpy(&m_swipe, p, sizeof(m_swipe));
    if (m_cfg.dial >= 0 || m_cfg.camSwing) { std::memcpy(&m_dial, p, sizeof(m_dial)); if (m_cfg.camTimed) std::memcpy(&m_eye, p + sizeof(m_dial), sizeof(m_eye)); }
    if (m_cfg.balls) { std::memcpy(m_ball, p, sizeof(m_ball)); if (m_piano) std::memcpy(static_cast<void*>(m_piano.get()), p + sizeof(m_ball), sizeof(XavixPiano)); }
    if (m_mascot) {
        // the mascot in the slot stays in it: only the same one gets its old memory back
        if (!noMascot && p[offsetof(XavixMascot, who)] == m_mascot->who) std::memcpy(static_cast<void*>(m_mascot.get()), p, sizeof(XavixMascot));
        else m_mascot->bus((m_s.io1Dir & 0x40) ? (m_s.io1Data >> 6 & 1) : 0, (m_s.io1Dir & 0x20) ? (m_s.io1Data >> 5 & 1) : 1);
    }
    if (m_cfg.cardScanner) { std::memcpy(&m_scan, p, sizeof(m_scan)); m_scan.next += m_cycle; }
    for (int i = 0; i < 512; i++) updatePen(i);
    m_audio.clear();
    return true;
}
