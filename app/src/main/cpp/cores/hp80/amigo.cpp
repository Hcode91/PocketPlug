// PocketPlug - the HP Series 80's floppy drives: see amigo.h
// SPDX-License-Identifier: BSD-3-Clause
#include "amigo.h"
#include <algorithm>
#include <cstring>

// ---- the drive ----
// states: what comes next over secondary address 0
enum { NOTHING, READING, WRITING };

void AmigoDrive::step(const Lines& h)
{
    if (!h.ifc) { s.listen = s.talk = 0; s.phase = 0; out = Lines(); return; }
    if (s.lamp) s.lamp--;
    // a parallel poll: address 0 answers on the highest line
    if (!h.atn && !h.eoi) { out = Lines(); out.dio = s.poll ? 0x7f : 0xff; return; }
    if (!h.atn || s.listen) {
        out.dio = 0xff; out.dav = out.eoi = 1; if (s.phase > 1) s.phase = 0;
        if (h.dav) { out.ndac = 0; out.nrfd = 1; s.phase = 0; }
        else if (!s.phase) { out.nrfd = 0; s.phase = 1; const uint8_t d = uint8_t(~h.dio); if (!h.atn) command(d & 0x7f); else data(d, !h.eoi); out.ndac = 1; }
        return;
    }
    out.nrfd = out.ndac = 1;
    if (!s.talk || s.at >= s.have) { out.dio = 0xff; out.dav = out.eoi = 1; s.phase = 0; return; }
    if (s.phase < 2) s.phase = 2;
    if (s.phase == 2) { out.dio = uint8_t(~s.buf[s.at]); out.eoi = s.at + 1 < s.have; out.dav = 1; if (h.nrfd && !h.ndac) { out.dav = 0; s.phase = 3; } }
    else if (h.ndac) { out.dav = 1; s.phase = 2; s.at++; }
}

void AmigoDrive::command(uint8_t c)
{
    if (c == 0x14 || (c == 0x04 && s.listen)) { s.state = s.dsj = 0; s.cyl = s.head = s.sector = 0; memset(s.status, 0, 4); s.poll = 1; return; }
    if (c < 0x20) return;
    if (c < 0x40) { if (c == 0x3f) s.listen = 0; else if (c == 0x20) { s.listen = 1; s.talk = 0; s.in = 0; s.sec = 0; } s.last = c; return; }
    if (c < 0x60) { s.talk = c == 0x40; if (s.talk) { s.listen = 0; s.have = s.at = 0; } s.last = c; return; }
    if (s.last == 0x5f) { if (c == 0x60) { s.buf[0] = 1; s.buf[1] = 4; s.at = 0; s.have = 2; s.talk = 1; } return; }       // "who are you?": a 9121
    if (s.last == 0x20 && s.listen) { s.sec = c; s.in = 0; if (c != 0x60) s.poll = 0; }
    else if (s.last == 0x40 && s.talk) { s.sec = c; answer(); }
}

void AmigoDrive::answer()
{
    s.at = s.have = 0;
    if (s.sec == 0x70) { s.buf[0] = s.dsj; s.have = 1; s.dsj = 0; }
    else if (s.sec == 0x68) { memcpy(s.buf, s.status, 4); s.have = 4; s.poll = 1; memset(s.status, 0, 4); }
    else if (s.sec == 0x60) {
        s.poll = 0; memset(s.buf, 0, 256); s.have = 256;
        if (s.state == READING && seekOk()) { std::copy_n(&disk[s.unit][size_t(place()) * 256], 256, s.buf); next(); s.lamp = 200000; } else fail(0x0a);
        s.poll = 1;
    } else { s.buf[0] = 0; s.have = 1; }
}

void AmigoDrive::data(uint8_t d, bool end)
{
    if (s.in < 256) s.got[s.in++] = d;
    if (!end && !(s.sec == 0x60 && s.in == 256)) return;
    execute(); s.in = 0;
}

void AmigoDrive::status()
{
    memset(s.status, 0, 4); s.status[1] = s.unit; s.status[2] = 0x0d;
    if (s.unit > 1 || disk[s.unit].empty()) { s.status[0] = 0x13; s.status[2] |= 0x80; s.status[3] = 3; }
}

void AmigoDrive::execute()
{
    const int n = s.in; const uint8_t* g = s.got; const uint8_t op = g[0] & 0x3f;
    if (s.sec == 0x60) {
        if (s.state == WRITING && n == 256 && seekOk()) { std::copy_n(g, 256, &disk[s.unit][size_t(place()) * 256]); dirty[s.unit] = true; next(); s.lamp = 200000; } else fail(0x0a);
    } else if (s.sec == 0x68 || s.sec == 0x69 || s.sec == 0x6a || s.sec == 0x6c) {
        if (n > 1 && g[1] != 15 && op != 0) s.unit = g[1];
        const bool there = s.unit < 2 && !disk[s.unit].empty();
        switch (op) {
        case 0x00: s.unit = 0; s.cyl = 0; s.head = uint8_t(g[1] >> 6); s.sector = g[1] & 63; s.state = READING; break;
        case 0x02:
            if (n == 5) { s.cyl = g[2]; s.head = g[3]; s.sector = g[4]; } else if (n >= 6) { s.cyl = uint16_t(g[2] << 8 | g[3]); s.head = g[4]; s.sector = g[5]; }
            if (!seekOk()) { s.dsj = 1; }
            break;
        case 0x03: status(); break;
        case 0x05: s.state = READING; if (!there) s.dsj = 1; break;
        case 0x08: case 0x0b: case 0x2b: s.state = WRITING; if (!there) s.dsj = 1; break;
        case 0x07: if (!there) s.dsj = 1; break;
        case 0x14: s.status[0] = uint8_t(s.cyl >> 8); s.status[1] = uint8_t(s.cyl); s.status[2] = s.head; s.status[3] = s.sector; break;
        case 0x18: if (there) { std::fill(disk[s.unit].begin(), disk[s.unit].end(), n > 4 ? g[4] : uint8_t(0)); dirty[s.unit] = true; s.cyl = s.head = s.sector = 0; } else s.dsj = 1; break;
        }
    }
    s.poll = 1;
}

// ---- the card ----
void Hp82937::reset()
{
    x = State(); x.cint = 1; x.reset = 1; x.iatn = 1; m_host = AmigoDrive::Lines(); m_mcu.reset(); drive.reset(); lines();
}
void Hp82937::hold(bool on) { if (on == bool(x.reset)) return; x.reset = on; if (on) { x.latch = 0; m_mcu.reset(); lines(); } }

uint8_t Hp82937::read(int reg)
{
    if (!reg) return uint8_t((x.sr & 0x7e) | (x.obf ? 0x80 : 0) | (x.ibf ? 1 : 0));
    if (x.ibf) { x.ibf = 0; halting(); }
    return x.ib;
}
void Hp82937::write(int reg, uint8_t d)
{
    if (reg) { x.ob = d; x.obf = 1; halting(); return; }
    x.cr = d; hold(d & 0x80); x.cint = !(d & 1);
}
uint8_t Hp82937::mcsExtRead(uint8_t a)
{
    switch (a) {
    case 0: return uint8_t((x.cr & 0x7e) | (x.obf ? 0x80 : 0) | (x.ibf ? 1 : 0));
    case 1: x.obf = 0; halting(); return x.ob;
    case 3: return 0xf5;                                            // the switches: address 21, in charge of the bus
    }
    return 0xff;
}
void Hp82937::mcsExtWrite(uint8_t a, uint8_t d)
{
    if (a == 0) { if (!(x.sr & 1) && d & 1) x.service = 1; x.sr = d; x.hlten = d >> 7; halting(); }
    else if (a == 1) { x.ib = d; x.ibf = 1; halting(); }
    else if (a == 3) { x.latch = d; lines(); }
}
uint8_t Hp82937::mcsPortRead(int port)
{
    const auto& o = drive.out;
    if (port == 2) return x.dioOut ? 0xff : uint8_t(m_host.dio & o.dio);
    uint8_t v = 0xe0 | (x.iatn ? 0x10 : 0);                        // IFC, REN, and nobody asks for service
    const bool ndac = !(x.latch & 1) || x.iatn;
    if (x.talker) v |= uint8_t(0x0c | (ndac && m_host.ndac && o.ndac ? 2 : 0) | (m_host.nrfd && o.nrfd ? 1 : 0));
    else v |= uint8_t((m_host.eoi && o.eoi ? 8 : 0) | (m_host.dav && o.dav ? 4 : 0) | (ndac ? 2 : 0) | 1);
    return v;
}
void Hp82937::lines()
{
    const uint8_t p1 = m_mcu.s.p1; const bool active = x.latch & 0x20;
    x.iatn = p1 >> 4 & 1; m_host.atn = active ? x.iatn : 1;
    x.talker = (active && !x.iatn) || (x.latch & 0x10 && x.iatn);
    m_host.nrfd = m_host.dav = m_host.eoi = m_host.ndac = 1;
    if (x.talker) { m_host.dav = p1 >> 2 & 1; m_host.eoi = p1 >> 3 & 1; }
    else { m_host.nrfd = p1 & 1; m_host.ndac = (x.latch & 1 && !x.iatn) ? 0 : p1 >> 1 & 1; }
    m_host.ifc = p1 >> 7;
    const bool eoi = m_host.eoi && drive.out.eoi;
    x.dioOut = (x.iatn || eoi) && x.talker;
    m_host.dio = x.dioOut ? m_mcu.s.p2 : 0xff;
    const bool ren = p1 >> 6 & 1;
    m_mcu.setIrq((x.latch & 8 && !m_host.ifc) || (x.latch & 4 && ren) || (x.latch & 2 && !x.iatn));
}
void Hp82937::step(int cycles)
{
    x.left += cycles * 7333;                                        // 11 MHz / 15 against 613 kHz
    while (x.left > 0) {
        if (x.reset) { x.left = 0; drive.step(m_host); return; }
        x.left -= m_mcu.step() * 6130;
        for (int i = 0; i < 2; i++) { const uint8_t e = drive.out.eoi; drive.step(m_host); if (e != drive.out.eoi) lines(); }
    }
}
