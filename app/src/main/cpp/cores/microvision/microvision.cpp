// PocketPlug - Milton Bradley Microvision: see microvision.h
// SPDX-License-Identifier: BSD-3-Clause
#include "microvision.h"
#include <algorithm>

namespace {
// how the cartridges differ (MAME's software list): processor clock, order of the output lines, keys they cover, knob
struct Cart { uint32_t crc; int clock, pla, covered, paddle; };
const Cart CARTS[] = {
    { 0xb1632712, 500000, 1, 0xaaa, 1 }, { 0x40e3327a, 500000, 0, 0xaaa, 1 }, { 0xfd18ea6d, 500000, 0, 0xbab, 1 }, { 0x460ac30e, 500000, 1, 0x7a7, 0 },
    { 0x6a4cf60b, 500000, 1, 0xaaa, 1 }, { 0xbdd8660b, 3000000, 0, 0xaaa, 1 }, { 0xd8ba1377, 500000, 1, 0x505, 0 }, { 0xd5dc1f7d, 550000, 0, 0, 0 },
    { 0xc7768d04, 550000, 0, 0x515, 0 }, { 0x906544ea, 550000, 0, 0xbab, 1 }, { 0x77a8f71b, 350000, 1, 0, 0 }, { 0x796660e3, 500000, 1, 0xbfb, 1 },
    { 0x4500c1d9, 500000, 1, 0x555, 0 }, { 0x475a093d, 3000000, 0, 0, 0 }, { 0xf08ebfe3, 500000, 1, 0, 0 }, { 0x1170e3e7, 3000000, 0, 0, 0 } };

uint32_t crc32(const std::vector<uint8_t>& d)
{
    uint32_t c = ~0u; for (uint8_t b : d) { c ^= b; for (int i = 0; i < 8; i++) c = c >> 1 ^ (c & 1 ? 0xedb88320u : 0); }
    return ~c;
}
const uint16_t OUT[2][32] = {
    { 0, 8, 4, 12, 2, 10, 6, 14, 1, 9, 5, 13, 3, 11, 7, 15, 0, 8, 4, 12, 2, 10, 6, 14, 1, 9, 5, 13, 3, 11, 7, 15 },
    { 0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15 } };
// the TMS1100's ordinary microinstructions
uint32_t micro(int op)
{
    static const uint16_t A[4] = { 0x0108, 0x9080, 0x8068, 0x0136 };
    static const uint16_t B[3][16] = { { 0x1402, 0x0c30, 0xd002, 0x2404, 0x8019, 0x8038, 0x0416, 0x0415, 0x0104, 0, 0, 0, 0, 0, 0x1100, 0 },
                                       { 0x000a, 0x0404, 0x0408, 0x8004, 0xa019, 0xa038, 0x2004, 0x2000, 0, 0, 0, 0, 0, 0, 0, 0 },
                                       { 0, 0, 0, 0, 0, 0, 0, 0, 0x1580, 0x1580, 0x1580, 0x1580, 0x0c34, 0x0834, 0x0434, 0x1400 } };
    uint32_t d = 0;
    if (op >= 0x40 && op < 0x80) { d = A[op >> 4 & 3]; if (op == 0x7f) d ^= 2; }
    else if (op < 0x40 && (op & 0xf0) != 0x10) d = B[op >> 4 ? (op >> 4) - 1 : 0][op & 15];
    return d ? d : 0x8fa3;
}
}

MicrovisionCore::MicrovisionCore() : m_frame(S * S, 0xff8f9478) { m_s.knob = 128; }

bool MicrovisionCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    const RomFile* g = nullptr; for (auto& r : roms) if (r.data.size() == 0x400 || r.data.size() == 0x800) g = &r;
    if (!g) { error = "Choose a cartridge: a file of 1 or 2 KB"; return false; }
    m_rom = g->data; m_intel = m_rom.size() == 0x400;
    Cart c { 0, m_intel ? 3000000 : 500000, 0, 0, 0 };
    const uint32_t crc = crc32(m_rom); for (auto& k : CARTS) if (k.crc == crc) c = k;
    m_clock = c.clock; m_mask = ~c.covered & 0xfff; m_paddle = c.paddle;
    if (m_intel) m_8021.reset(new Mcs48(this, m_rom.data(), 0x400, 64));
    else {
        m_ti.reset(new TMS1K); m_ti->configure(TMS1K::TMS1100, this); m_ti->setOutputTable(OUT[c.pla]);
        if (!m_ti->setRom(m_rom, "-------- 0000000000000000\n", "", error)) return false;
        for (int i = 0; i < 256; i++) m_ti->setMicroDecode(i, micro(i));
    }
    reset();
    return true;
}

void MicrovisionCore::reset()
{
    const int k = m_s.knob; m_s = State(); m_s.knob = k; m_s.p0 = m_s.p2 = 0xff;
    if (m_ti) m_ti->reset();
    if (m_8021) m_8021->reset();
}

// ---- keys and knob ----
uint8_t MicrovisionCore::keys(int c) const
{
    // column 0 is the right one, its lowest key in bit 0
    uint8_t v = 0; for (int i = 0; i < 4; i++) if (m_in >> ((3 - i) * 3 + 2 - c) & 1) v |= uint8_t(1 << i);
    return v & ((m_all ? 0xfff : m_mask) >> (c * 4) & 15);
}
uint8_t MicrovisionCore::readK()
{
    uint8_t v = 0;
    for (int i = 0; i < 3; i++) if (m_s.r >> (i + 8) & 1) v |= keys(i);
    if (m_paddle && m_s.charged < m_s.now) v |= uint8_t((m_s.r >> 2 & 1) << 3);
    return v;
}
void MicrovisionCore::writeR(uint32_t r)
{
    // R2 charges a capacitor through the knob
    if (~m_s.r & r & 4 && m_paddle) m_s.charged = m_s.now + uint64_t((500 + m_s.knob * (1500 / 255.0)) * 1e-6 * m_clock);
    sound((r & 1) << 1 | (r >> 1 & 1));
    m_s.r = r;
    lcd(m_s.data, r >> 6 & 1, r >> 7 & 1);
}
uint8_t MicrovisionCore::mcsBusRead()
{
    uint8_t v = 0;
    for (int i = 0; i < 3; i++) { if (~(m_s.p0 >> 4) & keys(i)) v |= uint8_t(1 << i); if (~m_s.p0 >> i & 1) v |= uint8_t(keys(i) << 4); }
    return uint8_t(~v & m_s.p0);
}
void MicrovisionCore::mcsPortWrite(int port, uint8_t d)
{
    if (port == 1) { lcd(d >> 4, d & 1, d >> 1 & 1); return; }
    sound(d & 3);
    if (m_s.p2 & 0xc && !(d & 0xc) && m_paddle) m_s.charged = m_s.now + uint64_t((10 + (m_s.knob ^ 255) * (990 / 255.0)) * 1e-6 * m_clock);
    m_s.p2 = d;
}
int MicrovisionCore::mcsTest(int t) { return !t || !m_paddle || m_s.p2 & 0xc || m_s.charged > m_s.now; }

// ---- the screen's chip: eight times four bits, then all at once; the first 16 are rows, the others columns ----
void MicrovisionCore::lcd(int data, int latch, int clock)
{
    const bool up = clock && !m_s.clock;
    m_s.data = uint8_t(data); m_s.latch = uint8_t(latch); m_s.clock = uint8_t(clock);
    if (latch) m_s.count = 0;
    if (!clock) m_s.lat[m_s.count] = uint8_t(data);
    if (up && !latch) m_s.count = (m_s.count + 1) & 7;
    if (latch && clock) {
        const float d = float(m_s.now - m_s.since); m_s.since = m_s.now;
        for (int y = 0; y < 16; y++) if (m_s.row >> y & 1) for (int x = 0; x < 16; x++) if (m_s.col >> x & 1) m_s.lit[(y ^ 15) * 16 + (x ^ 15)] += d;
        const uint8_t* l = m_s.lat;
        m_s.row = uint16_t(l[0] << 12 | l[1] << 8 | l[2] << 4 | l[3]); m_s.col = uint16_t(l[4] << 12 | l[5] << 8 | l[6] << 4 | l[7]);
    }
}
void MicrovisionCore::sound(int v) { m_s.level = uint8_t(v); }

// ---- time ----
void MicrovisionCore::runFrame()
{
    if (m_in >> 12 & 3) m_s.knob = std::clamp(m_s.knob + (m_in >> 13 & 1 ? 5 : 0) - (m_in >> 12 & 1 ? 5 : 0), 0, 255);
    static const float L[4] = { 0, 5000, -5000, 0 };
    for (m_s.left += m_clock / 60.0; m_s.left > 0;) {
        const int n = m_intel ? m_8021->step() * 30 : m_ti->run(6);
        m_s.left -= n; m_s.now += uint64_t(n);
        for (m_s.acc += n; m_s.acc >= m_clock / 44100.0; m_s.acc -= m_clock / 44100.0) {
            m_s.hp += (L[m_s.level] - m_s.hp) * 0.002; m_audio.push_back(int16_t(std::clamp(L[m_s.level] - m_s.hp, -30000., 30000.)));
        }
    }
    lcd(m_s.data, m_s.latch, m_s.clock);
    const uint32_t back = 0xff8f9478;
    std::fill(m_frame.begin(), m_frame.end(), back);
    for (int i = 0; i < 256; i++) {
        // the crystals are slow: a dot fades in and out
        m_s.shade[i] += (std::min(1.f, m_s.lit[i] / (m_clock / 60.f) * 42) - m_s.shade[i]) * 0.35f; m_s.lit[i] = 0;
        const float k = m_s.shade[i];
        const uint32_t c = 0xff000000u | uint32_t(0x88 - k * 0x66) << 16 | uint32_t(0x8d - k * 0x69) << 8 | uint32_t(0x72 - k * 0x50);
        for (int y = 1; y < CELL; y++) std::fill_n(&m_frame[size_t((i / 16 * CELL + y) * S + i % 16 * CELL + 1)], CELL - 1, c);
    }
}

size_t MicrovisionCore::readAudio(int16_t* out, size_t max)
{
    const size_t n = std::min(max, m_audio.size());
    std::copy_n(m_audio.begin(), n, out); m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

void MicrovisionCore::memory(std::vector<MemRegion>& out)
{
    if (m_ti) out.push_back({ "ram", m_ti->s.ram, 128 });
    if (m_8021) out.push_back({ "ram", m_8021->s.ram, 64 });
}

bool MicrovisionCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'M', 'V', 'I', uint8_t(m_intel) });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(&m_s, sizeof(m_s)); if (m_intel) put(&m_8021->s, sizeof(m_8021->s)); else put(&m_ti->s, sizeof(m_ti->s));
    return true;
}
bool MicrovisionCore::loadState(const std::vector<uint8_t>& in)
{
    const size_t n = m_intel ? sizeof(m_8021->s) : sizeof(m_ti->s);
    if (in.size() != 4 + sizeof(m_s) + n || in[0] != 'M' || in[1] != 'V' || in[2] != 'I' || in[3] != uint8_t(m_intel)) return false;
    std::memcpy(&m_s, &in[4], sizeof(m_s));
    std::memcpy(m_intel ? static_cast<void*>(&m_8021->s) : static_cast<void*>(&m_ti->s), &in[4 + sizeof(m_s)], n);
    m_audio.clear();
    return true;
}
