/* PocketPlug: what Caprice32's own files ask of the program around them. SPDX-License-Identifier: GPL-2.0-or-later */
#ifndef PP_CORE_H
#define PP_CORE_H
#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>
#include <stdio.h>
#include <math.h>
#include <libretro.h>

#define RETRO_PATH_MAX 1024
#define COMPUTER_READY 1
#define AUDIO_BYTES 2
#define AUDIO_CHANNELS 2
#define LOGE(...) fprintf(stderr, __VA_ARGS__)

typedef struct { int model, ram, lang; bool tape_fastload, is_dirty; } computer_cfg_t;
typedef struct { unsigned scr_off, vertical_hold; } retro_video_t;
extern computer_cfg_t retro_computer_cfg;
extern retro_video_t retro_video;
extern int emu_status;
extern unsigned tape_input_reads;

int retro_getStyle(void);
int retro_getGfxBpp(void);
int retro_getGfxBps(void);
int retro_getAudioBuffer(void);
uint32_t* retro_getScreenPtr(void);
void retro_message(const char* text);
void* retro_malloc(size_t n);
void retro_free(void* p);
#endif
