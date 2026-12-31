/*
 * vdc-snapshot.c - Snapshot functionality for the MOS 8563 (VDC)
 * emulation.
 *
 * Written by
 *  Ettore Perazzoli <ettore@comm2000.it>
 *  Markus Brenner <markus@brenner.de>
 *  Andreas Boose <viceteam@t-online.de>
 *
 * This file is part of VICE, the Versatile Commodore Emulator.
 * See README for copyright notice.
 *
 *  This program is free software; you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation; either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program; if not, write to the Free Software
 *  Foundation, Inc., 59 Temple Place, Suite 330, Boston, MA
 *  02111-1307  USA.
 *
 */

#include "vice.h"

#include <stdio.h>

#include "alarm.h"
#include "maincpu.h"
#include "vdc-mem.h"
#include "snapshot.h"
#include "types.h"
#include "vdc-snapshot.h"
#include "vdc.h"
#include "vdctypes.h"

/*

   This is the format of the VDC snapshot module (PocketPlug: VICE itself has none, so a loaded snapshot kept
   the 80-column picture of before).

   Name               Type   Size   Description

   UpdateReg          BYTE   1      register the CPU has selected
   Regs               BYTE   64     registers
   RAM                BYTE   65536  video memory
   FrameCounter       DWORD  1      for blinking

 */

static const char snap_module_name[] = "VDC";
#define SNAP_MAJOR 1
#define SNAP_MINOR 0

int vdc_snapshot_write_module(snapshot_t *s)
{
    snapshot_module_t *m = snapshot_module_create(s, snap_module_name, SNAP_MAJOR, SNAP_MINOR);

    if (m == NULL) {
        return -1;
    }
    if (SMW_B(m, (uint8_t)vdc.update_reg) < 0
        || SMW_BA(m, vdc.regs, sizeof(vdc.regs)) < 0
        || SMW_BA(m, vdc.ram, sizeof(vdc.ram)) < 0
        || SMW_DW(m, (uint32_t)vdc.frame_counter) < 0) {
        snapshot_module_close(m);
        return -1;
    }
    return snapshot_module_close(m);
}

int vdc_snapshot_read_module(snapshot_t *s)
{
    uint8_t major_version, minor_version, update_reg, regs[64];
    uint32_t frames;
    int i;
    snapshot_module_t *m = snapshot_module_open(s, snap_module_name, &major_version, &minor_version);

    if (m == NULL) {
        return -1;
    }
    if (!snapshot_version_is_equal(major_version, minor_version, SNAP_MAJOR, SNAP_MINOR)
        || SMR_B(m, &update_reg) < 0
        || SMR_BA(m, regs, sizeof(regs)) < 0
        || SMR_BA(m, vdc.ram, sizeof(vdc.ram)) < 0
        || SMR_DW(m, &frames) < 0) {
        snapshot_module_close(m);
        return -1;
    }

    /* the snapshot's clock is another one: draw the next line from now on */
    alarm_set(vdc.raster_draw_alarm, maincpu_clk + 64);

    /* what follows from the registers is worked out as when a program writes them */
    vdc.frame_counter = (int)frames;
    for (i = 0; i < 38; i++) {
        if (i != 16 && i != 17 && i != 30 && i != 31) {    /* the light pen; these two copy memory */
            vdc_store(0xd600, (uint8_t)i);
            vdc_store(0xd601, regs[i]);
        }
    }
    for (i = 0; i < 64; i++) {
        vdc.regs[i] = regs[i];
    }
    vdc.attribute_offset = 0;
    vdc.update_adr = (regs[18] << 8) | regs[19];
    vdc.update_reg = update_reg & 0x3f;
    vdc.force_cache_flush = 1;
    vdc.force_repaint = 1;
    return snapshot_module_close(m);
}
