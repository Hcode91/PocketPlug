// PocketPlug - Luxor ABC 80. See abc80.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "abc80.h"
#include <chrono>

namespace {
constexpr double CLOCK = 11980800.0 / 4;
constexpr int LINE = 192;                       // CPU cycles
constexpr double TICKS = double(TapeWave::UNIT) / CLOCK;
constexpr int OVER = 4;                         // the sound chip is run at this many times the output rate
enum { K5_DH = 2, K5_LINE_END = 4, K5_ROW_START = 8, K2_DV = 2, K2_FRAME_END = 4, K2_FRAME_RESET = 8 };
enum { BOFA = 0xfe1c, EOFA = 0xfe1e, HEAD = 0xfe20 };
const uint8_t kFont[96][9] = {
#include "font.inc"
};
uint8_t busR(void* c, uint16_t a) { return static_cast<Abc80Core*>(c)->read(a); }
void busW(void* c, uint16_t a, uint8_t d) { static_cast<Abc80Core*>(c)->write(a, d); }
uint8_t ioR(z80* z, uint8_t p) { return static_cast<Abc80Core*>(z->userdata)->in(p); }
void ioW(z80* z, uint8_t p, uint8_t d) { static_cast<Abc80Core*>(z->userdata)->out(p, d); }
}

Abc80Core::Abc80Core() : m_frame(W * H, 0xff000000)
{
    z80_init(&m_cpu);
    m_cpu.read_byte = busR; m_cpu.write_byte = busW; m_cpu.port_in = ioR; m_cpu.port_out = ioW; m_cpu.userdata = this;
    m_csg.setParts({ 47e3, 330e3, 390e-12, 47e3, 10e-6, 2.2e3, 33e3, 10e3, 10e-9, 100e3, 1e-6, 220e3, 0.1e-6, 330e3 }, 44100.0 * OVER);
    m_s.running = m_s.writing = 1000;
}

bool Abc80Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    auto find = [&](const char* n, size_t size) -> const std::vector<uint8_t>* {
        for (auto& r : roms) if (r.name == n && r.data.size() == size) return &r.data;
        return nullptr;
    };
    // the three versions of BASIC, the usual one first
    static const char* const sets[3][4] = { { "za3506_9913.a5", "za3507_9913.a3", "za3508_9913.a4", "za3509_9913.a2" },
        { "za3506_9913.a5", "za3507_9913.a3", "za3508_9913.a4", "za3509_10042.a2" }, { "za3506_11273.a5", "za3507_11273.a3", "za3508_11273.a4", "za3509_11273.a2" } };
    m_rom.clear();
    for (auto& set : sets) {
        std::vector<uint8_t> all;
        for (auto n : set) if (auto p = find(n, 0x1000)) all.insert(all.end(), p->begin(), p->end());
        if (all.size() == 0x4000) { m_rom = all; break; }
    }
    if (m_rom.empty()) { error = "Missing the BASIC ROMs (za3506_9913.a5 ... from the abc80 zip)"; return false; }
    struct { const char* n; size_t size; std::vector<uint8_t>* to; } proms[4] = { { "abc80_11.k5", 0x100, &m_hsync }, { "abc80_21.k2", 0x200, &m_vsync }, { "abc80_12.j3", 0x100, &m_attr }, { "abc80_22.k1", 0x200, &m_line } };
    for (auto& p : proms) { auto f = find(p.n, p.size); if (!f) { error = std::string("Missing ") + p.n + " (from the abc80 zip)"; return false; } *p.to = *f; }
    if (auto p = find("abcdos.3d", 0x1000)) m_dos = *p;
    if (auto p = find("sn74s263", 0xa00)) m_chars = *p;
    else {
        m_chars.assign(0x500, 0);
        for (int c = 0; c < 96; c++) for (int y = 0; y < 9; y++) m_chars[size_t((c + 32) * 10 + y)] = uint8_t(kFont[c][y] << 2);
    }
    std::memset(m_s.ram, 0, sizeof(m_s.ram)); std::memset(m_s.vram, 0x20, sizeof(m_s.vram));
    reset();
    return true;
}

void Abc80Core::reset()
{
    z80_init(&m_cpu);
    m_cpu.read_byte = busR; m_cpu.write_byte = busW; m_cpu.port_in = ioR; m_cpu.port_out = ioW; m_cpu.userdata = this;
    m_s.pio = Pio();
    m_s.pio.mode[0] = m_s.pio.mode[1] = 1;
    m_s.card = Card(); m_s.card.status = 0xbe;
    m_s.tapeLatch = 1; m_s.motorOn = 0; m_s.tapeAt = m_s.outAt = 0; m_s.strobe = m_s.held = 0;
    m_csg.enable(1);
    m_type.clear(); m_s.typeWhat = 0;
}

// ---- memory and ports ----
uint8_t Abc80Core::read(uint16_t a) const
{
    if (a < 0x4000) return m_rom[a];
    if (a >= 0xc000 || (m_more && a >= 0x8000)) return m_s.ram[a & 0x7fff];
    if (a >= 0x7c00 && a < 0x8000) return m_s.vram[a & 0x3ff];
    if (a >= 0x6000 && a < 0x7000 && !m_dos.empty()) return m_dos[a & 0xfff];
    return 0xff;
}
void Abc80Core::write(uint16_t a, uint8_t d)
{
    if (a >= 0xc000 || (m_more && a >= 0x8000)) m_s.ram[a & 0x7fff] = d;
    else if (a >= 0x7c00 && a < 0x8000) m_s.vram[a & 0x3ff] = d;
}

uint8_t Abc80Core::in(uint8_t p)
{
    p &= 0xf7;
    if ((p & 0x10) == 0) {
        if ((p & 7) == 0) return cardIn();
        if ((p & 7) == 1) return m_s.card.selected ? uint8_t((m_s.card.status & 0xfe) | m_s.card.rdy) : 0xff;
        return 0xff;
    }
    int port = p >> 1 & 1;
    if (p & 1) return 0xff;
    Pio& o = m_s.pio;
    uint8_t v;
    if (port) { tapeTo(m_cpu.cyc); v = uint8_t(0x07 | m_s.tapeLatch << 7); }
    else v = uint8_t(m_s.key | m_s.strobe << 7);
    if (o.mode[port] == 3) return uint8_t((v & o.dir[port]) | (o.out[port] & ~o.dir[port]));
    return o.mode[port] == 0 ? o.out[port] : v;
}

void Abc80Core::out(uint8_t p, uint8_t d)
{
    p &= 0xf7;
    if (p & 0x10) { pioWrite(p >> 1 & 1, p & 1, d); return; }
    Card& c = m_s.card;
    switch (p & 7) {
    case 0: cardOut(d); break;
    case 1: c.selected = d == 0x2d && !m_dos.empty(); break;
    case 2: if (c.selected) cardStart(); break;
    case 4: if (c.selected) { c.status = 0xbe; c.rdy = 0; c.phase = 0; c.data = 0; } break;
    case 6:
        m_csg.s.vcoVolts = d & 2 ? 2.5 : 0; m_csg.s.vcoMode = d >> 2 & 1;
        m_csg.s.mixer = uint8_t((d >> 4 & 1) | (d >> 3 & 1) << 1 | (d >> 5 & 1) << 2);
        m_csg.s.envelope = uint8_t((d >> 7 & 1) | (d >> 6 & 1) << 1);
        m_csg.enable(!(d & 1));
        break;
    }
}

// ---- the PIO ----
void Abc80Core::pioWrite(int port, bool control, uint8_t d)
{
    Pio& o = m_s.pio;
    if (!control) {
        o.out[port] = d;
        if (port == 0) return;
        // tape: motor, signal; a 1 on the signal clears the latch
        tapeTo(m_cpu.cyc);
        uint8_t pins = uint8_t(d | o.dir[1]);
        motor(!(o.dir[1] & 0x20) && (d & 0x20));
        int level = pins >> 6 & 1;
        if (level != m_s.tapeOut) {
            m_s.tapeOut = uint8_t(level);
            if (m_s.motorOn) m_session.push_back(uint32_t(double(m_cpu.cyc - m_s.outAt) * TICKS));
            m_s.outAt = m_cpu.cyc;
        }
        if (d & 0x40) { m_s.tapeLatch = 1; pioInput(1, 0x87); }
        return;
    }
    if (o.next[port] == 1) { o.dir[port] = d; o.next[port] = 0; pioCheck(port); return; }
    if (o.next[port] == 2) { o.mask[port] = d; o.next[port] = 0; o.match[port] = 0; pioCheck(port); return; }
    if (!(d & 1)) o.vector[port] = d;
    else if ((d & 15) == 15) { o.mode[port] = d >> 6; if (o.mode[port] == 3) o.next[port] = 1; else o.dir[port] = o.mode[port] == 1 ? 0xff : 0; }
    else if ((d & 15) == 7) { o.ctrl[port] = uint8_t(d & 0xf0); if (d & 0x10) { o.next[port] = 2; o.pending[port] = 0; } }
    else if ((d & 15) == 3) o.ctrl[port] = uint8_t((o.ctrl[port] & 0x70) | (d & 0x80));
    pioInt();
}
void Abc80Core::pioInput(int port, uint8_t v) { m_s.pio.in[port] = v; pioCheck(port); }
void Abc80Core::pioCheck(int port)
{
    Pio& o = m_s.pio;
    if (o.mode[port] != 3) return;
    uint8_t use = uint8_t(~o.mask[port] & o.dir[port]);
    uint8_t v = uint8_t(o.ctrl[port] & 0x20 ? o.in[port] : ~o.in[port]) & use;      // the bits that are as wanted
    bool m = use && (o.ctrl[port] & 0x40 ? v == use : v != 0);
    if (m && !o.match[port] && !o.next[port]) (o.service[port] ? o.late : o.pending)[port] = 1;
    if (!m) o.late[port] = 0;
    o.match[port] = m;
    pioInt();
}
void Abc80Core::pioInt()
{
    Pio& o = m_s.pio;
    m_cpu.int_pending = 0;
    for (int p = 0; p < 2; p++) {
        if (o.service[p]) return;
        if (o.pending[p] && (o.ctrl[p] & 0x80)) { z80_gen_int(&m_cpu, o.vector[p]); return; }
    }
}

// ---- keyboard ----
void Abc80Core::keyEvent(int code, bool down)
{
    if (code == 200) { if (down) { z80_gen_nmi(&m_cpu); reset(); } return; }
    if (code <= 0 || code > 127) return;
    if (down) { m_s.key = uint8_t(code); m_s.held = uint8_t(code); m_s.keyFrames = 0; m_s.strobe = 1; m_s.pio.match[0] = 0; pioInput(0, uint8_t(code | 0x80)); }
    else if (m_s.held == code) m_s.held = 0;
}

// ---- tape ----
void Abc80Core::motor(bool on)
{
    if (on == bool(m_s.motorOn)) return;
    m_s.motorOn = on; m_s.tapeAt = m_s.outAt = m_cpu.cyc;
    if (on) { m_session.clear(); return; }
    // was it writing? When it reads, the signal only has short pulses that clear the latch
    if (m_session.size() < 200) return;
    std::vector<uint32_t> v(m_session.begin(), m_session.end());
    std::sort(v.begin(), v.end());
    if (v[v.size() / 8] < 1000) return;
    TapeWave& t = m_tape[1];
    t.silence(TapeWave::UNIT);
    for (uint32_t l : m_session) t.add(l);
    t.dirty = true; m_s.writing = 0;
}
void Abc80Core::tapeTo(uint64_t now)
{
    if (!m_s.motorOn) return;
    const TapeWave& t = m_tape[m_s.deck]; TapeHead& h = m_s.head[m_s.deck];
    if (t.empty()) { m_s.tapeAt = now; return; }
    m_s.running = 0;
    uint32_t before = h.at;
    h.move(t, uint32_t(double(now - m_s.tapeAt) * TICKS + 0.5));
    m_s.tapeAt = now;
    if (h.at != before && m_s.tapeLatch) { m_s.tapeLatch = 0; pioInput(1, 0x07); }
}

// ---- the disk drive ----
void Abc80Core::cardStart()
{
    Card& c = m_s.card;
    c.status = 0x7c; c.rdy = 1; c.phase = 1; c.at = 0;
}
uint8_t* Abc80Core::sector(int& error)
{
    Card& c = m_s.card;
    int d = c.k[1] & 7;
    error = 0;
    if (d > 1 || m_disk[d].empty()) { error = 0x80; return nullptr; }
    size_t n = size_t(c.k[2] << 3 | c.k[3] >> 5) * 256;
    if (n + 256 > m_disk[d].size()) { error = 0x02; return nullptr; }
    c.busy = 6 + d;
    return &m_disk[d][n];
}
// one command after another, as the bits of the first byte ask: 1 read, 2 to the computer, 4 from it, 8 write, 16 format
void Abc80Core::cardNext()
{
    Card& c = m_s.card;
    uint8_t* b = c.buf[(c.k[1] >> 6) & 3];
    int err = 0;
    while (c.op < 5) {
        int bit = 1 << c.op++;
        if (!(c.k[0] & bit)) continue;
        if (bit == 1) { if (auto s = sector(err)) std::memcpy(b, s, 256); }
        else if (bit == 2) { c.status = 0x3a; c.rdy = 1; c.phase = 2; c.at = 0; return; }
        else if (bit == 4) { c.status = 0x7a; c.rdy = 1; c.phase = 3; c.at = 0; return; }
        else if (bit == 8) {
            int d = c.k[1] & 7;
            if (auto s = sector(err)) { if (m_locked[d & 1]) err = 0x40; else { std::memcpy(s, b, 256); m_dirty[d & 1] = true; } }
        } else {
            int d = c.k[1] & 7, what = c.k[1] & 0xf8;
            if (d > 1 || m_disk[d].empty()) err = 0x80;
            else if (what == 0x08 || what == 0xb8) {
                if (m_locked[d]) err = 0x40;
                else for (int t = c.k[2]; t <= c.k[3]; t++) for (size_t i = size_t(t) * 2048; i < size_t(t + 1) * 2048 && i < m_disk[d].size(); i++) { m_disk[d][i] = 0xe5; m_dirty[d] = true; }
            }
        }
        if (err) break;
    }
    c.phase = 0; c.rdy = 0; c.data = uint8_t(err);
    c.status = err ? 0xb6 : 0xbe;
}
void Abc80Core::cardOut(uint8_t d)
{
    Card& c = m_s.card;
    if (!c.selected) return;
    if (c.phase == 1) { c.k[c.at++] = d; if (c.at == 4) { c.op = 0; c.status = 0x7e; c.rdy = 0; cardNext(); } }
    else if (c.phase == 3) { c.buf[c.k[1] >> 6 & 3][c.at++] = d; if (c.at == 256) cardNext(); }
}
uint8_t Abc80Core::cardIn()
{
    Card& c = m_s.card;
    if (!c.selected) return 0xff;
    if (c.phase == 2) { uint8_t v = c.buf[c.k[1] >> 6 & 3][c.at++]; if (c.at == 256) cardNext(); return v; }
    return c.data;
}

// ---- media ----
namespace {
// the drive's program spreads the eight 256-byte sectors of a track over its sixteen of 128
bool fromImd(const std::vector<uint8_t>& d, std::vector<uint8_t>& o)
{
    size_t p = 0;
    while (p < d.size() && d[p] != 0x1a) p++;
    if (p++ >= d.size()) return false;
    std::vector<uint8_t> raw(40 * 16 * 128, 0xe5);
    while (p + 5 <= d.size()) {
        int cyl = d[p + 1], head = d[p + 2], n = d[p + 3], size = d[p + 4]; p += 5;
        if (p + size_t(n) > d.size() || size) return false;
        std::vector<int> id(d.begin() + long(p), d.begin() + long(p) + n); p += size_t(n);
        if (head & 0x80) p += size_t(n);
        if (head & 0x40) p += size_t(n);
        for (int i = 0; i < n && p < d.size(); i++) {
            int type = d[p++]; size_t len = type == 0 ? 0 : type & 1 ? 128 : 1;
            if (p + len > d.size()) return false;
            if (type && !(head & 1) && cyl < 40 && id[size_t(i)] >= 1 && id[size_t(i)] <= 16) {
                uint8_t* s = &raw[size_t((cyl * 16 + id[size_t(i)] - 1) * 128)];
                if (type & 1) std::memcpy(s, &d[p], 128); else std::memset(s, d[p], 128);
            }
            p += len;
        }
    }
    o.assign(raw.size(), 0);
    for (int t = 0; t < 40; t++) for (int s = 0; s < 8; s++) {
        int q = ((s & 1 ? s + 4 : s) * 2) & 15;
        std::memcpy(&o[size_t((t * 8 + s) * 256)], &raw[size_t((t * 16 + q) * 128)], 256);
    }
    return true;
}
// the first BASIC program in the directory, or else the first file
std::string firstProgram(const std::vector<uint8_t>& d)
{
    std::string any;
    for (size_t s = 16; s < 24; s++) for (size_t e = s * 256; e + 16 <= (s + 1) * 256 && e + 16 <= d.size(); e += 16) {
        std::string n, x; bool good = d[e + 4] > 32 && d[e + 4] < 127;
        for (size_t i = e + 4; i < e + 15; i++) { if (d[i] < 32 || d[i] > 126) good = false; else if (d[i] != 32) (i < e + 12 ? n : x) += char(d[i]); }
        if (!good) continue;
        if (x == "BAC") return n;
        if (any.empty() && (x == "" || x == "B" || x == "BAS" || x == "ABS")) any = x.empty() ? n : n + "." + x;
    }
    return any;
}
}

bool Abc80Core::program(const std::vector<uint8_t>& d)
{
    m_bac.clear(); m_text.clear();
    size_t text = 0;
    for (uint8_t c : d) if ((c >= 32 && c < 127) || c == 10 || c == 13) text++;
    if (text == d.size() || (d.size() > 40 && text * 100 > d.size() * 99)) {
        for (uint8_t c : d) { if (c == 26) break; if (c == 10 || c == 13) { if (!m_text.empty() && m_text.back() != 13) m_text += char(13); } else if (c >= 32 && c < 127) m_text += char(c); }
        if (!m_text.empty() && m_text.back() != 13) m_text += char(13);
        return m_text.size() > 4 && m_text[0] >= '0' && m_text[0] <= '9';
    }
    bool done = false;
    for (size_t b = 0; !done && b < d.size(); b += 253) for (size_t p = b ? 0 : 1; p < 253 && b + p < d.size();) {
        size_t n = d[b + p];
        if (n == 0) break;
        if (n == 1) { done = true; break; }
        if (p + n > 253 || b + p + n > d.size()) return false;
        m_bac.insert(m_bac.end(), d.begin() + long(b + p), d.begin() + long(b + p + n));
        p += n;
    }
    return done && m_bac.size() > 4;
}

bool Abc80Core::mediaInsert(int drive, const std::string& path, std::string& error)
{
    auto d = TapeWave::file(path);
    if (drive == 1) {
        m_tape[1].clear(); m_s.head[1].rewind();
        return path.empty() || d.empty() || m_tape[1].fromWav(d, error);
    }
    if (drive != 0 && drive != 2 && drive != 4) { error = "No such drive"; return false; }
    bool blank = path.empty();
    if (d.empty() && !blank) { error = "The file couldn't be read"; return false; }
    size_t dot = path.find_last_of('.'); std::string ext = dot == std::string::npos ? "" : path.substr(dot + 1);
    for (char& c : ext) c = char(std::tolower(c));
    int unit = drive == 4;
    m_run.clear(); m_bac.clear(); m_text.clear();
    if (blank || ext == "dsk" || ext == "img" || ext == "imd") {
        if (m_dos.empty()) { error = "Disks need the abc_fd2 zip: it holds ABC-DOS"; return false; }
        std::vector<uint8_t> img;
        if (blank) img.assign(320 * 256, 0xe5);
        else if (d.size() > 4 && !std::memcmp(d.data(), "IMD ", 4)) { if (!fromImd(d, img)) { error = "Only disks of the ABC 80's own kinds work"; return false; } }
        else if (d.size() == 81920 || d.size() == 163840) img = d;
        else { error = "Only disks of 80 and 160 KB work"; return false; }
        m_disk[unit] = img; m_dirty[unit] = false;
        if (drive == 0) { m_run = firstProgram(img); if (!m_run.empty()) m_run = "RUN " + m_run + "\r"; }
    } else if (TapeWave::isWav(d)) {
        if (!m_tape[0].fromWav(d, error)) return false;
        m_s.head[0].rewind(); m_s.deck = 0;
        m_run = "RUN CAS:\r";
    } else if (!program(d)) { error = "Not an ABC 80 program, tape or disk"; return false; }
    if (drive == 0 && !m_quiet) start();
    return true;
}
bool Abc80Core::mediaSave(int drive, const std::string& path)
{
    if (drive == 1) return m_tape[1].dirty && m_s.writing > 50 && m_tape[1].toWav(path);
    int unit = drive == 4;
    if (!m_dirty[unit] || m_disk[unit].empty() || m_s.card.phase) return false;
    std::ofstream f(path, std::ios::binary);
    f.write(reinterpret_cast<const char*>(m_disk[unit].data()), long(m_disk[unit].size()));
    if (!f.good()) return false;
    m_dirty[unit] = false;
    return true;
}
void Abc80Core::mediaEject(int drive)
{
    if (drive == 1) { m_tape[1].clear(); m_s.head[1].rewind(); }
    else if (drive == 4) m_disk[1].clear();
    else { m_disk[0].clear(); m_tape[0].clear(); m_s.head[0].rewind(); m_bac.clear(); m_text.clear(); m_run.clear(); }
}
int Abc80Core::mediaActivity()
{
    int b = m_s.card.busy;
    return (m_s.running < 25 ? 1 : 0) | (m_s.writing < 50 ? 2 : 0) | (b > 0 ? 4 : 0) | m_s.head[m_s.deck].percent(m_tape[m_s.deck]) << 8;
}

void Abc80Core::setOption(int id, int value)
{
    if (id == 1) start();
    else if (id == 2) m_s.deck = uint8_t(value & 1);
    else if (id == 3) m_s.head[m_s.deck].rewind();
    else if (id == 5) m_fast = value != 0;
    else if (id == 6) m_quiet = value != 0;
    else if (id == 7) m_more = value != 0;
}

void Abc80Core::start()
{
    std::memset(m_s.ram, 0, sizeof(m_s.ram));
    reset();
    m_s.deck = 0; m_s.head[0].rewind();
    m_s.typeWhat = 1; m_s.typeWait = 60;
}

// a key each time the last has been let go
void Abc80Core::typing()
{
    if (m_s.typeWhat == 1) {
        if (m_s.typeWait-- > 0) return;
        m_s.typeWhat = 0;
        if (!m_bac.empty()) {
            int a = read(BOFA) | read(BOFA + 1) << 8;
            for (uint8_t b : m_bac) write(uint16_t(a++), b);
            write(uint16_t(a), 1);
            write(EOFA, uint8_t(a)); write(EOFA + 1, uint8_t(a >> 8)); a++;
            write(HEAD, uint8_t(a)); write(HEAD + 1, uint8_t(a >> 8));
            m_type = "RUN\r";
        } else m_type = m_text.empty() ? m_run : m_text + "RUN\r";
    }
    if (m_type.empty() || m_s.held || m_s.strobe) return;
    if (m_s.keyFrames < 1) return;
    int k = uint8_t(m_type[0]); m_type.erase(0, 1);
    keyEvent(k, true); keyEvent(k, false);
}

// ---- picture ----
void Abc80Core::character(int y, int sx, bool dv)
{
    uint8_t h = m_hsync[size_t(sx)];
    if (h & K5_LINE_END) { m_s.c = 0; m_s.mode = 0; }
    int l = m_line[size_t(y)] & 15;
    int a = m_s.c >> 3 & 7, b = (m_s.r >> 1 & 12) | (m_s.r >> 3 & 3);
    int next = (m_s.r & 7) << 7 | ((a + b) & 15) << 3 | (m_s.c & 7);
    uint8_t v = m_s.latch, at = m_attr[size_t((h & K5_DH && dv ? 0x80 : 0) | (v & 0x7f))];
    bool j = at & 2, k = at & 4;
    if (!j && k) m_s.mode = 0; else if (j && !k) m_s.mode = 1; else if (j && k) m_s.mode ^= 1;
    uint8_t d = 0;
    if (m_s.mode && (at & 8)) {
        int row = l < 3 ? 0 : l < 7 ? 1 : 2;
        int left = v >> (row * 2) & 1, right = row == 2 ? v >> 6 & 1 : v >> (row * 2 + 1) & 1;
        d = uint8_t((left ? 0xe0 : 0) | (right ? 0x1c : 0));
    } else if (l <= 8) d = m_chars[size_t((v & 0x7f) * 10 + l)];
    if (!(at & 1)) d = 0;
    else if ((v & 0x80) && m_s.blink) d = uint8_t(~d);
    int x = sx * 6 - VX, yy = y - VY;
    if (yy >= 0 && yy < H) for (int i = 0; i < 6; i++) if (x + i >= 0 && x + i < W) m_frame[size_t(yy * W + x + i)] = d & 0x80 >> i ? 0xffe8ecf0 : 0xff000000;
    m_s.latch = m_s.vram[next];
    if (h & K5_ROW_START) m_s.c = (m_s.c + 1) & 63;
}
void Abc80Core::drawLine(int y)
{
    uint8_t v = m_vsync[size_t(y)];
    if (!(v & K2_FRAME_RESET)) m_s.r = 0;
    for (int sx = 0; sx < COLS; sx++) character(y, sx, v & K2_DV);
    if (v & K2_FRAME_END) m_s.r = (m_s.r + 1) & 31;
}

// ---- time ----
void Abc80Core::frame()
{
    m_s.running = std::min(m_s.running + 1, 1000); m_s.writing = std::min(m_s.writing + 1, 1000);
    if (m_s.card.busy > 0) m_s.card.busy--;
    // the keyboard's strobe: as long as the key is down, three frames at least
    if (m_s.strobe && !m_s.held && m_s.keyFrames >= 3) { m_s.strobe = 0; m_s.keyFrames = 0; pioInput(0, m_s.key); }
    m_s.keyFrames++;
    typing();
    if (++m_s.frames % 16 == 0) m_s.blink ^= 1;
    for (int y = 0; y < LINES; y++) {
        if (y == 0) z80_gen_nmi(&m_cpu);
        drawLine(y);
        m_s.cycles += LINE;
        while (m_s.cycles > 0) {
            unsigned long t = m_cpu.cyc;
            bool reti = read(m_cpu.pc) == 0xed && read(uint16_t(m_cpu.pc + 1)) == 0x4d;
            bool ask = m_cpu.int_pending;
            z80_step(&m_cpu);
            if (ask && !m_cpu.int_pending) for (int p = 0; p < 2; p++) if (m_s.pio.pending[p] && (m_s.pio.ctrl[p] & 0x80)) { m_s.pio.pending[p] = 0; m_s.pio.service[p] = 1; break; }
            if (reti) { for (int p = 0; p < 2; p++) if (m_s.pio.service[p]) { m_s.pio.service[p] = 0; if (m_s.pio.late[p]) m_s.pio.pending[p] = 1; m_s.pio.late[p] = 0; break; } pioInt(); }   // what came meanwhile and is still there counts
            m_s.cycles -= double(m_cpu.cyc - t);
            if (m_s.motorOn) tapeTo(m_cpu.cyc);
        }
        for (m_s.sample += 44100.0 * LINE / CLOCK; m_s.sample >= 1; m_s.sample -= 1) {
            double v = 0;
            for (int i = 0; i < OVER; i++) v += m_csg.next();
            float x = float(v / OVER * 14000), o = x - m_hpIn + 0.997f * m_hpOut;
            m_hpIn = x; m_hpOut = o;
            if (m_audio.size() < 44100) m_audio.push_back(int16_t(std::max(-32767.f, std::min(32767.f, o))));
        }
    }
}

void Abc80Core::runFrame()
{
    frame();
    if (!m_fast) return;
    // while a tape runs or a program is typed in, as many as fit in most of a frame
    auto t0 = std::chrono::steady_clock::now();
    size_t keep = m_audio.size();
    while ((m_s.motorOn || m_type.size() > 40) && std::chrono::steady_clock::now() - t0 < std::chrono::milliseconds(12)) frame();
    m_audio.resize(std::min(keep, m_audio.size()));
}

size_t Abc80Core::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

// ---- save states: with the disks, without the tapes ----
bool Abc80Core::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'A', 'B', 'C', '8' });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(&m_cpu, sizeof(m_cpu)); put(&m_s, sizeof(m_s)); put(&m_csg.s, sizeof(m_csg.s));
    for (auto& d : m_disk) { uint32_t n = uint32_t(d.size()); put(&n, 4); put(d.data(), n); }
    return true;
}
bool Abc80Core::loadState(const std::vector<uint8_t>& in)
{
    size_t p = 4, fixed = sizeof(m_cpu) + sizeof(m_s) + sizeof(m_csg.s);
    if (in.size() < p + fixed + 8 || std::memcmp(in.data(), "ABC8", 4)) return false;
    auto get = [&](void* q, size_t n) { std::memcpy(q, &in[p], n); p += n; };
    z80 was = m_cpu;
    get(&m_cpu, sizeof(m_cpu)); get(&m_s, sizeof(m_s)); get(&m_csg.s, sizeof(m_csg.s));
    m_cpu.read_byte = was.read_byte; m_cpu.write_byte = was.write_byte; m_cpu.port_in = was.port_in; m_cpu.port_out = was.port_out; m_cpu.userdata = this;
    for (int i = 0; i < 2; i++) {
        uint32_t n; if (p + 4 > in.size()) return false;
        get(&n, 4); if (n > in.size() - p) return false;
        std::vector<uint8_t> d(in.begin() + long(p), in.begin() + long(p) + long(n)); p += n;
        if (d != m_disk[i]) { m_disk[i] = d; m_dirty[i] = n > 0; }
    }
    m_type.clear(); m_audio.clear(); m_session.clear(); m_s.held = 0;
    return true;
}
