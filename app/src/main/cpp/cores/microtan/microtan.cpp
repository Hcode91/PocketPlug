// PocketPlug - Tangerine Microtan 65: see microtan.h
// SPDX-License-Identifier: BSD-3-Clause
#include "microtan.h"

namespace {
uint8_t mR(void* c, uint16_t a) { return static_cast<MicrotanCore*>(c)->read(a); }
void mW(void* c, uint16_t a, uint8_t d) { static_cast<MicrotanCore*>(c)->write(a, d); }
// row * 8 + bit, without and with SHIFT (the letters are capitals)
const char KEYS[2][73] = { "\x1b" "1234567" "890:-\x0c\x7f^" "QWERTYUI" "OP[]\r\x03\1\1" "ASDFGHJK" "L;@\\\1ZXC" "VBNM,./\1" "\n -,\r.01" "23456789",
                           "\x1b!\"#$%&'" "()~*=\x0c\x7f_" "qwertyui" "op{}\r\x03\1\1" "asdfghjk" "l+`|\1zxc" "vbnm<>?\1" "\n -,\r.01" "23456789" };
}

MicrotanCore::MicrotanCore() : HomeCore("MT65"), m_frame(W * H, 0xff000000) { m_mods[5] = 0x10; m_hold = 3; loaded(); }
void MicrotanCore::loaded() { m_cpu.setBus(this, mR, mW); }

bool MicrotanCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    struct Part { const char* name; const char* zip; int at; size_t size; };
    static const Part P[] = { { "basl.j2", "tanbus_tanex.zip", 0, 0x1000 }, { "basm.h2", "tanbus_tanex.zip", 0x1000, 0x1000 }, { "bash.d3", "tanbus_tanex.zip", 0x2000, 0x800 }, { "toolkit.e2", "tanbus_tanex.zip", 0x2800, 0x800 },
        { "xbug.g2", "tanbus_tanex.zip", 0x3000, 0x800 }, { "tanbug23.k3", "mt65.zip", 0x3800, 0x800 }, { "charset.rom", "mt65.zip", -1, 0x800 } };
    for (auto& p : P) {
        const RomFile* f = nullptr; for (auto& r : roms) if (r.name == p.name && r.data.size() == p.size) f = &r;
        if (!f) { error = std::string("Missing ") + p.name + " (from " + p.zip + ")"; return false; }
        std::copy(f->data.begin(), f->data.end(), p.at < 0 ? m_font : m_rom + p.at);
    }
    reset();
    return true;
}

void MicrotanCore::reset() { m_s = State(); std::fill_n(&m_s.ram[0x200], 0x200, 0x20); fresh(); restart(); }
void MicrotanCore::restart() { for (auto& v : m_s.via) v.reset(); for (auto& a : m_ay) a.reset(); m_s.strobe = 0; m_cpu = M6502(); loaded(); m_cpu.reset(); }

// ---- memory ----
uint8_t MicrotanCore::read(uint16_t a)
{
    if (a >= 0xc000) return m_rom[a - 0xc000];
    if (a < 0xbc00) return m_s.ram[a];
    if (a >= 0xbff0) {
        if ((a & 3) == 0) m_s.blocks = 1;
        return (a & 3) == 3 ? uint8_t((m_s.ascii & 0x7f) | m_s.strobe << 7) : 0xff;
    }
    if (a == 0xbc01) return m_ay[0].read();
    if (a == 0xbc03) return m_ay[1].read();
    // XBUG reads port B before it waits for a wave from the tape, timer 1 before it waits to write one
    if (a == 0xbfc0) m_s.listens = 1;
    if (a == 0xbfc4) m_s.listens = 0;
    if (a == 0xbfcd) { m_s.looks = m_s.now - m_s.looked < 300 ? std::min(m_s.looks + 1, 1000) : m_s.looks > 20 ? m_s.looks : 0; m_s.looked = m_s.now; }
    if ((a & 0xfff0) == 0xbfc0) return m_s.via[0].read(a, uint8_t(~((m_in >> 4 & 1) << 2 | (m_in >> 5 & 1) << 3 | (m_in & 1) << 4 | (m_in >> 2 & 1) << 5 | (m_in >> 1 & 1) << 6 | (m_in >> 3 & 1) << 7)), 0xff);
    if ((a & 0xfff0) == 0xbfe0) return m_s.via[1].read(a, 0xff, 0xff);
    return a == 0xbfd1 ? 0x10 : 0xff;
}
void MicrotanCore::write(uint16_t a, uint8_t d)
{
    if (a < 0xbc00) { m_s.ram[a] = d; if (a >= 0x200 && a < 0x400) m_s.chunky[a - 0x200] = m_s.blocks; return; }
    if (a >= 0xc000) return;
    if (a >= 0xbff0) { if ((a & 3) == 0) m_s.strobe = 0; if ((a & 3) == 1) m_s.nmi = 8; if ((a & 3) == 3) m_s.blocks = 0; return; }
    if (a < 0xbc04) { Ay8910& y = m_ay[a >> 1 & 1]; if (a & 1) y.write(d); else y.address(d); return; }
    if ((a & 0xfff0) == 0xbfc0) m_s.via[0].write(a, d);
    if ((a & 0xfff0) == 0xbfe0) m_s.via[1].write(a, d);
}

// the keyboard has a chip of its own: one character for each press, more when it's held
void MicrotanCore::keys()
{
    int at = -1; for (int i = 0; i < 72; i++) if (row(i >> 3) >> (i & 7) & 1 && KEYS[0][i] != 1) at = i;
    if (at < 0) { m_s.last = 0; m_s.held = 0; return; }
    if (m_s.last == at + 1 && (++m_s.held < 30 || m_s.held % 5)) return;
    if (m_s.last != at + 1) m_s.held = 0;
    m_s.last = uint8_t(at + 1);
    const bool shift = (row(5) & 0x10) | (row(6) & 0x80);
    uint8_t c = uint8_t(KEYS[shift][at]); if (row(3) & 0x40) c &= 0x1f;
    m_s.ascii = c; m_s.strobe = 1;
}

// ---- time ----
void MicrotanCore::frame()
{
    if (m_s.want && !--m_s.want) picture();
    keys();
    for (h.cycles += double(LINES) * LINE; h.cycles > 0;) {
        m_cpu.setIrq(m_s.strobe || m_s.via[0].irq() || m_s.via[1].irq());
        const int n = m_cpu.step(); h.cycles -= n;
        if (m_s.nmi) { if (m_s.nmi <= n) { m_s.nmi = 0; m_cpu.pulseNmi(); } else m_s.nmi = uint8_t(m_s.nmi - n); }
        // the tape goes while the computer keeps looking for its waves
        if (m_s.now - m_s.looked > 15000) m_s.looks = 0;
        if (m_s.looks > 20 && m_s.listens) m_s.via[0].set(3, tapeLevel(m_s.now, CLOCK));
        for (int i = 0; i < n; i++) {
            m_s.via[0].tick(); m_s.via[1].tick();
            mix((m_ay[0].clock() + m_ay[1].clock()) * 5000, CLOCK / 44100);
        }
        m_s.now += uint64_t(n);
        const int o = m_s.via[0].portB() >> 7; if (o != m_s.ear) { m_s.ear = uint8_t(o); if (!m_s.listens && m_s.via[0].acr & 0x80 && m_s.via[0].ddrb & 0x80) tapeOut(o, m_s.now, CLOCK); }
    }
    static const uint32_t C[3] = { 0xffe8ecf0, 0xff40f060, 0xffffb020 };
    const uint32_t on = C[m_colour >= 0 && m_colour < 3 ? m_colour : 0], off = 0xff0c0c0e;
    std::fill(m_frame.begin(), m_frame.end(), off);
    for (int y = 0; y < 256; y++) for (int x = 0; x < 32; x++) {
        const int at = y / 16 * 32 + x, l = y & 15; const uint8_t c = m_s.ram[0x200 + at];
        const int q = c >> (l >> 2) * 2 & 3;
        const uint8_t g = m_s.chunky[at] ? uint8_t((q & 1 ? 0xf0 : 0) | (q & 2 ? 0x0f : 0)) : m_font[(c & 0x7f) << 4 | l];
        uint32_t* o = &m_frame[size_t((y + 8) * W + 8 + x * 8)];
        for (int i = 0; i < 8; i++) o[i] = g << i & 0x80 ? on : off;
    }
}

// BASIC says READY and waits, or TANBUG its name
bool MicrotanCore::ready()
{
    auto has = [&](const char* w) { const uint8_t* v = &m_s.ram[0x200]; return std::search(v, v + 0x200, w, w + std::strlen(w), [](uint8_t a, char b) { return (a & 0x7f) == b; }) != v + 0x200; };
    return has("READY") || has("TANBUG") || has("OK");
}

bool MicrotanCore::press(char c, uint8_t* rows)
{
    for (int s = 0; s < 2; s++) for (int i = 0; i < 72; i++) if (c > 4 && KEYS[s][i] == c) { rows[i >> 3] |= uint8_t(1 << (i & 7)); if (s) rows[5] |= 0x10; return true; }
    return false;
}

void MicrotanCore::picture()
{
    const auto& d = m_picture; size_t p;
    if (d.size() == 8263) { std::copy_n(d.begin(), 0x2000, m_s.ram); p = 0x2000; }
    else {
        const size_t n = size_t(d[2] | d[3] << 8) + 1; std::copy_n(d.begin() + 4, std::min<size_t>(n, sizeof(m_s.ram)), m_s.ram); p = 4 + n;
        for (int i = 0; i < 16; i++) m_s.via[0].write(i, d[p++]);
        for (int i = 0; i < 16; i++) m_s.via[1].write(i, d[p++]);
        p += 17; m_s.blocks = d[p++] & 1;
        for (auto& y : m_ay) for (int i = 0; i < 16; i++) { y.address(uint8_t(i)); y.write(d[p++]); }
    }
    for (size_t i = 0; i < 0x200; i++) m_s.chunky[i] = d[p + i / 8] >> (i & 7) & 1;
    p += 64;
    m_cpu.pc = uint16_t(d[p] | d[p + 1] << 8); m_cpu.p = d[p + 2] | 0x20; m_cpu.a = d[p + 3]; m_cpu.x = d[p + 4]; m_cpu.y = d[p + 5]; m_cpu.s = d[p + 6];
    m_s.strobe = 0;
}

void MicrotanCore::start()
{
    h.head[0] = {}; reset(); h.deck = 0;
    if (!m_picture.empty()) { m_s.want = 50; return; }
    // (it counts its memory after the first RETURN; the rest of the questions are the user's)
    if (!m_quiet && !m_tape[0].empty()) type("\x03" "BAS\r\x02\x05\r\x02\x46\r\x02\x14LOAD\r", 40);
}

bool MicrotanCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive < 0 || drive > 2) return false;
    TapeWave& t = m_tape[drive == 1];
    if (path.empty()) { t.clear(); h.head[drive == 1].rewind(); return true; }
    const auto d = TapeWave::file(path);
    if (drive != 1) m_picture.clear();
    if (TapeWave::isWav(d)) { if (!t.fromWav(d, error)) return false; }
    else if (drive != 1 && (d.size() == 8263 || (d.size() > 200 && size_t(d[2] | d[3] << 8) + 158 == d.size()))) { m_tape[0].clear(); m_picture = d; }
    else { error = "This machine takes memory pictures (.m65 .dmp) and tapes (.wav)."; return false; }
    h.head[drive == 1].rewind();
    if (drive == 0) start();
    return true;
}
