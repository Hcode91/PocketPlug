// PocketPlug - Nascom 1 and 2: see nascom.h
// SPDX-License-Identifier: BSD-3-Clause
#include "nascom.h"

#define ME(c) static_cast<NascomCore*>(c)
namespace {
uint8_t mR(void* c, uint16_t a) { return ME(c)->read(a); }
void mW(void* c, uint16_t a, uint8_t d) { ME(c)->write(a, d); }
uint8_t pR(z80* z, uint8_t p) { return ME(z->userdata)->in(p); }
void pW(z80* z, uint8_t p, uint8_t d) { ME(z->userdata)->out(p, d); }
// row * 8 + bit, without and with SHIFT
const char KEYS[2][65] = { "\x08\r-\1\1\1\1\1" "HB5FXT\1\1" "JN6DZY\1\1" "KM7ESU\1\1" "L,8WAI\1\1" ";.93QO\1\1" ":/021P[\1" "GV4C R]\1",
                           "\1\1=\1\1@\1\1" "hb%fxt\1\1" "jn&dzy\1\1" "km'esu\1\1" "l<(wai\1\1" "+>)#qo\1\1" "*?^\"!p\\\1" "gv$c\1r_\1" };
}

NascomCore::NascomCore(int model) : HomeCore("NASC"), m_model(model), CLOCK(model == 1 ? 2000000 : 4000000), m_frame(W * H, 0xff000000)
{
    m_mods[0] = 0x10; m_hold = 4; m_fdc.wd1770 = false; m_fdc.perByte = 128;
}

bool NascomCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        auto take = [&](const char* name, size_t n, uint8_t* to, int bit) { if (r.name == name && r.data.size() == n) { std::copy(r.data.begin(), r.data.end(), to); got |= bit; } };
        if (m_model == 1) { take("nasbugt4.rom", 0x800, m_rom, 1); take("nascom1.ic16", 0x800, m_font, 2); take("nascom1.ic66", 0x800, m_font, 2); }
        else { take("nassys3.ic34", 0x800, m_rom, 1); take("nascom1.ic66", 0x800, m_font, 2); take("nascom1.ic16", 0x800, m_font, 2); take("nasgra.ic54", 0x800, m_font + 0x800, 4); take("basic.ic43", 0x2000, m_basic, 8); }
        if (r.data.size() == 0x1000) { if (r.name == "nasdos.rom") m_dos = r.data; if (r.name == "zeap.rom" || r.name == "zeap21.rom") m_zeap = r.data; if (r.name == "odebdis.rom") m_dis = r.data; }
    }
    const char* miss = m_model == 1 ? (!(got & 1) ? "nasbugt4.rom (from nascom1.zip)" : !(got & 2) ? "nascom1.ic16 (from nascom1.zip)" : nullptr)
        : !(got & 1) ? "nassys3.ic34 (from nascom2.zip)" : !(got & 2) ? "nascom1.ic66 (from nascom2.zip)" : !(got & 4) ? "nasgra.ic54 (from nascom2.zip)" : !(got & 8) ? "basic.ic43 (from nascom2.zip)" : nullptr;
    if (miss) { error = std::string("Missing ") + miss; return false; }
    reset();
    return true;
}

void NascomCore::loaded() { m_cpu.userdata = this; m_cpu.read_byte = mR; m_cpu.write_byte = mW; m_cpu.port_in = pR; m_cpu.port_out = pW; drive(); }
void NascomCore::reset() { fresh(); m_s = State(); m_s.line = 1; std::fill_n(&m_s.ram[0x800], 0x400, 0x20); m_fdc.reset(); z80_init(&m_cpu); loaded(); }
void NascomCore::drive() { m_fdc.drive = m_s.select & 2 ? 1 : 0; m_fdc.disk = m_s.select & 15 ? &m_disk[m_fdc.drive] : nullptr; m_fdc.side = m_s.select >> 4 & 1; }

void NascomCore::setOption(int id, int value)
{
    if (id == 10) m_colour = value;
    else if (id == 11) m_wantZeap = value != 0;
    else if (id == 12) m_view = value;
    else HomeCore::setOption(id, value);
}

// ---- memory ----
uint8_t NascomCore::read(uint16_t a) const
{
    if (a < 0x800) return m_rom[a];
    if (m_model == 2) {
        if (a >= 0xe000) return m_basic[a - 0xe000];
        const auto& d = m_wantZeap && !m_zeap.empty() ? m_zeap : m_dos;
        if (a >= 0xd000 && !d.empty()) return d[a - 0xd000];
        if (a >= 0xc000 && a < 0xd000 && !m_dis.empty()) return m_dis[a - 0xc000];
    }
    if (m_s.avc & 7 && a >> 14 == 2) return m_s.plane[m_s.avc & 1 ? 0 : m_s.avc & 2 ? 1 : 2][a & 0x3fff];
    return a < 0xd000 ? m_s.ram[a] : 0xff;
}
void NascomCore::write(uint16_t a, uint8_t d)
{
    if (m_s.avc & 7 && a >> 14 == 2) { for (int i = 0; i < 3; i++) if (m_s.avc >> i & 1) m_s.plane[i][a & 0x3fff] = d; if (d) m_s.drawn = 1; }
    else if (a >= 0x800 && a < 0xd000) m_s.ram[a] = d;
}

uint8_t NascomCore::keys(int r) const
{
    uint8_t v = row(r);
    if (r == 2 && m_in & 1) v |= 0x40;
    if (r == 4 && m_in & 2) v |= 0x40;
    if (r == 1 && m_in & 4) v |= 0x40;
    if (r == 3 && m_in & 8) v |= 0x40;
    if (r == 7 && m_in & 0x10) v |= 0x10;
    if (r == 0 && m_in & 0x20) v |= 2;
    return uint8_t(~v);
}
uint8_t NascomCore::in(uint8_t p)
{
    if (m_model == 1) p &= 15;
    switch (p) {
    case 0: return uint8_t(keys(m_s.column) | 0x80);
    case 1: m_s.rxReady = 0; return m_s.rx;
    case 2: return uint8_t(0x31 | (m_s.txFull ? 0 : 0x40) | (m_s.rxReady ? 0x80 : 0));
    case 0xb1: return m_s.crtReg >= 14 && m_s.crtReg < 18 ? m_s.crt[m_s.crtReg] : 0;
    case 0xe0: case 0xe1: case 0xe2: case 0xe3: return m_fdc.read(p);
    case 0xe4: return uint8_t((m_s.select & 0x5f) | 0x80);           // (two drives with two sides)
    case 0xe5: return uint8_t(m_fdc.s.intrq | (m_fdc.disk && !m_fdc.disk->empty() ? 0 : 2) | m_fdc.s.drq << 7);
    }
    return 0xff;
}
void NascomCore::out(uint8_t p, uint8_t d)
{
    if (m_model == 1) p &= 15;
    switch (p) {
    case 0:
        if (m_s.port0 & ~d & 1) m_s.column = (m_s.column + 1) & 7;
        if (m_s.port0 & ~d & 2) m_s.column = 0;
        m_s.port0 = d; break;
    case 1: m_s.tx = d; m_s.txFull = 1; break;
    case 0xb0: m_s.crtReg = d & 31; break;
    case 0xb1: if (m_s.crtReg < 18) m_s.crt[m_s.crtReg] = d; break;
    case 0xb2: if (m_model == 2) m_s.avc = d; break;
    case 0xe0: case 0xe1: case 0xe2: case 0xe3: m_fdc.write(p, d); break;
    case 0xe4: m_s.select = d; drive(); break;
    }
}

// ---- the tape. Nascom 1: 244 baud, a tone of 1953 Hz for 1 and none for 0. Nascom 2: 1200 baud, 2400 Hz for 1 and 1200 Hz for 0 ----
void NascomCore::uart(int n)
{
    const int BIT = m_model == 1 ? int(CLOCK / 244.140625) : int(CLOCK / 1200);
    if (m_s.port0 & 0x10) {
        const int e = tapeLevel(m_cpu.cyc, CLOCK); const uint64_t gap = m_cpu.cyc - m_s.since; uint8_t line = m_s.line;
        if (e != m_s.ear) { m_s.ear = uint8_t(e); line = m_model == 1 || gap < uint64_t(CLOCK / 1200 * 3 / 8) || gap > uint64_t(CLOCK / 1000); m_s.since = m_cpu.cyc; }
        else if (m_model == 1 && gap > uint64_t(CLOCK / 2500)) line = h.head[h.deck].atEnd(m_tape[h.deck]) ? 1 : 0;
        if (line != m_s.line) { m_s.line = line; if (!m_s.rxBit && !line) { m_s.rxBit = 1; m_s.rxLeft = m_model == 1 ? BIT * 3 / 2 - int(CLOCK / 2500) : BIT * 11 / 8; m_s.rxByte = 0; } }
        if (m_s.rxBit && (m_s.rxLeft -= n) <= 0) {
            m_s.rxLeft += BIT;
            if (m_s.rxBit <= 8) { if (m_s.line) m_s.rxByte |= uint8_t(1 << (m_s.rxBit - 1)); m_s.rxBit++; }
            else { if (m_s.line) { m_s.rx = m_s.rxByte; m_s.rxReady = 1; } m_s.rxBit = 0; }
        }
    }
    // in halves of the fastest wave
    const int STEP = m_model == 1 ? BIT / 16 : BIT / 4;
    if ((m_s.txLeft -= n) > 0) return;
    m_s.txLeft += STEP;
    if (m_s.half-- == 0) {
        m_s.half = uint8_t(BIT / STEP - 1);
        if (!m_s.txBits && m_s.txFull) { m_s.txNow = m_s.tx; m_s.txFull = 0; m_s.txBits = 11; }
        m_s.bit = !m_s.txBits ? 1 : m_s.txBits == 11 ? 0 : m_s.txBits > 2 ? m_s.txNow >> (10 - m_s.txBits) & 1 : 1;
        if (m_s.txBits) m_s.txBits--;
    }
    if (!(m_s.port0 & 0x10)) return;
    const int level = m_model == 1 ? (m_s.bit ? !m_s.out : m_s.out) : m_s.bit || m_s.half & 1 ? !m_s.out : m_s.out;
    if (level != m_s.out) { m_s.out = uint8_t(level); tapeOut(level, m_cpu.cyc, CLOCK); }
}

// ---- time ----
void NascomCore::frame()
{
    if (m_s.want && !--m_s.want) listing();
    for (h.cycles += CLOCK / 50; h.cycles > 0;) {
        const uint64_t t = m_cpu.cyc;
        z80_step(&m_cpu);
        const int n = int(m_cpu.cyc - t); h.cycles -= n;
        uart(n); if (m_model == 2) m_fdc.tick(n);
        // (no loudspeaker: the tape is all there is to hear)
        const float v = m_s.port0 & 0x10 ? (m_s.ear ? 800.f : -800.f) : 0.f;
        for (int i = 0; i < n; i++) mix(v, CLOCK / 44100);
    }
    static const uint32_t C[3] = { 0xffe8ecf0, 0xff40f060, 0xffffb020 };
    const uint32_t on = C[m_colour >= 0 && m_colour < 3 ? m_colour : 0], off = 0xff0c0c0e;
    std::fill(m_frame.begin(), m_frame.end(), off);
    if (m_s.drawn && m_view != 1) { picture(); if (m_view == 0) return; }
    const int lines = m_model == 1 ? 16 : 14, top = (H - 16 * lines) / 2;
    for (int y = 0; y < 16 * lines; y++) {
        // the sixteenth line of the memory is the top one, and doesn't move
        const uint8_t* v = &m_s.ram[0x80a + ((y / lines + 15) & 15) * 64]; uint32_t* o = &m_frame[size_t((y + top) * W + 8)];
        for (int x = 0; x < 48; x++) { const uint8_t g = m_font[(m_model == 1 ? v[x] & 0x7f : v[x]) << 4 | y % lines]; for (int i = 0; i < 8; i++) { if (g << i & 0x80) *o = on; o++; } }
    }
}

// the Advanced Video Controller: three planes, or two beside each other at twice the sharpness
void NascomCore::picture()
{
    const int lines = (m_s.crt[9] & 31) + 1, rows = m_s.crt[6] & 127, bytes = std::min(48, m_s.crt[1] * 6 / 16), top = std::max(0, (H - 256) / 2);
    for (int r = 0, y = 0; r < rows; r++) for (int l = 0; l < lines && y < 256; l++, y++) {
        const int base = (((m_s.crt[12] << 8 | m_s.crt[13]) + r * m_s.crt[1]) << 1 | l << 6) + 2;
        uint32_t* o = &m_frame[size_t((y + top) * W + 8)];
        for (int x = 0; x < bytes; x++) {
            const int a = (base + x) & 0x3fff; const uint8_t p0 = m_s.plane[0][a], p1 = m_s.plane[1][a], p2 = m_s.plane[2][a];
            for (int i = 0; i < 8; i++) {
                uint32_t c = 0xff000000 | (p2 << i & 0x80 ? 0xff : 0);
                if (m_s.avc & 8) { const int g = (i < 4 ? p1 : p0) >> (6 - (i & 3) * 2) & 3; c |= uint32_t(g == 3 ? 0xff : g ? 0x90 : 0) << 8; }
                else c |= (p0 << i & 0x80 ? 0xff0000 : 0) | (p1 << i & 0x80 ? 0xff00 : 0);
                *o++ = c;
            }
        }
    }
}

// BASIC says Ok; the monitor has written its name
bool NascomCore::ready()
{
    for (int l = 0; l < 15; l++) { const uint8_t* v = &m_s.ram[0x80a + l * 64]; if (v[0] == 'O' && v[1] == 'k') return true; }
    return false;
}

bool NascomCore::press(char c, uint8_t* rows)
{
    for (int s = 0; s < 2; s++) for (int i = 0; i < 64; i++) if (c > 4 && KEYS[s][i] == c) { rows[i >> 3] |= uint8_t(1 << (i & 7)); if (s) rows[0] |= 0x10; return true; }
    return false;
}

// "0C80 01 02 03 04 05 06 07 08 .." a line
void NascomCore::listing()
{
    int first = -1, last = 0, at = 0; const auto& d = m_listing;
    for (size_t p = 0; p < d.size();) {
        size_t e = p; while (e < d.size() && d[e] != '\n' && d[e] != '\r' && d[e] != 0x1f) e++;
        int n = 0, v = 0, w = 0;
        auto put = [&] { if (!w) return; if (!n) { if (w == 4) { at = v; if (first < 0) first = v; } else n = 99; } else if (n < 9 && w <= 2) { write(uint16_t(at), uint8_t(v)); last = std::max(last, at++); } n++; v = w = 0; };
        for (; p < e; p++) { const int c = d[p], x = c >= '0' && c <= '9' ? c - '0' : (c | 32) >= 'a' && (c | 32) <= 'f' ? (c | 32) - 'a' + 10 : -1; if (x < 0) put(); else { v = v << 4 | x; w++; } }
        put(); p = e + 1;
    }
    if (first < 0 || m_quiet) return;
    // BASIC programs bring its workspace; anything else begins where it's loaded
    char t[32]; std::snprintf(t, sizeof(t), "E%04X\r", unsigned(first & 0xffff));
    type(m_model == 2 && first >= 0x1000 && first <= 0x10f9 && last > 0x10f9 ? "Z\r\x03RUN\r" : t, 10);
}

void NascomCore::start()
{
    h.head[0] = {}; reset(); h.deck = 0;
    if (!m_listing.empty()) { m_s.want = 50; return; }
    if (m_quiet) return;
    if (!m_disk[0].empty()) type("\x02\x0a" "ED000\r\x02\x14]D\r", 30);      // the directory; a game disk starts itself there
    else if (!m_tape[0].empty()) type(m_model == 2 ? "\x02\x0a" "J\r\x02\x0a\r\x03" "CLOAD\r\x01RUN\r" : "\x02\x0a" "L\r", 30);
}

bool NascomCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive < 0 || drive == 3 || drive > 5) return false;
    if (drive > 3 && m_model == 2 && path.empty()) { auto& k = m_disk[drive - 4]; k = Wd1770Sectors::Disk(); k.data.assign(327680, 0xe5); k.sides = 1; k.sectors = 16; k.size = 256; k.first = 1; k.tracks = 80; return true; }
    if (path.empty()) { mediaEject(drive); return true; }
    const auto d = TapeWave::file(path);
    if (m_model == 2 && drive != 1 && (d.size() == 327680 || d.size() == 655360 || d.size() == 394240 || d.size() == 788480)) {
        if (d.size() == 394240 || d.size() == 788480) { error = "This is a CP/M disk. It needs the CP/M start ROM (cpmbt21.ic34 from nascom2c.zip), which isn't supported yet."; return false; }
        if (m_dos.empty()) { error = "Disks need NAS-DOS: nasdos.rom (from nascom_socket.zip)."; return false; }
        auto& k = m_disk[drive == 5]; k = Wd1770Sectors::Disk();
        k.data = d; k.sides = d.size() > 400000 ? 2 : 1; k.sectors = 16; k.size = 256; k.first = 1; k.tracks = 80;
        if (drive == 0) { m_tape[0].clear(); m_listing.clear(); start(); }
        return true;
    }
    if (drive > 3) { error = "The drives take disks (.dsk)."; return false; }
    TapeWave& t = m_tape[drive == 1];
    if (TapeWave::isWav(d)) { if (!t.fromWav(d, error)) return false; if (drive != 1) m_listing.clear(); }
    else if (drive != 1 && d.size() > 10 && std::all_of(d.begin(), d.begin() + 4, [](uint8_t c) { return std::isxdigit(c); }) && d[4] == ' ') { m_tape[0].clear(); m_listing = d; }
    else { error = m_model == 2 ? "This machine takes tapes (.wav), listings (.nas) and NAS-DOS disks (.dsk)." : "This machine takes tapes (.wav) and listings (.nas)."; return false; }
    h.head[drive == 1].rewind();
    if (drive == 0) { m_disk[0] = Wd1770Sectors::Disk(); start(); }
    return true;
}
void NascomCore::mediaEject(int drive) { if (drive > 3) m_disk[drive - 4] = Wd1770Sectors::Disk(); else { if (drive != 1) m_disk[0] = Wd1770Sectors::Disk(); HomeCore::mediaEject(drive); } }
bool NascomCore::mediaSave(int drive, const std::string& path)
{
    if (drive == 1) return HomeCore::mediaSave(drive, path);
    auto& k = m_disk[drive == 5]; if (k.empty() || !k.dirty || m_fdc.light()) return false;
    std::ofstream f(path, std::ios::binary); f.write(reinterpret_cast<const char*>(k.data.data()), long(k.data.size()));
    if (!f.good()) return false;
    k.dirty = false; return true;
}
