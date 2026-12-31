/* PocketPlug - the CPC's ROMs, from the user's files. SPDX-License-Identifier: GPL-2.0-or-later */
#ifndef PP_ROMS_H
#define PP_ROMS_H
#include <stdint.h>
#define MAX_ROM_MODS 2
extern uint8_t OS464_BASIC10[32768], OS664_BASIC664[32768], OS_BASIC11[32768], AMSDOS[16384];
extern int pp_ddi;    /* the CPC 464 has its disk drive connected */
#endif
