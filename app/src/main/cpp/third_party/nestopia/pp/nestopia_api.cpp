// PocketPlug's door into Nestopia. SPDX-License-Identifier: GPL-3.0-or-later
__asm__(".section .rodata\n.balign 16\n.globl nst_db_xml_start\nnst_db_xml_start:\n.incbin \"" NST_XML "\"\n.globl nst_db_xml_end\nnst_db_xml_end:\n.byte 0\n.previous\n");
#include "libretro.cpp"
#include "pp_retro.h"
extern "C" {
PP_RETRO_API(pp_nestopia_api)
// what the cartridge database plugged into port 2: 0 a pad, 1 the light gun, 2 a paddle
__attribute__((visibility("default"))) int pp_nestopia_port2_api(void)
{
    if (!machine) return 0;
    for (unsigned p = 0; p < 5; p++) switch (Api::Input(emulator).GetConnectedController(p)) {
        case Api::Input::ZAPPER: return 1;
        case Api::Input::PADDLE: return 2;
        default: break;
    }
    return 0;
}
}
