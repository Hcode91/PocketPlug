/* PocketPlug's door into PUAE, and the ROMs upstream has built in (the AROS replacement, the HRTmon cartridge) as nothing at all.
 * SPDX-License-Identifier: GPL-2.0-or-later */
#include <libretro.h>
#include "pp_retro.h"
PP_RETRO_API(pp_uae_api)
unsigned char arosrom[1], hrtrom[1];
unsigned int arosrom_len = 0, hrtrom_len = 0;
