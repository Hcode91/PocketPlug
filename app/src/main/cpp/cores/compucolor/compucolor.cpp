// PocketPlug - Compucolor II. See compucolor.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "compucolor.h"
#include <algorithm>
#include <cstdio>
#include <fstream>
#include <iterator>

CompucolorCore::CompucolorCore() : m_frame(W * H, 0xff000000)
{
    m_cpu.ctx = this;
    m_cpu.rd = [](void* c, uint16_t a, I8080::Access) { return static_cast<CompucolorCore*>(c)->read(a); };
    m_cpu.wr = [](void* c, uint16_t a, uint8_t d, I8080::Access) { static_cast<CompucolorCore*>(c)->write(a, d); };
    m_cpu.in = [](void* c, uint8_t p) { return static_cast<CompucolorCore*>(c)->in(p); };
    m_cpu.out = [](void* c, uint8_t p, uint8_t d) { static_cast<CompucolorCore*>(c)->out(p, d); };
    m_ay.inA = [this] { return uint8_t(0xff & ~(m_in & 16 ? 8 : 0) & ~(m_in & 0x1000 ? 16 : 0)); };
}

bool CompucolorCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        if (r.name == "v879.rom" && r.data.size() == 0x4000) { m_rom[0] = r.data; got |= 1; }
        if (r.name == "v678.rom" && r.data.size() == 0x4000) m_rom[1] = r.data;
        if (r.name == "chargen.uf6" && r.data.size() == 0x400) { std::copy(r.data.begin(), r.data.end(), m_font); got |= 2; }
        if (r.name == "chargen.uf7" && r.data.size() == 0x400) { std::copy(r.data.begin(), r.data.end(), m_font + 0x400); got |= 4; }
        if (r.name == "82s123.ua1" && r.data.size() == 0x20) { std::copy(r.data.begin(), r.data.end(), m_prom); got |= 8; }
    }
    static const char* const names[4] = { "v879.rom", "chargen.uf6", "chargen.uf7", "82s123.ua1" };
    for (int i = 0; i < 4; i++) if (!(got >> i & 1)) { error = std::string("Missing ") + names[i] + " (from compclr2.zip)"; return false; }
    reset();
    return true;
}

void CompucolorCore::reset()
{
    uint8_t keys[17], ph[2], st[2]; std::memcpy(keys, m_s.keys, 17); std::memcpy(ph, m_s.phase, 2); std::memcpy(st, m_s.step, 2);
    m_s = State(); std::memcpy(m_s.keys, keys, 17);
    for (int i = 0; i < 2; i++) { m_s.phase[i] = ph[i] || st[i] ? ph[i] : 1; m_s.step[i] = st[i]; }
    m_s.rxd = m_s.last = m_s.txd = 1; m_s.cellLeft = CELL;
    m_tms.reset(); m_ay.reset();
    m_cpu.r = I8080::Regs(); m_cpu.reset();
}

void CompucolorCore::keyEvent(int code, bool down)
{
    if (code < 0 || code > 135) return;
    if (code == 128) { if (down) { m_cpu.r = I8080::Regs(); m_cpu.reset(); } return; }        // CPU RESET
    uint8_t b = uint8_t(1 << (code & 7));
    if (code == 135) { if (down) m_s.keys[16] ^= b; return; }                                  // CAPS LOCK stays down
    if (down) m_s.keys[code >> 3] |= b; else m_s.keys[code >> 3] &= uint8_t(~b);
}

uint8_t CompucolorCore::read(uint16_t a) const
{
    if (a < 0x4000) return m_rom[m_old && !m_rom[1].empty()][a];
    if (a >= 0x8000) return m_s.ram[a & 0x7fff];
    if (a >= 0x6000) return m_s.video[a & 0xfff];
    return 0xff;
}
void CompucolorCore::write(uint16_t a, uint8_t d) { if (a >= 0x8000) m_s.ram[a & 0x7fff] = d; else if (a >= 0x6000) m_s.video[a & 0xfff] = d; }

uint8_t CompucolorCore::in(uint8_t p)
{
    if (p < 0x20) switch (p & 15) {
        case 0: return m_tms.rb();
        case 1: {
            uint8_t v = 0;
            if (!(m_s.xo & 0x30)) {
                int l = m_s.xo & 15; uint8_t k = m_s.keys[l];
                if (m_s.auto_ && l == 10) k |= 0x10;
                if (m_s.typed && (m_s.typed - 1) >> 3 == l) k |= uint8_t(1 << ((m_s.typed - 1) & 7));
                v = uint8_t(~k);
                if (m_s.xo & 0x80) v = uint8_t((~m_s.keys[16] & 0x70) | (m_s.keys[16] & 0x80) | (v & 15));
            }
            return m_tms.xi(v);
        }
        case 2: { int n = m_tms.pending(); if (n < 0) return 0; m_tms.taken(n); return Tms5501::rst(n); }
        case 3: return m_tms.status();
    }
    else if (p >= 0x20 && p < 0x28) {
        int c = m_s.adc; if (c > 3) return 0x80;
        uint32_t j = m_in >> (c & 2 ? 8 : 0);
        float v = c & 1 ? -m_stick[c] + (j & 1 ? 1.f : 0) - (j & 2 ? 1.f : 0) : m_stick[c] + (j & 8 ? 1.f : 0) - (j & 4 ? 1.f : 0);
        return uint8_t(std::clamp(int(128 + v * 128), 0, 255));
    }
    else if (p == 0x30) return m_ay.read();
    else if (p >= 0x80) return m_prom[p & 0x1f];
    return p;                                                 // (the number of the port is still on the bus)
}

void CompucolorCore::out(uint8_t p, uint8_t d)
{
    if (p < 0x20) switch (p & 15) {
        case 4: {
            audioTo(m_s.now); m_tms.command(d);
            if (d & 1) { m_s.sending = 0; m_s.rxState = 0; }
            m_s.txd = !(d & 2);
            break;
        }
        case 5: m_tms.rate(d); break;
        case 6:
            m_tms.s.tb = d;
            if (!m_s.sending) { m_s.txShift = d; m_s.sending = 10; m_s.txWait = 0; m_tms.s.sta |= 0x10; m_tms.raise(0x20); }
            else { m_s.txWait = 1; m_tms.s.sta &= uint8_t(~0x10); }
            break;
        case 7: select(d); break;
        case 8: m_tms.mask(d); break;
        case 9: case 10: case 11: case 12: case 13: m_tms.timer((p & 15) - 9, d); break;
    }
    else if (p < 0x28) m_s.adc = p & 7;
    else if (p == 0x30) m_ay.address(d);
    else if (p == 0x31) { audioTo(m_s.now); m_ay.write(d); }
    else if (p >= 0x60 && p < 0x80) {
        p &= 15;
        if (p == 11) m_s.start = (m_s.start + 1) & 31;
        else if (p < 7 || p == 12 || p == 13) { bool again = p < 6 || (p == 6 && m_s.crt[6] != d); m_s.crt[p] = d; if (again) m_s.start = uint8_t((m_s.crt[6] + 1) & 31); }
    }
}

// ---- the drives: a motor turned by three or four windings, and the disk's magnetisation as the serial line ----
void CompucolorCore::select(uint8_t xo)
{
    int was = m_s.xo >> 4 & 3, sel = xo >> 4 & 3;
    m_s.xo = xo;
    if (sel != was) { m_s.rxd = 1; m_s.run = 0; m_s.rxState = 0; }
    if (sel != 1 && sel != 2) return;
    bool four = !(m_old && !m_rom[1].empty());
    int d = sel - 1, w = xo & 7;
    uint8_t& at = m_s.phase[d];
    if (w != 1 && w != 2 && w != 4 && !(four && w == 0)) return;
    if (w == at) return;
    uint8_t next = at == 4 ? (four ? 0 : 1) : at == 0 ? 1 : uint8_t(at << 1), prev = at == 1 ? (four ? 0 : 4) : at == 0 ? 4 : uint8_t(at >> 1);
    int per = four ? 2 : 1, top = (TRACKS - 1) * per;
    if (w == next && m_s.step[d] < top) m_s.step[d]++;
    else if (w == prev && m_s.step[d] > 0) m_s.step[d]--;
    at = uint8_t(w);
}

void CompucolorCore::sendNext()
{
    if (m_s.txWait) { m_s.txWait = 0; m_s.txShift = m_tms.s.tb; m_s.sending = 10; m_tms.s.sta |= 0x10; m_tms.raise(0x20); }
}

void CompucolorCore::cell()
{
    m_s.pos = (m_s.pos + 1) % TRACK;
    const int sel = m_s.xo >> 4 & 3;
    const bool fast = (m_tms.s.rr & 0x40) && (m_tms.s.cmd & 0x10);
    // what's sent: start bit, eight bits, stop bit
    uint8_t tx = 1;
    if (m_s.sending && (fast || --m_s.slow <= 0)) {
        int b = 10 - m_s.sending;
        tx = b == 0 ? 0 : b == 9 ? 1 : m_s.txShift >> (b - 1) & 1;
        if (!fast) m_s.slow = m_tms.byteTime(CLOCK) / 10 / CELL;
        if (!--m_s.sending) sendNext();
    }
    if (m_tms.s.cmd & 2) tx = 0;
    if (sel != 1 && sel != 2) return;
    m_s.light = 30;
    Disk& k = m_disk[sel - 1];
    bool four = !(m_old && !m_rom[1].empty());
    size_t at = size_t(m_s.step[sel - 1] / (four ? 2 : 1)) * TRACK + size_t(m_s.pos);
    if (m_s.xo & 8) {
        m_s.rxd = 1; m_s.run = 10;
        if (!k.level.empty()) { k.level[at] = tx; k.dirty = true; }
        return;
    }
    if (k.level.empty()) { m_s.rxd = 1; return; }
    // reading: only the changes are on the disk; what stays the same for longer than any byte can is a one
    uint8_t v = k.level[at];
    if (v != m_s.last) { if (m_s.run >= 10) m_s.rxd = 1; m_s.rxd ^= 1; m_s.run = 0; }
    else if (++m_s.run >= 10) m_s.rxd = 1;
    m_s.last = v;
    if (!fast) return;
    if (!m_s.rxState) { if (!m_s.rxd) { m_s.rxState = 1; m_s.rxBits = 0; m_tms.s.sta = uint8_t((m_tms.s.sta & ~4) | 0x80); } }
    else if (m_s.rxBits < 8) { m_s.rxShift = uint8_t(m_s.rxShift >> 1 | m_s.rxd << 7); m_s.rxBits++; m_tms.s.sta |= 0x40; }
    else {
        m_s.rxState = 0; m_tms.s.sta = uint8_t((m_tms.s.sta & ~0xc1) | 4 | (m_s.rxd ? 0 : 1));
        m_tms.received(m_s.rxShift);
    }
}

bool CompucolorCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive != 0 && drive != 1) { error = "No such drive"; return false; }
    Disk k; k.level.assign(size_t(TRACK) * TRACKS, 1);
    if (!path.empty()) {
        std::ifstream f(path, std::ios::binary); std::vector<char> t((std::istreambuf_iterator<char>(f)), {});
        static const char head[] = "Compucolor Virtual Floppy Disk Image";
        if (t.size() < 100 || std::memcmp(t.data(), head, sizeof(head) - 1)) { error = "This isn't a Compucolor disk image (.ccvf)"; return false; }
        auto hex = [](char c) { return c >= '0' && c <= '9' ? c - '0' : c >= 'A' && c <= 'F' ? c - 'A' + 10 : c >= 'a' && c <= 'f' ? c - 'a' + 10 : -1; };
        size_t n = 0;
        for (size_t p = 0; p < t.size() && n + 256 <= k.level.size();) {
            size_t e = p; while (e < t.size() && t[e] != '\n') e++;
            bool data = e - p >= 64;
            for (size_t i = 0; data && i < 64; i++) data = hex(t[p + i]) >= 0;
            if (data) for (size_t i = 0; i < 32; i++) { int b = hex(t[p + i * 2]) << 4 | hex(t[p + i * 2 + 1]); for (int j = 0; j < 8; j++) k.level[n++] = b >> j & 1; }
            p = e + 1;
        }
    } else k.dirty = true;
    m_disk[drive] = std::move(k);
    return true;
}

bool CompucolorCore::mediaSave(int drive, const std::string& path)
{
    if (drive < 0 || drive > 1 || !m_disk[drive].dirty || m_s.light > 0) return false;
    FILE* f = fopen(path.c_str(), "wb"); if (!f) return false;
    fputs("Compucolor Virtual Floppy Disk Image\r\n", f);
    const auto& l = m_disk[drive].level;
    for (int t = 0; t < TRACKS; t++) {
        fprintf(f, "Track %d\r\n", t);
        for (int i = 0; i < TRACK / 8; i++) {
            int b = 0; for (int j = 0; j < 8; j++) b |= l[size_t(t * TRACK + i * 8 + j)] << j;
            fprintf(f, "%02X", b); if ((i & 31) == 31) fputs("\r\n", f);
        }
    }
    bool ok = !ferror(f); fclose(f);
    if (ok) m_disk[drive].dirty = false;
    return ok;
}
int CompucolorCore::mediaActivity() { int s = m_s.xo >> 4 & 3; return m_s.light > 0 && (s == 1 || s == 2) ? s : 0; }

void CompucolorCore::setOption(int id, int value)
{
    if (id == 1) { reset(); m_s.boot = 1; }
    else if (id == 5 && m_old != (value != 0)) { m_old = value != 0; if (!m_rom[0].empty()) reset(); }
}

// ---- picture and sound ----
void CompucolorCore::draw()
{
    static const uint32_t rgb[8] = { 0xff000000, 0xffff0000, 0xff00ff00, 0xffffff00, 0xff0000ff, 0xffff00ff, 0xff00ffff, 0xffffffff };
    int cx = m_s.crt[12], cy = (m_s.crt[13] + 32 - m_s.start) & 31;
    bool on = !(m_s.blink & 16);
    for (int y = 0; y < H; y++) {
        int row = (y / 8 + m_s.start) & 31;
        const uint8_t* v = &m_s.video[row * 128]; uint32_t* p = &m_frame[size_t(y) * W];
        for (int x = 0; x < 64; x++, v += 2) {
            uint8_t a = v[1], g = m_font[v[0] & 0x80 ? (v[0] & 0x7f) << 3 | (row & 1) << 2 | (y >> 1 & 3) : (v[0] & 0x7f) << 3 | (y & 7)];
            uint32_t fg = rgb[a & 7], bg = rgb[a >> 3 & 7];
            if (on && y / 8 == cy && x == cx && ((y & 7) == 0 || (y & 7) == 7)) { g = 0xff; fg = rgb[7]; }
            for (int i = 0; i < 6; i++) *p++ = g & 0x80 >> i ? fg : bg;
        }
    }
}

void CompucolorCore::audioTo(int64_t t)
{
    const double per = CLOCK / 44100.0;
    for (; m_s.audioAt < t; m_s.audioAt++) {
        m_s.sum += m_ay.clock() * 7000 + (m_s.txd ? 0 : 7000); m_s.n++;
        if ((m_s.acc += 1) < per) continue;
        m_s.acc -= per;
        float v = float(m_s.sum / m_s.n), o = v - m_hpIn + 0.995f * m_hpOut;
        m_hpIn = v; m_hpOut = o; m_s.sum = 0; m_s.n = 0;
        if (m_audio.size() < 44100) m_audio.push_back(int16_t(std::clamp(o, -32000.f, 32000.f)));
    }
}

void CompucolorCore::runFrame()
{
    // AUTO, once the machine is ready
    if (m_s.boot) { m_s.boot++; m_s.auto_ = m_s.boot > 180 && m_s.boot < 190; }
    // a disk without a menu: the file system (ESC D), and what's on the disk
    if (m_s.boot > 190) {
        static const uint8_t keys[6] = { 37, 89, 89, 49, 106, 20 };
        if (m_s.boot < 1000) {
            static const char msg[] = "FCS ERROR"; bool found = false;
            for (int r = 0; r < 32 && !found; r++) { found = true; for (int i = 0; i < 9 && found; i++) found = (m_s.video[r * 128 + i * 2] & 0x7f) == msg[i]; }
            if (found) m_s.boot = 1000; else if (m_s.boot > 700) m_s.boot = 0;
        } else {
            int n = m_s.boot - 1020; if (n >= 0) { int k = n / 16; if (k >= 6) { m_s.boot = 0; m_s.typed = 0; } else m_s.typed = n % 16 < 7 ? uint8_t(keys[k] + 1) : 0; }
        }
    }
    if (m_s.light > 0) m_s.light--;
    for (int l = 0; l < LINES; l++) {
        if (l == H) { uint8_t b = m_s.blink & 16; m_s.blink++; if (!b && m_s.blink & 16) m_tms.sens(); draw(); }
        m_s.cycles += 124;
        while (m_s.cycles > 0) {
            int n = m_tms.line() ? m_tms.pending() : -1;
            m_cpu.r.irq = n >= 0; if (n >= 0) m_cpu.r.irqVector = Tms5501::rst(n);
            int c = m_cpu.step();
            if (n >= 0 && !m_cpu.r.irq) m_tms.taken(n);
            m_s.cycles -= c; m_s.now += c; m_tms.tick(c);
            for (m_s.cellLeft -= c; m_s.cellLeft <= 0; m_s.cellLeft += CELL) cell();
        }
    }
    audioTo(m_s.now);
}

size_t CompucolorCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

// ---- save states (the disks themselves aren't in them) ----
bool CompucolorCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'C', 'C', '2', uint8_t(m_old) });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(&m_cpu.r, sizeof(m_cpu.r)); put(&m_tms.s, sizeof(m_tms.s)); put(&m_ay.s, sizeof(m_ay.s)); put(&m_s, sizeof(m_s));
    return true;
}
bool CompucolorCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_cpu.r) + sizeof(m_tms.s) + sizeof(m_ay.s) + sizeof(m_s) || std::memcmp(in.data(), "CC2", 3) || in[3] != m_old) return false;
    size_t p = 4;
    auto get = [&](void* q, size_t n) { std::memcpy(q, &in[p], n); p += n; };
    uint8_t keys[17]; std::memcpy(keys, m_s.keys, 17);
    get(&m_cpu.r, sizeof(m_cpu.r)); get(&m_tms.s, sizeof(m_tms.s)); get(&m_ay.s, sizeof(m_ay.s)); get(&m_s, sizeof(m_s));
    std::memcpy(m_s.keys, keys, 17);
    m_audio.clear();
    return true;
}
