/* PocketPlug's door into blueMSX. SPDX-License-Identifier: GPL-3.0-or-later */
#include <libretro.h>
#include "pp_retro.h"
PP_RETRO_API(pp_bluemsx_api)

/* the list of cartridges, to be written where blueMSX reads it */
__asm__(".section .rodata\n.balign 16\n.globl bmx_xml_start\nbmx_xml_start:\n.incbin \"" BMX_XML "\"\n.globl bmx_xml_end\nbmx_xml_end:\n.byte 0\n.previous\n");
extern const char bmx_xml_start[], bmx_xml_end[];
__attribute__((visibility("default"))) const char* pp_bluemsx_list_api(size_t* size) { *size = (size_t)(bmx_xml_end - bmx_xml_start); return bmx_xml_start; }

/* another disk for the drive while the computer runs; NULL = none */
extern void emulatorSuspend(void); extern void emulatorResume(void); extern void unmountDiskOverlay(int);
bool add_image_index(void); bool replace_image_index(unsigned index, const struct retro_game_info* info); bool set_image_index(unsigned index);
extern unsigned disk_images;
__attribute__((visibility("default"))) bool pp_bluemsx_disk_api(const char* path)
{
    if (!path) return set_image_index(disk_images);
    struct retro_game_info g = { path, NULL, 0, NULL };
    if (!disk_images && !add_image_index()) return false;
    return replace_image_index(0, &g) && set_image_index(0);
}
