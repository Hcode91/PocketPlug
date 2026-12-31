/* PocketPlug: no recorded drive noises. SPDX-License-Identifier: GPL-2.0-or-later */
#pragma once
enum { SND_FDCMOTOR, SND_FDCREAD, SND_FDCSEEK };
enum { ST_OFF, ST_ON, ST_LOOP };
static inline void retro_snd_cmd(int sound, int what) { (void)sound; (void)what; }
