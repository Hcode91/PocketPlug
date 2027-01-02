// PocketPlug - National / Panasonic JR-200: see jr200.h
// SPDX-License-Identifier: BSD-3-Clause
#include "jr200.h"
#include "vjr/cassette.hpp"

namespace {
// row * 8 + bit: letters, SHIFT, GRAPH, GRAPH SHIFT, KANA, KANA SHIFT
const uint8_t KEYS[6][56] = {
    { 0x31,0x32,0x33,0x34,0x35,0x36,0x37,0x38, 0x39,0x30,0x2d,0x5e,0x08,0x7f,0x13,0x5c, 0x71,0x77,0x65,0x72,0x74,0x79,0x75,0x69, 0x6f,0x70,0x40,0x5b,0x0d,0x61,0x73,0x64,
      0x66,0x67,0x68,0x6a,0x6b,0x6c,0x3b,0x3a, 0x5d,0x7a,0x78,0x63,0x76,0x62,0x6e,0x6d, 0x2c,0x2e,0x2f,0x20,0x1e,0x1d,0x1f,0x1c },
    { 0x21,0x22,0x23,0x24,0x25,0x26,0x27,0x28, 0x29,0x20,0x3d,0x5f,0x08,0x7f,0x13,0x7c, 0x51,0x57,0x45,0x52,0x54,0x59,0x55,0x49, 0x4f,0x50,0x60,0x7b,0x0d,0x41,0x53,0x44,
      0x46,0x47,0x48,0x4a,0x4b,0x4c,0x2b,0x2a, 0x7d,0x5a,0x58,0x43,0x56,0x42,0x4e,0x4d, 0x3c,0x3e,0x3f,0x20,0x1e,0x1d,0x1f,0x1c },
    { 0x81,0x82,0x83,0x84,0x85,0x86,0x87,0x88, 0x89,0x30,0xed,0x8c,0x08,0x7f,0x13,0x8e, 0x98,0x9b,0x99,0xec,0xeb,0x9a,0xe9,0x90, 0x8d,0xe0,0xea,0x5b,0x0d,0x91,0x92,0x93,
      0x94,0x95,0x96,0x97,0xef,0xf0,0x3b,0x3a, 0x5d,0xfa,0xf8,0xe3,0xf6,0xe2,0xee,0x8a, 0x2c,0x2e,0x2f,0x20,0x1e,0x1d,0x1f,0x1c },
    { 0x81,0x82,0x83,0x84,0x85,0x86,0x87,0x88, 0x89,0x30,0xed,0x8c,0x08,0x7f,0x13,0x8e, 0x9e,0xff,0x9f,0x9c,0x8f,0x9a,0xe9,0xfe, 0x9d,0xfc,0xea,0x5b,0x0d,0xf1,0xf7,0xe5,
      0xf2,0xf4,0xf9,0xf5,0xfb,0xfd,0x3b,0x3a, 0x5d,0xe1,0xf3,0xe4,0xe6,0xe7,0xe8,0x8b, 0x2c,0x2e,0x2f,0x20,0x1e,0x1d,0x1f,0x1c },
    { 0xc7,0xcc,0xb1,0xb3,0xaa,0xab,0xac,0xad, 0xae,0xdc,0xce,0xcd,0x08,0x7f,0x13,0xb0, 0xc0,0xc3,0xb2,0xbd,0xb6,0xdd,0xc5,0xc6, 0xd7,0xbe,0xde,0xdf,0x0d,0xc1,0xc4,0xbc,
      0xca,0xb7,0xb8,0xcf,0xc9,0xd8,0xda,0xb9, 0xd1,0xaf,0xbb,0xbf,0xcb,0xba,0xd0,0xd3, 0xc8,0xd9,0xd2,0x20,0x1e,0x1d,0x1f,0x1c },
    { 0xc7,0xcc,0xb1,0xb3,0xaa,0xab,0xac,0xad, 0xae,0xa6,0xce,0xcd,0x08,0x7f,0x13,0xb0, 0xc0,0xc3,0xb2,0xbd,0xb6,0xdd,0xc5,0xc6, 0xd7,0xbe,0xde,0xa2,0x0d,0xc1,0xc4,0xbc,
      0xca,0xb7,0xb8,0xcf,0xc9,0xd8,0xda,0xb9, 0xa3,0xaf,0xbb,0xbf,0xcb,0xba,0xd0,0xd3, 0xa4,0xa1,0xa5,0x20,0x1e,0x1d,0x1f,0x1c } };
}

Jr200Core::Jr200Core(bool american) : HomeCore("JR20"), m_us(american), m_cpu(this), m_frame(W * H, 0xff000000) { m_mods[7] = 0x0a; m_hold = 3; m_cpu.setPlain6800(true); }

bool Jr200Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    const char* const names[3] = { m_us ? "basic.rom" : "rom1.bin", m_us ? "jr200u.bin" : "rom2.bin", "char.rom" };
    int got = 0;
    auto take = [&](const RomFile& r, uint8_t* to, size_t n, int bit) { if (r.data.size() == n) { std::copy(r.data.begin(), r.data.end(), to); got |= bit; } };
    for (auto& r : roms) { if (r.name == names[0]) take(r, m_rom, 0x2000, 1); if (r.name == names[1]) take(r, m_rom + 0x2000, 0x2000, 2); if (r.name == names[2]) take(r, m_font, 0x800, 4); }
    if (got != 7) { error = std::string("Missing ") + names[!(got & 1) ? 0 : !(got & 2) ? 1 : 2] + (m_us && got & 3 ? " (from jr200.zip)" : m_us ? " (from jr200u.zip)" : " (from jr200.zip)"); return false; }
    reset();
    return true;
}

void Jr200Core::reset()
{
    fresh(); m_s = State();
    for (int i = 1; i < 0x100; i += 2) m_s.video[i] = m_s.video[0x400 + i] = 0xff;
    m_io.reset(); m_kbd.reset(); (void)m_kbd.load_font(m_font, 0x800); m_pcm.clear();
    *m_cpu.state() = M6801::State(); m_cpu.reset();
}

// ---- memory ----
uint8_t Jr200Core::extRead(uint16_t a)
{
    if (a < 0x8000) { m_s.wait++; return m_s.ram[a]; }
    if (a >= 0xe000) return m_rom[a - 0xc000];
    if (a >= 0xa000 && a < 0xc000) return m_rom[a - 0xa000];
    if ((a >= 0xc000 && a < 0xc800) || (a >= 0xd000 && a < 0xd800)) return m_s.video[a - 0xc000];
    if (a >= 0xc800 && a < 0xca00) {
        if ((a & 31) == 7 && m_io.cassette_remote()) m_io.set_cassette_input(m_tape[h.deck].empty() || h.head[h.deck].atEnd(m_tape[h.deck]) || tapeLevel(m_s.now, CLOCK));
        return m_io.read(uint8_t(a & 31));
    }
    return 0;
}
void Jr200Core::extWrite(uint16_t a, uint8_t d)
{
    if (a < 0x8000) { m_s.wait++; m_s.ram[a] = d; }
    else if ((a >= 0xc000 && a < 0xc800) || (a >= 0xd000 && a < 0xd800)) m_s.video[a - 0xc000] = d;
    else if (a >= 0xc800 && a < 0xca00) {
        const int r = a & 31;
        m_io.write(uint8_t(r), d);
        if (r == 3) m_kbd.on_control_write(d);
        // eight steps of the tape in one byte, lowest first
        if (r == 13 && m_io.cassette_remote()) {
            if (m_s.shift + 200000 < m_s.now) m_s.shift = m_s.now;       // (it never waits for the chip)
            for (int i = 0; i < 8; i++, m_s.shift += 280) { const int v = d >> i & 1; if (v != m_s.scan) { tapeOut(v, m_s.shift, CLOCK); m_s.scan = uint8_t(v); } }
        }
    }
    else if (a >= 0xca00 && a < 0xcc00) m_s.edge = d & 7;
}

// ---- keys ----
void Jr200Core::keyEvent(int code, bool down)
{
    if (code > 63) return;
    if (code == 63) { if (down) { m_cpu.setNmi(true); m_cpu.setNmi(false); } return; }
    if (down && code == 60) m_s.mode = m_s.mode == 2 ? 0 : 2;                   // GRAPH and KANA stay on till pressed again
    if (down && code == 62) m_s.mode = m_s.mode == 4 ? 0 : 4;
    key(code, down);
}
void Jr200Core::keys()
{
    uint8_t code = 0;
    const uint8_t shift = row(7);
    for (int i = 0; i < 56; i++) if (row(i >> 3) >> (i & 7) & 1) {
        code = KEYS[m_s.mode + (shift & 6 ? 1 : 0)][i];
        if (shift & 8 && code > 0x40 && code < 0x80) code &= 0x1f;
        else if (shift & 1 && (code & 0xdf) > 0x40 && (code & 0xdf) < 0x5b) code ^= 0x20;
    }
    if (m_keys && !code) code = m_in & 1 ? 0x1d : m_in & 2 ? 0x1c : m_in & 4 ? 0x1e : m_in & 8 ? 0x1f : m_in & 0x30 ? 0x20 : 0;
    if (code != m_s.code) { if (m_s.code) m_kbd.set_key_state(m_s.code, false); if (code) m_kbd.set_key_state(code, true); m_s.code = code; m_s.held = 0; }
    else if (code && ++m_s.held > 30 && m_s.held % 4 == 0) m_kbd.set_key_state(code, true);
    m_io.set_key_detection(m_kbd.current_key());
    for (int j = 0; j < 2; j++) { const uint32_t k = m_in >> (j * 8); m_kbd.set_joystick(uint8_t(j), m_keys ? 0xff : uint8_t(~((k >> 2 & 3) | (k & 3) << 2 | (k & 0x30)))); }
}

// ---- time ----
void Jr200Core::frame()
{
    keys();
    for (h.cycles += CLOCK / 59.94; h.cycles > 0;) {
        m_cpu.setIrq1(m_io.irq_asserted());
        m_s.wait = 0;
        auto& c = *m_cpu.state();
        // (one instruction Motorola never wrote down: NBA, A = A and B)
        if (!c.wai && !(m_io.irq_asserted() && !(c.cc & 0x10)) && c.pc.w.l >= 0x100 && extRead(c.pc.w.l) == 0x14) {
            c.d.b.h &= c.d.b.l; c.cc = uint8_t((c.cc & ~0x0e) | (c.d.b.h ? 0 : 4) | (c.d.b.h >> 4 & 8)); c.pc.w.l++; m_s.wait = 2;
        }
        else { m_s.wait = 0; m_s.wait += m_cpu.run(1); }
        const int n = m_s.wait;
        h.cycles -= n; m_s.now += uint64_t(n);
        m_io.tick(uint32_t(n), m_pcm); m_kbd.tick(uint32_t(n), m_io);
    }
    jr200::PcmFrame f;
    while (m_pcm.pop(f)) mix(float(jr200::mix_pcm_mono(f)), 1);
    uint8_t dump; while (m_io.take_cassette_output(dump)) {}
    picture();
}

void Jr200Core::picture()
{
    static const uint32_t C[8] = { 0xff000000, 0xff0000ff, 0xffff0000, 0xffff00ff, 0xff00ff00, 0xff00ffff, 0xffffff00, 0xffffffff };
    std::fill(m_frame.begin(), m_frame.end(), C[m_s.edge]);
    for (int y = 0; y < 192; y++) for (int x = 0; x < 32; x++) {
        const int at = y / 8 * 32 + x; const uint8_t t = m_s.video[0x100 + at], a = m_s.video[0x500 + at];
        uint32_t* o = &m_frame[size_t((y + 16) * W + 16 + x * 8)];
        if (a & 0x80) { const uint8_t v = y & 4 ? a : t; for (int i = 0; i < 8; i++) o[i] = C[(i & 4 ? v >> 3 : v) & 7]; continue; }
        const uint8_t g = m_s.video[(a & 0x40 ? 0 : 0x1000) + t * 8 + (y & 7)];
        for (int i = 0; i < 8; i++) o[i] = C[(g << i & 0x80 ? a : a >> 3) & 7];
    }
}

// BASIC says Ready and waits
bool Jr200Core::ready()
{
    for (int l = 0; l < 24; l++) { const uint8_t* p = &m_s.video[0x100 + l * 32]; if ((p[0] & 0xdf) == 'R' && (p[1] & 0xdf) == 'E' && (p[2] & 0xdf) == 'A' && (p[3] & 0xdf) == 'D' && (p[4] & 0xdf) == 'Y') return true; }
    return false;
}

bool Jr200Core::press(char c, uint8_t* rows)
{
    for (int s = 0; s < 2; s++) for (int i = 0; i < 56; i++) if (c > 4 && KEYS[s][i] == uint8_t(c)) { rows[i >> 3] |= uint8_t(1 << (i & 7)); if (s) rows[7] |= 2; return true; }
    return false;
}

void Jr200Core::start()
{
    const uint8_t machine = m_s.machine;
    h.head[0] = {}; reset(); h.deck = 0; m_s.machine = machine;
    if (!m_quiet && !m_tape[0].empty()) type(machine ? "\x03" "MLOAD\r" : "\x03" "LOAD\r\x01\x03RUN\r", 30);
}

bool Jr200Core::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive < 0 || drive > 2) return false;
    TapeWave& t = m_tape[drive == 1];
    if (path.empty()) { t.clear(); h.head[drive == 1].rewind(); return true; }
    const auto d = TapeWave::file(path);
    if (drive != 1) m_s.machine = 0;
    if (TapeWave::isWav(d)) { if (!t.fromWav(d, error)) return false; }
    else if (d.size() > 40 && d[0] == 2 && d[1] == 0x2a) {
        // VJR-200's recorder plays it once into the tape
        jr200::CassetteDeck k;
        if (k.mount(d.data(), d.size()) != jr200::CassetteError::None) { error = "This .cjr tape can't be read."; return false; }
        if (drive != 1) m_s.machine = k.summary().file_type == 1;
        k.set_remote(true); t.clear();
        const uint32_t S = uint32_t(TapeWave::UNIT * 280.0 / CLOCK); uint32_t n = 0; bool v = false;
        while (k.sample_position() < k.total_samples()) { const bool l = k.read_level(); if (l != v) { t.add(n * S); n = 0; v = l; } n++; k.tick(280); }
        t.add(n * S);
    }
    else { error = "This machine takes tapes (.wav .cjr)."; return false; }
    h.head[drive == 1].rewind();
    if (drive == 0) start();
    return true;
}
