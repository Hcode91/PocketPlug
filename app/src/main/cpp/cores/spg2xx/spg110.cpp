// PocketPlug - SunPlus SPG110 video. See spg110.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "spg110.h"
#include "spg110_colors.h"
#include "spg2xx.h"
#include <algorithm>
#include <cstring>

#define TIMER(cls, fn) [](void* c, int p) { ((cls*)c)->fn(p); }

uint32_t Spg110Video::rgb(uint16_t hsl)
{
    int h = hsl & 127, sat = hsl >> 7 & 7, l = hsl >> 10;
    if (h >= 88) h -= 88;
    const auto& c = kSpg110Colors[h][sat];
    auto conv = [l](float i, float k) { return uint32_t(std::max(0, std::min(255, int(i + float(l) * k + 0.5f)))); };
    return 0xff000000u | conv(c.ri, c.rs) << 16 | conv(c.gi, c.gs) << 8 | conv(c.bi, c.bs);
}

void Spg110Video::start()
{
    m_pos = m_soc->m_machine.timer_alloc(TIMER(Spg110Video, posHit), this);
    m_dma = m_soc->m_machine.timer_alloc(TIMER(Spg110Video, dmaDone), this);
    m_pos->adjust(attotime::never());
    m_dma->adjust(attotime::never());
}

void Spg110Video::reset()
{
    std::memset(&s, 0, sizeof(s));
    s.regs[0x36] = s.regs[0x37] = 0x1ff;
    rebuildPalette();
}

void Spg110Video::irqs()
{
    bool on = (s.blkEn && s.blkFlag) || (s.dmaEn && s.dmaFlag) || (s.posEn && s.posFlag);
    m_soc->m_cpu.set_state_unsynced(UNSP_IRQ0_LINE, on ? 1 : 0);
}

void Spg110Video::posTimer()
{
    int h = s.regs[0x37] & 0x1ff, v = s.regs[0x36] & 0x1ff;
    if (h < 320 && v < 240) m_pos->adjust(m_soc->m_screen.time_until_pos(v, h));
    else m_pos->adjust(attotime::never());
}

void Spg110Video::posHit(int)
{
    s.posFlag = 1;
    irqs();
    m_soc->update_partial(m_soc->m_screen.vpos());
    posTimer();
}

// the private memory (word addresses)
uint16_t Spg110Video::vread(uint32_t a) const
{
    if (a < 0x1800) return s.vram[a];
    if (a >= 0x2000 && a < 0x2100) return s.sprTile[a & 0xff];
    if (a >= 0x2100 && a < 0x2200) return s.spr1[a & 0xff];
    if (a >= 0x2200 && a < 0x2300) return s.spr2[a & 0xff];
    if (a >= 0x4000 && a < 0x4100) return s.pal[a & 0xff];
    return 0;
}

void Spg110Video::vwrite(uint32_t a, uint16_t d)
{
    if (a < 0x1800) s.vram[a] = d;
    else if (a >= 0x2000 && a < 0x2100) s.sprTile[a & 0xff] = d;
    else if (a >= 0x2100 && a < 0x2200) s.spr1[a & 0xff] = d;
    else if (a >= 0x2200 && a < 0x2300) s.spr2[a & 0xff] = d;
    else if (a >= 0x4000 && a < 0x4100) { s.pal[a & 0xff] = d; m_rgb[a & 0xff] = rgb(d); }
}

void Spg110Video::dma(uint16_t len)
{
    s.dmaFlag = 0; s.dmaBusy = 1;
    irqs();
    uint32_t src = s.dmaSrc | uint32_t(s.dmaSrcSeg) << 16, dst = s.dmaDst;
    if ((dst & 0xc000) == 0x4000) dst &= 0x40ff;     // the palette
    for (int i = 0; i < (len & 0x1fff); i++) {
        vwrite(dst, m_soc->read_word(src));
        src += s.dmaSrcStep; dst += s.dmaDstStep;
    }
    s.dmaSrcSeg = 0;
    s.dmaDst = uint16_t(dst); s.dmaSrc = uint16_t(src);
    m_dma->adjust(attotime::from_hz(50000));
}

uint16_t Spg110Video::read(uint32_t a)
{
    uint32_t r = a - 0x2000;
    if (r >= 0x300) return 0;
    switch (r) {
    case 0x28: case 0x29: case 0x42: return 0;
    case 0x37: return uint16_t(m_soc->m_screen.hpos());
    case 0x62: return 0x1fff;
    case 0x63: return uint16_t(s.dmaEn | s.dmaFlag << 1 | s.blkEn << 2 | s.blkFlag << 3 | s.posEn << 4 | s.posFlag << 5 | 0x600 | s.dmaBusy << 11);
    case 0x65: return vread(s.dmaDst);
    case 0x68: return s.dmaSrcStep;
    default: return s.regs[r];
    }
}

void Spg110Video::write(uint32_t a, uint16_t d)
{
    uint32_t r = a - 0x2000;
    if (r >= 0x300) return;
    s.regs[r] = d;
    switch (r) {
    case 0x36: case 0x37: posTimer(); break;
    case 0x60: s.dmaDst = d; break;
    case 0x62: dma(d); break;
    case 0x63:
        s.dmaEn = d & 1; s.blkEn = d >> 2 & 1; s.posEn = d >> 4 & 1;
        if (d & 0x02) s.dmaFlag = 0;
        if (d & 0x08) s.blkFlag = 0;
        if (d & 0x20) s.posFlag = 0;
        irqs();
        break;
    case 0x64: s.dmaDstStep = d; break;
    case 0x65: vwrite(s.dmaDst, d); break;
    case 0x66: s.dmaSrc = d; break;
    case 0x67: s.dmaSrcSeg = d; break;
    case 0x68: s.dmaSrcStep = d; break;
    default: break;
    }
}

// one row of a tile or sprite
void Spg110Video::strip(int, int x, uint32_t addr, int w, int bpp, bool flip, int pal)
{
    int nc = (bpp + 1) * 2;
    int base = bpp == 3 ? 0 : pal << 4;
    uint32_t bits = 0; int nbits = 0;
    for (int i = 0; i < w; i++) {
        bits <<= nc;
        if (nbits < nc) { bits |= uint32_t(m_soc->read_word(addr++ & 0x3fffff)) << (nc - nbits); nbits += 16; }
        nbits -= nc;
        int pen = (base + (bits >> 16)) & 0xff;
        bits &= 0xffff;
        int xx = (x + (flip ? w - 1 - i : i)) & 0x1ff;
        if (xx >= 320) continue;
        uint16_t tr = s.regs[0x50 + (pen >> 4)];
        if ((tr & 0x10) && (pen & 0xf) == (tr & 0xf)) continue;
        m_line[xx] = m_rgb[pen];
    }
}

void Spg110Video::page(int line, int pri, const uint16_t* r)
{
    uint16_t attr = r[2], ctrl = r[3];
    if (!(ctrl & 8)) return;
    int bpp = attr & 3, w = 8 << (attr >> 4 & 3), h = 8 << (attr >> 6 & 3);
    int xs = r[0] & 0x1ff, y = (line + (r[1] & 0xff)) & 0xff;
    int count = 512 / w, row = y / h, ty = y % h;
    uint32_t base = 0x40u * s.regs[0x20], perRow = uint32_t((bpp + 1) * 2 * w / 16);
    for (int i = 0; i < count; i++) {
        int x = (w * i - xs) & 0x1ff;
        if (x >= 320 && x + w <= 512) continue;
        uint32_t at = uint32_t(count * row + i);
        uint16_t tile = vread((ctrl & 4) ? r[4] : r[4] + at);
        if (!tile) continue;
        int pal = attr >> 8 & 0xf, p = attr >> 12 & 3; bool fx = false, fy = false;
        if (!(ctrl & 2)) {
            uint16_t e = vread(r[5] + at / 2);
            e = (i & 1) ? e & 0xff : e >> 8;
            pal = e & 0xf; p = e >> 4 & 3; fx = e & 0x40; fy = e & 0x80;
        }
        if (p != pri) continue;
        strip(line, x, base + perRow * uint32_t(h) * tile + perRow * uint32_t(fy ? h - 1 - ty : ty), w, bpp, fx, pal);
    }
}

void Spg110Video::sprites(int line, int pri)
{
    uint32_t base = 0x40u * s.regs[0x20];
    for (int n = 0; n < 256; n++) {
        uint16_t tile = s.sprTile[n], a2 = s.spr2[n];
        if (!tile || (a2 >> 12 & 3) != pri) continue;
        int w = 8 << (a2 >> 4 & 3), h = 8 << (a2 >> 6 & 3), bpp = a2 & 3;
        int x = (s.spr1[n] >> 8) + ((a2 & 0x4000) ? 0 : 0x100), y = (s.spr1[n] & 0xff) + ((a2 & 0x8000) ? 0 : 0x100);
        y = (0x1ff - y - 127 - h / 2) & 0x1ff;
        x = (x - 96 - w / 2) & 0x1ff;
        int ty = (line - y) & 0x1ff;
        if (ty >= h) continue;
        uint32_t perRow = uint32_t((bpp + 1) * 2 * w / 16);
        strip(line, x, base + perRow * uint32_t(h) * tile + perRow * uint32_t((a2 & 8) ? h - 1 - ty : ty), w, bpp, a2 & 4, a2 >> 8 & 0xf);
    }
}

void Spg110Video::render(int y0, int y1, uint32_t* bitmap)
{
    for (int y = y0; y <= y1; y++) {
        std::fill(m_line, m_line + 320, m_rgb[0]);
        for (int p = 0; p < 4; p++) {
            page(y, p, &s.regs[0x10]);
            page(y, p, &s.regs[0x16]);
            sprites(y, p);
        }
        std::memcpy(bitmap + y * 320, m_line, sizeof(m_line));
    }
}
