// PocketPlug - Dragon 32 / Dragon 64. See dragon.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "dragon.h"

namespace {
#include "../../common/mc6847_fonts.inc"
const char* const KEYS[2] = { "0123456789:;,-./@ABCDEFGHIJKLMNOPQRSTUVWXYZ\x01\x01\x01\x01 \r", "\x01!\"#$%&'()*+<=>?" };
constexpr uint32_t GREEN = 0xff30d200, YELLOW = 0xffc1e500, BLUE = 0xff4c3ab4, RED = 0xff9a3236, BUFF = 0xffbfc8ad, CYAN = 0xff41af71, MAGENTA = 0xffc84ef0, ORANGE = 0xffd47f00, BLACK = 0xff000000;
const uint32_t COLOURS[8] = { GREEN, YELLOW, BLUE, RED, BUFF, CYAN, MAGENTA, ORANGE };
}

DragonCore::DragonCore(bool big) : HomeCore(big ? "DR64" : "DR32"), m_big(big), m_host { { this, 0 }, { this, 1 } }, m_pia { PIA6821(&m_host[0]), PIA6821(&m_host[1]) }, m_frame(W * H, 0xff000000)
{
    m_cpu.ctx = this; m_cpu.rd = rd; m_cpu.wr = wr;
    m_hold = 4; m_mods[6] = 0x80; m_fdc.wd1770 = false; m_fdc.perByte = 28;
}

bool DragonCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        auto put = [&](const char* n, size_t size, uint8_t* to, int bit) { if (r.name == n && r.data.size() == size) { std::copy(r.data.begin(), r.data.end(), to); got |= bit; } };
        if (m_big) { put("d64_1.rom", 0x4000, m_rom[0], 1); put("d64_2.rom", 0x4000, m_rom[1], 2); }
        else { put("dragon_data_ltd_1-0.ic18", 0x2000, m_rom[0], 1); put("dragon_data_ltd_1-1.ic17", 0x2000, m_rom[0] + 0x2000, 2); }
        if (r.name == "ddos10.rom" && r.data.size() == 0x2000) m_dos = r.data;
    }
    if (got != 3) { error = m_big ? (got & 1 ? "Missing d64_2.rom (from dragon64.zip)" : "Missing d64_1.rom (from dragon64.zip)") : (got & 1 ? "Missing dragon_data_ltd_1-1.ic17 (from dragon32.zip)" : "Missing dragon_data_ltd_1-0.ic18 (from dragon32.zip)"); return false; }
    reset();
    return true;
}

void DragonCore::reset()
{
    fresh(); m_s = State(); m_s.pb = 4;
    m_pia[0].reset(); m_pia[1].reset(); m_fdc.reset(); loaded();
    m_cpu.reset(); irqs();
}

void DragonCore::irqs()
{
    m_cpu.setIrq(m_pia[0].s.irqAState || m_pia[0].s.irqBState);
    m_cpu.setFirq(m_pia[1].s.irqAState || m_pia[1].s.irqBState);
}

void DragonCore::keyEvent(int code, bool down)
{
    if (code == 64) { if (down) { bool t = m_s.ram[0x71] == 0x55; uint8_t keep[0x10000]; std::memcpy(keep, m_s.ram, sizeof(keep)); reset(); if (t) std::memcpy(m_s.ram, keep, sizeof(keep)); } return; }
    if (code < 64) key(code, down);
}

uint8_t DragonCore::read(uint16_t a)
{
    if (a < 0x8000) return m_s.ram[m_big && m_s.sam & 0x400 && !(m_s.sam & 0x8000) ? a | 0x8000 : a];
    if (a >= 0xffe0) return m_rom[m_big && !(m_s.pb & 4) ? 1 : 0][a & 0x3fff];
    if (a >= 0xff00) {
        if (a < 0xff20) return m_big && (a & 0x1c) == 4 ? ((a & 3) == 1 ? 0x10 : 0) : m_pia[0].read(a & 3);
        if (a < 0xff40) return m_pia[1].read(a & 3);
        if (a < 0xff60 && !m_dos.empty() && m_cart.empty() && !(a & 0x0c)) { uint8_t v = m_fdc.read(a & 3); m_pia[1].cb1W(m_fdc.s.drq); return v; }
        return 0xff;
    }
    if (m_big && m_s.sam & 0x8000) return m_s.ram[a];
    if (a < 0xc000) return m_rom[m_big && !(m_s.pb & 4) ? 1 : 0][a & 0x3fff];
    if (!m_cart.empty()) return m_cart[(a & 0x3fff) % m_cart.size()];
    if (!m_dos.empty()) return a < 0xe000 ? m_dos[a & 0x1fff] : 0xff;
    return 0xff;
}

void DragonCore::write(uint16_t a, uint8_t d)
{
    if (a < 0x8000) { m_s.ram[m_big && m_s.sam & 0x400 && !(m_s.sam & 0x8000) ? a | 0x8000 : a] = d; return; }
    if (a >= 0xffc0 && a < 0xffe0) { uint16_t b = uint16_t(1 << ((a >> 1) & 15)); m_s.sam = a & 1 ? m_s.sam | b : m_s.sam & ~b; return; }
    if (a >= 0xff00) {
        if (a < 0xff20) { if (!m_big || (a & 0x1c) != 4) m_pia[0].write(a & 3, d); }
        else if (a < 0xff40) m_pia[1].write(a & 3, d);
        else if (a < 0xff60 && !m_dos.empty() && m_cart.empty()) {
            if (a & 8) { m_s.disk = d; loaded(); }
            else if (!(a & 4)) {
                if (!(a & 3) && d >> 7 && d >> 4 != 13) { m_s.side = d >> 1 & 1; loaded(); }      // the WD2797's command says which side
                m_fdc.write(a & 3, d); m_pia[1].cb1W(m_fdc.s.drq);
            }
        }
        return;
    }
    if (m_big && m_s.sam & 0x8000) m_s.ram[a] = d;
}

// the rows that are pulled down, the two fire buttons, and how the chosen joystick compares with the converter
uint8_t DragonCore::keysIn()
{
    uint8_t col = uint8_t(m_pia[0].s.outB | ~m_pia[0].s.ddrB), v = 0x7f;
    for (int r = 0; r < 7; r++) if (row(r) & ~col) v &= uint8_t(~(1 << r));
    uint32_t j[2] = { m_in & 31, m_in >> 8 & 31 };
    if (j[m_left] & 16) v &= 0xfe;
    if (j[!m_left] & 16) v &= 0xfd;
    int p = (m_s.mux >> 1) ^ m_left, axis = m_s.mux & 1;
    float x = m_stick[p * 2 + axis] + (j[p] & (axis ? 8 : 2) ? 1.f : 0) - (j[p] & (axis ? 4 : 1) ? 1.f : 0);
    if (std::clamp(int(32 + x * 32), 0, 63) >= m_s.dac) v |= 0x80;
    return v;
}
uint8_t DragonCore::tapeIn() { return uint8_t(m_s.motor && tapeLevel(m_s.now, CLOCK) ? 0xff : 0xfe); }
void DragonCore::dac(uint8_t v)
{
    v >>= 2;
    if (v == m_s.dac) return;
    if (m_s.motor && (v >= 32) != (m_s.dac >= 32)) tapeOut(m_s.dac >= 32, m_s.now, CLOCK);
    audioTo(m_s.now); m_s.dac = v;
}

// ---- tapes, cartridges, disks ----
bool DragonCore::fromCas(const std::vector<uint8_t>& d)
{
    size_t p = 0;
    while (p + 20 < d.size() && !(d[p] == 0x3c && d[p + 1] == 0 && d[p + 2] == 15)) p++;
    TapeWave& t = m_tape[0]; t.clear();
    const uint32_t one = TapeWave::UNIT / 4800, zero = TapeWave::UNIT / 2400;
    t.silence(TapeWave::UNIT / 4);
    auto byte = [&](uint8_t v) { for (int i = 0; i < 8; i++, v >>= 1) { t.add(v & 1 ? one : zero); t.add(v & 1 ? one : zero); } };
    for (size_t i = 0; i < d.size(); i++) {
        byte(d[i]);
    }
    t.silence(TapeWave::UNIT);
    if (p + 20 >= d.size()) { m_script = "CLOADM\r\x01\x03" "EXEC\r"; return d.size() > 100; }
    m_script = d[p + 11] == 2 ? "CLOADM\r\x01\x03" "EXEC\r" : "CLOAD\r\x01\x03RUN\r";
    return true;
}

// a .dmk holds whole tracks: take the sectors out
bool DragonCore::fromDmk(const std::vector<uint8_t>& d, Wd1770Sectors::Disk& k) const
{
    if (d.size() < 16) return false;
    size_t len = size_t(d[2] | d[3] << 8); int tracks = d[1], sides = d[4] & 0x10 ? 1 : 2;
    if (len < 0x1000 || len > 0x4000 || tracks < 35 || tracks > 82 || d.size() < 16 + len * size_t(tracks * sides)) return false;
    k.data.assign(size_t(tracks * sides * 18) * 256, 0xe5); k.tracks = tracks; k.sides = sides; k.sectors = 18; k.size = 256; k.first = 1;
    for (int t = 0; t < tracks * sides; t++) {
        const uint8_t* q = &d[16 + len * size_t(t)];
        for (int i = 0; i < 64; i++) {
            size_t at = size_t(q[i * 2] | q[i * 2 + 1] << 8) & 0x3fff;
            if (!at || at + 320 > len || q[at] != 0xfe) continue;
            int n = q[at + 3]; long o = k.offset(t / sides, t % sides, n);
            for (size_t j = at + 7; j < at + 60 && o >= 0; j++) if (q[j] == 0xfb || q[j] == 0xf8) { std::copy_n(&q[j + 1], 256, &k.data[size_t(o)]); break; }
        }
    }
    return true;
}

// what to type for the disk: BOOT if it has a system, else the first program in its directory
std::string DragonCore::diskCommand()
{
    const auto& k = m_disk[0];
    if (k.empty()) return "";
    long o = k.offset(0, 0, 3);
    if (o >= 0 && k.data[size_t(o)] == 'O' && k.data[size_t(o) + 1] == 'S') return "BOOT\r";
    std::string bas, bin, best;
    for (int s = 3; s <= 18; s++) {
        long q = k.offset(20, 0, s); if (q < 0) break;
        for (int i = 0; i < 10; i++) {
            const uint8_t* e = &k.data[size_t(q + i * 25)];
            if (e[0] & 0x89) { if (e[0] & 8) goto done; continue; }                 // erased, not a file, or the end
            std::string n, x;
            for (int j = 1; j < 9 && e[j] > 32 && e[j] < 127; j++) n += char(e[j]);
            for (int j = 9; j < 12 && e[j] > 32 && e[j] < 127; j++) x += char(e[j]);
            if (n.empty()) continue;
            if (x == "BAS" && (n == "AUTOLOAD" || n == "MENU" || n == "START" || n == "AUTOEXEC" || n == "BOOT")) best = n;
            if (x == "DWN" && n == "AUTOLOAD") best = "AUTOLOAD.DWN";
            if (x == "BAS" && bas.empty()) bas = n;
            if (x == "BIN" && bin.empty()) bin = n + ".BIN";
        }
    }
done:
    if (best.empty()) best = bas.empty() ? bin : bas;
    return best.empty() ? "DIR\r" : "RUN\"" + best + "\"\r";
}

bool DragonCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 1) {
        m_tape[1].clear(); h.head[1].rewind();
        if (path.empty()) return true;
        auto d = TapeWave::file(path);
        return d.empty() || m_tape[1].fromWav(d, error);
    }
    if (drive == 4 || drive == 5) {
        if (m_dos.empty()) { error = "Disks need DragonDOS: add ddos10.rom (dragon_fdc.zip) as well"; return false; }
        auto& k = m_disk[drive - 4]; auto& head = m_head[drive - 4];
        k = Wd1770Sectors::Disk(); head.clear();
        k.sectors = 18; k.size = 256; k.first = 1;
        if (path.empty()) { k.tracks = 40; k.sides = 1; k.data.assign(40 * 18 * 256, 0xe5); k.changed = true; return true; }
        auto d = TapeWave::file(path);
        size_t skip = 0;
        if (d.size() > 12 && d[0] == 'd' && d[1] == 'k') { skip = size_t(d[2] | d[3] << 8); k.tracks = d[8]; k.sides = d[9]; }
        else if (fromDmk(d, k)) { k.readOnly = true; k.changed = true; return true; }
        else {
            skip = d.size() % 256; size_t n = (d.size() - skip) / 256 / 18;
            k.sides = n > 84 ? 2 : 1; if (n == 80 && skip == 0) k.sides = 1;
            k.tracks = int(n) / k.sides;
        }
        size_t want = size_t(k.tracks * k.sides * 18) * 256;
        if (d.size() <= skip || k.tracks < 35 || k.tracks > 84 || k.sides < 1 || k.sides > 2) { k = Wd1770Sectors::Disk(); error = "Not a Dragon disk (.vdk, .dsk, .dmk)"; return false; }
        head.assign(d.begin(), d.begin() + long(skip)); k.data.assign(d.begin() + long(skip), d.end()); k.data.resize(want, 0xe5); k.changed = true;
        return true;
    }
    if (drive < 0 || drive > 3) { error = "No such drive"; return false; }
    auto d = TapeWave::file(path);
    if (d.empty()) { error = "The file couldn't be read"; return false; }
    if (drive == 3) {
        if (d.size() > 0x4000 || d.size() < 0x400) { error = "Not a Dragon cartridge"; return false; }
        m_cart = d; reset(); return true;
    }
    if (TapeWave::isWav(d)) { if (!m_tape[0].fromWav(d, error)) return false; m_script = "CLOADM\r\x01\x03" "EXEC\r"; }
    else if (!fromCas(d)) { m_tape[0].clear(); error = "Not a Dragon tape (.cas, .wav)"; return false; }
    h.head[0].rewind(); h.deck = 0;
    if (drive == 0 && !m_quiet) start();
    return true;
}

bool DragonCore::mediaSave(int drive, const std::string& path)
{
    if (drive != 4 && drive != 5) return HomeCore::mediaSave(drive, path);
    auto& k = m_disk[drive - 4];
    if (!k.dirty || k.empty() || k.readOnly || m_fdc.light()) return false;
    std::ofstream f(path, std::ios::binary);
    std::vector<uint8_t> head = m_head[drive - 4];
    if (head.empty() && path.size() > 4 && path.compare(path.size() - 4, 4, ".vdk") == 0) head = { 'd', 'k', 12, 0, 16, 16, 0, 0, uint8_t(k.tracks), uint8_t(k.sides), 0, 0 };
    f.write(reinterpret_cast<const char*>(head.data()), long(head.size()));
    f.write(reinterpret_cast<const char*>(k.data.data()), long(k.data.size()));
    if (!f.good()) return false;
    k.dirty = false;
    return true;
}
void DragonCore::mediaEject(int drive)
{
    if (drive == 3) { m_cart.clear(); reset(); }
    else if (drive == 4 || drive == 5) m_disk[drive - 4] = Wd1770Sectors::Disk();
    else HomeCore::mediaEject(drive);
}

void DragonCore::start()
{
    m_cart.clear();
    std::string s = m_tape[0].empty() ? diskCommand() : m_script;
    reset(); h.head[0].rewind();
    if (!s.empty()) type("\x03" + s, 20);
}

bool DragonCore::ready()
{
    for (int i = 0x400; i < 0x600; i += 32) if (m_s.ram[i] == 0x4f && m_s.ram[i + 1] == 0x4b && m_s.ram[i + 2] == 0x60) return true;      // OK
    return false;
}

bool DragonCore::press(char c, uint8_t* rows)
{
    for (int s = 0; s < 2; s++) if (const char* p = c > 1 ? strchr(KEYS[s], c) : nullptr) {
        int k = int(p - KEYS[s]);
        rows[k >> 3] |= uint8_t(1 << (k & 7)); if (s) rows[6] |= 0x80;
        return true;
    }
    return false;
}

// ---- time ----
void DragonCore::audioTo(uint64_t t)
{
    float v = (m_s.pb & 2 ? 4000.f : 0) + (m_s.sound && !m_s.mux ? m_s.dac * 260.f : 0);
    for (; h.audioAt < t; h.audioAt++) mix(v, CLOCK / 44100);
}

// one line of the picture: what the SAM fetches, and what the VDG makes of it
void DragonCore::line(int y)
{
    static const int bytes[8] = { 32, 16, 32, 16, 32, 16, 32, 32 }, lines[8] = { 12, 3, 3, 2, 2, 1, 1, 1 };
    const uint8_t g = m_pia[1].s.outB & m_pia[1].s.ddrB; const bool css = g & 8, ag = g & 0x80;
    uint32_t* p = &m_frame[size_t(y + 16) * W];
    std::fill(p, p + W, ag ? (css ? BUFF : GREEN) : BLACK);
    if (y < 0 || y >= 192) return;
    p += 24;
    const int v = m_s.sam & 7;
    uint16_t at = uint16_t(m_s.shown + y / lines[v] * bytes[v]);
    auto mem = [&](int i) { return m_s.ram[uint16_t(at + i) & (m_big ? 0xffff : 0x7fff)]; };
    if (!ag) {
        const int r = y % 12;
        for (int x = 0; x < 32; x++, p += 8) {
            uint8_t c = mem(x);
            if (c & 0x80) {
                uint32_t fg; bool l, ri;
                if (g & 0x10) { int k = (2 - r / 4) * 2; l = c >> (k + 1) & 1; ri = c >> k & 1; fg = COLOURS[(c >> 6 & 1) | (css ? 6 : 2)]; if (!css) fg = COLOURS[(c >> 6 & 1) + 2]; }
                else { int k = r < 6 ? 2 : 0; l = c >> (k + 1) & 1; ri = c >> k & 1; fg = COLOURS[c >> 4 & 7]; }
                for (int i = 0; i < 4; i++) { p[i] = l ? fg : BLACK; p[i + 4] = ri ? fg : BLACK; }
            } else {
                uint32_t fg = css ? ORANGE : GREEN, bg = css ? 0xff6b2700 : 0xff007c00;
                uint8_t f = vdg_fontdata8x12[(c & 63) * 12 + r]; if (c & 0x40) f = uint8_t(~f);
                for (int i = 0; i < 8; i++) p[i] = f & 0x80 >> i ? fg : bg;
            }
        }
        return;
    }
    const int gm = g >> 4 & 7; const uint32_t* four = COLOURS + (css ? 4 : 0); const uint32_t fg = css ? BUFF : GREEN;
    const int n = gm == 2 || gm == 4 || gm == 6 || gm == 7 ? 32 : 16, wide = n == 32 ? 1 : 2;
    for (int x = 0; x < n; x++) {
        uint8_t c = mem(x);
        if (gm & 1) for (int i = 0; i < 8; i++) for (int k = 0; k < wide; k++) *p++ = c & 0x80 >> i ? fg : BLACK;
        else for (int i = 0; i < 4; i++) for (int k = 0; k < wide * 2; k++) *p++ = four[c >> (6 - i * 2) & 3];
    }
}

void DragonCore::frame()
{
    const bool dos = !m_dos.empty() && m_cart.empty();
    m_s.shown = uint16_t((m_s.sam >> 3 & 127) << 9);
    for (int l = 0; l < 312; l++) {
        if (l < H) line(l - 16);
        if (l == 208) m_pia[0].cb1W(0);
        if (l == 240) m_pia[0].cb1W(1);
        m_pia[0].ca1W(0);
        if (!dos && !m_cart.empty()) { m_pia[1].cb1W(0); m_pia[1].cb1W(1); }        // the cartridge starts by the clock on its interrupt line
        h.cycles += 57;
        int spent = 0; bool up = false;
        while (spent < h.cycles) {
            int c = m_cpu.step();
            spent += c; m_s.now += uint64_t(c);
            if (!up && spent > 8) { m_pia[0].ca1W(1); up = true; }
            if (!dos) continue;
            m_fdc.tick(c); m_pia[1].cb1W(m_fdc.s.drq);
            bool nmi = m_fdc.s.intrq && m_s.disk & 0x20;
            if (nmi && !m_s.nmi) m_cpu.nmi();
            m_s.nmi = nmi;
        }
        h.cycles -= spent;
    }
    audioTo(m_s.now);
}
