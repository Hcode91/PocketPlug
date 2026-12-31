// PocketPlug - Acorn Electron and the BT Merlin M2105
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Written after MAME's acorn/electron.cpp, electron_ula.cpp and bus/electron/m2105.cpp
// (Wilbert Pol, Nigel Barnes). See electron.h.

#include "electron.h"
#include <algorithm>
#include <cctype>
#include <chrono>
#include <cstring>

namespace {
constexpr int LINE_CYCLES = 128;          // 2 MHz, 64 us a line
constexpr int LINES = 312;
constexpr int AUDIO_HZ = 44100;
constexpr uint8_t INT_POWER_ON = 0x02, INT_DISPLAY_END = 0x04, INT_RTC = 0x08;
const uint16_t kModeSize[8] = { 0x5000, 0x5000, 0x5000, 0x4000, 0x2800, 0x2800, 0x2000, 0x2000 };
const int kDispEnd[8] = { 256, 256, 256, 250, 256, 256, 250, 250 };
const int kMaxRa[8] = { 8, 8, 8, 10, 8, 8, 10, 10 };
const int kBpp[8] = { 1, 2, 4, 1, 1, 2, 1, 1 };
const char* kExpRoms[3][4] = {
    { "ic22-sm-35l-1.ic22", "ic23-sm-35l-1.ic23", "sk01-pc-35l-1.ic24", "sk02-pc-35l-1.ic24" },
    { "ic22-sm-34l-1.ic22", "ic23-sm-34l-1.ic23", "sk01-pc-34l-1.ic24", "sk02-pc-34l-1.ic24" },
    { "ic22-sm-207l-1.ic22", "ic23-sm-207l-1.ic23", "sk01-pc-207l-1.ic24", "sk02-pc-207l-1.ic24" },
};

uint8_t busRead(void* c, uint16_t a) { return static_cast<ElectronCore*>(c)->read(a); }
void busWrite(void* c, uint16_t a, uint8_t d) { static_cast<ElectronCore*>(c)->write(a, d); }
}

ElectronCore::ElectronCore(bool m2105) : m_m2105(m2105)
{
    std::memset(&m_s, 0, sizeof(m_s));
    std::memset(&m_x, 0, sizeof(m_x));
    m_x.typeAt = -1;
    m_frame.assign(640 * 256, 0xff000000);
    m_cpu.setBus(this, busRead, busWrite);
    m_cpu.interruptDelay = true;
    for (int i = 0; i < 2; i++) {
        m_via[i].irqOut = [this](bool) { updateIrq(); };
    }
    // VIA 0 port A is the speech chip's data bus: its status reads "not talking, buffer empty"
    m_via[0].inA = []() -> uint8_t { return 0x20; };
    // port B: speech READY (PB2) low = ready, its IRQ (PB3) high = none
    m_via[0].inB = []() -> uint8_t { return 0xfb; };
    // VIA 1 port B: printer busy (PB0) low, no ring, printer selected
    m_via[1].inB = []() -> uint8_t { return 0xfe; };
}

bool ElectronCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (auto& r : roms) if (r.name == "os_basic.ic2" && r.data.size() == 0x8000) m_mos = r.data;
    if (m_mos.empty()) { error = "Missing os_basic.ic2 (from the electron zip)"; return false; }
    if (!m_m2105) for (auto& r : roms) {
        if (r.name == "plus1.rom" && r.data.size() == 0x1000) m_plus1 = r.data;
        if (r.name == "adfs.rom" && r.data.size() == 0x4000) m_disc[0] = r.data;
        if ((r.name == "acp_dfs1770_210.rom" || (r.name == "acp_dfs1770_200.rom" && m_disc[1].empty())) && r.data.size() == 0x4000) m_disc[1] = r.data;
    }
    if (m_m2105) {
        for (int v = 0; v < 3; v++) {
            std::vector<uint8_t> img(0x10000, 0xff);
            int got = 0;
            for (int k = 0; k < 4; k++)
                for (auto& r : roms) if (r.name == kExpRoms[v][k] && r.data.size() == 0x4000) { std::memcpy(&img[k * 0x4000], r.data.data(), 0x4000); got++; }
            if (got == 4) m_expRom[v] = img;
        }
        if (m_expRom[0].empty() && m_expRom[1].empty() && m_expRom[2].empty()) { error = "Missing the M2105 ROMs (ic22-sm-35l-1.ic22 ...)"; return false; }
    }
    hardReset();
    return true;
}

void ElectronCore::hardReset()
{
    std::memset(m_s.ram, 0, sizeof(m_s.ram));
    m_s.intStatus = INT_POWER_ON;
    reset();
}

void ElectronCore::reset()
{
    m_s.intControl = 0;
    m_s.commsMode = 4; m_s.dispMode = 0; m_s.soundOn = 0;
    m_s.screenStart = m_s.screenAddr = 0x3000;
    m_s.screenRa = 0;
    m_s.rompage = 0; m_s.romsel = 0; m_s.ramPage = 0;
    m_s.lineCycles = 0; m_s.line = 0;
    if (m_m2105 && m_expRom[m_s.version].empty()) for (int v = 0; v < 3; v++) if (!m_expRom[v].empty()) { m_s.version = uint8_t(v); break; }
    m_via[0].reset(); m_via[1].reset();
    m_cpu.setIrq(false);
    m_cpu.reset();
    m_x.tapeRun = m_x.motor = m_x.bitCount = m_x.highTone = m_x.txFull = 0;
    m_fdc.reset();
    updateIrq();
}

// ---- tapes, discs and starting them ----
void ElectronCore::startMedium()
{
    m_x.plus1 = !m_plus1.empty() && (m_addons & 1);
    m_x.plus3 = m_isDisc && !m_disc[m_x.adfs ? 0 : 1].empty();
    m_x.pos[0] = 0; m_x.deck = 0;
    std::memset(m_typed, 0, sizeof(m_typed));
    hardReset();
    m_x.typeAt = 0;
    // ADFS is told to mount the disc: it only looks for one by itself when it finds a key held at the right moment
    if (m_isDisc) m_x.typeWhat = uint8_t(m_x.adfs ? (m_fdc.boots() == 2 ? 7 : m_fdc.boots() ? 4 : 8) : m_fdc.boots() ? 6 : 5);
    else if (!m_tape[0].empty()) m_x.typeWhat = uint8_t(m_tape[0].start());
    else m_x.typeAt = -1;
}

// types the line that starts the medium, a key every four frames
void ElectronCore::typeKeys()
{
    if (m_x.typeAt < 0) return;
    std::memset(m_typed, 0, sizeof(m_typed));
    int t = m_x.typeAt++;
    auto press = [&](int code) { m_typed[code >> 2] |= uint8_t(1 << (code & 3)); };
    if (m_x.typeWhat == 6) {               // SHIFT held while it starts (ADFS wants it for longer than the DFS)
        if (t < 120) press(55); else m_x.typeAt = -1;
        return;
    }
    static const char* const lines[] = { "", "CHAIN\"\"\r", "*RUN\r", "*EXEC\"\"\r", "*MOUNT\r*EXEC !BOOT\r", "*CAT\r", "", "*MOUNT\r*RUN !BOOT\r", "*MOUNT\r*CAT\r" };
    const char* s = lines[m_x.typeWhat <= 8 ? m_x.typeWhat : 0];
    t -= 70;
    if (t < 0) return;
    size_t i = size_t(t / 5);
    if (i >= std::strlen(s)) { m_x.typeAt = -1; return; }
    if (t % 5 >= 3) return;                // (the keyboard buffer keeps what's typed while a command works)
    static const char letters[] = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    static const uint8_t codes[] = { 50, 35, 43, 42, 41, 38, 34, 30, 21, 26, 22, 18, 27, 31, 17, 13, 49, 37, 46, 33, 25, 39, 45, 47, 29, 51 };
    char ch = s[i];
    if (const char* p = std::strchr(letters, ch)) press(codes[p - letters]);
    else if (ch == '"') { press(55); press(44); }
    else if (ch == '*') { press(55); press(10); }
    else if (ch == '!') { press(55); press(48); }
    else if (ch == ' ') press(3);
    else if (ch == '\r') press(6);
}

bool ElectronCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (m_m2105 || drive < 0 || drive > 2) { error = "No tape recorder"; return false; }
    if (drive == 1) {
        m_x.pos[1] = 0;
        if (path.empty() || !m_tape[1].load(path, error)) m_tape[1].clear();
        return true;
    }
    std::string e = path.size() > 4 ? path.substr(path.size() - 4) : path;
    for (auto& ch : e) ch = char(std::tolower(ch));
    if (e == ".uef") {
        ElkTape t;
        if (!t.load(path, error)) return false;
        bool swap = drive == 2 && !m_isDisc;
        m_tape[0] = std::move(t); m_isDisc = false; m_fdc.eject();
        if (swap) { m_x.pos[0] = 0; m_x.deck = 0; m_x.bitCount = m_x.highTone = 0; return true; }
    } else {
        bool adfs = e != ".ssd" && e != ".dsd";
        if (m_disc[adfs ? 0 : 1].empty()) { error = adfs ? "ADFS discs need adfs.rom (from electron_plus3.zip)" : "DFS discs need acp_dfs1770_210.rom (from electron_plus3.zip)"; return false; }
        if (!m_fdc.insert(path, error)) return false;
        if (drive == 2 && m_isDisc && bool(m_x.adfs) == adfs) return true;
        m_x.adfs = adfs; m_isDisc = true; m_tape[0].clear();
    }
    startMedium();
    return true;
}

bool ElectronCore::mediaSave(int drive, const std::string& path)
{
    if (drive == 1) return m_tape[1].dirty && m_tape[1].save(path);
    return m_isDisc && m_fdc.dirty && m_fdc.save(path);
}

void ElectronCore::mediaEject(int drive)
{
    if (drive == 1) m_tape[1].clear();
    else { m_tape[0].clear(); m_fdc.eject(); m_isDisc = false; m_x.plus3 = 0; m_x.pos[0] = 0; }
}

// bit 0 the recorder or drive runs, bit 1 recording, bit 2 caps lock light, bits 8-17 how far the tape is (0-1000)
int ElectronCore::mediaActivity()
{
    int d = m_x.deck, a = (m_x.motor ? 1 : 0) | (m_fdc.busyLight() ? 1 : 0) | (m_x.motor && m_s.commsMode == 2 ? 2 : 0) | (m_x.caps ? 4 : 0);
    if (m_tape[d].size()) a |= int(uint64_t(std::min<size_t>(m_x.pos[d], m_tape[d].size())) * 1000 / m_tape[d].size()) << 8;
    return a;
}

void ElectronCore::tapeCycles(int n)
{
    if (!m_x.motor) return;
    m_x.tapeAcc += n * 3;
    while (m_x.tapeAcc >= 5000) { m_x.tapeAcc -= 5000; tapeBit(); }
}

// one bit time (1/1200 s) with the motor on; the receiver after MAME's tape_timer_handler
void ElectronCore::tapeBit()
{
    if (m_s.commsMode == 2) {              // recording: always at the end of the tape for saving
        ElkTape& t = m_tape[1];
        if (m_x.txCount) {
            int k = 10 - m_x.txCount--;
            t.record(k == 0 ? 0 : k == 9 ? 1 : (m_x.txByte >> (k - 1)) & 1);
            if (m_x.txCount == 0) { m_s.intStatus |= 0x20; updateIrq(); }
        } else {
            t.record(1);
            if (!(m_s.intStatus & 0x20)) { m_s.intStatus |= 0x20; updateIrq(); }
        }
        if (!m_x.txCount && m_x.txFull) { m_x.txFull = 0; m_x.txCount = 10; }
        m_x.pos[1] = uint32_t(t.size());
        return;
    }
    ElkTape& t = m_tape[m_x.deck];
    if (m_x.pos[m_x.deck] >= t.size()) return;
    int b = t.bit(m_x.pos[m_x.deck]++);
    if (!m_x.tapeRun) return;
    if (b == 2) { m_x.bitCount = 0; m_x.highTone = 0; return; }
    switch (m_x.bitCount) {
    case 0:
        m_x.startBit = uint8_t(b);
        if (b && m_x.highTone) return;
        if (!b) m_x.highTone = 0;
        break;
    case 9:
        if (m_x.startBit && b && m_x.tapeByte == 0xff && !m_x.highTone) { m_s.intStatus |= 0x40; m_x.highTone = 1; updateIrq(); }
        else if (!m_x.startBit && b) { m_s.intStatus |= 0x10; updateIrq(); }
        break;
    default: m_x.tapeByte = uint8_t((m_x.tapeByte >> 1) | (b ? 0x80 : 0)); break;
    }
    m_x.bitCount = uint8_t((m_x.bitCount + 1) % 10);
}

int ElectronCore::joyMask() const
{
    return int(m_joy & 31) | (m_joyY < -0.5f ? 1 : 0) | (m_joyY > 0.5f ? 2 : 0) | (m_joyX < -0.5f ? 4 : 0) | (m_joyX > 0.5f ? 8 : 0);
}

// RAM is shared with the picture: the processor gets it once a microsecond, and in modes 0-3 not at
// all while a line is being drawn (the first 40 of its 64 us)
void ElectronCore::ramWait()
{
    m_extra++;
    if (m_m2105) return;
    int at = m_s.lineCycles + m_busCycle + m_extra;
    if (at & 1) { m_extra++; at++; }
    int line = m_s.line;
    if (at >= LINE_CYCLES) { at -= LINE_CYCLES; line++; }
    if (m_s.dispMode < 4 && line < kDispEnd[m_s.dispMode] && at < 80 && m_s.screenRa < 8) m_extra += 80 - at;
}

void ElectronCore::setOption(int id, int value)
{
    if (!m_m2105) {
        switch (id) {
        case 1: m_addons = value; if (!m_isDisc && m_tape[0].empty()) { m_x.plus1 = !m_plus1.empty() && (value & 1); hardReset(); } break;
        case 2: m_x.deck = uint8_t(value & 1); m_x.pos[1] = 0; m_x.bitCount = m_x.highTone = 0; break;
        case 3: m_fast = value != 0; break;
        case 4: startMedium(); break;
        case 5: m_x.pos[m_x.deck] = 0; m_x.bitCount = m_x.highTone = 0; break;
        default: break;
        }
        return;
    }
    if (id == 0 && m_m2105 && value >= 0 && value < 3 && !m_expRom[value].empty() && value != m_s.version) {
        m_s.version = uint8_t(value);
        hardReset();
    }
}

void ElectronCore::keyEvent(int code, bool down)
{
    if (code == 56) { if (down) reset(); return; }   // BREAK
    if (code < 0 || code >= 56) return;
    uint8_t& l = m_s.keys[code >> 2];
    if (down) l |= uint8_t(1 << (code & 3)); else l &= uint8_t(~(1 << (code & 3)));
}

void ElectronCore::memory(std::vector<MemRegion>& out)
{
    out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) });
    if (m_m2105) out.push_back({ "nvram", m_s.nvram, sizeof(m_s.nvram) });
}

void ElectronCore::updateIrq()
{
    if (m_s.intStatus & m_s.intControl & 0x7c) m_s.intStatus |= 0x01; else m_s.intStatus &= uint8_t(~0x01);
    bool irq = (m_s.intStatus & 1) || (m_m2105 && (m_via[0].s.irq || m_via[1].s.irq || (m_s.duIsr & m_s.duImr)));
    m_cpu.setIrq(irq);
}

// SCN2681 (after MAME's mc68681.cpp): the serial channels are idle (transmitters always ready,
// nothing ever received); the counter / timer counts the X1 clock (or X1 / 16) from CTUR:CTLR
// and sets ISR bit 3 when it reaches zero
uint8_t ElectronCore::duartRead(int r)
{
    switch (r) {
    case 0x1: case 0x9: return 0x0c;                       // SRA / SRB: TxRDY, TxEMT
    case 0x4: return 0x00;                                 // IPCR
    case 0x5: return uint8_t(m_s.duIsr | 0x11);            // ISR (both transmitters ready)
    case 0x6: return uint8_t(int(m_s.duCount) >> 8);       // CUR
    case 0x7: return uint8_t(int(m_s.duCount));            // CLR
    case 0xd: return 0x7f;                                 // input port: all lines high
    case 0xe:                                              // start counter
        m_s.duCount = double((m_s.duCtu << 8) | m_s.duCtl);
        m_s.duRunning = 1;
        return 0xff;
    case 0xf:                                              // stop counter (counter mode) / clear the timer's flag
        m_s.duIsr &= uint8_t(~0x08);
        if (!(m_s.duAcr & 0x40)) m_s.duRunning = 0;
        updateIrq();
        return 0xff;
    default: return 0xff;
    }
}

void ElectronCore::duartWrite(int r, uint8_t d)
{
    switch (r) {
    case 0x4:
        m_s.duAcr = d;
        if (d & 0x40) { m_s.duRunning = 1; if (m_s.duCount <= 0) m_s.duCount = double((m_s.duCtu << 8) | m_s.duCtl); }   // timer modes run freely
        break;
    case 0x5: m_s.duImr = d; updateIrq(); break;
    case 0x6: m_s.duCtu = d; break;
    case 0x7: m_s.duCtl = d; break;
    default: break;
    }
}

void ElectronCore::duartTick(int cycles2MHz)
{
    if (!m_s.duRunning) return;
    // counter sources: modes x11 / x111 use X1 / 16, the rest X1 (the IP2 / TxC sources aren't wired here)
    int src = (m_s.duAcr >> 4) & 7;
    double rate = 3686400.0 / ((src == 3 || src == 7) ? 16.0 : 1.0);
    m_s.duCount -= cycles2MHz * rate / 2000000.0;
    if (m_s.duCount <= 0) {
        m_s.duIsr |= 0x08;
        if (m_s.duAcr & 0x40) {
            // timer: reloads (it counts a square wave of half periods; ready every full period)
            double preset = double((m_s.duCtu << 8) | m_s.duCtl);
            if (preset < 1) preset = 1;
            while (m_s.duCount <= 0) m_s.duCount += preset * 2;
        } else {
            m_s.duCount += 65536;   // the counter rolls over and keeps going
        }
        updateIrq();
    }
}

uint8_t ElectronCore::read(uint16_t a)
{
    m_busCycle++;
    if (a < 0x8000) { ramWait(); return m_s.ram[a]; }
    uint8_t data = 0xff;
    if (a >= 0xfc00 && a < 0xff00) {
        // SHEILA (the ULA), then the expansion
        if ((a & 0xff00) == 0xfe00) {
            switch (a & 0x0f) {
            case 0x00: data = uint8_t(0x80 | m_s.intStatus); m_s.intStatus &= uint8_t(~INT_POWER_ON); break;
            case 0x04:                    // cassette shift register
                if (m_m2105) { data = 0; break; }
                data = m_x.tapeByte;
                m_s.intStatus &= uint8_t(~0x10); updateIrq();
                break;
            default: break;
            }
        }
        if (!m_m2105 && (a & 0xff00) == 0xfc00) {
            int j = joyMask();
            if (m_x.plus3 && a >= 0xfcc4 && a < 0xfcc8) data = m_fdc.read(a & 3);
            else if (!m_x.plus3 && a == 0xfcc0) data = uint8_t(0xff & ~((j & 15) | (j & 16)));   // First Byte's switched joystick
            else if (m_x.plus1 && a == 0xfc70) data = m_x.adc;
            else if (m_x.plus1 && a == 0xfc72) data = uint8_t(0x2f | (j & 16 ? 0 : 0x10));   // converted, printer ready, fire up
        }
        if (m_m2105) {
            if ((a & 0xff00) == 0xfc00) {
                switch (a & 0xf0) {
                case 0x50: data &= duartRead(a & 0x0f); break;
                case 0x60: data &= m_via[0].read(a & 0x0f); break;
                case 0x70: data &= m_via[1].read(a & 0x0f); break;
                default: break;
                }
            } else if ((a & 0xff00) == 0xfd00) data &= m_s.nvram[(m_s.ramPage << 8) | (a & 0xff)];
        }
        return data;
    }
    if (a < 0xc000) {
        switch (m_s.rompage) {
        case 8: case 9: {
            // the keyboard: each low address line that's 0 selects a column
            uint8_t k = 0;
            for (int i = 0; i < 14; i++) if (!(a >> i & 1)) k |= uint8_t(m_s.keys[i] | m_typed[i]);
            data = uint8_t(k & 0x0f);
            m_extra++;
            break;
        }
        case 10: case 11: data = m_mos[a & 0x3fff]; break;
        case 4: if (m_x.plus3) data = m_disc[m_x.adfs ? 0 : 1][a & 0x3fff]; break;
        case 12: if (m_x.plus1) data = m_plus1[a & 0xfff]; break;
        default: break;
        }
        if (m_m2105) {
            int r = m_s.romsel;
            int bank = (r <= 3) ? r : (r >= 12 ? r - 12 : -1);
            if (bank >= 0) data &= m_expRom[m_s.version][bank * 0x4000 + (a & 0x3fff)];
        }
        return data;
    }
    return m_mos[0x4000 + (a & 0x3fff)];
}

void ElectronCore::write(uint16_t a, uint8_t d)
{
    m_busCycle++;
    if (a < 0x8000) { ramWait(); m_s.ram[a] = d; return; }
    if ((a & 0xff00) == 0xfe00) ulaWrite(a, d);
    if (!m_m2105) {
        if (m_x.plus3 && a == 0xfcc0) m_fdc.control(d);
        else if (m_x.plus3 && a >= 0xfcc4 && a < 0xfcc8) m_fdc.write(a & 3, d);
        else if (m_x.plus1 && a == 0xfc70) {
            // the ADC0844: channels 1 and 2 are the first stick, full left and up read high
            int j = joyMask(), ch = d & 3;
            float v = ch == 0 ? ((j & 4) ? -1.f : (j & 8) ? 1.f : m_joyX) : ch == 1 ? ((j & 1) ? -1.f : (j & 2) ? 1.f : m_joyY) : 0.f;
            m_x.adc = uint8_t(std::clamp(int(127.5f - v * 127.5f), 0, 255));
        }
        return;
    }
    if ((a & 0xff00) == 0xfc00) {
        switch (a & 0xf0) {
        case 0x50: duartWrite(a & 0x0f, d); break;
        case 0x60: m_via[0].write(a & 0x0f, d); break;
        case 0x70: m_via[1].write(a & 0x0f, d); break;
        case 0xf0: m_s.ramPage = d; break;
        default: break;
        }
    } else if ((a & 0xff00) == 0xfd00) m_s.nvram[(m_s.ramPage << 8) | (a & 0xff)] = d;
    else if (a == 0xfe05 && !(d & 0xf0)) m_s.romsel = d & 0x0f;
}

void ElectronCore::ulaWrite(uint16_t a, uint8_t d)
{
    switch (a & 0x0f) {
    case 0x00: m_s.intControl = d; updateIrq(); break;
    case 0x02: m_s.screenStart = uint16_t((m_s.screenStart & 0x7e00) | ((d & 0xe0) << 1)); break;
    case 0x03: m_s.screenStart = uint16_t((m_s.screenStart & 0x1ff) | ((d & 0x3f) << 9)); break;
    case 0x04:
        if (m_m2105) break;
        m_x.txByte = d; m_x.txFull = 1;
        m_s.intStatus &= uint8_t(~0x20); updateIrq();
        break;
    case 0x05:
        // paging: with pages 8-11 (keyboard, BASIC) selected only 8-15 can be picked
        if ((m_s.rompage & 0x0c) == 0x08) { if (d & 0x08) m_s.rompage = d & 0x0f; }
        else m_s.rompage = d & 0x0f;
        if (d & 0x10) m_s.intStatus &= uint8_t(~INT_DISPLAY_END);
        if (d & 0x20) m_s.intStatus &= uint8_t(~INT_RTC);
        if (d & 0x40) m_s.intStatus &= uint8_t(~0x40);
        updateIrq();
        break;
    case 0x06: m_s.soundDiv = d; break;
    case 0x07:
        m_s.commsMode = (d >> 1) & 3;
        m_s.soundOn = m_s.commsMode == 1;
        m_s.dispMode = (d >> 3) & 7;
        if (m_m2105) break;
        if (m_s.commsMode == 0) {
            if (!m_x.tapeRun) { m_x.tapeRun = 1; m_x.bitCount = m_x.highTone = 0; }
        } else {
            m_x.tapeRun = 0;
            // the receive interrupt comes when recording starts (some games wait for it)
            if (m_s.commsMode == 2) { m_s.intStatus |= 0x10; updateIrq(); }
        }
        if (d & 0x40 && !m_x.motor && m_s.commsMode == 2) m_tape[1].gap();
        m_x.motor = d >> 6 & 1;
        m_x.caps = d >> 7;
        break;
    default:
        if ((a & 0x0f) >= 8) m_s.palette[a & 7] = uint8_t(d ^ 0xff);
        break;
    }
}

uint32_t ElectronCore::pen(int i) const
{
    // MAME's update_palette, worked backwards: pen i -> its register pair and bits
    static const int base[4] = { 0, 4, 5, 1 };
    int pair = -1, k = 0;
    for (int p = 0; p < 4 && pair < 0; p++) for (int o : { 0, 2, 8, 10 }) if (base[p] + o == i) { pair = p * 2; k = o; break; }
    if (pair < 0) return 0xff000000;
    uint8_t lo = m_s.palette[pair], hi = m_s.palette[pair + 1];
    int r, g, b;
    switch (k) {
    case 0: r = hi & 1; g = hi >> 4 & 1; b = lo >> 4 & 1; break;
    case 2: r = hi >> 1 & 1; g = hi >> 5 & 1; b = lo >> 5 & 1; break;
    case 8: r = hi >> 2 & 1; g = lo >> 2 & 1; b = lo >> 6 & 1; break;
    default: r = hi >> 3 & 1; g = lo >> 3 & 1; b = lo >> 7 & 1; break;
    }
    if (m_m2105) {
        // the M2105's amber monitor
        int on = (r || g || b);
        return on ? 0xffffb000 : 0xff000000;
    }
    return 0xff000000u | (r ? 0xff0000u : 0) | (g ? 0xff00u : 0) | (b ? 0xffu : 0);
}

void ElectronCore::drawLine(int y)
{
    uint32_t* row = &m_frame[size_t(y) * 640];
    int mode = m_s.dispMode;
    if (y >= kDispEnd[mode] || m_s.screenRa >= 8) {
        std::fill(row, row + 640, 0xff000000u);
    } else {
        uint32_t pens[16];
        for (int i = 0; i < 16; i++) pens[i] = pen(i);
        int htot = (mode & 4) ? 40 : 80;
        int bpp = kBpp[mode];
        static const int mask[5] = { 0, 0x8, 0xa, 0, 0xf };
        int x = 0;
        for (int h = 0; h < htot; h++) {
            uint16_t addr = uint16_t(m_s.screenAddr + h * 8);
            if (addr & 0x8000) addr = uint16_t(addr - kModeSize[mode]);
            uint8_t data = m_s.ram[addr & 0x7fff];
            int pw = bpp * (80 / htot);
            for (int p = 0; p < 8 / bpp; p++) {
                int idx = ((data >> 7 & 1) << 3 | (data >> 5 & 1) << 2 | (data >> 3 & 1) << 1 | (data >> 1 & 1)) & mask[bpp];
                for (int i = 0; i < pw && x < 640; i++) row[x++] = pens[idx];
                data = uint8_t(data << 1);
            }
        }
    }
    if (m_s.screenRa < 8) m_s.screenAddr++;
    m_s.screenRa++;
    if (m_s.screenRa == kMaxRa[mode]) {
        m_s.screenRa = 0;
        m_s.screenAddr = uint16_t(m_s.screenAddr + ((mode & 4) ? 0x138 : 0x278));
    }
    if (m_s.screenAddr & 0x8000) m_s.screenAddr = uint16_t(m_s.screenAddr - kModeSize[mode]);
}

void ElectronCore::endLine(int line)
{
    if (line < 256) drawLine(line);
    if (line == 100) { m_s.intStatus |= INT_RTC; updateIrq(); }
    if ((line == 250 || line == 256) && line == kDispEnd[m_s.dispMode]) { m_s.intStatus |= INT_DISPLAY_END; updateIrq(); }
    if (line == 311) { m_s.screenAddr = m_s.screenStart; m_s.screenRa = 0; }
}

void ElectronCore::runFrame()
{
    typeKeys();
    frame();
    // a tape that is being read runs by at whatever speed the phone manages
    auto reading = [this] { return m_x.typeAt >= 0 || (m_x.motor && m_s.commsMode == 0 && m_x.pos[m_x.deck] < m_tape[m_x.deck].size()); };
    if (m_m2105 || !m_fast || !reading()) return;
    m_audio.clear();
    auto t0 = std::chrono::steady_clock::now();
    for (int i = 0; i < 60 && reading() && std::chrono::steady_clock::now() - t0 < std::chrono::milliseconds(9); i++) { typeKeys(); frame(); m_audio.clear(); }
    m_audio.resize(size_t(AUDIO_HZ / refreshRate()), 0);
}

void ElectronCore::frame()
{
    const double perSample = 2000000.0 / AUDIO_HZ;
    for (int line = 0; line < LINES; line++) {
        m_s.line = line;
        while (m_s.lineCycles < LINE_CYCLES) {
            m_extra = 0; m_busCycle = 0;
            int n = m_cpu.step() + m_extra;
            m_s.lineCycles += n;
            if (!m_m2105) { tapeCycles(n); m_fdc.tick(n); }
            if (m_m2105) {
                // the VIAs run at 1 MHz
                m_viaHalf += n;
                if (m_viaHalf >= 2) { m_via[0].tick(m_viaHalf / 2); m_via[1].tick(m_viaHalf / 2); m_viaHalf &= 1; }
                duartTick(n);
            }
            // the ULA's square wave: 1 MHz / (32 * (divider + 1))
            m_sampleAcc += n;
            while (m_sampleAcc >= perSample) {
                m_sampleAcc -= perSample;
                int16_t v = 0;
                if (m_s.soundOn) {
                    double f = 1000000.0 / (32.0 * (m_s.soundDiv + 1));
                    m_s.soundPhase += f / AUDIO_HZ;
                    if (m_s.soundPhase >= 1.0) m_s.soundPhase -= 1.0;
                    v = m_s.soundPhase < 0.5 ? 5000 : -5000;
                }
                m_audio.push_back(v);
            }
        }
        m_s.lineCycles -= LINE_CYCLES;
        endLine(line);
    }
    if (m_audio.size() > 44100) m_audio.erase(m_audio.begin(), m_audio.end() - 4410);
}

size_t ElectronCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::memcpy(out, m_audio.data(), n * sizeof(int16_t));
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

bool ElectronCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x4b4c4521;   // '!ELK'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4);
    put(&m_s, sizeof(m_s));
    put(&m_via[0].s, sizeof(m_via[0].s));
    put(&m_via[1].s, sizeof(m_via[1].s));
    struct { uint16_t pc; uint8_t a, x, y, s, p, irq, nmi; } c = { m_cpu.pc, m_cpu.a, m_cpu.x, m_cpu.y, m_cpu.s, m_cpu.p, m_cpu.m_irqLine, m_cpu.m_nmiPending };
    put(&c, sizeof(c));
    if (!m_m2105) { put(&m_x, sizeof(m_x)); m_fdc.save(out); }
    return true;
}

bool ElectronCore::loadState(const std::vector<uint8_t>& in)
{
    struct { uint16_t pc; uint8_t a, x, y, s, p, irq, nmi; } c;
    if (in.size() != 4 + sizeof(m_s) + 2 * sizeof(m_via[0].s) + sizeof(c) + (m_m2105 ? 0 : sizeof(m_x) + ElkFdc::STATE)) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x4b4c4521) return false;
    const uint8_t* p = in.data() + 4;
    std::memcpy(&m_s, p, sizeof(m_s)); p += sizeof(m_s);
    std::memcpy(&m_via[0].s, p, sizeof(m_via[0].s)); p += sizeof(m_via[0].s);
    std::memcpy(&m_via[1].s, p, sizeof(m_via[1].s)); p += sizeof(m_via[1].s);
    std::memcpy(&c, p, sizeof(c)); p += sizeof(c);
    if (!m_m2105) { std::memcpy(&m_x, p, sizeof(m_x)); m_fdc.load(p + sizeof(m_x)); std::memset(m_typed, 0, sizeof(m_typed)); }
    m_cpu.pc = c.pc; m_cpu.a = c.a; m_cpu.x = c.x; m_cpu.y = c.y; m_cpu.s = c.s; m_cpu.p = c.p;
    m_cpu.m_irqLine = c.irq; m_cpu.m_nmiPending = c.nmi;
    return true;
}
