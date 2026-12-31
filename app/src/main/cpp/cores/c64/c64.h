// PocketPlug - Commodore 64 and Commodore 128, on VICE
// SPDX-License-Identifier: GPL-2.0-or-later
//
// VICE (GPL-2.0-or-later; the VICE team) in its libretro edition, built as x64sc (its cycle-exact C64)
// into a static library (third_party/vice_c64, from the source tree it shares with the C64 DTV), all
// names carrying a vc64_ prefix, and once more as x128 (third_party/vice_c128, v128_). These cores are the
// small libretro host for them. No ROMs are built in: the user's MAME sets c64 and c1541 (c128 and c1571)
// give BASIC, KERNAL, characters and the drive's DOS, and JiffyDOS for both.
//
// Inputs: joystick 1 (the player's) bits 0-4 up / down / left / right / fire, bit 5 second fire button;
// bits 8-13 the same for the other joystick. Option 0 says which port joystick 1 is plugged into.
// Keys: keyEvent(code) with the C64's own keyboard matrix, code = row * 8 + column (0-63,
// the C128's extra keys 64-87); 96 = RESTORE, 97 = 40/80 DISPLAY, 98 = CAPS LOCK (ASCII/DIN).
// Drives: 0 = a game to start (disk, tape, cartridge, program or an .m3u list of disks), 1 = another disk
// for the drive while the game runs, 2 = a cartridge, tape or disk without starting it.
// Options: 0 joystick port (1 / 2); 1 TV system (0 PAL, 1 NTSC); 2 JiffyDOS; 3 quick loading (warp while
// the disk or tape turns); 4 sound chip (0 = 6581, 1 = 8580); 5 drive sounds; 6 cassette key (0 stop, 1 play,
// 2 fast forward, 3 rewind, 4 record, 5 counter to 000); 7 write protection; 8 memory expansion (REU, 512 KB);
// 9 write what a game saved to the disk's file now (the app is being left). C128: 10 the picture shown and the
// 40/80 key (0 = 40 columns, 1 = 80, it follows the computer's own switch); 11 start as a C64.

#pragma once
#include "../../core_api.h"
#include <map>
#include <string>
#include <vector>

#define VICE_CORE C64Core
#define VICE_W 384    // the PAL picture with its borders; NTSC's 247 lines sit in the middle
#define VICE_H 272
#include "vice_core.inc"
#undef VICE_CORE
#undef VICE_W
#undef VICE_H

#define VICE_CORE C128Core
#define VICE_W 856    // the 80-column picture; every line twice. The 40-column one is doubled into its middle
#define VICE_H 576
#include "vice_core.inc"
#undef VICE_CORE
#undef VICE_W
#undef VICE_H
