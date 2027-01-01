// PocketPlug - Camputers Lynx. See lynx48.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "lynx48.h"
#include <cctype>
#include <chrono>
#include <cstdio>

namespace {
uint8_t busR(void* c, uint16_t a) { return static_cast<CamputersLynxCore*>(c)->read(a); }
void busW(void* c, uint16_t a, uint8_t d) { static_cast<CamputersLynxCore*>(c)->write(a, d); }
uint8_t ioR(z80* z, uint8_t p) { return static_cast<CamputersLynxCore*>(z->userdata)->in(p); }
void ioW(z80* z, uint8_t p, uint8_t d) { static_cast<CamputersLynxCore*>(z->userdata)->out(p, d); }
void wire(z80& z, CamputersLynxCore* c) { z.read_byte = busR; z.write_byte = busW; z.port_in = ioR; z.port_out = ioW; z.userdata = c; }
// a character as line * 8 + bit, plus 256 with SHIFT
int keyFor(char c)
{
    static const char* const plain[10] = { "1       ", "34EXDC  ", "2QWZSA  ", "5RTVGF  ", "6YH NB  ", "78UM J  ", "9IO, K  ", "0PL. ;  ", "-@[/ :  ", " ] \r    " };
    static const char* const shift[10] = { "!       ", "#$      ", "\"       ", "%       ", "&       ", "'(      ", ")  <    ", "   > +  ", "=\\ ? *  ", "        " };
    if (c == ' ') return 4 * 8 + 3;
    for (int l = 0; l < 10; l++) for (int b = 0; b < 8; b++) { if (plain[l][b] == c) return l * 8 + b; if (shift[l][b] == c) return 256 + l * 8 + b; }
    return -1;
}
}

CamputersLynxCore::CamputersLynxCore(int kb) : m_kb(kb), m_rom(0x10000, 0xff), m_ram(kb == 128 ? 0x50000 : 0x40000), m_frame(W * H, 0xff000000) {}

bool CamputersLynxCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    struct Part { const char* name; size_t at, size; };
    static const Part p48[] = { { "lynx48-1.ic46", 0, 0x2000 }, { "lynx48-2.ic45", 0x2000, 0x2000 } };
    static const Part p96[] = { { "lynx9646.ic46", 0, 0x2000 }, { "lynx9645.ic45", 0x2000, 0x2000 }, { "lynx9644.ic44", 0x4000, 0x1000 } };
    static const Part p128[] = { { "lynx128-1.ic1", 0, 0x2000 }, { "lynx128-2.ic2", 0x2000, 0x2000 }, { "lynx128-3.ic3", 0x4000, 0x2000 } };
    const Part* p = m_kb == 48 ? p48 : m_kb == 96 ? p96 : p128;
    for (int i = 0; i < (m_kb == 48 ? 2 : 3); i++) {
        bool got = false;
        for (auto& r : roms) if (r.name == p[i].name && r.data.size() == p[i].size) { std::copy(r.data.begin(), r.data.end(), m_rom.begin() + long(p[i].at)); got = true; }
        if (!got) { error = std::string("Missing ") + p[i].name + " (from the lynx" + std::to_string(m_kb) + "k zip)"; return false; }
    }
    for (auto& r : roms) if (r.name == "dosrom.rom" && r.data.size() == 0x2000 && m_kb != 48) std::copy(r.data.begin(), r.data.end(), m_rom.begin() + 0xe000);
    reset();
    return true;
}

void CamputersLynxCore::reset()
{
    uint8_t keys[10]; std::memcpy(keys, m_s.keys, 10);
    TapeHead h[2] = { m_s.head[0], m_s.head[1] };
    m_s = State(); std::memcpy(m_s.keys, keys, 10); m_s.head[0] = h[0]; m_s.head[1] = h[1];
    m_s.running = m_s.writing = 1000;
    std::fill(m_ram.begin(), m_ram.end(), uint8_t(0));
    z80_init(&m_cpu); wire(m_cpu, this);
    banks();
}

void CamputersLynxCore::keyEvent(int code, bool down)
{
    if (code < 0 || code >= 80) return;
    uint8_t b = uint8_t(1 << (code & 7));
    if (down) m_s.keys[code >> 3] |= b; else m_s.keys[code >> 3] &= uint8_t(~b);
}

// ---- memory: blocks of 8 KB, 0-7 are ROM and 8 up bank n / 8 of the RAM ----
void CamputersLynxCore::banks()
{
    auto set = [&](int i, int entry) { m_bank[i] = entry < 8 ? &m_rom[size_t(entry) * 0x2000] : &m_ram[size_t(entry) * 0x2000]; };
    auto from = [&](int bank, int first) { for (int i = first; i < 8; i++) set(i, bank * 8 + i); };
    int extra = m_s.port58 & 0x10 ? 15 : 7;
    if (m_kb != 128) {
        int d = m_s.bank ^ 0x31;
        m_s.writes = uint8_t((d & 0x0f) | (m_s.port80 & 0x0c) << 3);
        bool rom = d & 0x10, user = d & 0x20, video = d & 0x40; int off = m_s.port80 >> 2 & 3;
        if (video) { if (rom) for (int i = 0; i < 3; i++) set(i, i); from(off == 1 ? 3 : 2, rom ? 3 : 0); }
        else if (user) { if (rom) for (int i = 0; i < 3; i++) set(i, i); from(1, rom ? 3 : 0); set(7, extra); }
        else { static const int e[8] = { 0, 1, 2, 3, 0, 1, 2, 7 }; for (int i = 0; i < 8; i++) set(i, e[i]); }
    } else {
        int d = m_s.bank ^ 0x8c;
        m_s.writes = uint8_t((d >> 7 & 1) | (d >> 5 & 2) | (d >> 3 & 4) | (d >> 1 & 8));
        int r = (d >> 3 & 1) | (d >> 1 & 2) | (d << 1 & 4) | (d << 3 & 8);
        if (r & 2) r &= 7;
        bool rom = r & 1;
        if (rom) for (int i = 0; i < 3; i++) set(i, i);
        if (r == 0 || r == 1) for (int i = 0; i < 8; i++) set(i, i);
        else if (r & 2 && !(r & 4 && !rom)) { from(1, rom ? 3 : 0); if (rom) set(7, extra); }
        else if (r & 4) from(2, rom ? 3 : 0);
        else from(4, rom ? 3 : 0);
    }
}

void CamputersLynxCore::write(uint16_t a, uint8_t d)
{
    int w = m_s.writes;
    if (w & 1) m_ram[0x10000u + a] = d;
    bool two = (w & 0x22) == 2, three = (w & 0x44) == 4;
    if (m_kb == 128) {
        if (two) m_ram[0x20000u + a] = d;
        if (three) m_ram[0x30000u + a] = d;
        if (w & 8) m_ram[0x40000u + a] = d;
        return;
    }
    // the video banks are half filled: every address is there four times
    a &= 0x5fff;
    for (uint32_t m : { 0u, 0x2000u, 0x8000u, 0xa000u }) { if (two) m_ram[(a | 0x20000u) | m] = d; if (three) m_ram[(a | 0x30000u) | m] = d; }
}

uint8_t CamputersLynxCore::in(uint8_t p)
{
    auto tape = [&] {
        const TapeWave& t = m_tape[m_s.deck]; TapeHead& h = m_s.head[m_s.deck];
        uint64_t now = m_cpu.cyc, d = now - m_s.tapeRead; m_s.tapeRead = now;
        if (!t.empty() && d < 6000) { h.move(t, uint32_t(double(d) * (TapeWave::UNIT / clock()))); m_s.running = 0; }
        return h.level(t);
    };
    if (p == 0x80) {
        int l = m_cpu.port_hi & 15;
        if (l > 9) return 0xff;
        uint8_t v = uint8_t(~row(l));
        if (l == 0 && m_kb != 128 && m_s.port80 & 2) v = uint8_t((v & 0xfe) | (tape() ? 0 : 1));
        return v;
    }
    if (p == 0x82 && m_kb == 128) return uint8_t(0xfb | (tape() ? 4 : 0));
    if (p == 0x87 && m_s.reg >= 14 && m_s.reg < 18) return m_s.crtc[m_s.reg];
    if ((p & 0x7f) >= 0x50 && (p & 0x7f) <= 0x57 && m_kb != 48) return 0x80;      // no drive ready
    return 0xff;
}

void CamputersLynxCore::out(uint8_t p, uint8_t d)
{
    switch (p) {
    case 0x7f: case 0xff: if (m_kb != 128) { m_s.bank = d; banks(); } break;
    case 0x82: if (m_kb == 128) { m_s.bank = d; banks(); } break;
    case 0x80: m_s.port80 = d; if (m_kb != 128) banks(); break;
    case 0x58: case 0xd8: if (m_kb != 48) { m_s.port58 = d; banks(); } break;
    case 0x84:
        if (m_s.port80 & (m_kb == 128 ? 8 : 2)) { int l = d & 0x20 ? 0 : 1; if (l != m_s.tapeOut) { m_s.tapeOut = uint8_t(l); tapeOut(l); } }
        else { audioTo(m_cpu.cyc); m_s.dac = d & 63; }
        break;
    case 0x86: m_s.reg = d & 31; break;
    case 0x87: if (m_s.reg < 16) m_s.crtc[m_s.reg] = d; break;
    }
}

// ---- tapes ----
void CamputersLynxCore::tapeOut(int level)
{
    TapeWave& t = m_tape[1];
    uint64_t now = m_cpu.cyc; double d = double(now - m_s.tapeWritten) * (TapeWave::UNIT / clock());
    m_s.tapeWritten = now; m_s.writing = 0;
    if (d > TapeWave::UNIT / 4) { t.silence(TapeWave::UNIT / 2); if (t.endLevel() == level) t.add(1000); return; }
    t.add(uint32_t(d)); t.dirty = true;
}

// .tap: the files' bytes; each has a name and a body, both after a long run of noughts and A5
bool CamputersLynxCore::fromTap(const std::vector<uint8_t>& d)
{
    TapeWave& t = m_tape[0];
    t.clear();
    const uint32_t unit = m_kb == 128 ? 1250 : 2500;
    auto byte = [&](int b) { for (int i = 7; i >= 0; i--) { uint32_t h = unit * (b >> i & 1 ? 4 : 2); t.add(h); t.add(h); } };
    auto leader = [&] { for (int i = 0; i < 555; i++) byte(0); byte(0xa5); };
    t.add(1000);
    size_t p = 0; bool found = false;
    while (p < d.size()) {
        while (p < d.size() && d[p] == 0xa5) p++;
        if (p >= d.size()) break;
        leader();
        if (d[p] == 0x22) {
            size_t e = p + 1; while (e < d.size() && d[e] != 0x22) e++;
            if (e + 1 >= d.size()) break;
            for (size_t i = p; i <= e; i++) byte(d[i] >= 'a' && d[i] <= 'z' ? d[i] - 32 : d[i]);      // (capitals: what's typed has to match)
            if (d[e + 1] == '\r' && e + 2 < d.size()) byte(d[++e]);         // the 128K ends the name so
            if (!found) {
                size_t n = 0; while (n < sizeof(m_s.name) - 1 && d[p + 1 + n] != 0x22) n++;
                std::memset(m_s.name, 0, sizeof(m_s.name)); std::memcpy(m_s.name, &d[p + 1], n); for (char& c : m_s.name) c = char(std::toupper(uint8_t(c)));
                m_s.machineCode = d[e + 1] == 'M'; found = true;
            }
            p = e + 1;
            leader();
        }
        auto w = [&](size_t q) { return q + 1 < d.size() ? size_t(d[q] | d[q + 1] << 8) : 0; };
        size_t n = d[p] == 'A' ? 5 + w(p + 3) + 12 : d[p] == 'B' ? 3 + w(p + 1) + 3 : d[p] == 'M' ? 3 + w(p + 1) + 7 : d.size() - p;
        for (size_t i = p; i < p + n && i < d.size(); i++) byte(d[i]);
        p += n;
        while (p < d.size() && d[p] == 0) p++;
    }
    for (int i = 0; i < 8; i++) byte(0);                                    // the last byte ends with the next one's first edge
    t.silence(TapeWave::UNIT);
    return found;
}

// the first name on a recording: LOAD wants to be told it
void CamputersLynxCore::nameOnTape()
{
    std::memset(m_s.name, 0, sizeof(m_s.name)); m_s.machineCode = 0;
    const auto& l = m_tape[0].len;
    const uint32_t unit = m_kb == 128 ? 1250 : 2500;
    for (size_t first = 0; first < 2; first++) {
        uint8_t v = 0; int state = 0, bits = 0; size_t n = 0; char name[24] = {};
        for (size_t i = first; i + 1 < l.size(); i += 2) {
            v = uint8_t(v << 1 | (l[i] + l[i + 1] > unit * 6));
            if (state == 0) { if (v == 0xa5) { state = 1; bits = 0; } continue; }
            if (++bits < 8) continue;
            bits = 0;
            if (state == 1) state = v == 0x22 ? 2 : 0;
            else if (state == 2) { if (v == 0x22) state = 3; else if (n < sizeof(name) - 1 && v >= 32 && v < 127) name[n++] = char(v); else { state = 0; n = 0; std::memset(name, 0, sizeof(name)); } }
            if (state == 3) {                                   // the second leader: find its A5 bit by bit
                uint8_t w = 0; size_t j = i + 2;
                for (; j + 1 < l.size() && w != 0xa5; j += 2) w = uint8_t(w << 1 | (l[j] + l[j + 1] > unit * 6));
                w = 0; for (int b = 0; b < 8 && j + 1 < l.size(); b++, j += 2) w = uint8_t(w << 1 | (l[j] + l[j + 1] > unit * 6));
                std::memcpy(m_s.name, name, sizeof(name)); m_s.machineCode = w == 'M';
                return;
            }
        }
    }
}

bool CamputersLynxCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 1) {
        m_tape[1].clear(); m_s.head[1].rewind();
        if (path.empty()) return true;
        auto d = TapeWave::file(path);
        return d.empty() || m_tape[1].fromWav(d, error);
    }
    if (drive != 0 && drive != 2) { error = "No such drive"; return false; }
    auto d = TapeWave::file(path);
    if (d.empty()) { error = "The file couldn't be read"; return false; }
    if (TapeWave::isWav(d)) { if (!m_tape[0].fromWav(d, error)) return false; nameOnTape(); }
    else if (!fromTap(d)) { m_tape[0].clear(); error = "No Lynx program found on this tape"; return false; }
    m_s.head[0].rewind(); m_s.deck = 0;
    if (drive == 0 && !m_quiet) start();
    return true;
}
bool CamputersLynxCore::mediaSave(int drive, const std::string& path) { return drive == 1 && m_tape[1].dirty && m_s.writing > 100 && m_tape[1].toWav(path); }
void CamputersLynxCore::mediaEject(int drive) { m_tape[drive == 1].clear(); m_s.head[drive == 1].rewind(); }
int CamputersLynxCore::mediaActivity() { return (m_s.running < 25 ? 1 : 0) | (m_s.writing < 25 ? 2 : 0) | m_s.head[m_s.deck].percent(m_tape[m_s.deck]) << 8; }

void CamputersLynxCore::setOption(int id, int value)
{
    if (id == 1) start();
    else if (id == 2) m_s.deck = uint8_t(value & 1);
    else if (id == 3) m_s.head[m_s.deck].rewind();
    else if (id == 4) m_fast = value != 0;
    else if (id == 6) m_quiet = value != 0;
}

void CamputersLynxCore::start()
{
    char name[24]; std::memcpy(name, m_s.name, sizeof(name)); int code = m_s.machineCode;
    reset();
    std::memcpy(m_s.name, name, sizeof(name)); m_s.machineCode = code;
    m_s.head[0].rewind();
    if (m_tape[0].empty()) return;
    snprintf(m_s.command, sizeof(m_s.command), "%sLOAD \"%s\"\r", code ? "M" : "", name);
    m_s.typeWhat = 1; m_s.typeWait = 100;
}

// LOAD "name" and RUN, or MLOAD, which starts by itself; a key every six frames
void CamputersLynxCore::typing()
{
    if (!m_s.typeWhat) return;
    std::memset(m_s.typed, 0, sizeof(m_s.typed));
    if (m_s.typeWhat == 2) {                                    // wait for the tape to have been read
        if (m_s.head[0].at < 200 || m_s.running < 30) return;
        if (++m_s.tapeIdle < 30) return;
        if (m_s.machineCode) { m_s.typeWhat = 0; return; }
        m_s.typeWhat = 3; m_s.typeAt = 0; snprintf(m_s.command, sizeof(m_s.command), "RUN\r");
    }
    if (m_s.typeWait > 0) { m_s.typeWait--; return; }
    int step = m_s.typeAt / 8, phase = m_s.typeAt % 8;
    m_s.typeAt++;
    if (!m_s.command[step]) { m_s.typeWhat = m_s.typeWhat == 1 ? 2 : 0; return; }
    char ch = m_s.command[step];
    int k = keyFor(ch >= 'a' && ch <= 'z' ? char(ch - 32) : ch);
    if (k >= 0 && phase < 5) { if (k & 256) m_s.typed[0] |= 0x80; if (phase > 0) m_s.typed[(k & 255) >> 3] |= uint8_t(1 << (k & 7)); }
}

// ---- time ----
void CamputersLynxCore::audioTo(uint64_t t)
{
    const double per = clock() / 44100.0;
    double n = double(t - m_s.audioAt);
    m_s.audioAt = t;
    while (n > 0) {
        double k = std::min(n, per - m_s.audioAcc);
        m_s.audioAcc += k; m_s.sum += m_s.dac * k; n -= k;
        if (m_s.audioAcc >= per - 1e-9) {
            float v = float(m_s.sum / per) * 330.f, o = v - m_hpIn + 0.995f * m_hpOut;
            m_hpIn = v; m_hpOut = o;
            if (m_audio.size() < 44100) m_audio.push_back(int16_t(std::clamp(o, -32000.f, 32000.f)));
            m_s.audioAcc = m_s.sum = 0;
        }
    }
}

void CamputersLynxCore::line(int y)
{
    uint32_t* p = &m_frame[size_t(y) * W];
    std::fill(p, p + W, 0xff000000u);
    const uint8_t* r = m_s.crtc;
    int cols = std::min<int>(r[1], 64), high = (r[9] & 31) + 1, rows = r[6] & 127, top = std::max(0, (H - rows * high) / 2);
    if (!cols || y < top || y >= top + rows * high) return;
    int n = (y - top) / high, ra = (y - top) % high, ma = ((r[12] & 63) << 8 | r[13]) + n * cols;
    bool big = m_kb == 128;
    uint32_t mask = big ? 0x3fff : 0x1fff, at = uint32_t(ma << 2) + uint32_t(ra << (big ? 6 : 5));
    bool alt = m_s.port80 & 0x10;
    uint32_t red = big ? 0x20000 : 0x2c000, blue = big ? 0x24000 : 0x28000, green = big ? (alt ? 0x2c000 : 0x28000) : (alt ? 0x38000 : 0x3c000);
    int wide = cols <= 36 ? 2 : 1; p += std::max(0, (W - cols * 8 * wide) / 2);
    for (int x = 0; x < cols; x++) {
        uint32_t m = (at + uint32_t(x)) & mask;
        int R = m_ram[red + m], G = m_ram[green + m], B = m_ram[blue + m];
        for (int b = 7; b >= 0; b--) {
            uint32_t c = 0xff000000u | (R >> b & 1 ? 0xff0000u : 0) | (G >> b & 1 ? 0xff00u : 0) | (B >> b & 1 ? 0xffu : 0);
            for (int i = 0; i < wide; i++) *p++ = c;
        }
    }
}

void CamputersLynxCore::frame()
{
    typing();
    if (m_s.running < 1000) m_s.running++;
    if (m_s.writing < 1000) m_s.writing++;
    for (int l = 0; l < LINES; l++) {
        if (l < H) line(l);
        // the 6845's vertical sync and the ESC key pull the interrupt line
        bool irq = (l >= 284 && l < 300) || (m_kb != 128 && row(0) & 0x40);
        m_s.cycles += clock() / 50 / LINES;
        uint64_t t0 = m_cpu.cyc;
        while (double(m_cpu.cyc - t0) < m_s.cycles) { if (irq) z80_gen_int(&m_cpu, 0xff); else m_cpu.int_pending = 0; z80_step(&m_cpu); }
        m_s.cycles -= double(m_cpu.cyc - t0);
    }
    audioTo(m_cpu.cyc);
}

void CamputersLynxCore::runFrame()
{
    frame();
    if (!m_fast) return;
    auto t0 = std::chrono::steady_clock::now();
    size_t keep = m_audio.size();
    while ((m_s.running < 3 || m_s.writing < 3) && std::chrono::steady_clock::now() - t0 < std::chrono::milliseconds(12)) frame();
    m_audio.resize(std::min(keep, m_audio.size()));
}

size_t CamputersLynxCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

// ---- save states (the tapes themselves aren't in them) ----
bool CamputersLynxCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'L', 'Y', 'X', uint8_t(m_kb) });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(&m_cpu, sizeof(m_cpu)); put(&m_s, sizeof(m_s)); put(m_ram.data(), m_ram.size());
    return true;
}
bool CamputersLynxCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_cpu) + sizeof(m_s) + m_ram.size() || std::memcmp(in.data(), "LYX", 3) || in[3] != m_kb) return false;
    size_t p = 4;
    auto get = [&](void* q, size_t n) { std::memcpy(q, &in[p], n); p += n; };
    uint8_t keys[10]; std::memcpy(keys, m_s.keys, 10);
    get(&m_cpu, sizeof(m_cpu)); wire(m_cpu, this); get(&m_s, sizeof(m_s)); get(m_ram.data(), m_ram.size());
    std::memcpy(m_s.keys, keys, 10);
    banks(); m_audio.clear();
    return true;
}
