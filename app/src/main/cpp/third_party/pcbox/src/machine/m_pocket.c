/* PocketPlug - the PC's main board for 86Box. SPDX-License-Identifier: GPL-2.0-or-later */
#include <stdio.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <wchar.h>
#include <86box/86box.h>
#include <86box/mem.h>
#include <86box/io.h>
#include <86box/rom.h>
#include <86box/pci.h>
#include <86box/device.h>
#include <86box/chipset.h>
#include <86box/ioapic_routes.h>
#include <86box/hdc.h>
#include <86box/hdc_ide.h>
#include <86box/keyboard.h>
#include <86box/flash.h>
#include <86box/timer.h>
#include <86box/fdd.h>
#include <86box/fdc.h>
#include <86box/fdc_ext.h>
#include <86box/nvr.h>
#include <86box/sio.h>
#include <86box/sound.h>
#include <86box/hwm.h>
#include <86box/spd.h>
#include <86box/video.h>
#include "cpu.h"
#include <86box/machine.h>

/* PocketPlug's own PC: a plain 440FX / PIIX3 board laid out like the one SeaBIOS (LGPL-3) expects from QEMU, so no maker's BIOS
   is needed. The BIOS finds the memory size, the drives and the start order in the CMOS, which is filled in here. */
static void
pocket_debug(uint16_t port, uint8_t val, void *priv)
{
    extern int pocket_log;
    if (pocket_log) fputc(val, stderr);
}

static uint8_t
pocket_debug_read(uint16_t port, void *priv)
{
    return 0xe9;
}

int
machine_at_pocket_init(const machine_t *model)
{
    int ret;

    ret = bios_load_linear("roms/pocketpc/bios.bin", 0x000e0000, 131072, 0);
    if (bios_only || !ret)
        return ret;

    machine_at_common_init(model);

    pci_init(PCI_CONFIG_TYPE_1);
    pci_register_slot(0x00, PCI_CARD_NORTHBRIDGE, 0, 0, 0, 0);
    pci_register_slot(0x01, PCI_CARD_SOUTHBRIDGE, 1, 2, 3, 4);
    pci_register_slot(0x02, PCI_CARD_NORMAL,      2, 3, 4, 1);
    pci_register_slot(0x03, PCI_CARD_NORMAL,      3, 4, 1, 2);
    pci_register_slot(0x04, PCI_CARD_NORMAL,      4, 1, 2, 3);
    pci_register_slot(0x05, PCI_CARD_NORMAL,      1, 2, 3, 4);

    device_add(&i440fx_device);
    device_add(&piix3_device);
    device_add_params(machine_get_kbc_device(machine), (void *) model->kbc_params);
    if (fdc_current[0] == FDC_INTERNAL)
        device_add(&fdc_at_device);
    io_sethandler(0x0402, 1, pocket_debug_read, NULL, NULL, pocket_debug, NULL, NULL, NULL);

    return ret;
}

