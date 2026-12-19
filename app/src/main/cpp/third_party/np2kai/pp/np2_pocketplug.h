// PocketPlug: direct calls into NP2kai (pp/np2_pocketplug.c), alongside its libretro entry points
// SPDX-License-Identifier: MIT
#pragma once
#ifdef __cplusplus
extern "C" {
#endif

void np2pp_rearm(void);                              // ready to start again (sdl/libretro/libretro.c)
void np2pp_fdd(int drive, const char *path, int now); // floppy drive 0 / 1; path NULL ejects; now: no swap delay
void np2pp_hdd(int unit, const char *path);          // IDE/SASI unit 0 / 1, takes effect at the next reset
void np2pp_memsw(int index, int value);              // memory switch 1-8 (index 0-7), set before a reset
void np2pp_reset(void);                              // a hard reset that picks up the hard disks
int np2pp_new_hdd(const char *path, int megabytes);  // a blank .hdi (0: failed)
void np2pp_key(int code, int down);                  // a PC-98 key code 0x00-0x7f
int np2pp_activity(void);                            // bit 0 / 1: floppy drive 1 / 2 busy
unsigned char *np2pp_ram(unsigned *size);            // main memory (the first 1 MB)

#ifdef __cplusplus
}
#endif
