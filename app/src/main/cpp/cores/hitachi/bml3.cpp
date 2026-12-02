// PocketPlug - Hitachi Basic Master Level 3. See bml3.h.
// SPDX-License-Identifier: GPL-2.0-or-later

#include "bml3.h"
#include <algorithm>
#include <cstring>

namespace {
constexpr int CPU_HZ = 1008000;
constexpr int RATE = 44100;
constexpr double KB_HZ = 7875.0;      // keyboard scan: the 15.75 kHz hsync / 2
uint32_t pen(int c) { return 0xff000000u | ((c & 2) ? 0xff0000u : 0) | ((c & 4) ? 0xff00u : 0) | ((c & 1) ? 0xffu : 0); }
}

Bml3Core::Bml3Core(bool mk5) : m_mk5(mk5), m_pia(this)
{
    std::memset(m_rom, 0xff, sizeof(m_rom));
    std::memset(m_font, 0, sizeof(m_font));
    std::memset(m_fb, 0, sizeof(m_fb));
    std::memset(&m_s, 0, sizeof(m_s));
    m_cpu.ctx = this; m_cpu.rd = rdT; m_cpu.wr = wrT;
}

bool Bml3Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        if (r.name == "598 p16611.ic3" && r.data.size() == 0x2000) { std::memcpy(m_rom, r.data.data(), 0x2000); got |= 1; }
        if (r.name == "599 p16561.ic4" && r.data.size() == 0x2000) { std::memcpy(m_rom + 0x2000, r.data.data(), 0x2000); got |= 2; }
        if (r.name == "600 p16681.ic5" && r.data.size() == 0x2000) { std::memcpy(m_rom + 0x4000, r.data.data(), 0x2000); got |= 4; }
        if (r.name == "font.rom" && r.data.size() == 0x1000) { std::memcpy(m_font, r.data.data(), 0x1000); got |= 8; }
        if (r.name == "kanji.rom" && r.data.size() == 0x20000) m_kanji = r.data;
    }
    if (got != 15) { error = "Missing the BASIC ROMs (598, 599, 600) or font.rom"; return false; }
    // power-on: the mode registers start from the DIP switches' 40/80 column setting
    m_s.hres = (m_dip & 4) ? 0xc0 : 0x40;
    reset();
    return true;
}

void Bml3Core::reset()
{
    m_s.bankA = m_s.bankC = m_s.bankE = m_s.bankF = m_s.bankG = 0;
    m_s.firqMask = 0x80; m_s.firqStatus = 0;
    m_s.attrLatch = 0; m_s.vres = 0;
    m_s.kbIntEnabled = 0; m_s.kbNmiDisabled = 0; m_s.kbCounterOff = 0; m_s.kbEmpty = 0; m_s.kbScancode = 0; m_s.kbt = 0;
    m_s.crtcIndex = 0; m_s.nmi = 0;
    m_s.igView = 0; m_s.igen = 0;
    m_pia.reset();
    m_s.bankA = m_s.bankC = m_s.bankE = m_s.bankF = m_s.bankG = 0;   // the PIA reset doesn't switch banks
    m_cpu.setIrq(false); m_cpu.setFirq(false);
    m_cpu.reset();
}

void Bml3Core::setOption(int id, int value)
{
    if (id == 0) m_dip = uint8_t((m_dip & ~4) | (value ? 0 : 4));
    if (id == 1) m_dip = uint8_t((m_dip & ~2) | (value ? 2 : 0));
}

void Bml3Core::keyEvent(int code, bool down)
{
    if (code >= 0 && code < 0x60) {
        uint32_t b = 1u << (code & 31);
        if (down) m_keys[code >> 5] |= b; else m_keys[code >> 5] &= ~b;
    } else if (code == 0x60) {
        if (down && !m_break) { m_s.nmi = 0x80; if (!m_s.kbNmiDisabled) m_cpu.nmi(); }
        if (!down) m_s.nmi = 0;
        m_break = down;
    }
}

void Bml3Core::outA(uint8_t d)
{
    // PIA port A: ROM / RAM read selection for the banked areas
    if (!(d & 0x02)) m_s.bankA = (d >> 6) & 1;
    if (!(d & 0x04)) m_s.bankC = (d >> 7) & 1;
    if (!(d & 0x08)) m_s.bankE = (d >> 7) & 1;
    m_s.bankF = d & 1;
    m_s.bankG = (d >> 1) & 1;
}

uint8_t Bml3Core::read(uint16_t a)
{
    if (a >= 0x0400 && a < 0x4400) {
        uint16_t o = a - 0x400;
        if (!(m_s.attrLatch & 0x80)) m_s.attrLatch = m_s.aram[o];
        return m_s.vram[o];
    }
    if (a < 0xa000) return m_s.ram[a];
    if (a >= 0xff00 && a < 0xfff0) return io(uint8_t(a));
    bool ramSel = a < 0xc000 ? m_s.bankA : a < 0xe000 ? m_s.bankC : a < 0xf000 ? m_s.bankE : a < 0xff00 ? m_s.bankF : m_s.bankG;
    if (ramSel) return m_s.ram[a];
    if (a >= 0xfff0) return m_rom[a - 0xa000];
    return m_rom[a - 0xa000];
}

void Bml3Core::write(uint16_t a, uint8_t d)
{
    if (a >= 0x0400 && a < 0x4400) {
        uint16_t o = a - 0x400;
        m_s.vram[o] = d;
        m_s.aram[o] = uint8_t(m_s.attrLatch & (m_mk5 ? 0x3f : 0x1f));
        return;
    }
    if (a >= 0xff00 && a < 0xfff0) { ioW(uint8_t(a), d); return; }
    if (m_mk5 && m_s.igView && a >= 0xa000 && a < 0xa800) {
        for (int i = 0; i < 3; i++) if (m_s.igen >> i & 1) m_s.ig[(a - 0xa000) + 0x800 * i] = d;
        return;
    }
    m_s.ram[a] = d;
}

uint8_t Bml3Core::io(uint8_t off)
{
    switch (off) {
    case 0x75: case 0x76:
        if (m_kanji.empty()) return 0xff;
        return m_kanji[((uint32_t(m_s.kanjiAddr) << 1) + (off - 0x75)) & 0x1ffff];
    case 0xc0: case 0xc1: case 0xc2: case 0xc3: return m_pia.read(off & 3);
    case 0xc4: return 0x02;                    // ACIA status: transmitter empty, nothing received
    case 0xc5: return 0x00;
    case 0xc6: return 0x00;                    // 6845 status
    case 0xc7: return (m_s.crtcIndex >= 14 && m_s.crtcIndex <= 17) ? m_s.crtc[m_s.crtcIndex] : 0x00;
    case 0xc8: return m_s.nmi;
    case 0xc9: return m_dip;
    case 0xca: { uint8_t r = uint8_t(m_s.firqStatus << 7); m_s.firqStatus = 0; m_cpu.setFirq(false); return r; }
    case 0xd3: return 0xff;
    case 0xd7: return m_s.baud;
    case 0xd8: return m_s.attrLatch;
    case 0xe0: {
        m_cpu.setIrq(false);
        uint8_t r = m_s.kbScancode;
        m_s.kbScancode &= 0x7f;
        return r;
    }
    default: return 0xff;
    }
}

void Bml3Core::ioW(uint8_t off, uint8_t d)
{
    switch (off) {
    case 0x75: case 0x76: {
        int o = off - 0x75;
        m_s.kanjiAddr = uint16_t((m_s.kanjiAddr & (0xff << (o * 8))) | (d << ((o ^ 1) * 8)));
        break;
    }
    case 0xc0: case 0xc1: case 0xc2: case 0xc3: m_pia.write(off & 3, d); break;
    case 0xc6: m_s.crtcIndex = d & 0x1f; break;
    case 0xc7: m_s.crtc[m_s.crtcIndex] = d; break;
    case 0xd0: m_s.hres = d; break;
    case 0xd3: m_s.speaker = d >> 7; break;
    case 0xd4:
        m_s.firqMask = d & 0x80;
        if (m_s.firqMask) { m_s.firqStatus = 0; m_cpu.setFirq(false); }
        break;
    case 0xd6: m_s.vres = d; break;
    case 0xd7: m_s.baud = d & 1; break;
    case 0xd8: m_s.attrLatch = d; break;
    case 0xe0:
        m_s.kbIntEnabled = (d >> 6) & 1;
        m_s.kbNmiDisabled = !(d >> 7);
        m_s.kbCounterOff = (d >> 3) & 1;
        break;
    case 0xe9: if (m_mk5) m_s.igView = d & 1; break;
    case 0xea: if (m_mk5) m_s.igen = d & 7; break;
    default: break;
    }
}

void Bml3Core::keyboardTick()
{
    bool trigger = false;
    if (!(m_s.kbScancode & 0x80)) {
        m_s.kbScancode = (m_s.kbScancode + 1) & 0x7f;
        if (m_s.kbCounterOff) m_s.kbScancode &= 7;
        if (m_s.kbScancode == 0x7f) {
            if (m_s.kbEmpty == 1) trigger = true;      // a full scan with nothing held: key released
            if (m_s.kbEmpty > 0) m_s.kbEmpty--;
        } else if (m_s.kbScancode < 96) {
            if (m_keys[m_s.kbScancode / 32] >> (m_s.kbScancode % 32) & 1) { m_s.kbEmpty = 2; trigger = true; }
        }
        if (trigger) {
            m_s.kbt = 0xfff;
            m_s.kbScancode |= 0x80;
            if (m_s.kbIntEnabled) m_cpu.setIrq(true);
        }
    } else {
        if (m_s.kbt > 0) m_s.kbt--;
        if (m_s.kbt == 1) m_s.kbScancode &= 0x7f;
    }
}

void Bml3Core::render()
{
    const uint8_t* R = m_s.crtc;
    int hdisp = R[1], vdisp = R[6] & 0x7f, maxRa = (R[9] & 0x1f) + 1;
    const bool interlace = (R[8] & 3) != 0;
    const bool lowres = m_s.hres & 0x40;
    const bool wide = m_s.hres & 0x80;
    const uint8_t bg = m_s.hres & 7;
    if (hdisp <= 0 || vdisp <= 0) { std::fill(m_fb, m_fb + 640 * 400, pen(bg)); return; }
    hdisp = std::min(hdisp, 80);
    const uint16_t start = uint16_t(R[12] << 8 | R[13]) & 0x3fff;
    const uint16_t cursor = uint16_t(R[14] << 8 | R[15]) & 0x3fff;
    const int curStart = R[10] & 0x1f, curEnd = R[11] & 0x1f, curMode = (R[10] >> 5) & 3;
    const bool curOn = curMode == 0 || (curMode == 2 && (m_frameNo & 8)) || (curMode == 3 && (m_frameNo & 16));
    const int lines = std::min(400, vdisp * maxRa);
    // 40-column text is shown double width; short frames are line-doubled
    const int xscale = (hdisp * 8 <= 320) ? 2 : 1;
    const int yscale = lines <= 200 ? 2 : 1;
    std::fill(m_fb, m_fb + 640 * 400, pen(bg));
    for (int row = 0; row < vdisp; row++) {
        uint16_t ma = uint16_t(start + row * hdisp);
        for (int ra0 = 0; ra0 < maxRa; ra0++) {
            int y = row * maxRa + ra0;
            if (y * yscale >= 400) break;
            int ra = interlace ? ra0 >> 1 : ra0;
            uint32_t line[640];
            int cursorX = -1;
            if (curOn && cursor >= ma && cursor < ma + hdisp && ra0 >= curStart && ra0 <= curEnd) cursorX = cursor - ma;
            for (int x = 0; x < hdisp; x++) {
                uint16_t mem = lowres ? uint16_t((ma + x - 0x400) & 0x3fff)
                                      : uint16_t((ma + x + ra * (hdisp / 40) * 0x400 - 0x400) & 0x3fff);
                uint8_t attr = m_s.aram[mem], raw = m_s.vram[mem];
                uint32_t* d = &line[x * 8];
                if (m_mk5 && (attr & 0x20)) {
                    for (int xi = 0; xi < 8; xi++) {
                        int p = 0;
                        for (int i = 0; i < 3; i++) if (m_s.ig[(raw << 3) + (ra & 7) + i * 0x800] >> (7 - xi) & 1) p |= 1 << i;
                        d[xi] = pen(p);
                    }
                    continue;
                }
                uint8_t color = attr & 7;
                bool reverse = ((attr >> 3) & 1) ^ (x == cursorX);
                uint8_t dots;
                if (attr & 0x10) dots = lowres ? uint8_t(((raw >> (ra / 2)) & 0x11) * 0xf) : raw;
                else {
                    int tile = raw & 0x7f, bank = raw >> 7;
                    // interlace: 16 lines from the font (bank 1 has its own odd lines);
                    // otherwise 8 lines, the bank picking the even or odd ones
                    dots = interlace ? m_font[((bank << 11) | (tile << 4) | (bank ? (ra0 & 15) : (ra0 & 14))) & 0xfff]
                                     : m_font[((tile << 4) | ((ra & 7) << 1) | bank) & 0xfff];
                }
                for (int xi = 0; xi < 8; xi++) {
                    bool on = (dots >> (7 - xi)) & 1;
                    d[xi] = pen((on != reverse) ? color : bg);
                }
            }
            (void)wide;
            for (int yy = 0; yy < yscale; yy++) {
                uint32_t* out = &m_fb[(y * yscale + yy) * 640];
                for (int px = 0; px < hdisp * 8 && px * xscale < 640; px++)
                    for (int s = 0; s < xscale; s++) out[px * xscale + s] = line[px];
            }
        }
    }
}

void Bml3Core::runFrame()
{
    // vblank: the system timer FIRQ (MAME: timer_firq on the screen's vblank)
    if (!m_s.firqMask) { m_s.firqStatus = 1; m_cpu.setFirq(true); }
    const int samples = RATE / 60;
    for (int i = 0; i < samples; i++) {
        double want = double(CPU_HZ) / RATE + m_cycCarry;
        int budget = int(want);
        int done = 0;
        while (done < budget) {
            int c = m_cpu.step();
            done += c;
            m_kbCarry += c * KB_HZ / CPU_HZ;
            while (m_kbCarry >= 1.0) { m_kbCarry -= 1.0; keyboardTick(); }
        }
        m_cycCarry = want - done;
        m_audio.push_back(m_s.speaker ? 6000 : -6000);
    }
    m_frameNo++;
    render();
}

size_t Bml3Core::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy(m_audio.begin(), m_audio.begin() + n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + n);
    return n;
}

bool Bml3Core::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x334c4d42;   // 'BML3'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4); put(&m_s, sizeof(m_s)); put(&m_cpu.r, sizeof(m_cpu.r)); put(&m_pia.s, sizeof(m_pia.s));
    return true;
}

bool Bml3Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_s) + sizeof(m_cpu.r) + sizeof(m_pia.s)) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x334c4d42) return false;
    const uint8_t* p = in.data() + 4;
    std::memcpy(&m_s, p, sizeof(m_s)); p += sizeof(m_s);
    std::memcpy(&m_cpu.r, p, sizeof(m_cpu.r)); p += sizeof(m_cpu.r);
    std::memcpy(&m_pia.s, p, sizeof(m_pia.s));
    return true;
}
