// PocketPlug - Commodore 16, Commodore Plus/4 and the Commodore PET / CBM computers, on VICE
// SPDX-License-Identifier: GPL-2.0-or-later
//
// The same small host as the C64's (see c64.h) around two more builds of VICE (GPL-2.0-or-later; the VICE team): xplus4
// (third_party/vice_plus4, names with vpl4_) and xpet (third_party/vice_pet, vpet_). No ROMs are built in.
//
// Plus4Core(model): 0 = Commodore 16, 1 = Plus/4 with its four built-in programs. MAME sets c16p or plus4p, and c1551
// (or c1541) for disks. Keys: row * 8 + column of the C16's matrix (0-63); joystick 1 on bits 0-4, joystick 2 on 8-12, option 0
// says which port joystick 1 is in. Options 1 TV system, 3 quick loading, 5 drive sounds, 6 cassette key, 7 write protection,
// 9 write the disk's file now, 12 drive (1551 or 1541).
// PetCore(model): 0 = PET 2001 with BASIC 2 and 32 KB, 1 = PET 4032, 2 = CBM 8032 (80 columns). MAME sets pet2001n, pet4016,
// pet8032, and c4040 (.d64) and c8050 (.d80, .d82) for disks. Keys: row * 8 + column (0-79) of the graphics keyboard (0, 1) or the
// business one (2). Options 3, 5, 6, 7, 9 as above, 13 the screen (0 green, 1 amber, 2 white).
// Drives: 0 = a game to start (disk, tape, program; cartridge for the C16), 1 = another disk, 2 = put in without starting it.

#pragma once
#include "../../core_api.h"
#include <map>
#include <string>
#include <vector>

#define VICE_CORE Plus4Core
#define VICE_W 384
#define VICE_H 288
#include "vice_core.inc"
#undef VICE_CORE
#undef VICE_W
#undef VICE_H

#define VICE_CORE PetCore
#define VICE_W 704    // 80 columns with the border; every line twice, and 40 columns doubled
#define VICE_H 576
#include "vice_core.inc"
#undef VICE_CORE
#undef VICE_W
#undef VICE_H
