// PocketPlug - Mattel Electronics Intellivision. See intv.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "intv.h"
#include <algorithm>
#include <cmath>
#include <cstring>
#include <fstream>
#include <iterator>

namespace {
struct Cart { uint32_t crc; int flags; struct { uint32_t at, words; } s[4]; };     // flags: 1 RAM at D000, 2 RAM at 8800, 4 two pages at F000, 8 for the ECS, 16 the ECS's own
const Cart CARTS[] = {
#include "carts.inc"
};
const uint8_t AY8914[16] = { 0, 2, 4, 11, 1, 3, 5, 12, 7, 6, 13, 8, 9, 10, 14, 15 };
uint32_t crc32(const std::vector<uint8_t>& d)
{
    uint32_t c = ~0u;
    for (uint8_t b : d) { c ^= b; for (int i = 0; i < 8; i++) c = c >> 1 ^ (c & 1 ? 0xedb88320u : 0); }
    return ~c;
}
std::vector<uint16_t> words(const std::vector<uint8_t>& d, size_t from, size_t n) { std::vector<uint16_t> o(n / 2); for (size_t i = 0; i < n / 2; i++) o[i] = uint16_t(d[from + i * 2] << 8 | d[from + i * 2 + 1]); return o; }
}

IntellivisionCore::IntellivisionCore(Model m) : m_model(m), m_rom(0x10000), m_frame(W * H, 0xff000000)
{
    m_cpu.ctx = this; m_cpu.rd = rd; m_cpu.wr = wr;
    m_ay.inA = [this] { return hand(m_swap ? 0 : 1); };            // the right-hand controller
    m_ay.inB = [this] { return hand(m_swap ? 1 : 0); };
    m_ay2.inA = [] { return uint8_t(0xff); };
    m_ay2.inB = [this] { uint8_t v = 0; for (int i = 0; i < 8; i++) if (!(m_ay2.s.regs[14] >> i & 1)) v |= m_board[i]; return uint8_t(~v); };
}

bool IntellivisionCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        if (m_model != INTV2 && r.name == "exec.bin" && r.data.size() == 0x2000) { m_exec = words(r.data, 0, 0x2000); got |= 1; }
        if (m_model == INTV2 && r.name == "ro-3-9506-010.ic6" && r.data.size() == 0x2200) { m_exec = words(r.data, 0, 0x2200); if (r.data[0x202] == 0x12) for (auto& w : m_exec) w = uint16_t(w << 8 | w >> 8); got |= 1; }      // (low bytes first in this one)
        if (r.name == "ro-3-9503-003.u21" && r.data.size() == 0x800) { std::copy(r.data.begin(), r.data.end(), m_grom); got |= 2; }
        if (r.name == "sp0256-012.bin" && r.data.size() == 0x800) m_voice.setRom(r.data.data(), r.data.size());
        static const char* const ecs[3] = { "ecs_rom.20", "ecs_rom.70", "ecs_rom.e0" };
        for (int i = 0; i < 3; i++) if (r.name == ecs[i] && r.data.size() == 0x2000) { m_ecsRom[i] = words(r.data, 0, 0x2000); got |= 4 << i; }
    }
    if (!(got & 1)) { error = m_model == INTV2 ? "Missing ro-3-9506-010.ic6 (from intv2.zip)" : "Missing exec.bin (from intv.zip)"; return false; }
    if (!(got & 2)) { error = "Missing ro-3-9503-003.u21 (from stic.zip)"; return false; }
    if (m_model == ECS && (got & 28) != 28) { error = "Missing the ECS's ROMs (from intv_ecs.zip)"; return false; }
    reset();
    // the app hands over the cartridge as the last file
    if (const auto& r = roms.back(); r.name != "exec.bin" && r.name != "ro-3-9506-010.ic6" && r.name != "ro-3-9503-003.u21" && r.name != "sp0256-012.bin" && r.name.compare(0, 8, "ecs_rom.")) return mediaInsert(0, r.path, error);
    return true;
}

// what stands where
void IntellivisionCore::map()
{
    std::fill(m_rom.begin(), m_rom.end(), uint8_t(0));
    auto put = [&](uint32_t at, const uint16_t* d, size_t n) { for (size_t i = 0; i < n && at + i < 0x10000; i++) { m_s.mem[at + i] = d[i]; m_rom[at + i] = 1; } };
    if (m_model == INTV2) { put(0x400, m_exec.data(), 0x100); put(0x1000, m_exec.data() + 0x100, 0x1000); }
    else put(0x1000, m_exec.data(), 0x1000);
    size_t p = 0;
    for (auto& s : m_segs) { if (s.at < 0x10000) put(s.at, &m_data[p], s.words); p += s.words; }
    for (uint32_t a = m_ramAt; a < m_ramEnd; a++) { m_s.mem[a] = 0; m_rom[a] = 2; }
    if (m_model == ECS) for (uint32_t a = 0x4000; a < 0x4800; a++) { m_s.mem[a] = 0; m_rom[a] = 2; }
}

void IntellivisionCore::reset()
{
    m_s = State(); map();
    m_s.page[2] = 1; m_s.page[14] = 1;
    m_s.row = 99;
    m_ay.reset(); m_ay2.reset(); m_voice.reset(); m_cpu.reset(0x1000);
}

void IntellivisionCore::keyEvent(int code, bool down)
{
    if (code >= 0 && code < 32) { uint16_t b = uint16_t(1 << (code & 15)); uint16_t& k = m_keys[code >> 4]; k = down ? k | b : k & ~b; }
    else if (code >= 64 && code < 128) { uint8_t b = uint8_t(1 << (code & 7)); uint8_t& k = m_board[(code - 64) >> 3]; k = down ? k | b : k & uint8_t(~b); }
}

// a hand controller: the disc's sixteen directions, twelve keys and three buttons share eight wires
uint8_t IntellivisionCore::hand(int p) const
{
    static const uint8_t disc[16] = { 0xfb, 0xeb, 0xe9, 0xf9, 0xfd, 0xed, 0xec, 0xfc, 0xfe, 0xee, 0xe6, 0xf6, 0xf7, 0xe7, 0xe3, 0xf3 };     // up, then clockwise
    static const uint8_t key[12] = { 0xb7, 0x7e, 0xbe, 0xde, 0x7d, 0xbd, 0xdd, 0x7b, 0xbb, 0xdb, 0x77, 0xd7 }, button[3] = { 0x5f, 0x9f, 0x3f };
    uint32_t j = m_in >> (p * 8); uint8_t v = 0xff;
    float x = m_stick[p * 2] + (j & 2 ? 1.f : 0) - (j & 1 ? 1.f : 0), y = m_stick[p * 2 + 1] + (j & 8 ? 1.f : 0) - (j & 4 ? 1.f : 0);
    if (x * x + y * y > 0.12f) v &= disc[int(std::lround(std::atan2(x, -y) * 8 / 3.14159265)) & 15];
    for (int i = 0; i < 12; i++) if (m_keys[p] >> i & 1) v &= key[i];
    for (int i = 0; i < 3; i++) if (j >> (i + 4) & 1) v &= button[i];
    return v;
}

uint16_t IntellivisionCore::stic(int r)
{
    uint16_t v = uint16_t(m_s.mem[r]);
    if (r < 8) return 0x3800 | (v & 0x7ff);
    if (r < 16) return 0x3000 | (v & 0xfff);
    if (r < 24) return v & 0x3fff;
    if (r < 32) return 0x3c00 | (v & 0x3ff);
    if (r == 0x21) m_s.stack = 1;
    if (r >= 0x28 && r < 0x2d) return 0x3ff0 | (v & 15);
    if (r == 0x30 || r == 0x31) return 0x3ff8 | (v & 7);
    return r == 0x32 ? 0x3ffc | (v & 3) : 0x3fff;
}

uint16_t IntellivisionCore::read(uint16_t a)
{
    const bool open = m_s.copy || !m_s.shake;
    if (a < 0x1000) {
        if (a < 0x40) return open ? stic(a) : a;
        if (a == 0x80 || a == 0x81) return m_voice.has() ? m_voice.spb640_r(a & 1) : 0;
        if (m_model == ECS && a >= 0xf0 && a < 0x100) { m_ay2.address(AY8914[a & 15]); return 0xff00 | m_ay2.read(); }
        if (a >= 0x1f0 && a < 0x200) { m_ay.address(AY8914[a & 15]); return m_ay.read(); }
        if (a >= 0x100 && a < 0x360) return uint16_t(m_s.mem[a]);
        return m_rom[a] ? uint16_t(m_s.mem[a]) : a >= 0x400 ? 0xffff : 0;
    }
    if (a >= 0x3000 && a < 0x4000) return a < 0x3800 ? 0xff00 | m_grom[a & 0x7ff] : open ? m_s.gram[a & 0x1ff] : a;
    if (m_model == ECS) {
        const int p = a >> 12;
        if (p == 2) return m_s.page[2] ? m_ecsRom[0][a & 0xfff] : 0xffff;
        if (p == 7 && !m_s.page[7]) return m_ecsRom[1][a & 0xfff];
        if (p == 14 && m_s.page[14]) return m_ecsRom[2][a & 0xfff];
        if (p == 15 && m_s.page[15] && m_second) { size_t q = 0; for (auto& s : m_segs) { if (s.at >= 0x10000) return m_data[q + (a & 0xfff)]; q += s.words; } }
    }
    return m_rom[a] ? uint16_t(m_s.mem[a]) : 0xffff;
}

void IntellivisionCore::write(uint16_t a, uint16_t d)
{
    const bool open = m_s.copy || !m_s.shake;
    if (a < 0x40) {
        if (!open) return;
        if (a >= 24 && a < 32) d &= uint16_t(~(1 << (a & 7)));
        if (a == 0x20) m_s.shake = 1;
        if (a == 0x21) m_s.stack = 0;
        if (a < 0x33) m_s.mem[a] = d;
        return;
    }
    if (a == 0x80 || a == 0x81) { if (m_voice.has()) m_voice.spb640_w(a & 1, d); return; }
    auto snd = [&](Ay8910& y) { int r = AY8914[a & 15]; if (r >= 8 && r <= 10 && d & 0x30) d = 0x10 | (d & 15); y.address(uint8_t(r)); y.write(uint8_t(d)); };
    if (m_model == ECS && a >= 0xf0 && a < 0x100) { snd(m_ay2); return; }
    if (a >= 0x1f0 && a < 0x200) { snd(m_ay); return; }
    if (a >= 0x100 && a < 0x1f0) { m_s.mem[a] = d & 0xff; return; }
    if (a >= 0x200 && a < 0x360) { m_s.mem[a] = d; return; }
    if (a >= 0x3800 && a < 0x4000) { if (open) m_s.gram[a & 0x1ff] = uint8_t(d); return; }
    if (m_rom[a] == 2) m_s.mem[a] = d & 0xff;
    const int p = a >> 12;
    if (m_model == ECS && (a & 0xfff) == 0xfff && (p == 2 || p == 7 || p == 14 || p == 15) && (d & 0xfffe) == (p << 12 | 0xa50)) m_s.page[p] = d & 1;
}

// ---- cartridges ----
bool IntellivisionCore::mediaInsert(int, const std::string& path, std::string& error)
{
    std::ifstream f(path, std::ios::binary);
    std::vector<uint8_t> d { std::istreambuf_iterator<char>(f), {} };
    if (d.size() < 0x400 || d.size() > 0x20000 || d.size() & 1) {
        if (d.size() < 100 || (d[0] != 0xa8 && d[0] != 0x41 && d[0] != 0x61)) { error = "Not an Intellivision cartridge"; return false; }
    }
    m_segs.clear(); m_data.clear(); m_ramAt = m_ramEnd = 0; m_second = false;
    if (d[0] == 0xa8 && d.size() > 60 && d[1] == uint8_t(~d[2])) {         // Intellicart: pieces with their addresses, then the map of what may be written
        size_t p = 3;
        for (int i = 0; i < d[1] && p + 4 < d.size(); i++) {
            uint32_t lo = uint32_t(d[p] << 8), hi = uint32_t(d[p + 1] << 8 | 0xff), n = hi - lo + 1; p += 2;
            if (hi < lo || p + n * 2 + 2 > d.size()) { error = "This Intellicart file is damaged"; return false; }
            auto w = words(d, p, n * 2); m_data.insert(m_data.end(), w.begin(), w.end()); m_segs.push_back({ lo, n }); p += n * 2 + 2;
        }
    } else {
        const Cart* k = nullptr; uint32_t c = crc32(d);
        for (auto& x : CARTS) if (x.crc == c) k = &x;
        m_data = words(d, 0, d.size());
        if (k) {
            if (k->flags & 24 && m_model != ECS) { error = "This cartridge needs the Entertainment Computer System: play it on \"Intellivision with ECS\""; m_data.clear(); return false; }
            for (auto& s : k->s) if (s.words) m_segs.push_back({ s.at, s.words });
            if (k->flags & 1) { m_ramAt = 0xd000; m_ramEnd = 0xd800; }
            if (k->flags & 2) { m_ramAt = 0x8800; m_ramEnd = 0x9000; }
            m_second = k->flags & 4;
        } else {
            uint32_t left = uint32_t(m_data.size());
            static const Seg usual[3] = { { 0x5000, 0x2000 }, { 0xd000, 0x1000 }, { 0xf000, 0x1000 } };
            for (auto& u : usual) if (left) { uint32_t n = std::min(left, u.words); m_segs.push_back({ u.at, n }); left -= n; }
        }
    }
    reset();
    return true;
}

// ---- picture, drawn at the end of each: 20 x 12 cards, then the eight objects, and who touched whom ----
void IntellivisionCore::draw()
{
    static const uint32_t pal[16] = { 0xff000000, 0xff002dff, 0xffff3d10, 0xffc9cfab, 0xff386b3f, 0xff00a756, 0xfffaea50, 0xfffffcff,
                                      0xffbdacc8, 0xff24b8ff, 0xffffb41f, 0xff546e00, 0xffff4e57, 0xffa496ff, 0xff75cc80, 0xffb51a58 };
    const uint8_t border = m_s.mem[0x2c] & 15;
    if (!m_s.shake) { std::fill(m_frame.begin(), m_frame.end(), pal[border]); return; }
    m_s.shake = 0;
    constexpr int X0 = 8, Y0 = 8, FG = 16;
    uint8_t px[H + 32][W + 32];                     // colours, +16 where a card's foreground is
    std::memset(px, border, sizeof(px));
    const int dx = m_s.mem[0x30] & 7, dy = (m_s.mem[0x31] & 7) * 2;
    int cs = 0;
    for (int r = 0; r < 12; r++) for (int c = 0; c < 20; c++) {
        const uint16_t card = m_s.cards[r * 20 + c]; const int x = X0 + dx + c * 8, y = Y0 + dy + r * 16;
        if (m_s.stack && (card & 0x1800) == 0x1000) {                       // four coloured squares
            const uint8_t back = m_s.mem[0x28 + cs] & 15;
            const int col[4] = { card & 7, card >> 3 & 7, card >> 6 & 7, (card >> 11 & 4) | (card >> 9 & 3) };
            for (int i = 0; i < 16; i++) for (int j = 0; j < 8; j++) { int k = col[(i >> 3) * 2 + (j >> 2)]; px[y + i][x + j] = uint8_t(k == 7 ? back : k | FG); }
            continue;
        }
        uint8_t fg, bg; int at; const bool gram = card & 0x800;
        if (m_s.stack) {
            if (card & 0x2000) cs = (cs + 1) & 3;
            fg = uint8_t((card >> 9 & 8) | (card & 7)); bg = m_s.mem[0x28 + cs] & 15; at = card & (gram ? 0x1f8 : 0x7f8);
        } else { fg = card & 7; bg = uint8_t((card >> 11 & 4) | (card >> 9 & 11)); at = card & 0x1f8; }
        for (int i = 0; i < 8; i++) {
            const uint8_t g = gram ? m_s.gram[at + i] : m_grom[at + i];
            for (int j = 0; j < 8; j++) px[y + i * 2][x + j] = px[y + i * 2 + 1][x + j] = g & 0x80 >> j ? fg | FG : bg;
        }
    }
    const bool noLeft = m_s.mem[0x32] & 1, noTop = m_s.mem[0x32] & 2;
    const int left = X0 + (noLeft ? 8 : 0), right = X0 + 158, top = Y0 + (noTop ? 16 : 0), bottom = Y0 + 191;
    struct Mob { bool on; int x, y, w, h; uint32_t row[128]; } mob[8];
    uint16_t hit[8] {};
    for (int i = 0; i < 8; i++) {
        Mob& o = mob[i]; const uint32_t rx = m_s.mem[i], ry = m_s.mem[8 + i], ra = m_s.mem[16 + i];
        o.on = (rx & 0xff) && rx & 0x300;
        if (!o.on) continue;
        const int wide = rx & 0x400 ? 2 : 1, tall = (ry & 0x200 ? 4 : 1) * (ry & 0x100 ? 2 : 1), cards = ry & 0x80 ? 2 : 1;
        o.w = 8 * wide; o.h = 8 * tall * cards; o.x = X0 + dx + int(rx & 0xff) - 8; o.y = Y0 + dy + int(ry & 0x7f) * 2 - 16;
        const bool gram = ra & 0x800; int base = ra & (gram ? 0x1f8 : 0x7f8);
        for (int j = 0; j < o.h; j++) {
            const int a = base + j / tall; const uint8_t g = gram ? (a < 0x200 ? m_s.gram[a] : 0xff) : m_grom[a & 0x7ff];
            uint32_t bits = 0;
            for (int k = 0; k < o.w; k++) if (g & 0x80 >> (k / wide)) bits |= 1u << (ry & 0x400 ? o.w - 1 - k : k);
            o.row[ry & 0x800 ? o.h - 1 - j : j] = bits;
        }
    }
    for (int i = 7; i >= 0; i--) {
        const Mob& o = mob[i]; if (!o.on) continue;
        const uint32_t rx = m_s.mem[i], ra = m_s.mem[16 + i]; const uint8_t col = uint8_t((ra >> 9 & 8) | (ra & 7));
        bool edge = false, back = false;
        for (int j = 0; j < o.h; j++) for (int k = 0; k < o.w; k++) {
            if (!(o.row[j] >> k & 1)) continue;
            const int x = o.x + k, y = o.y + j;
            if (x < left || x > right || y < top || y > bottom) { edge = true; continue; }
            uint8_t& q = px[y][x];
            if (q & FG) { back = true; if (ra & 0x2000) continue; }
            if (rx & 0x200) q = uint8_t(col | (q & FG));
        }
        if (rx & 0x100) hit[i] |= uint16_t((edge ? 0x200 : 0) | (back ? 0x100 : 0));
    }
    for (int i = 0; i < 7; i++) for (int j = i + 1; j < 8; j++) {
        const Mob &a = mob[i], &b = mob[j];
        if (!a.on || !b.on || !(m_s.mem[i] & 0x100) || !(m_s.mem[j] & 0x100)) continue;
        for (int y = std::max(a.y, b.y); y < std::min(a.y + a.h, b.y + b.h); y++) {
            const int s = b.x - a.x; const uint32_t ra = a.row[y - a.y], rb = b.row[y - b.y];
            if (s <= -32 || s >= 32) break;
            if (s >= 0 ? ra >> s & rb : ra & rb >> -s) { hit[i] |= uint16_t(1 << j); hit[j] |= uint16_t(1 << i); break; }
        }
    }
    for (int i = 0; i < 8; i++) m_s.mem[24 + i] |= hit[i];
    for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
        const bool out = x < X0 + (noLeft ? 8 : dx) || x > right || y < Y0 + (noTop ? 16 : dy) || y > bottom;
        m_frame[size_t(y * W + x)] = pal[out ? border : px[y][x] & 15];
    }
}

// ---- time ----
void IntellivisionCore::spend(int cycles)
{
    m_s.at += cycles;
    const double per = CLOCK / 44100;
    for (; cycles > 0; cycles--) {
        if ((m_s.voiceAcc += 10000 / CLOCK) >= 1) { m_s.voiceAcc -= 1; m_s.voice = float(m_voice.sample()) * 0.9f; }
        float v = (m_ay.clock() + m_ay.clock()) * 0.5f;
        if (m_model == ECS) v += (m_ay2.clock() + m_ay2.clock()) * 0.5f;
        m_s.sum += v * 7500.f + m_s.voice;
        if ((m_s.acc += 1) < per) continue;
        m_s.acc -= per;
        float a = m_s.sum / float(per), o = a - m_s.hpIn + 0.995f * m_s.hpOut;
        m_s.hpIn = a; m_s.hpOut = o; m_s.sum = 0;
        if (m_audio.size() < 8192) m_audio.push_back(int16_t(std::clamp(o, -32000.f, 32000.f)));
    }
}

void IntellivisionCore::runFrame()
{
    // the blanking begins: an interrupt, and the processor may use the STIC and its memory for a while
    draw();
    m_cpu.irq(true); m_s.copy = 1; m_s.row = 0;
    const int dy = m_s.mem[0x31] & 7, rows = dy ? 12 : 13;
    while (m_s.at < FRAME) {
        if (m_s.copy && m_s.at >= 3790) { m_s.copy = 0; m_cpu.irq(false); spend(42); }
        if (m_s.row < rows && m_s.at >= 3933 + 114 * dy + 912 * m_s.row) {       // the STIC takes the next row of cards
            if (m_s.row < 12) for (int i = 0; i < 20; i++) m_s.cards[m_s.row * 20 + i] = uint16_t(m_s.mem[0x200 + m_s.row * 20 + i]);
            m_s.row++; spend(110);
        }
        spend(m_cpu.step());
    }
    m_s.at -= FRAME;
}

size_t IntellivisionCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out); m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

void IntellivisionCore::memory(std::vector<MemRegion>& out)
{
    static const uint8_t none[0x80] {};
    out.push_back({ "none", none, sizeof(none) });
    out.push_back({ "ram", reinterpret_cast<const uint8_t*>(m_s.mem), sizeof(m_s.mem) });
}

bool IntellivisionCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'I', 'N', 'T', uint8_t('1' + m_model) });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(&m_cpu.s, sizeof(m_cpu.s)); put(&m_ay.s, sizeof(m_ay.s)); put(&m_ay2.s, sizeof(m_ay2.s)); put(&m_voice.s, sizeof(m_voice.s)); put(&m_s, sizeof(m_s));
    return true;
}
bool IntellivisionCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_cpu.s) + sizeof(m_ay.s) * 2 + sizeof(m_voice.s) + sizeof(m_s) || std::memcmp(in.data(), "INT", 3) || in[3] != '1' + m_model) return false;
    size_t p = 4;
    auto get = [&](void* q, size_t n) { std::memcpy(q, &in[p], n); p += n; };
    get(&m_cpu.s, sizeof(m_cpu.s)); get(&m_ay.s, sizeof(m_ay.s)); get(&m_ay2.s, sizeof(m_ay2.s)); get(&m_voice.s, sizeof(m_voice.s)); get(&m_s, sizeof(m_s));
    m_audio.clear();
    return true;
}
