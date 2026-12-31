// PocketPlug - Amstrad PCW 8256 and PCW 9512. See pcw.h.
// SPDX-License-Identifier: GPL-2.0-or-later
#include "pcw.h"
#include <chrono>
#include <fstream>
#include <iterator>

namespace {
constexpr double CLOCK = 4000000.0;
constexpr int LINES = 312;
uint8_t busR(void* c, uint16_t a) { return static_cast<PcwCore*>(c)->read(a); }
void busW(void* c, uint16_t a, uint8_t d) { static_cast<PcwCore*>(c)->write(a, d); }
uint8_t ioR(z80* z, uint8_t p) { return static_cast<PcwCore*>(z->userdata)->in(p); }
void ioW(z80* z, uint8_t p, uint8_t d) { static_cast<PcwCore*>(z->userdata)->out(p, d); }
void wire(z80& z, PcwCore* c) { z.read_byte = busR; z.write_byte = busW; z.port_in = ioR; z.port_out = ioW; z.userdata = c; }
int keyFor(char c)
{
    static const char* const lines[9] = { "", "", "\1\1\r", "=-[P\1;/.", "09OILKM,", "87UYHJN ", "65RTGFBV", "43EWSDCX", "12\1Q\1A\1Z" };
    for (int l = 0; l < 9; l++) for (int b = 0; lines[l][b]; b++) if (lines[l][b] == c && c != 1) return l * 8 + b;
    return -1;
}
}

PcwCore::PcwCore(bool pcw9512) : m_9512(pcw9512), m_ram(pcw9512 ? 0x80000 : 0x40000), m_frame(720 * 256, 0xff000000)
{
    z80_init(&m_cpu); wire(m_cpu, this);
    m_fdc.drive[0].cylinders = pcw9512 ? 82 : 43;
    m_fdc.drive[1].cylinders = 82;
}

bool PcwCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (auto& r : roms) {
        if (!m_9512 && r.name == "40026.ic701" && r.data.size() == 0x400) m_boot.assign(r.data.begin() + 0x300, r.data.end());
        if (m_9512 && r.name == "40103.ic109" && r.data.size() == 0x2000) m_boot.assign(r.data.begin() + 0x300, r.data.begin() + 0x400);
    }
    if (m_boot.empty()) { error = m_9512 ? "Missing 40103.ic109 (from the pcw9512 zip)" : "Missing 40026.ic701 (from the pcw8256 zip)"; return false; }
    reset();
    return true;
}

void PcwCore::reset()
{
    uint8_t keys[16]; std::memcpy(keys, m_s.keys, 16);
    m_s = State(); std::memcpy(m_s.keys, keys, 16);
    z80_init(&m_cpu); wire(m_cpu, this);
    m_fdc.reset(); m_fdc.s.motor = 0;
    std::fill(m_ram.begin(), m_ram.end(), uint8_t(0));
    std::copy(m_boot.begin(), m_boot.end(), m_ram.begin() + 2);
    for (int i = 0; i < 4; i++) m_s.bank[i] = uint8_t(0x80 + i);
    m_s.force = 0xf0; m_s.fdcTo = 4;
    banks();
    m_type.clear();
}

void PcwCore::banks()
{
    static const uint8_t mask[4] = { 0x40, 0x10, 0x20, 0x80 };
    for (int i = 0; i < 4; i++) {
        uint8_t b = m_s.bank[i];
        if (b & 0x80) m_s.rd[i] = m_s.wr[i] = b & 0x7f;
        else { m_s.wr[i] = b & 7; m_s.rd[i] = m_s.force & mask[i] ? b & 7 : b >> 4 & 7; }
    }
}

// ---- memory and ports ----
uint8_t PcwCore::read(uint16_t a) const
{
    int b = m_s.rd[a >> 14], o = a & 0x3fff;
    if (b == 3 && o >= 0x3ff0) {
        int l = o & 15;
        if (l < 11) return m_s.keys[l] | m_s.typed[l];
        return l == 15 ? uint8_t(m_s.frames & 1 ? 0x40 : 0) | 0x80 : 0;     // the keyboard's own computer is there and reporting
    }
    return m_ram[size_t(b) * 0x4000 % m_ram.size() + size_t(o)];
}

uint8_t PcwCore::in(uint8_t p)
{
    if (p < 0x80) return p & 1 ? m_fdc.read() : m_fdc.status();
    auto j = [&](int b) { return int(m_joy >> b & 1); };
    switch (p) {
    case 0x9f: return uint8_t(j(3) | j(2) << 1 | j(1) << 2 | j(0) << 3 | j(4) << 4);
    case 0xe0: return uint8_t(0x60 | j(1) | j(4) << 1 | j(2) << 2 | j(0) << 3 | j(3) << 4);
    case 0xe1: case 0xe3: return 0x7f;
    case 0x85: return 0xfe;
    case 0xf4: case 0xf8: {
        uint8_t v = uint8_t(m_s.counter | 0x10 | (m_fdc.irq() ? 0x20 : 0) | m_s.vblank << 6);
        if (p == 0xf4) { m_s.counter = 0; m_s.pulse = 0; interrupts(); }
        return v;
    }
    case 0xfc: return m_9512 ? 0 : 0xf8;
    case 0xfd: return m_9512 ? 0xdf : 0x41;
    }
    return 0xff;
}

void PcwCore::out(uint8_t p, uint8_t d)
{
    if (p < 0x80) { if (p & 1) m_fdc.write(d); return; }
    if (p >= 0xf0 && p < 0xf4) { m_s.bank[p & 3] = d; banks(); }
    else if (p == 0xf4) { m_s.force = d; banks(); }
    else if (p == 0xf5) m_s.roller = d;
    else if (p == 0xf6) m_s.scroll = d;
    else if (p == 0xf7) m_s.video = d;
    else if (p == 0xf8) switch (d) {
        case 1: reset(); break;
        case 2: case 3: case 4: m_s.fdcTo = d; m_s.nmiHeld = 0; interrupts(); break;
        case 5: m_fdc.tc(true); break;
        case 6: m_fdc.tc(false); break;
        case 9: m_fdc.s.motor = 1; break;
        case 10: m_fdc.s.motor = 0; break;
        case 11: m_s.beep = 1; break;
        case 12: m_s.beep = 0; break;
    }
}

void PcwCore::interrupts()
{
    bool f = m_fdc.irq();
    if (m_s.fdcTo == 2 && f && !m_s.nmiHeld)   // once, until the connection is chosen again
         { m_s.nmiHeld = 1; z80_gen_nmi(&m_cpu); }
    if (m_s.pulse > 0 || (f && m_s.fdcTo == 3)) z80_gen_int(&m_cpu, 0xff); else m_cpu.int_pending = 0;
}

void PcwCore::keyEvent(int code, bool down)
{
    if (code < 0 || code >= 88) return;
    uint8_t b = uint8_t(1 << (code & 7));
    if (down) m_s.keys[code >> 3] |= b; else m_s.keys[code >> 3] &= uint8_t(~b);
}

// ---- disks ----
namespace {
// the names in a CP/M directory: on the second track of a 180 KB disk
std::vector<std::string> names(DskImage& d)
{
    std::vector<std::string> out;
    auto t = d.at(1, 0);
    if (t) for (int r = 1; r <= 4; r++) for (auto& s : t->s) if (s.r == r) for (size_t e = 0; e + 32 <= s.data.size(); e += 32) {
        const uint8_t* p = &s.data[e];
        if (p[0] > 15 || p[12]) continue;
        std::string n;
        for (int i = 1; i < 12; i++) { if (i == 9) n += '.'; if ((p[i] & 127) > 32) n += char(p[i] & 127); }
        out.push_back(n);
    }
    return out;
}
bool ends(const std::string& s, const char* e) { return s.size() > 4 && s.compare(s.size() - 4, 4, e) == 0; }
}

// The first sector of a disk that starts the machine adds up to 255 (1 for the PCW 9512). CP/M's own then looks for a
// file .EMS, and most disks have that sector without the file
int PcwCore::sum(DskImage& d)
{
    int n = 0;
    if (auto t = d.at(0, 0)) for (auto& s : t->s) if (s.r == 1 && s.data.size() >= 512) for (int i = 0; i < 512; i++) n += s.data[size_t(i)];
    return n & 255;
}

bool PcwCore::boots(DskImage& d, bool pcw9512)
{
    auto t = d.at(0, 0);
    if (t) for (auto& s : t->s) if (s.r == 1 && s.data.size() >= 512) {
        int n = 0; for (int i = 0; i < 512; i++) n += s.data[size_t(i)];
        n &= 255;
        if (n != 255 && !(pcw9512 && n == 1)) return false;
        std::string text(s.data.begin(), s.data.begin() + 512);
        if (text.find("EMS") == std::string::npos) return true;
        for (auto& f : names(d)) if (ends(f, ".EMS") || ends(f, ".EMT")) return true;
        return false;
    }
    return false;
}

// what to type for a disk that needs CP/M: its only program, or the one whose name says it's the first
std::string PcwCore::onlyProgram(DskImage& d) const
{
    std::string found; int n = 0;
    for (auto& f : names(d)) if (ends(f, ".COM")) {
        std::string s = f.substr(0, f.size() - 4);
        if (s == "GAME" || s == "GAMES" || s == "MENU" || s == "START" || s == "RUN" || s == "GO" || s == "LOAD") return s;
        found = s; n++;
    }
    return n == 1 ? found : "";
}

bool PcwCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    DskImage d;
    if (drive != 0 && drive != 2 && drive != 3 && drive != 4) { error = "No such drive"; return false; }
    if (path.empty()) { d.format(40, 1, 9, 1); d.dirty = true; }
    else {
        std::ifstream f(path, std::ios::binary);
        std::vector<uint8_t> v { std::istreambuf_iterator<char>(f), {} };
        if (v.empty()) { error = "The file couldn't be read"; return false; }
        if (!d.load(v, error)) return false;
    }
    if (drive == 4) { m_system = d; return true; }
    if (drive == 3) { m_fdc.drive[1].disk = d; return true; }
    m_waiting.clear(); m_s.waiting = 0;
    m_fdc.drive[0].disk = d;
    if (drive == 0 && !m_quiet) start();
    return true;
}
bool PcwCore::mediaSave(int drive, const std::string& path)
{
    DskImage& d = drive == 3 ? m_fdc.drive[1].disk : m_s.waiting ? m_waiting : m_fdc.drive[0].disk;
    if ((drive != 0 && drive != 3) || !d.dirty || d.empty() || m_fdc.s.light > 0) return false;
    auto v = d.save();
    std::ofstream f(path, std::ios::binary);
    f.write(reinterpret_cast<const char*>(v.data()), long(v.size()));
    if (!f.good()) return false;
    d.dirty = false;
    return true;
}
void PcwCore::mediaEject(int drive) { if (drive == 4) m_system.clear(); else { m_fdc.drive[drive == 3].disk.clear(); if (drive != 3) { m_waiting.clear(); m_s.waiting = 0; } } }
int PcwCore::mediaActivity() { return (m_fdc.s.light > 0 ? (m_fdc.s.unit & 1 ? 8 : 4) : 0) | (m_s.waiting ? 16 : 0); }

void PcwCore::setOption(int id, int value)
{
    if (id == 1) start();
    else if (id == 6) m_quiet = value != 0;
    else if (id == 7) m_typeName = value;
    else if (id == 8) m_color = value;
}

void PcwCore::start()
{
    if (m_s.waiting) { m_fdc.drive[0].disk = m_waiting; m_waiting.clear(); m_s.waiting = 0; }
    DskImage& a = m_fdc.drive[0].disk;
    // the 9512's start program turns down the disks of the 8256 by their sum (DEC A; JR NZ at 7E) and has a
    // drive of 80 tracks: here it takes them, in a drive of 40
    if (m_9512 && (m_boot[0x7e] & 0xfe) == 0x3c) {
        DskImage& d = !m_system.empty() && (a.empty() || !boots(a, true)) ? m_system : a;
        bool old = sum(d) == 255;
        m_boot[0x7e] = old ? 0x3c : 0x3d; m_fdc.drive[0].cylinders = old ? 43 : 82;
    }
    bool swap = !m_system.empty() && (a.empty() || !boots(a, m_9512));
    if (swap) { m_waiting = a; a = m_system; }
    reset();
    m_s.waiting = swap && !m_waiting.empty();
}

// the CP/M disk has done its work when the drive has been still for a while
void PcwCore::typing()
{
    std::memset(m_s.typed, 0, sizeof(m_s.typed));
    if (m_s.waiting) {
        m_s.idle = m_fdc.s.light > 0 || !(m_s.video & 0x40) ? 0 : m_s.idle + 1;
        if (m_s.idle < 150 || m_s.frames < 300) return;
        std::string name = m_typeName ? onlyProgram(m_waiting) : "";
        m_fdc.drive[0].disk = m_waiting; m_waiting.clear(); m_s.waiting = 0;
        m_type = "\r" + (name.empty() ? std::string("DIR") : name) + "\r"; m_s.typeAt = 0;
    }
    if (m_type.empty()) return;
    size_t i = size_t(m_s.typeAt / 8); int phase = m_s.typeAt++ % 8;
    if (i >= m_type.size()) { m_type.clear(); return; }
    int k = keyFor(m_type[i]);
    if (phase < 4 && k >= 0) m_s.typed[k >> 3] = uint8_t(1 << (k & 7));
}

// ---- picture ----
void PcwCore::drawLine(int y)
{
    bool white = m_color == 2 || (m_color == 0 && m_9512);
    uint32_t on = white ? 0xfff4f4ec : 0xff52f06a, off = white ? 0xff101010 : 0xff04180a;
    uint32_t* d = &m_frame[size_t(y) * 720];
    if (!(m_s.video & 0x40)) { std::fill_n(d, 720, off); return; }
    if (m_s.video & 0x80) std::swap(on, off);
    size_t mask = m_ram.size() - 1;
    size_t r = (size_t(m_s.roller >> 5) << 14 | size_t(m_s.roller & 31) << 9) + ((size_t(m_s.scroll) * 2 + size_t(y) * 2) & 511);
    int v = m_ram[r & mask] | m_ram[(r + 1) & mask] << 8;
    size_t p = (size_t(v & 0xe000) << 1) + (size_t(v & 0x1ff8) << 1) + size_t(v & 7);
    for (int b = 0; b < 90; b++, p += 8) {
        uint8_t c = m_ram[p & mask];
        for (int i = 0; i < 8; i++) *d++ = c & 0x80 >> i ? on : off;
    }
}

// ---- time ----
void PcwCore::runFrame()
{
    m_s.frames++;
    typing();
    for (int y = 0; y < LINES; y++) {
        m_s.vblank = y >= 256;
        if (y < 256) drawLine(y);
        // the picture takes 47 of the 256 cycles of a line
        m_s.cycles += CLOCK / 50 / LINES - (y < 256 ? 47 : 0);
        while (m_s.cycles > 0) {
            unsigned long t = m_cpu.cyc;
            z80_step(&m_cpu);
            int n = int(m_cpu.cyc - t);
            m_s.cycles -= n;
            m_fdc.tick(n);
            if (m_s.pulse > 0) { m_s.pulse -= n; if (m_s.pulse <= 0) { m_s.pulse = 0; interrupts(); } }
            if (m_fdc.irq() != m_s.fdcWas || (m_fdc.irq() && m_s.fdcTo == 3)) { m_s.fdcWas = m_fdc.irq(); interrupts(); }
        }
        // 300 times a second: every 52 lines
        if (++m_s.timer >= LINES / 6) { m_s.timer = 0; if (m_s.counter < 15) m_s.counter++; m_s.pulse = 400; interrupts(); }
        for (m_s.sample += 44100.0 / 50 / LINES; m_s.sample >= 1; m_s.sample -= 1) {
            m_s.tone += 3750.0 / 44100; if (m_s.tone >= 1) m_s.tone -= 1;
            float x = m_s.beep ? (m_s.tone < 0.5 ? 7000.f : -7000.f) : 0.f, o = x - m_hpIn + 0.995f * m_hpOut;
            m_hpIn = x; m_hpOut = o;
            if (m_audio.size() < 44100) m_audio.push_back(int16_t(o));
        }
    }
}

size_t PcwCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

// ---- save states: with what has been written on the disks ----
bool PcwCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'P', 'C', 'W', uint8_t(m_9512 ? '9' : '8') });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(&m_cpu, sizeof(m_cpu)); put(&m_s, sizeof(m_s)); put(&m_fdc.s, sizeof(m_fdc.s)); put(m_ram.data(), m_ram.size());
    for (DskImage* d : { &m_fdc.drive[0].disk, &m_fdc.drive[1].disk, &m_waiting }) {
        std::vector<uint8_t> v; if (!d->empty()) v = d->save();
        uint32_t n = uint32_t(v.size()); put(&n, 4); uint8_t w = d->dirty; put(&w, 1); put(v.data(), n);
    }
    return true;
}
bool PcwCore::loadState(const std::vector<uint8_t>& in)
{
    size_t p = 4, fixed = sizeof(m_cpu) + sizeof(m_s) + sizeof(m_fdc.s) + m_ram.size();
    if (in.size() < p + fixed + 15 || std::memcmp(in.data(), m_9512 ? "PCW9" : "PCW8", 4)) return false;
    auto get = [&](void* q, size_t n) { std::memcpy(q, &in[p], n); p += n; };
    uint8_t keys[16]; std::memcpy(keys, m_s.keys, 16);
    size_t disks = p + fixed; DskImage d[3];
    for (auto& x : d) {
        uint32_t n; if (disks + 5 > in.size()) return false;
        std::memcpy(&n, &in[disks], 4); bool w = in[disks + 4]; disks += 5;
        if (n > in.size() - disks) return false;
        std::string e; if (n && !x.load({ in.begin() + long(disks), in.begin() + long(disks) + long(n) }, e)) return false;
        x.dirty = w; disks += n;
    }
    get(&m_cpu, sizeof(m_cpu)); get(&m_s, sizeof(m_s)); get(&m_fdc.s, sizeof(m_fdc.s)); get(m_ram.data(), m_ram.size());
    wire(m_cpu, this); std::memcpy(m_s.keys, keys, 16);
    m_fdc.drive[0].disk = d[0]; m_fdc.drive[1].disk = d[1]; m_waiting = d[2];
    m_type.clear(); m_audio.clear();
    return true;
}
