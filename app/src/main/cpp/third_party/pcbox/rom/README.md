# The PC's BIOS: SeaBIOS

`seabios.z` is zlib data holding, one after the other:

- `bios.bin` (131072 bytes): SeaBIOS 1.16.3, unmodified, as in Debian and Ubuntu's package `seabios` 1.16.3-2
- `vgabios-matrox.bin` (65536 bytes): SeaVGABIOS 1.16.3 from the same package (`vgabios-stdvga.bin`), changed only in its header: the PCI
  numbers are the Matrox MGA-2064W's (102B:0519) so that the BIOS starts it on that card, the checksum byte is corrected to match, and it
  is filled up with FF to 64 KB

SeaBIOS is free software under the GNU LGPL version 3 (`COPYING.LESSER`, on top of the GPL version 3, `COPYING`).
Its source: https://github.com/coreboot/seabios (tag `rel-1.16.3`), https://www.seabios.org, or the source package `seabios` 1.16.3-2 of
Debian and Ubuntu. It replaces the board and graphics card makers' BIOS files, which PocketPlug neither includes nor needs here.
