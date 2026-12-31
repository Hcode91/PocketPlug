/* PocketPlug - the 32X and the LaserActive are left out of this BlastEm: nothing of theirs is called without one of them
 * plugged in, which never happens here. SPDX-License-Identifier: GPL-3.0-or-later */
void *s32x_write_hint_b(void) { return 0; }
void *s32x_write_hint(void) { return 0; }
void *s32x_fb_read_w(void) { return 0; }
void *s32x_fb_read_b(void) { return 0; }
void *s32x_adjust_cycles(void) { return 0; }
void *s32x_68k_write_b(void) { return 0; }
void *s32x_68k_read_b(void) { return 0; }
void *alloc_32x(void) { return 0; }
void *s32x_video_run(void) { return 0; }
void *s32x_video_composite(void) { return 0; }
void *s32x_set_speed(void) { return 0; }
void *s32x_run(void) { return 0; }
void *s32x_overwrite_write_w(void) { return 0; }
void *s32x_overwrite_write_b(void) { return 0; }
void *s32x_fb_write_w(void) { return 0; }
void *s32x_fb_write_b(void) { return 0; }
void *s32x_fb_debug(void) { return 0; }
void *s32x_68k_write(void) { return 0; }
void *s32x_68k_read(void) { return 0; }
void *free_32x(void) { return 0; }
void *alloc_laseractive(void) { return 0; }
