// PocketPlug - Enterprise 64 and 128. See ep128.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "ep128.h"
#include <algorithm>
#include <fstream>
#include <iterator>

namespace {
uint8_t busR(void* c, uint16_t a) { return static_cast<EnterpriseCore*>(c)->read(a); }
void busW(void* c, uint16_t a, uint8_t d) { static_cast<EnterpriseCore*>(c)->write(a, d); }
uint8_t ioR(z80* z, uint8_t p) { return static_cast<EnterpriseCore*>(z->userdata)->in(p); }
void ioW(z80* z, uint8_t p, uint8_t d) { static_cast<EnterpriseCore*>(z->userdata)->out(p, d); }
void wire(z80& z, EnterpriseCore* c) { z.read_byte = busR; z.write_byte = busW; z.port_in = ioR; z.port_out = ioW; z.userdata = c; }
}

bool EnterpriseCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (auto& r : roms) {
        if (r.data.empty()) continue;
        const std::string& n = r.name;
        if (n == "9256ds-0019_enter08-45-a.u2" || n == "9256ds-0038_enter05-23-a.u2") { if ((n[7] == '0' && n[8] == '0' && n[9] == '1') == m_big || m_exos.empty()) m_exos = r.data; }
        else if (n == "9128ds-0237_enter08-46-a.u1") m_basic = r.data;
        else if (n == "exdos13.rom") m_exdos = r.data;
        else m_cart = r.data;
    }
    if (m_exos.size() != 0x8000) { error = m_big ? "Missing 9256ds-0019_enter08-45-a.u2 (from ep128.zip)" : "Missing 9256ds-0038_enter05-23-a.u2 (from ep64.zip)"; return false; }
    for (auto* v : { &m_basic, &m_cart }) { if (v->size() > 0x10000) { error = "An Enterprise cartridge has at most 64 KB"; return false; } v->resize((v->size() + 0x3fff) & ~size_t(0x3fff), 0xff); }
    if (!m_exdos.empty()) m_exdos.resize(0x8000, 0xff);
    std::fill(std::begin(m_none), std::end(m_none), uint8_t(0xff));
    // three bits of red and green, two of blue, through resistors
    auto lvl = [](int a, int b, int c) { double s = 1 / 100.0 + 1 / 220.0 + 1 / 470.0; return int((a / 100.0 + b / 220.0 + c / 470.0) / s * 255 + 0.5); };
    auto lv2 = [](int a, int b) { double s = 1 / 82.0 + 1 / 220.0; return int((a / 82.0 + b / 220.0) / s * 255 + 0.5); };
    for (int i = 0; i < 256; i++) m_pal[i] = 0xff000000u | uint32_t(lvl(i & 1, i >> 3 & 1, i >> 6 & 1)) << 16 | uint32_t(lvl(i >> 1 & 1, i >> 4 & 1, i >> 7 & 1)) << 8 | uint32_t(lv2(i >> 2 & 1, i >> 5 & 1));
    m_fdc.perByte = 128;
    reset();
    return true;
}

void EnterpriseCore::reset()
{
    uint8_t keys[10]; std::memcpy(keys, m_s.keys, 10);
    m_s = State(); std::memcpy(m_s.keys, keys, 10);
    m_s.lph = 0xf0; m_s.p4 = m_s.p5 = m_s.p7 = m_s.pv = 1;
    std::fill(m_ram.begin(), m_ram.end(), uint8_t(0));
    m_fdc.reset(); m_fdc.disk = nullptr;
    z80_init(&m_cpu); wire(m_cpu, this);
    for (int i = 0; i < 4; i++) map(i);
}

// ---- memory ----
void EnterpriseCore::map(int i)
{
    int s = m_s.seg[i];
    m_wpage[i] = nullptr; m_page[i] = m_none;
    const std::vector<uint8_t>& c = m_cart.empty() ? m_basic : m_cart;
    if (s < 2) m_page[i] = &m_exos[size_t(s) * 0x4000];
    else if (s >= 4 && s < 8 && size_t(s - 3) * 0x4000 <= c.size()) m_page[i] = &c[size_t(s - 4) * 0x4000];
    else if (s >= 0x20 && s < 0x22 && !m_exdos.empty()) m_page[i] = &m_exdos[size_t(s - 0x20) * 0x4000];
    else if (s >= (m_more ? 0xe0 : m_big ? 0xf8 : 0xfc)) {
        // in blocks of 64 KB from the top down
        size_t block = size_t(0xff - s) / 4, at = block * 0x10000 + size_t(s & 3) * 0x4000;
        m_page[i] = m_wpage[i] = &m_ram[at];
    }
}

void EnterpriseCore::keyEvent(int code, bool down)
{
    if (code < 0 || code >= 80) return;
    uint8_t b = uint8_t(1 << (code & 7));
    if (down) m_s.keys[code >> 3] |= b; else m_s.keys[code >> 3] &= uint8_t(~b);
}

uint8_t EnterpriseCore::in(uint8_t p)
{
    if ((p & 0xf8) == 0x10 && !m_exdos.empty()) return m_fdc.read(p & 3);
    if ((p & 0xfb) == 0x18 && !m_exdos.empty()) return uint8_t(m_fdc.s.intrq << 1 | (m_fdc.disk && !m_fdc.disk->empty() && !m_fdc.disk->changed ? 0x40 : 0) | m_fdc.s.drq << 7);
    if (p >= 0xb0 && p < 0xb4) return m_s.seg[p & 3];
    if (p == 0xb4) { soundTo(m_cpu.cyc); return m_s.irqStat; }
    if (p == 0xb5) {
        if (m_s.row > 9) return 0xff;
        uint8_t k = m_s.keys[m_s.row];
        if (m_s.row == 8 && m_s.boot > 150 && m_s.boot % 40 < 6) k |= 0x40;
        if (!m_outside) {
            if (m_s.row == 7) k |= uint8_t((m_in & 1 ? 8 : 0) | (m_in & 2 ? 2 : 0) | (m_in & 4 ? 0x20 : 0) | (m_in & 8 ? 4 : 0));
            if (m_s.row == 8 && m_in & 16) k |= 0x40;
        }
        return uint8_t(~k);
    }
    if (p == 0xb6) {
        // the external joysticks: fire, up, down, left, right on lines 0-4, the second's on 5-9; nobody at the printer
        static const uint8_t bit[5] = { 16, 1, 2, 4, 8 };
        uint32_t j = m_s.row < 5 ? (m_outside ? m_in : 0) : m_in >> 8;
        return uint8_t(0x07 & ~(m_s.row < 10 && j & bit[m_s.row % 5] ? 1 : 0));
    }
    return 0xff;
}

void EnterpriseCore::out(uint8_t p, uint8_t d)
{
    if ((p & 0xf8) == 0x10) { m_fdc.write(p & 3, d); return; }
    if ((p & 0xfb) == 0x18) {
        m_s.disk = d; m_fdc.disk = nullptr;
        for (int i = 0; i < 2; i++) if (d >> i & 1) { m_fdc.disk = &m_disk[i]; m_fdc.drive = i; if (d & 0x40) m_disk[i].changed = false; }
        m_fdc.side = d >> 4 & 1;
        return;
    }
    if (p >= 0x80 && p < 0x90) {
        switch (p & 3) {
        case 0: m_s.bias = d; break;
        case 1: m_s.border = d; break;
        case 2: m_s.lpl = d; break;
        case 3: {
            uint8_t c = (d ^ m_s.lph) & 0xc0; m_s.lph = d;
            if (c) { if (!(d & 0x40)) m_s.flags = 0; else { if (c & 0x40) m_s.flags |= 0x80; if (!(d & 0x80)) m_s.flags |= 0x40; } }
            break;
        }
        }
        return;
    }
    if (p >= 0xa0 && p < 0xb0) {
        soundTo(m_cpu.cyc);
        if (p == 0xa7) for (int i = 0; i < 3; i++) if ((d ^ m_s.reg[7]) >> i & 1) { m_s.tone[i] = 0; m_s.count[i] = (m_s.reg[i * 2] | (m_s.reg[i * 2 + 1] & 15) << 8) + 1; }
        if (p == 0xa7 && (d ^ m_s.reg[7]) & 0x60) m_s.t1k = 0;
        m_s.reg[p & 15] = d;
        return;
    }
    if (p >= 0xb0 && p < 0xb4) { m_s.seg[p & 3] = d; map(p & 3); return; }
    if (p == 0xb4) { soundTo(m_cpu.cyc); m_s.irqOn = d; m_s.irqStat &= uint8_t(~(d & 0xaa)); m_cpu.int_pending = (m_s.irqStat & m_s.irqOn << 1 & 0xaa) != 0; return; }
    if (p == 0xb5) m_s.row = d & 15;
}

// ---- DAVE ----
void EnterpriseCore::irq(uint8_t set, uint8_t flip)
{
    m_s.irqStat ^= flip;
    if (!flip || m_s.irqStat & flip) m_s.irqStat |= set;
    m_cpu.int_pending = (m_s.irqStat & m_s.irqOn << 1 & 0xaa) != 0;
}

// 250 kHz: the tones' counters, the shift registers, the filters, the interrupts
void EnterpriseCore::soundTick()
{
    State& s = m_s; const uint8_t* r = s.reg;
    auto poly = [](uint32_t& v, int n, int tap) { uint32_t b = (v >> (n - 1) ^ v >> (tap - 1)) & 1; v = (v << 1 | b) & ((1u << n) - 1); if (!v) v = 1; };
    static const int len[4] = { 17, 15, 11, 9 }, tap[4] = { 14, 14, 9, 5 };
    int kind = r[6] >> 2 & 3; bool swap = r[6] & 16;
    poly(s.p4, 4, 3); poly(s.p5, 5, 3); poly(s.p7, 7, 6); poly(s.pv, len[kind], tap[kind]);
    bool fall[3], edge[3];
    for (int i = 0; i < 3; i++) {
        uint8_t old = s.tone[i]; edge[i] = false;
        if (r[7] >> i & 1) s.tone[i] = 0;
        else if (--s.count[i] <= 0) {
            s.count[i] = (r[i * 2] | (r[i * 2 + 1] & 15) << 8) + 1; edge[i] = true;
            switch (r[i * 2 + 1] >> 4 & 3) {
            case 0: s.tone[i] ^= 1; break;
            case 1: s.tone[i] = s.p4 & 1; break;
            case 2: s.tone[i] = s.p5 & 1; break;
            case 3: s.tone[i] = swap ? s.pv & 1 : s.p7 & 1; break;
            }
        }
        fall[i] = old && !s.tone[i];
    }
    for (int i = 0; i < 3; i++) if (r[i * 2 + 1] & 0x40 && fall[(i + 1) % 3]) s.tone[i] = 0;
    for (int i = 0; i < 3; i++) s.out[i] = r[i * 2 + 1] & 0x80 ? uint8_t(s.tone[i] ^ s.tone[(i + 2) % 3] ^ 1) : s.tone[i];
    bool clock = r[6] & 3 ? edge[(r[6] & 3) - 1] : false;
    if (++s.t31 >= 4) { s.t31 = 0; if (!(r[6] & 3)) clock = true; }
    if (clock) s.noise = swap ? s.p7 & 1 : s.pv & 1;
    if (r[6] & 0x40 && fall[0]) s.noise = 0;
    if (!(r[6] & 0x20) || fall[2]) s.noiseLp = s.noise;
    s.out[3] = r[6] & 0x80 ? uint8_t(s.noiseLp ^ s.tone[1] ^ 1) : s.noiseLp;
    // the interrupts: 1 kHz, 50 Hz or one of the tones, and each second
    int from = r[7] >> 5 & 3;
    if (from < 2) { if (++s.t1k >= (from ? 2500 : 125)) { s.t1k = 0; irq(2, 1); } }
    else if (edge[from - 2]) { s.irqStat ^= 1; irq(2, 0); }
    if (++s.t1s >= 125000) { s.t1s = 0; irq(8, 4); }
}

void EnterpriseCore::soundTo(uint64_t t)
{
    const double per = 250000.0 / 44100;
    for (; m_s.soundAt + 16 <= t; m_s.soundAt += 16) {
        soundTick();
        const uint8_t* r = m_s.reg; int l = 0, q = 0;
        if (r[7] & 8) l = (r[8] & 63) * 4; else for (int i = 0; i < 4; i++) if (m_s.out[i]) l += r[8 + i] & 63;
        if (r[7] & 16) q = (r[12] & 63) * 4; else for (int i = 0; i < 4; i++) if (m_s.out[i]) q += r[12 + i] & 63;
        m_s.sumL += l; m_s.sumR += q; m_s.n++;
        if ((m_s.pos += 1) < per) continue;
        m_s.pos -= per;
        float v[2] = { float(m_s.sumL / m_s.n) * 90.f, float(m_s.sumR / m_s.n) * 90.f };
        m_s.sumL = m_s.sumR = 0; m_s.n = 0;
        for (int c = 0; c < 2; c++) {
            float o = v[c] - m_hp[c] + 0.995f * m_hp[c + 2]; m_hp[c] = v[c]; m_hp[c + 2] = o;
            if (m_audio.size() < 88200) m_audio.push_back(int16_t(std::clamp(o, -32000.f, 32000.f)));
        }
    }
}

// ---- NICK ----
void EnterpriseCore::two(int pen0, int pen1, uint8_t b, bool wide)
{
    uint32_t c0 = m_pal[pen(pen0)], c1 = m_pal[pen(pen1)];
    for (int i = 7; i >= 0; i--) put(b >> i & 1 ? c1 : c0, wide ? 2 : 1);
}

void EnterpriseCore::pixels(uint8_t b, bool wide, int chr)
{
    const uint8_t* L = m_s.lpt; int k = wide ? 2 : 1, colours = L[1] >> 5 & 3, offs = 0;
    if (L[2] & 0x80) { if (b & 0x80 && !colours) offs |= 2; b &= 0x7f; }
    if (L[2] & 0x40) { if (b & 1 && !colours) offs |= 4; b &= 0xfe; }
    switch (colours) {
    case 0:
        if (chr >= 0) { if (L[3] & 0x40 && chr & 0x80) offs |= 2; if (L[3] & 0x80 && chr & 0x40) offs |= 4; }
        two(offs, offs | 1, b, wide);
        break;
    case 1: for (int i = 0; i < 4; i++, b = uint8_t(b << 1)) put(m_pal[L[8 + ((b >> 7 & 1) | (b >> 2 & 2))]], 2 * k); break;
    case 2: for (int i = 0; i < 2; i++, b = uint8_t(b << 1)) put(m_pal[pen((b >> 7 & 1) | (b >> 2 & 2) | (b >> 3 & 4) | (b << 2 & 8))], 4 * k); break;
    case 3: put(m_pal[b], 8 * k); break;
    }
}

void EnterpriseCore::nickLine()
{
    State& s = m_s; uint8_t* L = s.lpt;
    for (int i = 0; i < 16; i++) L[i] = vram(uint16_t(s.lptAt + i));
    bool virq = L[1] & 0x80;
    if (virq && !(s.irqStat & 0x10)) { s.irqStat |= 0x30; irq(0, 0); } else if (!virq) s.irqStat &= uint8_t(~0x10);
    int mode = L[1] >> 1 & 7; bool vs = mode == 0;
    if (vs && !s.vsync) s.y = 0; else if (s.y < LINES) s.y++;
    s.vsync = vs;
    if (s.left <= 0 || !(L[1] & 0x10)) s.ld1 = uint16_t(L[4] | L[5] << 8);
    if (mode >= 3 && mode <= 5) s.ld2++;
    if (s.left <= 0) { s.ld2 = uint16_t(L[6] | L[7] << 8); s.left = 0x100 - L[0]; }
    m_x = 0;
    if (vs) put(m_pal[0], 1024);
    else {
        int a = L[2] & 63, b = L[3] & 63;
        put(m_pal[s.border], a * 16);
        for (int i = a; i < b; i++) {
            uint8_t c = vram(s.ld1++);
            switch (mode) {
            case 1: pixels(c, false, -1); pixels(vram(s.ld1++), false, -1); break;
            case 2: two(c >> 4, c & 15, vram(s.ld2++), true); break;
            case 3: pixels(vram(uint16_t(s.ld2 << 8 | c)), true, c); break;
            case 4: pixels(vram(uint16_t(s.ld2 << 7 | (c & 127))), true, c); break;
            case 5: pixels(vram(uint16_t(s.ld2 << 6 | (c & 63))), true, c); break;
            case 7: pixels(c, true, -1); break;
            default: put(0xff000000u, 16); break;
            }
        }
        put(m_pal[s.border], 1024);
    }
    int y = s.y - (LINES - H);
    if (y >= 0 && y < H) std::copy_n(&m_line[(1024 - W) / 2], W, &m_frame[size_t(y) * W]);
    s.left--;
    if ((s.left == 0 || s.flags & 0x80) && s.lph & 0x40) {
        if (L[1] & 1 || s.flags & 0x40) s.lptAt = uint16_t(s.lpl << 4 | (s.lph & 15) << 12); else s.lptAt = uint16_t((s.lptAt + 16) & 0xfff0);
    }
    s.flags = uint8_t(s.lph & ~s.lph >> 1 & 0x40);
}

// ---- time ----
void EnterpriseCore::runFrame()
{
    // a key for the title, until the disk runs
    if (m_s.boot) { m_s.boot++; if ((m_fdc.light() && m_fdc.s.cmd >> 5 == 4) || m_s.boot > 1500) { m_s.boot = 0; } }
    for (int l = 0; l < LINES; l++) {
        nickLine();
        m_s.cycles += 256;
        while (m_s.cycles > 0) {
            uint64_t t0 = m_cpu.cyc;
            z80_step(&m_cpu);
            int d = int(m_cpu.cyc - t0);
            m_s.cycles -= d;
            m_fdc.tick(d);
            if (m_cpu.cyc - m_s.soundAt >= 32) soundTo(m_cpu.cyc);
        }
    }
}

size_t EnterpriseCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples & ~size_t(1), m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

// ---- disks ----
bool EnterpriseCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    std::vector<uint8_t> d;
    if (!path.empty()) { std::ifstream f(path, std::ios::binary); d.assign(std::istreambuf_iterator<char>(f), {}); if (d.empty()) { error = "The file couldn't be read"; return false; } }
    // what is too small for a disk is a cartridge
    if (drive == 2 || (drive == 0 && !d.empty() && d.size() <= 0x10000)) {
        if (d.size() > 0x10000) { error = "An Enterprise cartridge has at most 64 KB"; return false; }
        d.resize((d.size() + 0x3fff) & ~size_t(0x3fff), 0xff); m_cart = d; reset(); return true;
    }
    if (drive < 0 || drive > 1) { error = "No such drive"; return false; }
    Wd1770Sectors::Disk& k = m_disk[drive];
    Wd1770Sectors::Disk n;
    if (path.empty()) {
        // an empty one, formatted: 720 KB, two FATs of 3 sectors, 112 names
        d.assign(737280, 0);
        static const uint8_t boot[30] = { 0xeb, 0xfe, 0x90, 'E', 'X', 'D', 'O', 'S', '1', '.', '3', 0, 2, 2, 1, 0, 2, 112, 0, 0xa0, 5, 0xf9, 3, 0, 9, 0, 2, 0, 0, 0 };
        std::copy(std::begin(boot), std::end(boot), d.begin());
        for (size_t f : { size_t(512), size_t(2048) }) { d[f] = 0xf9; d[f + 1] = d[f + 2] = 0xff; }
    }
    size_t s = d.size();
    if (s < 163840 || s > 1700000) { error = "This isn't an Enterprise disk image (.img)"; return false; }
    // what the boot sector says, if it makes sense
    int spt = d[24], sides = d[26], total = d[19] | d[20] << 8, size = d[11] | d[12] << 8;
    if (size == 512 && spt >= 8 && spt <= 18 && (sides == 1 || sides == 2) && size_t(total) * 512 <= s + 512) { n.sectors = spt; n.sides = sides; n.tracks = int(s / size_t(spt * sides * 512)); }
    else if (s == 368640) { n.tracks = 40; } else if (s == 184320) { n.tracks = 40; n.sides = 1; }
    n.data = std::move(d); n.changed = true; n.dirty = path.empty();
    k = std::move(n);
    return true;
}
bool EnterpriseCore::mediaSave(int drive, const std::string& path)
{
    if (drive < 0 || drive > 1 || !m_disk[drive].dirty || m_fdc.light()) return false;
    std::ofstream f(path, std::ios::binary); auto& d = m_disk[drive].data;
    if (!f.write(reinterpret_cast<const char*>(d.data()), long(d.size()))) return false;
    m_disk[drive].dirty = false;
    return true;
}
void EnterpriseCore::mediaEject(int drive) { if (drive == 2) { m_cart.clear(); reset(); } else if (drive >= 0 && drive < 2) m_disk[drive] = Wd1770Sectors::Disk(); }
int EnterpriseCore::mediaActivity() { return m_fdc.light() && m_fdc.disk ? 1 << m_fdc.drive : 0; }

void EnterpriseCore::setOption(int id, int value)
{
    if (id == 1) { reset(); m_s.boot = 1; }
    else if (id == 5 && (value != 0) != m_more) { m_more = value != 0; if (!m_exos.empty()) reset(); }
    else if (id == 8) m_outside = value;
}

// ---- save states (the disks themselves aren't in them) ----
bool EnterpriseCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'E', 'P', uint8_t(m_big), uint8_t(m_more) });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(&m_cpu, sizeof(m_cpu)); put(&m_s, sizeof(m_s)); put(&m_fdc.s, sizeof(m_fdc.s)); put(m_ram.data(), m_more ? 0x80000 : 0x20000);
    return true;
}
bool EnterpriseCore::loadState(const std::vector<uint8_t>& in)
{
    size_t ram = m_more ? 0x80000 : 0x20000;
    if (in.size() != 4 + sizeof(m_cpu) + sizeof(m_s) + sizeof(m_fdc.s) + ram || in[0] != 'E' || in[1] != 'P' || in[2] != m_big || in[3] != m_more) return false;
    size_t p = 4;
    auto get = [&](void* q, size_t n) { std::memcpy(q, &in[p], n); p += n; };
    uint8_t keys[10]; std::memcpy(keys, m_s.keys, 10);
    get(&m_cpu, sizeof(m_cpu)); wire(m_cpu, this); get(&m_s, sizeof(m_s)); get(&m_fdc.s, sizeof(m_fdc.s)); get(m_ram.data(), ram);
    std::memcpy(m_s.keys, keys, 10);
    for (int i = 0; i < 4; i++) map(i);
    uint8_t d = m_s.disk; out(0x18, uint8_t(d & ~0x40));
    m_audio.clear();
    return true;
}
