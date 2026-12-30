// PocketPlug - ColecoVision (see coleco.h)
// SPDX-License-Identifier: BSD-3-Clause

#include "coleco.h"
#include <algorithm>
#include <cmath>
#include <cstring>
#include <fstream>
#include <iterator>

namespace {
constexpr double Z80_HZ = 7159090.0 / 2;
constexpr int CYCLES_PER_LINE = 228;
constexpr int AUDIO_HZ = 44100;
constexpr int PSG_WAIT = 32;                     // the SN76489A holds READY low while it takes a byte
constexpr int D7_CYCLES = int(Z80_HZ * 500e-6);  // MAME's pulse lengths
constexpr int IRQ_CYCLES = int(Z80_HZ * 11e-6);
constexpr int STEP_GAP = int(Z80_HZ * 2e-3);   // the closest two spinner steps come

uint8_t rd(void* u, uint16_t a) { return static_cast<ColecoCore*>(u)->memRead(a); }
void wr(void* u, uint16_t a, uint8_t d) { static_cast<ColecoCore*>(u)->memWrite(a, d); }
uint8_t pin(z80* z, uint8_t p) { return static_cast<ColecoCore*>(z->userdata)->ioRead(p); }
void pout(z80* z, uint8_t p, uint8_t d) { static_cast<ColecoCore*>(z->userdata)->ioWrite(p, d); }
}

ColecoCore::ColecoCore(bool pal) : m_pal(pal), m_frame(W * H, 0xff000000u)
{
    std::memset(m_bios, 0xff, sizeof(m_bios));
    std::memset(&m_s, 0, sizeof(m_s));
}

bool ColecoCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    bool bios = false;
    m_cart.clear();
    for (auto& r : roms) {
        if (!bios && r.data.size() == 0x2000 && (r.name == "313_10031-4005_73108a.u2" || r.name == "r72114a_8317.u2")) {
            std::copy(r.data.begin(), r.data.end(), m_bios);
            bios = true;
        } else m_cart = r.data;
    }
    if (!bios) { error = m_pal ? "Missing the console's BIOS (r72114a_8317.u2)" : "Missing the console's BIOS (313_10031-4005_73108a.u2)"; return false; }
    if (m_cart.size() > 0x200000) { error = "Not a ColecoVision cartridge (up to 2 MB)"; return false; }
    findBoard();
    reset();
    return true;
}

// A cartridge starts AA 55 (or 55 AA: no title screen) where the console looks for it at power-on:
// which 16 or 32 KB of the dump that is tells the boards apart.
void ColecoCore::findBoard()
{
    m_board = STD;
    m_eepromSize = 0;
    size_t n = m_cart.size();
    auto head = [&](size_t at) { return at + 1 < n && ((m_cart[at] == 0xaa && m_cart[at + 1] == 0x55) || (m_cart[at] == 0x55 && m_cart[at + 1] == 0xaa)); };
    if (n <= 0x8000) return;
    if (n >= 0x100000 && n % 0x8000 == 0 && head(n - 0x8000)) m_board = XIN1;
    else if (n % 0x4000 == 0 && head(n - 0x4000)) m_board = MEGA;
    else if (n % 0x8000 == 0 && head(n - 0x8000)) m_board = XIN1;
    else if (n == 0x10000 && head(0)) { m_board = ACTIVISION; }
    else if (head(0)) m_board = SGC;
    else m_board = MEGA;
    if (m_board == ACTIVISION) {
        // the games write the EEPROM's clock and data lines at FFC0h-FFF0h; Boxxle has the large one
        static const char name[] = "BOXXLE";
        bool big = std::search(m_cart.begin(), m_cart.end(), name, name + 6) != m_cart.end();
        m_eepromSize = big ? 0x8000 : 0x100;
    }
    // a bank count that isn't a power of two would leave holes: fill up with FFh
    size_t full = 0x8000;
    while (full < n) full <<= 1;
    if (m_board == SGC && full != n) m_cart.resize(full, 0xff);
}

void ColecoCore::reset()
{
    std::memset(&m_s, 0, sizeof(m_s));
    if (m_board == XIN1) m_s.offset = uint32_t(m_cart.size() - 0x8000);
    std::memset(m_vdp.vram, 0, sizeof(m_vdp.vram));
    m_vdp.reset();
    m_psg.reset();
    m_ay.reset();
    m_ayOut = 0; m_ayHalf = 0; m_stall = 0;
    z80_init(&m_z80);
    m_z80.read_byte = rd; m_z80.write_byte = wr; m_z80.port_in = pin; m_z80.port_out = pout; m_z80.userdata = this;
}

// ---- cartridges ----

uint8_t ColecoCore::cartRead(int o)
{
    if (m_cart.empty()) return 0xff;
    switch (m_board) {
    case STD: return size_t(o) < m_cart.size() ? m_cart[size_t(o)] : 0xff;
    case MEGA: {
        int banks = int(m_cart.size() >> 14);
        if (o >= 0x7fc0) m_s.bank[0] = o & (banks - 1);         // reading the last 64 bytes picks the bank
        return o < 0x4000 ? m_cart[size_t(((banks - 1) << 14) + o)] : flashByte(uint32_t(m_s.bank[0] << 14) + uint32_t(o - 0x4000));
    }
    case XIN1: {
        uint8_t d = m_cart[(m_s.offset + uint32_t(o)) % m_cart.size()];
        if (o >= 0x7fc0) m_s.offset = uint32_t(0x8000 * (o - 0x7fc0)) % uint32_t(m_cart.size());
        return d;
    }
    case SGC: return flashByte(uint32_t(m_s.bank[o >> 13] << 13) | uint32_t(o & 0x1fff));
    case ACTIVISION:
        if (o < 0x4000) return m_cart[size_t(o)];
        if (o == 0x7f80) return uint8_t(m_eepromSize == 0x100 ? m_ee2.read() : m_ee256.read());
        if (o > 0x7f80) return 0xff;
        return flashByte(uint32_t(m_s.bank[0] << 14) | uint32_t(o & 0x3fff));
    }
    return 0xff;
}

void ColecoCore::cartWrite(int o, uint8_t d)
{
    if (m_board == SGC) {
        int banks = int(m_cart.size() >> 13);
        if (o >= 0x7ffc && o <= 0x7ffe && d < banks) m_s.bank[o - 0x7ffb] = d;
    } else if (m_board == ACTIVISION) {
        switch (o) {
        case 0x7f90: case 0x7fa0: case 0x7fb0: m_s.bank[0] = (o >> 4) & 3; break;
        case 0x7fc0: case 0x7fd0: if (m_eepromSize == 0x100) m_ee2.scl_((o >> 4) & 1); else m_ee256.scl_((o >> 4) & 1); break;
        case 0x7fe0: case 0x7ff0: if (m_eepromSize == 0x100) m_ee2.sda((o >> 4) & 1); else m_ee256.sda((o >> 4) & 1); m_eeDirty = true; break;
        }
    }
}

// ---- buses ----

uint8_t ColecoCore::memRead(uint16_t a)
{
    if (a >= 0x8000) return cartRead(a - 0x8000);
    if (a < 0x2000) return m_s.lowOn ? m_s.sgmLow[a] : m_bios[a];
    if (m_s.highOn) return m_s.sgmHigh[a - 0x2000];
    return a >= 0x6000 ? m_s.ram[a & 0x3ff] : 0xff;
}

void ColecoCore::memWrite(uint16_t a, uint8_t d)
{
    if (a >= 0x8000) cartWrite(a - 0x8000, d);
    else if (a < 0x2000) { if (m_s.lowOn) m_s.sgmLow[a] = d; }
    else if (m_s.highOn) m_s.sgmHigh[a - 0x2000] = d;
    else if (a >= 0x6000) m_s.ram[a & 0x3ff] = d;
}

uint8_t ColecoCore::padRead(int port)
{
    uint32_t in = m_pad >> (16 * port);
    bool wheel = m_kind[port] == 3;
    uint8_t d = 0x7f;
    if (m_s.joyMode) {
        if (!wheel) {
            if (in & 0x01) d &= ~0x01;
            if (in & 0x08) d &= ~0x02;
            if (in & 0x02) d &= ~0x04;
            if (in & 0x04) d &= ~0x08;
        }
        if (in & 0x10) d &= ~0x40;                               // left button; the wheel's pedal
        if (m_s.dir[port] < 0) d ^= 0x30;                        // spinner: which way it is turning
        else if (m_s.dir[port] > 0) d ^= 0x10;
    } else if (!wheel) {
        d &= uint8_t(~((in >> 6) & 0x0f));
        if (in & 0x20) d &= ~0x40;
    }
    return d | (m_s.d7[port] > 0 ? 0x80 : 0);
}

uint8_t ColecoCore::ioRead(uint8_t a)
{
    switch (a & 0xe0) {
    case 0x40: if (a == 0x52) return m_ay.read(); break;
    case 0xa0: return (a & 1) ? m_vdp.registerRead() : m_vdp.vramRead();
    case 0xe0: return padRead((a >> 1) & 1);
    }
    return 0xff;
}

void ColecoCore::ioWrite(uint8_t a, uint8_t d)
{
    switch (a & 0xe0) {
    case 0x40:
        if (a == 0x50) m_ay.address(d);
        else if (a == 0x51) m_ay.write(d);
        else if (a == 0x53) m_s.highOn = d & 1;
        break;
    case 0x60: if (a == 0x7f) m_s.lowOn = !(d & 2); break;
    case 0x80: m_s.joyMode = 0; break;
    case 0xa0: if (a & 1) m_vdp.registerWrite(d); else m_vdp.vramWrite(d); break;
    case 0xc0: m_s.joyMode = 1; break;
    case 0xe0: m_psg.write(d); m_stall += PSG_WAIT; break;
    }
}

// ---- spinners, steering wheel and roller ball ----

void ColecoCore::setAnalog(int stick, float x, float y)
{
    auto add = [&](int p, float v) { m_s.turn[p] = std::max(-24.0f, std::min(24.0f, m_s.turn[p] + v)); };
    if (stick < 0 || stick > 1) return;
    if (m_roller) { if (stick == 0) { add(0, x); add(1, y); } }
    else if (m_kind[stick] >= 2) add(stick, x);
}

void ColecoCore::setOption(int id, int value)
{
    if (id == 1 || id == 2) m_kind[id - 1] = value;
    else if (id == 3) m_roller = value != 0;
    m_s.turn[0] = m_s.turn[1] = 0;
}

// each step sets D7 of its port for a while, with the direction beside it, and interrupts the Z80
void ColecoCore::spin(int n)
{
    if (m_s.irq > 0 && (m_s.irq -= n) <= 0) m_z80.int_pending = false;
    for (int p = 0; p < 2; p++) {
        if (m_s.d7[p] > 0 && (m_s.d7[p] -= n) <= 0) { m_s.d7[p] = 0; m_s.dir[p] = 0; }
        if (m_s.gap[p] > 0) m_s.gap[p] -= n;
        else if (std::fabs(m_s.turn[p]) >= 1.0f) {
            // right is MAME's reversed dial (a falling count), the roller's down isn't reversed
            bool on = m_s.turn[p] > 0;
            m_s.dir[p] = (on == !(m_roller && p == 1)) ? -1 : 1;
            m_s.turn[p] += on ? -1.0f : 1.0f;
            m_s.d7[p] = D7_CYCLES;
            m_s.gap[p] = STEP_GAP;
            m_s.irq = IRQ_CYCLES;
            z80_gen_int(&m_z80, 0xff);
        }
    }
}

// ---- running ----

void ColecoCore::runFrame()
{
    const double perSample = Z80_HZ / AUDIO_HZ;
    const int lines = m_pal ? 313 : 262;
    for (int line = 0; line < lines; line++) {
        m_s.lineLeft += CYCLES_PER_LINE;
        while (m_s.lineLeft > 0) {
            unsigned long before = m_z80.cyc;
            uint8_t r = m_z80.r;
            z80_step(&m_z80);
            // one wait state per opcode fetch, which the refresh counter counts (LD R,A sets it: two fetches)
            int fetches = (m_z80.r - r) & 0x7f;
            m_z80.cyc += (unsigned long)((fetches > 3 ? 2 : fetches) + m_stall);
            m_stall = 0;
            int n = int(m_z80.cyc - before); if (n <= 0) { n = 4; m_z80.cyc += 4; }
            m_s.lineLeft -= n;
            spin(n);
            for (int i = 0; i < n; i++) {
                if ((m_ayHalf ^= 1)) m_ayOut = m_ay.clock();      // 1.79 MHz
                m_audioAcc += m_psg.clock() + m_ayOut * (0x7fff / 4.0);
                m_audioN++;
                m_s.phase += 1.0;
                if (m_s.phase >= perSample) {
                    m_s.phase -= perSample;
                    double x = m_audioAcc / m_audioN;
                    m_audioAcc = 0; m_audioN = 0;
                    m_dcY = x - m_dcX + 0.995 * m_dcY; m_dcX = x;
                    m_audio.push_back(int16_t(std::max(-32000.0, std::min(32000.0, m_dcY))));
                }
            }
        }
        m_vdp.line(line);
        bool irq = m_vdp.irq();
        if (irq && !m_s.vdpIrq) z80_gen_nmi(&m_z80);
        m_s.vdpIrq = irq;
    }
    uint32_t back = Tms9928a::palette(m_vdp.regs[7] & 15);
    std::fill(m_frame.begin(), m_frame.end(), back);
    for (int y = 0; y < 192; y++) std::memcpy(&m_frame[size_t(y + 8) * W + 8], &m_vdp.out[y * 256], 256 * 4);
    if (m_audio.size() > AUDIO_HZ / 4) m_audio.erase(m_audio.begin(), m_audio.end() - AUDIO_HZ / 10);
}

size_t ColecoCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::memcpy(out, m_audio.data(), n * sizeof(int16_t));
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

// ---- the cartridge's EEPROM ----

bool ColecoCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive != 0) { error = "The ColecoVision takes cartridges"; return false; }
    if (!m_eepromSize) return true;
    std::ifstream f(path, std::ios::binary);
    if (!f) { error = "Can't open the save"; return false; }
    std::vector<uint8_t> d((std::istreambuf_iterator<char>(f)), std::istreambuf_iterator<char>());
    if (d.size() != size_t(m_eepromSize)) { error = "Not this cartridge's save"; return false; }
    std::memcpy(m_eepromSize == 0x100 ? m_ee2.data : m_ee256.data, d.data(), d.size());
    return true;
}

bool ColecoCore::mediaSave(int drive, const std::string& path)
{
    if (drive != 0 || !m_eepromSize || !m_eeDirty) return false;
    std::ofstream f(path, std::ios::binary);
    f.write(reinterpret_cast<const char*>(m_eepromSize == 0x100 ? m_ee2.data : m_ee256.data), m_eepromSize);
    m_eeDirty = !f;
    return bool(f);
}

// RetroAchievements' map: the console's RAM, then the Super Game Module's two blocks
void ColecoCore::memory(std::vector<MemRegion>& out)
{
    out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) });
    out.push_back({ "sgmlow", m_s.sgmLow, sizeof(m_s.sgmLow) });
    out.push_back({ "sgmhigh", m_s.sgmHigh, sizeof(m_s.sgmHigh) });
}

// ---- save states ----

bool ColecoCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    auto put = [&](const void* p, size_t n) { const uint8_t* b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    uint32_t magic = 0x31564343;   // 'CCV1'
    put(&magic, 4); put(&m_s, sizeof(m_s)); put(&m_z80, sizeof(m_z80));
    put(&m_vdp, sizeof(m_vdp)); put(&m_psg.s, sizeof(m_psg.s)); put(&m_ay.s, sizeof(m_ay.s));
    if (m_eepromSize == 0x100) put(&m_ee2, sizeof(m_ee2));
    else if (m_eepromSize) put(&m_ee256, sizeof(m_ee256));
    return true;
}

bool ColecoCore::loadState(const std::vector<uint8_t>& in)
{
    size_t ee = m_eepromSize == 0x100 ? sizeof(m_ee2) : m_eepromSize ? sizeof(m_ee256) : 0;
    if (in.size() != 4 + sizeof(m_s) + sizeof(m_z80) + sizeof(m_vdp) + sizeof(m_psg.s) + sizeof(m_ay.s) + ee) return false;
    const uint8_t* p = in.data();
    auto get = [&](void* to, size_t n) { std::memcpy(to, p, n); p += n; };
    uint32_t magic; get(&magic, 4);
    if (magic != 0x31564343) return false;
    z80 keep = m_z80;
    get(&m_s, sizeof(m_s)); get(&m_z80, sizeof(m_z80));
    m_z80.read_byte = keep.read_byte; m_z80.write_byte = keep.write_byte; m_z80.port_in = keep.port_in; m_z80.port_out = keep.port_out; m_z80.userdata = keep.userdata;
    get(&m_vdp, sizeof(m_vdp)); get(&m_psg.s, sizeof(m_psg.s)); get(&m_ay.s, sizeof(m_ay.s));
    if (m_eepromSize == 0x100) { get(&m_ee2, sizeof(m_ee2)); m_eeDirty = true; }
    else if (m_eepromSize) { get(&m_ee256, sizeof(m_ee256)); m_eeDirty = true; }
    return true;
}
