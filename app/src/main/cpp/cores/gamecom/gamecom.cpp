// PocketPlug - Tiger Electronics Game.com. See gamecom.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "gamecom.h"
#include <algorithm>
#include <cstring>
#include <fstream>
#include <iterator>

namespace {
enum { IE0 = 0x10, IE1 = 0x11, P0 = 0x14, P1, P2, P3, PS0 = 0x1e, PS1, MMU1 = 0x25, LCDC = 0x30, LCH, LCV, DMC = 0x34, DMX1, DMY1, DMDX, DMDY, DMX2, DMY2, DMPL, DMBR, DMVP,
       SGC = 0x40, SG0L = 0x42, SG1L = 0x44, SG0TH = 0x46, SG1TH = 0x48, SG2L = 0x4a, SG2TH = 0x4c, SGDA = 0x4e, TM0C = 0x50, TM0D, TM1C, TM1D, CLKT, SG0W = 0x60, SG1W = 0x70 };
constexpr double CLOCK = 11059200.0 / 2;
constexpr uint32_t MENU[6] = { 0xc7bb833f, 0x0bd5e741, 0xd3f0c363, 0x2fbfda46, 0xd0307038, 0x8ea2d3cf }, ASKS = 0x6b412465;
}

GameComCore::GameComCore() : m_frame(200 * 160, 0xffdfff8f), m_shade(200 * 160, 0.f)
{
    m_cpu.m_rd = [this](uint32_t a) { return read(a & 0xffff); };
    m_cpu.m_wr = [this](uint32_t a, uint8_t d) { write(a & 0xffff, d); };
    m_cpu.m_timer_func = [this](int c) { timers(c); };
    m_cpu.m_dma_func = [this](int) { if (m_s.ram[DMC] & 0x80) dma(); };
}

bool GameComCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    bool in = false;
    for (auto& r : roms) {
        if (r.name == "internal.bin" && r.data.size() == 0x1000) { std::copy(r.data.begin(), r.data.end(), m_inner); in = true; }
        if (r.name == "external.bin" && r.data.size() == 0x40000) m_kernel = r.data;
    }
    if (!in || m_kernel.empty()) { error = in ? "Missing external.bin (from gamecom.zip)" : "Missing internal.bin (from gamecom.zip)"; return false; }
    reset();
    // the app hands over the cartridge as the last file
    if (const auto& r = roms.back(); r.name != "internal.bin" && r.name != "external.bin") return mediaInsert(0, r.path, error);
    return true;
}
void GameComCore::reset()
{
    uint8_t keep[0x2000]; std::memcpy(keep, m_s.keep, sizeof(keep));
    m_s = State(); std::memcpy(m_s.keep, keep, sizeof(keep)); m_s.noise = 1; m_s.slot = 2;
    m_s.ram[LCH] = 7; m_s.ram[LCV] = 0x27; m_s.ram[LCDC] = 0xb0;
    m_cpu.reset();
}

// 2 MB of the cartridge in use, smaller ones repeated, 1.75 MB at the end
uint8_t GameComCore::rom(size_t a) const
{
    if (m_s.slot > 1) return m_kernel[a % m_kernel.size()];
    const auto& c = m_cart[m_s.slot];
    if (c.empty()) return 0xff;
    a &= 0x1fffff;
    if (c.size() == 0x1c0000) return a < 0x40000 ? 0xff : c[a - 0x40000];
    return c[a % c.size()];
}

uint8_t GameComCore::read(uint32_t a) const
{
    if (a < 0x400) return m_s.ram[a];
    if (a < 0x1000) return 0;
    if (a < 0x2000) return m_inner[a & 0xfff];
    if (a < 0xa000) {
        const uint8_t b = m_s.ram[MMU1 + ((a >> 13) - 1)];
        const size_t at = size_t(b) << 13 | (a & 0x1fff);
        return b < 0x20 ? m_kernel[at] : m_s.slot > 1 ? 0xff : rom(at);
    }
    return a < 0xe000 ? 0 : m_s.keep[a & 0x1fff];
}

void GameComCore::write(uint32_t a, uint8_t d)
{
    if (a >= 0xe000) { if (m_s.keep[a & 0x1fff] != d) { m_s.keep[a & 0x1fff] = d; m_s.dirty = 1; } return; }
    if (a >= 0xa000) { m_s.video[a - 0xa000] = d; return; }
    if (a >= 0x400) return;
    switch (a) {
    case P1: case P2: m_s.ram[a] = d; keys(); return;
    case P3: m_s.slot = (d & 0xc0) == 0x40 ? 0 : (d & 0xc0) == 0x80 ? 1 : 2; break;
    case DMBR: d &= 0x7f; break;
    case TM0D: case TM1D: m_s.t[(a - TM0D) / 2].top = d; d = 0; break;
    case TM0C: case TM1C: {
        static const uint32_t limit[8] = { 2, 1024, 2048, 4096, 8192, 16384, 32768, 65536 };
        auto& t = m_s.t[(a - TM0C) / 2]; t.on = d >> 7; t.max = limit[d & 7] / 2; t.count = 0; m_s.ram[a + 1] = 0; break;
    }
    case CLKT: if (!(d & 0x80)) d &= 0xc0; m_s.second = 0; break;
    }
    m_s.ram[a] = d;
}

// P1 and P2 choose a column of the panel, or one of two groups of buttons; P0 and the low bits of P1 answer
void GameComCore::keys()
{
    const bool tap = m_s.menu > 10 && m_s.menu < 25, touch = m_touch || tap; const float tx = tap ? 0.15f : m_x, ty = tap ? 0.25f : m_y;
    const uint16_t mux = uint16_t(m_s.ram[P1] | m_s.ram[P2] << 8);
    auto b = [&](int i, int to) { return m_in >> i & 1 ? 1 << to : 0; };
    if (mux == 0x7fff) {
        int v = b(2, 0) | b(3, 1) | b(0, 2) | b(1, 3) | b(8, 4) | b(9, 5) | b(10, 6) | b(4, 7) | (m_s.asks >> 3 & 1) << 7 | b(5, 8) | b(6, 9);
        m_s.ram[P0] = uint8_t(~v); m_s.ram[P1] = uint8_t((m_s.ram[P1] & 0xfc) | (~v >> 8 & 3));
    } else if (mux == 0xffff) {
        m_s.ram[P0] = uint8_t((m_s.ram[P0] & 0xfc) | (~(b(11, 0) | b(7, 1)) & 3)); m_s.ram[P1] = 0xff;
    } else for (int c = 0; c < 13; c++) if (mux == uint16_t(~(4 << c))) {
        int v = touch && std::clamp(int(tx * 200) / 16, 0, 12) == c ? 1 << std::clamp(int(ty * 160) / 16, 0, 9) : 0;
        m_s.ram[P0] = uint8_t(~v); m_s.ram[P1] = uint8_t((m_s.ram[P1] & 0xfc) | (~v >> 8 & 3));
    }
}

void GameComCore::timers(int c)
{
    for (int i = 0; i < 2; i++) {
        auto& t = m_s.t[i];
        if (!t.on) continue;
        uint8_t& n = m_s.ram[TM0D + i * 2];
        for (t.count += uint32_t(c); t.count >= t.max; ) {
            t.count -= t.max;
            if (++n < t.top) continue;
            n = 0;
            if (m_s.ram[IE0 + i] & 0x40 && m_s.ram[PS1] & 1 && (i == 0 || (m_s.ram[PS0] & 7) < 4)) m_cpu.line(i ? Sm8500::TIM1_INT : Sm8500::TIM0_INT, 1);
        }
    }
    if (m_s.ram[CLKT] & 0x80 && (m_s.second += c / CLOCK) >= (m_s.ram[CLKT] & 0x40 ? 60 : 1)) {
        m_s.second = 0;
        m_s.ram[CLKT] = uint8_t((m_s.ram[CLKT] & 0xc0) | ((m_s.ram[CLKT] + 1) & 0x3f));
        m_cpu.line(Sm8500::CK_INT, 1);
    }
    sound(c);
}

// copies a rectangle of points, four to a byte, between the picture, the ROM and the extra memory
void GameComCore::dma()
{
    const uint8_t* r = m_s.ram; const uint8_t c = r[DMC], mode = c & 6;
    int sw = r[LCH] & 0x20 ? 50 : 40, dw = sw; const int ax = c & 8 ? -1 : 1;
    const int from = r[DMVP] & 1 ? 0x2000 : 0, to = r[DMVP] & 2 ? 0x2000 : 0;
    if (mode == 2 || mode == 4) sw = 64;
    if (mode == 6) dw = 64;
    const size_t bank = size_t(r[DMBR]) << 14;
    auto get = [&](uint16_t a) -> uint8_t {
        if (mode == 2) return r[DMBR] < 16 ? m_kernel[bank | (a & 0x3fff)] : m_s.slot > 1 ? 0xff : rom(bank | (a & 0x3fff));
        return mode == 4 ? m_s.keep[a & 0x1fff] : m_s.video[from + (a & 0x1fff)];
    };
    uint8_t* out = mode == 6 ? m_s.keep : m_s.video + to;
    if (mode == 6) m_s.dirty = 1;
    uint16_t sl = uint16_t(sw * r[DMY1] + (r[DMX1] >> 2)), dl = uint16_t(dw * r[DMY2] + (r[DMX2] >> 2));
    for (int y = 0; y <= r[DMDY]; y++) {
        uint16_t sa = sl, da = dl; int sx = r[DMX1] & 3, dx = r[DMX2] & 3;
        for (int x = 0; x <= r[DMDX]; x++) {
            const int p = get(sa) >> ((sx ^ 3) * 2) & 3, sh = (dx ^ 3) * 2;
            if (c & 1 || p) { uint8_t& q = out[da & 0x1fff]; q = uint8_t((q & ~(3 << sh)) | (r[DMPL] >> (p * 2) & 3) << sh); }
            sx += ax; if (sx < 0 || sx > 3) { sa = uint16_t(sa + ax); sx &= 3; }
            if (++dx > 3) { da++; dx = 0; }
        }
        sl = uint16_t(c & 0x10 ? sl - sw : sl + sw); dl = uint16_t(dl + dw);
    }
    m_s.ram[DMC] &= 0x7f;
    m_cpu.line(Sm8500::DMA_INT, 1);
}

// two channels with waves of 32 steps of 4 bits, one of noise, and the converter
void GameComCore::sound(int cycles)
{
    const uint8_t* r = m_s.ram; const double per = CLOCK / 44100;
    m_s.sum += float(cycles) * [&] {
        float v = 0; const uint8_t g = r[SGC];
        if (!(g & 0x80)) return v;
        for (int i = 0; i < 2; i++) if (g >> i & 1) {
            const int t = r[SG0TH + i * 2] << 8 | r[SG0TH + 1 + i * 2];
            if (!t) continue;
            for (m_s.v[i].left -= cycles * 0.5; m_s.v[i].left < 0; m_s.v[i].left += t) m_s.v[i].at = (m_s.v[i].at + 1) & 31;
            const int n = r[SG0W + i * 16 + (m_s.v[i].at >> 1)] >> (m_s.v[i].at & 1 ? 4 : 0) & 15;
            v += float(n - 8) * float(r[SG0L + i * 2] & 31) * 32.f;
        }
        if (g & 4) {
            const int t = r[SG2TH] << 8 | r[SG2TH + 1];
            if (t) {
                for (m_s.v[2].left -= cycles * 0.5; m_s.v[2].left < 0; m_s.v[2].left += t) m_s.noise = m_s.noise >> 1 | ((m_s.noise ^ m_s.noise >> 1) & 1) << 14;
                v += (m_s.noise & 1 ? 1.f : -1.f) * float(r[SG2L] & 31) * 180.f;
            }
        }
        if ((g & 0x8f) == 0x88) v += float(r[SGDA] - 128) * 90.f;
        return v;
    }();
    m_s.acc += cycles;
    if (m_s.acc < per) return;
    m_s.acc -= per;
    float a = m_s.sum / float(per), o = a - m_s.hpIn + 0.995f * m_s.hpOut;
    m_s.hpIn = a; m_s.hpOut = o; m_s.sum = 0;
    if (m_audio.size() < 8192) m_audio.push_back(int16_t(std::clamp(o, -32000.f, 32000.f)));
}

// the picture lies on its side in memory: 40 bytes are a column
void GameComCore::line(int x)
{
    static const uint8_t maps[4][4] = { { 4, 3, 2, 0 }, { 4, 3, 1, 0 }, { 4, 3, 1, 0 }, { 4, 2, 1, 0 } };
    static const float dark[5] = { 1.f, 0.78f, 0.52f, 0.27f, 0.f };
    const uint8_t c = m_s.ram[LCDC]; const uint8_t* p = &m_s.video[(c & 0x40 ? 0x2000 : 0) + 40 * x];
    for (int y = 0; y < 160; y++) {
        const float on = c & 0x80 ? dark[maps[c >> 4 & 3][p[y >> 2] >> ((y & 3) ^ 3) * 2 & 3]] : 0.f;
        float& s = m_shade[size_t(y * 200 + x)]; s += (on - s) * 0.6f;              // the LCD is slow
        auto mix = [&](int a, int b) { return uint32_t(float(a) + float(b - a) * s); };
        m_frame[size_t(y * 200 + x)] = 0xff000000 | (m_grey ? mix(0xd8, 0x18) << 16 | mix(0xd8, 0x18) << 8 | mix(0xd8, 0x18) : mix(0xb9, 0x1c) << 16 | mix(0xc4, 0x28) << 8 | mix(0x94, 0x20));
    }
}

bool GameComCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    std::ifstream f(path, std::ios::binary);
    std::vector<uint8_t> d { std::istreambuf_iterator<char>(f), {} };
    if (drive == 1) { if (d.size() == sizeof(m_s.keep)) std::copy(d.begin(), d.end(), m_s.keep); m_s.dirty = 0; return true; }
    const size_t n = d.size();
    if (n != 0x8000 && n != 0x40000 && n != 0x80000 && n != 0x100000 && n != 0x1c0000 && n != 0x200000) { error = "Not a Game.com cartridge"; return false; }
    m_cart[drive == 2] = d; reset();
    return true;
}
bool GameComCore::mediaSave(int drive, const std::string& path)
{
    if (drive != 1 || !m_s.dirty) return false;
    std::ofstream f(path, std::ios::binary);
    f.write(reinterpret_cast<const char*>(m_s.keep), sizeof(m_s.keep));
    if (!f.good()) return false;
    m_s.dirty = 0;
    return true;
}

// with a cartridge in: A for "data found", and a tap on the cartridge when the main menu is there, known by its calculator
void GameComCore::autoStart()
{
    if (m_s.frames > 1500 || m_cart[0].empty() || m_s.started) return;
    m_s.frames++;
    uint32_t sum = 2166136261u; const uint8_t* p = &m_s.video[m_s.ram[LCDC] & 0x40 ? 0x2000 : 0];
    for (int x = 8; x < 56; x++) for (int y = 25; y < 34; y++) sum = (sum ^ p[x * 40 + y]) * 16777619u;
    m_s.asks = sum == ASKS ? uint8_t(m_s.asks + 1) : 0;
    if (m_s.menu) { if (++m_s.menu > 40) m_s.started = 1; }
    else if (std::find(MENU, MENU + 6, sum) != MENU + 6) m_s.menu = 1;
}

void GameComCore::runFrame()
{
    autoStart();
    const int per = int(CLOCK / 59.732155 / 200);
    for (int x = 0; x < 200; x++) {
        line(x);
        for (m_s.cycles += per; m_s.cycles > 0; ) m_s.cycles -= m_cpu.step();
    }
    m_cpu.line(Sm8500::LCDC_INT, 1);
}

size_t GameComCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out); m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

bool GameComCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'G', 'C', 'M', '1' });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(&m_cpu.s, sizeof(m_cpu.s)); put(&m_s, sizeof(m_s));
    return true;
}
bool GameComCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_cpu.s) + sizeof(m_s) || std::memcmp(in.data(), "GCM1", 4)) return false;
    std::memcpy(&m_cpu.s, &in[4], sizeof(m_cpu.s)); std::memcpy(&m_s, &in[4 + sizeof(m_cpu.s)], sizeof(m_s)); m_audio.clear();
    return true;
}
