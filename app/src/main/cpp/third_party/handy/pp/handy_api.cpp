/* PocketPlug's door into Handy, and the user's start program for it. SPDX-License-Identifier: GPL-3.0-or-later */
#include <libretro.h>
#include <string.h>
#include "pp_retro.h"
static unsigned char s_boot[512];
static int s_have;
extern "C" const unsigned char *pp_handy_boot(void) { return s_have ? s_boot : 0; }
extern "C" __attribute__((visibility("default"))) void pp_handy_rom_api(const unsigned char *d) { s_have = d != 0; if (d) memcpy(s_boot, d, 512); }
extern "C" {
PP_RETRO_API(pp_handy_api)
}
