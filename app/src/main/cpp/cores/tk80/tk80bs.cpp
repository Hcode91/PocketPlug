// PocketPlug - NEC TK-80BS: see tk80bs.h
// SPDX-License-Identifier: BSD-3-Clause
#include "tk80bs.h"

#define ME(c) static_cast<Tk80bsCore*>(c)
namespace {
const char PLAIN[] = "0123456789:;,-./[]\\@^", SHIFTED[] = "_!\"#$%&'()*+<=>?{}|`~";
// the kana on the keys, as JIS codes
const char KANA_KEY[] = "1234567890-^\\QWERTYUIOP@[ASDFGHJKL;:]ZXCVBNM,./";
const uint8_t KANA[] = { 0xc7, 0xcc, 0xb1, 0xb3, 0xb4, 0xb5, 0xd4, 0xd5, 0xd6, 0xdc, 0xce, 0xcd, 0xb0, 0xc0, 0xc3, 0xb2, 0xbd, 0xb6, 0xdd, 0xc5, 0xc6, 0xd7, 0xbe, 0xde, 0xdf,
                         0xc1, 0xc4, 0xbc, 0xca, 0xb7, 0xb8, 0xcf, 0xc9, 0xd8, 0xda, 0xb9, 0xd1, 0xc2, 0xbb, 0xbf, 0xcb, 0xba, 0xd0, 0xd3, 0xc8, 0xd9, 0xd2 };
struct Set { const char* ext; const char* basic; const char* monitor; uint16_t at; };
const Set SETS[3] = { { "ext.11", "lv2basic.11", "bsmon.11", 0xd000 }, { "ext.10", "lv2basic.10", "bsmon.10", 0xd000 }, { "ext.l1", "lv1basic.l1", "bsmon.l1", 0xe000 } };
}

Tk80bsCore::Tk80bsCore() : HomeCore("TKBS"), m_frame(W * H, 0xff000000)
{
    m_mods[12] = 2; m_hold = 3;
    m_cpu.ctx = this;
    m_cpu.rd = [](void* c, uint16_t a, I8080::Access) { return ME(c)->read(a); };
    m_cpu.wr = [](void* c, uint16_t a, uint8_t d, I8080::Access) { ME(c)->write(a, d); };
    m_cpu.in = [](void*, uint8_t) { return uint8_t(0xff); };
    m_cpu.out = [](void*, uint8_t, uint8_t) {};
}

bool Tk80bsCore::fit()
{
    std::fill(m_rom, m_rom + sizeof(m_rom), 0xff); int got = 0;
    for (auto& r : m_files) {
        auto put = [&](const char* name, int at, size_t most, int bit) { if (r.name == name && r.data.size() <= most) { std::copy(r.data.begin(), r.data.end(), m_rom + at); got |= bit; } };
        const Set& s = SETS[m_basic];
        put("tk80.dummy", 0, 0x800, 1); put(s.ext, 0xc00, 0x7000, 2); put(s.basic, s.at, 0x2000, 4); put(s.monitor, 0xf000, 0x1000, 8);
    }
    return got == 15;
}

bool Tk80bsCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    m_files = roms; bool font = false;
    for (auto& r : roms) if (r.name == "font.rom" && r.data.size() == 0x1000) { std::copy(r.data.begin(), r.data.end(), m_font); font = true; }
    bool ok = fit();
    for (int i = 0; i < 3 && !ok; i++) { m_basic = i; ok = fit(); }
    if (!ok || !font) { error = !font ? "Missing font.rom (from tk80bs.zip)" : "Missing tk80.dummy, ext.11, lv2basic.11 and bsmon.11 (from tk80bs.zip)"; return false; }
    reset();
    return true;
}

void Tk80bsCore::reset() { fresh(); m_s = State(); m_s.line = 1; m_cpu.reset(); m_cpu.r.sp = 0; if (!m_basic) type("\x02\x06" "BA\r", 10); }      // (out of its monitor)
void Tk80bsCore::setOption(int id, int value)
{
    if (id == 11 && value >= 0 && value < 3) { if (value == m_basic) return; const int old = m_basic; m_basic = value; if (!fit()) { m_basic = old; fit(); } else reset(); }
    else HomeCore::setOption(id, value);
}

uint8_t Tk80bsCore::read(uint16_t a)
{
    if (a >= 0x8000 && a < 0xd000) return m_s.ram[a - 0x8000];
    if (a >= 0x7e00 && a < 0x8000) return m_s.video[a - 0x7e00];
    switch (a) {
    case 0x7df8: m_s.rxReady = 0; return m_s.rx;
    case 0x7df9: m_s.looked = m_s.now; return uint8_t((m_s.txFull ? 0 : 1) | (m_s.rxReady ? 2 : 0) | (m_s.txFull || m_s.txBits ? 0 : 4) | 0x80);
    case 0x7dfc: m_s.full = 0; return m_s.key;
    case 0x7dfd: return 0xff;
    case 0x7dfe: return uint8_t((m_s.portC & 0xdf) | (m_s.full ? 0x20 : 0));
    }
    return m_rom[a];
}
void Tk80bsCore::write(uint16_t a, uint8_t d)
{
    if (a >= 0x8000 && a < 0xd000) m_s.ram[a - 0x8000] = d;
    else if (a >= 0x7e00 && a < 0x8000) m_s.video[a - 0x7e00] = d;
    else switch (a) {
    case 0x7df8: m_s.tx = d; m_s.txFull = 1; break;
    case 0x7df9:
        if (!m_s.next) { m_s.mode = d; m_s.next = 1; }
        else { m_s.command = d; if (d & 0x40) { m_s.next = 0; m_s.txFull = m_s.rxReady = m_s.rxBit = 0; m_s.idle = 301; } }
        break;
    case 0x7dfe: m_s.portC = d; break;
    case 0x7dff: if (d & 0x80) m_s.portC = 0; else { const uint8_t b = uint8_t(1 << (d >> 1 & 7)); m_s.portC = uint8_t(d & 1 ? m_s.portC | b : m_s.portC & ~b); } break;
    }
}

void Tk80bsCore::keys()
{
    const bool shift = row(12) & 2, kana = m_s.kana && h.at >= h.length; int c = -1;
    for (int i = 0; i < 96; i++) if (row(i >> 3) >> (i & 7) & 1) c = i;
    if (c < 0 && m_in & 0x3f) c = m_in & 1 ? 0x1d : m_in & 2 ? 0x1c : m_in & 4 ? 0x1e : m_in & 8 ? 0x1f : m_in & 16 ? ' ' : 13;
    if (c < 0) { m_s.last = 0; return; }
    const char* q;
    if (kana && c > ' ' && (q = std::strchr(KANA_KEY, c))) { c = KANA[q - KANA_KEY]; if (shift) c = c == 0xdc ? 0xa6 : c >= 0xb1 && c <= 0xb5 ? c - 10 : c >= 0xd4 && c <= 0xd6 ? c - 0x28 : c == 0xc2 ? 0xaf : c == 0xc8 ? 0xa4 : c == 0xd9 ? 0xa1 : c == 0xdf ? 0xa2 : c == 0xd1 ? 0xa3 : c == 0xd2 ? 0xa5 : c; }
    else if (row(12) & 1 && c >= '@') c &= 31;
    else if (shift && c > ' ' && (q = std::strchr(PLAIN, c))) c = SHIFTED[q - PLAIN];
    if (c + 1 == m_s.last + (m_s.last ? 0 : 1) && m_s.last && (++m_s.held < 30 || m_s.held % 5)) return;
    if (c + 1 != m_s.last) m_s.held = 0;
    m_s.last = uint8_t(c + 1); m_s.key = uint8_t(c); m_s.full = 1;
}

void Tk80bsCore::uart(int n)
{
    static constexpr int BIT = int(CLOCK / 300);
    if (m_s.command & 4 && (m_s.rxBit || m_s.now - m_s.looked < 20000)) {          // (there is no switch for the motor: it waits for the program)
        m_s.tape += uint64_t(n);
        const int e = tapeLevel(m_s.tape, CLOCK);
        if (e != m_s.ear) { m_s.ear = uint8_t(e); const uint64_t w = m_s.tape - m_s.since; m_s.line = w < uint64_t(CLOCK / 1200 * 3 / 8) || w > uint64_t(CLOCK / 1700); m_s.since = m_s.tape; if (!m_s.rxBit && !m_s.line) { m_s.rxBit = 1; m_s.rxLeft = BIT * 11 / 8; m_s.rxByte = 0; } }
        if (m_s.rxBit && (m_s.rxLeft -= n) <= 0) {
            m_s.rxLeft += BIT;
            if (m_s.rxBit <= 8) { if (m_s.line) m_s.rxByte |= uint8_t(1 << (m_s.rxBit - 1)); m_s.rxBit++; }
            else { if (m_s.line) { m_s.rx = m_s.rxByte; m_s.rxReady = 1; } m_s.rxBit = 0; }
        }
    }
    if (m_s.command & 1) {
        // a quarter of a 1200 Hz wave at a time, sixteen to a bit
        if ((m_s.txLeft -= n) > 0) return;
        m_s.txLeft += BIT / 16;
        if (!(m_s.at & 15)) {
            if (!m_s.txBits && m_s.txFull && m_s.idle > 300) m_s.idle = -60;                        // a tone to begin with
            if (!m_s.txBits && m_s.txFull && m_s.idle >= 0) { m_s.txNow = m_s.tx; m_s.txFull = 0; m_s.txBits = 11; }
            m_s.bit = !m_s.txBits ? 1 : m_s.txBits == 11 ? 0 : m_s.txBits > 2 ? m_s.txNow >> (10 - m_s.txBits) & 1 : 1;
            if (m_s.txBits) { m_s.txBits--; m_s.idle = 0; } else if (m_s.idle < 500) m_s.idle++;       // (it never turns this off)
        }
        if (m_s.idle > 300) { m_s.at++; return; }
        const int v = m_s.bit ? !(m_s.at & 1) : !(m_s.at & 2);
        if (v != m_s.out) { m_s.out = uint8_t(v); tapeOut(v, m_s.now, CLOCK); }
        m_s.at++;
    }
}

void Tk80bsCore::frame()
{
    keys();
    for (h.cycles += CLOCK / 60; h.cycles > 0;) {
        const int n = m_cpu.step(); h.cycles -= n; m_s.now += uint64_t(n);
        uart(n);
        const float v = m_s.command & 4 && h.running < 5 ? (m_s.ear ? 800.f : -800.f) : 0.f;
        for (int i = 0; i < n; i++) mix(v, CLOCK / 44100);
    }
    const uint32_t on = 0xfff0f0f0, off = 0xff080808;
    std::fill(m_frame.begin(), m_frame.end(), off);
    const uint8_t* f = m_font + (m_s.portC & 2 ? 0 : 0x800);
    for (int y = 0; y < 128; y++) {
        uint32_t* o = &m_frame[size_t((y + 12) * W + 16)];
        for (int x = 0; x < 32; x++) { const uint8_t g = f[m_s.video[(y >> 3) * 32 + x] << 3 | (y & 7)]; for (int i = 0; i < 8; i++) *o++ = g << i & 0x80 ? on : off; }
    }
}

// "READY?", "OK" (a letter's code is its place from @)
bool Tk80bsCore::ready() { return h.flash > 0; }

bool Tk80bsCore::press(char c, uint8_t* rows)
{
    bool shift = false;
    if (c >= 'a' && c <= 'z') c = char(c - 32);
    if (c > ' ') { const char* q = std::strchr(SHIFTED, c); if (q) { c = PLAIN[q - SHIFTED]; shift = true; } }
    if (c < 4 || c > 95) return false;
    rows[c >> 3] |= uint8_t(1 << (c & 7)); if (shift) rows[12] |= 2;
    return true;
}

void Tk80bsCore::start() { h.head[0] = {}; reset(); h.deck = 0; if (!m_quiet && !m_tape[0].empty()) type(std::string(m_basic ? "" : "\x02\x06" "BA\r") + "\x02\x14" "LOAD\r\x02\x04Y\r\x01RUN\r", 30); }

bool Tk80bsCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive < 0 || drive > 2) return false;
    if (path.empty()) { mediaEject(drive); return true; }
    const auto d = TapeWave::file(path);
    if (!TapeWave::isWav(d)) { error = "This machine takes tapes (.wav)."; return false; }
    if (!m_tape[drive == 1].fromWav(d, error)) return false;
    h.head[drive == 1].rewind();
    if (drive == 0) start();
    return true;
}
