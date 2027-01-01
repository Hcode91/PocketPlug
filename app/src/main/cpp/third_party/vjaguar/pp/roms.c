/* PocketPlug: the console's own programs aren't here; the app hands over the user's.
 * SPDX-License-Identifier: GPL-3.0-or-later */
#include <stdint.h>
#include <string.h>
uint8_t jaguarBootROM[0x20000], jaguarBootROM_M[0x20000], jaguarCDBootROM[0x40000], jaguarDevCDBootROM[0x40000];
unsigned char waveTableROM[0x1000];
/* which: 0 the boot program (128 KB), 1 the sound chip's wave table (4 KB) */
__attribute__((visibility("default"))) void pp_vjaguar_rom_api(int which, const uint8_t* d, size_t n)
{
    if (!which && n == sizeof(jaguarBootROM)) { memcpy(jaguarBootROM, d, n); memcpy(jaguarBootROM_M, d, n); }
    if (which == 1 && n == sizeof(waveTableROM)) memcpy(waveTableROM, d, n);
}
uint32_t pp_pads[2];
__attribute__((visibility("default"))) void pp_vjaguar_pad_api(int player, uint32_t buttons) { pp_pads[player & 1] = buttons; }
