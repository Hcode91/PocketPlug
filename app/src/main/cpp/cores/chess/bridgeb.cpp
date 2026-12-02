// PocketPlug - Fidelity Bridge Bidder. See bridgeb.h.
// SPDX-License-Identifier: GPL-2.0-or-later

#include "bridgeb.h"
#include <algorithm>
#include <cstring>

namespace {
constexpr int CPU_HZ = 1000000;
constexpr int RATE = 44100;
enum { EXPECT_NONE = 0, EXPECT_IOMASK = 1, EXPECT_INTMASK = 2 };

uint8_t zRead(void* u, uint16_t a) { return static_cast<BridgeBidderCore*>(u)->memRead(a); }
void zWrite(void* u, uint16_t a, uint8_t d) { static_cast<BridgeBidderCore*>(u)->memWrite(a, d); }
uint8_t zIn(z80* z, uint8_t p) { return static_cast<BridgeBidderCore*>(z->userdata)->ioRead(p); }
void zOut(z80* z, uint8_t p, uint8_t d) { static_cast<BridgeBidderCore*>(z->userdata)->ioWrite(p, d); }
}

BridgeBidderCore::BridgeBidderCore()
{
    std::memset(m_rom, 0xff, sizeof(m_rom));
    std::memset(m_out, 0, sizeof(m_out));
    std::memset(&m_s, 0, sizeof(m_s));
}

bool BridgeBidderCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        if (r.name == "101-64111" && r.data.size() == 0x2000) { std::memcpy(m_rom, r.data.data(), 0x2000); got |= 1; }
        if (r.name == "101-64109" && r.data.size() == 0x2000) { std::memcpy(m_rom + 0x2000, r.data.data(), 0x2000); got |= 2; }
    }
    if (got != 3) { error = "Missing 101-64111 or 101-64109"; return false; }
    reset();
    return true;
}

void BridgeBidderCore::reset()
{
    z80_init(&m_z80);
    m_z80.read_byte = zRead; m_z80.write_byte = zWrite;
    m_z80.port_in = zIn; m_z80.port_out = zOut;
    m_z80.userdata = this;
    // PIO reset: both ports in mode 1 (input), interrupts off
    for (auto& p : m_s.pio) { p.mode = 1; p.ioMask = 0xff; p.intEnable = 0; p.intCtl = 0; p.intMask = 0xff; p.expect = EXPECT_NONE; p.match = 0; }
    pioOutputs();
}

void BridgeBidderCore::keyEvent(int code, bool down)
{
    if (code >= 0 && code < 32) {
        uint8_t b = uint8_t(1 << (code & 3));
        if (down) m_keys[code >> 2] |= b; else m_keys[code >> 2] &= ~b;
        pioCheckIrq();
    } else if (code == 40) {
        m_s.inReset = down;
        if (down) reset();
    }
}

uint8_t BridgeBidderCore::memRead(uint16_t a)
{
    if (a < 0x4000) return m_rom[a];
    if (a >= 0x6000 && a < 0x8000) return m_s.ram[a & 0x3ff];
    return 0xff;
}

void BridgeBidderCore::memWrite(uint16_t a, uint8_t d)
{
    if (a >= 0x6000 && a < 0x8000) { m_s.ram[a & 0x3ff] = d; return; }
    if (a >= 0xa000) {
        // DL1414 modules: A13-A14 pick the module, A11-A12 the character (MAME digit N*4+offset, digit 11 leftmost)
        uint16_t off = uint16_t(a - 0xa000);
        int module = (off >> 13) % 3, ch = off >> 11 & 3;
        int pos = 11 - (module * 4 + ch);
        m_s.ascii[pos] = d & 0x7f;
    }
}

uint8_t BridgeBidderCore::inputPins()
{
    // A0-A3: the key rows selected by port B (MAME: m_inp_mux = ~B), active low
    uint8_t mux = uint8_t(~m_s.pio[1].out);
    uint8_t d = 0;
    for (int i = 0; i < 8; i++) if (mux >> i & 1) d |= m_keys[i] & 0xf;
    return uint8_t(~d);
}

void BridgeBidderCore::pioOutputs()
{
    // nothing to latch outside: the LEDs and the speaker are read from port A's output
}

void BridgeBidderCore::pioCheckIrq()
{
    Port& p = m_s.pio[0];
    if (p.mode != 3) return;
    uint8_t pins = inputPins();
    uint8_t mon = uint8_t(~p.intMask & p.ioMask);
    uint8_t active = (p.intCtl & 0x20) ? pins : uint8_t(~pins);
    bool m;
    if (!mon) m = false;
    else if (p.intCtl & 0x40) m = (active & mon) == mon;     // AND
    else m = (active & mon) != 0;                             // OR
    if (m && !p.match && p.intEnable) z80_gen_int(&m_z80, p.vector);
    p.match = m;
}

uint8_t BridgeBidderCore::ioRead(uint8_t a)
{
    int port = a & 1;
    if (a & 2) return 0xff;                                     // control registers aren't readable
    Port& p = m_s.pio[port];
    if (port == 0) {
        uint8_t pins = inputPins();
        if (p.mode == 3) return uint8_t((pins & p.ioMask) | (p.out & ~p.ioMask));
        return p.mode == 0 ? p.out : pins;
    }
    return p.out;
}

void BridgeBidderCore::ioWrite(uint8_t a, uint8_t d)
{
    int port = a & 1;
    Port& p = m_s.pio[port];
    if (!(a & 2)) {                                             // data
        p.out = d;
        if (port == 1) pioCheckIrq();                           // a new key row may now match
        return;
    }
    if (p.expect == EXPECT_IOMASK) { p.ioMask = d; p.expect = EXPECT_NONE; pioCheckIrq(); return; }
    if (p.expect == EXPECT_INTMASK) { p.intMask = d; p.expect = EXPECT_NONE; p.match = 0; pioCheckIrq(); return; }
    if (!(d & 1)) { p.vector = d; return; }
    switch (d & 0x0f) {
    case 0x0f: p.mode = d >> 6; if (p.mode == 3) p.expect = EXPECT_IOMASK; break;
    case 0x07:
        p.intEnable = d >> 7; p.intCtl = d & 0x60;
        if (d & 0x10) p.expect = EXPECT_INTMASK;
        p.match = 0;
        pioCheckIrq();
        break;
    case 0x03: p.intEnable = d >> 7; pioCheckIrq(); break;
    default: break;
    }
}

void BridgeBidderCore::runFrame()
{
    double perSample = double(CPU_HZ) / RATE, due = 0;
    unsigned long start = m_z80.cyc;
    const unsigned long target = CPU_HZ / 60;
    if (m_s.inReset) {
        for (int i = 0; i < RATE / 60; i++) m_audio.push_back(0);
    } else {
        while (m_z80.cyc - start < target) {
            z80_step(&m_z80);
            while (double(m_z80.cyc - start) >= due) {
                // A7: speaker (port A output bit)
                m_audio.push_back(int16_t((m_s.pio[0].out & 0x80) ? 6000 : 0));
                due += perSample;
            }
        }
    }
    for (int i = 0; i < 12; i++) m_out[i] = m_s.ascii[i];
    // A4-A5: which of the four LEDs is lit
    int led = m_s.pio[0].out >> 4 & 3;
    for (int i = 0; i < 4; i++) m_out[12 + i] = i == led ? 255 : 0;
}

size_t BridgeBidderCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy(m_audio.begin(), m_audio.begin() + n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + n);
    return n;
}

bool BridgeBidderCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x42444942;   // 'BIDB'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4); put(&m_s, sizeof(m_s)); put(&m_z80, sizeof(m_z80));
    return true;
}

bool BridgeBidderCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_s) + sizeof(m_z80)) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x42444942) return false;
    std::memcpy(&m_s, in.data() + 4, sizeof(m_s));
    z80 keep = m_z80;
    std::memcpy(&m_z80, in.data() + 4 + sizeof(m_s), sizeof(m_z80));
    m_z80.read_byte = keep.read_byte; m_z80.write_byte = keep.write_byte;
    m_z80.port_in = keep.port_in; m_z80.port_out = keep.port_out; m_z80.userdata = keep.userdata;
    return true;
}
