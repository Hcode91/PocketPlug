// PocketPlug - RCA COSMAC VIP. See vip.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "vip.h"
#include <algorithm>
#include <cstring>
#include <fstream>
#include <iterator>

bool CosmacVipCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    std::vector<uint8_t> chip8, game; bool rom = false;
    for (auto& r : roms) {
        if (r.data.empty()) continue;
        if (r.name == "cdpr566.u10" && r.data.size() == 0x200) { std::copy(r.data.begin(), r.data.end(), m_rom); rom = true; }
        else if (r.name == "chip8.bin" && r.data.size() == 0x200 && chip8.empty()) chip8 = r.data;
        else game = r.data;
    }
    if (!rom || chip8.empty()) { error = std::string("Missing ") + (rom ? "chip8.bin" : "cdpr566.u10") + " (from vip.zip)"; return false; }
    m_chip8 = chip8;
    return use(game, error);
}

bool CosmacVipCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive != 0) { error = "No such drive"; return false; }
    std::ifstream f(path, std::ios::binary); std::vector<uint8_t> d((std::istreambuf_iterator<char>(f)), {});
    if (d.empty()) { error = "The file couldn't be read"; return false; }
    return use(d, error);
}

bool CosmacVipCore::use(const std::vector<uint8_t>& game, std::string& error)
{
    std::vector<uint8_t> chip8 = m_chip8, was = m_game;
    bool whole = game.size() > 0x200 && std::equal(game.begin(), game.begin() + 64, chip8.begin());
    if (!whole) { chip8.insert(chip8.end(), game.begin(), game.end()); m_game = chip8; } else m_game = game;
    // the top of the memory is the interpreter's: 256 bytes of picture, and its variables
    if (m_game.size() > 0xea0) { m_game = was; error = "This program is too big for the COSMAC VIP: 3232 bytes at most"; return false; }
    reset();
    return true;
}

void CosmacVipCore::reset()
{
    m_s = State(); m_s.boot = 1;
    std::copy(m_game.begin(), m_game.end(), m_s.ram);
    if (m_game.size() == 0x200) { m_s.ram[0x200] = 0x12; m_s.ram[0x201] = 0x00; }      // no game: one that stands still
    m_cpu.reset();
}

bool CosmacVipCore::flag(int n) const
{
    int l = m_s.at / LINE;
    if (n == 1) return m_s.show && ((l >= FIRST - 4 && l < FIRST) || (l >= FIRST + 124 && l < FIRST + 128));
    if (n == 3) return (m_keys | m_typed) >> m_s.latch & 1;
    return false;
}

// the picture goes on, and takes the bus for eight cycles of each of its lines
void CosmacVipCore::cycles(int n)
{
    while (n-- > 0) {
        int l = m_s.at / LINE, c = m_s.at % LINE;
        m_s.at++;
        if (c == 2 && l >= FIRST && l < FIRST + 128) {
            uint32_t* p = &m_frame[size_t((l - FIRST + (H - 128) / 2) * W)];
            for (int i = 0; i < 8; i++) {
                uint8_t v = m_s.show ? m_cpu.dmaOut() : 0;
                for (int b = 7; b >= 0; b--, p += 4) std::fill_n(p, 4, v >> b & 1 ? 0xffffffffu : 0xff000000u);
            }
            if (m_s.show) m_s.at += 8;
        }
    }
}

void CosmacVipCore::runFrame()
{
    const int end = LINE * LINES;
    while (m_s.at < end) {
        int l = m_s.at / LINE;
        if (m_s.show && l >= FIRST - 2 && l < FIRST && m_cpu.interrupt()) { cycles(1); continue; }
        cycles(m_cpu.step());
    }
    m_s.at -= end;
    for (m_s.pos += 44100 / refreshRate(); m_s.pos >= 1; m_s.pos -= 1) {
        m_s.tone += 1400.0 / 44100; if (m_s.tone >= 1) m_s.tone -= 1;
        m_level += ((m_cpu.s.q ? 1.f : 0.f) - m_level) * 0.02f;
        if (m_audio.size() < 44100) m_audio.push_back(int16_t((m_s.tone < 0.5 ? 6000 : -6000) * m_level));
    }
}

size_t CosmacVipCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

bool CosmacVipCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'V', 'I', 'P', '1' });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(&m_cpu.s, sizeof(m_cpu.s)); put(&m_s, sizeof(m_s));
    return true;
}
bool CosmacVipCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_cpu.s) + sizeof(m_s) || std::memcmp(in.data(), "VIP1", 4)) return false;
    std::memcpy(&m_cpu.s, &in[4], sizeof(m_cpu.s)); std::memcpy(&m_s, &in[4 + sizeof(m_cpu.s)], sizeof(m_s));
    m_audio.clear();
    return true;
}
