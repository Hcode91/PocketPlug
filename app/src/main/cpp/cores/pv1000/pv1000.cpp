// PocketPlug - Casio PV-1000. See pv1000.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "pv1000.h"
#include <algorithm>
#include <cstring>

namespace { constexpr int LINE = 288 * 4, FRAME = LINE * 262, TOP = 26; }

Pv1000Core::Pv1000Core() : m_frame(224 * 244, 0xff000000)
{
    z80_init(&m_z);
    m_z.userdata = this;
    m_z.read_byte = [](void* c, uint16_t a) { return static_cast<Pv1000Core*>(c)->read(a); };
    m_z.write_byte = [](void* c, uint16_t a, uint8_t d) { static_cast<Pv1000Core*>(c)->write(a, d); };
    m_z.port_in = [](z80* z, uint8_t p) { return static_cast<Pv1000Core*>(z->userdata)->in(p); };
    m_z.port_out = [](z80* z, uint8_t p, uint8_t d) { static_cast<Pv1000Core*>(z->userdata)->out(p, d); };
}

bool Pv1000Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (auto& r : roms) if (!r.data.empty()) m_cart = r.data;
    if (m_cart.empty()) { error = "No cartridge"; return false; }
    if (m_cart.size() > 0x8000) { error = "A PV-1000 cartridge has at most 32 KB"; return false; }
    m_chars = m_cart; m_chars.resize(0x8000, 0);
    reset();
    return true;
}

void Pv1000Core::reset()
{
    m_s = State();
    for (auto& v : m_s.voice) v.val = 1;
    auto z = m_z; z80_init(&m_z);
    m_z.userdata = z.userdata; m_z.read_byte = z.read_byte; m_z.write_byte = z.write_byte; m_z.port_in = z.port_in; m_z.port_out = z.port_out;
}

uint8_t Pv1000Core::sticks() const
{
    uint8_t v = 0;
    for (int i = 0; i < 4; i++) if (m_s.reg[5] >> i & 1) v |= uint8_t((m_in >> (i * 2) & 3) | (m_in >> (8 + i * 2) & 3) << 2);
    return v;
}

uint8_t Pv1000Core::in(int port)
{
    if (port == 0xfc) return uint8_t(0x80 | (sticks() & 0x0c) | (m_s.irq & 3));
    if (port == 0xfd) { m_s.irq &= ~2; return uint8_t(0x80 | sticks()); }
    return 0xff;
}

void Pv1000Core::out(int port, uint8_t d)
{
    if (port < 0xf8) return;
    port &= 7;
    switch (port) {
    case 0: case 1: case 2: {
        audioTo(m_s.now);
        uint8_t per = ~d & 0x3f;
        if (!per && m_s.voice[port].period) m_s.voice[port].val ^= 1;
        m_s.voice[port].period = per;
        break;
    }
    case 3: audioTo(m_s.now); m_s.mix = d; break;
    case 4: m_s.irqOn = d & 3; m_s.irq &= m_s.irqOn; break;
    case 5: m_s.irq &= ~1; break;
    case 7: m_s.bank = d >> 5; m_s.force = d >> 4 & 1; m_s.off = d >> 3 & 1; m_s.border = d & 7; break;
    }
    m_s.reg[port] = d;
}

// eight lines of the picture, 28 characters of three bit planes
void Pv1000Core::draw(int row)
{
    auto rgb = [](int c) { return 0xff000000u | (c & 1 ? 0xff0000u : 0) | (c & 2 ? 0xff00u : 0) | (c & 4 ? 0xffu : 0); };
    for (int x = 2; x < 30; x++) {
        int t = m_s.ram[row * 32 + x];
        const uint8_t* g = t < 0xe0 || m_s.force ? &m_chars[size_t((t | m_s.bank << 8) & 0x3ff) * 32 + 8] : &m_s.ram[0x400 + (t - 0xe0) * 32 + 8];
        for (int y = 0; y < 8; y++) {
            uint32_t* o = &m_frame[size_t((row * 8 + y + TOP) * 224 + (x - 2) * 8)];
            for (int i = 0; i < 8; i++) {
                int b = 7 - i, c = (g[y] >> b & 1) | (g[y + 8] >> b & 1) << 1 | (g[y + 16] >> b & 1) << 2;
                o[i] = rgb(m_s.off ? m_s.border : c);
            }
        }
    }
}

void Pv1000Core::runFrame()
{
    int line = 0;
    while (m_s.now < m_s.frameAt + FRAME) {
        int at = int(m_s.now - m_s.frameAt), l = at / LINE;
        for (; line <= l; line++) {
            if (line >= TOP && line < TOP + 192 && (line - TOP) % 8 == 7) draw((line - TOP) / 8);
            if (line == 243) {
                uint32_t c = 0xff000000u | (m_s.border & 1 ? 0xff0000u : 0) | (m_s.border & 2 ? 0xff00u : 0) | (m_s.border & 4 ? 0xffu : 0);
                std::fill(m_frame.begin(), m_frame.begin() + 224 * TOP, c); std::fill(m_frame.begin() + 224 * (TOP + 192), m_frame.end(), c);
            }
        }
        // the video chip has the memory while it draws
        if (!m_s.off && l >= TOP && l < TOP + 192 && at % LINE < 248 * 4) { m_s.now += 248 * 4 - at % LINE; continue; }
        m_z.int_pending = m_s.irq != 0; m_z.int_data = 0xff;
        unsigned long c0 = m_z.cyc;
        z80_step(&m_z);
        int64_t before = m_s.now;
        m_s.now += int64_t(m_z.cyc - c0) * 5;
        // sixteen interrupts, four lines apart, around the end of the picture; the last also says it's about to start
        int a = int(before - m_s.frameAt) - 256 * 4, b = int(m_s.now - m_s.frameAt) - 256 * 4;
        int la = a < 0 ? -1 : a / LINE, lb = b < 0 ? -1 : b / LINE;
        for (int i = la + 1; i <= lb; i++)
            if ((i >= 222 && i <= 258 && (i - 222) % 4 == 0) || (i <= 20 && i % 4 == 0)) m_s.irq |= uint8_t((i == 20 ? 3 : 2) & m_s.irqOn);
    }
    m_s.frameAt += FRAME;
    audioTo(m_s.now);
}

void Pv1000Core::audioTo(int64_t t)
{
    static const int vol[3] = { 0x1000, 0x1800, 0x2000 };
    const double per = 17897725.0 / 1024 / 44100;
    for (; m_s.audioAt + 1024 <= t; m_s.audioAt += 1024) {
        for (auto& v : m_s.voice) { v.count++; if (v.period && v.count >= v.period) { v.count = 0; v.val ^= 1; } }
        int sum = 0;
        if (m_s.mix & 2) {
            if (m_s.mix & 1) sum = (m_s.voice[0].val ^ m_s.voice[1].val) * vol[0] + (m_s.voice[1].val ^ m_s.voice[2].val) * vol[1];
            else sum = m_s.voice[0].val * vol[0] + m_s.voice[1].val * vol[1];
            sum += m_s.voice[2].val * vol[2];
        }
        for (m_s.pos += 1; m_s.pos >= per; m_s.pos -= per) {
            float o = float(sum) - m_hpIn + 0.995f * m_hpOut;
            m_hpIn = float(sum); m_hpOut = o;
            if (m_audio.size() < 44100) m_audio.push_back(int16_t(std::clamp(o, -32000.f, 32000.f)));
        }
    }
}

size_t Pv1000Core::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

bool Pv1000Core::saveState(std::vector<uint8_t>& out)
{
    z80 z = m_z; z.userdata = nullptr; z.read_byte = nullptr; z.write_byte = nullptr; z.port_in = nullptr; z.port_out = nullptr;
    out.assign({ 'P', 'V', '1', '1' });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(&z, sizeof(z)); put(&m_s, sizeof(m_s));
    return true;
}
bool Pv1000Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(z80) + sizeof(m_s) || std::memcmp(in.data(), "PV11", 4)) return false;
    z80 k = m_z;
    std::memcpy(&m_z, &in[4], sizeof(z80)); std::memcpy(&m_s, &in[4 + sizeof(z80)], sizeof(m_s));
    m_z.userdata = k.userdata; m_z.read_byte = k.read_byte; m_z.write_byte = k.write_byte; m_z.port_in = k.port_in; m_z.port_out = k.port_out;
    m_audio.clear();
    return true;
}
