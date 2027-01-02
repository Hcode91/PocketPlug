// PocketPlug - Mitsubishi Multi 8: see multi8.h
// SPDX-License-Identifier: BSD-3-Clause
#include "multi8.h"

#define ME(c) static_cast<Multi8Core*>(c)
namespace {
uint8_t mR(void* c, uint16_t a) { return ME(c)->read(a); }
void mW(void* c, uint16_t a, uint8_t d) { ME(c)->write(a, d); }
uint8_t pR(z80* z, uint8_t p) { return ME(z->userdata)->in(p); }
void pW(z80* z, uint8_t p, uint8_t d) { ME(z->userdata)->out(p, d); }
// what SHIFT makes of 0 1 2 ... : ; <
const char PLAIN[] = "0123456789:;<-[@]^", SHIFTED[] = "=!\"#$%&'().,>/+`}~";
}

Multi8Core::Multi8Core() : HomeCore("MUL8"), m_frame(W * H, 0xff000000) { m_mods[12] = 2; m_hold = 5; }

bool Multi8Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        if (r.name == "basic.rom" && r.data.size() == 0x8000) { std::copy(r.data.begin(), r.data.end(), m_rom); got |= 1; }
        if (r.name == "font.rom" && r.data.size() == 0x800) { std::copy(r.data.begin(), r.data.end(), m_font); got |= 2; }
        if (r.name == "kanji.rom" && r.data.size() == 0x20000) m_kanji = r.data;
    }
    if (got != 3) { error = std::string("Missing ") + (got & 1 ? "font.rom" : "basic.rom") + " (from multi8.zip)"; return false; }
    reset();
    return true;
}

void Multi8Core::loaded() { m_cpu.userdata = this; m_cpu.read_byte = mR; m_cpu.write_byte = mW; m_cpu.port_in = pR; m_cpu.port_out = pW; }
void Multi8Core::reset()
{
    fresh(); m_s = State(); m_s.bank = 0x0f; m_s.ear = 1; m_s.line = 1; m_ay.reset(); m_fm = 0; m_voice = 0;
    z80_init(&m_cpu); loaded();
}

// ---- memory ----
uint8_t Multi8Core::read(uint16_t a) const
{
    if (a < 0x8000) return m_rom[a];
    if (a >= 0xc000) return m_s.ram[a - 0xc000];
    if (!(m_s.bank & 0x10)) return m_s.work[a - 0x8000];
    uint8_t v = 0xff; for (int i = 0; i < 4; i++) if (!(m_s.bank >> i & 1)) v &= m_s.video[i * 0x4000 + a - 0x8000];
    return v;
}
void Multi8Core::write(uint16_t a, uint8_t d)
{
    if (a < 0x8000) return;
    if (a >= 0xc000) m_s.ram[a - 0xc000] = d;
    else if (!(m_s.bank & 0x10)) m_s.work[a - 0x8000] = d;
    else for (int i = 0; i < 4; i++) if (!(m_s.bank >> i & 1)) m_s.video[i * 0x4000 + a - 0x8000] = d;
}

uint8_t Multi8Core::in(uint8_t p)
{
    switch (p) {
    case 0x00: if (!m_s.mcu) { m_s.mcu = 1; return 3; } m_s.flag = 0; return m_s.key;
    case 0x01: if (m_s.mcu == 0) return 1; if (m_s.mcu < 3) return ++m_s.mcu == 2; return uint8_t(m_s.flag | m_s.shift << 7);
    case 0x18: case 0x1a: return m_ay.read();
    case 0x1c: return m_s.vblank ? 0x20 : 0;
    case 0x1d: return m_s.index >= 12 && m_s.index < 18 ? m_s.reg[m_s.index] : 0;
    case 0x20: m_s.rxReady = 0; return m_s.rx;
    case 0x21: return uint8_t(0x80 | (m_s.txFull ? 0 : 1) | m_s.rxReady << 1 | (!m_s.txFull && !m_s.txBits ? 4 : 0));
    case 0x28: return uint8_t(0x9f | m_s.vblank << 5);
    case 0x24: case 0x25: case 0x26: { m_s.pitNext[3] ^= 1; const int c = p & 3, v = m_s.pitLeft[c]; return uint8_t(m_s.pitNext[3] ? v : v >> 8); }
    case 0x2c: return m_s.pending;
    case 0x2d: return m_s.mask;
    case 0x29: return m_s.show;
    case 0x2a: return m_s.bank;
    }
    if (p >= 0x30 && p < 0x38) return m_s.pens[p & 7];
    if (p == 0x40 || p == 0x41) { const size_t a = size_t(m_s.kanji) << 1 | (p & 1); return a < m_kanji.size() ? m_kanji[a] : 0xff; }
    return 0xff;
}
void Multi8Core::out(uint8_t p, uint8_t d)
{
    switch (p) {
    case 0x18: m_ay.address(d); return;
    case 0x19: m_ay.write(d); return;
    case 0x1c: m_s.index = d & 31; return;
    case 0x1d: m_s.reg[m_s.index] = d; return;
    case 0x20: m_s.tx = d; m_s.txFull = 1; return;
    case 0x21:
        if (!m_s.uartNext) { m_s.mode = d; m_s.uartNext = 1; }
        else { if (d & 0x40) m_s.uartNext = 0; m_s.command = d; if (!(d & 4)) m_s.rxBit = 0; }
        return;
    // an 8253: 0 is the tape's speed, 1 a clock for 2, and both go to the 8259
    case 0x24: case 0x25: case 0x26: {
        const int c = p & 3;
        if (m_s.pitNext[c] ^= 1) m_s.pit[c] = uint16_t((m_s.pit[c] & 0xff00) | d); else { m_s.pit[c] = uint16_t((m_s.pit[c] & 0xff) | d << 8); m_s.pitLeft[c] = m_s.pit[c] ? m_s.pit[c] : 0x10000; }
        return;
    }
    case 0x27: if ((d >> 6) < 3) m_s.pitNext[d >> 6] = (d >> 4 & 3) == 2; return;
    case 0x2c:
        if (d & 0x10) { m_s.icw = 1; m_s.pending = m_s.service = 0; m_s.mask = 0; }
        else if (!(d & 8) && d & 0x20) { if (d & 0x40) m_s.service &= uint8_t(~(1 << (d & 7))); else m_s.service &= uint8_t(m_s.service - 1); }
        return;
    case 0x2d: if (m_s.icw) { m_s.icw = 0; m_s.page = d; } else m_s.mask = d; return;
    case 0x29: m_s.show = d; return;
    case 0x2a: m_s.bank = d; return;
    case 0x2b: if (!(d & 0x80)) { const uint8_t b = uint8_t(1 << (d >> 1 & 7)); if (d & 1) m_s.bank |= b; else m_s.bank &= uint8_t(~b); } return;
    case 0x40: m_s.kanji = uint16_t((m_s.kanji & 0xff00) | d); return;
    case 0x41: m_s.kanji = uint16_t((m_s.kanji & 0xff) | d << 8); return;
    }
    if (p >= 0x30 && p < 0x38) { m_s.pens[p & 7] = d; m_s.mono = 1; for (uint8_t v : m_s.pens) if (v) m_s.mono = 0; }
}

// the keyboard's processor: one character a press, more when it's held
void Multi8Core::keys()
{
    m_s.shift = row(12) >> 1 & 1;
    int c = -1;
    for (int i = 0; i < 96; i++) if (row(i >> 3) >> (i & 7) & 1) c = i;
    if (c < 0 && m_in & 0x3f) c = m_in & 1 ? 0x16 : m_in & 2 ? 0x19 : m_in & 4 ? 0x17 : m_in & 8 ? 0x18 : m_in & 0x10 ? 0x20 : 13;
    if (c < 0) { m_s.last = 0; return; }
    if (c >= 'A' && c <= 'Z') { if (!(m_s.shift ^ m_s.caps)) c += 32; if (row(12) & 1) c &= 31; }
    else if (m_s.shift) { const char* q = std::strchr(PLAIN, c); if (c && q) c = SHIFTED[q - PLAIN]; }
    if (c + 1 == m_s.last && (++m_s.held < 30 || m_s.held % 5)) return;
    if (c + 1 != m_s.last) m_s.held = 0;
    m_s.last = uint8_t(c + 1); m_s.key = uint8_t(c); m_s.flag = 1;
}

// ---- the tape: 1200 Hz for 0, 2400 Hz for 1, an 8251 in between ----
void Multi8Core::wave(int v) { m_s.out = uint8_t(v); tapeOut(v, m_cpu.cyc, CLOCK); }
void Multi8Core::timers(int n)
{
    auto run = [&](int c, int by) { int k = 0; if (!m_s.pit[c]) return 0; for (m_s.pitLeft[c] -= by; m_s.pitLeft[c] <= 0; m_s.pitLeft[c] += m_s.pit[c]) k++; return k; };
    const int ms = run(1, (n + m_s.half) >> 1); m_s.half = uint8_t((n + m_s.half) & 1); if (!ms) return;       // (these at half the speed)
    m_s.pending |= 0x20;
    if (run(2, ms)) m_s.pending |= 0x40;
}
// the 8259 puts a CALL on the bus
void Multi8Core::interrupt()
{
    const uint8_t want = uint8_t(m_s.pending & ~m_s.mask);
    if (!want || !m_cpu.iff1 || m_cpu.iff_delay) return;
    int i = 0; while (!(want >> i & 1)) i++;
    if (m_s.service & ((1 << (i + 1)) - 1)) return;
    m_s.pending &= uint8_t(~(1 << i)); m_s.service |= uint8_t(1 << i);
    m_cpu.iff1 = m_cpu.iff2 = 0; if (m_cpu.halted) m_cpu.halted = 0;
    m_cpu.sp = uint16_t(m_cpu.sp - 2); write(m_cpu.sp, uint8_t(m_cpu.pc)); write(uint16_t(m_cpu.sp + 1), uint8_t(m_cpu.pc >> 8));
    m_cpu.pc = uint16_t(m_s.page << 8 | i * 8); m_cpu.cyc += 17;
}
void Multi8Core::uart(int n)
{
    const int BIT = std::max(200, int(m_s.pit[0]) * 16);
    const bool motor = m_ay.s.regs[14] & 2;
    const int bits = 5 + (m_s.mode >> 2 & 3) + (m_s.mode >> 4 & 1), factor = (m_s.mode & 3) == 3 ? 4 : 1;      // (x 64: 300 baud)
    if (m_s.command & 4 && motor) {
        const int e = tapeLevel(m_cpu.cyc, CLOCK);
        if (e != m_s.ear) { m_s.ear = uint8_t(e); m_s.line = m_cpu.cyc - m_s.since < uint64_t(CLOCK / 1200 * 3 / 8); m_s.since = m_cpu.cyc; if (!m_s.rxBit && !m_s.line) { m_s.rxBit = 1; m_s.rxLeft = BIT * factor * 11 / 8; m_s.rxByte = 0; } }
        if (m_s.rxBit && (m_s.rxLeft -= n) <= 0) {
            m_s.rxLeft += BIT * factor;
            if (m_s.rxBit <= bits) { if (m_s.line && m_s.rxBit <= 8) m_s.rxByte |= uint8_t(1 << (m_s.rxBit - 1)); m_s.rxBit++; }
            else { if (m_s.line) { m_s.rx = m_s.rxByte; m_s.rxReady = 1; } m_s.rxBit = 0; }
        }
    }
    if (m_s.command & 1) {
        if ((m_s.txLeft -= n) > 0) return;
        // a quarter of a bit
        m_s.txLeft += BIT / 4;
        const int q = m_s.waveAt & 3;
        if (!q) {
            if (factor == 1 || !(m_s.waveAt & 12)) {
                if (!m_s.txBits && m_s.txFull) { m_s.txNow = m_s.tx; m_s.txFull = 0; m_s.txBits = uint8_t(bits + 4); m_s.counter = 0; }
                if (m_s.txBits) { m_s.counter = m_s.txBits == bits + 4 ? 0 : m_s.txBits > 3 ? m_s.txNow >> (bits + 3 - m_s.txBits) & 1 : 1; m_s.txBits--; } else m_s.counter = 1;
            }
        }
        if (motor && (m_s.counter || !(q & 1))) wave(m_s.counter ? !(q & 1) : !(q & 2));
        m_s.waveAt++;
    }
}

// ---- time ----
void Multi8Core::frame()
{
    keys();
    static constexpr double rate = CLOCK / 1789772;
    for (int l = 0; l < LINES; l++) {
        m_s.vblank = l >= 200;
        for (h.cycles += CLOCK / 60 / LINES; h.cycles > 0;) {
            const uint64_t t = m_cpu.cyc;
            interrupt();
            z80_step(&m_cpu);
            const int n = int(m_cpu.cyc - t); h.cycles -= n;
            uart(n); timers(n);
            for (m_fm += n; m_fm >= rate; m_fm -= rate) m_voice = m_ay.clock() * 7000;
            const float beep = m_ay.s.regs[14] & 8 && (m_cpu.cyc / 1667 & 1) ? 5000.f : 0.f;
            for (int i = 0; i < n; i++) mix(m_voice + beep, CLOCK / 44100);
        }
    }
    draw();
}

void Multi8Core::draw()
{
    static const uint32_t C[8] = { 0xff000000, 0xff0000ff, 0xffff0000, 0xffff00ff, 0xff00ff00, 0xff00ffff, 0xffffff00, 0xffffffff };
    const uint8_t* v = m_s.video;
    for (int y = 0; y < H; y++) for (int x = 0; x < 80; x++) {
        const int at = y * 80 + x; uint32_t* o = &m_frame[size_t(y * W + x * 8)];
        for (int i = 7; i >= 0; i--) {
            int c = (v[at] >> i & 1) | (v[0x4000 + at] >> i & 1) << 1 | (v[0x8000 + at] >> i & 1) << 2;
            if (m_s.mono) c = c & m_s.show & 7 ? 7 : 0;
            *o++ = C[c];
        }
    }
    const int lines = (m_s.reg[9] & 31) + 1, rows = m_s.reg[6], start = (m_s.reg[12] & 0x3f) << 8 | m_s.reg[13], cursor = (m_s.reg[14] & 0x3f) << 8 | m_s.reg[15], step = m_s.show & 0x40 ? 1 : 2;
    const bool on = (m_s.reg[10] & 0x60) != 0x20 && (!(m_s.reg[10] & 0x40) || h.flash & 16);
    for (int y = 0; y < std::min(rows * lines, H); y++) for (int x = 0; x < 80; x += step) {
        const int at = (start + y / lines * 80 + x) & 0x7ff, l = y % lines; const uint8_t t = v[0xc000 + at], a = v[0xc800 + at];
        uint8_t g = a & 0x20 ? 0xff : 0; if (on && at == (cursor & 0x7ff)) g ^= 0xff;
        if (l < 8) g ^= m_font[t << 3 | l];
        const uint32_t c = C[m_s.show & 0x80 ? 7 : a & 7]; uint32_t* o = &m_frame[size_t(y * W + x * 8)];
        for (int i = 0; i < 8; i++) if (g << i & 0x80) for (int k = 0; k < step; k++) o[i * step + k] = c;
    }
}

// BASIC says Ok and waits
bool Multi8Core::ready()
{
    const int start = (m_s.reg[12] & 0x3f) << 8 | m_s.reg[13], step = m_s.show & 0x40 ? 1 : 2;
    for (int l = 0; l < m_s.reg[6]; l++) { const int a = 0xc000 + ((start + l * 80) & 0x7ff); if (m_s.video[a] == 'O' && (m_s.video[a + step] | 32) == 'k') return true; }
    return false;
}

bool Multi8Core::press(char c, uint8_t* rows)
{
    bool shift = false;
    if (c >= 'a' && c <= 'z') { c = char(c - 32); shift = m_s.caps; }
    else if (c >= 'A' && c <= 'Z') shift = !m_s.caps;
    else if (c > ' ') { const char* q = std::strchr(SHIFTED, c); if (q) { c = PLAIN[q - SHIFTED]; shift = true; } }
    if (c < 4 || c > 95) return false;
    rows[c >> 3] |= uint8_t(1 << (c & 7)); if (shift) rows[12] |= 2;
    return true;
}

std::string Multi8Core::name() const
{
    // half waves to bits, bits to bytes; ten D3 and then six letters
    const auto& l = m_tape[0].len; const uint32_t LONG = TapeWave::UNIT / 3200;
    std::string bits; int shorts = 0, longs = 0;
    for (size_t i = 0; i < l.size() && bits.size() < 200000; i++) {
        if (l[i] > TapeWave::UNIT / 1000) { shorts = longs = 0; continue; }
        if (l[i] < LONG) { longs = 0; if (++shorts == 4) { bits += '1'; shorts = 0; } } else { shorts = 0; if (++longs == 2) { bits += '0'; longs = 0; } }
    }
    std::string got; int marks = 0;
    for (size_t i = 0; i + 11 < bits.size();) {
        if (bits[i] != '0') { i++; continue; }
        int v = 0; for (size_t k = 0; k < 8; k++) v |= (bits[i + 1 + k] - '0') << k;
        if (bits[i + 9] != '1') { i++; marks = 0; continue; }
        i += 10;
        if (v == 0xd3 && got.empty()) { marks++; continue; }
        if (marks < 6) { marks = 0; continue; }
        if (!v || got.size() == 6) return got;
        got += char(v);
    }
    return got;
}

void Multi8Core::start()
{
    h.head[0] = {}; reset(); h.deck = 0;
    if (!m_quiet && !m_tape[0].empty()) type("\x03" "cload\"" + name() + "\"\r\x01\x03run\r", 60);
}

bool Multi8Core::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive < 0 || drive > 2) return false;
    TapeWave& t = m_tape[drive == 1];
    if (path.empty()) { t.clear(); h.head[drive == 1].rewind(); return true; }
    const auto d = TapeWave::file(path);
    if (!TapeWave::isWav(d)) { error = "This machine takes tapes (.wav)."; return false; }
    if (!t.fromWav(d, error)) return false;
    h.head[drive == 1].rewind();
    if (drive == 0) start();
    return true;
}
