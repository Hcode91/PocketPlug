/* PocketPlug's door into Hatari. SPDX-License-Identifier: GPL-2.0-or-later */
#include <libretro.h>
#include "main.h"
#include "createBlankImage.h"
#include "floppy.h"
#include "ikbd.h"
#include "statusbar.h"
#include "stMemory.h"
#include "configuration.h"
#include "pp_retro.h"
#include "pp_hatari.h"

PP_RETRO_API(pp_hatari_api)
#define PP __attribute__((visibility("default")))

/* a key by the number the ST's keyboard gives it */
PP void pp_hatari_key_api(int code, int down)
{
	if (code < 1 || code > 127 || Keyboard.KeyStates[code] == (down != 0))
		return;
	Keyboard.KeyStates[code] = down != 0;
	IKBD_PressSTKey((uint8_t)code, down != 0);
}

/* another disk for drive 0 or 1; no path: takes it out. What was written to the last one goes into its file */
PP bool pp_hatari_disk_api(int drive, const char *path)
{
	Floppy_EjectDiskFromDrive(drive);
	Floppy_SetDiskFileNameNone(drive);
	return !path || (Floppy_SetDiskFileName(drive, path, NULL) && Floppy_InsertDiskIntoDrive(drive));
}

PP bool pp_hatari_blank_api(const char *path) { return CreateBlankImage_CreateFile(path, 80, 9, 2, "MY DISK"); }

/* writes what the disks were given into their files; they stay in */
PP void pp_hatari_flush_api(void)
{
	for (int i = 0; i < 2; i++)
		Floppy_PpSave(i);
}

/* bit 0, 1: drive A, B is turning */
PP int pp_hatari_lights_api(void) { return Statusbar_PpLights(); }

PP const uint8_t *pp_hatari_ram_api(size_t *size) { *size = STRamEnd; return STRam; }
