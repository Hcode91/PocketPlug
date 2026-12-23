// PocketPlug - SunPlus SPG110 ("PA7801"), the smaller chip before the SPG2xx
// SPDX-License-Identifier: BSD-3-Clause
//
// Port of MAME's machine/spg110.cpp and spg110_video.cpp (David Haywood). The CPU, I/O block and
// sound engine are the SPG2xx core's; this is its video side: tiles, sprites and palette live in a
// private memory that only the DMA unit reaches.

#pragma once
#include <cstdint>
#include "spg_lite.h"
class Spg2xxCore;

class Spg110Video {
public:
    explicit Spg110Video(Spg2xxCore* soc) : m_soc(soc) {}
    void start();
    void reset();
    void render(int y0, int y1, uint32_t* bitmap);
    void vblank(int state) { s.blkFlag = state != 0; irqs(); }
    uint16_t read(uint32_t a);              // 0x2000-0x2fff
    void write(uint32_t a, uint16_t d);

    struct State {
        uint16_t regs[0x300];               // as written, 0x2000-0x22ff
        uint16_t vram[0x1800], sprTile[0x100], spr1[0x100], spr2[0x100], pal[0x100];
        uint16_t dmaSrc, dmaSrcSeg, dmaSrcStep, dmaDst, dmaDstStep;
        uint8_t blkEn, blkFlag, dmaEn, dmaFlag, posEn, posFlag, dmaBusy;
    } s;
    void rebuildPalette() { for (int i = 0; i < 256; i++) m_rgb[i] = rgb(s.pal[i]); }

private:
    static uint32_t rgb(uint16_t hsl);
    void irqs();
    void dma(uint16_t len);
    uint16_t vread(uint32_t a) const;
    void vwrite(uint32_t a, uint16_t d);
    void posTimer();
    void posHit(int);
    void dmaDone(int) { s.dmaFlag = 1; s.dmaBusy = 0; irqs(); }
    void page(int line, int pri, const uint16_t* r);
    void sprites(int line, int pri);
    void strip(int line, int x, uint32_t addr, int w, int bpp, bool flip, int pal);

    Spg2xxCore* m_soc;
    emu_timer* m_pos = nullptr;
    emu_timer* m_dma = nullptr;
    uint32_t m_rgb[256];
    uint32_t m_line[320];
};
