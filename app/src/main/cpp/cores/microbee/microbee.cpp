// PocketPlug - Microbee: see microbee.h
// SPDX-License-Identifier: BSD-3-Clause
#include "microbee.h"

#define ME(c) static_cast<MicrobeeCore*>(c)
namespace {
uint8_t mR(void* c, uint16_t a) { return ME(c)->read(a); }
void mW(void* c, uint16_t a, uint8_t d) { ME(c)->write(a, d); }
uint8_t pR(z80* z, uint8_t p) { return ME(z->userdata)->in(p); }
void pW(z80* z, uint8_t p, uint8_t d) { ME(z->userdata)->out(p, d); }
// row * 8 + bit, without and with SHIFT
const char KEYS[2][65] = { "@abcdefghijklmnopqrstuvwxyz[\\]^\1" "0123456789:;,-./" "\1\1\1\1\r\1\1 " "\1\1\1\1\1\1\1\1",
                           "`ABCDEFGHIJKLMNOPQRSTUVWXYZ{|}~\1" "\1!\"#$%&'()*+<=>?" "\1\1\1\1\1\1\1\1" "\1\1\1\1\1\1\1\1" };
}

MicrobeeCore::MicrobeeCore(Model model) : HomeCore("MBEE"), m_model(model), CLOCK(model == STANDARD ? 2000000 : 3375000), m_frame(W * H, 0xff000000)
{
    m_mods[7] = 0x80; m_hold = 5;
    std::memset(m_net, 0xff, sizeof(m_net)); std::memset(m_pak, 0xff, sizeof(m_pak));
}

bool MicrobeeCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    struct Part { const char* name; uint8_t* to; size_t size; bool must; };
    uint8_t prom[32] {};
    std::vector<Part> parts;
    if (m_model == STANDARD) parts = { { "bas510a.ic25", m_rom, 0x1000, true }, { "bas510b.ic27", m_rom + 0x1000, 0x1000, true }, { "bas510c.ic28", m_rom + 0x2000, 0x1000, true },
        { "bas510d.ic30", m_rom + 0x3000, 0x1000, true }, { "charrom.ic13", m_font, 0x800, true } };
    else if (m_model == IC) parts = { { "bas522e.ic5", m_rom, 0x2000, true }, { "bas522e.ic10", m_rom + 0x2000, 0x2000, true }, { "charrom.bin", m_font, 0x1000, true }, { "82s123.ic7", prom, 0x20, true },
        { "telcom10.mbn", m_net, 0x1000, false }, { "wbee12.mbp", m_pak, 0x2000, false }, { "help1.mbp", m_pak + 0x2000, 0x2000, false } };
    else parts = { { "bas529b.rom", m_rom + 0x4000, 0x2000, true }, { "bas529a.rom", m_rom, 0x4000, true }, { "charrom.bin", m_font, 0x1000, true }, { "telco321.rom", m_net, 0x2000, false },
        { "wbee13r3.mbp", m_pak, 0x2000, false }, { "help2.mbp", m_pak + 0x2000, 0x2000, false }, { "busy-p.mbp", m_pak + 0x4000, 0x4000, false }, { "graphics.mbp", m_pak + 0x6000, 0x4000, false },
        { "vtex235.mbp", m_pak + 0x8000, 0x2000, false }, { "ppcshell.mbp", m_pak + 0xa000, 0x2000, false } };
    for (auto& p : parts) {
        const RomFile* f = nullptr; for (auto& r : roms) if (r.name == p.name && r.data.size() == p.size) f = &r;
        if (!f) { if (!p.must) continue; error = std::string("Missing ") + p.name + (m_model == STANDARD ? " (from mbee.zip)" : m_model == IC ? " (from mbeeic.zip)" : " (from mbeeppc.zip)"); return false; }
        const auto& d = f->data;
        if (p.size == 0x4000 && p.to != m_rom) { std::copy_n(d.begin(), 0x2000, p.to); std::copy_n(d.begin() + 0x2000, 0x2000, p.to + 0x10000); }     // the second half is a bank further on
        else std::copy(d.begin(), d.end(), p.to);
    }
    if (m_model == STANDARD) std::copy_n(m_font, 0x800, m_font + 0x800);
    // colours: 0-63 behind, 64-95 in front (by way of a PROM), 96-99 a monitor of one colour; the Premium has 16
    static const uint8_t B[4] = { 0, 0x54, 0xa0, 0xff }, F[4] = { 0, 0xa0, 0xff, 0xff };
    auto rgb = [](int r, int g, int b) { return 0xff000000u | uint32_t(r << 16 | g << 8 | b); };
    for (int i = 0; i < 64; i++) { const int k = (i >> 5 & 1) << 5 | (i >> 3 & 1) << 4 | (i >> 1 & 1) << 3 | (i >> 4 & 1) << 2 | (i >> 2 & 1) << 1 | (i & 1); m_pens[k] = rgb(B[i & 3], B[i >> 2 & 3], B[i >> 4]); }
    for (int i = 0; i < 32; i++) { const int k = prom[i]; m_pens[64 + i] = rgb(F[(k >> 2 & 1) | (k >> 5 & 1) << 1], F[(k >> 1 & 1) | (k >> 4 & 1) << 1], F[(k & 1) | (k >> 3 & 1) << 1]); }
    if (m_model == PREMIUM) for (int i = 0; i < 16; i++) { const int v = i < 8 ? 0xc0 : 0xff; m_pens[i] = i == 8 ? rgb(96, 96, 96) : rgb(i & 1 ? v : 0, i & 2 ? v : 0, i & 4 ? v : 0); }
    m_pens[96] = 0xff000000; m_pens[97] = 0xff00ff00; m_pens[98] = 0xfff7aa00; m_pens[99] = 0xffffffff;
    reset();
    return true;
}

void MicrobeeCore::loaded() { m_cpu.userdata = this; m_cpu.read_byte = mR; m_cpu.write_byte = mW; m_cpu.port_in = pR; m_cpu.port_out = pW; }
void MicrobeeCore::reset()
{
    fresh(); m_s = State(); m_s.pioDir = 0xff; std::copy_n(m_font, 0x800, m_s.pcg);
    z80_init(&m_cpu); loaded(); m_cpu.pc = 0x8000;
}

// ---- memory ----
uint8_t MicrobeeCore::read(uint16_t a) const
{
    if (a < 0x8000) return m_s.ram[a];
    if (a < 0xc000) { if (m_model != PREMIUM) return m_rom[a - 0x8000]; return a < 0xa000 ? m_rom[a - 0x8000 + (m_s.p1c & 0x20 ? 0x2000 : 0)] : m_rom[a - 0xa000 + 0x4000]; }
    if (a < 0xe000) return m_pak[(m_s.p0a & 15) << 13 | (a & 0x1fff)];
    if (a < 0xf000) return m_net[(m_model == PREMIUM ? m_s.p09 << 12 : 0) | (a & 0xfff)];
    const int o = a & 0x7ff;
    if (a < 0xf800) return (m_s.p1c & 0x9f) == 0x90 ? m_s.attr[o] : m_s.p0b ? m_s.pcg[o] : m_s.video[o];
    if (m_s.p08 & 0x40 && m_model != STANDARD) return m_s.colour[o];
    return m_s.pcg[((m_s.p1c & 15) + 1) << 11 | o];
}
void MicrobeeCore::write(uint16_t a, uint8_t d)
{
    if (a < 0x8000) { m_s.ram[a] = d; return; }
    if (a < 0xf000) return;
    const int o = a & 0x7ff;
    if (a < 0xf800) { if (!(m_s.p1c & 0x10)) m_s.video[o] = d; else if (m_s.p1c & 0x80) m_s.attr[o] = d; }
    else if (m_s.p08 & 0x40 && !m_s.p0b && m_model != STANDARD) m_s.colour[o] = d;
    else m_s.pcg[((m_s.p1c & 15) + 1) << 11 | o] = d;
}

uint8_t MicrobeeCore::portB() const { return uint8_t(8 | (m_s.drawing ? 0 : 0x80) | h.head[h.deck].level(m_tape[h.deck])); }

uint8_t MicrobeeCore::in(uint8_t p)
{
    const uint8_t high = m_cpu.port_hi;
    if (m_model == PREMIUM && p == 0x1c) return m_s.p1c;
    if (p < 0x20) p &= 15;
    switch (p) {
    case 2: {
        uint8_t v = portB(); if (!tapeLevel(m_cpu.cyc, CLOCK, 20)) v &= 0xfe; else v |= 1;
        return uint8_t((v & m_s.pioDir) | (m_s.pioOut & ~m_s.pioDir));
    }
    case 8: return m_model == STANDARD ? 0xff : m_s.p08;
    case 10: if (m_model == STANDARD) return 0xff; m_s.p09 = high & 1; return m_s.p09;
    case 12: return uint8_t((m_s.drawing ? 0 : 0x20) | m_s.pen << 6 | 0x80);
    case 13:
        switch (m_s.index) {
        case 12: case 13: case 14: case 15: return m_s.reg[m_s.index];
        case 16: m_s.pen = 0; return uint8_t(m_s.penAt >> 8);
        case 17: m_s.pen = 0; return uint8_t(m_s.penAt);
        case 31: step(); return 0;
        }
        return 0;
    }
    return 0xff;
}
void MicrobeeCore::out(uint8_t p, uint8_t d)
{
    if (m_model == PREMIUM && p == 0x1c) { m_s.p1c = d & 0x80 ? d : d & 0x30; return; }
    if (p < 0x20) p &= 15;
    switch (p) {
    case 2:
        if ((d ^ m_s.pioOut) & 2) tapeOut(!(d & 2), m_cpu.cyc, CLOCK);
        m_s.pioOut = d; break;
    case 3:
        if (m_s.pioNext == 1) { m_s.pioDir = d; m_s.pioNext = 0; }
        else if (m_s.pioNext == 2) { m_s.pioMask = d; m_s.pioNext = 0; }
        else if ((d & 15) == 15) m_s.pioNext = (d >> 6) == 3 ? 1 : 0;
        else if ((d & 15) == 7) { m_s.pioCtl = d; m_s.pioInt = 0; if (d & 0x10) m_s.pioNext = 2; }
        else if ((d & 15) == 3) m_s.pioCtl = uint8_t((m_s.pioCtl & 0x7f) | (d & 0x80));
        else if (!(d & 1)) m_s.pioVector = d;
        break;
    case 8: if (m_model != STANDARD) m_s.p08 = d & 0x4e; break;
    case 10: if (m_model != STANDARD) m_s.p0a = d & 15; break;
    case 11: m_s.p0b = d & 1; break;
    case 12: m_s.index = d & 31; break;
    case 13:
        if (m_s.index == 12 && (d & 0x3f) != m_s.reg[12]) std::copy_n(m_font + ((d & 0x30) == 0x20 ? 0x800 : 0), 0x800, m_s.pcg);      // the small letters
        m_s.reg[m_s.index] = m_s.index == 12 ? d & 0x3f : d;
        if (m_s.index == 18) m_s.update = uint16_t((m_s.update & 0xff) | (d & 0x3f) << 8);
        if (m_s.index == 19) m_s.update = uint16_t((m_s.update & 0xff00) | d);
        if ((m_s.index == 18 || m_s.index == 19) && (m_s.reg[8] & 0xc8) == 0xc8) look(m_s.update);
        if (m_s.index == 31) step();
        break;
    }
}

// register 31: on to the next address, looked at between the letters or (here at once) after the line
void MicrobeeCore::step()
{
    if (!(m_s.reg[8] & 8)) return;
    if (m_s.reg[8] & 0x80) { m_s.update = (m_s.update + 1) & 0x3fff; if (m_s.reg[8] & 0x40) look(m_s.update); }
    else { if (m_s.reg[8] & 0x40) look(m_s.update); m_s.update = (m_s.update + 1) & 0x3fff; }
}

// the keyboard hangs on the 6545's address lines and its light pen
void MicrobeeCore::look(int a)
{
    const int port = a >> 7 & 7, bit = a >> 4 & 7;
    bool down = row(port) >> bit & 1;
    // arrows are CTRL and a letter; the joystick is the arrows and the space bar
    const uint8_t arrows = uint8_t((row(7) & 0x4d) | (m_in >> 2 & 1) | (m_in >> 3 & 1) << 2 | (m_in & 1) << 3 | (m_in >> 1 & 1) << 6);
    if (arrows) {
        if (port == 7 && bit == 1) down = true;
        if ((arrows & 1 && port == 0 && bit == 5) || (arrows & 4 && port == 3 && bit == 0) || (arrows & 8 && port == 2 && bit == 3) || (arrows & 0x40 && port == 0 && bit == 4)) down = true;
    }
    if (m_in & 0x30 && port == 6 && bit == 7) down = true;
    if (port == 7 && bit != 1 && bit != 7) down = false;
    if (down && !m_s.pen) { m_s.pen = 1; m_s.penAt = uint16_t(a); }
}

// ---- time ----
void MicrobeeCore::drawRow(int r)
{
    const int cols = std::min<int>(m_s.reg[1], 80), lines = (m_s.reg[9] & 31) + 1, left = (W - cols * 8) / 2, top = std::max(0, (H - m_s.reg[6] * lines) / 2);
    const int start = (m_s.reg[12] << 8 | m_s.reg[13]) + r * m_s.reg[1], cursor = m_s.reg[14] << 8 | m_s.reg[15];
    const int mode = m_s.reg[10] >> 5 & 3; const bool on = mode == 0 || (mode == 2 && m_s.blink & 8) || (mode == 3 && m_s.blink & 16);
    const int mono = m_colour ? m_colour : m_model == STANDARD ? 2 : 0;
    for (int l = 0; l < lines && top + r * lines + l < H; l++) {
        uint32_t* o = &m_frame[size_t((top + r * lines + l) * W + left)];
        for (int x = 0; x < cols; x++) {
            const int at = (start + x) & 0x7ff; int c = m_s.video[at]; uint8_t inv = 0;
            if (m_s.p1c & 0x80) { const uint8_t a = m_s.attr[at]; if (c & 0x80) c += (a & 15) << 7; if (a & 0x40) inv = 0xff; if (a & 0x80 && m_s.blink & 16) c = 0x20; }
            if (on && start + x == cursor && l >= (m_s.reg[10] & 31) && l <= (m_s.reg[11] & 31)) inv ^= 0xff;
            const uint8_t g = m_s.pcg[c << 4 | (l & 15)] ^ inv, k = m_s.colour[at];
            uint32_t f, b;
            if (mono) { f = m_pens[96 + mono]; b = m_pens[96]; }
            else if (m_model == PREMIUM) { f = m_pens[k & 15]; b = m_pens[k >> 4]; }
            else { f = m_pens[(k & 31) | 64]; b = m_pens[(k & 0xe0) >> 2 | (m_s.p08 >> 1 & 7)]; }
            for (int i = 0; i < 8; i++) *o++ = g << i & 0x80 ? f : b;
        }
    }
}

void MicrobeeCore::frame()
{
    if (m_s.want && ready() && !--m_s.want) picture();
    m_s.blink++;
    std::fill(m_frame.begin(), m_frame.end(), 0xff000000);
    const int lines = (m_s.reg[9] & 31) + 1, rows = m_s.reg[6], all = std::max((m_s.reg[4] + 1) * lines + m_s.reg[5], rows * lines + 20);
    const int steps = rows + 1; const double per = CLOCK / 50 / all;
    for (int r = 0; r < steps; r++) {
        m_s.drawing = r < rows;
        if (r < rows && lines * rows < 500) drawRow(r);
        // (the loudspeaker and a clock that counts pictures hang on the same chip)
        const uint8_t v = portB(); if (m_s.pioCtl & 0x80 && !(m_s.pioMask & 0x80) && (v ^ m_s.pioWas) & 0x80 && (v >> 7) == (m_s.pioCtl >> 5 & 1)) m_s.pioInt = 1;
        m_s.pioWas = v;
        // the keys are looked at on every line
        const int start = (m_s.reg[12] << 8 | m_s.reg[13]) + r * m_s.reg[1];
        for (int l = 0; l < (r < rows ? lines : 1); l++) {
            if (r < rows && !m_s.p0b) for (int x = 0; x < m_s.reg[1]; x++) if (!((start + x) & 15)) look(start + x);
            for (h.cycles += per * (r < rows ? 1 : all - rows * lines); h.cycles > 0;) {
                const uint64_t t = m_cpu.cyc;
                if (m_s.pioInt) z80_gen_int(&m_cpu, m_s.pioVector); else m_cpu.int_pending = 0;
                z80_step(&m_cpu);
                if (m_s.pioInt && !m_cpu.int_pending) m_s.pioInt = 0;
                const int n = int(m_cpu.cyc - t); h.cycles -= n;
                const float s = m_s.pioOut & 0x40 ? 6000 : -6000;
                for (int i = 0; i < n; i++) mix(s, CLOCK / 44100);
            }
        }
    }
}

// BASIC waits behind a >
bool MicrobeeCore::ready()
{
    for (int l = m_s.reg[6] - 1; l > 0; l--) {
        const uint8_t* p = &m_s.video[((m_s.reg[12] << 8 | m_s.reg[13]) + l * m_s.reg[1]) & 0x7ff];
        if (p[0] == '>' && p[1] == ' ' && p[2] == ' ') return true;
        if (p[0] != ' ' && p[0]) return false;
    }
    return false;
}

bool MicrobeeCore::press(char c, uint8_t* rows)
{
    for (int s = 0; s < 2; s++) for (int i = 0; i < 64; i++) if (c > 3 && KEYS[s][i] == c) { rows[i >> 3] |= uint8_t(1 << (i & 7)); if (s) rows[7] |= 0x80; return true; }
    return false;
}

void MicrobeeCore::picture()
{
    const auto& d = m_picture; size_t p = 0, at = m_kind == 1 ? 0x8c0 : m_kind == 2 ? 0x100 : 0x900, n = d.size(); int run = m_kind == 1 ? 0x801e : int(at);
    if (m_kind == 4) {
        while (p < d.size() && d[p] != 0x1a) p++;
        if (p + 7 > d.size()) return;
        run = d[p + 1] | d[p + 2] << 8; at = size_t(d[p + 3] | d[p + 4] << 8); n = size_t(d[p + 5] | d[p + 6] << 8) - at + 1; p += 7;
    }
    for (size_t i = 0; i < n && p < d.size(); i++) write(uint16_t(at + i), d[p++]);
    // the warm start too: some programs look
    if ((m_kind == 1 && m_model != PREMIUM) || m_kind == 4) { m_s.ram[0xa2] = uint8_t(run); m_s.ram[0xa3] = uint8_t(run >> 8); }
    if (m_kind == 4) { m_s.ram[0xa6] = uint8_t(run); m_s.ram[0xa7] = uint8_t(run >> 8); }
    if (m_kind == 4 && run == 0xffff) return;
    if (m_kind == 1 && m_model == PREMIUM) { type("run\r", 10); return; }
    m_cpu.pc = uint16_t(run); m_cpu.halted = 0;
}

void MicrobeeCore::start()
{
    h.head[0] = {}; reset(); h.deck = 0;
    if (!m_picture.empty()) { m_s.want = 40; if (m_model == PREMIUM) type("\x02\x1e" "b", 30); return; }
    const std::string menu = m_model == PREMIUM ? "\x02\x1e" "b" : "";            // (B on its menu)
    if (!m_quiet && !m_tape[0].empty()) type(menu + (m_machine ? "\x03" "loadm\r\x01\x03" "exec\r" : "\x03" "load\r\x01\x03run\r"), 50);
}

bool MicrobeeCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive < 0 || drive > 2) return false;
    TapeWave& t = m_tape[drive == 1];
    if (path.empty()) { t.clear(); h.head[drive == 1].rewind(); return true; }
    const auto d = TapeWave::file(path);
    std::string end = path.size() > 4 ? path.substr(path.size() - 4) : ""; for (char& c : end) c = char(std::tolower(c));
    if (drive != 1) { m_picture.clear(); m_machine = false; }
    const int kind = end == ".mwb" ? 1 : end == ".com" ? 2 : end == ".bee" ? 3 : end == ".bin" ? 4 : 0;
    if (TapeWave::isWav(d)) { if (!t.fromWav(d, error)) return false; }
    else if (drive != 1 && kind && d.size() > 16 && d.size() < 0x8000) { m_tape[0].clear(); m_picture = d; m_kind = kind; }
    else if (d.size() > 40 && (!std::memcmp(d.data(), "TAP_DGOS_BEE", 12) || !std::memcmp(d.data(), "MBEE", 4))) {
        // bytes: a header at 300 baud, the rest at the speed it says; 2400 Hz is 1, 1200 Hz is 0
        t.clear(); t.add(1000);
        auto put = [&](uint8_t v, bool fast) {
            const int w = v << 1 | 0x600; const uint32_t S = TapeWave::UNIT / 4800;
            for (int i = 0; i < 11; i++) for (int k = 0; k < (fast ? 1 : 4); k++) { if (w >> i & 1) for (int j = 0; j < 4; j++) t.add(S); else { t.add(S * 2); t.add(S * 2); } }
        };
        size_t p = 0; while (p < d.size() && d[p]) p++;
        bool first = true;
        while (p < d.size()) {
            while (p < d.size() && !d[p]) put(d[p++], false);
            if (p + 18 > d.size() || d[p] != 1) break;
            size_t n = size_t(d[p + 8] | d[p + 9] << 8); n += size_t(d[p + 9]) + 1; const bool fast = d[p + 14] != 0;
            if (first && drive != 1) m_machine = d[p + 7] == 'M';
            first = false;
            for (int i = 0; i < 18; i++) put(d[p++], false);
            for (size_t i = 0; i < n && p < d.size(); i++) put(d[p++], fast);
        }
        t.silence(TapeWave::UNIT);
    }
    else { error = "This machine takes tapes (.wav .tap) and memory pictures (.mwb .com .bee .bin)."; return false; }
    h.head[drive == 1].rewind();
    if (drive == 0) start();
    return true;
}
