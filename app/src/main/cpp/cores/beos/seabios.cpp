// PocketPlug - the PC's free BIOS (SeaBIOS, LGPL-3: see third_party/pcbox/rom/README.md), built in
// SPDX-License-Identifier: BSD-3-Clause
#include "seabios.h"
#include <cstdint>
#if defined(__LP64__)
#include <zlib.h>
#ifndef PP_SEABIOS_FILE   // the desktop build, from tools/
#define PP_SEABIOS_FILE "../app/src/main/cpp/third_party/pcbox/rom/seabios.z"
#endif
__asm__(".section .rodata\n.balign 16\n.globl pp_seabios\n.hidden pp_seabios\npp_seabios:\n.incbin \"" PP_SEABIOS_FILE "\"\n"
        ".globl pp_seabios_end\n.hidden pp_seabios_end\npp_seabios_end:\n.byte 0\n.previous\n");
extern "C" const uint8_t pp_seabios[], pp_seabios_end[];
std::vector<uint8_t> seabios()
{
    std::vector<uint8_t> out(131072 + 65536);
    uLongf n = out.size();
    if (uncompress(out.data(), &n, pp_seabios, uLong(pp_seabios_end - pp_seabios)) != Z_OK || n != out.size()) out.clear();
    return out;
}
#else
std::vector<uint8_t> seabios() { return {}; }
#endif
