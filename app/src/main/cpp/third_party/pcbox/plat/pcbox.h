/* PocketPlug - the PC engine (86Box) as a library: what the app's core calls. SPDX-License-Identifier: GPL-2.0-or-later */
#pragma once
#include <stdint.h>
#include <stddef.h>
#ifdef __cplusplus
extern "C" {
#endif
#define PCB_API __attribute__((visibility("default")))
/* dir: the machine's own folder (config file, nvr); roms: folder laid out like the 86Box ROM set. NULL or a message */
PCB_API const char *pcb_start(const char *dir, const char *config, const char *roms);
PCB_API void pcb_run_ms(int ms);
PCB_API void pcb_reset(int hard);
PCB_API void pcb_stop(void);                    /* writes everything back and closes the machine */
PCB_API void pcb_flush(void);                   /* writes the settings memory and disks back */
/* the last picture; true if it changed since the last call. px: room for 2048 x 2048 */
PCB_API int  pcb_picture(uint32_t *px, int max_w, int max_h, int *w, int *h);
PCB_API size_t pcb_audio(int16_t *out, size_t frames);   /* 48000 Hz, stereo */
PCB_API void pcb_key(int xt_scancode, int down);          /* set 1 codes, extended keys + 0x100 */
PCB_API void pcb_mouse(float dx, float dy, int wheel, int buttons);
PCB_API int  pcb_pointer(int *x, int *y);                 /* where the graphics card draws its pointer; 0: nowhere */
PCB_API void pcb_cdrom(int id, const char *path);         /* "" = empty */
PCB_API int  pcb_cd_empty(int id);
PCB_API void pcb_floppy(int id, const char *path, int write_protected);
PCB_API int  pcb_activity(void);                          /* bit 0 floppy, 1 hard disk, 2 CD, in use since the last call */
PCB_API int  pcb_powered_off(void);
PCB_API const char *pcb_message(void);                    /* the last thing the engine complained about, or "" */
#ifdef __cplusplus
}
#endif
