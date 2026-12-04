// PocketPlug: direct calls into AppleWin (pp/aw_pocketplug.cpp)
// SPDX-License-Identifier: GPL-2.0-or-later
#pragma once

bool aw_pp_insert(int drive, const char *path);   // drive 0 / 1 of the Disk II in slot 6
void aw_pp_eject(int drive);
int aw_pp_light();                                 // bit 0 / 1: drive 1 / 2 light on
void aw_pp_key(unsigned char ch);                  // a character into the keyboard buffer
void aw_pp_ctrl_reset();
void aw_pp_apple_key(int solid, bool down);        // Open (0) / Solid (1) Apple
const unsigned char *aw_pp_bank(int bank);         // 64 KB main (0) / aux (1) RAM, current after a frame
