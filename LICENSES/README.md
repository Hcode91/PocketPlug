# Licensing

PocketPlug's own code and the MAME-derived parts are under the **GNU General
Public License, version 2 or (at your option) any later version** (`../LICENSE`).
The 3B1 core includes FreeBee, which is GPL version 3 only, so the app as built
(the APK and the native library) is distributed under the **GNU General Public
License, version 3** (`GPL-3.0.txt`), as the "or any later version" terms of the
other parts allow.

Individual files keep their own SPDX tags:

| Files | Licence | Origin |
|---|---|---|
| `app/src/main/cpp/cores/vc4000/*` | GPL-2.0-or-later | MAME `src/mame/interton/vc4000*` (Peter Trauner, Manfred Schneider, Robbbert) |
| `app/src/main/cpp/cores/vt1682/*` | BSD-3-Clause | MAME `src/mame/nintendo/vt1682*` (David Haywood) - `MAME-vt1682.txt` |
| `app/src/main/cpp/common/s2650.*` | BSD-3-Clause | MAME `src/devices/cpu/s2650` (Juergen Buchmueller) |
| `app/src/main/cpp/cores/e0c6s46/*` | BSD-3-Clause | MAME `src/devices/cpu/e0c6200` (hap) - `MAME-e0c6200.txt` |
| `app/src/main/cpp/cores/vt369/*` | GPL-2.0-or-later | MAME VT SoC + PPU incl. VT02/03, VT32 (`nes_vt32_soc.cpp`, `rp2a03_vtscr.cpp`), VT "4FFx", SH6578 and the nes_clone.cpp afbm7800 mapper (BSD-3, David Haywood, Ernesto Corvi, Brad Oliver, Fabio Priuli), VT3xx sound CPU (BSD-3, David Haywood), VT369 ADPCM decoder (GPL-2.0+, NewRisingSun) and NES APU (GPL-2.0+, Matthew Conte). The second sound generator and its samples follow the register descriptions on the NESdev wiki ("VT02+ Sound") |
| `app/src/main/cpp/cores/st2302/*` | BSD-3-Clause | MAME `st2302u_bbl_spi.cpp`, `bl_handhelds_menucontrol.cpp`, `generic_spi_flash.cpp`, `st7735_lcdc.cpp`, `st2302u_bbl_rom.cpp` (David Haywood) and `st2xxx.cpp` / `st2205u.cpp` (AJR) |
| `app/src/main/cpp/common/ymfm/*` | BSD-3-Clause | ymfm (Aaron Giles) - `common/ymfm/LICENSE` |
| `app/src/main/cpp/common/mdvdp.h`, `app/src/main/cpp/cores/md/*` | BSD-3-Clause / GPL-2.0-or-later | PocketPlug (Mega Drive VDP written from the documented hardware behaviour, the Firecore extensions worked out from the AtGames games; banking after MAME's sega/megadriv_firecore.cpp, David Haywood, BSD-3) |
| `app/src/main/cpp/cores/gpl32/arm926.*` | GPL-3.0-or-later | ARM926EJ-S interpreter from DidjDroid (same author) |
| `app/src/main/cpp/cores/titan/*` | GPL-2.0-or-later | AtGames Titan system-on-chip, own work from the console's firmware; uses the ARM interpreter above |
| `app/src/main/cpp/cores/gpl32/gpl32*` | GPL-3.0-or-later | PocketPlug (the GPL32600's peripherals and PPU worked out from the Arcade Genius application; the GP327902 boot, RTC, ST7735S panel and I2C sensors worked out from the Chiikawa Camera de Ya-!! firmware) |
| `app/src/main/cpp/cores/gpl32/gpl32_spu.*` | GPL-2.0-or-later | Channel playback, envelopes and ramp-down after MAME's spg2xx_audio.cpp (Ryan Holtz, Jonathan Gevaryahu, BSD-3), as in PocketPlug's SPG2xx core |
| `app/src/main/cpp/cores/gizmondo/gizmondo.*` | GPL-3.0-or-later | PocketPlug (S3C2440 peripherals after Samsung's manual; board wiring and the GoForce 4500 framebuffer after MAME's gizmondo.cpp / gf4500.cpp, Tim Schuerewegen, BSD-3) |
| `app/src/main/cpp/cores/gizmondo/docg3.*` | BSD-3-Clause | Port of MAME's DiskOnChip G3 device (Tim Schuerewegen) |
| `app/src/main/cpp/cores/gizmondo/gizgame*`, `wce_hle.h`, `wce_coredll.inc` | GPL-3.0-or-later | PocketPlug (Windows CE call layer; COREDLL ordinals from the public Windows Mobile export list) |
| `app/src/main/cpp/cores/gizmondo/wce_gles*` | GPL-3.0-or-later | PocketSprout's software OpenGL ES 1.1 renderer, with S3TC (DXT1-5) decoding added |
| `app/src/main/cpp/cores/zodiac/*` | GPL-3.0-or-later | PocketPlug (i.MX1 registers after Linux 2.6's mach-imx; W4200 register layout after Linux's w100fb, the ATI Imageon 100 driver; the rest worked out from the Zodiac ROM) |
| `app/src/main/cpp/cores/hyperscan/*` | BSD-3-Clause | S+core CPU (score7.cpp, scorem.h) and the SPG290 device models from MAME (copyright-holders: Sandro Ronco); DAC register meanings from HyperScanEmu (BSD-3-Clause, Aloys); APB DMA register layout from emu293 (BSD-3-Clause, Myrtle Shah); CD image reading, the Bratz Life board (NAND controller, boot, pad) and the rest PocketPlug |
| `app/src/main/cpp/cores/playdia/*` | BSD-3-Clause | Ported from PlaydiaEmu (BSD-3-Clause, Aloys): stream routing, F2 navigation, AK8000 picture decoder, XA ADPCM decoder; choice button order, press latching and app glue PocketPlug |
| `app/src/main/cpp/cores/gamewave/gamewave.*` | GPL-2.0-or-later | PocketPlug's Game Wave engine; file formats (.zbc, .zbm, .zwf) after the GameWaveFans project's research |
| `app/src/main/cpp/cores/gamewave/lua/*` | MIT | Lua 5.0.2 (Tecgraf, PUC-Rio) as patched by GameWaveFans' lua_gamewave (integer numbers, ZBC header); PocketPlug guards integer division by zero |
| `app/src/main/cpp/cores/gamewave/mpeg2/*` | GPL-2.0-or-later | libmpeg2 0.5.1 (Michel Lespinasse, Aaron Holtzman), plain C build |
| `app/src/main/cpp/cores/gamewave/minimp3/*` | CC0-1.0 | minimp3 (lieff), MPEG-1 layer II audio |
| `app/src/main/cpp/common/smsvdp.h`, `app/src/main/cpp/cores/sms/*` | BSD-3-Clause / GPL-2.0-or-later | PocketPlug (SMS / Game Gear VDP written from the documented hardware behaviour; the AtGames chip's registers worked out from its menu code) |
| `app/src/main/cpp/cores/astrocde/*` | GPL-2.0-or-later | Port of MAME's bally/astrohome.cpp and astrocde_v.cpp (Nicola Salmoria, Mike Coates, Frank Palazzolo, Aaron Giles) and sound/astrocde.cpp (Aaron Giles, Frank Palazzolo), BSD-3 |
| `app/src/main/cpp/cores/apf/*` | BSD-3-Clause | MAME `src/mame/apf/apf.cpp` (Robbbert) and `src/devices/bus/apf` (Fabio Priuli) |
| `app/src/main/cpp/cores/ctvboy/*` | BSD-3-Clause | MAME `src/mame/misc/ctvboy.cpp` (hap); the MC6801U4 timers in `common/m6801` follow MAME's `cpu/m6800/m6801.cpp` |
| `app/src/main/cpp/common/siren7.h` | LGPL-2.1-or-later | Siren 7 / G.722.1 speech decoder after FFmpeg's `libavcodec/siren.c` (Youness Alaoui, Paul B Mahol, Lynne); used here under the GPL as the LGPL allows |
| `app/src/main/cpp/cores/hh/hh_kmart.*`, `app/src/main/cpp/common/mm76.h`, `app/src/main/cpp/common/pic1655.h` | BSD-3-Clause | after MAME's hh_pps41, hh_pic16, mm76 and pic16c5x (hap, Tony La Porta and others) |
| `app/src/main/cpp/cores/cassvisn/pd777/*` | MIT | uPD777 emulator by W88DodPECuThLOl (https://github.com/W88DodPECuThLOl/PD777) - `cores/cassvisn/pd777/LICENSE`; built without its disassembler and its game data |
| `app/src/main/cpp/cores/cassvisn/cassvisn.*` | BSD-3-Clause | PocketPlug; the way the sound dies away and the control wiring follow PD777 |
| `app/src/main/cpp/common/mc6847*` | BSD-3-Clause | MAME `src/devices/video/mc6847.cpp` 0.264 (Nathan Woods), fonts included |
| `app/src/main/cpp/common/pia6821.h` | BSD-3-Clause | MAME `src/devices/machine/6821pia.cpp` (Aaron Giles, Nathan Woods) |
| `app/src/main/cpp/common/hd6301*` | BSD-3-Clause | MAME 6800/6801 instruction set (Aaron Giles), peripherals after MAME's hd6301x |
| `app/src/main/cpp/common/hd44780.*` | BSD-3-Clause | Port of MAME's HD44780 (Sandro Ronco) |
| `app/src/main/cpp/common/tms5110/*` | BSD-3-Clause | Port of MAME's sound/tms5110.cpp (Frank Palazzolo, Jarek Burczynski, Aaron Giles, Jonathan Gevaryahu, Couriersud) and machine/tms6100.cpp (hap) |
| `app/src/main/cpp/cores/bbcbc/*` | GPL-2.0-or-later | Port of MAME's unicard/bbcbc.cpp (Incog, Robbbert), BSD-3 |
| `app/src/main/cpp/cores/beena/*` | BSD-3-Clause | Port of MAME's sega/sega_beena.cpp and sound/ap2010pcm.cpp (R. Belmont, QUFB), BSD-3; runs on the GPL-3 ARM926 interpreter |
| `app/src/main/cpp/cores/gpl162xx/*` | BSD-3-Clause | Port of MAME's generalplus_gpl162xx_soc*.cpp, generalplus_gpl162xx_b_soc.cpp, gpl_renderer.cpp, generalplus_gpl_dma.cpp, generalplus_gpl_timebase.cpp, generalplus_gpl16250*.cpp, generalplus_gpl951xx_soc.cpp, generalplus_gpl_chx.cpp, generalplus_gpl951xx_rtc.cpp, generic_spi_flash.cpp, unknown_bftetris_lcdc.cpp, generalplus_gpl951xx.cpp, generalplus_gpl16250_spi.cpp and generalplus_gpl162xx_lcdtype.cpp (David Haywood, Ryan Holtz), BSD-3; uses the GPL-2+ u'nSP core |
| `app/src/main/cpp/cores/bigboard/*` | BSD-3-Clause | Port of MAME's xerox/xerox820.cpp (Curt Coder and contributors) and xerox/bigbord2.cpp (Robbbert and contributors); the PIO / CTC / SIO models follow MAME's z80pio / z80ctc / z80sio (Curt Coder), BSD-3; uses the MIT Z80 core and the NGEN WD floppy controller |
| `app/src/main/cpp/cores/coleco/*` | BSD-3-Clause | Port of MAME's coleco/coleco.cpp, bus/coleco cartridges and bus/coleco/expansion/sgm.cpp (Mike Balfour, Ben Bruscella, Sean Young, Dirk Best, Curt Coder and contributors) |
| `app/src/main/cpp/third_party/dtcyber/src/*` | GPL-3.0 | DtCyber (github.com/kej715/DtCyber, 8966917): Tom Hunter, Kevin Jordan, Paul Koning, Gerard van der Grinten, Mark Riordan, Daiyu Hurst, Steven Zoppi and contributors. PocketPlug's changes are marked "PocketPlug:" (dd8xx.c, main.c, mdi.c, trace.c); the desktop windows aren't included |
| `app/src/main/cpp/third_party/dtcyber/host/*` | GPL-3.0-only | PocketPlug's own |
| `app/src/main/cpp/cores/plato/*` | GPL-3.0-only | After DtCyber's web terminal (webterm/www/js/pterm.js, (c) 2019 Kevin Jordan); the character sets are drawn from its PlatoAscii and PlatoMicro fonts |
| `app/src/main/cpp/cores/bit90/*` | BSD-3-Clause | Port of the bit90 parts of MAME's coleco/coleco.cpp (Mike Balfour, Ben Bruscella, Sean Young, Dirk Best, Curt Coder and contributors) |
| `app/src/main/cpp/cores/bk/*` | BSD-3-Clause | Port of MAME's cpu/t11 (T-11 / K1801VM1 core; t11ops.hxx and t11table.hxx unchanged, Aaron Giles), ussr/bk.cpp, bk_m.cpp, 1801vp014.cpp and vm1timer.cpp (Miodrag Milanovic, Sergey Svishchev) |
| `app/src/main/cpp/cores/bitgraph/*` | BSD-3-Clause | Port of MAME's skeleton/bitgraph.cpp (Sergey Svishchev); ER2055 behaviour from MAME's er2055.cpp (Aaron Giles); uses the shared Musashi 68000 |
| `app/src/main/cpp/cores/blit/*` | BSD-3-Clause | Port of MAME's att/blit.cpp (Sergey Svishchev), I/O map from 9front's games/blit notes; uses the shared Musashi 68000 |
| `app/src/main/cpp/cores/hitachi/bmjr.*` | BSD-3-Clause | Port of MAME's hitachi/bmjr.cpp (Angelo Salese, Robbbert); uses the shared 6800-family core |
| `app/src/main/cpp/cores/hitachi/bml3.*` | GPL-2.0-or-later | Port of MAME's hitachi/bml3.cpp and bus/bml3/kanji.cpp (Angelo Salese, Jonathan Edwards, Christopher Edwards, Robbbert; GPL-2.0+) |
| `app/src/main/cpp/common/m6809.*` | GPL-2.0-or-later | Own 6809 interpreter (PocketPlug) |
| `app/src/main/cpp/common/i2cmem24.h` | BSD-3-Clause | Port of MAME's machine/i2cmem.cpp (smf), the 24C02 and 24C08 |
| `app/src/main/cpp/common/f8.*` | BSD-3-Clause | Port of MAME's cpu/f8/f8.cpp (Juergen Buchmueller, Frank Palazzolo, hap and others) |
| `app/src/main/cpp/cores/chess/boris.*` | BSD-3-Clause | Port of MAME's appliedconcepts/boris.cpp and borisdpl.cpp (hap, Sandro Ronco) with machine/f3853.cpp |
| `app/src/main/cpp/common/mm78la.*` | BSD-3-Clause | Port of MAME's cpu/pps41 (hap): PPS-4/1 base, MM76, MM78 and MM78LA folded into one class |
| `app/src/main/cpp/cores/hh/brainbaf.*` | BSD-3-Clause | Port of MAME's handheld/hh_pps41.cpp Brain Baffler driver (hap) |
| `app/src/main/cpp/cores/chess/fidcard.*` | BSD-3-Clause | Port of MAME's fidelity/card.cpp Bridge Challenger drivers (Kevin Horton, Jonathan Gevaryahu, Sandro Ronco, hap); card barcodes from the same file |
| `app/src/main/cpp/cores/chess/bridgeb.*` | BSD-3-Clause | Port of MAME's fidelity/bridgeb.cpp (hap); minimal Z80 PIO behaviour from MAME's z80pio.cpp |
| `app/src/main/cpp/cores/kits/bob85.*` | BSD-3-Clause | Port of MAME's trainer/bob85.cpp (Miodrag Milanovic); 8085 RIM / SIM added to the shared 8080 core |
| `app/src/main/cpp/cores/chess/beluga.*` | GPL-2.0-or-later | Port of MAME's novag/primo.cpp (hap), BSD-3 |
| `app/src/main/cpp/common/chessboard.h` | BSD-3-Clause | Logic of MAME's sensorboard (hap) |
| `app/src/main/cpp/common/w65c02.*` | GPL-2.0-or-later | Own W65C02S core |
| lamp positions in `BallGameSkins.kt` | CC0-1.0 | From MAME's layouts for the Entex, Tiger and Epoch ball games (hap); the drawings are PocketPlug's |
| `app/src/main/cpp/cores/hh/*` | GPL-2.0-or-later | Ports of MAME's handheld/hh_hmcs40.cpp, hh_ucom4.cpp, hh_tms1k.cpp, hh_sm510.cpp, hh_rw5000.cpp, hh_cop400.cpp, hh_melps4.cpp (hap) and hh_ht11xx.cpp (David Haywood), BSD-3 |
| `app/src/main/cpp/common/hmcs40.*`, `ucom4.*`, `tms1k.*`, `sm5a.*`, `b6000.*`, `pwmdisplay.h`, `svgscreen.*` | BSD-3-Clause | Ports of MAME's cpu/hmcs40, cpu/ucom4, cpu/tms1000 (with the TMS1980), cpu/sm510 (SM5A), cpu/rw5000 (B6000) (Wilbert Pol, hap), video/pwm and screen_svg (hap, Olivier Galibert) |
| `app/src/main/cpp/common/avr8.*` | BSD-3-Clause | PocketPlug (written for this project from Atmel's instruction set manual and ATmega88 datasheet) |
| `app/src/main/cpp/common/i8255.h` | BSD-3-Clause | Mode 0 of MAME's machine/i8255.cpp (Curt Coder, AJR) |
| `app/src/main/cpp/common/s14001a.h` | BSD-3-Clause | Port of MAME's sound/s14001a.cpp (Jonathan Gevaryahu, Ed Bernard) |
| `app/src/main/cpp/common/nanosvg/*` | Zlib | NanoSVG (Mikko Mononen), MAME's copy with shape titles - `nanosvg/LICENSE.txt` |
| `app/src/main/cpp/cores/chess/*` | GPL-2.0-or-later | Ports of MAME's academy.cpp, amsterdam.cpp, mdisplay1, chess/ave_arb.cpp (hap), fidelity/vcc.cpp (Kevin Horton, Jonathan Gevaryahu, Sandro Ronco, hap), elektor/avrmax.cpp (hap), fidelity/bkc.cpp (Kevin Horton, Jonathan Gevaryahu, Sandro Ronco, hap), modular.cpp (Dirk Verwiebe, Cowering, Sandro Ronco, hap) / mboard / mdisplay2 (Sandro Ronco, hap) and novag/accord.cpp (hap), BSD-3 |
| `app/src/main/cpp/common/z80/*` | MIT | superzazu/z80 (Nicolas Allemand), compiled as C++ - `common/z80/LICENSE`; PocketPlug adds the upper address byte of IN / OUT (`port_hi`) |
| `app/src/main/cpp/common/m6801*` | BSD-3-Clause | MAME 6800/6801 instruction set (Aaron Giles) and m6801 peripherals incl. the serial interface |
| `app/src/main/cpp/common/tms9928a.h` | BSD-3-Clause | PocketPlug (the TM 990 core's 9918 plus graphics II and the mixed modes, after MAME's tms9928a.cpp) |
| `app/src/main/cpp/common/sn76489.h` | BSD-3-Clause | Port of MAME's sn76496.cpp (Nicola Salmoria et al.) |
| `app/src/main/cpp/cores/adam/*` | GPL-2.0-or-later | Port of MAME's coleco/adam.cpp and bus/adamnet (Curt Coder), BSD-3 |
| `app/src/main/cpp/common/mcs48.*` | BSD-3-Clause | Port of MAME's MCS-48 core (Dan Boris, Mirko Buffoni, Aaron Giles, Chris Kirmse); UPI-41 data-bus opcodes and 8243 expander ops added following MAME's mcs48.cpp and i8243.cpp |
| `app/src/main/cpp/common/cop410.*` | BSD-3-Clause | Port of MAME's COP400 core, COP410 subset (Curt Coder) |
| `app/src/main/cpp/common/cop420.*` | BSD-3-Clause | Port of MAME's COP400 core for the COP410L/COP411L, COP420 and COP444L: its opcode bodies (cop400op.hxx) and COP420 tables (Curt Coder) |
| `app/src/main/cpp/common/m58846.*` | BSD-3-Clause | Port of MAME's MELPS 4 core (melps4.cpp, melps4op.cpp, m58846.cpp; hap) for the M58846 |
| `app/src/main/cpp/common/ht1130.*` | BSD-3-Clause | Port of MAME's cpu/ht1130 (David Haywood) |
| `app/src/main/cpp/common/achievements.*`, `app/src/main/assets/achievements/*` | GPL-2.0-or-later | PocketPlug's own achievement rules and checker |
| `app/src/main/cpp/common/ay8910.h` | GPL-2.0-or-later | PocketPlug's own AY-3-8910; the volume curve is the commonly published measured one |
| `tools/unspdasm/*` | GPL-2.0-or-later | MAME's u'nSP disassembler (Segher Boessenkool, David Haywood) with a small command-line front end, for looking at GeneralPlus code |
| `app/src/main/cpp/cores/chess/bup.*` | GPL-2.0-or-later | Port of MAME's hegenerglaser/mm2.cpp B&P configuration with mboard.cpp and mdisplay1.cpp (Dirk Verwiebe, Cowering, hap, BSD-3) |
| `app/src/main/cpp/cores/electron/*` | GPL-2.0-or-later | PocketPlug's Acorn Electron and BT Merlin M2105 core, written after MAME's acorn/electron.cpp, electron_ula.cpp (Wilbert Pol, Nigel Barnes) and bus/electron/m2105.cpp (Nigel Barnes), BSD-3; the 2681 counter after MAME's mc68681.cpp |
| `app/src/main/cpp/third_party/cap32/*` | GPL-2.0-or-later (libretro parts MIT) | Caprice32 (Ulrich Doewich and others), with PocketPlug's own front end (`pp/`) in place of libretro-cap32's, without the CPC's ROMs; see UPSTREAM.txt |
| `app/src/main/cpp/cores/cpc/*` | GPL-3.0-or-later | PocketPlug's wrapper around it |
| `app/src/main/cpp/third_party/uae/*` | GPL-2.0-or-later (7-Zip parts public domain, zlib, libchdr and zstd BSD, libretro parts MIT) | PUAE, the libretro edition of UAE / WinUAE (Bernd Schmidt, Toni Wilen and others), without the AROS and HRTmon ROMs, the WHDLoad package and recorded sounds; see UPSTREAM.txt |
| `app/src/main/cpp/third_party/kegs/*` | GPL-3.0 | KEGS 1.38 (Kent Dickey), with PocketPlug's own front end and save states (`pp/`), without the Apple IIGS's letters and the Disk II code; `COPYING.txt`, see UPSTREAM.txt |
| `app/src/main/cpp/cores/amiga/*` | GPL-3.0-or-later | PocketPlug's wrapper around it |
| `app/src/main/cpp/cores/apple2gs/*` | GPL-3.0-or-later | PocketPlug's wrapper around it |
| `app/src/main/cpp/cores/arcadia/*` | GPL-2.0-or-later | PocketPlug's Arcadia 2001 core, written after MAME's arcadia/arcadia.cpp, arcadia_v.cpp and arcadia_a.cpp (Peter Trauner, David Viens; GPL-2.0+) and bus/arcadia (Fabio Priuli, BSD-3) |
| `app/src/main/cpp/third_party/stella/*` | GPL-2.0-or-later (libretro parts MIT) | Stella (Bradford W. Mott, Stephen Anthony and the Stella team), the libretro edition of 2014, with PocketPlug's own front end (`pp/`); see UPSTREAM.txt |
| `app/src/main/cpp/third_party/prosystem/*` | GPL-2.0-or-later (Pokey.c LGPL-2.1-or-later, `bupboop/` zlib licence) | ProSystem (Greg Stanton and others), with PocketPlug's own front end (`pp/`); see UPSTREAM.txt |
| `app/src/main/cpp/third_party/hatari/*` | GPL-2.0-or-later (`floppies/ipf_dsk.c` BSD-3-Clause, from MAME; libretro parts MIT) | Hatari (the Hatari development team) with WinUAE's 68000, with PocketPlug's own front end (`pp/`), without any TOS; see UPSTREAM.txt |
| `app/src/main/cpp/cores/a2600/*`, `cores/a7800/*`, `cores/atarist/*` | GPL-3.0-or-later | PocketPlug's wrappers around them |
| `app/src/main/cpp/cores/lynx48/*`, `cores/atom/*`, `cores/pv1000/*`, `cores/rx78/*` | BSD-3-Clause | PocketPlug's Camputers Lynx, Acorn Atom, Casio PV-1000 and Bandai RX-78 cores, written after MAME's camputers/camplynx.cpp, acorn/atom.cpp, casio/pv1000.cpp and bandai/rx78.cpp |
| `app/src/main/java/com/hcode91/pocketplug/CartTitles.kt` | CC0-1.0 | Titles of cartridges from MAME's software lists |
| `app/src/main/cpp/cores/cdi/*` | BSD-3-Clause | PocketPlug's Philips CD-i core: the MCD212 and CDIC taken from MAME's philips/mcd212.cpp and cdicdic.cpp (Ryan Holtz, Vincent Halver), the rest written after its philips/cdi.cpp, cdislavehle.cpp and machine/scc68070.cpp (Ryan Holtz); the processor's instruction times from MAME's cpu/m68000 (Karl Stenerud). Runs on the Musashi of `cores/unixpc/freebee`, which has the SCC68070's errors and times added for it |
| `app/src/main/cpp/cores/channelf/*` | GPL-2.0-or-later | PocketPlug's Channel F core, written after MAME's fairchild/channelf.cpp, channelf_v.cpp, channelf_a.cpp (Juergen Buchmueller, Frank Palazzolo, Sean Riddle; GPL-2.0+) and bus/chanf/rom.cpp (Fabio Priuli, BSD-3) |
| `app/src/main/cpp/cores/alice/*`, `app/src/main/cpp/common/ef9345.h` | GPL-2.0-or-later | PocketPlug's Alice 32 / 90 core, written after MAME's trs/mc10.cpp (BSD-3) and video/ef9345.cpp (GPL-2.0+) |
| `app/src/main/cpp/cores/apple1/*` | BSD-3-Clause | PocketPlug's Apple I core, written after MAME's apple/apple1.cpp and bus/a1bus/a1cassette.cpp (R. Belmont) |
| `app/src/main/cpp/cores/abc80/*`, `app/src/main/cpp/common/sn76477.h` | BSD-3-Clause; font.inc GPL-2.0-or-later | PocketPlug's ABC 80 core, written after MAME's luxor/abc80.cpp, abc80_v.cpp, bus/abcbus/fd2.cpp (Curt Coder) and sound/sn76477.cpp (Zsolt Vasvari, Derrick Renaud) |
| `app/src/main/cpp/cores/pcw/*`, `app/src/main/cpp/common/upd765.h` | GPL-2.0-or-later | PocketPlug's Amstrad PCW core and disk controller, the core written after MAME's amstrad/pcw.cpp and pcw_v.cpp (Kevin Thacker, GPL-2.0+) and Jacob Nevins' description of the machine |
| `app/src/main/cpp/common/tapewave.h` | GPL-2.0-or-later | PocketPlug's tape recordings (WAV in and out) |
| `app/src/main/cpp/cores/busicom/busicom.*` | GPL-2.0-or-later | PocketPlug's Busicom 141-PF core, written after MAME's skeleton/busicom.cpp (Miodrag Milanovic, BSD-3) |
| `app/src/main/cpp/cores/busicom/busicom_font.inc` | BSD-3-Clause | The printer drum font from MAME's skeleton/busicom_v.cpp (as provided by MIT Media Lab) |
| `app/src/main/cpp/third_party/applewin/source/*`, `resource/*.h` | GPL-2.0-or-later | AppleWin (Tom Charlesworth, Michael Pohoreski, Nick Westgate and contributors; github.com/AppleWin/AppleWin), the Linux / libretro version by Andrea Odetti (github.com/audetto/AppleWin) - `applewin/LICENSE`. Built without its Qt / SDL / ncurses frontends, networking or compiled-in ROMs; changes listed in `applewin/UPSTREAM.txt` |
| `app/src/main/cpp/third_party/applewin/source/frontends/libretro/libretro-common/*` | MIT | libretro-common headers (The RetroArch team) |
| `app/src/main/cpp/third_party/applewin/libyaml/*` | MIT | LibYAML (Kirill Simonov, Ingy döt Net) - `libyaml/License` |
| `app/src/main/cpp/third_party/np2kai/*` | MIT | NP2kai (the Neko Project II authors: yui, Studio ZAN and others; np21/w by SimK; NP2kai by AZO and contributors; github.com/AZO234/NP2kai) - `np2kai/LICENSE`. Parts under their own licences, listed in `np2kai/LICENSES/`: fmgen (cisc, its own free licence), MAME sound cores (BSD-3 / GPL-2+), SoftFloat 3 (BSD-3), the DOSBox FPU (GPL-2+). Only the libretro frontend is built; it is changed to restart in the same process (`np2pp_rearm` in `sdl/libretro/libretro.c`) |
| `app/src/main/cpp/third_party/tsugaru/src/*` | BSD-3-Clause | Tsugaru, the FM TOWNS emulator by Soji Yamakawa (CaptainYS, ysflight.com; github.com/captainys/TOWNSEMU) - `tsugaru/LICENSE`. Only the parts PocketPlug needs; `discimg.cpp` changed to read disc data through `pp/disc_stream.h` |
| `app/src/main/cpp/third_party/tsugaru/rom/*` | several free licences, listed in `tsugaru/rom/LICENSE.md` | The FreeTOWNS OS project's compatible ROMs (github.com/captainys/FreeTOWNSOS), unmodified: FMT_SYS by Kasanova with changes by Soji Yamakawa (free to change and redistribute; must say it differs from the real ROM), FMT_DOS by Soji Yamakawa (BSD-3) with SHSUCDX by Jason Hood (zlib licence), FMT_FNT made with pinterior's tool from a public-domain font. **They are not the ROMs of a real FM TOWNS**, so not every program runs on them; please don't ask Fujitsu about them |
| `app/src/main/cpp/third_party/tsugaru/pp/*`, `app/src/main/cpp/cores/fmtowns/*` | BSD-3-Clause | PocketPlug's C interface to Tsugaru and the Fujitsu FM TOWNS core |
| `app/src/main/cpp/third_party/pcbox/src/*` | GPL-2.0-or-later | 86Box, the PC emulator (Miran Grca, Sarah Walker, the 86Box contributors and the PCem project it comes from; 86box.net; github.com/86Box/86Box) - `pcbox/COPYING`, `pcbox/AUTHORS`. Only the parts one machine needs: the tables of machines and cards are shortened, `machine/m_pocket.c` (its board) and `machine/m_others.c` are PocketPlug's, and changes are marked "PocketPlug" |
| `app/src/main/cpp/third_party/pcbox/src/cpu/softfloat3e/*` | BSD-3-Clause; the SoftFloat 2b licence for the x87 functions | SoftFloat 3e (John R. Hauser) - `softfloat3e/COPYING.txt`; x87 functions based on SoftFloat 2b, written for Bochs by Stanislav Shwartsman (terms in the files) |
| `app/src/main/cpp/third_party/pcbox/src/cdrom/libchdr/*` | BSD-3-Clause; public domain, MIT and BSD parts | libchdr (Romain Tisserand and MAME's authors) with the LZMA SDK, miniz, zstd's decoder and dr_flac - `libchdr/LICENSE.txt` and the files' own headers |
| `app/src/main/cpp/third_party/pcbox/src/disk/minivhd/*`, `src/floppy/lzf/*` | MIT; BSD-2-Clause | MiniVHD (Sherman Perry, Fred N. van Kempen); LibLZF (Marc Lehmann) - their `LICENSE` files |
| `app/src/main/cpp/third_party/pcbox/rom/*` | LGPL-3.0-only | SeaBIOS and SeaVGABIOS 1.16.3 (Kevin O'Connor and contributors; github.com/coreboot/seabios, tag `rel-1.16.3`), as packaged by Debian and Ubuntu; the VGA BIOS's header names another card - `rom/README.md`, `rom/COPYING.LESSER` |
| `app/src/main/cpp/third_party/pcbox/plat/*`, `app/src/main/cpp/third_party/pcbox/stub/*`, `app/src/main/cpp/cores/beos/beos.*` | GPL-2.0-or-later | PocketPlug's C interface to 86Box and the BeOS PC core |
| `app/src/main/cpp/cores/beos/beos_disk.*`, `app/src/main/cpp/cores/beos/seabios.*` | BSD-3-Clause | PocketPlug's own: BeOS discs made into hard disks, files into CDs |
| `app/src/main/cpp/third_party/melonds/src/*` | GPL-3.0-or-later | melonDS, the Nintendo DS / DSi emulator by Arisotura and the melonDS team (melonds.kuribo64.net; github.com/melonDS-emu/melonDS, commit 068ef39) - `melonds/LICENSE`. Only the emulated machines; changes are marked "PocketPlug" (`ARMJIT_Memory.cpp`, `ARMJIT_Global.cpp`, `GPU.h`, `fatfs/ffsystem.c`). The built-in DS BIOS replacement is by Gilead Kutnick, BSD-2-Clause - `melonds/FreeBIOS-LICENSE.txt` |
| `app/src/main/cpp/third_party/melonds/src/teakra/*` | MIT | Teakra, the DSP emulator (Weiyi Wang and contributors) - `teakra/LICENSE` |
| `app/src/main/cpp/third_party/melonds/src/dolphin/*` | GPL-2.0-or-later | Code emitters from the Dolphin emulator project |
| `app/src/main/cpp/third_party/melonds/src/fatfs/*` | BSD-1-Clause-like | FatFs (ChaN) - `fatfs/LICENSE.txt` |
| `app/src/main/cpp/third_party/melonds/src/{sha1,tiny-AES-c}/*` | public domain | SHA-1 (Steve Reid), tiny-AES-c (kokke) |
| `app/src/main/cpp/third_party/melonds/src/{xxhash,blip-buf}/*` | BSD-2-Clause, LGPL-2.1-or-later | xxHash (Yann Collet), blip_buf (Shay Green) |
| `app/src/main/cpp/third_party/melonds/pp/*`, `app/src/main/cpp/cores/nds/*` | GPL-3.0-or-later | PocketPlug's system layer for melonDS and the Nintendo DS / DSi core |
| `app/src/main/cpp/third_party/vice_dtv/*` | GPL-2.0-or-later | VICE (the VICE team) in its libretro edition (github.com/libretro/vice-libretro; libretro team and contributors), the files used by its x64dtv, x64sc and x128 builds - `vice_dtv/COPYING`. The Commodore ROM images that upstream builds in are left out. Includes zlib (zlib licence), 7-Zip's LZMA decoder (public domain) and libretro-common (MIT) |
| `app/src/main/cpp/third_party/vice_dtv/pp/*`, `app/src/main/cpp/cores/c64dtv/*` | GPL-2.0-or-later | PocketPlug's glue for VICE: the symbol renaming and the Commodore 64 DTV core |
| `app/src/main/cpp/third_party/vice_c64/*`, `app/src/main/cpp/third_party/vice_c128/*`, `app/src/main/cpp/cores/c64/*` | GPL-2.0-or-later | PocketPlug's glue for VICE: the build files, the symbol renaming and the Commodore 64 and 128 cores. The x64sc build adds reSID (Dag Lem) and libresidfp (Antti Lankila, Leandro Nini), GPL-2.0-or-later. No ROMs are built into it |
| `app/src/main/cpp/third_party/np2kai/sdl/libretro/libretro-common/*` | MIT | libretro-common (The RetroArch team) |
| `app/src/main/cpp/third_party/np2kai/pp/*`, `app/src/main/cpp/cores/pc98/*` | MIT | PocketPlug's glue for NP2kai: disk, key and memory calls, the symbol renaming, and the NEC PC-9801 / PC-9821 core (the PC-9801 BIOS and font assembled from MAME's chip layout) |
| `app/src/main/cpp/third_party/applewin/minizip/*` | Zlib | MiniZip (Gilles Vollant, Mathias Svensson) |
| `app/src/main/cpp/third_party/applewin/spng/*` | BSD-2-Clause | libspng (Randy) |
| `app/src/main/cpp/third_party/applewin/pp/*`, `app/src/main/cpp/cores/apple2/*` | GPL-2.0-or-later | PocketPlug's libretro host for AppleWin and its build glue |
| `app/src/main/cpp/third_party/rcheevos/*` | MIT | rcheevos (RetroAchievements.org; github.com/RetroAchievements/rcheevos) - `rcheevos/LICENSE`. Without RAIntegration, rc_validate and the disc / zip / encrypted hashers |
| `app/src/main/cpp/common/retroach.*`, `RetroAch.kt` | GPL-2.0-or-later | PocketPlug's RetroAchievements glue (softcore only; the app sends rcheevos' HTTP requests) |
| `app/src/main/cpp/cores/msx/*` | GPL-2.0-or-later | PocketPlug's MSX1 core, written after MAME's msx/msx.cpp, msx1_bruc100.cpp and bus/msx/slot/bruc100.cpp (Wilbert Pol, BSD-3) for the slot layout, firmware banking and RAM mapper |
| `app/src/main/cpp/cores/advision/*` | GPL-2.0-or-later | Port of MAME's entex/advision.cpp (Dan Boris, hap), BSD-3 |
| `app/src/main/cpp/cores/kits/*` | GPL-2.0-or-later | Ports of MAME's acorn/acrnsys1.cpp (Dirk Best, Robbbert) and machine/ins8154.cpp, BSD-3; rockwell/aim65.cpp and aim65_m.cpp (Peter Trauner, Dan Boris, Dirk Best, Robbbert), GPL-2.0+, with MAME's 6532 RIOT, 6821 PIA and DL1416 behaviour |
| `app/src/main/cpp/cores/eu3a05/*` | GPL-2.0-or-later | Port of MAME's tvgames/elan_eu3a05.cpp and the machine/elan_eu3a05* devices (David Haywood, R. Belmont), BSD-3, with MAME's OKI ADPCM tables (okiadpcm.cpp, Andrew Gardner, Aaron Giles) |
| `app/src/main/cpp/common/i8080.*` | BSD-3-Clause | PocketPlug (written for this project; passes TST8080, 8080PRE, CPUTEST and 8080EXM) |
| `app/src/main/cpp/third_party/gearsystem/*` | GPL-3.0-or-later | [Gearsystem](https://github.com/drhelius/Gearsystem) 5df4bb3 by Ignacio Sanchez. Left out: `emu2413` (non-commercial licence; `YM2413.cpp` here uses `ymfm/` instead) and miniz. `ymfm/` is the OPLL part of [ymfm](https://github.com/aaronsgiles/ymfm) b174cf4 by Aaron Giles (BSD-3-Clause). Inside it, Blargg's `Blip_Buffer` and `Sms_Apu` are LGPL-2.1-or-later and `Stereo_Buffer` GPL-2.0-or-later |
| `app/src/main/cpp/cores/gamegear/*` | GPL-3.0-or-later | PocketPlug's wrapper around it |
| `app/src/main/cpp/third_party/ardens/*` | MIT | [Ardens](https://github.com/tiberiusbrown/Ardens) 4a664fe by Peter Brown, with [bitsery](https://github.com/fraillt/bitsery), [miniz](https://github.com/richgel999/miniz), [yyjson](https://github.com/ibireme/yyjson) and [LZAV](https://github.com/avaneev/lzav) (all MIT). Left out: the built-in bootloaders and flash cart image, and the debugger. PocketPlug's changes are marked in the source |
| `app/src/main/cpp/cores/arduboy/*` | GPL-3.0-or-later | PocketPlug's wrapper around it |
| `app/src/main/cpp/third_party/blastem/*` | GPL-3.0-or-later | [BlastEm](https://github.com/libretro/blastem) efdf9c9 by Michael Pavone, with libchdr (BSD-3-Clause), dr_flac (public domain / MIT-0) and LZMA SDK (public domain). Left out: the 32X, LaserActive and Coleco parts and the x86 recompiler. `pp/` is PocketPlug's |
| `app/src/main/cpp/third_party/nestopia/*` | GPL-2.0-or-later | [Nestopia UE](https://github.com/libretro/nestopia) f7f5868 by Martin Freij, R. Danbrook and others; `nes_ntsc` by Shay Green (LGPL-2.1-or-later). Its test cartridges were left out. `pp/` is PocketPlug's |
| `app/src/main/cpp/third_party/bluemsx/*` | GPL-2.0-or-later as a whole | [blueMSX](https://github.com/libretro/blueMSX-libretro) 75de53a by Daniel Vik and others; `license.txt` there lists the parts (openMSX and fMSX-SDL GPL, zlib, and Alex Wulms' V9938 command engine, free for any MSX emulator). Taken out: every BIOS, the disks' start-up programs, and the speech samples and voice ROM of three games. `pp/` is PocketPlug's |
| `app/src/main/cpp/third_party/libretro_api/*` | GPL-3.0-or-later | PocketPlug: the few libretro calls these three are hosted through |
| `app/src/main/cpp/cores/genesis/*`, `cores/nes/*`, `cores/msxpc/*`, `common/retrohost.*` | GPL-3.0-or-later | PocketPlug's wrappers around them |
| `app/src/main/cpp/third_party/cloudpilot/*` | GPL-3.0-or-later | [CloudpilotEmu](https://github.com/cloudpilot-emu/cloudpilot-emu) cfb4206 by Christian Speckner, from the Palm OS Emulator (Palm, Inc., GPL-2.0-or-later) and UAE's 68000 (GPL-2.0-or-later); inside it, nanopb (zlib licence). Left out: the Palm OS 5 half, the web app, skins and ZIP export; `EmSession` lost its session-image calls. `pp/` is PocketPlug's |
| `app/src/main/cpp/cores/palm/*` | GPL-3.0-or-later | PocketPlug's wrapper around it |
| `app/src/main/cpp/cores/cpm/*` | GPL-2.0-or-later | PocketPlug: CP/M 2.2's calls answered by code of its own, with no Digital Research software in it. The Z80 is `common/z80` |
| `app/src/main/cpp/cores/altair/*` | GPL-2.0-or-later | PocketPlug, after MAME's mits/altair.cpp (Miodrag Milanovic, Robbbert, BSD-3) and the 88-DCDD behaviour documented by SIMH's altair_dsk.c |
| `app/src/main/cpp/common/via6522.h` | BSD-3-Clause | Port of MAME's 6522via.cpp (Peter Trauner, Mathis Rosenhauer) |
| `app/src/main/cpp/cores/trkfld/g65816/*` | BSD-3-Clause | MAME G65816 CPU (Karl Stenerud; R. Belmont, Angelo Salese) |
| `app/src/main/cpp/cores/trkfld/trkfld.*` | GPL-2.0-or-later | Port of MAME's trkfldch driver (BSD-3, David Haywood) |
| `app/src/main/cpp/cores/spg2xx/unsp.*` | GPL-2.0-or-later | MAME u'nSP CPU (Segher Boessenkool, Ryan Holtz, David Haywood) |
| `app/src/main/cpp/common/translate_font.h` | OFL-1.1 | Small bitmaps made from Roboto Condensed SemiBold (Copyright 2011 The Roboto Project Authors); see `OFL-Roboto.txt` |
| `app/src/main/cpp/cores/xavix/*` | BSD-3-Clause | Port of MAME's tvgames/xavix.cpp, xavix_m.cpp, xavix_v.cpp, xavix_math.cpp, xavix_adc.cpp (David Haywood), xavix_sound.cpp (ramacat, David Haywood) and the XaviX CPU (cpu/m6502/xavix.cpp, oxavix.lst, David Haywood), the SSD 2000/2002 opcodes (cpu/m6502/xavix2000.cpp, oxavix2000.lst), the 24Cxx EEPROM (machine/i2cmem.cpp) and Bistro Kids' food sensor (tvgames/xavix_io_bistro_sensor.cpp, MagikalUnicorn); the infra-red reports, light guns, timer and memory sizes of the Epoch games follow MAME's tvgames/xavix.cpp, xavix_io_crok_controllers.cpp, xavix_io_ir.cpp, xavix_io_ir_motion.cpp, xavix_io_ebox_gloves.cpp, xavix_io_xavbaseb_controllers.cpp, xavix_io_card.cpp (its card patterns and the swiped cards), xavix_superxavix.cpp's key sheet, xavix_io_image_sensor.cpp, xavix_io_stad_bat.cpp, xavix_io_ir_motion.cpp, xavix_io_tfit_rackets.cpp, xavix_io_evio_bow.cpp, xavix_io_suprtvpc_controller.cpp, xavix_io_ntpj_piano.cpp, bus/xavix/mailcot_mascot.cpp, machine/xavix_video_timing.cpp and machine/xavix_timer.cpp |
| `app/src/main/cpp/cores/poems/*` | BSD-3-Clause | `xtensa.*` is a port of MAME's cpu/xtensa/xtensa.cpp (AJR, David Haywood, R. Belmont); `poems.*` follows MAME's tvgames/hudson_poems.cpp (David Haywood) for the chip's memory map, tile layers, sprites, DMA and serial link; the sound part is PocketPlug's own |
| `app/src/main/cpp/cores/zevio/*` | GPL-2.0-or-later | written for PocketPlug; the interrupt controller, timers and NAND controller follow Hackspire's notes on the ZEVIO in the TI-Nspire; the CPU is `cores/gpl32/arm926.*` |
| `app/src/main/assets/tvglobe_map.png` | Public domain | made from Natural Earth's country and sea outlines (naturalearthdata.com) |
| `app/src/main/cpp/cores/xavix2/*` | BSD-3-Clause | Port of MAME's tvgames/xavix2.cpp and the XaviX 2 CPU (cpu/xavix2/xavix2.cpp, Olivier Galibert); the geometry unit, polygons, timers and speech decoding are our own, worked out from the games |
| `app/src/main/cpp/cores/spg2xx/*` (rest) | BSD-3-Clause | MAME SPG2xx devices (Ryan Holtz, David Haywood, Jonathan Gevaryahu), IMA ADPCM (Andrew Gardner, Aaron Giles), attotime/scheduler/screen timing and the 93C66 serial EEPROM logic (Aaron Giles), the LeapFrog ClickStart board (keyboard / mouse packets, cartridge mapping; MAME clickstart.cpp, Ryan Holtz, David Haywood); glue in spg2xx.cpp is GPL-2.0-or-later |
| `app/src/main/cpp/cores/ngen/*` | BSD-3-Clause | PocketPlug (written from scratch; the I/O map follows MAME's BSD-3 `skeleton/ngen.cpp` notes by Barry Rodewald) |
| `app/src/main/cpp/cores/tm990/*` | BSD-3-Clause | PocketPlug (CPU, 9901 and 9918 written from scratch; board wiring, cycle counts and the 9918 renderer follow MAME's BSD-3 `ti/tm990189.cpp`, `cpu/tms9900` (Michael Zapf) and `video/tms9928a.cpp`) |
| `app/src/main/cpp/cores/nixie4004/*` | BSD-3-Clause | PocketPlug (CPU written from scratch; the board wiring follows MAME's BSD-3 `homebrew/4004clk.cpp` by Miodrag Milanovic) |
| `app/src/main/cpp/cores/acorn/rpcemu/*` | GPL-2.0-or-later | RPCEmu (Sarah Walker, Peter Howkins, Matthew Howkins and contributors; github.com/Septercius/rpcemu-dev) - `rpcemu/COPYING`. Interpreter build without the Qt front end, networking or CD-ROM ioctl. Changed for PocketPlug: `rpcemu_idle()` doesn't sleep and stops when a frame's time is used up; `paths.h` from its Qt front end |
| `app/src/main/cpp/cores/acorn/acorn_modules.c`, `acorn_cmos.c` | GPL-2.0-or-later | RPCEmu's HostFS, HostFSFiler and SyncClock RISC OS modules (`riscos-progs/`) and default CMOS RAM, as C arrays |
| `app/src/main/cpp/cores/acorn/acorn.*`, `rpcemu_glue.*` | GPL-2.0-or-later | PocketPlug glue (the host side after RPCEmu's `qt6/` front end) |
| `app/src/main/cpp/cores/bbc/bem/*` | GPL-2.0-or-later | B-em (Tom Walker, Steve Fosdick and contributors; github.com/stardot/b-em) - `bem/COPYING`. Built without Allegro or the debugger: `sound.c` replaced by the glue's resampler; only the 6502 and 80186 second processors; `sdf-acc.c` without file locking; `tube.c` / `model.c` trimmed to those processors |
| `app/src/main/cpp/cores/bbc/bbc.*`, `bem_glue.*`, `bem_stubs.c`, `m7font.c`, `shim/*` | GPL-2.0-or-later | PocketPlug glue (an in-memory stand-in for the Allegro calls B-em makes; `m7font.c` after B-em's `utils/m7makechars.c`) |
| `app/src/main/cpp/cores/atari800/a800/*` | GPL-2.0-or-later | Atari800 (the Atari800 development team, github.com/atari800/atari800) built as its `libatari800` library - `a800/COPYING`, `a800/CREDITS`. Built-in replacement ROMs in `a800/roms/` are AltirraOS and Altirra BASIC (Avery Lee, all-permissive notice in each file), as shipped with Atari800. Changed for PocketPlug: `libatari800/input.c` takes raw keyboard codes, `input.c` the Atari 5200's sticks from the front end; generated `config.h` |
| `app/src/main/cpp/cores/atari800/atari800.*` | GPL-2.0-or-later | PocketPlug glue around libatari800 |
| `app/src/main/cpp/cores/unixpc/freebee/*` (except `musashi/`) | GPL-3.0 | FreeBee 3B1 emulator (Philip Pemberton and contributors, github.com/philpem/freebee) - `GPL-3.0.txt`. Changed for PocketPlug: no SDL (keyboard, disk timers and dialer audio driven by the core), no TOML config, no serial PTY, ROMs passed in memory; its bus functions are reached through `m68k_bus.c` (MIT) so the Almeria core can share Musashi |
| `app/src/main/cpp/cores/unixpc/freebee/musashi/*` | MIT | Musashi 680x0 core (Karl Stenerud et al., FreeBee's fork) - `musashi/readme.txt`; SoftFloat (John R. Hauser) - `musashi/softfloat/README.txt` |
| `app/src/main/cpp/cores/unixpc/unixpc.*` | GPL-3.0-or-later | PocketPlug glue around FreeBee (main loop after FreeBee's `main.c`) |
| `app/src/main/cpp/cores/loopy/mse/*` | GPL-3.0 | LoopyMSE Casio Loopy emulator (PSI, kasami, partlyhuman and contributors, github.com/partlyhuman/LoopyMSE) - `cores/loopy/mse/LICENSE`. Changed for PocketPlug: no SDL (sound is pulled per frame by `Sound::render`, `sound/sound.cpp` rewritten around the original engine), the printer only skips the motor wait and answers "no seal cartridge" (`printer/printer.cpp`), no files written or read (cart SRAM, MSM665x speech WAVs), relative includes, quieter log, `Memory::ram_ptr()` added |
| `app/src/main/cpp/cores/loopy/loopy.*` | GPL-3.0-or-later | PocketPlug glue around LoopyMSE (in place of its SDL front end, `src/sdl/main.cpp`) |
| `app/src/main/cpp/cores/vdream/vd/*` | GPL-3.0-or-later | V.Dream's emulation core, vdcore 2.0.0 (FODSOFT, Néo Foderé de Frutos) - `cores/vdream/LICENSE`. Unchanged; built with every global symbol prefixed `vd_` through the generated `cores/vdream/vd_rename.h` |
| `app/src/main/cpp/cores/vdream/rcheevos/*` | MIT | rcheevos as V.Dream ships it (RetroAchievements) - `cores/vdream/rcheevos/LICENSE`; prefixed `vd_` like the core |
| `app/src/main/cpp/cores/vdream/vdream.*`, `vd_rename.h` | GPL-3.0-or-later | PocketPlug glue around vdcore (in place of V.Dream's Qt / SDL front ends) |
| `app/src/main/cpp/cores/chalgear/msm665xx.*` | BSD-3-Clause | Port of MAME's Oki MSM665xx (nX-8/500S) core (AJR), with fixes and interrupt acceptance added |
| `app/src/main/cpp/cores/chalgear/chalgear.*` | BSD-3-Clause | Benesse Challenge Gear: MSM66573 peripherals, NT7502 LCD (after MAME's sed1520.cpp, Sandro Ronco), 24C16 EEPROM, from MAME's driver (David Haywood) and Oki's manual |
| `app/src/main/cpp/cores/archi/arculator/*` | GPL-2.0-or-later | Arculator 2.2 (Sarah Walker and contributors, github.com/sarah-walker-pcem/arculator) - `arculator/COPYING`. Changed for PocketPlug: no wxWidgets / SDL front end; `romload.c` reads one ROM image without `chdir()`; `ddnoise.c` uses silent stand-ins for the drive sounds; `keyboard_sdl.h` gives SDL's scancode numbers without SDL; `main.c` leaves logging to the front end |
| `app/src/main/cpp/cores/archi/archi_data.c` | GPL-2.0-or-later | Arculator's support ROM (`roms/arcrom_ext`) and default CMOS RAM (`cmos/*/cmos.bin`) as C arrays |
| `app/src/main/cpp/cores/archi/archi.*`, `arc_glue.*`, `arc_rename.h` | GPL-2.0-or-later | PocketPlug glue around Arculator |
| `app/src/main/cpp/common/chd/chd.*` | GPL-2.0-or-later | PocketPlug CHD v5 reader (format, map and huffman decoding follow MAME's BSD-3 `chd.cpp` / `chdcodec.cpp` / `huffman.cpp` by Aaron Giles) |
| `app/src/main/cpp/common/chd/lzma/*` | Public domain | LZMA SDK decoder (Igor Pavlov), as in MAME's `3rdparty/lzma` |
| `app/src/main/cpp/common/chd/flac/*` | BSD-3-Clause | libFLAC 1.4.3 decoder (Josh Coalson, Xiph.Org Foundation), as in MAME's `3rdparty/flac` - `flac/COPYING.Xiph`. Only the decoder files, with a plain-C `config.h` |
| `app/src/main/cpp/common/mn1400.*`, `cores/hh/hh_mn1400.*` | BSD-3-Clause | Port of MAME's Matsushita MN1400 core and handheld driver (hap) |
| `app/src/main/cpp/common/lh5801.*` | BSD-3-Clause | Port of MAME's Sharp LH5801 core (Peter Trauner) |
| `app/src/main/cpp/cores/hh/hh_compmahj.*` | BSD-3-Clause | PocketPlug's Computer Mah-jong Yakuman, worked out from its program (hardware notes from MAME's skeleton driver) |
| `app/src/main/cpp/cores/gpce4/*` | BSD-3-Clause | GeneralPlus GPCE4 handhelds, after MAME's `generalplus_gpce4*`, `st7735_lcdc` and `generic_spi_flash` (David Haywood); sound, sleep and catch-up are PocketPlug's |
| `app/src/main/cpp/cores/spg2xx/spg110*` | BSD-3-Clause | Port of MAME's SPG110 video (David Haywood); the sound is PocketPlug's |
| everything else | BSD-3-Clause | PocketPlug - `BSD-3-Clause-PocketPlug.txt` |

BSD-3-Clause code is compatible with, and distributed here under, the GPL.
