// PocketPlug - Bandai RX-78 Gundam. See rx78.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "rx78.h"
#include <chrono>

namespace {
constexpr double CLOCK = 28636363.0 / 7;
uint8_t mixBits(uint8_t d) { return uint8_t((d >> 6 & 1) << 5 | (d >> 2 & 1) << 4 | (d >> 5 & 1) << 3 | (d >> 1 & 1) << 2 | (d >> 4 & 1) << 1 | (d & 1)); }
}

Rx78Core::Rx78Core() : m_frame(W * H, 0xff000000)
{
    z80_init(&m_z);
    m_z.userdata = this;
    m_z.read_byte = [](void* c, uint16_t a) { return static_cast<Rx78Core*>(c)->read(a); };
    m_z.write_byte = [](void* c, uint16_t a, uint8_t d) { static_cast<Rx78Core*>(c)->write(a, d); };
    m_z.port_in = [](z80* z, uint8_t p) { return static_cast<Rx78Core*>(z->userdata)->in(p); };
    m_z.port_out = [](z80* z, uint8_t p, uint8_t d) { static_cast<Rx78Core*>(z->userdata)->out(p, d); };
}

bool Rx78Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (auto& r : roms) if (r.name == "ipl.rom" && r.data.size() == 0x2000) m_rom = r.data;
    if (m_rom.empty()) { error = "Missing ipl.rom (from the rx78 zip)"; return false; }
    reset();
    return true;
}

void Rx78Core::reset()
{
    uint8_t keys[10]; std::memcpy(keys, m_s.keys, 10);
    TapeHead h[2] = { m_s.head[0], m_s.head[1] };
    m_s = State(); std::memcpy(m_s.keys, keys, 10); m_s.head[0] = h[0]; m_s.head[1] = h[1];
    m_s.irqOn = 1; m_s.running = m_s.writing = 1000;
    m_psg.reset();
    auto z = m_z; z80_init(&m_z);
    m_z.userdata = z.userdata; m_z.read_byte = z.read_byte; m_z.write_byte = z.write_byte; m_z.port_in = z.port_in; m_z.port_out = z.port_out;
}

void Rx78Core::keyEvent(int code, bool down)
{
    if (code < 8 || code >= 80) return;
    uint8_t b = uint8_t(1 << (code & 7));
    if (down) m_s.keys[code >> 3] |= b; else m_s.keys[code >> 3] &= uint8_t(~b);
}

// lines 1-9 are the keyboard; the sticks' eight directions are contacts of their own on 10-15
uint8_t Rx78Core::line(int l) const
{
    if (l < 10) return m_s.keys[l];
    int p = l >= 13, i = int(m_in >> (p * 16)); uint8_t v = 0;
    bool u = i & 1, d = i & 2, lf = i & 4, r = i & 8;
    switch (l - 10 - p * 3) {
    case 0: v = uint8_t((u && !lf && !r ? 1 : 0) | (u && lf ? 2 : 0) | (lf && !u && !d ? 4 : 0) | (i & 16 ? 8 : 0)); break;
    case 1: v = uint8_t((d && lf ? 1 : 0) | (u && r ? 2 : 0)); break;
    case 2: v = uint8_t((d && !lf && !r ? 1 : 0) | (d && r ? 2 : 0) | (r && !u && !d ? 4 : 0) | (i & 32 ? 8 : 0)); break;
    }
    return uint8_t(p ? v << 4 : v);
}
uint8_t Rx78Core::keys() const
{
    if (m_s.mux) return line(m_s.mux);
    uint8_t v = 0;
    for (int i = 1; i < 10; i++) v |= line(i);
    return v;
}

uint8_t Rx78Core::read(uint16_t a) const
{
    if (a < 0x2000) return m_rom[a];
    if (a < 0xec00) {
        if (size_t(a - 0x2000) < m_cart.size()) return m_cart[a - 0x2000];
        return a < 0x6000 ? 0xff : m_s.ram[a - 0x6000];
    }
    return m_s.readBank && m_s.readBank <= 6 ? m_s.vram[a - 0xec00 + (m_s.readBank - 1) * 0x2000] : 0xff;
}
void Rx78Core::write(uint16_t a, uint8_t d)
{
    if (a >= 0x6000 && a < 0xec00) m_s.ram[a - 0x6000] = d;
    else if (a >= 0xec00) for (int i = 0; i < 6; i++) if (m_s.writeBank >> i & 1) m_s.vram[a - 0xec00 + i * 0x2000] = d;
}

uint8_t Rx78Core::in(int port)
{
    if (port == 0xf4) return keys();
    if (port == 0xf0) {
        const TapeWave& t = m_tape[m_s.deck]; TapeHead& h = m_s.head[m_s.deck];
        int64_t d = m_s.now - m_s.tapeRead; m_s.tapeRead = m_s.now;
        if (!t.empty() && d > 0 && d < 40000) { h.move(t, uint32_t(double(d) * TapeWave::UNIT / CLOCK)); m_s.running = 0; }
        return h.level(t) ? 0 : 1;
    }
    return 0xff;
}

void Rx78Core::out(int port, uint8_t d)
{
    switch (port) {
    case 0xf0: {
        int level = ~d & 1;
        if (level == m_s.level) break;
        m_s.level = uint8_t(level);
        TapeWave& w = m_tape[1];
        double t = double(m_s.now - m_s.tapeWritten) * TapeWave::UNIT / CLOCK;
        m_s.tapeWritten = m_s.now; m_s.writing = 0;
        if (t > TapeWave::UNIT / 4) { w.silence(TapeWave::UNIT / 2); if (w.endLevel() == level) w.add(1000); break; }
        w.add(uint32_t(t)); w.dirty = true;
        break;
    }
    case 0xf1: m_s.readBank = d; break;
    case 0xf2: m_s.writeBank = d; break;
    case 0xf3: m_s.slow = (d & 3) == 3 ? 64 : (d & 3) == 2 ? 8 : 0; break;
    case 0xf4: m_s.mux = d & 15; m_s.irqOn = !(d >> 4 & 1); m_z.int_pending = false; break;
    case 0xf5: case 0xf6: case 0xf7: case 0xf8: case 0xf9: case 0xfa: m_s.pal[port - 0xf5] = mixBits(d); break;
    case 0xfb: m_s.pal[6] = d & 0x3f; break;
    case 0xfc: m_s.bg = mixBits(d); break;
    case 0xfe: m_s.mask = d; break;
    case 0xff: sound(m_s.now); m_psg.write(d); break;
    }
}

void Rx78Core::draw()
{
    static const uint8_t level[4] = { 0, 0x7f, 0, 0xff };
    uint32_t pal[64];
    for (int i = 0; i < 64; i++) pal[i] = 0xff000000u | uint32_t(level[i & 3]) << 16 | uint32_t(level[i >> 2 & 3]) << 8 | level[i >> 4];
    std::fill(m_frame.begin(), m_frame.end(), pal[m_s.bg]);
    for (int y = 0; y < 184; y++) for (int x = 0; x < 192; x++) {
        const uint8_t* v = &m_s.vram[0x2c0 + y * 24 + x / 8];
        int lay = 0, col[2] = { 0, 0 };
        for (int j = 0; j < 6; j++) if ((m_s.mask >> j & 1) && (v[j * 0x2000] >> (x & 7) & 1)) { lay |= 1 << j; col[m_s.pal[6] >> j & 1] |= m_s.pal[j]; }
        if (m_s.pal[6]) for (int j = 0; j < 6; j++) if ((lay >> j & 1) && !m_s.pal[j]) col[0] = 0;
        m_frame[size_t((y + 12) * W + x + 16)] = pal[col[1] ? col[1] : col[0] ? col[0] : m_s.bg];
    }
}

void Rx78Core::sound(int64_t t)
{
    // the sound chip gets 28.636363 / 8 MHz, the processor / 7
    const double per = 28636363.0 / 8 / 44100;
    for (int64_t stop = t * 7 / 8; m_s.psgAt < stop; m_s.psgAt++) {
        m_s.sum += m_psg.clock(); m_s.n++;
        if ((m_s.sample += 1) >= per) {
            m_s.sample -= per;
            float v = float(m_s.sum / m_s.n), o = v - m_hpIn + 0.997f * m_hpOut;
            m_hpIn = v; m_hpOut = o; m_s.sum = 0; m_s.n = 0;
            if (m_audio.size() < 44100) m_audio.push_back(int16_t(std::clamp(o * 0.6f, -32000.f, 32000.f)));
        }
    }
}

void Rx78Core::frame()
{
    m_s.frameAt += CYCLES;
    while (m_s.now < m_s.frameAt) { unsigned long c = m_z.cyc; z80_step(&m_z); m_s.now += int64_t(m_z.cyc - c); }
    draw();
    if (m_s.irqOn) { if (++m_s.count > m_s.slow) { m_s.count = 0; z80_gen_int(&m_z, 0xff); } }
    else if (keys()) z80_gen_int(&m_z, 0xff);
    sound(m_s.now);
    if (m_s.running < 1000) m_s.running++;
    if (m_s.writing < 1000) m_s.writing++;
}

void Rx78Core::runFrame()
{
    frame();
    if (!m_fast) return;
    auto t0 = std::chrono::steady_clock::now();
    size_t keep = m_audio.size();
    while ((m_s.running < 3 || m_s.writing < 3) && std::chrono::steady_clock::now() - t0 < std::chrono::milliseconds(11)) frame();
    m_audio.resize(std::min(keep, m_audio.size()));
}

size_t Rx78Core::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

bool Rx78Core::mediaInsert(int drive, const std::string& path, std::string& error)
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
    if (TapeWave::isWav(d)) {
        if (!m_tape[0].fromWav(d, error)) return false;
        m_s.head[0].rewind(); m_s.deck = 0;
        return true;                                // *L in the monitor, or LOAD in BASIC, reads it
    }
    if (d.size() != 0x2000 && d.size() != 0x4000 && d.size() != 0x8000) { error = "An RX-78 cartridge has 8, 16 or 32 KB"; return false; }
    // the system starts a cartridge whose first byte is 1; some 16 KB dumps have their halves the other way round
    if (d.size() == 0x4000 && d[0] != 1 && d[0x2000] == 1) std::rotate(d.begin(), d.begin() + 0x2000, d.end());
    m_cart = d;
    reset();
    return true;
}
bool Rx78Core::mediaSave(int drive, const std::string& path) { return drive == 1 && m_tape[1].dirty && m_s.writing > 100 && m_tape[1].toWav(path); }
void Rx78Core::mediaEject(int drive) { m_tape[drive == 1].clear(); m_s.head[drive == 1].rewind(); if (!drive) { m_cart.clear(); reset(); } }
int Rx78Core::mediaActivity() { return (m_s.running < 25 ? 1 : 0) | (m_s.writing < 25 ? 2 : 0) | m_s.head[m_s.deck].percent(m_tape[m_s.deck]) << 8; }
void Rx78Core::setOption(int id, int value)
{
    if (id == 1) reset();
    else if (id == 2) m_s.deck = uint8_t(value & 1);
    else if (id == 3) m_s.head[m_s.deck].rewind();
    else if (id == 4) m_fast = value != 0;
}

bool Rx78Core::saveState(std::vector<uint8_t>& out)
{
    z80 z = m_z; z.userdata = nullptr; z.read_byte = nullptr; z.write_byte = nullptr; z.port_in = nullptr; z.port_out = nullptr;
    out.assign({ 'R', 'X', '7', '1' });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(&z, sizeof(z)); put(&m_psg.s, sizeof(m_psg.s)); put(&m_s, sizeof(m_s));
    return true;
}
bool Rx78Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(z80) + sizeof(m_psg.s) + sizeof(m_s) || std::memcmp(in.data(), "RX71", 4)) return false;
    z80 k = m_z; uint8_t keys[10]; std::memcpy(keys, m_s.keys, 10);
    std::memcpy(&m_z, &in[4], sizeof(z80)); std::memcpy(&m_psg.s, &in[4 + sizeof(z80)], sizeof(m_psg.s)); std::memcpy(&m_s, &in[4 + sizeof(z80) + sizeof(m_psg.s)], sizeof(m_s));
    m_z.userdata = k.userdata; m_z.read_byte = k.read_byte; m_z.write_byte = k.write_byte; m_z.port_in = k.port_in; m_z.port_out = k.port_out;
    std::memcpy(m_s.keys, keys, 10);
    m_audio.clear();
    return true;
}
