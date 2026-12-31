/* PocketPlug: always 32 bits a pixel. SPDX-License-Identifier: GPL-2.0-or-later */
#pragma once
unsigned int rgb2color_24bpp(unsigned int r, unsigned int g, unsigned int b);
void video_set_palette_antialias_24bpp(void);
#define rgb2color_16bpp rgb2color_24bpp
#define rgb2color_8bpp rgb2color_24bpp
#define video_set_palette_antialias_16bpp video_set_palette_antialias_24bpp
#define video_set_palette_antialias_8bpp video_set_palette_antialias_24bpp
