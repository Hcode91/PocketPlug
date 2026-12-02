// PocketPlug - Fidelity Bridge Challenger / Bridge Challenger III. See fidcard.h.
// SPDX-License-Identifier: GPL-2.0-or-later

#include "fidcard.h"
#include <algorithm>
#include <cstring>

namespace {
constexpr int TICKS_PER_FRAME = 5000000 / 60;     // 5 MHz master
constexpr int Z80_TICKS = 2;                       // Z80 at 2.5 MHz: 2 ticks per T-state
constexpr int MCU_TICKS = 15;                      // 8041: 15 clocks per machine cycle
constexpr int BARCODE_TICKS = 10000;               // the scanner shifts every 2 ms
constexpr int RATE = 44100;
constexpr int SPEECH_TICKS = 200;                  // S14001A at about 25 kHz

// MAME's card barcodes, in keyEvent order
const uint8_t kCards[54] = {
    0x6f, 0x47, 0xd7, 0x27, 0xb7, 0x77, 0xe7, 0x0f, 0x9f, 0x5f, 0xcf, 0x3f, 0xaf, 0xf9, 0xed,   // spades A-K, jokers
    0x7b, 0x53, 0xc3, 0x33, 0xa3, 0x63, 0xf3, 0x1b, 0x8b, 0x4b, 0xdb, 0x2b, 0xbb,               // hearts
    0x69, 0x95, 0xd1, 0x93, 0xb1, 0x71, 0xe1, 0x87, 0x99, 0x59, 0xc9, 0x39, 0xa9,               // clubs
    0x7d, 0x55, 0xc5, 0x35, 0xa5, 0x65, 0xf5, 0x1d, 0x8d, 0x4d, 0xdd, 0x2d, 0xbd,               // diamonds
};

uint8_t zRead(void* u, uint16_t a) { return static_cast<FidCardCore*>(u)->memRead(a); }
void zWrite(void* u, uint16_t a, uint8_t d) { static_cast<FidCardCore*>(u)->memWrite(a, d); }
uint8_t zIn(z80* z, uint8_t p) { return static_cast<FidCardCore*>(z->userdata)->ioRead(p); }
void zOut(z80* z, uint8_t p, uint8_t d) { static_cast<FidCardCore*>(z->userdata)->ioWrite(p, d); }
}

FidCardCore::FidCardCore(const std::string& id) : m_id(id), m_mcu(this, m_mcuRom, 0x400, 64)
{
    std::memset(m_rom, 0xff, sizeof(m_rom));
    std::memset(m_mcuRom, 0, sizeof(m_mcuRom));
    std::memset(m_out, 0, sizeof(m_out));
    std::memset(&m_s, 0, sizeof(m_s));
    m_mcu.upi.enabled = 1;
}

bool FidCardCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    const bool c3 = m_id == "bridgec3";
    const bool adv = m_id == "bridgeca" || m_id == "bridgecv";
    m_voice = m_id == "bridgecv";
    for (auto& r : roms) {
        auto put = [&](const char* n, size_t off, size_t len, int bit) {
            if (r.name == n && r.data.size() == len) { std::memcpy(m_rom + off, r.data.data(), len); got |= bit; }
        };
        if (adv) {
            put("101-64108", 0x0000, 0x2000, 1); put("101-64109", 0x2000, 0x2000, 2); put("101-64110", 0x4000, 0x2000, 4);
            if (r.name == "100-1009" && r.data.size() == 0x400) { std::memcpy(m_mcuRom, r.data.data(), 0x400); got |= 8; }
            if (r.name == "101-32118" && r.data.size() == 0x1000) { m_speechRom = r.data; got |= 16; }
        } else if (c3) {
            put("7014_white", 0x0000, 0x2000, 1); put("7014_red", 0x2000, 0x2000, 2); put("7014_blue", 0x4000, 0x2000, 4);
            if (r.name == "100-1009" && r.data.size() == 0x400) { std::memcpy(m_mcuRom, r.data.data(), 0x400); got |= 8; }
        } else {
            put("bridge-1", 0x0000, 0x2000, 1); put("bridge-2", 0x2000, 0x2000, 2); put("bridge-3", 0x4000, 0x1000, 4);
            if (r.name == "d8041c_531" && r.data.size() == 0x400) { std::memcpy(m_mcuRom, r.data.data(), 0x400); got |= 8; }
        }
    }
    if ((got & 15) != 15) { error = "Missing a program ROM or the 8041 ROM"; return false; }
    if (m_voice && !(got & 16)) { error = "Missing 101-32118 (speech ROM)"; return false; }
    if (m_voice) m_speech.setRom(m_speechRom.data(), m_speechRom.size());
    reset();
    return true;
}

void FidCardCore::resetCpus()
{
    z80_init(&m_z80);
    m_z80.read_byte = zRead; m_z80.write_byte = zWrite;
    m_z80.port_in = zIn; m_z80.port_out = zOut;
    m_z80.userdata = this;
    m_mcu.upi.dbbi = 0; m_mcu.upi.dbbo = 0; m_mcu.upi.sts = 0;
    m_mcu.reset();
}

void FidCardCore::reset()
{
    resetCpus();
    m_s.zClock = m_s.mClock = m_s.bcClock = m_s.spClock = 0;
    m_speech.s = S14001A().s;
}

void FidCardCore::keyEvent(int code, bool down)
{
    if (code >= 0 && code < 32) {
        uint8_t b = uint8_t(1 << (code & 3));
        if (down) m_keys[code >> 2] |= b; else m_keys[code >> 2] &= ~b;
    } else if (code == 40) {
        m_s.inReset = down;           // RE is wired to both CPUs' reset pins
        if (down) resetCpus();
    } else if (code >= 64 && code < 64 + 54 && down) {
        // the 9-bit barcode as rising / falling edges, then six white for the card edge
        uint32_t c = kCards[code - 64], bc = 0;
        for (int i = 0; i < 9; i++) { bc <<= 2; bc |= 1u << (c & 1); c >>= 1; }
        bc <<= 8;
        m_s.barcode = ~bc;
    }
}

uint8_t FidCardCore::memRead(uint16_t a)
{
    if (a < 0x6000) return m_rom[a];
    if (a < 0x8000) return m_s.ram[a & 0x3ff];
    return 0xff;
}

void FidCardCore::memWrite(uint16_t a, uint8_t d)
{
    if (a >= 0x6000 && a < 0x8000) m_s.ram[a & 0x3ff] = d;
    else if (a >= 0xe000 && m_voice) { m_speech.dataW(d & 0x3f); m_speech.startW(1); m_speech.startW(0); }
}

uint8_t FidCardCore::ioRead(uint8_t p)
{
    uint8_t v = m_mcu.masterRead(p & 1);
    return v;
}

void FidCardCore::ioWrite(uint8_t p, uint8_t d)
{
    m_mcu.masterWrite(p & 1, d);
}

uint8_t FidCardCore::mcsPortRead(int port)
{
    if (port != 2) return 0xff;
    // P20-P23: the expander side (idle high); P24-P27: the selected key rows, active low
    uint8_t d = 0x0f;
    for (int i = 0; i < 8; i++) if (m_s.inpMux >> i & 1) d |= uint8_t(m_keys[i] << 4);
    return d ^ 0xf0;
}

int FidCardCore::mcsTest(int t)
{
    if (t == 0) return m_s.barcode & 1;     // the scanner's light sensor: 1 = white
    // T1: 5 MHz / 4, sampled once per machine cycle (15 clocks): x2.5 MHz edges
    m_t1n++;
    return int((m_t1n * 15) / 2) & 1;
}

void FidCardCore::mcsExpWrite(int port, uint8_t d, int op)
{
    uint8_t& l = m_s.exp[port & 3];
    l = op == 0 ? d : op == 1 ? uint8_t(l | d) : uint8_t(l & d);
    int p = port & 3;
    m_s.vfd = uint16_t((m_s.vfd & ~(0xf << (4 * p))) | ((l & 0xf) << (4 * p)));
}

void FidCardCore::runFrame()
{
    std::memcpy(m_acc[1], m_acc[0], sizeof(m_acc[0]));
    std::memset(m_acc[0], 0, sizeof(m_acc[0]));
    m_total[1] = m_total[0]; m_total[0] = 0;
    // MAME's bitswap of the expander nibbles onto the 14 segments (+ the LED enable on bit 15)
    static const int sw[16] = { 8, 9, 3, 4, 14, 10, 11, 15, 7, 0, 2, 5, 6, 1, 13, 12 };
    const int64_t end = int64_t(TICKS_PER_FRAME);
    int64_t now = 0;
    double nextSample = 0, perSample = double(TICKS_PER_FRAME) / (RATE / 60);
    while (now < end) {
        int64_t step = 0;
        if (!m_s.inReset) {
            if (m_s.zClock <= m_s.mClock && m_voice && m_speech.busy()) {
                m_s.zClock += 4 * Z80_TICKS;            // WAIT held while the speech chip talks
            } else if (m_s.zClock <= m_s.mClock) {
                unsigned long c0 = m_z80.cyc;
                z80_step(&m_z80);
                m_s.zClock += int64_t(m_z80.cyc - c0) * Z80_TICKS;
            } else {
                m_s.mClock += int64_t(m_mcu.step()) * MCU_TICKS;
            }
            step = std::min(m_s.zClock, m_s.mClock) - now;
        } else {
            step = 64;
        }
        if (step < 0) step = 0;
        if (step == 0) continue;
        now += step;
        // barcode scanner shift
        m_s.bcClock += step;
        while (m_s.bcClock >= BARCODE_TICKS) { m_s.bcClock -= BARCODE_TICKS; m_s.barcode >>= 1; }
        // what the VFD shows during this step
        uint16_t seg = 0;
        for (int s = 0; s < 16; s++) if (m_s.vfd >> sw[s] & 1) seg |= uint16_t(1 << s);
        for (int d = 0; d < 8; d++) if (m_s.inpMux >> d & 1)
            for (int s = 0; s < 16; s++) if (s != 14 && (seg >> s & 1)) m_acc[0][d][s] += uint64_t(step);
        m_total[0] += uint64_t(step);
        if (m_voice) {
            m_s.spClock += step;
            while (m_s.spClock >= SPEECH_TICKS) { m_s.spClock -= SPEECH_TICKS; m_speech.clock(); }
        }
        while (now >= nextSample) {
            if (m_voice) {
                m_audio.push_back(int16_t((m_speech.output() - 7) * 3072));
            } else {
                // tone: P17 low and expander P7.1
                int level = (!(m_s.inpMux >> 7 & 1) && (m_s.vfd >> 13 & 1)) ? 1 : 0;
                m_audio.push_back(int16_t(level ? 6000 : 0));
            }
            nextSample += perSample;
        }
    }
    m_s.zClock -= end; m_s.mClock -= end;
    if (m_s.zClock < 0) m_s.zClock = 0;
    if (m_s.mClock < 0) m_s.mClock = 0;
    uint64_t total = m_total[0] + m_total[1];
    for (int d = 0; d < 8; d++)
        for (int s = 0; s < 16; s++) {
            uint64_t on = m_acc[0][d][s] + m_acc[1][d][s];
            uint64_t v = total ? on * 255 * 8 / total : 0;
            m_out[d * 16 + s] = uint32_t(std::min<uint64_t>(255, v));
        }
}

size_t FidCardCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy(m_audio.begin(), m_audio.begin() + n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + n);
    return n;
}

bool FidCardCore::saveState(std::vector<uint8_t>& out)
{
    m_s.mcu = m_mcu.s; m_s.upi = m_mcu.upi;
    out.clear();
    uint32_t magic = 0x44524143;   // 'CARD'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4); put(&m_s, sizeof(m_s)); put(&m_z80, sizeof(m_z80)); put(&m_speech.s, sizeof(m_speech.s));
    return true;
}

bool FidCardCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_s) + sizeof(m_z80) + sizeof(m_speech.s)) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x44524143) return false;
    std::memcpy(&m_s, in.data() + 4, sizeof(m_s));
    z80 keep = m_z80;
    std::memcpy(&m_z80, in.data() + 4 + sizeof(m_s), sizeof(m_z80));
    m_z80.read_byte = keep.read_byte; m_z80.write_byte = keep.write_byte;
    m_z80.port_in = keep.port_in; m_z80.port_out = keep.port_out; m_z80.userdata = keep.userdata;
    std::memcpy(&m_speech.s, in.data() + 4 + sizeof(m_s) + sizeof(m_z80), sizeof(m_speech.s));
    m_mcu.s = m_s.mcu; m_mcu.upi = m_s.upi;
    return true;
}
