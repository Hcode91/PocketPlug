// PocketPlug - Epoch Game Pocket Computer. See gamepock.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "gamepock.h"
#include <algorithm>
#include <cstring>
#include <fstream>
#include <iterator>

GamePocketCore::GamePocketCore() : m_frame(75 * 64, 0xffffffff), m_shade(75 * 64, 0.f)
{
    m_cpu.rd = [this](uint16_t a) -> uint8_t {
        if (a < 0x1000) return m_rom[a];
        if (a >= 0x4000 && a < 0xc000) return size_t(a - 0x4000) < m_cart.size() ? m_cart[size_t(a - 0x4000)] : 0xff;
        if (a >= 0xff80) return m_s.inner[a & 0x7f];
        return a >= 0xc000 && a < 0xd000 ? m_s.ram[a & 0x7ff] : 0xff;
    };
    m_cpu.wr = [this](uint16_t a, uint8_t d) { if (a >= 0xff80) m_s.inner[a & 0x7f] = d; else if (a >= 0xc000 && a < 0xd000) m_s.ram[a & 0x7ff] = d; };
    m_cpu.m_pa_out_cb = [this](uint8_t d) { control(d); };
    m_cpu.m_pb_out_cb = [this](uint8_t d) { m_s.data = d; };
    m_cpu.m_pc_in_cb = [this](uint8_t) -> uint8_t {
        uint8_t v = 0;
        auto b = [&](int i, int to) { if (m_in >> i & 1) v |= uint8_t(1 << to); };
        if (m_s.control & 0x80) { b(2, 0); b(0, 1); b(8, 2); b(4, 3); b(6, 4); }
        if (m_s.control & 0x40) { b(3, 0); b(1, 1); b(9, 2); b(5, 3); b(7, 4); }
        return uint8_t(~v);
    };
    m_cpu.m_to_func = [this](int v) { m_s.beep = uint8_t(v); };
}

bool GamePocketCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    bool in = false;
    for (auto& r : roms) if (r.name == "egpcboot.bin" && r.data.size() == 0x1000) { std::copy(r.data.begin(), r.data.end(), m_rom); in = true; }
    if (!in) { error = "Missing egpcboot.bin (from gamepock.zip)"; return false; }
    reset();
    // the app hands over the cartridge as the last file
    if (const auto& r = roms.back(); r.name != "egpcboot.bin") return mediaInsert(0, r.path, error);
    return true;
}
void GamePocketCore::reset()
{
    m_s = State();
    for (auto& l : m_s.lcd) l.up = l.off = 1;
    m_cpu.reset();
}

// bits 3-5 choose the chips, 2 = data or a command, 1 = now
void GamePocketCore::control(uint8_t d)
{
    if (~d & m_s.control & 2) for (int i = 0; i < 3; i++) if (d >> (i + 3) & 1) {
        Lcd& l = m_s.lcd[i]; const uint8_t v = m_s.data;
        if (d & 4) { l.ram[l.x & 3][l.y % 50] = v; l.y = uint8_t(l.up ? (l.y + 1) % 50 : (l.y + 49) % 50); }
        else if (v == 0x38) l.off = 1;
        else if (v == 0x39) l.off = 0;
        else if (v == 0x3a) l.up = 0;
        else if (v == 0x3b) l.up = 1;
        else if ((v & 0x3f) == 0x3e) l.page = v >> 6;
        else if ((v & 0x3f) < 50) { l.x = v >> 6; l.y = v & 0x3f; }
    }
    m_s.control = d;
}

bool GamePocketCore::mediaInsert(int, const std::string& path, std::string& error)
{
    std::ifstream f(path, std::ios::binary);
    std::vector<uint8_t> d { std::istreambuf_iterator<char>(f), {} };
    if (d.size() < 0x1000 || d.size() > 0x8000) { error = "Not a Game Pocket Computer cartridge"; return false; }
    m_cart = d; reset();
    return true;
}

void GamePocketCore::runFrame()
{
    const double perSecond = 6000000.0 / 4, per = perSecond / 44100;
    m_s.cycles += perSecond / 60;
    while (m_s.cycles > 0) {
        int c = m_cpu.step(); m_s.cycles -= c;
        for (; c > 0; c--) {
            m_s.sum += m_s.beep ? 7000.f : 0.f;
            if ((m_s.acc += 1) < per) continue;
            m_s.acc -= per;
            float v = m_s.sum / float(per), o = v - m_s.hpIn + 0.995f * m_s.hpOut;
            m_s.hpIn = v; m_s.hpOut = o; m_s.sum = 0;
            if (m_audio.size() < 8192) m_audio.push_back(int16_t(std::clamp(o, -32000.f, 32000.f)));
        }
    }
    // the first chip has the upper left, mirrored, the second the lower left, the third both halves of the right
    for (int y = 0; y < 64; y++) for (int x = 0; x < 75; x++) {
        const int chip = x >= 50 ? 2 : y / 32, sy = y & 31, sx = chip == 0 ? 49 - x : chip == 1 ? x : x - 50 + (y / 32) * 25;
        const Lcd& l = m_s.lcd[chip];
        const int z = (sy + l.page * 8) & 31;
        const float on = !l.off && l.ram[z >> 3][sx] >> (z & 7) & 1 ? 1.f : 0.f;
        float& s = m_shade[size_t(y * 75 + x)]; s += (on - s) * 0.55f;
        auto mix = [&](int a, int b) { return uint32_t(float(a) + float(b - a) * s); };
        m_frame[size_t(y * 75 + x)] = 0xff000000 | mix(0xb4, 0x22) << 16 | mix(0xb9, 0x27) << 8 | mix(0x9c, 0x2a);
    }
}

size_t GamePocketCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out); m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

bool GamePocketCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'G', 'P', 'K', '1' });
    out.insert(out.end(), m_cpu.state(), m_cpu.state() + m_cpu.stateSize());
    auto p = reinterpret_cast<const uint8_t*>(&m_s); out.insert(out.end(), p, p + sizeof(m_s));
    return true;
}
bool GamePocketCore::loadState(const std::vector<uint8_t>& in)
{
    size_t n = m_cpu.stateSize();
    if (in.size() != 4 + n + sizeof(m_s) || std::memcmp(in.data(), "GPK1", 4)) return false;
    std::memcpy(m_cpu.state(), &in[4], n); std::memcpy(&m_s, &in[4 + n], sizeof(m_s)); m_audio.clear();
    return true;
}
