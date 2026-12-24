// PocketPlug - the FreeTOWNS project's compatible ROMs, built in (see rom/LICENSE.md: not Fujitsu's ROMs)
// SPDX-License-Identifier: BSD-3-Clause
#include "tsugaru_api.h"
__asm__(".section .rodata\n.balign 16\n.globl pp_towns_roms\n.hidden pp_towns_roms\npp_towns_roms:\n.incbin \"" TOWNS_FREE_ROMS "\"\n"
        ".globl pp_towns_roms_end\n.hidden pp_towns_roms_end\npp_towns_roms_end:\n.byte 0\n.text\n");
extern "C" __attribute__((visibility("hidden"))) const uint8_t pp_towns_roms[];
extern "C" __attribute__((visibility("hidden"))) const uint8_t pp_towns_roms_end[];
extern "C" const uint8_t* towns_free_roms(size_t* size)
{
    *size = size_t(pp_towns_roms_end - pp_towns_roms);
    return pp_towns_roms;
}
