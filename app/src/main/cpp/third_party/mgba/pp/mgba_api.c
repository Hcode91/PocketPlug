/* PocketPlug - the one way into this library (see ../../libretro_api/pp_retro.h)
 * SPDX-License-Identifier: MIT */
#include "../src/platform/libretro/libretro.h"
#include "pp_retro.h"
#include <mgba/core/version.h>
#include <stdint.h>

const char* const gitCommit = "0756cfb071bf1031b60777cfa02efa360a015c32";
const char* const gitCommitShort = "0756cfb";
const char* const gitBranch = "master";
const int gitRevision = 1;
const char* const binaryName = "mgba";
const char* const projectName = "mGBA";
const char* const projectVersion = "0.11-1-0756cfb";

void pp_mgba_boot(const void* data, size_t size);
const uint8_t* pp_mgba_memory(int which, size_t* size);
int pp_mgba_card(const void* data, size_t size);

/* the boot ROM for the next game, or none */
__attribute__((visibility("default"))) void pp_mgba_boot_api(const void* data, size_t size) { pp_mgba_boot(data, size); }
/* the machine's memories; where they are changes with a reset */
__attribute__((visibility("default"))) const uint8_t* pp_mgba_memory_api(int which, size_t* size) { return pp_mgba_memory(which, size); }
/* a card for the e-Reader; NULL, 1 = none any more; NULL, 0 = how many wait (-1: this cartridge isn't an e-Reader) */
__attribute__((visibility("default"))) int pp_mgba_card_api(const void* data, size_t size) { return pp_mgba_card(data, size); }
PP_RETRO_API(pp_mgba_api)
