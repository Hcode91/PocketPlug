/* PocketPlug - C interface to Tsugaru, the FM TOWNS emulator by Soji Yamakawa (CaptainYS)
   SPDX-License-Identifier: BSD-3-Clause

   Tsugaru is built as a shared library of its own with every name hidden except these, so its global
   classes (Device, YM2612, Memory ...) can't meet the other cores'. One machine at a time. */
#ifndef PP_TSUGARU_API_H
#define PP_TSUGARU_API_H
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
#define TOWNS_API __attribute__((visibility("default")))

/* disc data that isn't a plain file: size returns -1 for a name it doesn't know */
typedef struct towns_host_files {
    void* ctx;
    long long (*size)(void* ctx, const char* name);
    int (*read)(void* ctx, const char* name, long long offset, unsigned char* dst, int len);
} towns_host_files;

typedef struct towns_config {
    const char* rom_dir;     /* FMT_SYS.ROM, FMT_DOS.ROM, FMT_FNT.ROM, FMT_DIC.ROM, FMT_F20.ROM, MYTOWNS.ROM */
    int model;               /* 0 default, 1 Model 1/2 (386DX), 2 FM TOWNS II MX (486) */
    int mhz;                 /* CPU clock */
    int ram_mb;
    int fpu;
    int pad6;                /* 1: six-button pad in port 1 */
    const uint8_t* cmos;     /* the battery-backed settings, or NULL */
    size_t cmos_size;
    const char* fd[2];
    const char* cd;
    const char* hd;
    int boot_key;            /* 0 none, 1 CD, 2 floppy 0, 3 hard disk 0 */
} towns_config;

/* the FreeTOWNS project's compatible ROMs (rom/), a zlib stream of FMT_SYS, FMT_DOS, FMT_FNT, FMT_DIC, FMT_F20 */
TOWNS_API const uint8_t* towns_free_roms(size_t* size);
TOWNS_API void towns_set_host_files(const towns_host_files* files);
/* 0 when it started, otherwise an error text */
TOWNS_API const char* towns_start(const towns_config* cfg);
TOWNS_API void towns_stop(void);
TOWNS_API void towns_reset(void);
/* runs one screen refresh (towns_refresh_rate); stops early and returns a text when the machine can't go on */
TOWNS_API const char* towns_run_frame(void);
/* powered itself off (software can) */
TOWNS_API double towns_refresh_rate(void);
TOWNS_API int towns_powered_off(void);
/* the newest picture, RGBA bytes */
TOWNS_API const uint8_t* towns_picture(int* w, int* h);
/* 44.1 kHz stereo made since the last call; returns frames */
TOWNS_API size_t towns_audio(int16_t* lr, size_t max_frames);

TOWNS_API void towns_key(int code, int down);        /* JIS key code 0x01-0x7d */
/* bits: up down left right A B run select, then C X Y Z on the six-button pad */
TOWNS_API void towns_pad(uint32_t bits);
TOWNS_API void towns_mouse(int dx, int dy, int left, int right);
/* moves the pointer towards a place on the picture; 0 when the software running doesn't use the mouse BIOS */
TOWNS_API int towns_mouse_to(int x, int y);
TOWNS_API void towns_set_mhz(int mhz);

TOWNS_API int towns_fd_insert(int drive, const char* path);
TOWNS_API void towns_fd_eject(int drive);
TOWNS_API const char* towns_cd_insert(const char* path);   /* 0 when it's in */
TOWNS_API void towns_cd_eject(void);
TOWNS_API void towns_flush_disks(void);
/* bit 0/1 floppies, 2 CD, 3 hard disk */
TOWNS_API int towns_activity(void);

TOWNS_API uint8_t* towns_ram(size_t* size);
TOWNS_API const uint8_t* towns_cmos(size_t* size);
TOWNS_API size_t towns_save_state(uint8_t* out, size_t max);  /* out NULL: makes it and returns the size */
TOWNS_API int towns_load_state(const uint8_t* in, size_t size);
#ifdef __cplusplus
}
#endif
#endif
