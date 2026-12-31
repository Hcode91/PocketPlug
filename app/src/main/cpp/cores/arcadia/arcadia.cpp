// PocketPlug - Emerson Arcadia 2001 family. See arcadia.h.
// SPDX-License-Identifier: GPL-2.0-or-later
#include "arcadia.h"
#include <algorithm>
#include <cmath>
#include <cstring>

namespace {
constexpr double CYCLES_PER_LINE = 895000.0 / 15720.0;
constexpr uint32_t LFSR_INIT = 0xf0;
// the 2637's own characters: graphics, 0-9, A-Z and four signs, as read off a console's screen
const uint8_t kChars[0x38][8] = {
    { 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00 }, { 0x01, 0x02, 0x04, 0x08, 0x10, 0x20, 0x40, 0x80 },
    { 0x80, 0x40, 0x20, 0x10, 0x08, 0x04, 0x02, 0x01 }, { 0xff, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff },
    { 0xff, 0xff, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00 }, { 0x03, 0x03, 0x03, 0x03, 0x03, 0x03, 0x03, 0x03 },
    { 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0xff, 0xff }, { 0xc0, 0xc0, 0xc0, 0xc0, 0xc0, 0xc0, 0xc0, 0xc0 },
    { 0xff, 0xff, 0x03, 0x03, 0x03, 0x03, 0x03, 0x03 }, { 0xff, 0xff, 0xc0, 0xc0, 0xc0, 0xc0, 0xc0, 0xc0 },
    { 0xc0, 0xc0, 0xc0, 0xc0, 0xc0, 0xc0, 0xff, 0xff }, { 0x03, 0x03, 0x03, 0x03, 0x03, 0x03, 0xff, 0xff },
    { 0x01, 0x03, 0x07, 0x0f, 0x1f, 0x3f, 0x7f, 0xff }, { 0x80, 0xc0, 0xe0, 0xf0, 0xf8, 0xfc, 0xfe, 0xff },
    { 0xff, 0xfe, 0xfc, 0xf8, 0xf0, 0xe0, 0xc0, 0x80 }, { 0xff, 0x7f, 0x3f, 0x1f, 0x0f, 0x07, 0x03, 0x01 },
    { 0x00, 0x1c, 0x22, 0x26, 0x2a, 0x32, 0x22, 0x1c }, { 0x00, 0x08, 0x18, 0x08, 0x08, 0x08, 0x08, 0x1c },
    { 0x00, 0x1c, 0x22, 0x02, 0x0c, 0x10, 0x20, 0x3e }, { 0x00, 0x3e, 0x02, 0x04, 0x0c, 0x02, 0x22, 0x1c },
    { 0x00, 0x04, 0x0c, 0x14, 0x24, 0x3e, 0x04, 0x04 }, { 0x00, 0x3e, 0x20, 0x3c, 0x02, 0x02, 0x22, 0x1c },
    { 0x00, 0x0c, 0x10, 0x20, 0x3c, 0x22, 0x22, 0x1c }, { 0x00, 0x7c, 0x02, 0x04, 0x08, 0x10, 0x10, 0x10 },
    { 0x00, 0x1c, 0x22, 0x22, 0x1c, 0x22, 0x22, 0x1c }, { 0x00, 0x1c, 0x22, 0x22, 0x3e, 0x02, 0x04, 0x18 },
    { 0x00, 0x08, 0x14, 0x22, 0x22, 0x3e, 0x22, 0x22 }, { 0x00, 0x3c, 0x22, 0x22, 0x3c, 0x22, 0x22, 0x3c },
    { 0x00, 0x1c, 0x22, 0x20, 0x20, 0x20, 0x22, 0x1c }, { 0x00, 0x3c, 0x22, 0x22, 0x22, 0x22, 0x22, 0x3c },
    { 0x00, 0x3e, 0x20, 0x20, 0x3c, 0x20, 0x20, 0x3e }, { 0x00, 0x3e, 0x20, 0x20, 0x3c, 0x20, 0x20, 0x20 },
    { 0x00, 0x1e, 0x20, 0x20, 0x20, 0x26, 0x22, 0x1e }, { 0x00, 0x22, 0x22, 0x22, 0x3e, 0x22, 0x22, 0x22 },
    { 0x00, 0x1c, 0x08, 0x08, 0x08, 0x08, 0x08, 0x1c }, { 0x00, 0x02, 0x02, 0x02, 0x02, 0x02, 0x22, 0x1c },
    { 0x00, 0x22, 0x24, 0x28, 0x30, 0x28, 0x24, 0x22 }, { 0x00, 0x20, 0x20, 0x20, 0x20, 0x20, 0x20, 0x3e },
    { 0x00, 0x22, 0x36, 0x2a, 0x2a, 0x22, 0x22, 0x22 }, { 0x00, 0x22, 0x22, 0x32, 0x2a, 0x26, 0x22, 0x22 },
    { 0x00, 0x1c, 0x22, 0x22, 0x22, 0x22, 0x22, 0x1c }, { 0x00, 0x3c, 0x22, 0x22, 0x3c, 0x20, 0x20, 0x20 },
    { 0x00, 0x1c, 0x22, 0x22, 0x22, 0x2a, 0x24, 0x1a }, { 0x00, 0x3c, 0x22, 0x22, 0x3c, 0x28, 0x24, 0x22 },
    { 0x00, 0x1c, 0x22, 0x20, 0x1c, 0x02, 0x22, 0x1c }, { 0x00, 0x3e, 0x08, 0x08, 0x08, 0x08, 0x08, 0x08 },
    { 0x00, 0x22, 0x22, 0x22, 0x22, 0x22, 0x22, 0x1c }, { 0x00, 0x22, 0x22, 0x22, 0x22, 0x22, 0x14, 0x08 },
    { 0x00, 0x22, 0x22, 0x22, 0x2a, 0x2a, 0x36, 0x22 }, { 0x00, 0x22, 0x22, 0x14, 0x08, 0x14, 0x22, 0x22 },
    { 0x00, 0x22, 0x22, 0x14, 0x08, 0x08, 0x08, 0x08 }, { 0x00, 0x3e, 0x02, 0x04, 0x08, 0x10, 0x20, 0x3e },
    { 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x08 }, { 0x00, 0x00, 0x00, 0x00, 0x00, 0x08, 0x08, 0x10 },
    { 0x00, 0x00, 0x08, 0x08, 0x3e, 0x08, 0x08, 0x00 }, { 0x00, 0x08, 0x1e, 0x28, 0x1c, 0x0a, 0x3c, 0x08 },
};
const uint32_t kColors[8] = { 0xffffffff, 0xffffff00, 0xff00ffff, 0xff00ff00, 0xffff00ff, 0xffff0000, 0xff0000ff, 0xff000000 };
uint8_t busR(void* c, uint16_t a) { return static_cast<ArcadiaCore*>(c)->read(a); }
void busW(void* c, uint16_t a, uint8_t d) { static_cast<ArcadiaCore*>(c)->write(a, d); }
int busS(void* c) { return static_cast<ArcadiaCore*>(c)->sense(); }
uint32_t crc32(const uint8_t* p, size_t n)
{
    uint32_t c = ~0u;
    while (n--) { c ^= *p++; for (int k = 0; k < 8; k++) c = c >> 1 ^ (0xedb88320u & (0u - (c & 1))); }
    return ~c;
}
}

ArcadiaCore::ArcadiaCore() : m_frame(VW * VH, 0xff000000)
{
    m_cpu.setBus(this, busR, busW, busS);
    for (int i = 0; i < 0x40; i++) for (int k = 0; k < 8; k++) {
        int b = k < 4 ? i : i >> 3;
        m_block[i][k] = uint8_t((b & 1 ? 0x03 : 0) | (b & 2 ? 0x1c : 0) | (b & 4 ? 0xe0 : 0));
    }
    for (int i = 0; i < 2; i++) setAnalog(i, 0, 0);
    std::memset(&m_s, 0, sizeof(m_s));
}

bool ArcadiaCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    if (roms.empty() || roms[0].data.empty()) { error = "No cartridge"; return false; }
    m_cart = roms[0].data;
    if (m_cart.size() > 0x7000) { error = "Too large for an Arcadia 2001 cartridge"; return false; }
    // Golf keeps its second half at 4000 rather than 2000
    m_golf = crc32(m_cart.data(), m_cart.size()) == 0xa23c7a01u;
    reset();
    return true;
}

void ArcadiaCore::reset()
{
    std::memset(&m_s, 0, sizeof(m_s));
    std::memset(m_s.pix, 7, sizeof(m_s.pix));
    m_s.lfsr = LFSR_INIT; m_s.tone = 1; m_s.ypos = 255;
    m_latch = m_seen = 0;
    m_cpu.reset();
}

// A short tap has to last until the game has looked at the keypad
void ArcadiaCore::setInputs(uint32_t in)
{
    uint32_t fresh = in & ~m_in & 0x7ffffff;
    if (fresh) { m_latch |= fresh; m_latchAge = 0; }
    bool rst = (in & ~m_in) >> 27 & 1;
    m_in = in;
    if (rst) reset();
}

void ArcadiaCore::setAnalog(int stick, float x, float y)
{
    if (stick < 0 || stick > 1) return;
    // Alien Invaders takes a centre of 7f for "right"
    auto conv = [](float v) { v = std::max(-1.f, std::min(1.f, v)); return uint8_t(std::lrint(v < 0 ? 0x6f + v * 0x6f : 0x6f + v * 0x90)); };
    m_stick[stick][0] = conv(x); m_stick[stick][1] = conv(y);
}

uint8_t ArcadiaCore::keys(int col)
{
    if (col == 8) {
        m_seen |= m_latch & 0x7000000;
        return (m_in | m_latch) >> 24 & 7;
    }
    if ((col & 3) == 3) return 0xf0;
    int base = ((col >> 2 & 1) ^ int(m_swap)) * 12, k = col & 3;
    static const uint8_t first[4] = { 0, 3, 6, 9 };
    uint8_t v = 0xf0; uint32_t on = m_in | m_latch;
    for (int i = 0; i < 4; i++) {
        uint32_t bit = 1u << (base + first[i] + k);
        if (on & bit) v |= uint8_t(8 >> i);
        m_seen |= m_latch & bit;
    }
    return v;
}

uint8_t ArcadiaCore::read(uint16_t a)
{
    if (a & 0x1000) {
        if (m_cart.size() > 0x2000 && a >= 0x3000 && size_t(a - 0x1000) < m_cart.size()) return m_cart[a - 0x1000];
        int o = a & 0x3ff;
        if (o >= 0x300) o -= 0x200;
        if (o == 0xff) return uint8_t(m_s.row | 0xf0);
        if (o >= 0x100 && o <= 0x108) return keys(o - 0x100);
        if (o == 0x1fe || o == 0x1ff) return m_stick[(o == 0x1fe) ^ int(m_swap)][m_s.adSelect ? 0 : 1];
        return m_s.reg[o];
    }
    size_t o = a & 0xfff;
    if (m_golf ? a >= 0x4000 : (a & 0x2000) != 0) {
        if (m_cart.size() <= 0x1000) return 0xff;
        o += 0x1000;
    }
    return o < m_cart.size() ? m_cart[o] : 0xff;
}

void ArcadiaCore::write(uint16_t a, uint8_t d)
{
    if (!(a & 0x1000)) return;
    int o = a & 0x3ff;
    if (o >= 0x300) o -= 0x200;
    m_s.reg[o] = d;
    if (o == 0xfc) m_s.ypos = 255 - d;
    else if (o == 0xfd) {
        m_s.multicolor = d & 0x80;
        m_s.size = d & 0x7f;
        if (!m_s.size) m_s.lfsr = LFSR_INIT;
        m_s.snd[1] = d;
    } else if (o == 0xfe) {
        m_s.shift = d >> 5;
        m_s.vol = d & 7;
        uint8_t mode = d >> 3 & 3;
        if (mode != m_s.mode) m_s.tone = 0;
        m_s.mode = mode;
    } else if (o >= 0xf0 && o < 0xf8) {
        if (o & 1) m_s.x[o >> 1 & 3] = d - 43; else m_s.y[o >> 1 & 3] = (d ^ 0xff) + 1;
    } else if (o >= 0x180 && o < 0x1c0) m_s.udc[o >> 3 & 7][o & 7] = d;
    else if (o == 0x1f8) { m_s.rows26 = d & 0x40; m_s.graphics = d & 0x80; }
    else if (o == 0x1f9) { m_s.tall = !(d & 0x80); m_s.adDelay = 10; }
}

// ---- picture ----
void ArcadiaCore::fillLine(int y)
{
    std::memset(m_s.pix[y], m_s.reg[0x1f9] & 7, sizeof(m_s.pix[0]));
    std::memset(m_s.bg[y], 0, sizeof(m_s.bg[0]));
}

void ArcadiaCore::drawChar(const uint8_t* ch, int code, int y, int x)
{
    const uint8_t p0 = m_s.reg[0x1f8], p1 = m_s.reg[0x1f9];
    int fg, bg;
    if (m_s.multicolor) { fg = (code & 0x40 ? p1 : p0) >> 3 & 7; bg = (code & 0x80 ? p1 : p0) & 7; }
    else { fg = (p1 >> 3 & 1) | (code >> 5 & 6); bg = p1 & 7; }
    int rep = m_s.tall ? 2 : 1;
    for (int k = 0; k < 8 * rep && y < H; k++, y++) {
        uint8_t b = ch[k / rep];
        m_s.bg[y][x >> 3] |= b >> (x & 7);
        m_s.bg[y][(x >> 3) + 1] |= uint8_t(b << (8 - (x & 7)));
        for (int i = 0; i < 8; i++) m_s.pix[y][x + i] = uint8_t(b & 0x80 >> i ? fg : bg);
    }
}

void ArcadiaCore::drawRow(int y, const uint8_t* codes)
{
    bool blocks = m_s.graphics;
    for (int i = 0, h = m_s.tall ? 16 : 8; i < h && y + i < H; i++) fillLine(y + i);
    for (int j = 0, x = XPOS + m_s.shift; j < 16; j++, x += 8) {
        int c = codes[j];
        if (c == 0xc0) blocks = true; else if (c == 0x40) blocks = false;
        int n = c & 0x3f;
        drawChar(blocks ? m_block[n] : n >= 0x38 ? m_s.udc[n - 0x38] : kChars[n], c, y, x);
    }
}

bool ArcadiaCore::touching(int a, int b) const
{
    int dx = m_s.x[a] - m_s.x[b];
    if (dx <= -8 || dx >= 8) return false;
    for (int k = 0; k < 8; k++) {
        int r = m_s.y[a] + k - m_s.y[b];
        if (r < 0) continue;
        if (r >= 8) break;
        int pa = m_s.reg[0x180 + a * 8 + k], pb = m_s.reg[0x180 + b * 8 + r];
        if (dx < 0) pb >>= -dx; else pa >>= dx;
        if (pa & pb) return true;
    }
    return false;
}

void ArcadiaCore::drawObjects()
{
    uint8_t &cbg = m_s.reg[0x1fc], &cob = m_s.reg[0x1fd];
    cbg |= 0x0f; cob |= 0x3f;
    for (int i = 0; i < 4; i++) {
        if (m_s.y[i] <= 0 || m_s.y[i] >= H - 8 || m_s.x[i] <= -XPOS || m_s.x[i] >= 128 + XPOS - 8) continue;
        uint8_t p = m_s.reg[i < 2 ? 0x1fb : 0x1fa];
        int color = (i & 1 ? p : p >> 3) & 7, rep = p & (i & 1 ? 0x40 : 0x80) ? 1 : 2;
        int x = m_s.x[i] + XPOS;
        for (int k = 0; k < 8 * rep; k++) {
            int y = m_s.y[i] + k;
            uint8_t b = m_s.reg[0x180 + i * 8 + k / rep];
            for (int j = 0; j < 8; j++) if (b & 0x80 >> j) m_s.pix[y][x + j] = uint8_t(color);
            if (b << (8 - (x & 7)) & (m_s.bg[y][x >> 3] << 8 | m_s.bg[y][(x >> 3) + 1])) cbg &= uint8_t(~(1 << i));
        }
    }
    int bit = 0;
    for (int a = 0; a < 3; a++) for (int b = a + 1; b < 4; b++, bit++) if (touching(a, b)) cob &= uint8_t(~(1 << bit));
}

void ArcadiaCore::line()
{
    if (m_s.adDelay <= 0) m_s.adSelect = m_s.reg[0x1f9] & 0x40; else m_s.adDelay--;
    m_s.line = (m_s.line + 1) % H;
    int y = m_s.line - m_s.ypos;
    if (y < 0) fillLine(m_s.line);
    else {
        int h = m_s.tall ? 16 : 8;
        m_s.row = y / h;
        if (m_s.row < 13 || (m_s.rows26 && m_s.row < 26)) {
            bool low = m_s.row >= 13;
            if (low) m_s.row -= 13;
            if (y % h == 0) drawRow(m_s.line, &m_s.reg[(low ? 0x200 : 0) + m_s.row * 16]);
        } else { m_s.row = 13; fillLine(m_s.line); }
    }
    if (m_s.line == H - 1) drawObjects();

    // sound: the tone turns over every "size" lines, the noise with it
    int v = 0;
    if (m_s.snd[1]) {
        if (m_s.mode) v = m_s.vol * (m_s.mode == 1 ? m_s.tone : m_s.mode == 2 ? m_s.noise : m_s.tone & m_s.noise);
        if (++m_s.pos >= m_s.size) {
            uint32_t nb = (m_s.lfsr ^ m_s.lfsr >> 4) & 1;
            m_s.noise = m_s.lfsr & 1;
            m_s.lfsr = m_s.lfsr >> 1 | nb << 8;
            m_s.tone ^= 1; m_s.pos = 0;
        }
    }
    for (m_s.sample += 44100.0 / 15720.0; m_s.sample >= 1; m_s.sample -= 1) {
        float in = v * 2200.f, out = in - m_hpIn + 0.997f * m_hpOut;
        m_hpIn = in; m_hpOut = out;
        if (m_audio.size() < 44100) m_audio.push_back(int16_t(std::max(-32767.f, std::min(32767.f, out))));
    }
}

void ArcadiaCore::runFrame()
{
    for (int i = 0; i < H; i++) {
        m_s.cycles += CYCLES_PER_LINE;
        int c = int(m_s.cycles); m_s.cycles -= c;
        m_cpu.run(c);
        line();
    }
    m_latch &= ~m_seen; m_seen = 0;
    if (m_latch && ++m_latchAge > 60) m_latch = 0;
    for (int y = 0; y < VH; y++) for (int x = 0; x < VW; x++) m_frame[y * VW + x] = kColors[m_s.pix[y][x + VX] & 7];
}

size_t ArcadiaCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

// ---- save states ----
namespace {
template <class F> void cpuState(S2650& c, F f)
{
    f(&c.m_ppc, 2); f(&c.m_page, 2); f(&c.m_iar, 2); f(&c.m_ea, 2); f(&c.m_psl, 1); f(&c.m_psu, 1); f(&c.m_r, 1);
    f(c.m_reg, 7); f(&c.m_halt, 1); f(&c.m_ir, 1); f(c.m_ras, sizeof(c.m_ras)); f(&c.m_irq_state, 1); f(&c.m_icount, sizeof(int));
}
}
bool ArcadiaCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'A', 'R', 'C', '1' });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    cpuState(m_cpu, put);
    put(&m_s, sizeof(m_s));
    return true;
}
bool ArcadiaCore::loadState(const std::vector<uint8_t>& in)
{
    std::vector<uint8_t> now; saveState(now);
    if (in.size() != now.size() || std::memcmp(in.data(), "ARC1", 4)) return false;
    size_t pos = 4;
    auto get = [&](void* p, size_t n) { std::memcpy(p, &in[pos], n); pos += n; };
    cpuState(m_cpu, get);
    get(&m_s, sizeof(m_s));
    m_audio.clear(); m_latch = m_seen = 0;
    return true;
}
