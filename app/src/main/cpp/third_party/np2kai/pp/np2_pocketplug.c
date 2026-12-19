// PocketPlug: direct calls into NP2kai (see np2_pocketplug.h)
// SPDX-License-Identifier: MIT
#include <compiler.h>
#include <stdio.h>
#include <pccore.h>
#include <keystat.h>
#include <cpucore.h>
#include <io/iocore.h>
#include <fdd/diskdrv.h>
#include <fdd/newdisk.h>
#include <diskimage/fddfile.h>
#include "np2_pocketplug.h"

void np2pp_fdd(int drive, const char *path, int now)
{
	if (drive < 0 || drive > 1) return;
	if (!path) { diskdrv_setfdd((REG8)drive, NULL, 0); return; }
	if (now) diskdrv_readyfdd((REG8)drive, path, 0);
	else diskdrv_setfdd((REG8)drive, path, 0);
}

void np2pp_hdd(int unit, const char *path)
{
	if (unit < 0 || unit > 1) return;
	milstr_ncpy(np2cfg.sasihdd[unit], path ? path : "", MAX_PATH);
}

void np2pp_memsw(int index, int value)
{
	if (index < 0 || index > 7) return;
	np2cfg.memsw[index] = (UINT8)value;
	mem[0xa3fe2 + index * 4] = (UINT8)value;   /* pccore_cfgupdate() reads them back from here */
}

void np2pp_reset(void)
{
	pccore_cfgupdate();
	pccore_reset();
}

int np2pp_new_hdd(const char *path, int megabytes)
{
	FILE *f;
	int progress = 0, cancel = 0;
	newdisk_hdi_ex(path, (UINT)megabytes, 0, &progress, &cancel);
	f = fopen(path, "rb");
	if (!f) return 0;
	fclose(f);
	return 1;
}

void np2pp_key(int code, int down)
{
	if (code < 0 || code > 0x7f) return;
	if (down) keystat_keydown((REG8)code);
	else keystat_keyup((REG8)code);
}

int np2pp_activity(void)
{
	if (!(fdc.status & FDCSTAT_CB)) return 0;
	return 1 << (fdc.us & 1);
}

unsigned char *np2pp_ram(unsigned *size)
{
	if (size) *size = 0x100000;
	return mem;
}
