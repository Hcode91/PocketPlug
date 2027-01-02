// PocketPlug - Memotech MTX512: see mtx.h
// SPDX-License-Identifier: BSD-3-Clause
#include "mtx.h"

#define ME(c) static_cast<MtxCore*>(c)
namespace {
uint8_t mR(void* c, uint16_t a) { return ME(c)->read(a); }
void mW(void* c, uint16_t a, uint8_t d) { ME(c)->write(a, d); }
uint8_t pR(z80* z, uint8_t p) { return ME(z->userdata)->in(p); }
void pW(z80* z, uint8_t p, uint8_t d) { ME(z->userdata)->out(p, d); }
// row * 8 + bit, without and with SHIFT
const char KEYS[2][65] = { "13579-\\\1" "\1" "24680^\1" "\1wryip[\1" "qetuo@\1\1" "\1sfhk;]\1" "adgjl:\r\1" "\1xvn,/\1\1" "zcbm._\1\1",
                           "!#%')=|\1" "\1\"$&(\1~\1" "\1WRYIP{\1" "QETUO`\1\1" "\1SFHK+}\1" "ADGJL*\1\1" "\1XVN<?\1\1" "ZCBM>\1\1\1" };
}

MtxCore::MtxCore() : HomeCore("MTX5"), m_frame(W * H, 0xff000000) { m_mods[6] = 1; }

bool MtxCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    static const char* const N[3] = { "mtx1a.9h", "mtx1b.8h", "mtx1c.10h" };
    int got = 0;
    for (auto& r : roms) for (int i = 0; i < 3; i++) if (r.name == N[i] && r.data.size() == 0x2000) { std::copy(r.data.begin(), r.data.end(), m_rom + i * 0x2000); got |= 1 << i; }
    for (int i = 0; i < 3; i++) if (!(got >> i & 1)) { error = std::string("Missing ") + N[i] + " (from mtx512.zip)"; return false; }
    reset();
    return true;
}

void MtxCore::loaded() { m_cpu.userdata = this; m_cpu.read_byte = mR; m_cpu.write_byte = mW; m_cpu.port_in = pR; m_cpu.port_out = pW; }
void MtxCore::reset() { fresh(); m_s = State(); std::memset(m_vdp.vram, 0, sizeof(m_vdp.vram)); m_vdp.reset(); m_sn.reset(); z80_init(&m_cpu); loaded(); }

// ---- memory ----
uint8_t* MtxCore::at(uint16_t a, bool write)
{
    if (a >= 0xc000) return &m_s.ram[a - 0xc000];
    const int page = m_s.bank & 15, block = a >> 14; uint32_t to;
    if (m_s.bank & 0x80) to = page ? 0x10000 : uint32_t(block == 0 ? 0xc000 : block == 1 ? 0x8000 : 0x4000);        // all RAM
    else if (!block) {
        if (write) return nullptr;
        if (a < 0x2000) return &m_rom[a];
        const int r = m_s.bank >> 4 & 7;
        return r < 2 ? &m_rom[a + r * 0x2000] : nullptr;
    }
    else to = uint32_t((block == 1 ? 0x8000 : 0x4000) + page * 0x8000);
    return to < 0x10000 ? &m_s.ram[to + (a & 0x3fff)] : nullptr;
}

uint16_t MtxCore::keys() const
{
    uint16_t v = 0;
    for (int i = 0; i < 8; i++) if (!(m_s.sense >> i & 1)) v |= uint16_t(row(i) | (row(8 + i) & 3) << 8);
    const uint32_t a = m_swap ? m_in >> 8 : m_in, b = m_swap ? m_in : m_in >> 8;
    auto k = [&](uint32_t in, int bit, int r, int m) { if (in >> bit & 1 && !(m_s.sense >> r & 1)) v |= uint16_t(m); };
    k(a, 2, 2, 0x80); k(a, 0, 3, 0x80); k(a, 1, 4, 0x80); k(a, 4, 5, 0x80); k(a, 3, 6, 0x80); k(a, 5, 7, 0x100);
    k(b, 0, 7, 1); k(b, 1, 7, 2); k(b, 2, 7, 4); k(b, 3, 7, 8); k(b, 4, 7, 0x100);
    return uint16_t(~v);
}

uint8_t MtxCore::in(uint8_t p)
{
    switch (p) {
    case 1: return m_vdp.vramRead();
    case 2: return m_vdp.registerRead();
    case 3: m_sn.write(m_s.latch); return 0xff;
    case 4: return 0x0b;                // no printer
    case 5: return uint8_t(keys());
    case 6: return uint8_t((keys() >> 8 & 3));
    case 8: case 9: case 10: case 11: return uint8_t(m_s.ctc[p & 3].down);
    }
    return 0xff;
}
void MtxCore::out(uint8_t p, uint8_t d)
{
    switch (p) {
    case 0: m_s.bank = d; break;
    case 1: m_vdp.vramWrite(d); break;
    case 2: m_vdp.registerWrite(d); break;
    case 3: tapeOut(d & 1, m_cpu.cyc, CLOCK); break;
    case 5: m_s.sense = d; break;
    case 6: m_s.latch = d; break;
    case 8: case 9: case 10: case 11: {
        auto& c = m_s.ctc[p & 3];
        if (c.next) { c.next = 0; c.constant = d; c.down = d ? d : 256; c.pre = 0; c.running = 1; }
        else if (!(d & 1)) { if (p == 8) m_s.vector = d & 0xf8; }
        else { c.control = d; c.next = d >> 2 & 1; if (d & 2) c.running = 0; if (!(d & 0x80)) c.pending = 0; }
        break;
    }
    }
}

// ---- time ----
void MtxCore::count(int i)
{
    auto& c = m_s.ctc[i];
    if (c.running && --c.down <= 0) { c.down = c.constant ? c.constant : 256; if (c.control & 0x80) c.pending = 1; }
}
void MtxCore::time(int n)
{
    for (int i = 0; i < 4; i++) {
        auto& c = m_s.ctc[i];
        if (c.control & 0x40 || !c.running) continue;
        const int per = c.control & 0x20 ? 256 : 16;
        for (c.pre += n; c.pre >= per; c.pre -= per) count(i);
    }
    for (m_s.baud += n; m_s.baud >= 13; m_s.baud -= 13) for (int i = 1; i < 3; i++) if (m_s.ctc[i].control & 0x40) count(i);
    // the tape runs while its channel listens
    if (m_s.ctc[3].control & 0x80 && m_s.ctc[3].running) { const int e = tapeLevel(m_cpu.cyc, CLOCK); if (e != m_s.ear) { m_s.ear = uint8_t(e); if (m_s.ctc[3].control & 0x40) count(3); } }
    for (int i = 0; i < n; i++) mix(float(m_sn.clock()) * 0.45f, CLOCK / 44100);
}

void MtxCore::frame()
{
    if (m_s.want && ready() && !--m_s.want) picture();
    for (int y = 0; y < LINES; y++) {
        m_vdp.line(y);
        for (h.cycles += LINE; h.cycles > 0;) {
            const uint64_t t = m_cpu.cyc;
            const bool v = m_vdp.irq(); if (v && !m_s.vdpLine && m_s.ctc[0].control & 0x40) count(0);
            m_s.vdpLine = v;
            int c = 0; while (c < 4 && !m_s.ctc[c].pending) c++;
            if (c < 4) z80_gen_int(&m_cpu, uint8_t(m_s.vector | c << 1)); else m_cpu.int_pending = 0;
            z80_step(&m_cpu);
            if (c < 4 && !m_cpu.int_pending) m_s.ctc[c].pending = 0;
            const int n = int(m_cpu.cyc - t);
            time(n); h.cycles -= n;
        }
    }
    std::fill(m_frame.begin(), m_frame.end(), Tms9928a::palette(m_vdp.regs[7] & 15));
    for (int y = 0; y < 192; y++) std::copy_n(&m_vdp.out[y * 256], 256, &m_frame[size_t((y + 16) * W + 16)]);
}

// BASIC says Ready and waits
bool MtxCore::ready()
{
    static const char R[] = "Ready";
    return std::search(m_vdp.vram, m_vdp.vram + 0x4000, R, R + 5) != m_vdp.vram + 0x4000;
}

bool MtxCore::press(char c, uint8_t* rows)
{
    if (c == ' ') { rows[15] |= 1; return true; }
    for (int s = 0; s < 2; s++) for (int i = 0; i < 64; i++) if (c > 3 && KEYS[s][i] == c) { rows[i >> 3] |= uint8_t(1 << (i & 7)); if (s) rows[6] |= 1; return true; }
    return false;
}

void MtxCore::picture()
{
    const auto& d = m_picture; size_t p, n, at;
    m_s.bank = 0;
    if (d[0] == 0xff && d.size() > 18 && !(d[1] == 0 && d[2] == 0)) {       // .mtx: a name, the system's own variables, the program
        const int base = d[16] | d[17] << 8; n = base ? size_t(0xfb4b - base) : 0; p = 18;
        for (size_t i = 0; i < n && p < d.size(); i++) write(uint16_t(size_t(base) + i), d[p++]);
        for (at = 0x4000; p < d.size() && at < 0x10000; at++) write(uint16_t(at), d[p++]);
        if (!m_quiet) type("RUN\r", 10);
    } else {
        at = d[0] | d[1] << 8; n = d[2] | d[3] << 8;
        for (size_t i = 0; i < n && i + 4 < d.size(); i++) write(uint16_t(at + i), d[i + 4]);
        m_cpu.pc = uint16_t(at); m_cpu.halted = 0;
    }
}

void MtxCore::start()
{
    h.head[0] = {}; reset(); h.deck = 0;
    if (!m_picture.empty()) { m_s.want = 30; return; }
    if (!m_quiet && !m_tape[0].empty()) type("\x03" "LOAD \"\"\r", 30);
}

bool MtxCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive < 0 || drive > 2) return false;
    TapeWave& t = m_tape[drive == 1];
    if (path.empty()) { t.clear(); h.head[drive == 1].rewind(); return true; }
    const auto d = TapeWave::file(path);
    if (drive != 1) m_picture.clear();
    if (TapeWave::isWav(d)) { if (!t.fromWav(d, error)) return false; }
    else if (drive != 1 && d.size() > 18 && d.size() < 0xc012 && (d[0] == 0xff || (d[1] >= 0x40 && size_t(d[2] | d[3] << 8) + 4 <= d.size()))) { m_tape[0].clear(); m_picture = d; }
    else { error = "This machine takes tapes (.wav) and memory pictures (.mtx .run)."; return false; }
    h.head[drive == 1].rewind();
    if (drive == 0) start();
    return true;
}
