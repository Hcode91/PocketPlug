// PocketPlug - Epoch Super Cassette Vision. See scv.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "scv.h"
#include <algorithm>
#include <cstring>
#include <fstream>
#include <iterator>

SuperCassetteVisionCore::SuperCassetteVisionCore() : m_frame(192 * 222, 0xff000000)
{
    m_cpu.rd = [this](uint16_t a) { return read(a); };
    m_cpu.wr = [this](uint16_t a, uint8_t d) { write(a, d); };
    m_cpu.m_pa_out_cb = [this](uint8_t d) { m_s.pa = d; };
    m_cpu.m_pb_in_cb = [this](uint8_t) -> uint8_t {
        uint8_t v = 0;
        auto b = [&](int i, int to) { if (m_in >> i & 1) v |= uint8_t(1 << to); };
        if (!(m_s.pa & 1)) { b(0, 0); b(2, 1); b(4, 2); b(8, 3); b(10, 4); b(12, 5); }
        if (!(m_s.pa & 2)) { b(3, 0); b(1, 1); b(5, 2); b(11, 3); b(9, 4); b(13, 5); }
        for (int i = 0; i < 6; i++) if (!(m_s.pa >> (i + 2) & 1)) { b(16 + i * 2, 6); b(17 + i * 2, 7); }
        return uint8_t(~v);
    };
    m_cpu.m_pc_in_cb = [this](uint8_t) -> uint8_t { return m_in >> 28 & 1 ? 0 : 1; };
    m_cpu.m_pc_out_cb = [this](uint8_t d) { if (!(d & 8)) m_snd.reset(); m_s.pc = d; };
    m_snd.m_pb_out_cb = [this](uint8_t d) { m_cpu.line(Upd7801::UPD7810_INTF1, d & 1); };
}

bool SuperCassetteVisionCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        if (r.name == "upd7801g.s01" && r.data.size() == 0x1000) { std::copy(r.data.begin(), r.data.end(), m_rom); got |= 1; }
        if (r.name == "epochtv.chr.s02" && r.data.size() == 0x400) { std::copy(r.data.begin(), r.data.end(), m_font); got |= 2; }
        if (r.name == "upd1771c-017.s03" && r.data.size() == 0x400) { for (int i = 0; i < 0x200; i++) m_snd.rom[i] = uint16_t(r.data[size_t(i) * 2] | r.data[size_t(i) * 2 + 1] << 8); got |= 4; }
    }
    static const char* const names[3] = { "upd7801g.s01", "epochtv.chr.s02", "upd1771c-017.s03" };
    for (int i = 0; i < 3; i++) if (!(got >> i & 1)) { error = std::string("Missing ") + names[i] + " (from scv.zip)"; return false; }
    reset();
    // the app hands over the cartridge as the last file
    if (const auto& r = roms.back(); r.name != names[0] && r.name != names[1] && r.name != names[2]) return mediaInsert(0, r.path, error);
    return true;
}
void SuperCassetteVisionCore::reset()
{
    uint8_t keep[0x2000]; std::memcpy(keep, m_s.ram, sizeof(keep));
    m_s = State(); std::memcpy(m_s.ram, keep, sizeof(keep));
    m_snd.reset(); m_cpu.reset();
}

uint8_t SuperCassetteVisionCore::read(uint16_t a) const
{
    if (a < 0x1000) return m_rom[a];
    if (a >= 0xff80) return m_s.inner[a & 0x7f];
    if (a >= 0x8000) {
        if (m_cart.empty()) return 0xff;
        if (m_ramSize == 0x2000 && a >= 0xe000 && m_s.pc & 0x20) return m_s.ram[a & 0x1fff];
        if (m_ramSize == 0x1000 && a >= 0xf000 && m_s.pc & 0x40) return m_s.ram[a & 0xfff];
        const size_t n = m_cart.size(), bank = n > 0x10000 ? size_t(m_s.pc >> 5 & 3) : n > 0x8000 ? size_t(m_s.pc >> 5 & 1) : 0;
        return m_cart[(bank * 0x8000 + (a & 0x7fff)) % n];
    }
    return a >= 0x2000 && a < 0x3404 ? m_s.video[a - 0x2000] : 0xff;
}
void SuperCassetteVisionCore::write(uint16_t a, uint8_t d)
{
    if (a >= 0xff80) m_s.inner[a & 0x7f] = d;
    else if (a >= 0x2000 && a < 0x3404) m_s.video[a - 0x2000] = d;
    else if (a == 0x3600) { m_s.lateByte = d; m_s.late = 1; }           // arrives a moment later, after the chip's own writing there
    else if (m_ramSize == 0x2000 && a >= 0xe000 && m_s.pc & 0x20) { m_s.ram[a & 0x1fff] = d; m_s.dirty = 1; }
    else if (m_ramSize == 0x1000 && a >= 0xf000 && m_s.pc & 0x40) { m_s.ram[a & 0xfff] = d; m_s.dirty = 1; }
}

bool SuperCassetteVisionCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    std::ifstream f(path, std::ios::binary);
    std::vector<uint8_t> d { std::istreambuf_iterator<char>(f), {} };
    if (drive == 1) {                           // what the cartridge's battery kept
        if (d.size() == size_t(m_ramSize)) std::copy(d.begin(), d.end(), m_s.ram);
        m_s.dirty = 0; return true;
    }
    if (d.size() < 0x1000 || d.size() > 0x20000) { error = "Not a Super Cassette Vision cartridge"; return false; }
    if (d.size() == 0xa000) {                   // 32 KB and 8 KB: the small chip stands at the end of the second half
        std::vector<uint8_t> n(d.begin(), d.begin() + 0x8000);
        n.insert(n.end(), d.begin(), d.begin() + 0x6000); n.insert(n.end(), d.begin() + 0x8000, d.end()); d = n;
    }
    uint32_t c = ~0u;
    for (uint8_t b : d) { c ^= b; for (int i = 0; i < 8; i++) c = c >> 1 ^ (c & 1 ? 0xedb88320u : 0); }
    c = ~c;
    m_ramSize = c == 0xca965c2b || c == 0x5971940f || c == 0xcc4fb04d || c == 0x84005c4c ? 0x2000 : c == 0xcb69903d ? 0x1000 : 0;
    std::memset(m_s.ram, 0, sizeof(m_s.ram));
    m_cart = d; reset();
    return true;
}
bool SuperCassetteVisionCore::mediaSave(int drive, const std::string& path)
{
    if (drive != 1 || !m_ramSize || !m_s.dirty) return false;
    std::ofstream f(path, std::ios::binary);
    f.write(reinterpret_cast<const char*>(m_s.ram), m_ramSize);
    if (!f.good()) return false;
    m_s.dirty = 0;
    return true;
}

// ---- picture ----
void SuperCassetteVisionCore::object(int x, int y, int tile, uint8_t col, bool left, bool right, bool top, bool bottom, int clip)
{
    x &= 255;
    // two lines from every four bytes: high halves, then low halves
    for (int j = clip * 4, yy = y + clip * 2; j < 32; j += 4, yy += 2) {
        if (!(j < 16 ? top : bottom)) continue;
        for (int b = 0; b < 4; b++) {
            if (!(b < 2 ? left : right)) continue;
            const uint8_t v = m_s.video[tile * 32 + j + b];
            for (int k = 0; k < 2; k++) for (int i = 0; i < 4; i++) {
                int px = ((x + b * 4) & 255) - 4 + i, py = ((yy + k) & 255) + 2;
                if ((k ? v & 15 : v >> 4) & 8 >> i && px >= 0 && px < 256 && py < 256) m_dot[py * 256 + px] = col;
            }
        }
    }
}

void SuperCassetteVisionCore::draw()
{
    static const uint8_t two[2][16] = { { 0, 15, 12, 13, 10, 11, 8, 9, 6, 7, 4, 5, 2, 3, 1, 1 }, { 0, 1, 8, 11, 2, 3, 10, 9, 4, 5, 12, 13, 6, 7, 14, 15 } };
    static const uint32_t pal[16] = { 0xff00009b, 0xff000000, 0xff0000ff, 0xffa100ff, 0xff00ff00, 0xffa0ff9d, 0xff00ffff, 0xff00a100,
                                      0xffff0000, 0xffffa100, 0xffff00ff, 0xffffa09f, 0xffffff00, 0xffa3a000, 0xffa1a09d, 0xffffffff };
    const uint8_t* v = m_s.video; const uint8_t mode = v[0x1400];
    const uint8_t fg = v[0x1403] >> 4, bg = v[0x1403] & 15, gfg = v[0x1401] >> 4, gbg = v[0x1401] & 15;
    const int cx = (v[0x1402] & 15) * 2, cy = v[0x1402] >> 4;
    std::memset(m_dot, gbg, sizeof(m_dot));
    for (int y = 0; y < 16; y++) {
        const bool ty = (y < cy) != bool(mode & 0x80);
        for (int x = 0; x < 32; x++) {
            const bool tx = (x < cx) != bool(mode & 0x40);
            const uint8_t d = v[0x1000 + y * 32 + x]; uint8_t* p = &m_dot[y * 16 * 256 + x * 8];
            if (tx && ty) { for (int i = 0; i < 16; i++) for (int j = 0; j < 8; j++) p[i * 256 + j] = i < 8 && m_font[(d & 127) * 8 + i] & 0x80 >> j ? fg : bg; }
            else if ((mode & 3) == 1) { for (int i = 0; i < 16; i++) for (int j = 0; j < 8; j++) if (d & 0x80 >> (i / 4 * 2 + j / 4)) p[i * 256 + j] = gfg; }
            else if ((mode & 3) == 3) { for (int i = 0; i < 16; i++) { uint8_t c = i < 8 ? d >> 4 : d & 15; if (c) std::memset(p + i * 256, c, 8); } }
        }
    }
    if (mode & 0x10) for (int i = 0; i < (mode & 4 ? 64 : 128); i++) {
        const uint8_t* s = &v[0x1200 + i * 4];
        int y = s[0] & 0xfe, x = s[2] & 0xfe, clip = s[1] >> 4, tile = s[3] & 127; uint8_t col = s[1] & 15;
        bool tall = s[0] & 1, wide = s[2] & 1, left = true, right = true, top = true, bottom = true;
        if (!col || !y) continue;
        if (s[3] & 0x80) {
            if (tile & 0x40) { if (tall) { y = (y - 8) & 255; top = false; tall = false; } else bottom = false; }
            if (wide) { x = (x - 8) & 255; left = false; wide = false; } else right = false;
        }
        object(x, y, tile, col, left, right, top, bottom, clip);
        if (mode & 0x20 && i & 0x20) {
            if (wide || tall) object(x, y, tile ^ (8 * wide + tall), two[i >> 4 & 1][col], left, right, top, bottom, clip);
            continue;
        }
        if (wide) object(x + 16, y, tile | 8, col, true, true, top, bottom, clip);
        if (tall) {
            clip = clip & 8 ? clip & 7 : 0;
            object(x, y + 16, tile | 1, col, left, right, true, true, clip);
            if (wide) object(x + 16, y + 16, tile | 9, col, true, true, true, true, clip);
        }
    }
    for (int y = 0; y < 222; y++) for (int x = 0; x < 192; x++) m_frame[size_t(y * 192 + x)] = pal[m_dot[(y + 23) * 256 + x + 24]];
}

// ---- time: both processors, a few clocks of the 12 MHz they share at a time ----
void SuperCassetteVisionCore::run(int clocks)
{
    while (clocks > 0) {
        const int n = 24; clocks -= n;
        m_s.cpuLeft += n; m_s.sndLeft += n;
        while (m_s.cpuLeft > 0) m_s.cpuLeft -= m_cpu.step() * 2 * 3;
        while (m_s.sndLeft > 0) {
            if (m_s.late && ++m_s.late > 2) { m_snd.pa_w(m_s.lateByte); m_s.late = 0; }
            m_s.sndLeft -= m_s.pc & 8 ? m_snd.step() * 2 : 16;
        }
        const double per = 12000000.0 / n / 44100;
        m_s.sum += float(m_snd.level());
        if ((m_s.acc += 1) < per) continue;
        m_s.acc -= per;
        float v = m_s.sum / float(per) * 60.f, o = v - m_s.hpIn + 0.995f * m_s.hpOut;
        m_s.hpIn = v; m_s.hpOut = o; m_s.sum = 0;
        if (m_audio.size() < 8192) m_audio.push_back(int16_t(std::clamp(o, -32000.f, 32000.f)));
    }
}

void SuperCassetteVisionCore::runFrame()
{
    for (int l = 0; l < 262; l++) {
        if (l == 0) m_cpu.line(Upd7801::UPD7810_INTF2, 0);
        if (l == 240) { draw(); m_cpu.line(Upd7801::UPD7810_INTF2, 1); }
        m_s.lineLeft += 7643;                   // 12 MHz * 456 / 7159090 = 764.34
        int n = m_s.lineLeft / 10; m_s.lineLeft -= n * 10;
        int whole = n / 24 * 24; m_s.lineLeft += (n - whole) * 10;
        run(whole);
    }
}

size_t SuperCassetteVisionCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out); m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

void SuperCassetteVisionCore::memory(std::vector<MemRegion>& out)
{
    // in the order and at the addresses the processor has them, which is how RetroAchievements counts
    static const uint8_t none[0x7f80] {};
    out.push_back({ "low", none, 0x2000 });
    out.push_back({ "video", m_s.video, sizeof(m_s.video) });
    out.push_back({ "gap", none, 0x8000 - 0x2000 - sizeof(m_s.video) });
    const size_t ram = size_t(m_ramSize) > 0 ? size_t(m_ramSize) : 0;
    out.push_back({ "cart", none, 0x7f80 - (ram ? ram - 0x80 : 0) });
    if (ram) out.push_back({ "cartram", m_s.ram, ram - 0x80 });
    out.push_back({ "ram", m_s.inner, sizeof(m_s.inner) });
}

bool SuperCassetteVisionCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'S', 'C', 'V', '1' });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(m_cpu.state(), m_cpu.stateSize()); put(&m_snd.s, sizeof(m_snd.s)); put(&m_s, sizeof(m_s));
    return true;
}
bool SuperCassetteVisionCore::loadState(const std::vector<uint8_t>& in)
{
    size_t n = m_cpu.stateSize();
    if (in.size() != 4 + n + sizeof(m_snd.s) + sizeof(m_s) || std::memcmp(in.data(), "SCV1", 4)) return false;
    std::memcpy(m_cpu.state(), &in[4], n); std::memcpy(&m_snd.s, &in[4 + n], sizeof(m_snd.s)); std::memcpy(&m_s, &in[4 + n + sizeof(m_snd.s)], sizeof(m_s));
    m_audio.clear();
    return true;
}
