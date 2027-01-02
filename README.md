# PocketPlug

An Android emulator for plug-and-play TV games, built to grow into a multi-system
app (like MAME, one core per chip family), with each machine shown the way it was
really played: on a CRT TV, with on-screen controls drawn like the original
controller.

## Download

Get the latest signed APK from the [Releases page](https://github.com/Hcode91/PocketPlug/releases) (Android 8 or
later). PocketPlug includes no makers' ROMs, BIOS files or games (the FM TOWNS and the BeOS PC have free ones built in): you supply your own, as listed under [Required files](#required-files).

All product names and trademarks belong to their owners. PocketPlug is not affiliated with or endorsed by them.

## Supported machines

| Machine | Set | Core | Status |
|---|---|---|---|
| Retro Dance Mat (110 song Super StepMania + 9-in-1 games) (PAL) | `110dance` | VT1682 | Boots, menus, songs and mini-games playable, sound working |
| Radofin 1292 / 1392 Advanced Programmable Video System | `1292apvs`, `1392apvs` | VC 4000 family (Signetics 2650 + 2636) | All 37 software-list cartridges run; output matches MAME |
| VC 4000 family: Interton VC 4000 and its clones (Grundig, Palson, Koerting, Acetronic, Audio Sonic, Fountain, Hanimex, Lansay, Prinztronic, Voltmace, Videomaster, Rowtron, Teleng, SOE, ITMC, TRQ) | `vc4000`, `spc4000`, `cx3000tc`, `tvc4000`, `mpu1000`, `mpu2000`, `pp1292`, `pp1392`, `f1392`, `fforce2`, `hmg1292`, `hmg1392`, `lnsy1392`, `vc6000`, `database`, `vmdtbase`, `rwtrntcs`, `telngtcs`, `krvnjvtv`, `oc2000`, `mpt05`, `h21` | The same hardware as the 1292 | Same as the 1292: all software-list cartridges run |
| Egg Pet - Generation 1 (1996 keychain virtual pet) | `tama` | Epson E0C6S46 | Clock, egg, hatching and pet match MAME segment-for-segment over 10 min; lives in real time |
| 168-in-1 Game Phone Case | `168pcase` | VT369 (NES-on-a-chip) | Menu and games match MAME pixel-for-pixel in every tested frame (Contra, Panda Adventure, Aether, 60+ others); NES APU sound |
| 36-in-1 Classic Games Phone Case | `36pcase` | VT369 + sound CPU, scrambled opcodes, internal ROM, serial protection chip | Language select, menu and games match MAME pixel-for-pixel in every tested frame; sound matches MAME's level |
| 240-in-1 Mini Arcade (palm-sized cabinet) | `240in1ar` | VT369 + sound CPU, scrambled opcodes, 128 MB | Menu, sports, puzzle and arcade games match MAME pixel-for-pixel in every tested frame; sampled music via the sound CPU (ADPCM, mixer, DACs) |
| A6Plus Mini Arcade (912-in-1, SD card) | `a6plus` | VT369 + SD card controller, SPI flash writes, I2C security chip | Menu and games run, including the ones loaded from the card into flash (MAME's driver does not get past the start) |
| 265-in-1 Handheld | `265games` | SunPlus SPG2xx (u'nSP CPU), 256 MB in 32 banks | Menu and games match MAME pixel-for-pixel in every tested frame; SPU sound (ADPCM, envelopes) matches MAME's level |
| Big Board, Big Board (5.25"), MK-82, Moj mikro, Xerox 820 | `bigboard`, `bigboard5`, `mk82`, `mojmikro`, `x820` | Zilog Z80 + PIO / CTC / SIO (own models), FD1771 (the NGEN WD core), 80 x 24 video RAM | The monitors run with the keyboard; boots disks (.imd or raw single density) through the HALT-gated NMI; no serial devices |
| Big Board II | `bigbord2` | Zilog Z80 at 4 MHz, 2 x CTC, SIO, MC6845 + CRT8002 attributes, MB8877 | The V1.1 monitor runs with the keyboard; floppies through the NMI path (its Z80 DMA and SASI port are not emulated) |
| NGEN CP-001 Workstation (Convergent NGEN / Burroughs B26) | `ngen` | Intel 80186 + 8259 / 8254 / 8251, MC6845 text video, WD2797 floppy, WD1010 winchester | Boots BTOS 4.0 from floppy, installs it onto the emulated 10 MB hard disk and boots from there (MAME's driver does not boot) |
| 4004 Nixie Clock (2008 home-built clock) | `4004clk` | Intel 4004 (own core) + 4001 ROM / 4002 RAM I/O | Matches MAME's tube and dot output frame-for-frame through power-on, start and the setting menus; set from the phone's clock; tick-tock sound |
| 500-in-1 Handheld Game | `500in1hh` | VT "4FFx" (NES-on-a-chip, scrambled opcodes), 16 MB | Language select, menu and games match MAME pixel-for-pixel in tested frames (MAME marks it not working, but it runs in both); NES APU sound |
| Joystick88 (Play Vision plug-and-play joystick) | `88in1joy` | VT02 / VT03 | Menu and games match MAME pixel-for-pixel in every tested frame |
| BittBoy Mini FC 300 in 1 | `bittboy` | VT42xx (VT02 / VT03 core with the $412c 16 MB half select) | The 300-game menu and games from both 16 MB halves play with sound |
| BaoBaoLong 339-in-1 handheld | `bl339` | VT42xx (VT02 / VT03 core) with MAME's address and data line swaps undone on load | The six-category menu and the games run (MAME: not working) |
| Mephisto Academy chess computer (Hegener + Glaser) | `academy` | W65C02 (own core), HD44780 LCD, magnet sensor board | Boots to its LCD title, plays (book moves, clock display), board LEDs and key LEDs as in MAME |
| Mephisto Almeria 16 Bit / 32 Bit chess modules (Hegener + Glaser) | `alm16`, `alm16a`, `alm32` | Motorola 68000 / 68020 (Musashi), HD44780 LCD, magnet sensor board | All three boot to the same LCD as MAME and answer 1. e2-e4 with e7-e5 (same LEDs and LCD as MAME's alm32) |
| Mephisto Berlin 68000 / Berlin Professional 68020 (Hegener + Glaser) | `berl16`, `berl16a`, `berlinp`, `berlinpl` | Motorola 68000 / 68EC020 (Musashi), HD44780 LCD, button board with 64 LEDs | Boot to the LCD and answer 1. e2-e4 (with c7-c5 / e7-e5) |
| Novag Beluga | `beluga` | Hitachi HD6301Y0 (own 6301 core, Y0 mode 2), VIP-style LCD from MAME's nvip.svg, button board with rank / file LEDs | Answers 1. e2-e4 with E7 E5 on the LCD and lights |
| Chibi Pachi: Alien Fever (pachislot keychain) | `alienfev` | Epson E0C6S46 (+1 MHz OSC3), 39x16 dot LCD | Title, menus and spinning reels; HANDLE, MODE, SELECT, SOUND buttons |
| 40 Bonus Games in 1 (AtGames, Firecore Mega Drive on a chip) | `atgame40` | 68000 (Musashi) + Z80 + own Mega Drive VDP + ymfm YM2612 + Sega PSG; the Firecore's flash banking and its extended graphics mode (128 KB VRAM, 6-bit tiles, 256-colour 24-bit palettes) worked out from the games, including its second extended mode (one palette for planes and sprites, DMA lengths in 32-bit units) | Menu and all 40 games show their screens (MAME shows 17) |
| Survival Fight (Bandai, 2002) | `banmrid` | The same Mega Drive core, NTSC Japan, plain 4 MB ROM; the unit's four keys sit on the pad port's four direction lines | Plays: title, fighter select and fights |
| Bread Hero Laptop (Bandai, 2018) | `bananlap` | GeneralPlus GPL32612 laptop: boots from SPI flash, 480x272 LCD, sound unit, kana keyboard matrix and optical mouse | Plays: menus, games and lessons with sound, mouse and keyboard (typing games work) |
| Bread Hero Colour Laptop Smart (Bandai, 2018) | `bananlapa` | The same GPL32612 laptop with the later keyboard wiring and a quadrature mouse | Plays: menus, games and lessons with sound |
| Wonderful Dream Laptop (Bandai) | `bandslap` | The same GPL32612 laptop (later keyboard wiring) | Plays: menus and games with sound (rock, paper, scissors keys mapped) |
| Wonderful Sweet Laptop (Bandai) | `bandplap` | The same GPL32612 laptop (later keyboard wiring) | Plays: menus and games with sound |
| Robot Cat Learning Laptop (Bandai) | `bandolap` | The same GPL32612 laptop (later keyboard wiring) | Plays: menus and games with sound; some graphics glitches in the intro |
| Arcade Genius (Millennium 2000 camera handheld, GeneralPlus GPL32600) | `arcadege` | ARM926 interpreter (from DidjDroid) running the NAND's application; NAND controller, interrupt controller, timers, RTC, DMA, GPIO keypad and the 2D PPU (true-colour and indexed layers, sprites) worked out from the application; 32-channel SPG-style SPU | Boots to the menu and the games play with sound effects (MAME doesn't run it); no camera or saving yet |
| Gizmondo (Tiger Telematics 2005 handheld) | `gizmondo` | Full hardware emulation on DidjDroid's ARM926 interpreter: S3C2440 interrupt controller, PWM timers, UARTs, GPIO keypad matrix, RTC and ADC; M-Systems DiskOnChip G3 and the GoForce 4500's 2D framebuffer after MAME's drivers. The DiskOnChip is built from fboot plus the bootloader in the official update package | The real bootloader runs (its serial log and start-up screen) and stops at "Unit Initialization Failure": the Windows CE system in the update package is encrypted, so there is no OS yet. No sound, I2C chips (synth, DAC, camera) or SD card |
| Gizmondo games (no system software) | `gizgame` | High-level emulation: the game's .exe is loaded from its zipped SD card files and run on the ARM926 interpreter, while Windows CE (COREDLL: memory, C runtime, soft-float, threads, events, files, registry, messages, waveOut) and OpenGL ES 1.1 / EGL calls are answered by the emulator, with PocketSprout's software GLES renderer plus S3TC textures | Agaju: The Sacred Path plays (title, menus, 3D temple, sound effects). Other games may call functions that aren't handled yet; no save states. Buttons send the keys Windows CE on the Gizmondo used (Play Enter, Stop Ctrl, Rewind Space, Fast forward Shift, L Tab, R Esc, top keys F1-F4 and F11) |
| Tapwave Zodiac (2003 Palm OS handheld) | `zodiac` | Full hardware emulation on DidjDroid's ARM926 interpreter: i.MX1 interrupt controller, timers, RTC with alarms, GPIO, I2C EEPROM, touch panel (ASP), DMA (sound into the SSI, SD card transfers, memory-to-memory surface uploads), MMC/SD host with an emulated SD card (a 1000 MB FAT16 image built on the phone, kept as a sparse file that only takes the room its files use and read in place rather than loaded whole; games and zips are copied onto it, and a card from before 1.2.0 (128 MB) moves onto a bigger one by itself when it fills up); ATI Imageon W4200 with its command ring (PM4 packets), 2D fills, host-data (colour, mono, coverage), copy, keyed copy, polyline and scaled blits, display scan-out and ADC (analog stick, battery). Buttons sit on the GPIO pins the ROM's key scan reads. The ROM is unpacked from the official 1.1 update, and the EEPROM is given the block the ROM checks it against. The SDRAM is saved on leaving and the handheld soft-resets onto it on return | Palm OS runs: first-start setup, launcher, sound, games from the SD card (tested: Zodtris, Spout; Noiz2sa runs with wrong colours). Not yet: blending modes, the Yamaha MIDI synth, the second (W4200) SD slot |
| Mattel HyperScan (2006 CD console) | `hyperscan` | Sunplus SPG290: S+core 7 CPU and SPG290 devices ported from MAME's spg29x driver (timers, I2C controllers, PPU text layers and sprites, TV encoder frame buffers, CD servo with Q subchannel), run by a cycle-counting scheduler; SPU DAC ring-buffer sound after HyperScanEmu's notes. Discs load from a .zip of .cue + .bin (unpacked once beside it), a .bin or an .iso | BIOS boots and loads games from the CD (tested: Spider-Man reaches its title and menus, with streamed sound). Not yet: RFID cards, the SPU synthesizer, save states |
| Bratz Life (MGA, 2007 plug & play) | `bratzlfe` | The HyperScan core with the stand-alone SPG290 board: 32 MB SDRAM, a NAND flash controller and APB DMA worked out from the game's own loader (DMA register layout after emu293), a serial pad on GPIO, palette bitmap layers, the S+core rotate instructions. The chip's boot ROM is undumped, so its first step (copying the loader into SDRAM) is done for it; the MPEG-4 video decoder is faked (each frame "decodes" at once and shows black) | Boots through its intro clips to the title, menus, name entry and the first screens of the game. Not yet: video pictures, the SPU voices used for menu music, saving to flash |
| Bandai Playdia (1994 CD console) | `playdia` | High-level disc player ported from PlaydiaEmu: plays the CD-XA stream at 75 sectors a second, decodes AK8000 pictures (248×216, shown 4:3) and XA ADPCM sound, and follows the disc's F2 jumps and button choices. No BIOS needed; discs load from a .zip of .cue + .bin | Mari-nee no Heya plays its logo, title, room menus and rooms with sound. Not yet: save states |
| ZAPiT Game Wave (2005 DVD console) | `gamewave` | The disc's game script (Lua 5.0 bytecode) runs directly on the GameWaveFans Lua fork, with PocketPlug's versions of the console engine's libraries: OSD textures and overlays with position, fade and frame animations, fonts and text, MPEG-2 stills and movies (libmpeg2, MP2 sound by minimp3), sounds, six coloured remotes, timers and files. No BIOS needed; discs load from an .iso or a .zip holding one | Zap 21 plays: intros, menus, remote sign-up, name entry and the blackjack table with betting and dealing. Not yet: save states |
| 20 SEGA Master System & Game Gear Classics (AtGames plug & play) | `atgsms` | Z80 + SMS / Game Gear VDP (own), Sega PSG, the chip's flash base registers worked out from the menu's launch code | Menu and all 20 games boot (MAME has no driver for it); Game Gear games are scaled to fill the TV picture |
| Bally Professional Arcade / Home Library Computer / Computer System (Astrocade) | `astrocde`, `astrocdl`, `astrocdw` | Z80 + Astrocade data chip (bitmap, function generator, scanline interrupts) and I/O chip (sound, keypad, controllers) | Menu and Gunfight identical to MAME pixel for pixel; the sound follows MAME's; cartridges up to 8 KB |
| Alien Attack tabletop (Coleco, 1981) | `alnattck` | Hitachi HD38800 (HMCS44, own core), VFD drawn from MAME's SVG | Same screen as MAME frame for frame (title, attract); skill / off switch |
| Basketball (Bambino, 1979) | `bambball` | Hitachi HD38750 (HMCS43, own core), VFD drawn from MAME's SVG | Attract mode and play run; skill and teams switches |
| Knock-Em Out Boxing (Bambino, 1979) | `bmboxing` | Hitachi HD38750 (HMCS43, own core), VFD drawn from MAME's SVG | Both boxers move and punch; one- or two-player and skill switches |
| Kick The Goal Soccer (Bambino, 1979) | `bmsoccer` | NEC uPD552C (uCOM-44, own core), VFD drawn from MAME's SVG, shown sideways as on the case | Ball-carrier, goalkeeper (second player), SHOOT and DISPLAY / banana shot; skill and players switches |
| Safari (Bambino, 1981) | `bmsafari` | NEC uPD552C (uCOM-44, own core), VFD drawn from MAME's SVG | Jeep moves and fires at the animals; three-position skill switch |
| Alien Chase tabletop (Tomy, 1984) | `alnchase` | NEC uPD553C (uCOM-43, own core), two-sided VFD from MAME's SVG | Every element's lit time over 600 frames within a few frames of MAME |
| Alphie robot (Playskool, 1978) | `alphie` | TI TMS1000 (own core) | LED and sound output match MAME with the same presses |
| Chroma-Chime (Chromatronics, 1977) | `cchime` | TI TMS1000 (own core) | A programmable door chime with no display: the TUNE / BANK switches pick one of 24 tunes, TEMPO and TONE switches stand in for the knobs, FRONT and REAR bells play them. No achievements (it's a doorbell) |
| Burger Time (Bandai, 1983) | `bbtime` | Hitachi HD38820 (own HMCS40 core) | VFD, joystick, two buttons |
| Pengo (Bandai, 1983) | `bpengo` | Hitachi HD38820 (own HMCS40 core), VFD drawn from MAME's SVG | Maze, enemies and block pushing play; stick plus START / ATTACK |
| Crazy Climber (Bandai, 1982) | `bcclimbr` | NEC uPD553C (own uCOM-4 core) | VFD, two levers |
| Dokodemo Dorayaki Doraemon (Bandai, 1983) | `bdoramon` | Hitachi HD38800 (own HMCS40 core) | VFD, joystick, one button |
| Frisky Tom (Bandai, 1981) | `bfriskyt` | Hitachi HD38800 (own HMCS40 core) | VFD, joystick, START and one button |
| Galaxian (Bandai, 1981) | `bgalaxn` | NEC uPD553C (own uCOM-4 core) | VFD, left / right and FIRE, 2-level sound |
| Ultraman Monster Battle (Bandai, 1983) | `bultrman` | Hitachi HD38800 (HMCS44, own HMCS40 core), wide colour VFD from MAME's SVG | Stick (left / right) and START / ATTACK; score and 1-bit sound |
| Zaxxon (Bandai, 1982) | `bzaxxon` | Hitachi HD38800 (HMCS44, own HMCS40 core), tall colour VFD from MAME's SVG (shown flat: the real one reflects half the tube in a mirror for depth) | Stick, FIRE (starts a game) and SELECT (game 1 / 2); the score and 1-bit sound. Skin after a photo of the real FL tabletop |
| Donkey Kong (Coleco, 1982) | `cdkong` | Hitachi HD38820 (HMCS45, own HMCS40 core), tall colour VFD from MAME's SVG | Stick and JUMP (also starts a game); the score, and the speaker's volume fading as on MAME. Achievements for the score. Skin after a photo of the real one |
| Code Lyoko 25-in-1 (Ingo Devices / Senca, 2011) | `cdlyoko` | Sunplus SPG24x (own SPG2xx core), Senca board: scrambled 16 MB ROM with a banked upper window | All five zones and their games; SPU sound. Achievements for Aelita Space War, Benthal Jewel and Brick Blaster |
| Challenge Gear (Benesse, 2002) | `chalgear` | Oki MSM66573 (nX-8/500S, own port of MAME's CPU core with three of its bugs fixed and interrupts added), NT7502 LCD, 24C16 EEPROM | Both firmwares (5th and 4th grade) play: logo, title, menus, story and name entry, all keys, the buzzer. Progress saves to an EEPROM file. MAME has it as not working |
| Frogger (Coleco, 1981) | `cfrogger` | Mitsubishi M58846 (MELPS 4, own core), tall colour VFD from MAME's SVG | Stick, RESET (starts a new game) and the SKILL switch; 1-bit sound. Achievements for the score |
| Galaxian (Coleco, 1981) | `cgalaxn` | Hitachi HD38800 (HMCS44, own HMCS40 core), tall colour VFD from MAME's SVG | Both players' sticks and FIRE buttons (player 1 left / right at the start: classic / Attackers game; player 2: head-to-head) and the 1 / 2 players switch. Achievements for the score |
| Gunfighter (Bandai, 1980) | `bgunf` | NEC uPD553C (own uCOM-4 core) | VFD, two players (up / down / fire each), Auto 1-3 or Manual |
| System Control Car: Cheetah (Bandai, 1979) | `bcheetah` | TI TMS1000 (own core) | Programmable buggy: its motors are shown as lights |
| Big Trak (Milton Bradley, 1979) | `bigtrak` | TI TMS1000 (own core) | Programmable tank: the keypad, the gearbox sensor and 4-level sound; the skin drives it round a floor from its motor outputs |
| Electronic Battleship 4750A / 4750B (Milton Bradley, 1977 / 1978) | `bship`, `bshipb` | TI TMS1000, the explosion lamp, a player switch handing the keys to either console | Keys, LOAD / GO and the lamp work. Silent: the 4750A's discrete sound circuit and the 4750B's SN76477 aren't emulated |
| Electronic Battleship 4750G (Milton Bradley, 1982) | `bshipg` | National Semiconductor COP420 (new core: MAME's COP400 opcodes for the COP420), 3-bit resistor DAC, lamp on SO | Keys, LOAD / GO, lamp and its sounds |
| Bridge Companion (Unicard, 1985) | `bbcbc` | Z80 + Z80 PIO + TMS9129 (port of MAME's unicard/bbcbc.cpp) | Runs to its "plug in cartridge" screen; needs cartridge dumps to play |
| Advanced Pico BEENA (Sega Toys, 2005) | `beena` | Big-endian ARM7TDMI on DidjDroid's ARM926 interpreter (word-invariant big-endian mode); port of MAME's sega_beena.cpp: tile layers with per-line palettes and scroll, sprites, direct bitmap, fades, AP2010 PCM FIFO, memory cache protocol, pen / page / pad sensors, RTC | BIOS and cartridges boot and play (tested: Futari wa Pretty Cure Max Heart) with speech and sound effects; no MIDI music (not emulated in MAME either), no card readers |
| Beijue 220-in-1 16-bit handheld | `beijuehh` | GeneralPlus GPL16218B: u'nSP 2.0 (the shared u'nSP core gains the 1.2 / 2.0 instructions), port of MAME's GPL162xx SoC, video, renderer, DMA and timebase; the SPG2xx sound device with its control registers connected and the beat interrupt on IRQ4 (MAME leaves both off); ROM banking on ports B / D | Menu and games play with sound (tested: Table Tennis). The Beam Box (GPL16258VB + NAND) is in the same core but its NAND loader doesn't start yet (MAME doesn't run it either) |
| BornKid 100-in-1 16-bit handheld (GB-10X) | `bornkidh` | Same GPL16218B board as `beijuehh`; the dump's 8 MB blocks are put back in order on load (as MAME's loader does) | Menu and games play (tested: X-Racer III) |
| Basic Fun mini arcades (Pac-Man, Ms. Pac-Man, Galaga, Dig Dug, Spy Hunter, Tetris) | `bfpacman`, `bfmpac`, `bfgalaga`, `bfdigdug`, `bfspyhnt`, `bftetris` | GeneralPlus GPL951xx: port of MAME's SoC (SPI flash controller, timers, CHA/CHB DACs, RTC, DMA, timebase) on the GPL162xx video and the SPG2xx sound device; the chip's boot ROM runs, the flash is decrypted as MAME's init_fif; Tetris draws through the LCD controller (port of unknown_bftetris_lcdc) | Title, attract mode and games play with sound (MAME marks them not working) |
| 218-in-1 handheld (BornKid BC-19) | `bkid218` | GeneralPlus GPL162xx LCD type: port of MAME's generalplus_gpl162xx_lcdtype (u'nSP 2.0 running the internal boot ROM, SPI flash read through the SPI FIFO and DMA, the LCD on its own bus, the menu controller) | Language menu, the game grid and the games play; no sound (as in MAME) |
| Karaoke Ranking Party (Bandai) | `bkrankp` | GeneralPlus GPL16250 SPI type in the GPL162xx core: MAME's simulated first boot copy, then the program's own SPI flash reads (full-duplex FIFO + DMA, chip select on port B), external RAM on the chip selects, buttons on ports A / B | Boots to the title and the nickname screen (letters and modes work); no microphone or song cartridges, so it stops at the menus (MAME shows nothing) |
| Bingo Bear talking puppet (Hasbro / Tiger, 1986) | `bbear` | TI TMS1100 + TMS5110A speech and TMS6100 speech ROMs (ports of MAME's tms1k, tms5110, tms6100) | Greets you, then talks when the mouth sensor is worked, as in MAME (which marks its controls imperfect) |
| Amaze-A-Tron (Coleco, 1978) | `amaztron` | TI TMS1100 (own core) | LEDs and digits match MAME with the same presses |
| Arcade Mania (Milton Bradley, 1983) | `arcmania` | TI TMS1100 (own core) | LEDs and sound match MAME with the same presses |
| Arrange Ball (Tandy, 1980) | `arrball` | TI TMS1000 (own core) | Lamps, digits and sound match MAME with the same presses |
| Blast It (Entex, 1980) | `blastit` | TI TMS1000 (own core) | Bricks, paddle, ball, score and sound; AM / PRO switch |
| Bank Shot (Parker Brothers, 1980) | `bankshot` | TI TMS1400 (the TMS1000 core with 4 chapters, a 3-level call stack and TPC) | The pool table's 70 lamps and sound run; drawn table with the six keys |
| Astro Command tabletop (Epoch, 1982) | `astrocmd` | NEC uPD553C (uCOM-43, own core), VFD from MAME's SVG | Screen follows MAME closely through the attract mode and play |
| Ataka asteroidov (Elektronika IM-53, 1992) | `atakaast` | Kvazar KB1013VK1-2 (Sharp SM5A, own core), LCD from MAME's SVG | Every LCD element matches MAME frame for frame with the same presses |
| Autoslalom (Elektronika IM-23, 1991) | `auslalom` | Kvazar KB1013VK1-2 (Sharp SM5A, own core), LCD from MAME's SVG | Every LCD element matches MAME frame for frame with the same presses |
| Brick Game 96-in-1 (E-Star E-23 Plus Mark II, 1993) | `brke23p2` | Holtek HT1190 (new core: MAME's HT1130-family CPU, timer, HALT / wake-up, LCD RAM and melody generator), LCD from MAME's SVG | Game select, falling-block play and its melodies |
| Auto Race (Mattel, 1976) | `autorace` | Rockwell B6000 (own core) | Lamps and score match MAME with the same gear and steering |
| Mephisto Amsterdam chess computer (Hegener + Glaser, 1985) | `amsterd` | Motorola 68000 (Musashi), 4-digit LCD module, keypad module, magnet board | LCD and square LEDs as MAME; plays (book moves vary with timing, as on the real one) |
| Mephisto Blitz- und Problemlösungs-Modul (Hegener + Glaser, 1985; 2025 update) | `bup`, `bupa`, `bupb`, `bupp`, `bup25` | R65C02 (W65C02 core), 4 KB RAM, the 4-digit LCD module, the module's 16 keys and six LEDs, magnet board; the 1985 prototype runs slower with a 4 kHz beeper | Says PLAY, answers moves on the LCD (e.g. C7C6 to E2E4) and with the square LEDs |
| ARB V2 Sargon 4.0 (AVE Auto Response Board rebuild) | `arbv2` | W65C02S + W65C22S at 16 MHz, magnet board, key and status LEDs | Answers 1. e2-e4 with the square and "computer move" LEDs as MAME |
| Novag Accord chess computer | `accord` | HD6301X0 (MAME's 6301 instruction set, own peripherals) | Starts, takes moves and thinks with the same LEDs as MAME; piezo sound |
| Elektor AVR-Max / AVR-Max-Schachzwerg / ATM18 Mini Chess Computer (2009) | `avrmax`, `avrmaxg`, `atm18mcc` | ATmega88 (own AVR core), 4-digit LED or 4 x 20 HD44780U LCD | Same display as MAME frame for frame through start-up, entering e2-e4 and the computer's reply |
| Backgammon Challenger (Fidelity, 1979) | `backgamc` | Zilog Z80 (own Z80 core), NE591 LED latch, 4x4 keypad | Same digits as MAME frame for frame through start-up and the first roll; checkers are moved by hand on the drawn board |
| Boris (Applied Concepts, 1978) | `boris`, `borisa` | Fairchild F8 (port of MAME's F8 core), MK3853 timer / interrupt chip, eight 16-segment digits through a 4042 latch, 4x4 pad | Scrolls its greeting ("awaits your move" / "plays black") and answers moves (E2-E4 gets E7-E5); you play on your own board |
| Boris Diplomat (Applied Concepts, 1979) | `borisdpl` | F3870 (F8 + 38T56 timer, RAM on its ports), eight 7-segment digits, 4x4 pad | Answers moves (E2-E4 gets E7-E6) |
| Brain Baffler (Mattel, 1979) | `brainbaf` | Rockwell MM78LA (new PPS-4/1 core, port of MAME's), output PLA from MAME's .pla file, eight 14-segment LEDs, 37-key keyboard, 2-bit tone speaker | Boots to "GAME NO" and starts games from the keyboard |
| Bridge Bidder (Fidelity, 1980) | `bridgeb` | Z80 with a Z80 PIO (interrupt on key press), three DL1414 4-character LED displays, 4 LEDs, 32-key keypad | Shows its greeting, then "DEAL?" and deals a hand |
| Bridge Challenger (Fidelity, 1979) | `bridgec` | Z80 plus an 8041 UPI keyboard / display controller (MCS-48 core now has UPI-41 and 8243 expander support), 4-digit 16-segment VFD, card reader (on-screen card grid) | Scrolls its greeting, asks "BID?" and deals |
| Advanced / Voice Bridge Challenger (Fidelity, 1979) | `bridgeca`, `bridgecv` | The Bridge Challenger hardware with the larger program; the voice model adds an S14001A speech chip that holds the Z80 while it talks | Same as the Bridge Challenger; the voice model speaks |
| Bridge Challenger III (Fidelity, 1982) | `bridgec3` | Same board family as Bridge Challenger with a larger ROM set | Asks for players ("? HUMAN", "? DEALER") and deals |
| (Advanced) Voice Chess Challenger (Fidelity, 1979 / 1980) | `vcc`, `avcc` | Z80 + 8255, 4-digit LED, TSI S14001A speech (own ports) | Same digits as MAME through start-up, CL, EN and LV; the speech matches MAME's sound |
| Coleco Adam | `adam` | Z80 (superzazu/z80) + TMS9928A + SN76489A, ADAMnet: master, keyboard, printer and disk drive 6801s (own 6801 port with the serial interface), WD2793 | Boots SmartWriter and types, matching MAME's screen; boots 160 KB disks as MAME does; ColecoVision cartridges run (a homebrew cart matches MAME's frame). No tape drive yet |
| Bit90 (Bit Corporation) | `bit90` | Z80 + TMS9929A + SN76489A (as the Adam), the BASIC ROM banks and the 8 x 8 keyboard | BIT90 BASIC 3.1 and 3.0 boot and run typed lines; ColecoVision cartridges with the controller strip |
| BitGraph rev A / rev B (BBN) | `bitgrpha`, `bitgrphb` | Motorola 68000 (Musashi), 6850 ACIAs, 6821 PIA, AY-3-8912 (tones and noise), ER2055 EAROM, 1024 x 768 bitmap shown upright | Rev A 1.25, rev B 2.33 alpha and 3.0P boot to their banners and draw what the host sends (a loopback plug echoes the keyboard); rev B is not working in MAME |
| Blit (AT&T / Bell Labs, 1981) | `blit` | Motorola 68000 (Musashi), two 6850 ACIAs, 800 x 1024 bitmap shown upright, mouse at 60000h (from 9front's Blit notes) | Boots to its terminal; the keyboard (on the even byte, which MAME misses) and the loopback plug make typing show; the mouse moves by dragging on the screen (MAME: not working) |
| Basic Master Jr. (Hitachi, 1981) | `bmjr` | Motorola 6800 (shared 6800-family core), 32 x 24 text / 256 x 192 bitmap, MP-1710 colour attributes, 5-bit DAC, ROM banking at EFD0 | Boots to BASIC; typing and programs work. Not yet: cassette |
| Bruc 100-1 / 100-2 (Frael, 1987 / 1988) | `bruc100`, `bruc100a` | New MSX1 core: Z80, TMS9129 (PAL), AY-3-8910 (new), 8255 PPI, the 11-row keyboard, primary slots, Frael's firmware bank switch on port 90h, 64 KB of mapper RAM (100-1) or plain RAM (100-2) | 100-1 boots to MCL extended BASIC (28815 bytes free); 100-2 to its BASIC DIDATTICA menu with firmware 1.1, 1.2 or 1.3. Not yet: cassette, printer, cartridges |
| BT Merlin M2105 (British Telecom, 1985) | `btm2105` | New Acorn Electron core (6502, the ULA's eight screen modes, palette, sound counter, paged ROMs, keyboard matrix) plus the M2105 board: 64 KB of terminal ROM (three versions), 64 KB of battery-backed RAM, two 6522s, the 2681 DUART's counter / timer | Starts up, checks and reinitialises its protected memory and shows its status lines. The serial, modem and printer lines go nowhere and the TMS5220 speech is silent; MAME marks it not working |
| Busicom 141-PF (Busicom, 1971) | `busicom` | Intel 4004 (own core) at 750 kHz, five 4001 ROMs, 4002 RAM, the 4003 keyboard and printer shift registers, the drum printer's sector timing | Adds, subtracts, multiplies and divides; the paper shows the printed lines (totals starred, negatives red) and the memory / overflow / minus lamps |
| Basic Master Level 3 / Mark II / Mark 5 (Hitachi, 1980-83) | `bml3`, `bml3mk2`, `bml3mk5` | Motorola 6809 (own core), HD46505 CRTC with 40/80 columns and interlace, colour attribute plane, Mark 5 IG RAM, PIA ROM/RAM banking, keyboard scanner IRQ, vblank FIRQ, 1-bit speaker, kanji ROM card | Boots to Level-3 BASIC; typing and programs work in 40 and 80 columns (MAME: not working). Not yet: cassette, floppy |
| BOB-85 (Josef Kratochvil, 1984) | `bob85` | Intel 8085 (8080 core with RIM / SIM), six latched 7-segment digits, 22-key pad | The monitor runs: SMEM / NEXT memory entry, GO. Not yet: cassette |
| BK-0010, BK-0010.01, BK-0010 + floppy card, BK-0011, BK-0011M (Elektronika) | `bk0010`, `bk001001`, `bk0010fd`, `bk0011`, `bk0011m` | K1801VM1 (port of MAME's T-11 core, PDP-11 instruction set) with its timer, the 1801VP014 keyboard controller, 512 x 256 bitmap (colour or black and white), BK-0011 banking and palettes, 1-bit speaker; .bin programs load and start from the menu | FOCAL, Vilnius BASIC and the BK-0011 monitor / BASIC boot and take typed lines; no floppy drives or tape yet |
| Air-Blaster Joystick (Advance Bright, 2005) | `airblsjs` | Elan EU3A05 (6502 SoC: banked 4 MB ROM, DMA, tile/sprite video, 6 ADPCM channels) | Menu and the games run (tested: the first 3D stage); identical to MAME's frames on the title. Enemy patterns differ run to run (the chip's random register) |
| Carl Edwards 99 (Excalibur) | `carled99` | Sunplus SPG24x (u'nSP) | Menus, practice and full races run. TV-pad controls (steer, accelerate, brake); achievements for speed, laps and position |
| Carl Edwards' Chase for Glory (Excalibur) | `carlecfg` | Elan EU3A13 (the EU3A05 core with the EU3A13's RAM layout, 2-byte tilemap entries, 4 sprite texture pages, fixed bank at ROM 0) | Title, race setup and full races run with correct graphics (MAME lists it as not working). TV-pad controls; achievements for laps and tyres |
| Altair 8800b (MITS, 1976) | `al8800b` | Intel 8080, front panel (LEDs, address/data and control switches), 88-2SIO terminal, 88-DCDD 8" disks | Front panel works (examine, deposit, run, single step, accumulator switches; the bus lights while running), Kill the Bit built in; terminal and disks as on the turnkey (booting disks uses the turnkey's boot PROM) |
| Altair 8800b Turnkey (MITS, 1977) | `al8800bt` | Intel 8080, turnkey monitor and disk boot PROMs, 88-2SIO terminal (VT100 or ADM-3A codes), 88-DCDD 8" disks | Monitor runs; boots CP/M 2.2, Disk BASIC and their games from SIMH-style `.dsk` images (MAME doesn't run this set) |
| AIM 65 (Rockwell, 1977 microcomputer) | `aim65` | 6502 + two 6522 VIAs, 6532 RIOT, 6821 PIA, five 4-character 16-segment displays, 20-column thermal printer | Monitor runs and prints as in MAME: memory display and change, the printer, text entry (no cassette or TTY) |
| Acorn System 1 (1979 microcomputer kit) | `acrnsys1` | MOS 6502 + INS8154, 8-digit LED display, KB1 keypad | Monitor runs as in MAME: memory display and change, go, step through addresses (no cassette) |
| Entex Adventure Vision | `advision` | Intel 8048 (own MCS-48 port) + COP411 sound CPU, 40-LED spinning-mirror display | BIOS + cartridge; the test cart's picture matches MAME's frame exactly, sound effects follow MAME's timing |
| Casio Loopy | `casloopy` | Hitachi SH7021 (SH-1) + VDP + NEC uPD937 sound: LoopyMSE (GPL-3) | BIOS + cartridge; Anime Land runs (title, menus, the face and animal makers, sound) from either byte order. Sticker printing answers "no seal cartridge"; no save states yet (LoopyMSE has none), battery RAM lasts the session |
| Nintendo DS (2004) | `nds` | melonDS (GPL-3), a library of its own: ARM9 + ARM7, both screens, stylus, microphone, stereo sound; translated code on 64-bit phones, an interpreter on 32-bit ones | Plays cartridge dumps with nothing else to import. 007: Blood Stone tested into its first mission. Save files (.sav, import and export), save states, casual RetroAchievements. No wireless play |
| Nintendo DSi (2008) | `dsi` | The same melonDS with the DSi's faster processor, 16 MB, DSP, cameras and NAND | Boots the DSi Menu from the user's own NAND, and starts DSiWare directly (99Moves tested in play, with its save). The NAND file is never written to: changes live in the save file and in save states. Casual RetroAchievements |
| VTech V.Smile | `vsmile` | Sunplus SPG243 (u'nSP) + PPU + SPU: V.Dream's vdcore (GPL-3) | BIOS (v1.03, or v1.02 / v1.00) + cartridge; with no cartridge, the console's intro. Joystick pad (stick, red / yellow / blue / green, ENTER, HELP, EXIT, ABC); save states. Tested: Alphabet Park Adventure, Cars, Scooby-Doo! Funland Frenzy, SpongeBob, The Lion King. Achievements per cartridge (by its CRC): The Lion King so far |
| VTech V.Smile Motion | `vsmilem` | as the V.Smile, on V.Dream's vdcore | Its BIOS + V.Smile or Motion cartridges; asks for a cartridge without one. The joystick pad stands in for the motion controller |
| VTech V.Smile Baby | `vsmileb` | as the V.Smile, on V.Dream's vdcore | BIOS (with its built-in game, Learn & Discover Home) + Baby cartridges. Big-key pad with the cloud, ball, EXIT and the three-way mode switch |
| ColecoVision, ColecoVision (PAL) | `coleco`, `colecop` | Z80 (a wait on every opcode fetch) + TMS9928A / TMS9929A + SN76489A; Super Game Module (32 KB, AY-3-8910); MegaCart, 31/63-in-1, SGC and Activision (EEPROM) boards; hand, Super Action, steering-wheel and roller controllers | Open-source CVBasic games and demos (plain, 128 KB MegaCart and Super Game Module), and own tests of the other boards, EEPROM and save states; not yet run with the real BIOS or a commercial game |
| PLATO terminal (CDC Cyber mainframe) | `plato` | PLATO ASCII terminal (512 x 512, 8 character sets, touch panel) + the CDC Cyber 865 of DtCyber in its own process, 64-bit | NOS 2.8.7 with CYBIS starts by itself; Empire, Avatar, Moria, Airfight, Dogfight, Moonwar, Fishwar, Freecell, Solitaire, Checkers, Hangman, Go, Mazewar, Tic Tac Toe and the lessons in the list start |
| Telnet terminal (online text games) | `telnet` | Telnet client (options, window size, compression, ANSI colours, PC letters), no ROM; needs the internet | Lists 8BitMUSH, Avalon, Discworld MUD, Materia Magica, MUD1 (British Legends), MUD2 and The Two Towers, and any game you add |
| APF M-1000 / MP1000 | `apfm1000` | Motorola MC6800 (the MC6801 core in 6800 mode) + MC6847 VDG and MC6821 PIA (own ports) | Rocket Patrol from the BIOS; the menu and play frames match MAME pixel for pixel with the same presses |
| Atari Flashback (mini 7800) | `afbm7800` | NES-compatible clone with an MMC3-style mapper (VT02/03 PPU + 2A03 APU, PAL timing as in MAME) | Menu and games match MAME's frames; RESET on the console returns to the menu |
| 4 Player System 10-in-1 (Advance Bright) | `abl4play` | 65C816 TV game SoC ("trkfldch": tile layers, sprites, YUV palette, DMA) | Menu and all games start and play, up to four players; matches MAME's frames. No sound (unknown, as in MAME) |
| Pinball (Advance Bright TV game) (PAL) | `ablpinb` | VT02 / VT03 PAL, plunger and flipper inputs | Logo, table menu and all tables run as in MAME; plunger, flippers and nudge work |
| Super Ping Pong (Advance Bright sensor bat) (PAL) | `ablping` | VT02 / VT03 "sports" PAL + the bat's speech chip handshake | Menus and matches play (MAME's driver stops after the menu); the umpire's voice is silent (its data format is unknown) |
| TV Games Baseball (sensor bat) | `bb6578` | SH6578 + the cartridge's security chip (EXT port handshake) + 8 kHz sampled speech on the timer DAC | Plays: setup menu and full innings (MAME's driver stops at the title) |
| Pet Rescue (2005 TV game) | `barbpet` | SPG2xx (unSP) | Plays: story intro, title and the rooms |
| Motion Gear: Night City Fighter | `batvgc` | Elan EU3A14 (new core: paged tilemaps, RAM-tile text layer, bus sprites, 6 ADPCM voices) + the gear's radio link on port B | Plays: title, difficulty menu and the fights (MAME's driver has no gear input) |
| Bassmate Computer | `bassmate` | Sharp SM511 (new core, with its melody ROM) on two stacked LCDs | Runs: clock, condition keys and COMPUTE. The SVGs are segments only, so the printed labels on the real screens aren't drawn |
| Double Players Mini Joystick 80-in-1 (Advance Bright) (PAL) | `ablmini` | VT02 / VT03 Waixing PAL, 8 MB, two pads | Menu and games match MAME's frames; two players |
| Joystick 14-in-1 (Advance Bright "Wikid Joystick") (PAL) | `ablwikid` | SH6578 PAL, 2 MB in two halves | Menu and games match MAME's frames |
| Wireless Tennis (Advance Bright) | `abltenni` | SunPlus SPG24x + the wireless racket receiver | Menus match MAME; serving and rallies play with the on-screen racket (MAME's driver can't get past "press the button") |
| Backyard Baseball & Soccer (2005) | `backybbs` | SunPlus SPG24x + 93LC66 EEPROM on port A | Boots to the title and both games' menus; MAME maps only half the ROM, which garbles the graphics, so all 4 MB is mapped here |
| Zunou Family Mattore (Bandai, 2006) | `ban_krkk` | SunPlus SPG24x, two 4-panel mats on ports A and C | Boots through the title to the game menu |
| Naruto Ninja Taikan: Dattebayo! (Bandai, 2006) | `ban_naru` | SSD XaviX 2: own 32-bit CPU core (with the Z / V flag opcodes corrected from MAME's), sprites, geometry unit, I2C EEPROM, the controller unit's serial link, 64-voice 8-bit PCM sound (worked out from the game) | MAME marks it not working; here the story's lessons and battles are played with the gloves |
| Kage Hatsudou Taikan! Blue Dragon: Kiwamero! Fire Crisis! (Bandai, 2007) | `ban_bldj` | SSD XaviX 2, as Naruto | MAME marks it not working; here the story and its first fight are played |
| Dragon Ball Z: Battle Taikan Kamehameha (Bandai, 2005) | `ban_dbz` | SSD XaviX 2, as Naruto, with 3D scenery | MAME marks it not working; here the story and its first fight are played |
| Dragon Ball Z: Battle Taikan Kamehameha 2 ~Ossu Ome Goku Tenkaichi Budokai~ (Bandai, 2006) | `ban_db2j` | SSD XaviX 2, as above | MAME marks it not working; here the story and its first fights are played; the card game's menu opens |
| Onmyou Taisenki (Bandai, 2005) | `ban_omt` | SSD 2000: XaviX core plus the extra J/K/L/M and pointer opcodes (zero-page ASR stores its result, unlike MAME's), 24C02 EEPROM, 32×31 ADC camera with sticker tracking | Plays: downward swings strike, the drive raised to the unit opens the battle menu |
| Punch Battle (Bandai, 2004) | `ban_onep` | SSD 2000 with the glove camera | Plays: the camera follows both gloves and punches land |
| Ongeki Battle (Bandai, 2005) | `ban_ordj` | SSD 2002 SuperXaviX: double-speed CPU, 512-wide output, bitmap layer and second palette | Plays: the drum unit's serial link is emulated, so strikes land and the specials run |
| Issho ni Henshin! (Bandai, 2007) | `ban_pr2j` | SuperXaviX with the camera on the extra ports | Plays: hands together steer the pointer, and strikes in each direction land in battle |
| Tamagotchi School Senshuken (Bandai, 2006) | `ban_tam2` | Sunplus SPG24x core | Plays |
| Narikiri Fight (Bandai, 2006) | `ban_ult` | SuperXaviX with the camera, 24C01 EEPROM | Hover a hand over a button to pick it; in battle, follow the on-screen arrows with your hands |
| Miracle Parade (Bandai, 2007) | `ban_dn1j` | SuperXaviX, 24C04 EEPROM; the unit's three keys | Plays: menus, name entry and the parade songs |
| Gekiwaza Shuutoku (Bandai, 2007) | `ban_gkrj` | SuperXaviX with the camera on the extra ports, 4 MB, 24C02 | Hands over Start begin the game; the moves follow your hands |
| Daikaijuu Battle (Bandai, 2007) | `ban_um2j` | SuperXaviX with the camera on the extra ports, 24C04 | Hands over Start begin the game; battles follow your hands |
| Mission Start (Boukenger) (Bandai, 2006) | `ban_bkgj` | SSD 2002 SuperXaviX, 4 MB, 24C04 EEPROM; the toy gun's trigger and the floor mat's two pads | Plays: story missions and free play; step left / right to aim and choose, the trigger shoots and picks (MAME's driver doesn't map the controls) |
| Keroro Dotabata Daikessen (Bandai, 2006) | `ban_krrj` | SSD XaviX: own 6502 core with code / data banks and far calls, tilemaps, sprites, HSL palette, 16-voice wavetable sound | Same picture as MAME frame for frame from boot through the menus; the mini-games play with sound |
| Bistro Kids (Sega Toys, 2001) | `bistro` | SSD XaviX (the same core) | The whole toy kitchen: both hand buttons, the four selection keys, the tap, the pot and pan on the burner, the gas knob, and the chopping board telling its nine foods apart (ported from MAME). All ten dishes and the three restaurant courses cooked to the end. Achievements for each dish and course. The text is Japanese, with an optional English translation (made by AI) |
| Kick Boxing (Advance Bright) | `ablkickb` | SunPlus SPG24x (encrypted ROM) + the limb sensor receiver | Menus, fighter select and fights; punches, kicks and guard from the on-screen gloves and feet (MAME's driver has no working sensors) |
| Millennium Arcade 3D 15-in-1 | `arcade3d` | SunPlus SPG24x (JungleTac encrypted ROM) | Title, game menu and games (Deep Storm) run; not in MAME 0.264 to compare against |
| Mini Arcade Console 10-in-1 (Fizz Creations) | `arcade10` | Sitronix ST2302U (W65C02 core + own SoC port), ST7735 LCD, SPI flash | Boot, menu and games match MAME's current driver frame for frame (built from MAME's source to compare) |
| TM 990/189 University Board (+ Video Board) | `990189`, `990189v` | TMS9980A + 2x TMS9901 (own cores), TMS9918 (own core) | University BASIC runs; the LED display and lights follow MAME frame-for-frame apart from a frame's lag in key echo; the video board's four colour demos run |
| 1200XL Home Computer (Atari) | `a1200xl` | Atari800 (6502C, ANTIC, GTIA, POKEY, PIA) | Real 1200XL OS: logo, self test, function keys and the L1 / L2 lights; loads disks, programs, cartridges and tapes; optional BASIC cartridge |
| 800 Home Computer (Atari) | `a800`, `a800pal` | Atari800, 48 KB | Real OS: Memo Pad; loads disks, programs, cartridges and tapes; optional BASIC cartridge |
| 800XL / 600XL Home Computers (Atari) | `a800xl`, `a800xlp`, `a600xl` | Atari800, 64 KB | BASIC built in; loads disks, programs, cartridges and tapes |
| 65XE / 800XE Home Computers (Atari) | `a65xe`, `a800xe` | Atari800, 64 KB | BASIC built in; loads disks, programs, cartridges and tapes |
| Archimedes family (Acorn): 305, 310, 440, 410/1, 540, A3000, A3010 (UK / German), A3020, A4000, A5000, A4 laptop, A500 | `aa305`, `aa310`, `aa440`, `aa4101`, `aa540`, `aa3000`, `aa3010`, `aa3010_de`, `aa3020`, `aa4000`, `aa5000`, `aa4`, `aa500` | Arculator (ARM2 / ARM250 / ARM3, MEMC, VIDC, IOC, IOEB, 82C711, WD1772) | Arthur, RISC OS 2 and RISC OS 3 start to the desktop, chosen in the menu; floppies, HostFS, and MAME's RISC OS 3.11 hard disk on the IDE machines (MAME's drivers don't run) |
| A7000 / A7000+ Desktop Computers (Acorn) | `a7000`, `a7000p` | RPCEmu (ARM7500 / ARM7500FE, IOMD, VIDC20), 32 MB | RISC OS 3.60 / 3.71 start to the desktop; mouse, keyboard, floppies (.adf) and HostFS |
| BBC Microcomputer family (Acorn): Model A, Model B, US Model B, B+ 64K, B+ 128K, Master 128, Master Turbo, Master 512, Master Econet Terminal, Master Compact | `bbca`, `bbcb`, `bbcb_us`, `bbcbp`, `bbcbp128`, `bbcm`, `bbcmt`, `bbcm512`, `bbcmet`, `bbcmc` | B-em (6502 / 65SC12, 6845 CRTC, video ULA, SAA5050 teletext, SN76489, 8271 / 1770 disc controllers, 65C102 and 80186 second processors) | All start to BASIC; discs (.ssd .dsd, Masters also .adf .adl .img) start with SHIFT+BREAK and tapes (.uef .csw) load with CHAIN""; the Master 512 boots DOS Plus from its boot disc |
| Apple //e enhanced (Apple, 1985) | `apple2ee` | AppleWin (65C02, 128 KB, Disk II in slot 6, Mockingboard in slot 4, NTSC video) | Starts to the "waiting for a disk" screen; disks (.dsk .do .po .nib .woz) boot from the drive menu, two drives, CONTROL+RESET drops into BASIC; joystick, save states, monitor colours; RetroAchievements (softcore) |
| Commodore 64 (1982) | `c64`, `c1541` | VICE (its libretro edition, built as x64sc): cycle-exact 6510, VIC-II, SID (reSID) and 1541 drive | Disks, tapes, cartridges and programs start by themselves; disk swapping, saving to disk, two joysticks, PAL and NTSC, JiffyDOS, 512 KB REU, save states. Tested on a PC with The Uni Games, test tapes and test disks |
| Arduboy (2016) and Arduboy FX (2021) | `arduboy`, `arduboyfx` | Ardens: ATmega32U4 @ 16 MHz, SSD1306 OLED, speaker, RGB light; the FX's 16 MB flash chip | 55 open-source games started and most of them were taken into the game; an FX game plays from its flash chip; save states, saves for each game, RetroAchievements (casual) |
| Sega Master System (1986) | `sms` | Gearsystem: Z80A @ 3.58 MHz, 315-5124 VDP, SN76489, cartridge mappers with battery RAM; the YM2413 is ymfm's | Seven games play from the title into the game, with sound, FM sound and save states; two players, light gun, paddle and 3-D glasses (not tested with a game for them), American, European and Japanese console, RetroAchievements (casual) |
| Sega Genesis / Mega Drive (1988) | `genesis` | BlastEm: 68000 @ 7.67 MHz, Z80, 315-5313 VDP, YM2612, SN76489, cartridge boards with battery RAM and EEPROM | 3 Ninjas Kick Back plays from the title into the first level, with sound and save states; six- and three-button pads, two players, American, Japanese and European console, RetroAchievements (casual). No 32X or Sega CD |
| Nintendo Entertainment System / Famicom (1985) | `nes` | Nestopia UE: 2A03 @ 1.79 MHz, 2C02 PPU, its cartridge boards and their extra sound chips | A home-made game plays into its first stage, with sound and save states; two players, light gun and paddle by touch (not tested), NTSC, PAL and Famicom, RetroAchievements (casual). No Famicom Disk System |
| MSX home computers: Sony HB-75P (MSX, 1984), Sony HB-F700P (MSX2, 1986), Sony HB-F1XV (MSX2+, 1989) | `hb75p`, `hbf700p`, `hbf1xv` | blueMSX: Z80A @ 3.58 MHz, TMS9929A / V9938 / V9958, AY-3-8910, SCC, MSX-MUSIC, 720 KB disk drive | Actman plays on all three; test tapes and test disks of our own start by themselves and save; joystick, keyboard, disk swapping, save states, RetroAchievements (casual) |
| Sega Game Gear (1990) | `gamegear` | Gearsystem: Z80 @ 3.58 MHz, 315-5377 VDP, stereo SN76489, cartridge mappers with battery RAM and EEPROM | Baku Baku Animal (Europe) plays from the title through the menus into a round, with sound and save states; export and Japanese console, RetroAchievements (casual) |
| Amstrad CPC 464 (1984) and CPC 6128 (1985) | `cpc464`, `cpc6128` | Caprice32: Z80A, 6845, gate array, AY-3-8912, uPD765 | BASIC, a disk game and a tape made for the test load and start by themselves on both; saving to disk, two drives, save states, snapshots (`.sna`), RetroAchievements (casual). Cartridges (`.cpr`) are taken but haven't been tested |
| Commodore Amiga CD32 (1993) | `cd32` | PUAE: 68EC020, AGA, Akiko, CD drive | Akira was started and its first stage played, from `.cue`, `.chd`, `.iso` and `.zip`; two pads, saved games in the console's memory, save states. The FMV module isn't emulated |
| Apple IIGS, ROM 01 (1987) and ROM 3 (1989) | `apple2gsr1`, `apple2gs` | KEGS: 65C816, VGC, Ensoniq 5503, IWM, ADB | Some twenty 3.5 inch games start, four were played a little; test disks start from 5.25 inch and hard disk; mouse, joystick, Control Panel, writing to disks, save states. Nothing is connected to the serial ports |
| Emerson Arcadia 2001 and its many relatives (1982) | `arcadia` | Signetics 2650 at 895 kHz, 2637 UVI (picture and sound); no ROM of its own | 61 of the 62 cartridges of MAME's list start with picture and sound (the other is a translator with modules); two controllers, save states, RetroAchievements (casual) |
| Matra & Hachette Alice 32 (1984) and Alice 90 (1985) | `alice32`, `alice90` | MC6803, EF9345, one-bit sound, tapes | Nearly all of some 80 tapes load and start by themselves (GEOFRA stops with an error); Crocky and Galaxion were played. Saving to tape, save states |
| Apple I (1976) | `apple1` | 6502, 6820, the 40 x 24 terminal, cassette card, BASIC in RAM | All 37 programs of MAME's list start; real tape loading, saving and reading back work; save states. No sound, as on the real one |
| Luxor ABC 80 (1978) | `abc80` | Z80A at 3 MHz, SN76477, Z80 PIO, ABC-DOS drive | Tapes, BASIC programs and disks start by themselves; ABCStacker was played; saving and save states. Not covered: `.td0` disks and programs for the ABC 800 |
| Amstrad PCW 8256 (1985) and PCW 9512 (1987) | `pcw8256`, `pcw9512` | Z80A at 4 MHz, 256 / 512 KB, roller RAM picture, beeper, uPD765, Kempston joystick | About 130 disks tried: games that start by themselves run, the others are started through CP/M Plus; LocoScript and CP/M work. The 9512 takes the 8256's disks, which the real one refuses. The printer prints nothing |
| Atari 2600 (1977) | `a2600` | Stella: MOS 6507, TIA, RIOT, its cartridge boards | 17 games tried, all start, paddle games among them; joysticks, paddles, keypads, two players, all switches, save states, RetroAchievements (casual) |
| Atari 5200 SuperSystem (1982) | `a5200` | Atari800: 6502C, ANTIC, GTIA, POKEY | Nearly all of some 100 cartridges start (Krazy Shoot-Out stays blank, Boogie at its title); sticks that go all of their way, keypads, save states |
| Atari 7800 ProSystem (1986) | `a7800` | ProSystem: 6502C, MARIA, TIA, POKEY | 20 games tried, all start; two buttons, two players, save states, RetroAchievements (casual). Its 2600 side is the Atari 2600 above |
| Atari ST (1985) | `atarist` | Hatari: 68000 @ 8 MHz, MMU, shifter, YM2149, WD1772, MFP | 18 of 20 copy protected originals (`.ipf`) start, two don't (Kick Off 2, Double Dragon II); mouse, two joysticks, two drives, empty disks, TOS 1.00 to 1.04, colour and black and white, save states |
| Acorn Atom (1980) | `atom` | 6502 @ 1 MHz, MC6847, 8255, cassette | 42 of 43 tapes load and start by themselves; saving to tape, save states. No disk pack |
| Camputers Lynx 48K, 96K and 128K (1983) | `lynx48k`, `lynx96k`, `lynx128k` | Z80A / Z80B, 6845, DAC, cassette | Nearly all of 68 tapes start by themselves, some only on the 96K; saving to tape, save states. No disk drive |
| Bandai RX-78 Gundam (1983) | `rx78` | Z80A @ 4.1 MHz, SN76489A, six-plane picture, cassette | BASIC and Challenge Golf run; joystick, keyboard, saving to tape, save states. Other cartridges haven't been tested |
| Casio PV-1000 (1983) | `pv1000` | Z80A @ 3.58 MHz, NEC D65010G031 (picture and sound) | All 13 cartridges run; two players, save states |
| Philips CD-i (1991) | `cdi` | SCC68070 @ 15 MHz (Musashi), MCD212, CDIC, SLAVE by its answers, from `.chd`, `.cue` and `.zip` | The player's own screen works, and Hotel Mario was played into its first stage, with its films and sound; 50 and 60 Hz, memory for saved games, save states. Other discs haven't been tested. No Digital Video Cartridge |
| Fairchild Channel F (1976) | `channelf` | F8 @ 1.79 MHz, 128 x 64 picture, three tones; cartridges with memory (Maze, Hangman, Schach) and the multi-carts | All 32 cartridges tried start; Hockey, Alien Invasion and Maze were played. Two controllers, American and European console, save states, RetroAchievements (casual) |
| Commodore CDTV (1991) | `cdtv` | PUAE: 68000, ECS chips, CD drive | Its title, clock and settings screens run; **no disc has been tested yet**. Remote control as joystick or mouse, save states |
| EACA Colour Genie EG2000 (1982) | `cgenie` | Z80 @ 2.2 MHz, HD46505, AY-3-8910, cassette | Most of the 74 tapes in MAME's list were started (`.cas`, `.wav`); joysticks, saving to tape, English or German letters, save states. No disk drive |
| Commodore 16 and Plus/4 (1984) | `c16`, `plus4` | VICE: MOS 7501, TED, 1541 and 1551 drives, datasette | All 16 cartridges, four disks and a tape were started; saving to a disk was tested; two joysticks, save states |
| Commodore PET 2001, PET 4032 and CBM 8032 (1977, 1980) | `pet2001`, `pet4032`, `cbm8032` | VICE: 6502, 6545, 4040 and 8050 drives, datasette | Seven tapes and some 17 disks were started, a few of which are no programs; saving to a disk was tested; save states. No option ROMs |
| Compucolor II (1977) | `compclr2` | 8080A @ 2 MHz, CRT5027, TMS5501, its disk drive | Most of MAME's disks start their menu or list their files; two drives, two joysticks, sound board, save states |
| RCA COSMAC VIP (1977) | `vip` | CDP1802 @ 1.76 MHz, CDP1861, the CHIP-8 interpreter | Tested with free CHIP-8 games; save states. No tape and no expansion boards |
| VTech CreatiVision (1982) | `crvision` | 6502A @ 2 MHz, TMS9929A, SN76489A | All 22 cartridges start; two players, keyboard, save states. No tape or printer |
| DAI Personal Computer (1980) | `dai` | 8080A @ 2 MHz, TMS5501, AM9511, stereo sound | Eight tapes load and start; saving to tape, save states |
| Nikko digiBLAST (2005) | `digiblast` | S3C2410 (ARM920T) @ 200 MHz, NAND cartridges, CS43L43 | Six cartridges run: their language menus, films with sound, Asteroids and Centipede; cartridge memory, save states. Heavy for older phones |
| Heathkit H8 (1977) | `h8` | 8080A @ 2 MHz with its front panel; H19 terminal: Z80, 6845 and keyboard with their own ROMs | Tapes load and start by themselves; saving on tape, save states. Tried with its own tapes only |
| Heathkit H88 (1979) | `h88` | Two Z80 @ 2 MHz, the computer's and the terminal's | As the H8 |
| Heathkit H89 / Zenith Z-89 (1979) | `h89` | The same with the H17 hard-sector disk controller | HDOS 2.0 and 3.0 run; two drives, disks are written to, save states |
| Heathkit H11 (1977) | `h11` | LSI-11 with EIS and FIS, RX01 and RX02 drives; H19 terminal | RT-11 5.1 runs, with its compilers; two drives, disks are written to, save states |
| Atari Jaguar (1993) | `jaguar` | Virtual Jaguar: 68000 @ 13.3 MHz, Tom and Jerry @ 26.6 MHz, 2 MB | 70 cartridges tried, nearly all run; two players, twelve keys, cartridge memory, save states, RetroAchievements (casual). No CDs |
| Java phone games, J2ME (2000) | `j2me` | J2ME-Loader's CLDC 1.1, MIDP 2.0 and phone makers' extras on Android itself, FreeJ2ME-Plus' Mobile 3D Graphics; a process of its own | One game tried into play; 2D and 3D, touch, saved games, second screen. No save states |
| Hewlett-Packard HP-85 (1980) | `hp85` | HP Capricorn @ 613 kHz, 32 KB, tape drive, printer, HP-IB disks | BASIC, graphics, printer, tapes, disks that are written to, save states |
| Hewlett-Packard HP-86B (1983) | `hp86b` | The same processor, 128 KB, 80 letters a line, HP-IB disks | As the HP-85, without tape and printer |
| IBM 5100 Portable Computer (1975) | `ibm5100` | PALM processor, 64 KB, 64 x 16 letters | BASIC and APL run; programs are added as text, save states. No tape drive |
| IBM 5110 Computing System (1978) | `ibm5110` | The same with the later ROMs | As the IBM 5100. No tape or disk drive |
| Interact Model One (1978) | `interact` | 8080A @ 2 MHz, SN76477 | 28 tapes tried, all start; two joysticks with knobs, saves tapes, save states |
| MOS Technology KIM-1 (1976) | `kim1` | 6502 @ 1 MHz, two 6530, 1 or 5 KB | Programs on tape and paper tape, saves tapes, single step, save states |
| Video Technology Laser 200 (1983) | `laser200` | Z80 @ 3.58 MHz, MC6847, 24 KB | 15 tapes tried, all start; two joysticks, saves tapes, save states. No disk drive |
| Dick Smith VZ-200 (1984) | `vz200` | The same with the Laser 210's ROMs | 15 tapes tried, all start; as the Laser 200 |
| Atari Lynx (1989) | `atarilynx` | Handy: 65C02 @ 4 MHz, Mikey and Suzy, 64 KB | All 93 cartridges tried start; upright games stand up by themselves, cartridge memory, save states, RetroAchievements (casual). No cable between two |
| Milton Bradley Microvision (1979) | `microvision` | TMS1100 or Intel 8021 in the cartridge, 16 x 16 dots | All 16 cartridges tried run; twelve keys, the knob, save states |
| National JR-100 (1981), Panasonic JR-100U (1982) | `jr100`, `jr100u` | MB8861 @ 894 kHz, 32 KB | BASIC and its own tapes work, joystick, save states. No game tried yet |
| National JR-200 (1982), Panasonic JR-200U (1983) | `jr200`, `jr200u` | MN1800A @ 1.34 MHz, MN1271, 32 KB | BASIC and its own tapes work, two joysticks, save states. No game tried yet |
| Memotech MTX512 (1983) | `mtx512` | Z80A @ 4 MHz, TMS9929A, SN76489A, 64 KB | 43 of 44 tapes start; two joysticks, saves tapes, save states. No disks or cartridges |
| Mera-Elzab Meritum I, Model 1 (1983) and Model 2 (1985) | `meritum1`, `meritum2` | U880D @ 2.5 MHz, 16 or 48 KB | BASIC, tapes and TRS-80 programs work, save states. No disks |
| Microbee 16k Standard (1982), 32k IC (1983), Premium PC85 (1986) | `mbee`, `mbeeic`, `mbeeppc` | Z80 @ 2 or 3.375 MHz, 6545, 32 KB | BASIC, the programs in ROM, tapes and memory pictures work, save states. No disks; no game tried yet |
| Tangerine Microtan 65 (1979) | `microtan65` | 6502 @ 750 kHz, TANEX, two AY-3-8910, 47 KB | TANBUG, BASIC and its own tapes work, save states. No game tried yet |
| Mitsubishi Multi 8 (1983) | `multi8` | Z80A @ 4 MHz, AY-3-8912, 640 x 200 in 8 colours | BASIC, its sound and its own tapes work, save states. No disks; no game tried yet |
| Nascom 1 (1978) | `nascom1` | Z80 @ 2 MHz, 48 KB | NASBUG, listings; saves tapes, save states |
| Nascom 2 (1979) | `nascom2` | Z80A @ 4 MHz, FD1793, Advanced Video Controller, 48 KB | BASIC, tapes, six NAS-DOS disks (Asteroids among them, in colour), two drives, save states. No CP/M yet |
| NEC TK-80 (1976) | `tk80` | 8080A @ 2.048 MHz, 1 KB | Its monitor runs; save states. No tape |
| NEC TK-80BS (1977) | `tk80bs` | 8080A @ 2 MHz, 20 KB | Three BASICs, kana, its own tapes, save states |
| Hewlett-Packard HP 48SX (1990) | `hp48sx` | Saturn @ 2 MHz, 32 KB, memory card | Works; programs and libraries go on from files, memory is kept, save states. No cable, infrared or printer |
| Hewlett-Packard HP 48GX (1993) | `hp48gx` | Saturn @ 4 MHz, 128 KB, memory card | As the HP 48SX |
| Hewlett-Packard HP 49G (1999) | `hp49g` | Saturn @ 4 MHz, 512 KB | As the HP 48SX; its flash ROM can't be written to |
| Glulx, interactive fiction (1999) | `glulx` | Glulxe with RemGlk, in a process of its own; windows, links, pictures, timers | Glulxe's own test programs pass; goes on where you left it. No sound |
| Hugo, interactive fiction (1995) | `hugo` | The Hugo Engine 3.1 with RemGlk | One story tried; goes on where you left it, undo. No pictures or sounds |
| GamePark GP32 (2001) | `gp32` | Samsung S3C2400 (ARM920T up to 133 MHz), 8 MB, SmartMedia card | All 31 cards tried start; what games write to their card is kept, save states |
| Nintendo Game Boy (1989) | `gameboy` | mGBA: LR35902 @ 4.19 MHz, cartridge boards with batteries and clocks; also as a Super Game Boy, Game Boy Color or Advance | 1,105 of the 1,110 cartridges in MAME's list start; RetroAchievements (casual), save states. No Game Boy Camera lens, tilt or rumble |
| Nintendo Game Boy Color (1998) | `gbcolor` | mGBA: SM83 @ 8.39 MHz | Tried with Game Boy cartridges; RetroAchievements (casual), save states |
| Nintendo Game Boy Advance (2001) | `gba` | mGBA: ARM7TDMI @ 16.78 MHz, its own BIOS if there's none | Tried with test programs; RetroAchievements (casual), save states |
| FreeBSD 4.11 on a Pentium PC (2005) | `freebsd` | 86Box, the same PC as BeOS's; the hard disk (MBR, disklabel, Fast File System) is made on the phone from FreeBSD's disc 2 | Starts in half a minute, signs in by itself; Rogue and Hack were played. No save states |
| Exelvision EXL 100 (1984) | `exl100` | TMS7020 and TMS7041 @ 4.9 MHz, both with their own ROMs, TMS3556, TMS5220C | The cartridges start and the games tried can be played; ExelBASIC, loading and saving on tape, two joysticks, save states |
| Mattel Intellivision (1979), Intellivision II (1982), with the Entertainment Computer System (1983) | `intv`, `intv2`, `intvecs` | CP1610 @ 0.89 MHz, STIC, AY-3-8914, SP0256 (Intellivoice) | Nearly 200 cartridges start, and the ECS's own; speech, two controllers, the ECS's keyboard, RetroAchievements (casual), save states. Quest doesn't run |
| Epoch Super Cassette Vision (1984) | `scv` | uPD7801G @ 4 MHz, EPOCH TV-1, uPD1771C | All 32 cartridges in MAME's list start; battery saves, RetroAchievements (casual), save states |
| Epoch Game Pocket Computer (1984) | `gamepock` | uPD78C06 @ 6 MHz, three HD44102 | All 5 cartridges and the built-in programs run; save states |
| Tiger Game.com (1997) | `gamecom` | SM8521 @ 5.5 MHz, 200 x 160 touch screen | All 22 cartridges start by themselves; battery memory, save states |
| Dragon 32 (1982) and 64 (1983) | `dragon32`, `dragon64` | 6809E @ 0.89 MHz, MC6847, SAM, DragonDOS (WD2797) | 39 cartridges, 36 disks and tapes were started; saving to tape and disk, two joysticks, save states |
| Fujitsu FM-7 (1982) and FM77AV (1985) | `fm7`, `fm77av` | 2 x 68B09 @ 2 MHz, AY-3-8913, YM2203, MB8877 | Most of MAME's 190 sets of disks start; two drives, tapes, Kanji, joysticks, save states. Some copy protections don't pass |
| Exidy Sorcerer (1978) | `sorcerer` | Z80 @ 2.1 MHz, 64 x 30 letters, ROM PACs | 15 tapes load and start; save states. No disk drive |
| Galaksija (1983) | `galaxy` | Z80A @ 3.072 MHz, which draws the picture itself | Nearly all of some 60 tapes start; saving to tape, English for the Serbian programs, save states |
| Cantab Jupiter Ace (1982) | `jupace` | Z80A @ 3.25 MHz, FORTH, AY-3-8910 | 20 of 20 tapes tried start; saving to tape, save states |
| Mattel Aquarius (1983) | `aquarius` | Z80A @ 3.5 MHz, Mini Expander with AY-3-8910 | All 24 cartridges start; tapes, two hand controllers, save states |
| Enterprise 64 and 128 (1985) | `ep64`, `ep128` | Z80A @ 4 MHz, Nick, Dave, EXDOS (WD1770) | Some 75 disks start their menu or list their files, cartridges run; two joysticks, more memory, save states. No tapes |
| Acorn Electron (1983) | `electron` | 6502A at 2 MHz slowed by RAM and the picture, the ULA (eight modes, sound, tape receiver and transmitter), Plus 1 (ADC, joystick), Plus 3 (WD1770), First Byte joystick | Chuckie Egg plays; Elite, Citadel, Repton and Exile load and run; of the first 360 tapes of a 725-tape set nearly all start by themselves; saving to tape, DFS and ADFS discs, save states |
| Palm m515 (2002), Palm IIIc (2000), Palm Vx (1999), Palm III (1998) | `palmm515`, `palmiiic`, `palmvx`, `palmiii` | CloudpilotEmu: DragonBall VZ / EZ / 68328, LCD controllers, PWM sound, Palm OS 3.0 to 4.1 | Each game has a Palm of its own that is set up by itself and goes on where it was left. Tested: Serious Sam (colour on the m515 and IIIc, grey on the Vx) in play, Pilot Mines on all four |
| CP/M computer (around 1982) | `cpm` | Z80 with 64 KB, no ROM and no system disk: PocketPlug answers CP/M 2.2's BDOS and BIOS calls itself, on ordinary files | An 80 x 24 terminal that takes ADM-3A / Kaypro / TeleVideo, ANSI and VT52 codes, two drives, `A>` prompt with the usual commands and `.SUB` files, 4 MHz to full speed, save states. Tested on a PC with Zork I (saving and restoring too), The Hitchhiker's Guide, Leather Goddesses, Lighthouse of Doom, Gorilla, Life, Ladder (Turbo Pascal version, compiled in it), Microsoft BASIC, Turbo Pascal, WordStar, PIP, STAT, ASM, LOAD and SUBMIT |
| Commodore 128 (1985) | `c128`, `c1571` | VICE (its libretro edition, built as x128): 8502, Z80, VIC-IIe, 8563 VDC, SID (reSID) and 1571 drive | Both screens, 40 and 80 columns, with the picture following the program; C64 mode, disks (also `.d71` and `.d81`), tapes and programs that start by themselves, disk swapping, two joysticks, PAL and NTSC, JiffyDOS, 512 KB REU, save states (the 80-column chip's added, which VICE leaves out). Tested on a PC with a set of 182 disks, tapes and programs, most of which start (several are marked as bad dumps); looked at closer: Trinity, Kikstart 2, The Last V8, Hearts and Invaders 128. CP/M disks not tested |
| Commodore 64 Direct-to-TV (Mammoth Toys / DC Studios, 2005) | `c64dtv` | VICE (its libretro edition, built as x64dtv): the DTV ASIC's 6510, VIC-II and SID with the DTV extensions, 2 MB flash | All 30 games from the menu (tested: Championship Wrestling, Cybernoid, Uridium, Zynaps); stick and fire, save states. Achievements for Zynaps, Uridium and Cybernoid |
| Classic Max Pocket Mx-10 (Jungle Soft, 2007, vertical) | `cmpmx10` | VT1682, with the unit's tile-data bit swap and second ROM bank | All 12 games from the menu, upright screen; achievements for Space Craft and Zodiac Dreamers |
| Classic Max Pocket PCMX11 (Jungle Soft, 2007, horizontal) | `cmpmx11` | VT1682, with the unit's tile-data bit swap | All 12 games from the menu; achievements for Bubble Blaster and Jewel Master |
| LeapFrog ClickStart (2007) | `clikstrt` | Sunplus SPG28x core (the SPG2xx core with the ClickStart's 64 sprites, UART keyboard and mouse) | BIOS: player profiles and log-in work with the on-screen ABC keyboard and mouse pad (or a real keyboard); cartridges load over the low 4 MB but none tested yet |
| Takara Tomy Chiikawa Camera de Ya-!! (2024) | `chikawac` | GeneralPlus GP327902 on the GPL32 ARM core: boot loader, SPI flash (kept between sessions), ST7735S panel, SC7A20 tilt sensor, GC6133 camera (fed from the phone's camera) and image scaler, RTC following the phone | Boots, menus, clock, buttons, sound, saving, live camera view, taking photos, the arcade games and the monster hunt work; 12 achievements |
| Ms. Pac-Man (Coleco, 1983) | `cmspacmn` | Hitachi HD38820 (HMCS45, own HMCS40 core), colour VFD from MAME's SVG | Two sticks (left at the start: one player, down: head-to-head, up: demo) and the skill switch. Achievements for the score |
| Computerized Arcade, Tandy-12 (Tandy, 1981) | `comparc` | TI TMS1100 (output table written by hand from MAME's notes) | All twelve games on the twelve lit keys. Achievements for Repeat, Torpedo, Tag-It, Fire Away and Hide 'N Seek |
| Copy Cat (Tiger, 1979) | `copycat` | TI TMS1000 | Four pads and lamps, skill and game switches, REPLAY and BEST PLAY. Achievements for skill 2 to 4 |
| Pac-Man (Coleco, 1981) | `cpacman` | Hitachi HD38820 (HMCS45, own HMCS40 core), colour VFD from MAME's SVG | Two sticks (right at the start: one player, left: head-to-head, up: Eat & Run, down: demo). Achievements for the score |
| Electronic Quarterback (Coleco, 1978) | `cqback` | TI TMS1100 | Two brightness levels, play lever and skill switch. Achievements for the score |
| Computer Perfection (Lakeside, 1979) | `compperf` | Matsushita MN1400 (own core, ported from MAME's) | Ten keys and lamps, all modes. Achievements for few moves |
| Computer Mah-jong Yakuman (Nintendo, 1983) | `compmahj` | Sharp LH5801 (own core, ported from MAME's); the LCD, keys and timer worked out from the program, as MAME only has a skeleton driver | Full hands against the computer with RIICHI, PON, CHI, KAN and scoring. The speed is an estimate. No link cable. Achievements |
| TV Virtual Tennis (Conny, 2003) | `conyteni` | Sunplus SPG110 (the SPG2xx core with the SPG110's video; its sound worked out from the games, as MAME has none) | Matches play through with sound; swings from on-screen keys or by moving the phone. Achievements |
| Virtual Ping Pong (Conny / SDW Games, 2003) | `conyping` | Sunplus SPG110 | As the tennis. Achievements |
| TV Virtual Fighter / Free Fight Kung Fu (Conny / Big Ben) | `conyfght` | Sunplus SPG110 | Fights play with sound; a key for each punch, kick and guard. Achievements |
| City Patrolman (TimeTop) | `cpatrolm` | SH6578 (the VT369 core's SH6578 mode) with the light gun, which MAME doesn't emulate | Tap the TV to shoot, or aim with a gamepad's stick; RELOAD for shooting off the screen. Achievements for the score |
| Einstein (Castle Toy, 1979) | `ctstein` | National Semiconductor COP421 (the COP420 core) | The four panels light up as on the real one; difficulty switch, START GAME and BEST SCORE. Achievements for difficulty 2 to 4 |
| Name That Tune (Castle Toy, 1980) | `ctntune` | NEC uPD557L (own uCOM-4 core) | Bids of 1 to 10 notes, the whole tune, both players' lit buttons, and it switches itself off. It keeps no score, so there are no achievements |
| Cute Pet Park (Dream Cube) | `cutepet` | Sitronix ST2302U, ST7735 LCD in 12-bit mode, 24C02. MAME marks it not working: the security chip, the real-time clock, the sleep / wake interrupt and the buttons were worked out from the game's own program | Hatching, naming, feeding, shops, farm, sleep and midnight roll-over all run; the pet is kept and its clock and date follow the phone. The infra-red link to a second unit isn't connected. Achievements |
| Defender M2500P 120-in-1 (JungleTac, 2009) | `cybar120` | VT09 (the VT02/03 core with 4 KB of RAM) | Menus and games from every category started and drew properly. Achievements for two games |
| Compact Vision TV Boy (Gakken, 1983) | `ctvboy` | Motorola MC6801U4 in each cartridge (with its two extra timers) + MC6847 | All six games ever released play. Achievements for each |
| Cassette Vision (Epoch, 1981) | `cassvisn` | NEC uPD777 family in each cassette: W88DodPECuThLOl's PD777 emulator, with knobs, light gun and course switch added to the touch controls | All eleven games play, with sound; the gun games were checked with hits and misses. Achievements for each |
| Cyber Arcade TV - Ferrari 105-in-1, JL2500FE (Lexibook, 2010) | `cybrtvfe` | Sunplus SPG24x, encrypted ROM in eight banks | All 99 games its menus list were started. Achievements for three games |
| Cyber Arcade TV - Barbie 75-in-1, JL2500BB (Lexibook, 2010) | `cybrtvbb` | Sunplus SPG24x, encrypted ROM in four banks, 24C02 | MAME marks it not working; here all 70 games its menus list were started. Achievements for two games |
| Power - Charging and playing games, D12 416-in-1 (SZDiiER) | `d12power` | VT369 | The menu and its first 60 or so games started. Achievements for two games |
| D9 500 in 1 Handheld Game Console (2021) | `d9_500` | VT369 | MAME marks it not working; here the menu and its first 60 or so games started. Achievements for two games |
| Sports and Dance Fit Games Mat D-555 (Subor) | `dance555` | VT1682 PAL with the scrambled 6502 and a shift-register pad | Gogo Dancing and all eight athletics events. Achievements for the records and the dance score |
| Game Console GMP-240C 150-in-1 (Denver) | `denv150` | VT369 | MAME marks it not working; here its six menus and most of the 150 games were started. Achievements for three games |
| Wireless Motion Control with 130 games, DGUN-2500 (dreamGEAR) | `dgun2500` | VT02/03 with the second sound generator and its samples, which MAME doesn't have; the handset answers on both pad ports | All nine sports play, with music and speech, and the 121 smaller games start. Achievements for four games |
| My Arcade Portable Gaming System with 140 Games, DGUN-2561 (dreamGEAR, 2012) | `dgun2561` | VT369 with its internal ROM, 64 MB in two halves | The picture menu and games from its groups play. Achievements for three games |
| My Arcade Gamer V, DGUN-2573 (dreamGEAR, 2015) | `dgun2573` | VT32: keyed opcodes, 4096 colours, 256-colour tiles, older cartridge modes | The menu and all 220 games were started and drew properly. Achievements for four games |
| My Arcade Retro Micro Controller, 220 games, DGUN-2869 (dreamGEAR) | `dgun2869` | VT02/03 | The menu and most of its 220 games were started and drew properly. Achievements for two games |
| My Arcade Gamer Mini 160-in-1, DGUN-2953 (dreamGEAR) | `dgun2953` | Sitronix ST2302U, ST7735 LCD, SPI flash (the Mini Arcade Console's core) | The menu and games from every part of the list play. Achievements for three games |
| My Arcade 220 Game Retro Controller, DGUN-2959 (dreamGEAR) | `dgun2959` | VT02/03 PAL | The menu and all 220 games were started and drew properly. Achievements for three games |
| Plug 'N' Play 25-in-1, DGUN-806 (dreamGEAR / JungleTac, 2004) | `dgun806` | SH6578 (the VT369 core) | MAME marks it not working; here the menu works and the games tried play. Achievements for two games |
| Plug 'N' Play 30-in-1, DGUN-851 (dreamGEAR / JungleTac) | `dgun851` | VT02/03 with two opcode bits swapped | All 30 games were started. Achievements for four games |
| Plug 'N' Play 50-in-1, DGUN-853 (dreamGEAR / JungleTac) | `dgun853` | VT02/03 with two opcode bits swapped | The menu and the games tried play. Achievements for five games |
| Digimon Color (Bandai, 2022) | `digicolr` | GeneralPlus GPCE4064B (u'nSP 2.0), 8 MB SPI flash, ST7735 colour LCD | MAME marks it not working and without sound; here the pet hatches, grows, eats, trains and fights the quest stages, with its beeps, a power-saving sleep and real-time catch-up while the app is closed. The link to a second unit isn't emulated. Achievements |
| Digital Monster Ver. 1 (Bandai, 1997) | `digimon` | Epson E0C6S48, 32 x 16 dot LCD with eight pictures | Raised from the egg to an Adult in fast-forward. Lives on in real time while the app is closed. The battle link isn't emulated. Achievements |
| Digital Monster Ver. 2 (Bandai, 1998) | `digimonv2` | Epson E0C6S48, 32 x 16 dot LCD with eight pictures | As Ver. 1, with its own monsters. Achievements |
| Digital Monster Ver. 3 (Bandai, 1998) | `digimonv3` | Epson E0C6S48, 32 x 16 dot LCD with eight pictures | As Ver. 1, with its own monsters. Achievements |
| The Dimension (South Carolina Applied Technology, 1983) | `dimension` | National COP444L, eight-digit LED display | Sums, square roots, pi, memory, and feet, inches and sixteenths. No sound (the real one has none). Achievements |
| Power Rangers Dino Thunder - Thunder Action (Toy Quest, 2004) | `dinothun` | Sunplus SPG2xx, light gun and saber switches | MAME marks it not working; here the blaster and the saber work and all five rounds of a level were played. Tap the TV to shoot. Achievements |
| Disney Game It! Classic Pals (Performance Designed Products, 2006) | `discpal` | Sunplus SPG2xx, encrypted ROM | All 12 games were started and played. Achievements for five games |
| Disney Game It! Princess Pals (Performance Designed Products, 2006) | `disppal` | Sunplus SPG2xx, encrypted ROM | All 12 games were started and played. Achievements for four games |
| Ditto (Tiger Electronics, 1981), also Tandy Pocket Repeat | `ditto` | TI TMS1700 (a TMS1000 with half the ROM and RAM) | Game 1 was played to its last pattern of 24 steps. Achievements |
| Let's! TV Play Digital Monster Battle Junction (Bandai, 2006) | `dmbtjunc` | Sunplus SPG24x, 24C08 | MAME marks it not working; here the quest, battles and mini games play and its memory chip keeps your progress. The Digivice iC link isn't emulated. Achievements |
| Dance 2000 / Hot 2000 TV Dancing Carpet, SY-2000-04 (Soyin / Jin Bao) | `dnce2000` | NES-compatible chip, PAL, 32 KB program banks | Songs were danced to the end at all three levels; the stepping game plays. Achievements |
| Family Sport 200-in-1, GMP-270CMK2 (Denver / Senca) | `dnv200fs` | Sunplus SPG2xx, 128 MB in eight banks | All 200 games were started and drew properly. Achievements for five games |
| Dora TV Adventure Globe (VTech, 2007) | `doraglob` | Sunplus SPG2xx, 24 keys | All three modes work; three of the seven continent games were finished. The voice-only mode without a TV works too. Achievements |
| Pocket Dream Console, Dora l'exploratrice (Conny / VideoJet, 2013) | `dorapdc` | Sunplus SPG2xx | The four levels and the four small games were started and played. Achievements |
| Dora TV Explorer Phone, Boots's Special Day (VTech, 2006) | `doraphon` | Sunplus SPG2xx, 24 keys, joystick and handset | The adventure was played to its end and all ten games of Quick Play start. Achievements |
| Sudoku: Do You Sudoku? (SDW Games, 2005) | `doyousud` | Sunplus SPG2xx, 24C16 memory on its serial port | MAME marks it not working; here puzzles of all four levels were solved, and saved ones are kept. Achievements |
| Dr. Dunk (Kmart, 1979) | `drdunk` | General Instrument PIC1655A | Games at both skill levels play. Achievements |
| Dream Life (Hasbro, 2005) | `dreamlif` | Sunplus SPG2xx, memory chip on its serial port | The first days were played and are kept. Achievements |
| Dream Life Superstar (Hasbro / Tiger Electronics, 2007) | `dreamlss` | Sunplus SPG2xx, 16 MB, memory chip | The start, the town and its first places were played. Achievements |
| Disney Princess Dress Mania TV (Takara Tomy, Japan) | `dressmtv` | Generalplus GPL16250 (u'nSP 2.0), card reader, 24C16. Its speech is Siren 7; the tables for it are in the chip's own ROM, which isn't dumped, so that one step runs natively | MAME marks it not working; here dressing up with cards, all six lessons and My Room play with speech and music. All 26 dress, 11 arrange and 3 outing cards are read. English option. Achievements |
| Kenshin Dragon Quest: Yomigaerishi Densetsu no Ken (Square Enix / SSD, Japan, 2003) | `drgqst` | SSD 2000 (XaviX), camera, 24C08 | The story's beginning was played: castle, training, field and cave. English option. Achievements |
| Drum Super Star (Senario, 2007) | `drumsups` | Sunplus SPG2xx, five pads | Songs were drummed without a miss at the hard level. Achievements |
| Designer's World (Hasbro / Tiger Electronics, 2005) | `dsgnwrld` | Sunplus SPG2xx, memory chip | Its first turns were played. Achievements |
| Turbo GT 50-in-1 (dreamGEAR) | `dturbogt` | VT09 (the VT369 core), 8 MB | All 50 games were started. Achievements for three |
| Duel Masters: Duel Station (Takara, Japan, 2003) | `duelmast` | SSD 2000 (XaviX), 32 x 32 image sensor over a card slot, 24C04 | MAME marks it not working; here 119 of its 120 cards were read at the first try and duels play. English option. Achievements |
| Dunk 'n Sunk (Kmart, 1979) | `dunksunk` | Rockwell MM76EL | Basketball and submarines, three skill levels. Achievements |
| DVTech Nimbus 176-in-1 | `dvnimbus` | VT369, 16 MB | MAME marks it not working and guesses at a bad dump. The menu hands games 1 to 85 to a second memory chip that isn't dumped, and 14 more sit in a damaged part; the other 77 were started |
| Deluxe Football with Instant Replay (Tiger Electronics, 1980) | `dxfootb` | TI TMS1400 | Games for one and two, scores and replay. Achievements |
| EA Sports Classics: NHL 95 & FIFA Soccer 96 (JAKKS Pacific, Europe, 2004) | `easports` | Sunplus SPG110, 6 MB, 256 KB RAM with a battery | MAME marks it not working; here matches of both games were played with sound. Achievements for both |
| Basketball 2 (Entex, 1980) | `ebaskb2` | TI TMS1100 | One or two players, two levels. Achievements |
| Electronic Baseball (Entex, 1979) | `ebball` | TI TMS1000 | One or two players. Achievements |
| Electronic Baseball 2 (Entex, 1979) | `ebball2` | TI TMS1000 | Nine innings played, one or two players. Achievements |
| Electronic Baseball 3 (Entex, 1980) | `ebball3` | TI TMS1100 | One or two players, two levels. Achievements |
| Black Knight Pinball (Entex, 1982) | `ebknight` | TI TMS1100 | Four skill levels. Achievements |
| Dracula (Epoch, Japan, 1982) | `edracula` | NEC uPD553C, colour VFD | Played through several castle rooms. Achievements |
| Electronic Football (Epoch, Japan, 1980) | `efball` | NEC uPD553C, VFD | One or two players, two levels. Achievements |
| Color Football 4 (Entex, 1980) | `efootb4` | TI TMS1670, VFD digits, 60 LEDs | A field of red and green lamp pairs, one or two players, two levels. Achievements |
| Galaxian 2 (Entex, 1981) | `egalaxn2` | Hitachi HD38820, colour VFD | One player, or two from opposite ends. Achievements |
| Invader From Space (Epoch, 1980) | `einspace` | NEC uPD552C, colour VFD | SELECT, then START. Achievements |
| Electronic Soccer (Entex, 1979) | `esoccer` | TI TMS1000, LEDs | Goals scored. Achievements |
| Space Battle (Entex, 1979) | `esbattle` | TI TMS1000, LEDs | Ships shot down. Achievements |
| Stargate (Entex, 1982) | `estargte` | Hitachi HD38820, colour VFD, COP411L for the sound | Played with sound. Achievements |
| Turtles (Entex, 1982) | `eturtles` | Hitachi HD38820, colour VFD, COP411L for the sound | Played with sound. Achievements |
| Space Invader (Entex, 1980) | `einvader` | TI TMS1100, LEDs | Two levels. Achievements |
| Super Space Invader 2 (Entex, 1982) | `einvader2` | Hitachi HD38800, colour VFD | One player, or two side by side. Achievements |
| e-kara (Takara, 2000) | `ekara` | SSD XaviX, microphone, two LED digits | Starts and asks for a cartridge, as MAME's does. Song cartridges, the digits and singing through the phone's microphone are in but untested: no cartridge dump was at hand. Cartridges' own memory chips aren't connected |
| Elektronika Basketbol IM-55 (199?) | `elbaskb` | KB1013VK1-2, LEDs | One or two players, two levels. Achievements |
| Marx Series 300 Electronic Bowling (1978) | `elecbowl` | TI TMS1100, lamps and LEDs | Whole games for one or two, to a perfect 300. The lane's contacts are replaced by a sweeping aim. MAME's output table is made by hand; three more entries were worked out here. Achievements |
| Electronic Detective (Ideal, 1979) | `elecdet` | TI TMS0980 (MAME's core), LEDs | Cases were solved at all three levels. The key to the answers is on the skin; the original also had paper suspect cards and a manual. Achievements |
| Electronic I.Q. (Conic, 1979) | `eleciq` | TI TMS1000, LEDs | Whole boards solved, two speeds. Achievement |
| e-kara (Europe, includes 3 songs) (Takara, 2002) | `ekarag` | SSD XaviX, microphone, two LED digits | Its songs play, and a voice on the microphone is heard with them (tested with a tone). Song cartridges are in but untested |
| e-kara Pro Headset (US, includes 3 songs) (Takara, 2002) | `ekaraphs` | SSD XaviX, microphone headset | As the European one |
| Pac Man 2 (Entex, 1981, cyan version) | `epacman2` | Hitachi HD38820, colour VFD | One player, two with the far end as the ghosts, or the demo. Achievements |
| Strike Kimeruze! Excite Bowling (Epoch, Japan, 2002) | `epo_bowl` | SSD 2000 (XaviX), camera, 24C04 | Whole games bowled: a finger or two throw keys stand in for the ball. English menus. Achievements |
| Croket! Itada Kinka! Banker Battle!! (Epoch, Japan, 2003) | `epo_crok` | SSD XaviX, infra-red hammer and wristband, 24C04 | MAME marks it not working; here fights, the survival story's start and Speed Hammer run with the hammer. English menus. Achievements |
| Doraemon-goe de Dokan! Wakuwaku Kuukihou!! (Epoch, Japan, 2002) | `epo_dmon` | SSD 2002 (XaviX), light sensor, microphone, 24C02 | Menus and the dinosaur game played with aiming and shouting. English menus |
| Doko Demo Doraemon Nihon Ryokou Game DX: Taikan! Doko Dora Grand Prix! (Epoch, Japan, 2004) | `epo_doka` | SSD 2002 (SuperXaviX) with its half-pixel text mode, battery-backed RAM | Several turns of the board game played. English menus |
| Doraemon: TV de Asobou! Manabou! Chou Nouryoku AIUEO Zukan (Epoch, Japan, 2006) | `epo_dabj` | SSD XaviX 2 with its geometry unit, polygons, timers and speech | MAME marks it not working; here the boards with their 3D pictures and the adventure's start run. English menus |
| Doraemon Taiko AIUEO Zukan (Epoch, Japan, 2010) | `epo_dab2j` | SSD XaviX 2, as above | MAME marks it not working; here drum songs and the word boards were played. English menus. Achievements |
| Doraemon Taikan Take-copter! Sora Tobu Daibouken (Epoch, Japan, 2006) | `epo_dtcj` | SSD XaviX 2, as above, 24C04 | MAME marks it not working; here the story's first flight runs. English menus |
| Takkyuu Yarouze! Excite Ping Pong (Epoch, Japan, 2000) | `epo_epp` | SSD XaviX, infra-red rackets | MAME marks it not working; here whole games are played with the rackets. English menus. Achievements |
| Shamoji de Ping Pong (Epoch, Japan, 2001) | `epo_epps` | SSD XaviX, infra-red rice paddles | MAME marks it not working; here whole games are played with the paddles. English menus. Achievements |
| Takkyuu Yarouze! Excite Ping Pong 2 (Epoch, Japan, 2003) | `epo_epp2` | SSD XaviX, infra-red rackets with a toss key | MAME marks it not working; here whole matches are played. English menus. Achievements |
| Ai-chan ni Chousen! Excite Ping Pong (Epoch, Japan, 2006) | `epo_epp3` | SSD XaviX, infra-red rackets with a toss key | MAME marks it not working; here whole matches are played. English menus. Achievements |
| K.O. Shiyouze! Excite Boxing (Epoch, Japan, 2002) | `epo_ebox` | SSD XaviX, infra-red gloves, kept RAM | MAME marks it not working; here fights are won and lost. English menus. Achievements |
| Shoubu Shiyouze! Excite Stadium DX (Epoch, Japan, 2002) | `epo_esdx` | SSD XaviX, infra-red bat and ball, kept RAM | MAME marks it not working; here Homerun Rush is played and hits measured. Achievements |
| Hanshin Tigers Excite Stadium DX (Epoch, Japan, 2003) | `epo_esht` | SSD XaviX, infra-red bat and ball, kept RAM | MAME marks it not working; here Homerun Rush is played and hits measured. Achievements |
| Black Bass Tsurouze: Excite Fishing (Epoch, Japan, 2001) | `epo_fish` | SSD XaviX, rod with a reel and a swing sensor | Casting and reeling work through whole rounds; no fish landed in the tests yet |
| Dai Mono Tsurouze! Excite Fishing DX (Epoch, Japan, 2003) | `epo_efdx` | SSD XaviX, the same rod, 24C08 | Naming the fisher and the island menus work; the fishing itself isn't tested yet |
| Card Scan! Excite Stage Soccer Nippon Daihyou Team (Epoch, Japan, 2006) | `epo_es2j` | SSD 2000 (XaviX), two pads, card reader | MAME marks it not working; here matches are played and all 90 player cards scan. Achievements for the cards |
| Super Shot! Excite Golf (Epoch, Japan, 2003) | `epo_golf` | SSD 2000 (XaviX), camera, 24C04 | Holes played from tee to cup with a club that swings over the camera. English menus. Achievements |
| Tottoko Hamtaro: Ham-Ham Dai Circus! (Epoch, Japan, 2002) | `epo_hamc` | SSD 2000 (XaviX), camera | The trampoline and the seesaw played with the gloves. Achievements |
| mini-moni. Party! Rhythm de Pyon! (Epoch, Japan, 2003) | `epo_mini` | SSD 2000 (XaviX), camera, 24C08 | MAME marks it not working; here the athletics course and the pom-pom dance are played, by player 1. Achievements |
| Gururin World (Epoch, Japan, 2005) | `epo_guru` | SSD XaviX, pedal crank, battery-backed RAM | The adventure's first stage finished and a second one ridden. English main menu. Achievements |
| Ham-chans Dai Shuugou: Dance Surunoda! Hashirunoda! (Epoch, Japan, 2001) | `epo_hamd` | SSD XaviX, two infra-red shakers | MAME marks it not working; here a song, the running race and the skipping rope are played. English menus. Achievements |
| Hello Kitty: TV de Asobou! Manabou! Card de Omamagoto AIUEO Zukan (Epoch, Japan, 2006) | `epo_kabj` | SSD 2002 (SuperXaviX), 60-key sheet, card reader | MAME marks it not working; here the name entry and the menus work and 105 picture cards are recognised |
| TV Mail PC mail*cot (Epoch, Japan, 2004) | `epo_mail` | SSD XaviX, 69-key keyboard, 24C16 | The set-up, the town map, the room and Mascot Mail work: letters written into new, empty memory mascots (four of the twelve tried) and found there again |
| TV Mahjong Shoudan Taikyoku: 4-nin Uchi (Epoch, Japan, 2003) | `epo_mj` | SSD XaviX, dial and call keys, 24C02 | A match played as far as South 4. Achievements |
| mini-moni. Stage! Dance Dapyon! (Epoch, Japan, 2002) | `epo_mms` | SSD XaviX, dance mat for two, 24C02 | The dance played with its score. Achievements |
| mini-moni. Stage! Dance Dapyon! Plus (Epoch, Japan, 2003) | `epo_mmsp` | SSD XaviX, dance mat for two, 24C02 | The dance and the race through town played. Achievements |
| Home Run Datouze! Excite Stadium (Epoch, Japan, 2000) | `epo_stad` | SSD XaviX, infra-red bat | MAME marks it not working; here the home run derby is played. English menus. Achievements |
| Goal Kimeruze! Excite Striker (Epoch, Japan, 2001) | `epo_strk` | SSD XaviX, infra-red kick sensors | MAME marks it not working; here the V Goal Challenge is played, goals and all. Achievements |
| Ace Kimeruze! Excite Tennis (Epoch, Japan, 2002) | `epo_tenn` | SSD XaviX, infra-red rackets | A match played into its second game. English menus. Achievements |
| Minna no Tetris (Epoch, Japan, 2007) | `epo_tetr` | SunPlus SPG24x, 24C02 | Nine lines cleared in a game. English menus. Achievements |
| Excite Sports Tennis x Fitness (Epoch, Japan, 2004) | `epo_tfit` | SSD 2002 (SuperXaviX), infra-red rackets, 24C04 | MAME marks it not working; here two tennis matches are played. English main menu. Achievements |
| Tokyo Friend Park II (Epoch, Japan, 2003) | `epo_tfp2` | SSD XaviX, foot mat, 24C08 | Wall Crash played, and the start of the next game. English menus. Achievements |
| Tokyo Friend Park II Special! (Epoch, Japan, 2005) | `epo_tp2s` | SSD XaviX, two foot mats, battery-backed RAM | Wall Crash played, and the start of the next game. English menus. Achievements |
| Tokyo Friend Park II Perfect! Mezase! Grand Slam!! (Epoch, Japan, 2007) | `epo_tp2p` | SSD XaviX, foot mat, battery-backed RAM | Wall Crash played, and the start of the next game. English menus. Achievements |
| Tomy evio (Japan, 2003) | `evio` | SSD XaviX, two bow sensors, song cartridges, kept RAM | MAME marks it not working; here a song was played with the bow to its rank. English menus. Achievements |
| Konami Kenshinkeikaku TV (for e-walkeylife2) (Japan, 2006) | `ewalk2tv` | Hudson / Konami POEMS chip (Tensilica Xtensa), 320x224, 32 voices, a serial link to a pedometer | MAME marks it not working; here every item of its menu opens, with sound, and a stand-in pedometer counts steps. English menus |
| Konami Soukai Golf Champ (Japan, 2004) | `poemgolf` | Hudson / Konami POEMS chip (Tensilica Xtensa), 320x224, 32 voices, 24C08, three light barriers under the club | MAME marks it not working; here a round plays, with the club swung by a finger or the phone |
| Konami Marimba Tengoku (Japan, 2005) | `marimba` | Hudson / Konami POEMS chip (Tensilica Xtensa), 320x224, 32 voices, 24C08, five bars | MAME marks it not working; here its songs play, with sound |
| Bandai Dragon Ball Z: Scouter Battle Taikan Kamehameha: Ora to Omee to Scouter (Japan, 2007) | `dbzscout` | LSI Logic / Koto ZEVIO (ARM926) with 3D graphics, 320x240, a 32x32 infrared camera on its serial line | MAME can't run it yet; here the story, the menus and the fights play |
| Bandai Dragon Ball Z x One Piece: Battle Taikan Gum-Gum no Kamehameha: Omee no Koe de Ora o Yobu (Japan, 2008) | `dbzonep` | the same, with a 24C16 | MAME can't run it yet; here the lessons and the first fights play |
| Happinet Fuwatcho Uncho Fuwa Fuwa (lavender) (Japan, 2021) | `flufflav` | GeneralPlus GPL951xx (u'nSP 2.0), 128x128, a clock, 4 MB SPI flash, a microphone | MAME can't run it yet; the pet is kept, and hears its name |
| Basic Fun Fix It Felix Jr. Mini Arcade (USA, 2017) | `fixitflx` | GeneralPlus GPL951xx (u'nSP 2.0), 320x240, 2 MB SPI flash | plays |
| Ideal Flash (USA, 1980) | `flash` | PIC1655A, eight lamps and two digits | plays |
| FC Pocket 600 in 1 (2016) | `fcpocket` | VT32, two 32 MB halves on a switch | both lists open; only some games tried |
| Orb Gaming Finger Dancing (201?) | `fingerd` | VT32 with 32x32 sprites, 16-colour tiles and two ADPCM players | MAME marks it not working; here its songs, arrows and scores work |
| Tiger Electronics Finger Bowl (USA, 1981) | `fingbowl` | TMS1100, three digits, sixteen pads | plays |
| Epoch TV Globe (Japan, 2009) | `eptvglob` | LSI Logic / Koto ZEVIO (ARM926), 480x360, 3D graphics, 64 voices, 128 MB of NAND flash, a pen that reads printed dots and a globe with an angle sensor | MAME marks it not working; here all 14 channels open and the quiz and both games play. A globe on the screen to turn and touch. English menus, names and facts |
| Excite Sports Wireless Interactive TV Game 48-in-1 (200?) | `exsprt48` | VT1682, NTSC, 32 MB, two pads | The whole menu seen, and its baseball played with sound |
| Fonas 2 Player Baseball (1979) | `f2pbball` | TI TMS1000, LEDs | A whole game of nine innings against the machine. Achievements |
| Fonas 3 in 1: Football, Basketball, Soccer (1979) | `f3in1` | TI TMS1100, LEDs in two brightnesses | Points scored in all three sports. Achievements |
| F5 Handheld Game Console 620-in-1 (China, 202?) | `f5_620` | VT369 family, 16 MB with two data lines swapped | MAME marks it not working; here 36 of 36 games tried started |
| Sega Toys Rilu Rilu Fairilu Camera (Japan, 2016) | `fairicam` | GeneralPlus GP327902 on the GPL32 ARM core: SPI flash (kept), 3 x 3 touch panel, hardware divider, camera fed from the phone's | Only a placeholder in MAME; here the menus, the fairy search, the camera and the key slots run with sound. English menus |
| Family Pocket 638-in-1 (China, 2017) | `fapocket` | VT32 family, four banks of 16 MB, a switch | 36 of 37 games tried started |
| Columbus Circle FC Compact 88-in-1 (CC-SFFC-WT) (Japan, 201?) | `fccomp88` | VT02/03, two pads | 22 of 22 games tried started |
| All-Star Kansha-sai Chou Gouka! Quiz Ketteiban: Akasaka 5-choume Taikan Studio (Epoch, Japan, 2004) | `epo_quiz` | SSD XaviX, four stations of four pads, battery-backed RAM | The opening and the first question answered; needs Japanese |
| Super Dash Ball (Epoch, Japan, 2004) | `epo_sdb` | SSD 2000 (XaviX), two trackballs, battery-backed RAM | Adventure Ball's first course ridden for a minute. Achievements |
| Ryo Ishikawa Excite Golf (Epoch, Japan, 2010) | `epo_rgfj` | SSD 2002 (SuperXaviX), camera, 24C08 | Tee shots at three strengths on the first hole; no hole finished in the tests yet |
| Hello Kitty Piano PC (Epoch, Japan, 2008) | `epo_ntpj` | SSD 2002 (SuperXaviX), 64-key keyboard, piano, mouse, 24C64 | MAME marks it not working; here the desktop, the mouse, the piano and the lessons work. The dump has known bad bytes |
| Sasuke & Kinniku Battle!! Sportsman No. 1 Ketteisen (Epoch, Japan, 2006) | `epo_sskj` | XaviX 2 (SSD 2002-2003), foot mat and bar, 24C04 | MAME marks it not working; here the menus and the first obstacle of the first course are played |
| Kyuukyoku! Muscle Stadium! Sasuke Kanzen Seiha (Epoch, Japan, 2008) | `epo_ssk2` | XaviX 2 (SSD 2002-2003), foot mat and bar, 24C04 | MAME marks it not working; here the menus and the first obstacle of the first course are played |
| TV de Asobou! Manabou! Pooh-san to Issho: ABC AIUEO Zukan (Epoch, Japan, 2007) | `epo_pabj` | XaviX 2 (SSD 2002-2003), 66-square touch book | MAME marks it not working; here the name entry, the menus and the kana, English and number boards work |
| Digital Pocket Hand Held System 20-in-1, model 8213 | `dphh8213` | Sitronix ST2302U, ST7735 LCD, 2 MB flash, a menu chip | MAME marks it not working; here the chip that guards the menu answers, and all 20 games were started. Achievements for six games |
| Digital Pocket Hand Held System 230-in-1, model 8630 | `dphh8630` | Sitronix ST2302U, ST7735 LCD, SPI flash | All 105 different games were started. Achievements for seven games |
| Digital Pocket Hand Held System 268-in-1, model 8633 | `dphh8633` | Sitronix ST2302U, ST7735 LCD, SPI flash | MAME marks it not working; here all 163 different games were started. Achievements for six games |
| Digital Pocket Hand Held System 268-in-1, model 8661 (2016) | `dphh8661` | Sitronix ST2302U at 24 MHz, ST7735 LCD, SPI flash | MAME marks it not working; here the menu and the games tried play. Achievements for six games |
| Dance Mat 4 Games in 1, Mix Party 3 / Dance Mix 3 (Venom) | `dancmix3` | SH6578 PAL (the VT369 core) with a repeating scanline timer and readable DMA registers | MAME marks it not working; here all four games play: Family Party, Mouse Killer, Turtle Mania and Line-Up Chess. No music: a second chip held it and was never dumped. Achievements for three games |
| DataMan (Texas Instruments, 1977) | `dataman` | TI TMS1980 (9-bit words, own instruction decoder), 9 x 8 vacuum display | Sums, Electro Flash, Wipe Out, Number Guesser, Force Out and the memory bank. No sound (the real one has none). Achievements for Electro Flash |
| Double Dance Mania - Techno Light Edition (Senario, 2006) | `dbdancem` | VT03 (the VT369 core), two mats | All nine games: three dances and six arcade games. Achievements for eight |
| Double Dance Mania: Mega 12 (Senario, 2007) | `ddmmeg12` | Sunplus SPG2xx, two eight-arrow mats | Dances, four athletics events and four arcade games. Achievements for six of the games |
| Double Dance Mania: Supreme (Senario, 2007) | `ddmsup` | Sunplus SPG2xx, two eight-arrow mats | Arcade and free play. Achievements |
| 16-bit TV Dance Pad with 15 songs / Dance Dance Party Mix (DDR Game) | `ddr33v` | Sunplus SPG2xx | Fitness and arcade modes. Achievements |
| Dance Dance Revolution Disney Mix (Majesco, 2006) | `ddrdismx` | VT03 (the VT369 core) | Arcade mode through its three stages, and free play. Achievements |
| Dance Dance Revolution Family Mat (Takara, 2001, Japan) | `ddrfammt` | SSD XaviX | Songs, calorie counter, one or two mats. The add-on song cartridges aren't supported yet. Achievements |
| Dance Dance Revolution Strawberry Shortcake (Majesco, 2006) | `ddrstraw` | VT03 (the VT369 core) | Arcade mode through its three stages, and free play. Achievements |
| Decathlon (Advance Bright) | `decathln` | Sunplus SPG2xx | Championship, free mode and two players. Achievements for the championship points |
| Conic Electronic Multisport (1979) | `cmsport` | TI TMS1000 | Basketball, soccer and ice hockey on 33 LEDs; your player is drawn brighter. Achievements for the score |
| Conic Electronic Basketball (1979) | `cnbaskb` | TI TMS1000 | 30 LEDs and the clock / score digits. Achievements for the score |
| Conic Electronic Football (1979) | `cnfball` | TI TMS1000 with a DS8874 shift register | 9 x 3 field and seven digits. Achievements for the score |
| Conic Electronic Football II (1979) | `cnfball2` | TI TMS1100 (output table from MAME's dump) | Nine digits that double as the field; run and pass. Achievements for the score |
| Code Name: Sector (Parker Brothers, 1977) | `cnsector` | TI TMS0970 (own TMS1000 core with the 0970's instruction and segment PLAs) | Digits, compass and every key of the console, including SUB FINDER and TEACH MODE. No sound (the real one has none). Achievements |
| Comp IV (Milton Bradley, 1977) | `comp4` | TI TMC0904 (TMS0970) | Lamps and keypad. No sound (the real one has none). Achievements |
| Who Wants to Be a Millionaire? (Character Options, 2008) | `comil` | Sunplus SPG24x (the SPG2xx core) | Plays through to the million with sound; answer keys, lifelines and walk away. Achievements |
| ColecoVision Flashback (AtGames, 2014) | `colecofl` | AtGames Titan 1.0C, worked out from the console's own firmware: two ARM cores (DidjDroid's interpreter) with their own SRAM, mailboxes and interrupt controllers, frame buffer with page flips, sound DMA, keypad matrix | Runs the firmware itself: shell, menu and AtGames' ColecoVision emulator with all 60 games (each one started; MAME doesn't run it). One controller so far. Save states. Achievements for Frenzy, Threshold and Cosmic Avenger |
| NEC PC-9801 (NEC, 1982) | `pc9801` | NP2kai (the Neko Project II family; IA-32 core running as a V30-class PC-9801VM), the real 1982 BIOS with N88-BASIC(86) built from MAME's IPL chips, font from its character and kanji ROMs | Boots into N88-BASIC(86) with no disk; floppies (.d88 .fdi .hdm .fdd .nfd .dup .xdf, or a .zip of them) boot from the drive menu, two drives, hard disk images (.hdi .nhd .thd, or a blank 40 MB one); the PC-9801-26K FM board with its ROM; keyboard, mouse, save states, CPU speed. Skin after a photo of the real one with its twin 8" drive box |
| NEC PC-9821 (NEC, 1992) | `pc9821` | NP2kai: i486DX / Pentium, PEGC 256 colours, PC-9801-86 sound, 13 MB | As the PC-9801, for later DOS games and Windows 3.1 / 95; without MAME's bios.rom / itf.rom NP2kai's own compatible BIOS is used |
| Fujitsu FM TOWNS (Fujitsu, 1989) | `fmtowns` | Tsugaru by CaptainYS (386 / 486, YM2612, RF5C68, CD-ROM, sprites), a library of its own for 64-bit phones; the FreeTOWNS project's compatible ROMs are built in | Starts without any ROM files (those free ROMs are not Fujitsu's and don't run everything; the real ones are used when imported). CDs (.chd, .iso, or a .zip of .cue and .bin; CD music), two floppy drives (.d77 .d88 .rdd .hdm, blank formatted disks for saves), a hard disk image, mouse, two- or six-button pad, JIS keyboard, save states, CPU speed, memory and model. Skin after the 1989 grey tower, upright or sideways |
| BeOS 5 on a Pentium PC (Be Inc., 2000) | - | 86Box (Pentium MMX with its dynamic recompiler, i440FX, Matrox Millennium, ES1371, IDE), cut down to one board and built as a library of its own for 64-bit phones; SeaBIOS (free) is built in | No BIOS files needed. The user's BeOS CD image (.iso .img .bin, or a .zip, also in parts) becomes the hard disk: the Intel volume is found on the disc, also in flat copies of its several sessions that no longer start, and grown to 2 GB. Starts to the desktop at 800x600 in 16-bit colour with sound; touch works directly on the desktop (the pointer is steered to the finger); picked .zip files are unpacked by BeOS itself into its Games folder; CD images, keyboard, mouse, gamepad, processor speed and memory. Nerdkill and BePatience tested. No save states, no network. Skin: a drawn beige PC |
| 400 Home Computer (Atari) | `a400`, `a400pal` | Atari800 (6502B, ANTIC, CTIA/GTIA, POKEY), 48 KB | Real OS rev. B (NTSC) / rev. A (PAL): Memo Pad; loads disks, programs, cartridges and tapes; optional BASIC cartridge |
| 130XE Home Computer (Atari) | `a130xe` | Atari800, 128 KB banked RAM | BASIC built in; loads disks, programs, cartridges and tapes |
| PC 7300 / 3B1 Desktop (AT&T UNIX PC) | `3b1` | Motorola 68010 + MMU, 720x348 bitmap, WD2797 floppy, WD2010 hard disk, keyboard + mouse (FreeBee) | Installs the 3.51 Foundation set from floppies onto the emulated 64 MB hard disk, boots from it to the window manager; mouse and full keyboard |
| Egg Pet - Ocean (original) | `oceanpet` | Built in (no ROM) | PocketPlug's own sea pet in the spirit of the 1998 ocean egg; real time, classic or gentle mode |
| Egg Pet - Angel (1997 angel virtual pet) | `tamaang` | Epson E0C6S48 (+1 MHz OSC3) | Matches MAME segment-for-segment over 10 min (intro, clock, hatching); shake sensor; lives in real time |


## English translations

Some games in other languages can be played in English: open the menu in the game and choose *Translate to English*. The translations are made by AI and may contain mistakes. They are drawn over the picture while you play, so the ROM isn't changed and voices stay as they are. So far: Bistro Kids and Computer Mah-jong Yakuman (its text line, with every hand name). Kenshin Dragon Quest, Duel Station and Dress Mania TV have speeches and menus in English; Excite Bowling, Croket! Banker Battle and the five Doraemon games by Epoch their menus only. To correct or add one, see `app/src/main/assets/translations/` (one line per caption; the format is described in `app/src/main/cpp/common/translate.h`).

## Required files

What each machine needs, with the checksums PocketPlug checks on import. A MAME set
`.zip` / `.7z` or the bare file all work.

| Machine | MAME set | File | Size | CRC32 |
|---|---|---|---|---|
| Retro Dance Mat | `110dance` | `110songdancemat.bin` | 32 MB (33,554,432 bytes) | `cd668e41` |
| 1292 / 1392 APVS and the VC 4000 family | `1292apvs`, `1392apvs` and the 22 VC 4000 family sets | No system ROM; cartridge dumps (up to 6 KB each) or MAME's `vc4000` software-list zip | - | Known carts get titles |
| Egg Pet - Generation 1 | `tama` | `tama.bin` | 12 KB (12,288 bytes) | `5c864cb1` |
| Egg Pet - Angel | `tamaang` | `tamaang.bin` | 16 KB (16,384 bytes) | `87bcb59f` |
| Egg Pet - Ocean (original) | - | Nothing (built in) | - | - |
| 168-in-1 Game Phone Case | `168pcase` | `25q32.u7` | 4 MB (4,194,304 bytes) | `98e8e97a` |
| 36-in-1 Classic Games Phone Case | `36pcase` | `25q16.ic3` | 2 MB (2,097,152 bytes) | `a8edb73e` |
| | | `internal.bin` | 4 KB (4,096 bytes) | `da5850f0` |
| | | `serial-rom.bin` | 256 bytes | `877fb90b` |
| 240-in-1 Mini Arcade | `240in1ar` | `mw-106-2g.u3` | 128 MB (134,217,728 bytes) | `c46d2ca9` |
| A6Plus Mini Arcade | `a6plus` | `w25q64jv.u3` | 8 MB (8,388,608 bytes) | `c62f9570` |
| | | `a6plus.chd` (the SD card, imported on its own) | about 95 MB (CHD v5) | data SHA1 `ce8fb234` |
| 265-in-1 Handheld | `265games` | `265games.bin` | 256 MB (268,435,456 bytes) | `761c92cb` |
| Big Board (and 5.25", MK-82) | `bigboard`, `bigboard5`, `mk82` | `bigboard.u67`, `bigboard.u73` | 2,048 / 2,048 bytes | `5a85a228`, `10bf0d81` |
| Moj mikro Slovenija | `mojmikro` | `mikro-s.u67`, `mmschar-yu.u73` | 2,048 / 2,048 bytes | `56a329a8`, `ebcc72d3` |
| Xerox 820 | `x820` | `x820v20.u64`, `x820v20.u63`, `x820.u92` | 2,048 each | `2fc227e2`, `bc11f834`, `b823fa98` |
| Big Board II | `bigbord2` | `bigbrdii.u85`, `8002.u52` | 4,096 / 2,048 bytes | `c588189e`, `fdd6eb13` |
| NGEN CP-001 Workstation | `ngen` | `72-00414_80186_cpu.bin` | 4 KB (4,096 bytes) | `e1387a03` |
| | | `72-00415_80186_cpu.bin` | 4 KB (4,096 bytes) | `a6dde7d9` |
| | | `72-00422_10mb_disk.bin` | 4 KB (4,096 bytes) | `f5b046b6` |
| | | Plus your own BTOS / CTOS system floppies (`.imd` ImageDisk, or raw `.img`), inserted from the disk menu | - | - |
| 4004 Nixie Clock | `4004clk` | `clock.u30` to `clock.u45` (16 files) | 256 bytes each | `3d8608a5` ... `a8d419ef` (checked one by one) |
| 500-in-1 Handheld Game | `500in1hh` | `500in1.bin` | 16 MB (16,777,216 bytes) | `50f44c1a` |
| Joystick88 | `88in1joy` | `88in1joystick.bin` | 4 MB (4,194,304 bytes) | `86b8d819` |
| BittBoy Mini FC 300 in 1 | `bittboy` | `bittboy_flash_read_s29gl256n-tf-v2.bin` | 32 MB | `24c802d7` |
| BaoBaoLong 339-in-1 | `bl339` | `s29gl128n10tfi01.u3` | 16 MB | `291cbd8c` |
| Mephisto Academy | `academy` | `academy_engl.16k`, `academy_engl.32k` | 32 KB each | `ebda6674`, `a967922b` |
| | | `hd44780_a00.bin` (from MAME's `hd44780` zip) | 4 KB (4,096 bytes) | `e459877c` |
| Mephisto Almeria 32 Bit | `alm32` | `alm32.bin` + `hd44780_a00.bin` | 128 KB (131,072 bytes) | `38f4b305` |
| Mephisto Berlin 68000 (v0.03 / v0.02) | `berl16`, `berl16a` | `berlin_68000_even.bin` + `berlin_68000_odd_b003.bin` / `_b002.bin` + `hd44780_a00.bin` | 64 KB each | `31337f15`, `cc146819` / `513a95f2` |
| Mephisto Berlin Professional (+ London) | `berlinp`, `berlinpl` | `berlin_020_v400.u2` / `berlin_020_london.u2` + `hd44780_a00.bin` | 256 KB (262,144 bytes) | `82fbaf6e` / `d75e170f` |
| Novag Beluga | `beluga` | `novag_903_31y0rm59p.u1`, `nvip.svg` | 16 KB / 36,256 bytes | `16fc6bfc`, `3373e0d5` |
| Mephisto Almeria 16 Bit | `alm16` | `almeria_16bit_v0.13_even`, `..._odd` + `hd44780_a00.bin` | 64 KB each | `ee5b6ec4`, `d0be4ee4` |
| Mephisto Almeria 16 Bit (v0.121) | `alm16a` | `almeria_16bit_v0.121_even`, `..._odd` + `hd44780_a00.bin` | 64 KB each | `3ab8fd3b`, `436c1d85` |
| Chibi Pachi: Alien Fever | `alienfev` | `alienfev.bin` | 12 KB (12,288 bytes) | `e561599c` |
| AtGames 40 Bonus Games in 1 | `atgame40` | `40bonusgamesin1.bin` | 16 MB | `4eba6e83` |
| Survival Fight | `banmrid` | `b75909a.u10` | 4 MB | `b439e06e` |
| Bread Hero Laptop | `bananlap` | `orange_gpr25l64.u3` | 8 MB | `46441cd5` |
| Bread Hero Colour Laptop Smart | `bananlapa` | `yellow_mx25l6406e.u1` | 8 MB | `2bc14be1` |
| Wonderful Dream Laptop | `bandslap` | `gpr25l64.u3` | 8 MB | `659f1b0f` |
| Wonderful Sweet Laptop | `bandplap` | `gpr25l64.u3` | 8 MB | `f85c388d` |
| Robot Cat Learning Laptop | `bandolap` | `gpr25l64.u3` | 8 MB | `d9b1cb41` |
| AtGames SMS / GG plug & play | `atgsms` | `atgames_sms.u5` | 4 MB | `bf23cd7d` |
| Arcade Genius | `arcadege` | `tc58nvg0s3eta00.u3` | 132 MB | `9b4db25e` |
| Gizmondo | `gizmondo` | `fboot.bin` (MAME set), `install.bin` (official firmware update 1.2.0015 / 1.3.0018) | 2 KB / 39,626,346 bytes | `28887c29`, `25ceecd1` |
| Tapwave Zodiac | `zodiac` | `zodiac_1.1_update.prc` (Tapwave's official 1.1 ROM update) | 4,981,855 bytes | `1ef2d2b9` |
| Mattel HyperScan | `hyperscan` | `hyperscan.bin` (BIOS), `spg290.bin` (SPG290 internal ROM) | 1,048,576 / 32,768 bytes | `ce346a14` / `41aad748` |
| Bratz Life | `bratzlfe` | `bratzlife_32mb.bin` | 33,554,432 bytes | `fbbd670d` |
| Bally Astrocade BIOS | `astrocde` / `astrocdl` / `astrocdw` | `astro.bin` / `ballyhlc.bin` / `bioswhit.bin` | 8 KB | `ebc77f3a` / `d7c517ba` / `6eb53e79` |
| Alien Attack | `alnattck` | `hd38800a25`, `alnattck.svg` | 4,352 / 564,266 bytes | `18b50869`, `386bf327` |
| Basketball | `bambball` | `hd38750a08`, `bambball.svg` | 2,176 / 281,982 bytes | `907fef18`, `df113d8a` |
| Knock-Em Out Boxing | `bmboxing` | `hd38750a07`, `bmboxing.svg` | 2,176 / 257,149 bytes | `7f33e259`, `f8d38287` |
| Kick The Goal Soccer | `bmsoccer` | `d552c_043`, `bmsoccer.svg` | 1,024 / 273,809 bytes | `10c2a4ea`, `e9e29724` |
| Safari | `bmsafari` | `d552c_049`, `bmsafari.svg` | 1,024 / 275,393 bytes | `82fa3cbe`, `a6a91b41` |
| Alien Chase | `alnchase` | `d553c_258`, `alnchase.svg` | 2,048 / 576,555 bytes | `c5284ff5`, `b2c1734b` |
| Alphie | `alphie` | `us4280809`, `tms1000_common2_micro.pla` | 1,024 / 867 bytes | `f8f14013`, `d33da3cf` |
| Chroma-Chime | `cchime` | `mp0027a.n1`, `tms1000_common2_micro.pla`, `tms1000_cchime_output.pla` | 1,024 / 867 / 365 bytes | `8b5e2c4d`, `d33da3cf`, `75d68c56` |
| Burger Time (Bandai) | `bbtime` | `hd38820a65`, `bbtime.svg` | 4,352 / 461,598 bytes | `33611faf`, `297f30de` |
| Pengo (Bandai) | `bpengo` | `hd38820a63`, `bpengo.svg` | 4,352 / 565,069 bytes | `ebd6bc64`, `29ad1525` |
| Crazy Climber (Bandai) | `bcclimbr` | `d553c_170`, `bcclimbr.svg` | 2,048 / 219,983 bytes | `fc2eabdb`, `776a80ad` |
| Dokodemo Dorayaki Doraemon | `bdoramon` | `hd38800b43`, `bdoramon.svg` | 4,352 / 624,751 bytes | `9387ca42`, `fc6ae4e4` |
| Frisky Tom (Bandai) | `bfriskyt` | `hd38800a77`, `bfriskyt.svg` | 4,352 / 413,553 bytes | `a2445c4f`, `8c7e96f9` |
| Galaxian (Bandai) | `bgalaxn` | `d553c_103`, `bgalaxn.svg` | 2,048 / 153,620 bytes | `a6330519`, `6ef7249d` |
| Ultraman Monster Battle | `bultrman` | `hd38800b52`, `bultrman.svg` | 4,352 / 405,725 bytes | `88d372dc`, `dfbe1dd2` |
| Zaxxon (Bandai) | `bzaxxon` | `hd38800b19`, `bzaxxon.svg` | 4,352 / 521,091 bytes | `4fecb80d`, `3df4c10b` |
| Donkey Kong (Coleco) | `cdkong` | `hd38820a45`, `cdkong.svg` | 4,352 / 359,187 bytes | `196b8070`, `cc9f4e32` |
| Code Lyoko 25-in-1 | `cdlyoko` | `clg001z.u2` | 16 MB (16,777,216 bytes) | `1e73b910` |
| Challenge Gear | `chalgear` | `ms040501.ic2` (`ms040402.ic2` optional) | 512 KB each (524,288 bytes) | `fe8918ca`, `25aa24b2` |
| Frogger (Coleco) | `cfrogger` | `m58846-701p`, `cfrogger.svg` | 4,096 / 786,254 bytes | `ba52a242`, `1d63f0ad` |
| Galaxian (Coleco) | `cgalaxn` | `hd38800a70`, `cgalaxn.svg` | 4,352 / 712,225 bytes | `a4c5ed1d`, `c351da8e` |
| Gunfighter (Bandai) | `bgunf` | `d553c_084`, `bgunf.svg` | 2,048 / 140,908 bytes | `a924ba9b`, `6bbeb80b` |
| System Control Car: Cheetah | `bcheetah` | `mp0915`, `tms1000_common2_micro.pla`, `tms1000_bcheetah_output.pla` | 1,024 / 867 / 365 bytes | `2968c81e`, `d33da3cf`, `cc6d1ecd` |
| Big Trak | `bigtrak` | `mp3301a`, `tms1000_common4_micro.pla`, `tms1000_bigtrak_output.pla` | 1,024 / 867 / 365 bytes | `1351bcdd`, `80912d0a`, `63be45f6` |
| Electronic Battleship 4750A | `bship` | `mp3201`, `tms1000_common1_micro.pla`, `tms1000_bship_output.pla` | 1,024 / 867 / 365 bytes | `bf6104a6`, `4becec19`, `ea0570b0` |
| Electronic Battleship 4750B | `bshipb` | `mp3208`, `tms1000_common1_micro.pla` (bship zip), `tms1000_bshipb_output.pla` | 1,024 / 867 / 365 bytes | `982fa720`, `4becec19`, `74a9a244` |
| Electronic Battleship 4750G | `bshipg` | `cop420-jwe_n` | 1,024 bytes | `5ea8111a` |
| Bridge Companion | `bbcbc` | `br_4_1.ic3`, `br_4_2.ic4` (plus your cartridge dumps, MAME software list `bbcbc`) | 8,192 / 8,192 bytes | `7c880d75`, `16a33aef` |
| Advanced Pico BEENA | `beena` | `9h0-0008.bios.ic1`, `9h0-0008.midipcm.ic1` (plus your cartridge dumps, MAME software list `sega_beena_cart`) | 131,072 / 32,768 bytes | `5471aaf8`, `ed336d29` |
| Beijue 220-in-1 handheld | `beijuehh` | `beijeu.bin` | 134,217,728 bytes | `e7b968af` |
| BornKid 100-in-1 handheld | `bornkidh` | `sunplus.u3` | 67,108,864 bytes | `c4da9d0b` |
| Basic Fun mini arcades | `bfmpac`, `bfgalaga`, `bfdigdug` | `gpl951.bin` + `mspacman_25q80_c84014.bin` / `arcadeclassicsgalaga_25q80csig_c84014.bin` / `arcadeclassicsdigdug_25q80csig_c84014.bin` | 8,192 + 1,048,576 bytes | `2872d489` + `c0c3f8ce` / `69982c9d` / `4030bc46` |
| 218-in-1 handheld | `bkid218` | `internal.rom` + `218n1_25q64csig_c84017.bin` | 8,192 + 8,388,608 bytes | `ea119561` + `94f35dbd` |
| Karaoke Ranking Party | `bkrankp` | `unit_mx25l3206e_c22016.bin` | 4,194,304 bytes | `7efad116` |
| Basic Fun mini arcades | `bfpacman` | `gpl951.bin` + `basicfunpacman_25q80_c84014.bin` | 8,192 + 1,048,576 bytes | `2872d489` + `dd39fc64` |
| Basic Fun mini arcades | `bfspyhnt`, `bftetris` | `gpl951.bin` + `arcadeclassicsspyhunter_md25q16csig_c84015.bin` / `arcadeclassicstetris_25q16ct_c84015.bin` | 8,192 + 2,097,152 bytes | `2872d489` + `1f1eaabd` / `a97e1bab` |
| Bingo Bear talking puppet | `bbear` | `e7cl04n2l`, `tms1100_common1_micro.pla`, `tms1100_bbear_output.pla`, `cm62056`, `cm62057` | 2,048 / 867 / 365 / 16,384 / 16,384 bytes | `e2e4ff07`, `62445fc9`, `5a0b8e88`, `550b40d1`, `383a8a9a` |
| Amaze-A-Tron | `amaztron` | `mp3405`, `tms1100_common3_micro.pla`, `tms1100_amaztron_output.pla` | 2,048 / 867 / 365 bytes | `9cbc0009`, `03574895`, `f3875384` |
| Arcade Mania | `arcmania` | `m34078a`, `tms1100_common1_micro.pla`, `tms1100_arcmania_output.pla` | 2,048 / 867 / 365 bytes | `90ea0087`, `62445fc9`, `a1517b15` |
| Arrange Ball | `arrball` | `mp0166`, `tms1000_common2_micro.pla`, `tms1000_arrball_output.pla` | 1,024 / 867 / 365 bytes | `a78694db`, `d33da3cf`, `ffc206fb` |
| Blast It | `blastit` | `mp0230`, `tms1000_common2_micro.pla`, `tms1000_blastit_output.pla` | 1,024 / 867 / 365 bytes | `1eb5f473`, `d33da3cf`, `fa8081df` |
| Bank Shot | `bankshot` | `mp7313`, `tms1100_common1_micro.pla`, `tms1400_bankshot_output.pla` | 4,096 / 867 / 557 bytes | `7a5016a9`, `62445fc9`, `7539283b` |
| Astro Command | `astrocmd` | `d553c_202.s01`, `astrocmd.svg` | 2,048 / 335,380 bytes | `b4b34883`, `950af2c4` |
| Ataka asteroidov | `atakaast` | `im-53.bin` (= `mc-25` from the `gnw_mmouse` zip), `atakaast.svg` | 1,856 / 105,570 bytes | `cb820c32`, `3d79aacc` |
| Autoslalom | `auslalom` | `im-23.bin`, `auslalom.svg` | 1,856 / 117,520 bytes | `3b6e726f`, `2f90fd4c` |
| Brick Game 96-in-1 | `brke23p2` | `brke23p2.bin`, `e23plusmarkii96in1.srom`, `brke23p2.svg` | 4,096 / 640 / 160,500 bytes | `8045fac4`, `591a8a21`, `9edf8aab` |
| Auto Race | `autorace` | `b6000ca` | 512 bytes | `a112c928` |
| Mephisto Amsterdam | `amsterd` | `amsterda-u.bin`, `amsterda-l.bin` | 32 KB each | `0a75514e`, `6e17d8fa` |
| Mephisto B&P module (set 1) | `bup` | `bup_1.bin`, `bup_2.bin` | 16 KB each | `e1e9625a`, `6db30b80` |
| Mephisto B&P module (set 2) | `bupa` | `bupa_1.bin` (bup's `bup_1.bin`), `bupa_2.bin` | 16 KB each | `e1e9625a`, `708338ea` |
| Mephisto B&P module (set 3) | `bupb` | `a1`, `b1` | 16 KB each | `99c6293d`, `b446c9be` |
| Mephisto B&P module (prototype) | `bupp` | `8-b_18.1.85` (bup's `bup_1.bin`), `c-f_18.1.85` | 16 KB each | `e1e9625a`, `8f59ba3f` |
| Mephisto B&P module (2025) | `bup25` | `bup_v25.2-1.bin`, `bup_v25.2-2.bin` | 16 KB each | `f9e688b6`, `0db90894` |
| ARB V2 | `arbv2` | `sargon_4.0` | 64 KB | `c519c9e8` |
| Novag Accord | `accord` | `novag_875_31x0b87p` | 4 KB (4,096 bytes) | `4d77b7db` |
| AVR-Max (and Schachzwerg) | `avrmax`, `avrmaxg` | `elektor_081101-41.ic1` / `elektor_081101-41_d.ic1` | 8 KB | `86d2a654` / `18ec7a56` |
| Backgammon Challenger | `backgamc` | `cn19255n_101-32012` | 4 KB | `0a8a19b7` |
| Boris (rev. 01) | `boris` | `007-7020-01_c10617`, `007-7021-01_c10618` | 2 KB x 2 | `dadf1693`, `89b10faa` |
| Boris (rev. 00) | `borisa` | `007-7020-00_c10502`, `007-7021-00_c10503` | 2 KB x 2 | `18182870`, `4185d183` |
| Boris Diplomat | `borisdpl` | `007-7024-00_7847.u8` | 2 KB | `e20bac03` |
| Brain Baffler | `brainbaf` | `mm95_b9000-12`, `mm78la_brainbaf_output.pla` | 2 KB / 605 bytes | `f7a4829c`, `4fae532f` |
| Bridge Bidder | `bridgeb` | `101-64111`, `101-64109` | 8 KB x 2 | `903d0c3c`, `320afa0f` |
| Bridge Challenger | `bridgec` | `bridge-1`, `bridge-2`, `bridge-3`, `d8041c_531` | 8 KB, 8 KB, 4 KB, 1 KB | `83319c59`, `7c54f9bc`, `d3cda2e3`, `b2baaaec` |
| Bridge Challenger III | `bridgec3` | `7014_white`, `7014_red`, `7014_blue`, `101-32118`, `100-1009` | 8 KB x 3, 4 KB, 1 KB | `eb1620ef`, `74af0019`, `341d9ca6`, `a0b8bb8f`, `60eb343f` |
| Advanced Bridge Challenger | `bridgeca` | `101-64108`, `101-64109`, `101-64110`, `100-1009` | 8 KB x 3, 1 KB | `08472223`, `320afa0f`, `3040d0bd`, `60eb343f` |
| Voice Bridge Challenger | `bridgecv` | the bridgeca files plus `101-32118` (speech) | 4 KB | `a0b8bb8f` |
| ATM18 Mini Chess Computer | `atm18mcc` | `avrmax_cc2_en-v1.0.bin`, `hd44780u_a02.bin` (from the `hd44780u` zip) | 8 / 4 KB | `715f4642`, `6d522b42` |
| Voice Chess Challenger | `vcc` | `cn19256n_101-32013`, `cn19174n_vcc_2`, `cn19175n_vcc_3`, `101-32107` | 4 KB each | `257bb5ab`, `f33095e7`, `624f0cd5`, `f35784f9` |
| Advanced Voice Chess Challenger | `avcc` | `101-64017`, `101-32010` (= `cn19175n_vcc_3`), `101-32107` (both from the `vcc` zip) | 8 / 4 / 4 KB | `f1133abf`, `624f0cd5`, `f35784f9` |
| Coleco Adam | `adam` | `os7.u2`, `eos 6 rev 57 08dd.u22`, `wp_r80.rom` (adam zip) | 8 KB, 16 KB, 32 KB | `3aa93ef3`, `ef6403c5`, `58d86a2a` |
| Bit90 | `bit90` | `d32522e.u2`, `d32351e.u4`, `d32521e.u3` (BASIC 3.1), `bit90b3.u2`, `bit90b3.u4`, `bit90b3.u3` (3.0) | 8 KB each | `66fc66b0`, `d00c7137`, `f6401dd8`, `b992b940`, `06d21fc2`, `61fdccbb` |
| BK-0010 | `bk0010` | `monit10.rom`, `focal.rom`, `tests.rom` | 8 KB, 8 KB, 8,064 bytes | `26c6e8a0`, `717149b7`, `91aecb4d` |
| BK-0010.01 | `bk001001` | `monit10.rom` (from bk0010), `basic10-1.rom`, `basic10-2.rom`, `basic10-3.rom` | 8 KB x 3, 8,064 bytes | `26c6e8a0`, `5e3ff5da`, `ea63863c`, `63f3df2e` |
| BK-0010 + floppy card | `bk0010fd` | `monit10.rom`, `focal.rom` (from bk0010), `disk_327.rom` | 8 KB, 8 KB, 4 KB | `26c6e8a0`, `717149b7`, `ed8a43ae` |
| BK-0011 | `bk0011` | `bk11_199_basic2.rom`, `bk11_200_basic3.rom`, `bk11_198_basic1.rom`, `bk11_202_ext.rom`, `bk11_201_bos.rom` + `disk_253.rom` (bk_kmd zip) | 8 KB each + 4 KB | `34273976`, `d29731bc`, `4992c478`, `1a0b6b59`, `6d927f81` + `7a21b887` |
| BK-0011M | `bk0011m` | `bk11m_328_basic2.rom`, `bk11m_329_basic3.rom`, `bk11m_327_basic1.rom`, `bk11m_325_ext.rom`, `bk11m_324_bos.rom` + `disk_326.rom` (bk_kmd zip) | 8 KB each + 4 KB | `deb0b29f`, `bb645dfb`, `4c68ff59`, `b2e4c33c`, `8ffd5efa` + `fde7583d` |
| Blit | `blit` | `rom0.bin` - `rom5.bin` | 4 KB x 4, 2,239 x 2 | `e1cea320`, `b717fa64`, `8a80bf57`, `846b742c`, `2af93f8b`, `d87f121f` |
| Basic Master Jr. | `bmjr` | `bas.rom`, `font.rom`, `mon.rom`, `prt.rom` | 12 KB, 2 KB, 4 KB, 2 KB | `2318e04e`, `258c6fd7`, `776cfa3a`, `b9aea867` |
| Bruc 100-1 | `bruc100` | `v1_1_mcl`, `f_v1_0` | 32 KB / 8 KB | `c7bc4298`, `707a62b6` |
| Bruc 100-2 | `bruc100a` | `bruc100-2bios.rom`, `bruc100_2_firmware1.3.rom` (optional: `c_v1_2.u8`, `bruc100_2_firmware1.2.rom`) | 32 KB, 32 KB (32 KB, 8 KB) | `24464a7b`, `286fd001` (`de12f81d`, `54d60863`) |
| BT Merlin M2105 | `btm2105` | `os_basic.ic2` (electron zip), `ic22-sm-35l-1.ic22`, `ic23-sm-35l-1.ic23`, `sk01-pc-35l-1.ic24`, `sk02-pc-35l-1.ic24` (optional: the same four for 3.41 (`-34l-`) and 2.07 (`-207l-`)) | 32 KB, 16 KB each | `b997f9cb`, `e8f8a639`, `b1bb1d83`, `54fd4c09`, `c08de988` |
| Busicom 141-PF | `busicom` | `busicom.l01`, `.l02`, `.l05`, `.l07`, `.l11` | 256 bytes each | `51ae2513`, `a05411ad`, `6120addf`, `84a90daa`, `4d2b2942` |
| Apple //e enhanced | `apple2ee` | `342-0304-a.e10` (CD ROM) | 8 KB (8,192 bytes) | `443aa7c4` |
| Commodore 64 | `c64`, `c1541` | `901226-01.u3`, `901227-03.u4`, `901225-01.u5` (c64), `325302-01.uab4`, `901229-05 ae.uab5` (c1541); optional JiffyDOS: `jiffydos c64.u4`, `jiffydos 1541.uab5` | 4 to 8 KB each | `f833d117`, `dbe3e7c7`, `ec4272ee`, `29ae9752`, `361c9f37`; `2f79984c`, `bc7e4aeb` |
| Commodore 128 | `c128`, `c1571` | `251913-01.u32`, `318018-04.u33`, `318019-04.u34`, `318020-05.u35`, `390059-01.u18` (c128), `310654-05.u2` (c1571); optional JiffyDOS: `jiffydos c128.u35`, `jiffydos 1571.u2`, `jiffydos c64.u4`; optional 3.5" drive: `318045-02.u2` (c1581) | 8 to 32 KB each | `0010ec31`, `9f9c355b`, `6e2c91a7`, `ba456b8e`, `6aaaafe6`, `5755bae3`; `4b7964de`, `fe6cac6d`, `2f79984c`; `a9011b84` |
| Commodore 64 Direct-to-TV | `c64dtv` | `flash.u2` | 2 MB (2,097,152 bytes) | `b820375a` |
| Classic Max Pocket Mx-10 | `cmpmx10` | `classicmaxpocket_vertical.u3` | 8 MB (8,388,608 bytes) | `9d3614f9` |
| Classic Max Pocket PCMX11 | `cmpmx11` | `cmpmx11.bin` | 8 MB (8,388,608 bytes) | `e1f3590b` |
| LeapFrog ClickStart (BIOS; cartridges added as games) | `clikstrt` | `clickstartbios.bin` | 8 MB (8,388,608 bytes) | `7c833bd0` |
| Takara Tomy Chiikawa Camera de Ya-!! | `chikawac` | `xm25qh64c.u1` | 8 MB (8,388,608 bytes) | `88c984aa` |
| Ms. Pac-Man (Coleco) | `cmspacmn` | `hd38820a61`, `cmspacmn.svg` | 4,352 / 849,283 bytes | `76276318`, `73e192cb` |
| Computerized Arcade (Tandy-12) | `comparc` | `cd7282sl`, `tms1100_common1_micro.pla` | 2,048 / 867 bytes | `a10013dd`, `62445fc9` |
| Copy Cat | `copycat` | `mp0919`, `tms1000_common2_micro.pla`, `tms1000_copycat_output.pla` | 1,024 / 867 / 365 bytes | `92a21299`, `d33da3cf`, `b1d0c96d` |
| Pac-Man (Coleco) | `cpacman` | `hd38820a29`, `cpacman.svg` | 4,352 / 359,763 bytes | `1082d577`, `2e078065` |
| Electronic Quarterback | `cqback` | `mp3415.u4`, `tms1100_common3_micro.pla`, `tms1100_cqback_output.pla` | 2,048 / 867 / 365 bytes | `65ebdabf`, `03574895`, `c6dcbfd0` |
| Computer Perfection | `compperf` | `mn1400ml`, `mn1400_common1_output.pla` | 1,024 / 428 bytes | `8d5ab2af`, `07489d8b` |
| Computer Mah-jong Yakuman | `compmahj` | `mj-02` | 8,192 bytes | `56d51944` |
| TV Virtual Tennis | `conyteni` | `tennis_m29w160eb.bin` | 2,097,152 bytes | `70050f17` |
| Virtual Ping Pong | `conyping` | `tvvirtualpingpong.bin` | 2,097,152 bytes | `6f5bf22e` |
| TV Virtual Fighter | `conyfght` | `mx29lw320.u2` | 4,194,304 bytes | `515cce2c` |
| City Patrolman | `cpatrolm` | `citypatrolman.bin` | 1,048,576 bytes | `4b139c67` |
| Einstein | `ctstein` | `cop421-nez_n` | 1,024 bytes | `16148e03` |
| Name That Tune | `ctntune` | `d557lc_513` | 2,048 bytes | `cd85ee23` |
| Cute Pet Park | `cutepet` | `m29w320dt.u2` | 4,194,304 bytes | `157e208f` |
| Defender M2500P 120-in-1 | `cybar120` | `m2500p-vt09-epson,20091222ver05,_30r-sx1067-01_pcb,_12r0cob128m_12001-3d05_fw.bin` | 16,777,216 bytes | `f7138980` |
| Cyber Arcade TV - Ferrari 105-in-1 | `cybrtvfe` | `jl2500fe.u6` | 67,108,864 bytes | `2fce6685` |
| Cyber Arcade TV - Barbie 75-in-1 | `cybrtvbb` | `jl2500bb.u6` | 33,554,432 bytes | `8d6e0c99` |
| D12 Power 416-in-1 | `d12power` | `25q128.u2` | 16,777,216 bytes | `02650ad4` |
| D9 500 in 1 | `d9_500` | `w25q128jv.u3` | 16,777,216 bytes | `66b137ce` |
| Sports and Dance Fit Games Mat D-555 | `dance555` | `39vf6401.u3` | 8,388,608 bytes | `13b1ccef` |
| Game Console GMP-240C 150-in-1 | `denv150` | `denver150in1.bin` | 16,777,216 bytes | `6b3819d7` |
| Wireless Motion Control with 130 games (DGUN-2500) | `dgun2500` | `dgun2500.bin` | 33,554,432 bytes | `a2f963f3` |
| My Arcade Portable Gaming System with 140 Games (DGUN-2561) | `dgun2561` | `dgun2561.bin` | 67,108,864 bytes | `a6e627b4` |
| My Arcade Portable Gaming System with 140 Games (DGUN-2561) | `dgun2561` | `internal.bin` | 4,096 bytes | `da5850f0` |
| My Arcade Gamer V (DGUN-2573) | `dgun2573` | `myarcadegamerportable_s29gl256p10tfi01_0001227e.bin` | 33,554,432 bytes | `8f8c8da7` |
| My Arcade Retro Micro Controller (DGUN-2869) | `dgun2869` | `myarcaderetromicro_s29gl128p11tfiv1_0001227e.bin` | 16,777,216 bytes | `bd43b1ba` |
| My Arcade Gamer Mini 160-in-1 (DGUN-2953) | `dgun2953` | `dg160_25x32v_ef3016.bin` | 4,194,304 bytes | `2e993bac` |
| My Arcade Gamer Mini 160-in-1 (DGUN-2953) | `dgun2953` | `st2x_internal_type1.bin` | 8,192 bytes | `f4dc1fc2` |
| My Arcade 220 Game Retro Controller (DGUN-2959) | `dgun2959` | `dgun2959.bin` | 16,777,216 bytes | `6e9b2f45` |
| Plug 'N' Play 25-in-1 (DGUN-806) | `dgun806` | `dgpnpdgu806as29lv160be_000422c4.bin` | 2,097,152 bytes | `576d6caf` |
| Plug 'N' Play 30-in-1 (DGUN-851) | `dgun851` | `dgun851.bin` | 4,194,304 bytes | `9d51c9fc` |
| Plug 'N' Play 50-in-1 (DGUN-853) | `dgun853` | `dgpnp50n1dgun853.bin` | 8,388,608 bytes | `118f7286` |
| Digimon Color | `digicolr` | `dmc_v1_base.bin` | 8,388,608 bytes | `23227806` |
| Digimon Color | `digicolr` | `internal_rom_221017a.bin` | 65,536 bytes | `10591b51` |
| Digital Monster Ver. 1 | `digimon` | `digimon.bin` | 16,384 bytes | `08ffac1b` |
| Digital Monster Ver. 1 | `digimon` | `digimon.svg` | 158,040 bytes | `0a6ad374` |
| Digital Monster Ver. 2 | `digimonv2` | `digimonv2.bin` | 16,384 bytes | `19a9e54e` |
| Digital Monster Ver. 2 | `digimonv2` | `digimon.svg` | 158,040 bytes | `0a6ad374` |
| Digital Monster Ver. 3 | `digimonv3` | `digimonv3.bin` | 16,384 bytes | `3000cf30` |
| Digital Monster Ver. 3 | `digimonv3` | `digimon.svg` | 158,040 bytes | `0a6ad374` |
| The Dimension | `dimension` | `nmc27c16q` | 2,048 bytes | `9123e684` |
| Power Rangers Dino Thunder - Thunder Action | `dinothun` | `dinothunder.bin` | 4,194,304 bytes | `03e82604` |
| Disney Game It! Classic Pals | `discpal` | `disneyhh.bin` | 4,194,304 bytes | `5fb7f32e` |
| Disney Game It! Princess Pals | `disppal` | `vgpocketdisney.u3` | 4,194,304 bytes | `051bd073` |
| Ditto | `ditto` | `mp1801` | 512 bytes | `cee6043b` |
| Ditto | `ditto` | `tms1000_ditto_micro.pla` | 867 bytes | `2710d8ef` |
| Ditto | `ditto` | `tms1000_ditto_output.pla` | 365 bytes | `2b708a27` |
| Let's! TV Play Digital Monster Battle Junction | `dmbtjunc` | `battlejunction.u3` | 8,388,608 bytes | `31471c53` |
| Dance 2000 / Hot 2000 TV Dancing Carpet (SY-2000-04) | `dnce2000` | `dance.bin` | 262,144 bytes | `0982bb50` |
| Denver GMP-270CMK2 (Family Sport 200-in-1) | `dnv200fs` | `famsport200in1.u2` | 134,217,728 bytes | `f59221e2` |
| VTech Dora TV Adventure Globe | `doraglob` | `doraglobe.bin` | 8,388,608 bytes | `6f454c50` |
| VideoJet Pocket Dream Console - Dora l'exploratrice | `dorapdc` | `pdc_dora_5030.bin` | 8,388,608 bytes | `cea549ad` |
| VTech Dora TV Explorer Phone (Boots's Special Day) | `doraphon` | `doraphone.bin` | 8,388,608 bytes | `a79c154b` |
| SDW Games Sudoku: Do You Sudoku? | `doyousud` | `doyousudoku.bin` | 1,048,576 bytes | `83cafebb` |
| SDW Games Sudoku: Do You Sudoku? | `doyousud` | `at24c16a.u3` | 2,048 bytes | `414ea94d` |
| Kmart Dr. Dunk | `drdunk` | `pic_1655a-051` | 1,024 bytes | `92534b40` |
| Hasbro Dream Life | `dreamlif` | `dreamlife.bin` | 8,388,608 bytes | `632e0237` |
| Hasbro / Tiger Electronics Dream Life Superstar | `dreamlss` | `dreamlifesuperstar.bin` | 16,777,216 bytes | `aefad2c3` |
| Takara Tomy Disney Princess Dress Mania TV | `dressmtv` | `dressmaniatv.bin` | 8,388,608 bytes | `66702103` |
| Square Enix / SSD Kenshin Dragon Quest: Yomigaerishi Densetsu no Ken | `drgqst` | `dragonquest.bin` | 8,388,608 bytes | `3d24413f` |
| Senario Drum Super Star | `drumsups` | `drumsuperstar.bin` | 8,388,608 bytes | `f3d5fd6d` |
| Hasbro / Tiger Electronics Designer's World | `dsgnwrld` | `designersworld.bin` | 8,388,608 bytes | `b3987161` |
| dreamGEAR Turbo GT 50-in-1 | `dturbogt` | `dgturbogt.bin` | 8,388,608 bytes | `9532fb78` |
| Takara Duel Masters: Duel Station | `duelmast` | `duelmasters.u4` | 2,097,152 bytes | `2f11fcd7` |
| Kmart Dunk 'n Sunk | `dunksunk` | `ge-e_1v2280` | 1,024 bytes | `90f17191` |
| Kmart Dunk 'n Sunk | `dunksunk` | `mm76_dunksunk_output.pla` | 314 bytes | `410fa6d7` |
| DVTech Nimbus 176-in-1 | `dvnimbus` | `2012-7-4-v1.bin` | 16,777,216 bytes | `a91d7aa6` |
| Tiger Electronics Deluxe Football with Instant Replay | `dxfootb` | `mp7302` | 4,096 bytes | `a8077062` |
| Tiger Electronics Deluxe Football with Instant Replay | `dxfootb` | `tms1100_common2_micro.pla` | 867 bytes | `7cc90264` |
| Tiger Electronics Deluxe Football with Instant Replay | `dxfootb` | `tms1400_dxfootb_output.pla` | 557 bytes | `a1b3d2c0` |
| JAKKS Pacific EA Sports Classics: NHL 95 & FIFA Soccer 96 | `easports` | `12_11.u3` | 4,194,304 bytes | `d750089e` |
| JAKKS Pacific EA Sports Classics: NHL 95 & FIFA Soccer 96 | `easports` | `12_11.u4` | 2,097,152 bytes | `20a63445` |
| JAKKS Pacific EA Sports Classics: NHL 95 & FIFA Soccer 96 | `easports` | `nvram` | 131,072 bytes | `bfcbd206` |
| Entex Basketball 2 | `ebaskb2` | `6010_mp1218` | 2,048 bytes | `0089ede8` |
| Entex Basketball 2 | `ebaskb2` | `tms1100_common2_micro.pla` | 867 bytes | `7cc90264` |
| Entex Basketball 2 | `ebaskb2` | `tms1100_ebaskb2_output.pla` | 365 bytes | `c18103ae` |
| Entex Electronic Baseball | `ebball` | `mp0914` | 1,024 bytes | `3c6fb05b` |
| Entex Electronic Baseball | `ebball` | `tms1000_common2_micro.pla` | 867 bytes | `d33da3cf` |
| Entex Electronic Baseball | `ebball` | `tms1000_ebball_output.pla` | 365 bytes | `062bf5bb` |
| Entex Electronic Baseball 2 | `ebball2` | `mp0923` | 1,024 bytes | `077acfe2` |
| Entex Electronic Baseball 2 | `ebball2` | `tms1000_common2_micro.pla` | 867 bytes | `d33da3cf` |
| Entex Electronic Baseball 2 | `ebball2` | `tms1000_ebball2_output.pla` | 365 bytes | `adcd73d1` |
| Entex Electronic Baseball 3 | `ebball3` | `6007_mp1204` | 2,048 bytes | `987a29ba` |
| Entex Electronic Baseball 3 | `ebball3` | `tms1100_common2_micro.pla` | 867 bytes | `7cc90264` |
| Entex Electronic Baseball 3 | `ebball3` | `tms1100_ebball3_output.pla` | 365 bytes | `00db663b` |
| Entex Black Knight Pinball | `ebknight` | `mp1296` | 2,048 bytes | `bc57a46a` |
| Entex Black Knight Pinball | `ebknight` | `tms1100_common2_micro.pla` | 867 bytes | `7cc90264` |
| Entex Black Knight Pinball | `ebknight` | `tms1100_ebknight_output.pla` | 365 bytes | `00db663b` |
| Epoch Dracula | `edracula` | `d553c_206.s01` | 2,048 bytes | `b524857b` |
| Epoch Dracula | `edracula` | `edracula.svg` | 793,604 bytes | `062bd9b0` |
| Epoch Electronic Football | `efball` | `d553c_080` | 2,048 bytes | `54c1027f` |
| Entex Color Football 4 | `efootb4` | `6009_mp7551` | 4,096 bytes | `54fa7244` |
| Entex Color Football 4 | `efootb4` | `tms1100_common2_micro.pla` | 867 bytes | `7cc90264` |
| Entex Color Football 4 | `efootb4` | `tms1400_efootb4_output.pla` | 557 bytes | `5c87c753` |
| Entex Galaxian 2 | `egalaxn2` | `hd38820a13` | 4,352 bytes | `112b721b` |
| Entex Galaxian 2 | `egalaxn2` | `egalaxn2.svg` | 507,935 bytes | `e6df6664` |
| Epoch Invader From Space | `einspace` | `d552c_054` | 1,024 bytes | `913d9c13` |
| Epoch Invader From Space | `einspace` | `einspace.svg` | 110,894 bytes | `1ec324b8` |
| Entex Electronic Soccer | `esoccer` | `mp0158.ic1` | 1,024 bytes | `ae4581ea` |
| Entex Electronic Soccer | `esoccer` | `tms1000_common2_micro.pla` | 867 bytes | `d33da3cf` |
| Entex Electronic Soccer | `esoccer` | `tms1000_esoccer_output.pla` | 365 bytes | `c6eeabbd` |
| Entex Space Battle | `esbattle` | `en-6004_mp0920` | 1,024 bytes | `7460c179` |
| Entex Space Battle | `esbattle` | `tms1000_common2_micro.pla` | 867 bytes | `d33da3cf` |
| Entex Space Battle | `esbattle` | `tms1000_esbattle_output.pla` | 365 bytes | `861b45a2` |
| Entex Stargate | `estargte` | `hd38820a42` | 4,352 bytes | `5f6d55a6` |
| Entex Stargate | `estargte` | `cop411l-kec_n` | 512 bytes | `fbd3c2d3` |
| Entex Stargate | `estargte` | `estargte.svg` | 462,205 bytes | `e67defb1` |
| Entex Turtles | `eturtles` | `hd38820a43` | 4,352 bytes | `446aa4e2` |
| Entex Turtles | `eturtles` | `cop411l-ked_n` | 512 bytes | `503d26e9` |
| Entex Turtles | `eturtles` | `eturtles.svg` | 1,027,549 bytes | `34c16de6` |
| Entex Space Invader | `einvader` | `mp1211` | 2,048 bytes | `b6efbe8e` |
| Entex Space Invader | `einvader` | `tms1100_common2_micro.pla` | 867 bytes | `7cc90264` |
| Entex Space Invader | `einvader` | `tms1100_einvader_output.pla` | 365 bytes | `490158e1` |
| Entex Super Space Invader 2 | `einvader2` | `inv2_hd38800a31` | 4,352 bytes | `10e39521` |
| Entex Super Space Invader 2 | `einvader2` | `einvader2.svg` | 217,430 bytes | `31badc0c` |
| Takara e-kara | `ekara` | `ekara.bin` | 1,048,576 bytes | `9b27c4a2` |
| Elektronika Basketbol (IM-55) | `elbaskb` | `im-55.bin` | 1,856 bytes | `006f82d0` |
| Marx Series 300 Electronic Bowling | `elecbowl` | `mp3403.u9` | 2,048 bytes | `9eabaa7d` |
| Marx Series 300 Electronic Bowling | `elecbowl` | `tms1100_common3_micro.pla` | 867 bytes | `03574895` |
| Ideal Electronic Detective | `elecdet` | `mp6100a` | 4,096 bytes | `9522fb2d` |
| Ideal Electronic Detective | `elecdet` | `tms0980_common1_instr.pla` | 1,246 bytes | `42db9a38` |
| Ideal Electronic Detective | `elecdet` | `tms0980_common1_micro.pla` | 1,982 bytes | `3709014f` |
| Ideal Electronic Detective | `elecdet` | `tms0980_common1_segment.pla` | 157 bytes | `399aa481` |
| Ideal Electronic Detective | `elecdet` | `tms0980_elecdet_output.pla` | 352 bytes | `5d12c24a` |
| Conic Electronic I.Q. | `eleciq` | `mp0908` | 1,024 bytes | `db59b82c` |
| Conic Electronic I.Q. | `eleciq` | `tms1000_common2_micro.pla` | 867 bytes | `d33da3cf` |
| Conic Electronic I.Q. | `eleciq` | `tms1000_eleciq_output.pla` | 365 bytes | `b8e04232` |
| Takara e-kara (Europe, includes 3 songs) | `ekarag` | `ekaragermany.bin` | 2,097,152 bytes | `644f06b0` |
| Takara e-kara Pro Headset (US, includes 3 songs) | `ekaraphs` | `ekaraheadset.bin` | 2,097,152 bytes | `dd9b3cd7` |
| Entex Pac Man 2 | `epacman2` | `hd38820a23` | 4,352 bytes | `6eab640f` |
| Entex Pac Man 2 | `epacman2` | `epacman2.svg` | 262,468 bytes | `95aeee41` |
| Epoch Strike Kimeruze! Excite Bowling | `epo_bowl` | `bowling.bin` | 2,097,152 bytes | `d34f8d9e` |
| Epoch Croket! Itada Kinka! Banker Battle!! | `epo_crok` | `sgm3244.u2` | 4,194,304 bytes | `a801779b` |
| Epoch Doraemon-goe de Dokan! Wakuwaku Kuukihou!! | `epo_dmon` | `doraemon.bin` | 4,194,304 bytes | `d8f5412f` |
| Epoch Doko Demo Doraemon Nihon Ryokou Game DX: Taikan! Doko Dora Grand Prix! | `epo_doka` | `doka.u1` | 4,194,304 bytes | `853266d2` |
| Epoch Doraemon: TV de Asobou! Manabou! Chou Nouryoku AIUEO Zukan | `epo_dabj` | `dabj.u3` | 8,388,608 bytes | `9ebc1384` |
| Epoch Doraemon Taiko AIUEO Zukan | `epo_dab2j` | `dab2j.u4` | 8,388,608 bytes | `e3d12ee6` |
| Epoch Doraemon Taikan Take-copter! Sora Tobu Daibouken | `epo_dtcj` | `dtcj.u2` | 8,388,608 bytes | `64c2aabb` |
| Epoch Takkyuu Yarouze! Excite Ping Pong | `epo_epp` | `excitepingpong.bin` | 1,048,576 bytes | `1fdb9cbd` |
| Epoch Shamoji de Ping Pong | `epo_epps` | `excitepingpong_special.bin` | 1,048,576 bytes | `d59c4b44` |
| Epoch Takkyuu Yarouze! Excite Ping Pong 2 | `epo_epp2` | `excitepingpong2.u3` | 2,097,152 bytes | `4b70012a` |
| Epoch Ai-chan ni Chousen! Excite Ping Pong | `epo_epp3` | `excitepingpong3.bin` | 2,097,152 bytes | `a2ee8bff` |
| Epoch K.O. Shiyouze! Excite Boxing | `epo_ebox` | `exciteboxing.bin` | 4,194,304 bytes | `e25ae4f5` |
| Epoch Shoubu Shiyouze! Excite Stadium DX | `epo_esdx` | `baseballdx.bin` | 4,194,304 bytes | `fe2e832e` |
| Epoch Hanshin Tigers Excite Stadium DX | `epo_esht` | `tigers.u3` | 4,194,304 bytes | `51a17ef3` |
| Epoch Black Bass Tsurouze: Excite Fishing | `epo_fish` | `fish.bin` | 2,097,152 bytes | `72392caf` |
| Epoch Dai Mono Tsurouze! Excite Fishing DX | `epo_efdx` | `excitefishing.bin` | 4,194,304 bytes | `9c85b261` |
| Epoch Card Scan! Excite Stage Soccer Nippon Daihyou Team | `epo_es2j` | `es2j.u3` | 4,194,304 bytes | `840aecb1` |
| Epoch Super Shot! Excite Golf | `epo_golf` | `golf.bin` | 4,194,304 bytes | `d1f231cf` |
| Epoch Tottoko Hamtaro: Ham-Ham Dai Circus! | `epo_hamc` | `hamster.u1` | 4,194,304 bytes | `b1177813` |
| Epoch mini-moni. Party! Rhythm de Pyon! | `epo_mini` | `minimoni.u1` | 4,194,304 bytes | `2adb01ee` |
| Epoch Gururin World | `epo_guru` | `gururinworld.bin` | 4,194,304 bytes | `e5ae4523` |
| Epoch Ham-chans Dai Shuugou: Dance Surunoda! Hashirunoda! | `epo_hamd` | `hamster.u2` | 1,048,576 bytes | `6c2d9d98` |
| Epoch Ham-chans Dai Shuugou: Dance Surunoda! Hashirunoda! | `epo_hamd` | `hamster.u3` | 2,097,152 bytes | `e437c8d0` |
| Epoch Hello Kitty: TV de Asobou! Manabou! Card de Omamagoto AIUEO Zukan | `epo_kabj` | `kabj.u2` | 8,388,608 bytes | `264655ec` |
| Epoch TV Mail PC mail*cot | `epo_mail` | `mailcot.u3` | 4,194,304 bytes | `87f13ce7` |
| Epoch TV Mahjong Shoudan Taikyoku: 4-nin Uchi | `epo_mj` | `marj.u4` | 2,097,152 bytes | `4e496424` |
| Epoch mini-moni. Stage! Dance Dapyon! | `epo_mms` | `mmnj-main-4.u4` | 4,194,304 bytes | `22f14ca2` |
| Epoch mini-moni. Stage! Dance Dapyon! Plus | `epo_mmsp` | `mm1j main-00.u1` | 4,194,304 bytes | `65b40a27` |
| Epoch Home Run Datouze! Excite Stadium | `epo_stad` | `excitestadium.bin` | 2,097,152 bytes | `b58035b9` |
| Epoch Goal Kimeruze! Excite Striker | `epo_strk` | `excitestriker.u5` | 1,048,576 bytes | `fa3f95fd` |
| Epoch Goal Kimeruze! Excite Striker | `epo_strk` | `excitestriker.u4` | 2,097,152 bytes | `0f37ca15` |
| Epoch Ace Kimeruze! Excite Tennis | `epo_tenn` | `excitetennis.u4` | 1,048,576 bytes | `10b0e1dd` |
| Epoch Ace Kimeruze! Excite Tennis | `epo_tenn` | `excitetennis.u2` | 2,097,152 bytes | `6c2cdc90` |
| Epoch Minna no Tetris | `epo_tetr` | `mx29lv320mb.bin` | 4,194,304 bytes | `b4ad30e0` |
| Epoch Excite Sports Tennis x Fitness | `epo_tfit` | `tennisfitness.bin` | 4,194,304 bytes | `cbf65bd2` |
| Epoch Tokyo Friend Park II | `epo_tfp2` | `funpark2.u1` | 4,194,304 bytes | `97ad5183` |
| Epoch Tokyo Friend Park II Special! | `epo_tp2s` | `tf2j.u3` | 4,194,304 bytes | `db2f124c` |
| Epoch Tokyo Friend Park II Perfect! Mezase! Grand Slam!! | `epo_tp2p` | `grandslam.u3` | 8,388,608 bytes | `d458ee01` |
| Tomy evio | `evio` | `evio.bin` | 2,097,152 bytes | `ee22c764` |
| Konami Kenshinkeikaku TV (for e-walkeylife2) | `ewalk2tv` | `poem.u2` | 4,194,304 bytes | `933ed5fd` |
| Konami Soukai Golf Champ | `poemgolf` | `poems_golf.u2` | 4,194,304 bytes | `9684a232` |
| Konami Soukai Golf Champ | `poemgolf` | `at24c08a.u3` | 1,024 bytes | `55856855` |
| Konami Marimba Tengoku | `marimba` | `marimbatengoku.u2` | 8,388,608 bytes | `b2ac0c5b` |
| Konami Marimba Tengoku | `marimba` | `at24c08a.u4` | 1,024 bytes | `e128a679` |
| Bandai Dragon Ball Z: Scouter Battle Taikan Kamehameha: Ora to Omee to Scouter | `dbzscout` | `mr27t6402l.ic6` | 8,388,608 bytes | `9cb896d6` |
| Bandai Dragon Ball Z x One Piece: Battle Taikan Gum-Gum no Kamehameha: Omee no Koe de Ora o Yobu | `dbzonep` | `mr27t6402l.u1` | 8,388,608 bytes | `57f7c319` |
| Bandai Dragon Ball Z x One Piece: Battle Taikan Gum-Gum no Kamehameha: Omee no Koe de Ora o Yobu | `dbzonep` | `s24cs16a.u6` | 2,048 bytes | `a1724ea8` |
| Happinet Fuwatcho Uncho Fuwa Fuwa (lavender) | `flufflav` | `gpl951.bin` | 8,192 bytes | `2872d489` |
| Happinet Fuwatcho Uncho Fuwa Fuwa (lavender) | `flufflav` | `gpr25l320.u2` | 4,194,304 bytes | `67bcd4cb` |
| Basic Fun Fix It Felix Jr. Mini Arcade | `fixitflx` | `gpl951.bin` | 8,192 bytes | `2872d489` |
| Basic Fun Fix It Felix Jr. Mini Arcade | `fixitflx` | `fixitfelix_md25q16csig_c84015.bin` | 2,097,152 bytes | `605c6863` |
| Ideal Flash | `flash` | `pic_1655a-078` | 1,024 bytes | `bf780733` |
| FC Pocket 600 in 1 | `fcpocket` | `s29gl01gp.bin` | 134,217,728 bytes | `8703b18a` |
| Orb Gaming Finger Dancing | `fingerd` | `s29gl256n11tai02.u2` | 33,554,432 bytes | `58829d3c` |
| Tiger Electronics Finger Bowl | `fingbowl` | `mp1288` | 2,048 bytes | `8eb489ad` |
| Tiger Electronics Finger Bowl | `fingbowl` | `tms1100_common2_micro.pla` | 867 bytes | `7cc90264` |
| Tiger Electronics Finger Bowl | `fingbowl` | `tms1100_fingbowl_output.bin` | 32 bytes | `b84a8afb` |
| Epoch TV Globe | `eptvglob` | `a25l010.ic4` | 131,072 bytes | `2e28c7a6` |
| | | `k9f1g08u0b.ic8` | 138,412,032 bytes | `f1880c56` |
| Excite Sports Wireless Interactive TV Game 48-in-1 | `exsprt48` | `excitesportgames_48.bin` | 33,554,432 bytes | `1bf239a0` |
| Fonas 2 Player Baseball | `f2pbball` | `mp0154` | 1,024 bytes | `c5b45ace` |
| Fonas 2 Player Baseball | `f2pbball` | `tms1000_common2_micro.pla` | 867 bytes | `d33da3cf` |
| Fonas 2 Player Baseball | `f2pbball` | `tms1000_f2pbball_output.pla` | 365 bytes | `30c2f28f` |
| Fonas 3 in 1: Football, Basketball, Soccer | `f3in1` | `mp1185` | 2,048 bytes | `53f7b28d` |
| Fonas 3 in 1: Football, Basketball, Soccer | `f3in1` | `tms1100_common2_micro.pla` | 867 bytes | `7cc90264` |
| Fonas 3 in 1: Football, Basketball, Soccer | `f3in1` | `tms1100_f3in1_output.pla` | 365 bytes | `51d947bc` |
| F5 Handheld Game Console 620-in-1 | `f5_620` | `f5_620in1.u4` | 16,777,216 bytes | `e3ec27c8` |
| Sega Toys Rilu Rilu Fairilu Camera | `fairicam` | `mx25l3225.ic3` | 4,194,304 bytes | `b6d85a31` |
| Family Pocket 638-in-1 | `fapocket` | `s29gl512n.bin` | 67,108,864 bytes | `37d0fb06` |
| Columbus Circle FC Compact 88-in-1 (CC-SFFC-WT) | `fccomp88` | `m29dw323db.u3` | 4,194,304 bytes | `77664c7e` |
| Epoch All-Star Kansha-sai Chou Gouka! Quiz Ketteiban: Akasaka 5-choume Taikan Studio | `epo_quiz` | `quizmaster.u1` | 4,194,304 bytes | `e91868b8` |
| Epoch Super Dash Ball | `epo_sdb` | `superdashball.bin` | 4,194,304 bytes | `a004a764` |
| Epoch Ryo Ishikawa Excite Golf | `epo_rgfj` | `rgfj.u1` | 8,388,608 bytes | `96c9563a` |
| Epoch Hello Kitty Piano PC | `epo_ntpj` | `ntpj.u6` | 8,388,608 bytes | `6ce02166` |
| Epoch Sasuke & Kinniku Battle!! Sportsman No. 1 Ketteisen | `epo_sskj` | `sskj.u2` | 8,388,608 bytes | `3344b2fc` |
| Epoch Kyuukyoku! Muscle Stadium! Sasuke Kanzen Seiha | `epo_ssk2` | `ssk2.u2` | 8,388,608 bytes | `d5902e48` |
| Epoch TV de Asobou! Manabou! Pooh-san to Issho: ABC AIUEO Zukan | `epo_pabj` | `pabj.u3` | 8,388,608 bytes | `ac46991c` |
| Digital Pocket Hand Held System 20-in-1 (Model 8213) | `dphh8213` | `mx29lv160cb.u1` | 2,097,152 bytes | `c8e7e355` |
| Digital Pocket Hand Held System 230-in-1 (Model 8630) | `dphh8630` | `bg25q16.bin` | 2,097,152 bytes | `277850d5` |
| Digital Pocket Hand Held System 230-in-1 (Model 8630) | `dphh8630` | `st2x_internal_type1.bin` | 8,192 bytes | `f4dc1fc2` |
| Digital Pocket Hand Held System 268-in-1 (Model 8633) | `dphh8633` | `25lq032.u2` | 4,194,304 bytes | `45b8609a` |
| Digital Pocket Hand Held System 268-in-1 (Model 8633) | `dphh8633` | `st2x_internal_type2.bin` | 8,192 bytes | `32d96794` |
| Digital Pocket Hand Held System 268-in-1 (Model 8661) | `dphh8661` | `p25d32h.u2` | 4,194,304 bytes | `b91c1dfc` |
| Digital Pocket Hand Held System 268-in-1 (Model 8661) | `dphh8661` | `st2x_internal_type2.bin` | 8,192 bytes | `32d96794` |
| Dance Mat 4 Games in 1 (Mix Party 3 / Dance Mix 3) | `dancmix3` | `e28f008sa.u5` | 1,048,576 bytes | `faf6480c` |
| DataMan | `dataman` | `tmc1982nl`, `tms0980_common1_instr.pla`, `tms0270_common2_micro.pla`, `tms1980_dataman_output.pla` | 4,096 / 1,246 / 2,127 / 525 bytes | `3521f53f`, `42db9a38`, `86737ac1`, `5fc6f451` |
| Double Dance Mania - Techno Light Edition | `dbdancem` | `dancemania_29lv160bt_00c222a7.bin` | 2,097,152 bytes | `7250a837` |
| Double Dance Mania: Mega 12 | `ddmmeg12` | `doubledancemania.bin` | 8,388,608 bytes | `fcffb21e` |
| Double Dance Mania: Supreme | `ddmsup` | `dancemaniasupreme.bin` | 8,388,608 bytes | `4066a36b` |
| Dance Dance Party Mix | `ddr33v` | `ddr33v.bin` | 8,388,608 bytes | `56c7015c` |
| Dance Dance Revolution Disney Mix | `ddrdismx` | `disney-ddr.bin` | 2,097,152 bytes | `17fb3abb` |
| Dance Dance Revolution Family Mat | `ddrfammt` | `ekara_ddr_ha010_81947.bin` | 2,097,152 bytes | `737d5d1a` |
| Dance Dance Revolution Strawberry Shortcake | `ddrstraw` | `straws-ddr.bin` | 2,097,152 bytes | `ce94e53a` |
| Decathlon | `decathln` | `decathlon.bin` | 4,194,304 bytes | `63c8e6b6` |
| Conic Electronic Multisport | `cmsport` | `mp0168.u1`, `tms1000_common2_micro.pla`, `tms1000_cmsport_output.pla` | 1,024 / 867 / 365 bytes | `0712a268`, `d33da3cf`, `7defa140` |
| Conic Electronic Basketball | `cnbaskb` | `mp0907`, `tms1000_common2_micro.pla`, `tms1000_cnbaskb_output.pla` | 1,024 / 867 / 365 bytes | `35f84f0f`, `d33da3cf`, `b4e28956` |
| Conic Electronic Football | `cnfball` | `mp0170`, `tms1000_common2_micro.pla`, `tms1000_cnfball_output.pla` | 1,024 / 867 / 365 bytes | `50e8a44f`, `d33da3cf`, `0af52f64` |
| Conic Electronic Football II | `cnfball2` | `mp1181`, `tms1100_common2_micro.pla`, `tms1100_cnfball2_output.bin` | 2,048 / 867 / 32 bytes | `4553a840`, `7cc90264`, `c51d7404` |
| Code Name: Sector | `cnsector` | `mp0905bnl_za0379`, `tms0970_common2_instr.pla`, `tms0970_common3_micro.pla`, `tms0980_common2_segment.pla`, `tms0980_cnsector_output.pla` | 1,024 / 782 / 860 / 157 / 352 bytes | `201036e9`, `e038fc44`, `059f5bb4`, `c03cccd8`, `c8bfb9d2` |
| Comp IV | `comp4` | `tmc0904nl_cp0904a`, `tms0970_common2_instr.pla`, `tms0970_comp4_micro.pla`, `tms0980_comp4_output.pla`, `tms0980_comp4_segment.pla` | 1,024 / 782 / 860 / 352 / 157 bytes | `6233ee1b`, `e038fc44`, `ee9d7d9e`, `144ce2d5`, `73426b07` |
| Who Wants to Be a Millionaire? (Character Options) | `comil` | `ukmillionaire.bin` | 4,194,304 bytes | `b7e8e126` |
| ColecoVision Flashback | `colecofl` | `colecovision_flashback_sst39vf1602c.u4` | 2,097,152 bytes | `f78849a2` |
| NEC PC-9801 | `pc9801` | the twelve `ruq?? 06.bin` IPL chips, `d23128c-17.bin`, `hn613128pac8.bin`, `kanji.bin` (`sound.rom` from `pc9801_26` optional) | 8 KB each / 2 KB / 4 KB / 1 MB (16 KB) | `12d6ea62` ... `348992b9`, `eea57180`, `b5a15b5c`, `2de4336f` (`80eabfde`) |
| NEC PC-9821 | `pc9821` | `font.rom` (`bios.rom`, `itf.rom` and `sound.rom` from `pc9801_26` optional) | 282 KB (288,768 bytes) (96 KB, 32 KB, 16 KB) | `a61c0649` (`34a19a59`, `dd4c7bb8`, `80eabfde`) |
| Fujitsu FM TOWNS | `fmtowns`, `fmtownsux`, `fmtownshr`, `fmtownssj` | none needed; optional: `fmt_sys.rom`, `fmt_dos.rom`, `fmt_fnt.rom`, `fmt_dic.rom` (all four together), `fmt_f20.rom`, `mytowns*.rom`, or the same dumps named FMT_SYS.ROM ... | 256 KB / 512 KB / 256 KB / 512 KB (512 KB, 32 bytes) | any dump (e.g. `afe4ebcf`, `112872ee`, `dd6fd544`, `82d1daa2`) |
| BeOS 5 (Pentium PC) | - | none needed; your own BeOS 5 (or 4.5) CD image for Intel PCs, added inside the machine with FILES | 100 to 700 MB | any |
| | | `342-0303-a.e8` (EF ROM) | 8 KB (8,192 bytes) | `95e10034` |
| | | `342-0265-a.chr` (video ROM) | 4 KB (4,096 bytes) | `2651014d` |
| | | `341-0027-a.p5` (Disk II boot PROM, `a2diskiing.zip`) | 256 bytes | `ce7144f6` |
| Basic Master Level 3 | `bml3` | `598 p16611.ic3`, `599 p16561.ic4`, `600 p16681.ic5`, `font.rom` | 8 KB x 3, 4 KB | `954b9bad`, `b27a48f5`, `fe3988a5`, `0b6f2f10` |
| Basic Master Level 3 Mark II / Mark 5 | `bml3mk2`, `bml3mk5` | as `bml3`, plus `kanji.rom` | + 128 KB | + `de99a726` |
| BOB-85 | `bob85` | `bob85.rom` | 768 bytes | `adde33a8` |
| BitGraph rev A | `bitgrpha` | `bg125.rom` | 32 KB | `b86c974e` |
| BitGraph rev B | `bitgrphb` | `bg2.32hi_u13.bin`, `bg2.32lo_u11.bin`, `bg2.32hi_u12.bin`, `bg2.32lo_u10.bin` (2.33 alpha; or the `bg517x` 3.0P set) | 8 KB each | `731df44f`, `46912afd`, `a282a2c8`, `6a702a96` |
| | | `master rev a 174b.u6` (adam zip), `keyboard.u2` (adam_kb), `printer.u2` (adam_prn) | 2 KB each | `035a7a3d`, `ef204746`, `e8db783b` |
| | | `adam disk u10 ad 31 rev a 09-27-84.u10` (adam_fdc) | 4 KB | `4b0b7143` |
| Air-Blaster Joystick | `airblsjs` | `airblsjs.bin` | 4 MB (4,194,304 bytes) | `d10a6a84` |
| Carl Edwards 99 | `carled99` | `carledwards.u2` | 4 MB (4,194,304 bytes) | `8921f13a` |
| Carl Edwards' Chase for Glory | `carlecfg` | `carledwardsracing.bin` | 1 MB (1,048,576 bytes) | `920f633e` |
| Altair 8800b | `al8800b` | `8800b front panel.bin` | 256 bytes | `8b462c1b` |
| Altair 8800b Turnkey | `al8800bt` | `turnmon.bin`, `88dskrom.bin` | 256 bytes each | `5c629294`, `7c5232f3` |
| AIM 65 | `aim65` | `aim65mon.z23`, `aim65mon.z22` | 4 KB each | `90e44afe`, `d01914b0` |
| Acorn System 1 | `acrnsys1` | `acrnsys1.bin` | 512 bytes | `43dcfc16` |
| Adventure Vision | `advision` | BIOS: `ins8048-11kdp_n.u5`, `cop411l-kcn_n.u8` | 1 KB, 512 bytes | `279e33d1`, `81e95975` |
| Casio Loopy | `casloopy` | BIOS: `hd6437021.lsi302`, `hn62434fa.lsi352` | 32 KB, 512 KB | `8c57ff9f`, `8f51fa17` |
| Nintendo DS | `nds` | none needed; optional: `bios7.rom`, `bios9.rom`, `firmware.bin` | 16 KB, 4 KB, 256 KB | `1280f0d5`, `2ab23573`, any |
| Nintendo DSi | not in MAME | `dsi_bios9.bin`, `dsi_bios7.bin`, `dsi_firmware.bin`, `dsi_nand.bin`, dumped from one console (the NAND with its "nocash footer") | 64 KB, 64 KB, 128 KB, 240 MB + 64 bytes | `bae84f6c`, `4316cc42`, any, any |
| VTech V.Smile | `vsmile` | BIOS: `vsmile_v103.bin` (`vsmile_v102.bin`, `vsmile_v100.bin` optional) | 2 MB each | `387fbc24` (`0cd0bdf5`, `205c5296`) |
| VTech V.Smile Motion | `vsmilem` | BIOS: `vsmilemotion.bin` (`vmotionbios.bin` optional) | 2 MB each | `60fa5426` (`427087ea`) |
| VTech V.Smile Baby | `vsmileb` | BIOS: `vsmilebabybios.bin` | 8 MB | `58d4caa0` |
| Amstrad CPC 6128 | `cpc6128` | `cpc6128.rom`, `cpcados.rom` (cpc6128.zip) | 32 KB, 16 KB | `9e827fe1`, `1fe22ecd` |
| Amstrad CPC 464 | `cpc464` | `cpc464.rom` (cpc464.zip); for disks also `cpcados.rom` (cpc6128.zip) | 32 KB, 16 KB | `40852f25`, `1fe22ecd` |
| Commodore Amiga CD32 | `cd32` | `391640-03.u6a` (cd32.zip) | 1 MB | `d3837ae4` |
| Apple IIGS (ROM 3) | `apple2gs` | `341-0728`, `341-0748`, `344s0047.bin` (apple2gs.zip) | 128 KB, 128 KB, 16 KB | `8d410067`, `18190283`, `2d541944` |
| Apple IIGS (ROM 01) | `apple2gsr1` | `342-0077-b` (apple2gsr1.zip), `344s0047.bin` (apple2gs.zip) | 128 KB, 16 KB | `42f124b0`, `2d541944` |
| Atari 2600, Atari 7800, Casio PV-1000 | `a2600`, `a7800`, `pv1000` | No BIOS: games only | - | - |
| Atari 5200 | `a5200` | `co19156.u8` (a5200.zip) | 2 KB | `4248d3e3` |
| Atari ST | `atarist` | `tos102uk.bin` (st_uk.zip; or `tos102.bin` of st.zip). Optional: `tos100uk.bin`, `tos104uk.bin` | 192 KB each | `3b5cd0c5` (`1a586c64`, `a50d1d43`) |
| Fairchild Channel F | `channelf` | `sl31253.rom`, `sl31254.rom` (channelf.zip) | 1 KB each | `04694ed9`, `9c047ba3` |
| Commodore CDTV | `cdtv` | `315093-02.u13`, `391008-01.u34`, `391009-01.u35` (cdtv.zip) | 256 KB, 128 KB each | `c4f0f55f`, `791cb14b`, `accbbc2e` |
| EACA Colour Genie EG2000 | `cgenie` | `cg_rom1.z1`, `cg_rom2.z2`, `cg_rom3.z3`, `cg_rom4.z4`, `cgenie1.fnt` (cgenie.zip). Optional: `cgenieg.fnt` | 4 KB each, 2 KB | `d3369420`, `73d2c9ea`, `3f358811`, `be235782`, `4fed774a` (`c3e60d57`) |
| Commodore 16 | `c16` | `318006-01.u3`, `318004-05.u4` (c16p.zip). For disks: `325302-01.uab4`, `901229-05 ae.uab5` (c1541.zip) or `318001-01.u4` (c1551.zip) | 16 KB each; 8 KB each, 16 KB | `74eaae87`, `71c07bd4`; `29ae9752`, `361c9f37`, `6d16d024` |
| Commodore Plus/4 | `plus4` | `318006-01.u23`, `318004-05.u24`, `317053-01.u25`, `317054-01.u26` (plus4p.zip). For disks: as the Commodore 16 | 16 KB each | `74eaae87`, `71c07bd4`, `4fd1d8cb`, `109de2fc` |
| Commodore PET 2001 | `pet2001` | `901465-01.ud6`, `901465-02.ud7`, `901465-03.ud9`, `901447-24.ud8`, `901447-10.uf10` (pet2001n.zip). For disks: `901468-14.uj1`, `901468-15.ul1`, `901468-16.uh1` (c4040.zip) for `.d64`, `901887-01.ul1`, `901888-01.uh1` (c8050.zip) for `.d80` and `.d82` | 4 KB (the last two 2 KB); 4 KB each, 8 KB each | `63a7fe4a`, `ae4cb035`, `f02238e2`, `e459ab32`, `d8408674`; `bc4d4872`, `b6970533`, `1f5eefb7`, `0073b8b2`, `de9b6132` |
| Commodore PET 4032 | `pet4032` | `901465-23.ud5`, `901465-20.ud6`, `901465-21.ud7`, `901465-22.ud9`, `901447-29.ud8`, `901447-10.uf10` (pet4016.zip). For disks: as the PET 2001 | 4 KB (the last two 2 KB) | `ae3deac0`, `0fc17b9c`, `36d91855`, `cc5298a1`, `e5714d4c`, `d8408674` |
| Commodore CBM 8032 | `cbm8032` | `901465-23.ud10`, `901465-20.ud9`, `901465-21.ud8`, `901465-22.ud6`, `901474-03.ud7`, `901447-10.ua3` (pet8032.zip). For disks: as the PET 2001 | 4 KB (the last two 2 KB) | `ae3deac0`, `0fc17b9c`, `36d91855`, `cc5298a1`, `5674dd5e`, `d8408674` |
| Compucolor II | `compclr2` | `v879.rom`, `chargen.uf6`, `chargen.uf7`, `82s123.ua1` (compclr2.zip). Optional: `v678.rom` | 16 KB, 1 KB each, 32 bytes | `4de8e652`, `7eef135a`, `2bee7cf6`, `27ae54bc` (`5e559469`) |
| RCA COSMAC VIP | `vip` | `cdpr566.u10`, `chip8.bin` (vip.zip) | 512 bytes each | `5be0a51f`, `438ec5d5` |
| VTech CreatiVision | `crvision` | `crvision.u20` (crvision.zip) | 2 KB | `c3c590c6` |
| DAI Personal Computer | `dai` | `dai.bin`, `dai00.bin`, `dai01.bin`, `dai02.bin`, `dai03.bin`, `nch.bin` (dai.zip) | 8 KB, 4 KB each | `ca71a7d5`, `fa7d39ac`, `cb5809f2`, `03f72d4a`, `c475c96f`, `a9f5b30b` |
| Nikko digiBLAST | `digiblast` | No BIOS: games only | - | - |
| Heathkit H8 | `h8` | `2708_444-13_pam8.rom` (h8_cpu_8080.zip), `2732_444-46_h19code.u437`, `2716_444-29_h19font.u420`, `2716_444-37_h19keyb.u445` (heath_tlb.zip), `mm5740aac.ic1` (mm5740.zip) | 1 KB, 4 KB, 2 KB, 2 KB, 450 bytes | `e0745513`, `f4447da0`, `d595ac1d`, `5c3e6972`, `aed404d3` |
| Heathkit H88 | `h88` | `2716_444-40_mtr88.u518` (h88.zip), and the H8's last four | 2 KB | `093afb79` |
| Heathkit H89 | `h89` | `2732_444-142_mtr90.u518`, `2716_444-19_h17.u520` (h89.zip), and the H8's last four | 4 KB, 2 KB | `c4ff47c5`, `26e80ae3` |
| Heathkit H11 | `h11` | the H8's last four | | |
| Atari Jaguar | `jaguar` | `jagboot.rom`, `jagwave.rom` (jaguar.zip) | 128 KB, 4 KB | `fb731aaa`, `7a25ee5b` |
| Java phone games | `j2me` | none needed | | |
| HP-85 | `hp85` | `romsys1.bin`, `romsys2.bin`, `romsys3.bin`, `rom000.bin`, `chrgen.bin`, `prt_chrgen.bin` (hp85.zip); for disks `rom320.bin` (mass.zip) and `1820-2437.bin` (hp82937.zip) | 8 KB each, `chrgen` 1 KB, the card 2 KB | `7724b1e9`, `50a85263`, `0df385f0`, `e13b8ae3`, `9c402544`, `abeaba27`; `9c03582c`, `687d1559` |
| HP-86B | `hp86b` | `romsys1.bin`, `romsys2.bin`, `romsys3.bin`, `rom000.bin`, `rom001.bin`, `rom320.bin`, `rom321.bin`, `chrgen.bin` (hp86b.zip), `1820-2437.bin` (hp82937.zip) | 8 KB each, `chrgen` 1.25 KB, the card 2 KB | `bfa473b8`, `2bc3ba4b`, `86bf3b8b`, `c3ca5c54`, `59a1616c`, `c921e2e4`, `e6e5cc91`, `e90fad22`, `687d1559` |
| IBM 5100 | `ibm5100` | `h2.ros`, `h4.ros`, `c4.ros`, `e2.ros`, `c2.ros`, `d2.ros`, `d4.ros`, `j2.ros` (ibm5100.zip) | | `36d11e3d`, `5d3eceb7`, `b1abeb4a`, `be4289c3`, `fba01c70`, `afb3ba33`, `a03570c9`, `428e5b66` |
| IBM 5110 | `ibm5110` | `l2_1.ros`, `l2_2a.ros`, `l2_2b.ros`, `f2_c.ros`, `f2_b.ros`, `e4.ros`, `g2.ros` (ibm5110.zip) | | `0355894f`, `46918be9`, `a69dd0c1`, `83beafb2`, `3ffb79b6`, `1e28db20`, `86e6a99c` |
| Interact Model One | `interact` | `interact.rom` (interact.zip) | 2 KB | `1aa50444` |
| KIM-1 | `kim1` | `6530-002.u2`, `6530-003.u3` (kim1.zip) | 1 KB each | `2b08e923`, `a2a56502` |
| Laser 200 | `laser200` | `vtechv12.u09`, `vtechv12.u10` (laser200.zip) | 8 KB each | `99412d43`, `e4c24e8b` |
| VZ-200 | `vz200` | `vtechv20.u09`, `vtechv20.u10` (laser210.zip) | 8 KB each | `cc854fe9`, `7060f91a` |
| Atari Lynx | `atarilynx` | none; `lynxa.bin` or `lynx.bin` (lynx.zip) if you have it | 512 bytes | `0d973c9d`, `e1ffecb6` |
| Microvision | `microvision` | none | | |
| JR-100 | `jr100` | `jr100.ic5` (jr100.zip) | 8 KB | `951d08a1` |
| JR-100U | `jr100u` | `jr100u.ic5` (jr100u.zip or jr100.zip) | 8 KB | `f589dd8d` |
| JR-200 | `jr200` | `rom1.bin`, `rom2.bin`, `char.rom` (jr200.zip) | 8, 8, 2 KB | `bfed707b`, `a1cb5027`, `cb641624` |
| JR-200U | `jr200u` | `basic.rom`, `jr200u.bin` (jr200u.zip), `char.rom` (jr200.zip) | 8, 8, 2 KB | `cc53eb52`, `37ca3080`, `cb641624` |
| MTX512 | `mtx512` | `mtx1a.9h`, `mtx1b.8h`, `mtx1c.10h` (mtx512.zip) | 8 KB each | `9ca858cc`, `87b4e59c`, `9d7538c3` |
| Meritum I Model 1 | `meritum1` | `rom_0.ic7` to `rom_6.ic13`, `char_gen.ic72` (meritum1.zip) | 2 KB each | `1ecf7205`, `ac297d99`, `a21d0d62`, `3a5ea239`, `2ba025d7`, `ed547445`, `650c0f47`, `626fb8b1` |
| Meritum I Model 2 | `meritum2` | `01.ic7`, `04.ic10`, `05.ic11`, `07.ic13`, `chargen.ic72` (meritum2.zip), and `rom_1.ic8`, `rom_2.ic9`, `rom_5.ic12` (meritum1.zip) | 2 KB each, letters 4 KB | `ed705a47`, `3610bdda`, `461fbf0d`, `044b1459`, `3dfc6439` |
| Microbee 16k | `mbee` | `bas510a.ic25`, `bas510b.ic27`, `bas510c.ic28`, `bas510d.ic30`, `charrom.ic13` (mbee.zip) | 4 KB each, letters 2 KB | `2ca47c36`, `a07a0c51`, `906ac00f`, `61727323`, `b149737b` |
| Microbee 32k IC | `mbeeic` | `bas522e.ic5`, `bas522e.ic10`, `charrom.bin`, `82s123.ic7` (mbeeic.zip); its other programs if you like | 8, 8, 4 KB, 32 bytes | `7896a696`, `b21d9679`, `1f9fcee4`, `61b9c16c` |
| Microbee Premium | `mbeeppc` | `bas529a.rom`, `bas529b.rom`, `charrom.bin` (mbeeppc.zip); its other programs if you like | 16, 8, 4 KB | `fe8242e1`, `a1bd986b`, `1f9fcee4` |
| Microtan 65 | `microtan65` | `tanbug23.k3`, `charset.rom` (mt65.zip), `basl.j2`, `basm.h2`, `bash.d3`, `toolkit.e2`, `xbug.g2` (tanbus_tanex.zip) | 2 and 4 KB | `7f29845d`, `3b3c5360`, `3e09d384`, `75105113`, `ee6e8412`, `bd87fd34`, `4a875dda` |
| Multi 8 | `multi8` | `basic.rom`, `font.rom`, if you have it `kanji.rom` (multi8.zip) | 32, 2, 128 KB | `2131a3a8`, `08f9ed0e`, `c3cb3ff9` |
| Nascom 1 | `nascom1` | `nasbugt4.rom`, `nascom1.ic16` (nascom1.zip) | 2 KB each | `f391df68`, `33e92a04` |
| Nascom 2 | `nascom2` | `nassys3.ic34`, `basic.ic43`, `nascom1.ic66`, `nasgra.ic54` (nascom2.zip); for disks `nasdos.rom`, and `zeap.rom`, `odebdis.rom` (nascom_socket.zip) | 2, 8, 2, 2 KB, 4 KB each | `6804e675`, `5cb5197b`, `33e92a04`, `2bc09d32` |
| TK-80 | `tk80` | `tk80-1.bin`, `tk80-2.bin`, `tk80-3.bin` (tk80.zip) | 256 bytes each | `897295e4`, `d54480c3`, `8d4b02ef` |
| TK-80BS | `tk80bs` | `tk80.dummy`, `ext.11`, `lv2basic.11`, `bsmon.11`, `font.rom` (tk80bs.zip); the `.10` and `.l1` files for its other BASICs | | `553b25ca`, `bd5c5169`, `3df9a3bd`, `fca7a609`, `94d95199` |
| HP 48SX | `hp48sx` | `sxrom-j` (hp48sx.zip) | 256 KB | `1a6378ef` |
| HP 48GX | `hp48gx` | `gxrom-r` (hp48gx.zip) | 512 KB | `00ee1a62` |
| HP 49G | `hp49g` | `hp49gv119.rom` (hp49g.zip) | 2 MB | `75218a18` |
| Glulx | `glulx` | none needed | | |
| Hugo | `hugo` | none needed | | |
| GamePark GP32 | `gp32` | `gp32166m.bin` (gp32.zip). Optional: `gp32157e.bin` | 512 KB each | `4548a840` (`b1e35643`) |
| Nintendo Game Boy | `gameboy` | none needed. Optional: `dmg_boot.bin` (gameboy.zip), `gbc_boot.1`, `gbc_boot.2` (gbcolor.zip) | 256, 256, 1,792 bytes | `59c8598e`, `779ea374`, `f741807d` |
| Nintendo Game Boy Color | `gbcolor` | none needed. Optional: `gbc_boot.1`, `gbc_boot.2` (gbcolor.zip) | 256, 1,792 bytes | `779ea374`, `f741807d` |
| Nintendo Game Boy Advance | `gba` | none needed. Optional: `gba.bin` (gba.zip) | 16 KB | `81977335` |
| FreeBSD 4.11 (Pentium PC) | `freebsd` | none needed; FreeBSD's free `4.11-RELEASE-i386-disc2.iso`, added inside the machine with FILES | 325 MB | any |
| Exelvision EXL 100 | `exl100` | `exl100in.bin`, `exl100_7041.bin` (exl100.zip) | 2 KB, 4 KB | `049109a3`, `38f6fc7a` |
| Mattel Intellivision | `intv` | `exec.bin` (intv.zip), `ro-3-9503-003.u21` (stic.zip). Optional: `sp0256-012.bin` (intv_voice.zip, speech) | 8 KB, 2 KB, 2 KB | `cbce86f7`, `683a4158` (`0de7579d`) |
| Mattel Intellivision II | `intv2` | `ro-3-9506-010.ic6` (intv2.zip), the others as the Intellivision | 8,704 bytes | `dd7e1237` |
| Intellivision with the Entertainment Computer System | `intvecs` | as the Intellivision, and `ecs_rom.20`, `ecs_rom.70`, `ecs_rom.e0` (intv_ecs.zip) | 8 KB each | `5f9d05e5`, `46bb1f48`, `c2ebcd90` |
| Epoch Super Cassette Vision | `scv` | `upd7801g.s01`, `epochtv.chr.s02`, `upd1771c-017.s03` (scv.zip) | 4 KB, 1 KB, 1 KB | `7ac06182`, `db521533`, `975bd68d` |
| Epoch Game Pocket Computer | `gamepock` | `egpcboot.bin` (gamepock.zip) | 4 KB | `ee1ea65d` |
| Tiger Game.com | `gamecom` | `internal.bin`, `external.bin` (gamecom.zip) | 4 KB, 256 KB | `a0cec361`, `e235a589` |
| Dragon 32 | `dragon32` | `dragon_data_ltd_1-0.ic18`, `dragon_data_ltd_1-1.ic17` (dragon32.zip). Optional: `ddos10.rom` (dragon_fdc.zip, for disks) | 8 KB each | `e192b3eb`, `0e1d7bf0` (`b44536f6`) |
| Dragon 64 | `dragon64` | `d64_1.rom`, `d64_2.rom` (dragon64.zip). Optional: `ddos10.rom` | 16 KB each | `60a4634c`, `17893a42` |
| Fujitsu FM-7 | `fm7` | `fbasic300.rom`, `subsys_c.rom`, and `tl11-11.m152` or both `boot_bas.rom` and `boot_dos_a.rom` (fm7.zip). Optional: `kanji.rom` | 31, 10, 2 KB or 2 x 512 bytes, 128 KB | `87c98494`, `24cec93f`, `3585ea2a` or `c70f0c74` and `bf441864` (`62402ac9`) |
| Fujitsu FM77AV | `fm77av` | `initiate.rom`, `fbasic30.rom`, `subsys_a.rom`, `subsys_b.rom`, `subsyscg.rom` (fm77av.zip), `subsys_c.rom` and, optional, `kanji.rom` (fm7.zip) | 8, 31, 8, 8, 8, 10, 128 KB | `785cb06c`, `a96d19b6`, `e8014fbb`, `9be69fac`, `e9f16c42`, `24cec93f` |
| Exidy Sorcerer | `sorcerer` | `exmo1-1.1e`, `exmo1-2.2e`, `exchr-1.20d` (sorcerer.zip). Optional: `exidy standard basic v1.rom` (basicpac.zip, for programs in BASIC) | 2 KB, 2 KB, 1 KB, 8 KB | `ac924f67`, `ead1d0f6`, `4a7e1cdd` (`3468d561`) |
| Galaksija | `galaxy` | `rom_a_v29.dd8`, `rom_b_v5.dd9`, `chr_mipro.dd3` (galaxy.zip). Optional: `chr_eling.dd3` | 4 KB, 4 KB, 2 KB | `e6853bc1`, `5dc5a100`, `fd77b6d2` (`5c3b5bb5`) |
| Jupiter Ace | `jupace` | `rom-a.z1`, `rom-b.z2` (jupace.zip) | 4 KB each | `dc8438a5`, `4009f636` |
| Mattel Aquarius | `aquarius` | `aq_s2.u2`, `aq2.u5` (aquarius.zip) | 8 KB, 2 KB | `5cfa5b42`, `e117f57c` |
| Enterprise 64 | `ep64` | `9256ds-0038_enter05-23-a.u2` (ep64.zip). Optional: `9128ds-0237_enter08-46-a.u1` (BASIC), `exdos13.rom` (ep64_exdos.zip, for disks) | 32 KB, 16 KB, 32 KB | `d421795f` (`683cf455`, `d1d7e157`) |
| Enterprise 128 | `ep128` | `9256ds-0019_enter08-45-a.u2` (ep128.zip). Optional: as the Enterprise 64 | 32 KB | `982a3b44` |
| Philips CD-i | `cdi` | `cdi220b.rom` (cdimono1.zip); or `cdi200.rom`, `cdi220.rom` of the same set | 512 KB each | `279683ca` (`40c4e6b9`) |
| Acorn Atom | `atom` | `abasic.ic20`, `afloat.ic21` (atom.zip) | 8 KB, 4 KB | `289b7791`, `81d86af7` |
| Camputers Lynx 48K | `lynx48k` | `lynx48-1.ic46`, `lynx48-2.ic45` (lynx48k.zip) | 8 KB each | `56feec44`, `d894562e` |
| Camputers Lynx 96K | `lynx96k` | `lynx9646.ic46`, `lynx9645.ic45`, `lynx9644.ic44` (lynx96k.zip) | 8 KB, 8 KB, 4 KB | `f86c5514`, `f596b9a3`, `4b96b0de` |
| Camputers Lynx 128K | `lynx128k` | `lynx128-1.ic1`, `lynx128-2.ic2`, `lynx128-3.ic3` (lynx128k.zip) | 8 KB each | `65d292ce`, `23288773`, `9827b9e9` |
| Bandai RX-78 Gundam | `rx78` | `ipl.rom` (rx78.zip) | 8 KB | `a194ea53` |
| Emerson Arcadia 2001 | `arcadia` | No BIOS: games only (`.bin`) | up to 20 KB | - |
| Matra & Hachette Alice 32 / Alice 90 | `alice32`, `alice90` | `alice32.rom`, `charset.rom` (alice32.zip or alice90.zip) | 16 KB, 8 KB | `c3854ddf`, `b2f49eb3` |
| Apple I | `apple1` | `apple-a2.a2`, `apple-a1.a1`, `s2513.d2` (apple1.zip) | 256, 256, 512 bytes | `254bfb95`, `434f8ce6`, `a7e567fc` |
| Apple I | `apple1` | Cassette card (optional): `apple-a3.3`, `apple-a4.4` (a1cass.zip) | 256 bytes each | `6eae8f52`, `94efa977` |
| Luxor ABC 80 | `abc80` | `za3508_9913.a4`, `za3507_9913.a3`, `za3509_9913.a2`, `za3506_9913.a5` (abc80.zip) | 4 KB each | `1502ba5b`, `d224412a`, `bc8860b7`, `e2afbf48` |
| Luxor ABC 80 | `abc80` | `abc80_11.k5`, `abc80_12.j3`, `abc80_21.k2`, `abc80_22.k1` (abc80.zip) | 256, 256, 512, 512 bytes | `e4f7e018`, `6c46811c`, `445a45b9`, `74de7a0b` |
| Luxor ABC 80 | `abc80` | Disks (optional): `abcdos.3d` (abc_fd2.zip) | 4 KB | `2cb2192f` |
| Amstrad PCW 8256 | `pcw8256` | `40026.ic701` (pcw8256.zip) | 1 KB | `ee8890ae` |
| Amstrad PCW 9512 | `pcw9512` | `40103.ic109` (pcw9512.zip) | 8 KB | `a64d450a` |
| Acorn Electron | `electron` | BASIC and OS: `os_basic.ic2` (MAME's electron.zip) | 32 KB | `b997f9cb` |
| Acorn Electron | `electron` | Plus 3 (optional, for ADFS discs): `adfs.rom` (electron_plus3.zip) | 16 KB | `3289bdc6` |
| Acorn Electron | `electron` | Plus 3 (optional, for DFS discs): `acp_dfs1770_210.rom` (electron_plus3.zip) | 16 KB | `b0661992` |
| Acorn Electron | `electron` | Plus 1 (optional, for its joystick): `plus1.rom` (electron_plus1.zip) | 4 KB | `ac30b0ed` |
| Sega Game Gear | `gamegear` | `majbios.rom` (optional: the boot ROM of late consoles) | 1 KB | `0ebea9d4` |
| Arduboy | `arduboy` | No BIOS: games only (`.hex`, `.arduboy`) | - | - |
| Arduboy FX | `arduboyfx` | No BIOS: games only (`.arduboy`, `.hex`, or a `.zip` of a `.hex` and its `.bin`) | up to 20 MB | - |
| Sega Master System | `sms` | No BIOS: cartridges only (`.sms`) | up to 8 MB | - |
| Sega Genesis | `genesis` | No BIOS: cartridges only (`.md`, `.gen`, `.bin`, `.smd`) | up to 16 MB | - |
| Nintendo Entertainment System | `nes` | No BIOS: cartridges only (`.nes`) | up to 8 MB | - |
| Sony HB-75P (MSX) | `hb75p` | `75pbios.ic42`, `75pnote.ic44` | 32 KB, 16 KB | `e9ccd789`, `492b12f8` |
| Sony HB-F700P (MSX2) | `hbf700p` | `700pbios.rom.ic5`, `700pext.ic6` | 32 KB each | `b31c851d`, `63e1bffc` |
| Sony HB-F1XV (MSX2+) | `hbf1xv` | `hb-f1xdj_main.rom`, `f1xvfirm.rom`, `f1xvkfn.rom` | 128 KB, 1 MB, 256 KB | `d89bab74`, `77be583f`, `7016dfd0` |
| Palm m515 | `palmm515` | `palmos41-en-m515.rom` | 4 MB | `6e143436` |
| Palm IIIc | `palmiiic` | `palmiiic40-en.rom` | 2 MB | `6b2a5ad2` |
| Palm Vx | `palmvx` | `palmvx41-en.rom` (`palmvx40-en.rom`, `palmvx33-en.rom` optional: other versions of Palm OS) | 2 MB each | `e59f4dff` (`488e4638`, `3fc0cc6d`) |
| Palm III | `palmiii` | `palmos33-en-iii.rom` (`palmos30-en.rom` optional) | 2 MB each | `1eae0253` (`6f461f3d`) |
| ColecoVision | `coleco` | BIOS: `313_10031-4005_73108a.u2` (the Adam's `os7.u2` is the same file) | 8 KB | `3aa93ef3` |
| ColecoVision (PAL) | `colecop` | BIOS: `r72114a_8317.u2` | 8 KB | `d393c0cc` |
| MP1000 | `apfm1000` | BIOS: `apf_4000.rom`; cartridges optional | 2 KB | `cc6ac840` |
| Compact Vision TV Boy | `ctvboy` | No BIOS: cartridges only (4 KB each; MAME's zips work) | 4 KB | - |
| Cassette Vision | `cassvisn` | No BIOS: cassettes only (MAME's zips, each with a `prog` and a `pat` file, or a pack of PD777 `.cpp` files) | 5 KB | - |
| | | Plus your own cartridge dumps (4 KB each), added as games | - | - |
| Atari Flashback | `afbm7800` | `atariflashbackmini7800.bin` | 1 MB (1,048,576 bytes) | `da4d9483` |
| 4 Player System 10-in-1 | `abl4play` | `abl4play.bin` | 8 MB (8,388,608 bytes) | `5d57fb70` |
| Pinball | `ablpinb` | `abl_pinball.bin` | 2 MB (2,097,152 bytes) | `b2ce20fb` |
| Super Ping Pong | `ablping` | `abl_pingpong.bin` | 2 MB (2,097,152 bytes) | `b31de1fb` |
| TV Games Baseball | `bb6578` | `tv game baseball.bin` | 512 KB (524,288 bytes) | `dec862b2` |
| Pet Rescue | `barbpet` | `barbiepetrescue.u3` | 2 MB (2,097,152 bytes) | `a740b19d` |
| Motion Gear: Night City Fighter | `batvgc` | `batvgc.bin` | 8 MB (8,388,608 bytes) | `513a5625` |
| Bassmate Computer | `bassmate` | `bm-501.program`, `bm-501.melody`, `bassmate_top.svg`, `bassmate_bottom.svg` | 4 KB, 256 bytes, 42,305 and 19,775 bytes | `9bdd0501`, `fbe15600`, `0cc056fe`, `9561d52d` |
| Double Players Mini Joystick 80-in-1 | `ablmini` | `ablmini.bin` | 8 MB (8,388,608 bytes) | `e65a2c3a` |
| Joystick 14-in-1 | `ablwikid` | `mx29f1610atc.u2` | 2 MB (2,097,152 bytes) | `f16abf79` |
| Wireless Tennis | `abltenni` | `ablpnpwirelesstennis.bin` | 4 MB (4,194,304 bytes) | `66bd8ef1` |
| Backyard Baseball & Soccer | `backybbs` | `backyardbs.bin` | 4 MB | `9c378f27` |
| Zunou Family Mattore | `ban_krkk` | `quiz.bin` | 4 MB | `6f51180a` |
| Naruto Ninja Taikan | `ban_naru` | `naruto.bin` | 8 MB | `e3465ad2` |
| Fire Crisis (Blue Dragon) | `ban_bldj` | `bldj.u2` | 8 MB | `aa865fe3` |
| Dragon Ball Z: Battle Taikan Kamehameha | `ban_dbz` | `dbz.u2a` | 8 MB | `7e535ea2` |
| Dragon Ball Z: Battle Taikan Kamehameha 2 | `ban_db2j` | `db2j.u3` | 8 MB | `7362ac0d` |
| Onmyou Taisenki | `ban_omt` | `otmj.bin` | 4 MB | `1c1dc6fb` |
| Punch Battle | `ban_onep` | `onepiece.bin` | 8 MB | `c5cb5a5f` |
| Ongeki Battle | `ban_ordj` | `ordj.u2` | 8 MB | `78fbb00f` |
| Issho ni Henshin! | `ban_pr2j` | `pr2j.u2` | 8 MB | `e46bf811` |
| Tamagotchi School Senshuken | `ban_tam2` | `tvgametamagotchi2.bin` | 8 MB | `cc4322fa` |
| Narikiri Fight | `ban_ult` | `ultraman.u1` | 8 MB | `bc2a94fb` |
| Miracle Parade | `ban_dn1j` | `dn1j.u2` | 8 MB | `0a0cef0f` |
| Gekiwaza Shuutoku | `ban_gkrj` | `gkrj.u2` | 4 MB | `d9ffe41a` |
| Daikaijuu Battle | `ban_um2j` | `um2j.u1` | 8 MB | `88ea8e50` |
| Mission Start (Boukenger) | `ban_bkgj` | `bkgj.u2` | 4 MB | `a59ce23c` |
| Keroro Dotabata Daikessen | `ban_krrj` | `krrj.u2` | 4 MB | `16f0fe78` |
| Bistro Kids | `bistro` | `bistro.u2` | 2 MB | `40865e05` |
| Kick Boxing | `ablkickb` | `ablkickboxing.bin` | 8 MB (8,388,608 bytes) | `61394c45` |
| Arcade 3D 15-in-1 | `arcade3d` | `arcade3d.u3` | 8 MB (8,388,608 bytes) | `130843a5` |
| Mini Arcade Console 10-in-1 | `arcade10` | `st2x_internal_type1.bin`, `25q40.bin` | 8 KB, 512 KB | `f4dc1fc2`, `62784666` |
| TM 990/189 University Board | `990189` | `990-469.u32` | 2 KB (2,048 bytes) | `08df7edb` |
| | | `990-469.u33` | 4 KB (4,096 bytes) | `e9b4ac1b` |
| TM 990/189 + Video Board | `990189v` | the two `990189` files, plus `demo1000.u13` | 2 KB (2,048 bytes) | `c0e16685` |
| | | `demo1800.u11` | 2 KB (2,048 bytes) | `8737dc4b` |
| 1200XL Home Computer | `a1200xl` | `co60616b.rom` | 8 KB (8,192 bytes) | `6e29ec8d` |
| | | `co60617b.rom` | 8 KB (8,192 bytes) | `d73ce29a` |
| 800 Home Computer | `a800` | the three `a400` files: `co12399b.rom`, `co12499b.rom`, `co14599b.rom` | 2 + 4 + 4 KB | as `a400` |
| 800 Home Computer (PAL) | `a800pal` | `co12399b.rom` (in the `a800` zip: import that too), `co15199.rom`, `co15299.rom` | 2 + 4 + 4 KB | as `a400pal` |
| 800XL / 800XL (PAL) | `a800xl`, `a800xlp` | `co60302a.rom` (BASIC) | 8 KB (8,192 bytes) | `f0202fb3` |
| | | `co61598b.rom` (OS) | 16 KB (16,384 bytes) | `1f9cd270` |
| 600XL | `a600xl` | `co62024.rom` (OS) | 16 KB (16,384 bytes) | `643bcc98` |
| | | `co60302a.rom` (BASIC; in the `a800xl` zip: import that too) | 8 KB (8,192 bytes) | `f0202fb3` |
| 65XE | `a65xe` | `co24947a.rom` (BASIC) | 8 KB (8,192 bytes) | `7d684184` |
| | | `co61598b.rom` (OS; in the `a800xl` zip: import that too) | 16 KB (16,384 bytes) | `1f9cd270` |
| 800XE | `a800xe` | `co24947a.rom` (BASIC) | 8 KB (8,192 bytes) | `7d684184` |
| | | `c300717.rom` (OS) | 16 KB (16,384 bytes) | `29f133f7` |
| A7000 | `a7000` | `1203,101-01.bin` | 2 MB (2,097,152 bytes) | `2eeded56` |
| | | `1203,102-01.bin` | 2 MB (2,097,152 bytes) | `6db87d21` |
| A7000+ | `a7000p` | `1203,261-01.bin` | 2 MB (2,097,152 bytes) | `8e3c570a` |
| | | `1203,262-01.bin` | 2 MB (2,097,152 bytes) | `cf4615b4` |
| BBC Model A | `bbca` | `os12.rom` | 16 KB (16,384 bytes) | `3c14fc70` |
| | | `basic2.rom` | 16 KB (16,384 bytes) | `79434781` |
| | | `saa5050` (teletext characters, `saa5050.zip`) | 960 bytes | `201490f3` |
| BBC Model B | `bbcb` | `os12.rom` | 16 KB (16,384 bytes) | `3c14fc70` |
| | | `basic2.rom` | 16 KB (16,384 bytes) | `79434781` |
| | | `dnfs120.rom` (disc system, `bbc_acorn8271.zip`) | 16 KB (16,384 bytes) | `8ccd2157` |
| | | `saa5050` (teletext characters, `saa5050.zip`) | 960 bytes | `201490f3` |
| BBC Model B (US) | `bbcb_us` | `usmos10.rom` | 16 KB (16,384 bytes) | `c8e946a9` |
| | | `usbasic3.rom` | 16 KB (16,384 bytes) | `161b9539` |
| | | `usdnfs10.rom` | 16 KB (16,384 bytes) | `7e367e8c` |
| | | `viewa210.rom` | 16 KB (16,384 bytes) | `4345359f` |
| | | `saa5050` (teletext characters, `saa5050.zip`) | 960 bytes | `201490f3` |
| BBC B+ 64K / B+ 128K | `bbcbp`, `bbcbp128` | `bpos2.ic71` | 32 KB (32,768 bytes) | `9f356396` |
| | | `ddfs223.rom` | 16 KB (16,384 bytes) | `7891f9b7` |
| | | `saa5050` (teletext characters, `saa5050.zip`) | 960 bytes | `201490f3` |
| BBC Master 128 / Turbo / 512 | `bbcm`, `bbcmt`, `bbcm512` | `mos320.ic24` | 128 KB (131,072 bytes) | `0f747ebe` |
| | | `mos320.cmos` | 64 bytes | `c7f9e85a` |
| | | Master Turbo: `65c102_boot_110.rom` (`bbc_tube_65c102.zip`) | 4 KB (4,096 bytes) | `ad5b70cc` |
| | | Master 512: `m512_lo_ic31.rom` (`bbc_tube_80186.zip`) | 8 KB (8,192 bytes) | `c0df8707` |
| | | Master 512: `m512_hi_ic32.rom` (`bbc_tube_80186.zip`) | 8 KB (8,192 bytes) | `e47f10b2` |
| | | `saa5050` (teletext characters, `saa5050.zip`) | 960 bytes | `201490f3` |
| BBC Master Econet Terminal | `bbcmet` | `mos400.ic24` | 64 KB (65,536 bytes) | `81729034` |
| | | `mos400.cmos` | 50 bytes | `fff41cc5` |
| | | `saa5050` (teletext characters, `saa5050.zip`) | 960 bytes | `201490f3` |
| BBC Master Compact | `bbcmc` | `mos510.ic49` | 64 KB (65,536 bytes) | `9a2a6086` |
| | | `saa5050` (teletext characters, `saa5050.zip`) | 960 bytes | `201490f3` |
| | | Plus your own discs (`.ssd` `.dsd`; Masters also `.adf` `.adl` `.img`) and tapes (`.uef` `.csw`) | - | - |
| 400 Home Computer | `a400` | `co12399b.rom` | 2 KB (2,048 bytes) | `6a5d766e` |
| | | `co12499b.rom` | 4 KB (4,096 bytes) | `d818f3e8` |
| | | `co14599b.rom` | 4 KB (4,096 bytes) | `c1690a9b` |
| 400 Home Computer (PAL) | `a400pal` | `co12399b.rom` (in the `a400` zip: import that too) | 2 KB (2,048 bytes) | `6a5d766e` |
| | | `co15199.rom` | 4 KB (4,096 bytes) | `8e547f56` |
| | | `co15299.rom` | 4 KB (4,096 bytes) | `be55b413` |
| 130XE Home Computer | `a130xe` | `co24947a.rom` (BASIC) | 8 KB (8,192 bytes) | `7d684184` |
| | | `co61598b.rom` (OS; MAME keeps it in the `a800xl` zip, so import that zip too) | 16 KB (16,384 bytes) | `1f9cd270` |
| | | Plus your own software: `.atr` `.xfd` `.atx` `.dcm` `.pro` disks, `.xex` `.com` programs, `.car` / `.rom` cartridges, `.cas` tapes | - | - |
| PC 7300 / 3B1 Desktop | `3b1` | `72-00616.14c` | 8 KB (8,192 bytes) | `c61f7ae0` |
| | | `72-00617.15c` | 8 KB (8,192 bytes) | `4e93ff40` |
| | | Plus your own 3B1 system floppies (`.imd` ImageDisk, or raw `.img`), inserted from the disk menu | - | - |

MAME artwork, samples, BIOS files and parent sets are not needed.

## Incomplete machines

A few machines start but can't yet be used as intended; they carry an INCOMPLETE tag in the machine list,
with what's missing on their page: `gizmondo`, `btm2105`, `bkrankp`, `bratzlfe`.

## Starting a machine from another app

Launchers and game trackers can start a machine directly:

```
action:  com.hcode91.pocket.LAUNCH_GAME
target:  com.hcode91.pocketplug (its launcher activity)
extra:   game_id = the set name, e.g. "168pcase"
         or, for a cartridge machine, "set/cartridge title", e.g. "1292apvs/Grand Prix"
```

If the machine's files aren't imported yet, or a cartridge machine has more than one cartridge and
none was named, its page opens instead so you can sort it out there.

## Achievements

Machines with a rules file in `app/src/main/assets/achievements/<machine id>.txt` have achievements. They're checked against the machine's own memory every frame; an unlock slides a banner in at the top of the screen, and the menu lists them all with their XP and when you got them. Machines added from 0.86 come with a few each; the first was the Galaxian tabletop (`bgalaxn`).

Each line of a rules file is `id | title | description | xp | rule`. A rule compares memory reads such as `u8[0x10]`, `bcd16[0x20]` or `dig[0,1,2,3]` (decimal digits kept one per nibble, as 4-bit CPUs do) with numbers, joins conditions with `&&` and alternatives with `||`, and can require them to hold for a number of frames with `@N`. The full syntax is in `app/src/main/cpp/common/achievements.h`. An achievement only unlocks after its rule has been false at least once, so memory left over from power-on or a loaded state can't unlock it.

Other apps can read the list and the unlocks, read-only, from `content://com.hcode91.pocketplug.achievements/achievements` (add `?machine=<id>` for one machine). The columns are `machine`, `id`, `title`, `description`, `xp`, `unlocked` (0 or 1) and `unlocked_at` (milliseconds, 0 while locked).

To test rules on a PC, `ACH=rules.txt ./tools/headless <id> <rom dir> <frames> <out dir> "<inputs>"` prints each unlock with its frame. `MEMHEX=n` prints the first n bytes of memory every `EVERY` frames and `MEMDUMP=1` writes every memory region to the output directory, for finding where a game keeps its score.


### RetroAchievements

One sign-in serves every machine: the 🏆 button at the top of the main screen, or any of these machines' menus. It's kept until you sign out. Without a connection it's tried again while you play.

The Amstrad CPC, the Arcadia 2001, the VC 4000 family, the Arduboy and Arduboy FX, Master System, Genesis, Game Gear, NES, Nintendo DS and DSi, ColecoVision, the three Sony MSX computers and the Apple //e work with [RetroAchievements](https://retroachievements.org), through the rcheevos library, in softcore mode only (save states and everything else stay available; unlocks count towards your softcore score). Sign in from the machine's menu with your retroachievements.org account; only the sign-in token RetroAchievements returns is kept on the phone, not the password. When a disk is booted, its contents are hashed to identify the game, and its achievements are checked every frame against the machine's main and auxiliary RAM. Unlocks show the same banner as PocketPlug's own achievements, and ones earned offline are sent when the connection comes back.

To test on a PC, `RA="<user>:<token>:<console id>:<game file>" ./tools/headless ...` signs in, identifies the game and prints the requests rcheevos would send.

RetroAchievements' progress (counters and conditions part-way through) is saved beside each save state (`<state>.ra`) and restored with it, so loading a state doesn't restart achievements that build up over time. The machine list's 🏆 Achievements filter shows every machine with achievements of either kind.

## Nintendo DS and DSi

- **Screens:** both the same size and as large as they fit, one above the other or, sideways, next to each other, with see-through buttons. The menu can stretch each to exactly half the display, make one larger, or draw the console around them. HIDE takes the buttons away (for stylus games) and ✚ brings them back; they start hidden when a gamepad is connected.
- **Two displays** (AYN Thor and others): the upper screen on one, the touch screen on the other; "Swap the screens" turns them round.
- **Microphone:** hold MIC (or L2) to blow; the menu can use the phone's microphone instead. **Cameras** (DSi): the phone's, only while a program uses them.
- **Saves:** `<game>.sav`, written a moment after the game saves, with import and export in the menu. A DSiWare game's file holds its public, private and banner saves.
- **The DSi's NAND** is opened read-only. A DSiWare game is installed in memory on top of it each time and started without the menu; what it writes goes to its save file, and a save state carries every changed sector, so the game's memory and storage always match. The DSi Menu keeps its own changes (settings, photos) as `DSi Menu.sav`. A state only loads with the NAND it was made with.
- Everything of melonDS's own is in `third_party/melonds/src`, PocketPlug's side in `third_party/melonds/pp` and `cores/nds`.

## Fast forward

Every machine can run faster than real time: tap the » button (drag it to move it; it remembers where, per machine), hold a gamepad's right trigger, or use the menu's Fast forward item to pick 2×, 4×, 8× or as fast as the phone manages, or to hide the button. Sound is muted while fast-forwarding. Heavy machines only go as fast as the phone allows.

## Big screens, handhelds and two screens

- **Resize the screen** (menu): drag the corners or sides of the picture to any size and shape, or drag its middle to move it. Works on every machine with a screen: those shown on a TV, handhelds, computers, and LCD and LED games (these keep their shape unless you tap "Shape: kept"). The DS and DSi have an entry for each of their two screens. Touch still works on the enlarged picture. Machines with only a few lamps have nothing to resize. Controls stay on top of the picture, see-through where they cover it. Remembered per machine, separately upright and sideways; Reset puts it back.
- **Fill the screen:** on a landscape screen with real buttons (a handheld like the Retroid Pocket, or a phone turned sideways with a controller), the machine's picture alone can fill the display at its proper shape, played with the buttons; tap the picture (or press Back) for the menu. It's on by itself on handhelds whose screen is landscape and have built-in controls, and can be switched for each machine from the menu ("Fill the screen" / "Show the skin and its controls"). Machines whose display is a few lamps or segments always show their skin.
- **Two screens:** on dual-screen devices (Retroid Pocket Duo, AYN Thor), or with a TV, a monitor or Android's simulated second display, the game picture fills the main screen and the controls go on the other one. The TV + controller machines are split properly (only the controller moves; thanks to xXJSONDeruloXx); every other machine shows its whole skin, with its controls, on the second screen. The second screen never takes the buttons' focus. "Swap the screens" in the menu turns that round (the picture on a TV, a monitor or a screen you can't touch, the controls on the phone), and "Dual screen" turns it off. To try it on any phone: Developer options → Simulate secondary displays.

## Files kept in cloud storage

A machine's ROM set (or a console's BIOS) and its games can stay in your cloud storage instead of on the phone: on the machine's page, tap ☁ and pick files with Google Drive (or any app in Android's file picker), or paste a MEGA file or folder link (with its key, the part after `#`). PocketPlug checks them once, keeps only the references, and fetches them each time the machine starts:

- ROM sets and small games are read into memory files (Android 11 and later: `memfd`), handed to the machine and gone when it closes; nothing is written to storage. On Android 8 to 10 a cache file is used for a moment and deleted as soon as it's open.
- Big games (discs and whole-game zips, or anything over 192 MB) are streamed: the machine reads from a file whose reads are answered from the cloud, 1 MB at a time. A zipped disc's compressed tracks are unpacked into memory, not beside it. These need a steady connection while you play.
- MEGA files are downloaded and decrypted by PocketPlug itself (AES-128 in counter mode with the link's key), so any part of a file can be fetched on its own.
- Save states, in-game saves and other progress are still saved on the phone. Google Drive's own app may keep its usual cache of files it has opened.
## Using it

1. Install the APK from the latest GitHub Actions run (artifact **PocketPlug-apk**).
2. Tap **Import ROM** on a machine and pick your dump. A MAME set `.zip`, a `.7z`
   or the raw ROM file (e.g. `110songdancemat.bin`) all work. The checksum is
   compared with MAME's.
3. Tap **Play**.

Cartridge consoles (like the 1292 APVS) have a game library instead (compatible
consoles such as the 1292 and 1392 share one): tap
**Add games** and pick a cartridge dump, a .zip/.7z of dumps, or a whole MAME
software-list zip (e.g. `vc4000.zip`). Known cartridges get their proper titles.
Tap a game to play it, hold it to remove it.

Machines that need more than starting up (installing an operating system,
loading your own disks, setting a clock) show **Getting started** steps in a
small card over the machine the first time. ✕ shrinks it to a round **?**
bubble: drag it out of the way, tap it to read the steps again. "Hide for this
machine" puts it away; **Getting started steps** in the menu brings it back.

### 1292 APVS controls

The console panel has **OFF/ON** (power-cycles the console), **RESET**,
**START** and **GAME SELECT**, and the cartridge in the slot shows the current
game's name. The 1292 and 1392 each look like their real consoles. Each hand
controller has an analog joystick (it springs back to centre), the 12-key
keypad (1-9, CL, 0, EN) and a FIRE button. On the real controllers the fire
button is wired to key 2, so it lights that key too. Most games are chosen with
GAME SELECT and started with START.

Some cartridges check their inputs only now and then (Cockpit, for example,
looks about every 1.4 seconds), so the core keeps a quick tap held until the
game has read it. In Cockpit, GAME SELECT picks the difficulty and keypad
**3** starts the flight; START isn't used.

Gamepad/keyboard: left stick, D-pad or arrows for player 1's joystick, the right
stick for player 2's; A/B/Space for fire; Start/Select; number keys for the
keypad, Backspace/X for CL and Enter/Y for EN.

### Retro Dance Mat controls

The mat on screen is drawn like the real vinyl mat and is multi-touch, so
two-arrow jumps work. **SELECT** (red, top left) is the game's back button and
**START** (blue, top right) confirms; pressing START during a song pauses it, as
on the real unit. The game only reads the two upper diagonal arrows - the lower
corner arrows are printed on the mat but do nothing in 110dance.

Gamepad/keyboard: D-pad or WASD for the arrows, L1/R1 or Q/E for the diagonals,
A/Start/Enter for START, B/Select/Esc for BACK.

### Egg Pet controls

The three yellow buttons are A, B and C (left to right), as on the real toy.
At first start the egg shows: press **B** for the clock, **A** sets the hour,
**B** the minutes, **C** confirms - the egg hatches a few minutes later. Tap the
key ring (or use Back) for the menu.

The pet lives in real time. When you leave the app its exact state is kept, and
when you come back the clock is fast-forwarded by the time you were away (up to
14 days; "Time passes..." shows on the screen while it catches up, about 10-20
seconds per day on a phone). Turn that off in the menu ("While closed: time
stops") to freeze the pet while the app is closed. **Reset** in the menu is the
pin hole on the back: a new egg.

Gamepad/keyboard: X / Left / 1 / Z = A, A / Enter / 2 / X = B, B / Right / 3 / C = C.

The Angel has a vibration sensor: shake the phone, touch either wing, or press
gamepad Y / Up / 4 / S. Its menu opens from the ball chain (or Back).

Gen 1 can also wear a deep-sea reef shell: menu → "Shell".

### Egg Pet - Ocean (original)

A built-in game - no ROM - modelled on how the 1998 ocean egg played, with
PocketPlug's own creatures and art. It follows the phone's clock.

- Icons (top): meal/snack, lights, treasure game, medicine;
  (bottom): flush, meter, discipline, attention.
- **A** moves through the icons, **B** picks, **C** goes back. B with no
  icon shows the clock.
- The water gets murky over time and with meals: the meter shows four
  skulls. Flush it; once the water turns black it takes four flushes, and
  murky water left too long makes the pet sick.
- Treasure game: guess the left (A) or right (B) chest, five rounds, three
  right to win - unless an octopus jumps out and inks the water.
- Around 1-3 pm it naps, and predators may come: tap the shell (or shake
  the phone, or use discipline) within 90 seconds or it gets hurt.
- It calls for discipline now and then; answer within 15 minutes.
- Care decides what it grows into: Speck → Jello → Finlet or Puffo → one of
  Hippa (seahorse), Stripes (clownfish), Clammy (clam), Bluey (whale),
  Skippy (mudskipper), and a secret one.
- **Classic** mode is as unforgiving as the original (poor discipline at a
  growth stage, repeated neglect sickness or a long untreated illness is
  fatal); **Gentle** mode (menu) never lets it die.

### 168-in-1 Game Phone Case

Import the MAME `168pcase` set (`25q32.u7`). The case is drawn as the real one:
D-pad, red **A**/**B**, round **SELECT**/**START**, and two **TURBO** buttons
(rapid-fire B / A). Tap the camera bump (or Back) for the menu. Gamepads: B/Y = A,
A/X = B, Start/Select, D-pad or left stick; keyboard X/Z, Enter, Space, WASD.

### 36-in-1 Classic Games Phone Case

Import the MAME `36pcase` zip (all three files). Drawn like the black
handheld-style case: D-pad, square red **A**/**B**, **S/P** (start/pause),
**SOUND** (mute on/off, remembered), **RESET**, and **ON/OFF** or the camera bump
for the menu. Gamepads use the 168-in-1 mapping, so Select is on the pad's
Select button.

### 240-in-1 Mini Arcade

Import the MAME `240in1ar` set (`mw-106-2g.u3`, 128 MB). Drawn as a mini
upright cabinet: drag the red ball-top joystick, press the big **A**, and the
small **Start**, **Reset** and **Volume** buttons work like the real ones
(Volume steps loud / medium / quiet / mute and is remembered). Tap the marquee
(or Back) for the menu. Gamepads and keyboards use the phone-case mapping, so
B and Select are still available for the few games that want them.
MAME lists this set as not working, and several games are buggy on the real
machine too; PocketPlug matches MAME's picture in everything tested.

### 265-in-1 Handheld

Import the MAME `265games` set (`265games.bin`, 256 MB; the file is memory-mapped,
not loaded into RAM). Drawn as a two-tone vertical handheld: D-pad, red **A**,
yellow **B** and **START**. Tap the "265 GAMES" logo under the screen (or Back)
for the menu. Gamepads: B/Y = A, A/X = B, Start, D-pad or left stick; keyboard
X/Z, Enter, WASD. Like MAME, the CPU runs at twice the crystal clock and the
ROM's interrupt-disable checks are patched, which the games need to run.

### NGEN CP-001 Workstation

Import the MAME `ngen` zip (the disk module's PROM, `72-00422_10mb_disk_15d.bin`,
is not needed). Drawn as the workstation: a green-screen monitor, the disk
module's floppy slot underneath and the CTOS keyboard (GO, CANCEL, FINISH, HELP,
MARK, BOUND, MOVE, COPY, NEXT / PREV PAGE, SCROLL, f1-f10). SHIFT and CODE latch
for the next key when tapped on their own; the LOCK and OVERTYPE keys light up.

- **Tap the floppy slot** for the disk menu: insert a floppy image (`.imd` or a
  raw `.img`), swap between floppies you've used, eject, and save / load / erase
  the hard disk. Floppies are copied into the app and changes are written back
  to the copy. The winchester (drive d0) lives in the app's storage and starts
  unformatted.
- **Tap the power rocker** on the monitor (or Back) for save/load state, reset
  and quit. Save states include the disks.
- **Installing BTOS 4.0 Standalone**: insert disk 1, type `INSTALL` as the user
  name, press GO, then GO again on the IVolume form. It formats and tests the
  winchester (a few minutes), then asks for disks 2 and 3 (insert each from the
  disk menu, then GO). Afterwards eject the floppy and choose Reset: it boots
  from the hard disk. Leave the user name empty and press GO for the Executive.
- **A real keyboard** works too: Enter = RETURN, Esc = CANCEL, F12 = GO, F11 =
  HELP, Ctrl = CODE, Alt = ACTION, Insert = OVERTYPE, Home = MARK, End = FINISH,
  Page Up / Down = PREV / NEXT PAGE, numeric-pad Enter = NEXT.

The machine has no clock chip: type the date at the sign-on screen.

### Joystick88

Import the MAME `88in1joy` zip. The TV shows the games; under it is the
horseshoe joystick: drag the ball-top stick, tap A / B, the TURBO buttons fire
A or B repeatedly while held, and SELECT / START sit in the middle. The TV's
MENU button (or Back) has save states and reset.

### The machine list

Machines you can play come first ("Ready to play"), then the ones still
needing ROMs. Search by name, year or chip, or filter by kind (TV games,
handhelds, pets, consoles, computers, chess & clocks). Each tile shows the
machine as drawn in its own skin; tap it for its page (description, ROM
status, import, play) or tap ▶ to play straight away. ☆ pins a machine to
Favourites; the last eight machines played sit in Recently played. Multi-game
units list their games on their page, as their own menus show them (read off
the menus in the emulator), and searching for a game finds the unit it's in. Find my
ROMs and games, Sort a folder and About are in the ⋮ menu.

### Find my ROMs and games

The quickest way to set machines up: tap **⋮ → Find my ROMs and games** and pick the folder
your ROMs are in. PocketPlug looks through it and every subfolder for the files
each machine needs, by checksum and size, so names and folder layout don't
matter: MAME zips (and zips inside zips), 7z files, loose files and CHD images
are all found. Archives are only listed, not unpacked, and loose files are only
read when their size is one a machine needs (or they're small enough to be a cartridge).

You get a list of machines that are ready to set up and ones still missing
files (with the missing names); one tap copies the found files in. Files over
100 MB can stay in your folder instead (the machine then reads them from there,
and stops working if they're moved, until you rescan). The folder is
remembered: tap Find my ROMs and games again to rescan; only new or changed files are read.

The same scan finds games for the machines you have set up (or are setting up):

- **Cartridges** a machine knows, by checksum, loose or inside zips and 7z files.
  Loose ones stay in your folder (linked, not copied); ones inside archives are copied out.
- **Apple II, Atari 8-bit and BBC Micro** disks, tapes and programs (`.woz`, `.nib`, `.2mg`,
  140 KB `.dsk`/`.do`/`.po`; `.atr`, `.atx`, `.xex`, `.xfd`, `.car`, `.cas`; `.ssd`, `.dsd`, `.uef`),
  checked by their headers where they have one. They're copied into the library every model of
  that computer shares (the machines write to their disks).
- **Palm apps for the Zodiac:** `.prc` apps, the `.pdb` data files that go with them, zips with
  apps in them (installer `.ini` files are followed; Mac `__MACOSX` / `._` leftovers are skipped)
  and Zodiac add-on packs (`.cfl` with an installer `.ini`). They go onto the machine's SD card the
  next time it starts, as **SD card → Add games** would put them. Any Palm app is offered, not only
  Zodiac games: untick what you don't want.

You see every game found, all ticked, before anything is added. Files that aren't recognised are left alone.

### Chess computers (Mephisto Academy, Mephisto Almeria, Novag Accord)

Import the MAME zip (`academy` and the Almerias also need MAME's `hd44780` zip, the LCD's
character ROM). Play on the board as on the real one: tap a piece to lift it
(it fades and shows in HAND), then tap the square to put it down; tapping an
occupied square captures. Under the board: spawn a new piece by tapping it in
the panel then a square, REMOVE drops the piece in hand, RESET puts all pieces
back, CLEAR empties the board, MENU has save states and reset.

- Academy: the computer shows its moves with the LEDs in the squares and on
  the LCD; ENT and CL together start a new game.
- Almeria: the display module under the board has the LCD (German texts)
  and six keys: ENT makes the computer move, CL clears, the arrows step
  through the menus. Its moves light the two squares' LEDs.
- Accord: press-sensory, so you also "press" the computer's pieces to move
  them. Its moves light the rank and file LEDs; GO makes it move.

### Coleco Adam

Import MAME's `adam`, `adam_kb`, `adam_prn` and `adam_fdc` zips (one at a
time, or a zip that holds them all). With nothing plugged in it starts SmartWriter, the
electronic typewriter. The keyboard is under the TV; SHIFT and CONTROL stay
down for the next key when tapped alone, and a hardware keyboard works too
(F1-F6 are the smart keys I-VI). Tap the console's front for disks and
cartridges:

- Disks: 160 KB `.dsk` images go in the disk drive and the computer restarts
  to boot them (the light by the bays shows the drive working). Changes are
  written back to the copy in the app's storage.
- Cartridges: ColecoVision `.col` / `.rom` / `.bin`, up to 32 KB. The machine
  restarts in game mode and the hand controller (joystick, the two side
  buttons, keypad) replaces the keyboard; the CONTROLLER / KEYBOARD switch
  flips between them. Pulling the cartridge out goes back to the computer.

Not done yet: the tape drive (`.ddp`), the bigger third-party disk drives and
megacarts.

### Air-Blaster Joystick

Import the MAME zip. The TV is at the top, the flight stick under it: put a
finger on the grip and push it to fly (the whole stick steers, as on the real
one), or use the hat switch on top. TRIGGER (on the front of the grip)
fires, MISSILE fires a missile, START and PAUSE are on the head, RESET is on
the base. Tap the TV for the menu. The game itself is known to be buggy on
the real unit (bosses, the refuel jet in the 3D stages).

### Altair 8800b and 8800b Turnkey

Import the MAME zips. The turnkey starts in its monitor on the terminal (a
`.` prompt; commands are upper case and addresses octal, ended with a space:
`M000100 ` shows and changes memory, `J177400 ` jumps to the disk boot
loader). Tap the disk unit to add disk images: 8" Altair `.dsk` files in the
SIMH layout (337,568 bytes), like the CP/M, Disk BASIC and games disks that
come with the Altair-Duino project. "Drive A and boot it" restarts and boots.
Most of those disks are set up for a VT100 terminal; the menu switches the
terminal to ADM-3A codes for software that wants one. `.bin` programs load at
0000 and run.

The 8800b starts on its front panel, stopped. Tap the address/data switches
to set them; push a control switch up or down for its upper or lower job
(EXAMINE, DEPOSIT NEXT, RUN, STOP...). Kill the Bit is in the disk menu.
TERMINAL shows the terminal and keyboard (FRONT PANEL goes back). Booting a
disk on the 8800b needs the turnkey's ROMs imported too (its disk boot
loader is a PROM card in the 8800b). The panel's own microcode PROM isn't
run: the panel's behaviour is built in.

Not done yet: the second 2SIO port, cassettes, interrupts other than the
2SIO's, 5.25" minidisks.

### AIM 65

Import the MAME zip. The unit is drawn whole: the thermal printer's paper on
the left, the 20-character display on the right and the full keyboard below.
The monitor takes one-letter commands: `M` and an address shows memory (Space
for the next bytes), `PRINT` turns the printer on and off, `I` enters text, `F1`
-`F3` call user routines. SHIFT and CTRL stay down until the next key. RESET
restarts the monitor; MENU is next to it. A hardware keyboard works too (F4 or
Insert for PRINT, `=` for the `: *` key).

Not done yet: the cassette interface, the TTY port and the optional ROMs
(BASIC, assembler) in the sockets.

### Acorn System 1

Import the MAME zip. The screen shows the board itself: the bubble LED
display (the left digit isn't wired on the real one either) and the KB1
keypad. Press `m`, type a four-digit address and press `m` again to see what's
there; type two digits to change it, and the up / down keys step through
memory. `g` runs a program from an address, `rst` resets. With a keyboard:
0-9, a-f, M (or -), G, P, S, L, R, arrow keys and F3 for rst.

### Adventure Vision

Import the `advision` zip first (the BIOS), then add your cartridge dumps with
Add games (raw 4 KB files, zips, or MAME's software-list zip). The red LED
picture appears in the window; the joystick is in the middle, with the four
buttons on both sides (the left and right panels work the same, as on the
real one). The sound switch mutes; tap the top band for the menu.

### PLATO terminal

- PLATO was the University of Illinois' computer network of the 1960s to 1980s, with orange plasma
  touch screens; Control Data sold it as PLATO and later CYBIS. PocketPlug has the terminal, and
  runs the mainframe itself with DtCyber, so nothing has to be online.
- It needs `nos287rtr-full-865.zip` (650 MB), the ready-to-run system of DtCyber's NOS 2.8.7 installer
  (`node install readytorun` in github.com/kej715/DtCyber downloads it). Pick it once from the
  terminal's menu. The disks are kept deflated: about 730 MB on the phone.
- The mainframe takes a few minutes to start. The terminal then signs on as the system's guest;
  GAMES lists the games and lessons; any other lesson of the system opens by typing its name and
  DATA. A lesson's first start takes longer: PLATO compiles it. Avatar takes a minute or two.
- ≡ → Screen switches between colour and the orange plasma panel of the PLATO V.
- Leave with the back button. What you did (characters, scores) is kept when the mainframe stops;
  if Android ends the app first, everything is as it was at the last proper stop.
- Keys: NEXT (Enter, gamepad A), BACK (Esc, B), DATA (F3, X), LAB (F2, Y), HELP (F1, Select),
  Shift-STOP (Shift-F12) leaves a lesson. The arrows of the PLATO keyset are the keys around S,
  and the gamepad's D-pad.
- The menu can also connect the terminal to Cyber1, the PLATO community's online system, which
  needs your own account there.
- The mainframe only listens on the phone itself (127.0.0.1).

### Telnet terminal (online text games)

- Plays text games that people run on their own servers. Nothing to download; you need a connection
  and, for most of them, an account you make inside the game or on its website. A tap on a game in
  the list connects. "Add a game" takes any other game's address and port.
- Pinch the text to make the letters bigger or smaller. The menu has the same, the colours (as sent,
  green, amber, paper) and an 80-column mode for games that draw pictures with letters.
- Upright: the text, a row of common commands and the typing line. Sideways: a compass and commands
  beside the text. Dual-screen handhelds get the compass and a full keyboard on the second screen.
- Telnet isn't encrypted. Use a password you don't use anywhere else.
- `telnet/Discworld MUD` as the game ID opens that game directly.

### Commodore 64

- **Games:** tap the disk drive and add disks (`.d64 .g64 .d71 .d81 .nib`), tapes (`.tap .t64`), cartridges (`.crt`),
  programs (`.prg`) or a `.zip` of them. They start by themselves. Disks named "(Disk 1)", "(Side B)" and so on are one
  game: SWAP on the drive puts the next one in. Find my ROMs and games lists C64 games too.
- **Loading** runs at high speed while the disk or tape turns; the menu can set it to the original speed. With the
  optional JiffyDOS files the menu offers that as well.
- **Joystick:** most games use port 2, some port 1: tap PORT. AUTO is rapid fire. On a gamepad A fires, B is up (jump),
  X is SPACE, Y RETURN, Start F1 and Select RUN/STOP. A second gamepad is the second player.
- **Tapes:** with a tape in, the drive becomes the cassette deck with its keys and counter.
- **Saved games** go onto the disk's copy in the app. The games menu can make an empty formatted disk.
- Upright: TV, computer, drive and joystick. Sideways: the joystick beside the picture, the keyboard with KEYS. On dual-screen
  handhelds the picture has one screen and the computer the other.
- `c64/Maniac Mansion` as the game ID starts that game.

### Commodore 128

- Works like the Commodore 64 above, with a games list of its own: tap the disk drive and add disks (`.d64 .g64 .d71 .d81 .nib`),
  tapes (`.tap .t64`), programs (`.prg`) or a `.zip` of them.
- **Two screens:** 40 columns for the TV and 80 columns for a monitor. The picture changes over when a program does; the
  40/80 DISPLAY key (or ≡) changes it by hand. A game marked "[80 Columns Mode]" starts with that key down. If another one stays
  black or asks for 80 columns, choose ≡ → This game starts in → 80 columns; the app remembers it for that game.
- **C64 games:** ≡ → This game starts in → C64 mode, or type `GO64`.
- **Keyboard:** the number pad, the four arrow keys, ESC, TAB, ALT, HELP and the rest are there. On a real keyboard F9 is HELP,
  F10 the 40/80 key, F12 NO SCROLL, Page Down RUN/STOP and Page Up RESTORE.
- `.d81` disks play without the 1581's ROM too.
- `c128/Trinity` as the game ID starts that game.

### Amstrad CPC 464 and 6128

- Tap GAMES to add disks (`.dsk`), tapes (`.cdt`), snapshots (`.sna`) or a `.zip`. They load and start by themselves; the two machines share them.
- The pad is the joystick, and a second gamepad is joystick 2. Its dark key chooses keys instead, for each game.
- What is written to a disk is kept beside it, so the `.dsk` file stays as it was. *Disks...* in the list has a second drive and empty disks ready for `SAVE`.
- The menu has the green monitor, the tape's buttons and the real tape speed. A save state doesn't remember how far a tape was.
- `cpc6128/Head over Heels` as the game ID starts that game.

### Amiga CD32

- Add a game as one file: a `.chd`, an `.iso`, or a `.zip` of its `.cue` and `.bin` files, which is unpacked when it's added.
- Gamepad: A red, B blue, X green, Y yellow, L1 and R1 the shoulders, Start play. A second gamepad is player 2.
- Saved games go to the console's own memory, kept for each disc. The menu has an American (NTSC) console and 8 MB more memory.
- `cd32/Akira` as the game ID starts that game.

### Apple IIGS

- Tap GAMES to add disks (`.2mg`, `.po`, `.dsk`, `.do`, `.hdv`, `.woz`, `.nib`, `.sdk`) or a `.zip`. The computer starts with them; the second disk of a game goes into the second drive. When a game asks for its other disk, it's under *Put in...*; wait until the drive's light is out.
- The picture is the mouse pad: drag to move, tap to click, hold still and then drag (or put a second finger down) to keep the button pressed. A gamepad's right stick is the mouse, its left one the joystick.
- A disk that doesn't start by itself needs Apple's system disk: start that, and put the other one in drive 2 with *Disks...*, where there are empty ProDOS disks too.
- What is written goes to a copy of the disk; *Put this game's disks back as they were* throws it away. The Control Panel's settings are kept.
- The menu has the Control Panel, Control-Reset, 1 MHz for games that run too fast, and the size of the memory.
- `apple2gs/The Immortal` as the game ID starts that game.

### Atari 2600, Atari 5200, Atari 7800 and Casio PV-1000

- Add cartridge dumps (`.bin .a26`, `.a52 .car`, `.a78`), also inside a `.zip`. Only the 5200 has a system file to import.
- Atari 2600: RESET starts most games, SELECT chooses. Paddle games get a dial, keypad games their keys; the menu changes them and has the difficulty switches.
- Atari 5200: START begins, some games want a number on the keypad first. The further the stick is pushed, the faster.
- Atari 7800: RESET or a button starts. Atari 2600 cartridges go into the Atari 2600.
- RetroAchievements (2600 and 7800) use the sign-in on the main screen.

### Atari ST

- Tap the drive and add disks (`.st .msa .stx .ipf .dim`) or a `.zip`. They start by themselves. Without a disk the desktop comes up.
- The picture is the mouse pad: drag to move, tap to click, hold still and then drag to pull. The pad is the joystick; a gamepad's right stick is the mouse.
- *Disks...* has the second drive and empty disks. What a game saves goes to a copy of the disk; copy protected originals can't be written to.
- If a game doesn't start, try another TOS or memory size in the menu.

### Fairchild Channel F

- Add cartridge dumps (`.bin`, `.chf`), also inside a `.zip`. Hockey and Tennis are in the console itself.
- `G?` asks for the game's number, 1 to 4; `S?` waits for 4, START. RESET goes back to the beginning.
- The handle moves eight ways, is pushed, pulled and turned. On a gamepad A pushes, B pulls, L1 and R1 turn, Start is 4, Select 1; a second gamepad is the other controller.
- Games for one player mostly use the right controller; the menu changes to the left one, and to a European console.
- RetroAchievements use the sign-in on the main screen.

### Commodore CDTV

- Add discs as a `.chd`, an `.iso`, or a `.zip` with the `.cue` and `.bin` files in it. Without a disc its clock and settings come up.
- A is the main button. The menu makes the cross of the remote control a mouse, which many discs want, and changes the machine to NTSC.
- On a gamepad A and B are the two buttons; a second gamepad is the other joystick.

### Commodore 16, Plus/4 and PET

- Tap the recorder and add `.prg`, `.tap`, `.t64`, `.d64`, `.g64`, for the PET also `.wav`, `.d80` and `.d82`, for the other two cartridges: `.crt`, `.bin` or the `.zip` of their chips. Everything starts by itself.
- Disks need the drive's own files (see the table above). *Disks...* puts in an empty one, ready for SAVE or DSAVE; what a program saves goes to the disk in the app.
- Commodore 16 and Plus/4: if the joystick does nothing, change its port in the menu. It also has the TV system and the choice between the 1541 and the 1551.
- PET: most games are steered with the number keys, which the pad presses. The menu changes that for each game, and the colour of the screen.

### EACA Colour Genie and DAI Personal Computer

- Tap the recorder and add tapes. They load and start by themselves, at high speed unless the menu says otherwise.
- SAVE in BASIC writes to a tape of your own. Many Colour Genie programs are German, most of the DAI's French: *Translate to English* in the menu changes their words on the screen (made by AI; the lists are `assets/translations/cgenie.txt` and `dai.txt`). The keys stay the original's: J or O is yes.

### Compucolor II and Enterprise

- Tap the drive and add disks (`.ccvf`; `.img`). Their menus start by themselves; on a disk without one the Enterprise lists its files, and a name without `.COM` starts a program.
- *Disks...* has the second drive and empty disks. The Enterprise's are formatted, the Compucolor's want `INI CD0:NAME 04` in its FCS first.
- The Enterprise's joystick is the built-in one; the menu changes it to one that was plugged in, and adds 384 KB. Cartridges (`.bin`) go in the same way.

### Heathkit H8, H88, H89 and H11

- All four use Heath's H19 terminal as screen and keyboard: import `heath_tlb.zip` and `mm5740.zip` once.
- H8 and H88: tapes (`.h8t`, `.wav`), which load and start by themselves. The H8's light keys are its front panel's: 8 is LOAD, 4 is GO.
- H89: hard-sectored disks (`.h8d`, 100 or 200 KB). The one in drive 0 starts by itself. HDOS is in the public domain: see `sebhc.github.io`.
- H11: RT-11 disks (`.dsk`, `.img`, 256 or 512 KB), with the sectors as on the disk or in order.

### Atari Jaguar

- Add cartridges (`.j64`, `.jag`, `.rom`, also in a `.zip`). They keep what they save. CDs don't work.
- The menu has the European television, the console's own start, smoother shading and a faster graphics processor.

### Java phone games (J2ME)

- Add games (`.jar`, or a `.zip` with `.jar` and `.jad` files). The first start converts the game and takes a few seconds.
- The menu has the phone's screen size, the make of phone (Siemens and Motorola phones had other key numbers), what the pad presses, touch, a speed limit, and hides the keys.
- Gamepad: A is OK, L1 and R1 the soft keys, B 0, X 7, Y 9, L2 1, R2 3, Select *, Start #.

### HP-85 and HP-86B

- Add disks (`.lif`, `.dsk`, `.img`), tapes (`.hti`, HP-85) or BASIC programs as text (`.bas`, `.txt`). A disk with an `Autost` program starts it; *Programs on this disk* starts the others.
- END LINE ends a line. More ROM drawers of MAME's `hp85_rom` and `hp86_rom` lists are found in the app's files and put in.

### IBM 5100 and IBM 5110

- Add BASIC programs as text (`.bas`, `.txt`): they're typed in and run. Text goes between `'` signs. The menu changes to APL.

### Interact Model One

- Add tapes (`.cin`, `.k7`, `.wav`). In Microsoft BASIC type `NEW` before the first line.

### KIM-1

- Programs are added like cartridges: tapes (`.wav`, `.kim`) or paper tape (`.ptp`, `.pap`, `.hex`). When an address shows, GO starts.
- Saving: your own tape from the menu, 0 in `00F1`, the first address in `17F5/17F6`, one past the last in `17F7/17F8`, a number in `17F9`, then `1800` GO; `1873` GO loads.

### Laser 200 and VZ-200

- Add tapes (`.wav`, `.cas`) or memory pictures (`.vz`). For games without the joystick *What the pad presses...* has the keys.

### Atari Lynx

- Add games (`.lnx`, `.lyx`, `.bin`), also in a `.zip`. Nothing else is needed; with MAME's `lynx.zip` the console's own start program runs first.
- Games that were held upright show their picture that way. The menu turns it if one lies on its side.

### Milton Bradley Microvision

- Add cartridges (`.zip`, `.bin`): each holds its own processor. Keys a game doesn't use are dim. Turn the knob with a finger round it, or with a gamepad's stick.

### National JR-100 and JR-200, Memotech MTX512, Mitsubishi Multi 8

- Add tapes (`.wav`; also `.prg` for the JR-100, `.cjr` for the JR-200, `.mtx` and `.run` for the MTX512). They load and start by themselves.
- MTX512 games use the left or the right joystick: the menu changes them over.

### Meritum I

- Add tapes (`.wav`, or the TRS-80 Model I's `.cas`) or programs (`.cmd`).

### Microbee

- Add tapes (`.wav`, `.tap`) or memory pictures (`.mwb`, `.bee`, `.com`, `.bin`). The Premium starts with a menu: B is BASIC.

### Microtan 65

- Add memory pictures (`.m65`, `.dmp`), which go on at once, or tapes (`.wav`).

### Nascom 1 and 2

- Add listings (`.nas`) or tapes (`.wav`), and for the Nascom 2 NAS-DOS disks (`.dsk`, 320 or 640 KB), which need `nasdos.rom`. Each disk shows its directory; `]NAME` starts a program.
- The picture changes to the Advanced Video Controller's when a program draws with it.

### NEC TK-80 and TK-80BS

- TK-80: four digits and ADRS SET, then two digits and WRITE INCR for each byte; RUN starts. Save states keep the program.
- TK-80BS: add tapes (`.wav`). SAVE and LOAD want a Y after READY?. The menu changes the BASIC.

### HP 48SX, HP 48GX and HP 49G

- PROGRAMS AND GAMES takes files in the calculator's own binary form, also in a `.zip`. Programs written as text (`%%HP`) aren't taken.
- A program goes into a variable named after its file, a library into port 0. ON with C (F3 on the HP 49G) stops a program.
- The memory is kept when you leave; the menu can empty it.

### Glulx (interactive fiction)

- Add story files (`.ulx`, `.gblorb`, `.blb`), also in a `.zip`. Many are free: see the Interactive Fiction Database, `ifdb.org`.
- Type, or tap a verb and then a word in the story. HELP or ABOUT explains most stories. Hold a paragraph to copy it, pinch to size the letters.
- Leaving needs no saving. SAVE asks for a name and RESTORE shows the list.

### Hugo (interactive fiction)

- Add story files (`.hex`), also in a `.zip`. Everything else is as with Glulx.

### GamePark GP32

- Add card images (`.smc`), also in a `.zip`. A card starts its game by itself; the menu can show the GP32's own menu instead.
- If a game stutters, choose a lighter speed in the menu.

### Nintendo Game Boy, Game Boy Color and Game Boy Advance

- Add cartridges (`.gb`, `.gbc`, `.gba`, `.bin`), also in a `.zip` or as MAME keeps them. The strip over the picture opens the menu.
- Game Boy: *Played on* in the menu changes the console for one game. A Super Game Boy adds borders and colours where the game has them.
- The Game Boy Advance can look like the original or like the folding Game Boy Advance SP (menu, "Looks like"). The SP's light button changes between bright and soft colours.
- With the e-Reader cartridge (also the Japanese Card e-Reader and Card e-Reader+) the menu has "Swipe a card...". "Add cards" takes the strips' dotcodes (`.raw`, `.bin`), also a `.zip` full of zips; they are sorted by series, can be searched, and the strips of one program are swiped in order. Pick the card first, then choose "Scan Card" in the e-Reader: with nothing waiting it gives a read error after a second or two. For each further strip press A (B on the first Japanese model). The e-Reader can keep one program, which is saved with the cartridge. Cards made for another game (Animal Crossing, Super Mario Advance 4, Battle Network) needed a second console and a link cable, which isn't there.

### FreeBSD 4.11

- Get `4.11-RELEASE-i386-disc2.iso` from `archive.freebsd.org` (`old-releases/i386/ISO-IMAGES/4.11`), open the machine and pick it. Disc 1 is the installer and doesn't work here.
- You're `root`. The games are listed when it starts; `man rogue` explains one. `halt` before you leave writes everything to the disk.
- FILES hands your files over on a CD: `mount /cdrom`.

### Exelvision EXL 100

- Tap the recorder and add cartridges (`.bin`, `.rom`) or tapes (`.wav`). Tapes need the ExelBASIC cartridge among your games.
- SHIFT, CTL and FCT are pressed before a key, not with it.

### Mattel Intellivision and Epoch Super Cassette Vision

- Add cartridges (`.bin`, `.int`, `.rom`), also as MAME keeps them, one file for each chip in a `.zip`. The three Intellivisions share theirs.
- Intellivision: most games ask for a speed first (the disc, 1 to 3 or ENTER). The disc goes sixteen ways, TOP, LEFT and RIGHT are the side buttons; the menu changes the two controllers over. On the ECS, KEYBOARD on the console changes to its keyboard.
- Super Cassette Vision: EN, a number or a button starts most games.

### Epoch Game Pocket Computer and Tiger Game.com

- Both have programs built in and play without a cartridge. The Game.com's screen is touched with a finger; its cartridges start by themselves, and the menu has shades of grey instead of green.

### Dragon 32 and 64

- Tap the recorder and add cartridges (`.rom`), tapes (`.cas`, `.wav`) or disks (`.vdk`, `.dsk`, `.dmk`). If the joystick does nothing, the menu changes to the left one.

### Fujitsu FM-7 and FM77AV

- Tap the drive and add disks (`.d77`, `.d88`) or tapes (`.t77`, `.wav`). A game's second disk waits in the second drive.
- "How many disk drives?" is disk BASIC: 2 and RETURN, RETURN again, then `FILES` and `RUN"NAME"`. OS-9, CP/M and Wizardry 4 start in DOS mode (menu).
- The real keyboard doesn't tell when a key is let go, so games stop on 5: the pad presses it for you, and the menu can turn that off.

### Exidy Sorcerer, Galaksija, Jupiter Ace and Mattel Aquarius

- Tap the recorder and add tapes (Sorcerer `.wav`, Galaksija `.gtp` `.wav`, Jupiter Ace `.tap` `.wav`, Aquarius `.caq` `.wav`), memory pictures (`.gal`, `.ace`) or cartridges (Sorcerer and Aquarius `.rom`, `.bin`). They start by themselves. What you save goes on a tape of your own, kept with the game.
- Most Galaksija programs are Serbian: *Translate to English* in the menu changes their words on the screen (made by AI; the list is `assets/translations/galaxy.txt`). The keys stay the original's: D is yes, N is no.

### RCA COSMAC VIP and VTech CreatiVision

- VIP: add CHIP-8 games (`.ch8`) of up to 3232 bytes, the kind for the original machine. The pad presses the keys you choose for each game.
- CreatiVision: add cartridges, also as MAME keeps them, one file for each chip in a `.zip`. RESET is pressed for you; then button 1 picks the game's number and a key such as R starts it.

### Nikko digiBLAST

- Add dumps of the whole cartridge chip with its spare bytes: 16.5, 33 or 66 MB, as `.bin` or in a `.zip`.
- A cartridge first asks for its language. The four keys under the screen run the films.
- If the sound stutters, the menu has lighter settings for its processor; it also has the television's picture, and English for the titles in the cartridges' menus (made by AI).

### Philips CD-i

- Add discs as a `.chd`, or a `.zip` with the `.cue` and `.bin` files. They start by themselves after a few seconds; the menu can show the player's own screen first, with its settings and its memory of saved games.
- The pad moves the pointer or the figure, 1 is the main button. On the picture: drag to move, tap for button 1, with a second finger down for button 2. The menu has the pad's speed.
- On a gamepad A is button 1, B button 2, Y both; the sticks move as fast as they're pushed.
- 50 or 60 Hz is chosen by the disc's name ("(USA)" and "(Japan)" are 60) and can be changed in the menu.

### Acorn Atom, Camputers Lynx and Bandai RX-78

- Tap the recorder and add tapes, or cartridges for the RX-78. They load and start by themselves.
- The fourth small key by the pad chooses what the pad presses, kept for each game.
- "NOT YET IMPLEMENTED" on the Lynx 48K means the program wants the Lynx 96K. The three share their tapes.
- SAVE in BASIC writes to a tape of your own.

### Emerson Arcadia 2001

- Add cartridge dumps (`.bin`), also inside a `.zip`. There is nothing else to import.
- START begins most games; OPTION and SELECT choose the game and the players. The fire buttons are the same as key 2.
- On a gamepad: A and B fire, Start, Select, L1 is OPTION, X is CLEAR, Y is ENTER. A game that listens to the other controller can have the two changed over in the menu.
- Sideways the controllers stand left and right of the picture. RetroAchievements sign-in is in the menu.

### Alice 32 and Alice 90, Apple I, ABC 80, Amstrad PCW

- They share one kind of screen: the machine's own keyboard, its recorder or disk drive (tap it to add games), and a pad whose keys you choose for each game (not on the Apple I). Drawn after photos.
- **Alice:** tapes (`.k7 .cas .c10 .wav`) load and start by themselves; the two machines share them. The games are in French: O is yes, N is no.
- **Apple I:** programs as `.wav` tapes, monitor listings (`.txt .mon .hex`) or `.snp`. Most are in BASIC: add its tape as well (basic.zip of MAME's apple1 list) and it's found by itself.
- **ABC 80:** tapes (`.wav`), programs (`.bac .bas`) and disks (`.dsk .img .imd`, 80 and 160 KB). 16 KB more memory is in the menu.
- **Amstrad PCW:** disks (`.dsk`). A disk that can't start the computer needs CP/M Plus: add a CP/M Plus disk once and PocketPlug starts with it, changes the disks over and types the game's name. *Disks...* has a second drive and new disks; saved games are kept in PocketPlug's copy.
- Tapes run at high speed; the menu has the real speed. What you save to tape goes to a tape of your own kept with the game.
- `alice32/Galixian`, `apple1/Hamurabi`, `abc80/ABCStacker` or `pcw8256/Bounder` as the game ID starts that game.

### Acorn Electron

- Tap the recorder to add games: tapes (`.uef`), discs (`.ssd .dsd .adf .adl`), or a `.zip` of them. They start by themselves: `CHAIN""`, `*RUN` or `*EXEC""`, whichever the first file needs.
- Tapes run at high speed while they're being read. The menu has the real speed.
- The pad presses keys. Its dark key chooses which: Z X : / with RETURN and SPACE, A Z , . with SPACE and RETURN, the cursor keys, the joystick, or your own. It's remembered for each game.
- Saving to tape goes to a second tape kept with the game. To load from it, put "your saves" in the recorder in the menu first.
- Discs need the Plus 3 ROMs. The joystick works through First Byte's interface, or the Plus 1 when it's switched on in the menu.
- Not emulated: the Plus 1's cartridge slots and printer, 300 baud tapes, a second disc drive.
- `electron/Elite` as the game ID starts that game.

### Sega Game Gear

- Only your cartridge dumps are needed: `.gg` files, also inside a `.zip` or `.7z`.
- START is at the window's corner sideways and at the bottom upright. The strip under the screen opens the menu.
- The menu has the RetroAchievements sign-in, save states and a Japanese console (some games change their name and words with it).
- Cartridge saves are kept for each game. The link cable and the TV tuner aren't emulated.

### Arduboy and Arduboy FX

- No system files. Add games as `.hex` or `.arduboy`, also inside a `.zip` or `.7z`. Most are free and open source.
- **Arduboy FX:** has a 16 MB data chip for bigger games, and plays the first Arduboy's games too. The two share their games and saves; the first one lists only those that run on it.
- An FX game that comes as a `.hex` and a `.bin` goes in as one `.zip` of the two (three, if its save data is a file of its own).
- On a gamepad A is A and B is B. The light beside the screen is the game's.
- Not covered: whole flash chip images with hundreds of games in one `.bin`, and two linked units. A game's "back to the menu" stops it, as no bootloader is built in: use RESET.

### Sega Master System

- Only your cartridge dumps are needed: `.sms`, also inside a `.zip` or `.7z`.
- Tap the console for the menu. Its PAUSE and RESET work, as PAUSE is on the console and not on the pad. Button 1 starts most games.
- On a gamepad A is 1, B is 2 and START is PAUSE. A second gamepad is player 2.
- Light gun and paddle: touch the picture. The games that need them are recognised, and "First port" in the menu plugs them in for the rest.
- FM sound: the Japanese console had a second sound chip, which many games sold elsewhere use as well. "FM sound" in the menu gives it to any console.
- 3-D games show one eye's picture. The menu has red and cyan glasses too.
- Not covered: the card games' own format (dumps of cards work as `.sms`), the Sports Pad and the SK-1100 keyboard.

### Sega Genesis and Nintendo Entertainment System

- Only your cartridge dumps are needed: `.md`, `.gen`, `.bin` or `.smd` for the Genesis, `.nes` for the NES, also inside a `.zip` or `.7z`.
- Tap the console for the menu; its RESET works. The menu has the RetroAchievements sign-in, save states and the console's country.
- Two players with two gamepads. On the Genesis X, A and B are A, B and C, and L1, Y and R1 are X, Y and Z.
- The Genesis has six-button pads; a few old games want the three-button ones, which are in the menu.
- NES light gun and paddle: touch the picture. The games that need them are recognised, and "Second port" in the menu plugs them in for the rest.
- Battery saves are kept for each game.
- Not covered: the 32X, the Sega CD and the Famicom Disk System.

### MSX home computers

- **Which one:** the HB-75P is the first MSX, for cartridges and tapes. The HB-F700P (MSX2) and HB-F1XV (Japanese MSX2+) have a disk drive, and play MSX1 games too. They share the games, not the saves.
- **Adding games:** tap the drive. Cartridges (`.rom`), disks (`.dsk`), tapes (`.cas`) or a `.zip` of them start by themselves; tapes load in a moment.
- **Controls:** the pad is the joystick and the cursor keys with SPACE at once. The fourth small key chooses other keys for a game. Many games start with SPACE, F1 or a number: PAD / KEYS brings the keyboard.
- What a game saves on its disk is kept in a file beside it; the `.dsk` isn't changed. Games on several disks swap them from the list.
- Disks formatted in the emulator hold files but don't start MSX-DOS: the maker's start-up program isn't included. The speech of Playball, Moero!! Nettou Yakyuu '88 and Keyboard Master is silent, as it came from chips in those cartridges.
- `hbf1xv/Actman` as the game ID starts that game.

### Palm OS handhelds

- **Adding games:** tap GAMES. Choose the `.prc` file together with the `.pdb` files it came with, a `.zip`, or a CD's `.bin` or `.iso`. A disc or zip with a colour and a grey version gives two games.
- **Playing:** each game gets a Palm of its own. The first-time setup is done for you, the game's files are put on it and it starts. Leaving keeps the whole Palm as it is, so the game goes on where you left it. The four models share the games but not their saves.
- **Which Palm:** colour games on the m515 or IIIc, black-and-white and grey ones on the Vx or III. Many later games need Palm OS 3.5 or newer: use the m515, IIIc or Vx (4.1).
- **Buttons:** Palm games use the four application buttons and the two scroll keys, each its own way. PAD KEYS chooses what the pad and a gamepad's D-pad, A and B press, for each game. On a gamepad X taps the writing area, Y is Find, START is Menu and SELECT is Applications.
- **Writing:** letters can be drawn in the area under the screen. Menu, "Type text" and a real keyboard are quicker.
- Sideways the screen fills the height; the menu can show the writing area there too.
- Not covered: Palm OS 5 games (the Tapwave Zodiac runs those), memory cards, HotSync and infrared.
- `palmm515/Serious Sam` as the game ID starts that game.

### CP/M computer

- **Adding games:** tap a disk drive. Choose the `.COM` file together with the files it came with, or a `.zip` or `.lbr` of them.
  Each game gets a disk (a folder) of its own, where its saved games go as well, and starts when you tap it. If it has several programs
  you're asked once which one starts it; ≡ → What starts it changes that, and takes any command line.
- No ROMs and no CP/M disk are needed. Disk images don't go in here: use the Altair, Big Board or Xerox 820 for those.
- **Steering:** the pad and the arrow keys send what the brown key shows: `8 2 4 6` (Ladder), `K J H L` (Rogue-likes), `W S A D`,
  WordStar's `^E ^X ^S ^D` or the ADM-3A's cursor codes. It's remembered for each game. On a gamepad A is SPACE, B RETURN, X `Y`, Y `N`,
  Select ESC.
- If a game asks for its terminal, choose ADM-3A, Kaypro or VT100 (ANSI).
- After a program ends: `DIR`, `TYPE`, `ERA`, `REN`, `SAVE`, `B:`, a program's name, or `NAME` for `NAME.SUB`. ≡ puts another game's disk
  in drive B, for programs that share files (`B:MBASIC GAME`).
- Programs that work on tracks and sectors, or on one maker's hardware, don't run.
- `cpm/Zork I` as the game ID starts that game.

### ColecoVision

- Import the BIOS, then add cartridge dumps: `.col`, `.rom`, `.bin`, or MAME software-list zips
  (several chips are joined). Most games start with a choice of skill: keys 1 to 8.
- Games made for the Super Action Controllers, the steering wheel or the Roller Controller get
  them by themselves; ≡ → Controllers changes them for that game. "Show two controllers" adds
  the second player's.
- Gamepad: A and B are the side buttons, X, Y, L1, R1 keys 1 to 4 (L1 and R1 the purple and blue
  buttons of the Super Action Controller), Start `*`, Select `#`. The right stick turns the speed
  roller, wheel or ball; the left stick also turns the wheel and the ball.
- RetroAchievements (softcore): sign in from ≡. Games are recognised by the whole dump.

### APF MP1000

- Rocket Patrol is built into the console: import the apfm1000 BIOS zip and play it from the
  machine page. Cartridge dumps (or the apfm1000 software-list zip) add the other games; Space
  Destroyers' two chips are joined into one cartridge automatically.
- Each controller has an 8-way joystick, the red fire button on its top edge and the keypad
  (7 8 9 0 / 4 5 6 CL / 1 2 3 EN). The fire button and EN are the same key. The left controller
  is player 1. A gamepad plays player 1: d-pad, A/B fire, X/Y keys 1 and 2, number keys on a keyboard.

### Atari Flashback

Import the MAME zip. The TV shows the game; under it are the joystick (stick,
an orange fire button on each top corner, PAUSE and SELECT) and the console,
whose RESET goes back to the game menu. Fire picks a game in the menu.

### Advance Bright TV games

Import each MAME zip (`abl4play`, `ablpinb`, `ablping`, `ablmini`, `ablwikid`, `abltenni`,
`ablkickb`). The TV shows the game; under it is the controller the box came
with. Tap the TV (or Back) for the menu.

- Pinball: the red domes on each side are the flippers; hold PULL to draw the
  plunger back (longer = harder) and let go to launch. NUDGE shakes the table.
- Super Ping Pong: tap the bat's red rubber to swing (it is also OK in the
  menus); the handle has up, down and cancel.
- 4 Player System: four pads, two by two; player 1's has START and SELECT.
  START picks a game and confirms; left / right move along the player and
  START buttons on the player-select screen.
- Mini Joystick 80-in-1: one joystick per player, each with A, B, SELECT and START.
- Joystick 14-in-1: the horseshoe joystick, as for Joystick88.
- Wireless Tennis: the receiver's arrows and OK work the menus. In a match, tap
  the yellow SERVE button on the racket handle to toss, then tap or swipe the
  strings to swing.
- Kick Boxing: tap a glove to punch, a foot to kick, GUARD to block; the
  receiver's arrows and OK work the menus.

### 500-in-1 Handheld Game

Import the MAME `500in1hh` zip. Turn the phone sideways: the white handheld
has the D-pad on the left, A and B on the right and SELECT / START up top;
tap the strip under the screen (or Back) for the menu. Pick a language, then a
game (right / left page through the list).

### TM 990/189 University Board

Import the MAME `990189` zip; for the video board model import both the
`990189` and `990189v` zips (the second only holds the demo ROMs). Drawn as the
board: chips, user LEDs, IDLE / FWD lights and the red LOAD lever above the
ten-digit display and the 45-key keyboard (shifted signs in yellow above the
keys; SHIFT toggles them and lights the SHIFT lamp). The white chip labelled
MENU (or Back) opens the menu; LOAD restarts the monitor like the real switch.

- University BASIC is up when the display reads `rEAdY`. Type a line and press
  Ret, e.g. `PRINT 1+2`. The display scrolls along the line.
- With the video board, BASIC can draw in colour on the monitor. For the demos:
  `NEW` Ret, `LOAD0` (or 1-3) Ret, `RUN` Ret. The two red buttons by the screen
  are the joystick fire buttons.
- A real keyboard works: letters and digits, Space, Enter = Ret, Shift, and
  `[ ] - = . ,` for `+ - @ > $ ,`.

### 4004 Nixie Clock

Import the MAME `4004clk` zip. Drawn as a home-built nixie clock: six tubes and
two pairs of neon dots over the board with the 4004 in its white ceramic
package, on a walnut base with the **SELECT** and **BROWSE** buttons and the
**TICK-TOCK** and **MAINS** (50 / 60 Hz) switches. Tap the power switch (or
Back) for the menu.

- Like the real clock, it powers up with dark tubes and flashing dots and is
  started with SELECT; PocketPlug does that for you and sets the time and date
  from the phone (24 hours, month-day-year). It's set again from the phone
  every time you come back, as if it had kept running.
- **Displays**: SELECT, then BROWSE shows the display in use; SELECT steps the
  number, BROWSE takes it. 1 date, 2 days to retirement, 3 time, 4 time to
  retirement, 0 cycles through 1-3. Pressing SELECT five times goes to the
  retirement setting. The display and settings are kept between visits.
- A real keyboard: 1 or S = SELECT, 2 or B = BROWSE.

### Sorting a folder of ROMs

**⋮ → Sort a folder** on the machine list sorts any folder you pick
(Download, say) into a `Sorted` folder inside it, one folder per system:

- `Computers/<machine> [set]`, `Consoles and plug-and-play/<machine> [set]`,
  `Other systems/...`, `Arcade`, and `Devices and BIOS` for shared ROMs
  (keyboards and the like): MAME sets, recognised by the CRC32s of the chips
  inside each zip / 7z (read from the archive's own index, so nothing is
  unpacked), including zips of zips; the set the file is named after wins a
  tie. MAME hard disks (CHD) by their SHA1; one used by several machines goes
  to `Shared disks`.
- `Games/<system>`: console games and computer disks by their headers (iNES,
  the Game Boy / GBA logos, SEGA, TMR SEGA, Lynx, Atari 7800, ATR, Amiga
  "DOS", WOZ, ...), discs by their boot sector or ISO 9660 system name
  (PlayStation, PS2, PSP, Saturn, Dreamcast, Mega-CD, PC Engine CD, GameCube,
  Wii, CD-i), and otherwise by unambiguous extensions. A `.cue` / `.gdi` /
  `.m3u` takes its tracks with it.
- Disc CHDs: first by their SHA1 against MAME's software lists (about 11,600
  CD / GD-ROM / DVD / hard disk images: PlayStation, Saturn, Dreamcast,
  Mega-CD, PC Engine CD, CD-i, FM Towns, CD32 ...), which names the exact game
  too; otherwise the disc inside is read (the CHD reader decodes the cdlz /
  cdzl / cdfl CD codecs) and identified by its boot sector like a loose image.

Nothing moves until you've seen where everything will go; files it can't
identify stay where they are, and a name already taken in the target folder
goes to `Sorted/Duplicates`. ★ marks sets PocketPlug runs. The index
(`app/src/main/assets/romindex.pprx`, 39,000 machines and 260,000 chips) is
made from MAME's source by `tools/mkromindex.py`; it holds only names, years,
makers and checksums.

### A6Plus Mini Arcade

Import the MAME `a6plus` zip (`w25q64jv.u3`), then import `a6plus.chd`, the
SD card image, as a second file. The card stays compressed: PocketPlug reads
it straight from the CHD (lzma, zlib, huff and flac hunks), so nothing is
unpacked to storage. Drawn as a white and blue mini cabinet with a red
ball-top stick, eight red buttons (**B** / **A** and turbo **TB** / **TA**,
twice so either hand reaches them) and small **SELECT**, **START** and
**RESET** buttons. Tap the marquee (or Back) for the menu.

Pick 2 ENGLISH for the English list. Most of the 912 games are on the card:
choosing one shows a loading screen while the menu copies it into the flash
chip, as on the real machine, and RESET goes back to the list. Only the copy
in memory changes, never the imported ROM. Save states keep the copied game.

What it needed beyond MAME: the SD card controller (registers 4310-434f,
worked out from the menu's code), the SPI flash controller's erase and
page-program DMA (4350-435f), and the small I2C chip on port 414b that hands
the games 60 bytes of tiny routines at start-up (pad, sprite and PPU address
access). That chip isn't dumped; its contents are rebuilt from how the games
call it. The games also set bit 4 of video register 201e, which on this unit
keeps the NES palette.

### Acorn Archimedes family

Import the MAME zip for the machine: `aa310` covers the 305, 310, 440, 540 and
A3000 too (the A3000's RISC OS chips are in it; MAME's `a3000` is the Amiga
3000, not this). The A3020, A4000, A5000 and A4 also take
`riscos311_apps.chd`, MAME's 64 MB hard disk with the RISC OS 3.11
applications, as a second file: it's unpacked once into a writable disk, shown
as IDEDisc4 (PocketPlug sets *Configure IDEDiscs 1 for these machines).

The machine is Arculator (Sarah Walker's Archimedes emulator), each model set
up after its own presets: CPU (ARM2, ARM250 or ARM3 at 24 / 25 / 26 MHz),
MEMC, memory, and old IO (WD1772)
or new IO (82C711, IDE). Every model starts with 4 MB, the usual upgrade, as many
games won't start in less (Aggressor asks for 496 KB free, more than a 1 MB
machine has under RISC OS 2); the menu's **Memory** goes back to the memory it
was sold with. The menu's **Operating system** picks among the ROMs
each machine shipped with or was upgraded to: Arthur 0.30 / 1.20 and RISC OS
2.00 / 2.01 on the 305, 310 and 440; RISC OS 2.00 to 3.11 on the 410/1,
540 and A3000; 3.00 to 3.11 on the A5000. The A3010s, A3020, A4000 and A4 have
their own RISC OS 3.1 chips.

Drawn after the real ones, without names or logos: the 300 / 400 / 500 series
as the low beige box under its monitor with the orange-red function keys under
a clear strip; the A4000 and A5000 as their flat boxes; the A3000 (red keys),
A3010 (green keys) and A3020 (red keys) as the computer in the keyboard, under
a monitor; the A4 as the dark grey laptop with its LCD. The screen is the mouse
pad as on the A7000; the floppy slot opens disks & files (.adf, .apd, .hfe,
.jfd, .scp floppies and HostFS), the plate marked MENU the emulator menu.

Arculator's floppy timing follows its drive-sound samples, which aren't
included; silent stand-ins of the same lengths keep the timing.

### Atari 8-bit Home Computers (400, 800, 600XL, 800XL, 1200XL, 65XE, 130XE, 800XE)

Import the MAME `a1200xl` zip for the 1200XL, `a400` for the 400 (for the PAL
400 import `a400pal` and `a400` too: the floating-point chip is only in `a400`). For the 130XE import the `a130xe`
zip and then the `a800xl` zip as well: the 130XE's OS chip is the 800XL's, and
MAME only keeps it in that zip. The machine is the Atari800 emulator.

Drawn as the computer under a TV, with a one-button joystick and a disk drive in
front:

- **1200XL**: cream case with the metal band of RESET, the POWER / L1 / L2 lights,
  START, SELECT, OPTION, Inverse, BREAK, HELP and F1-F4 above dark brown keys.
  L1 lights when the keyboard is locked (CONTROL + F1), L2 for the international
  characters (CONTROL + F4). With nothing loaded it shows its logo; HELP starts
  the self test.
- **800**: the 400's beige case with the wider cartridge housing (two slots),
  brown full-travel keys and gold console keys. Memo Pad when empty; 48 KB.
- **800XL / 600XL**: beige top with louvres over the dark keyboard (brown on the
  800XL, black on the 600XL), with the silver RESET / OPTION / SELECT / START /
  HELP keys down the right, named beside them. BASIC built in. The 600XL runs
  with 64 KB (the 1064 expansion) so XL software fits.
- **65XE / 800XE / 130XE**: light grey case with slanted ribs, light keys and
  the five console keys (HELP, START, SELECT, OPTION, RESET) at the top right.
  BASIC built in. (The 130XE skin was redrawn to match: it has the same case.)
- **400**: beige case with the raised cartridge housing at the back and the flat
  membrane keyboard (tan keys, orange control keys), with SYSTEM RESET, OPTION,
  SELECT and START in yellow on the right. With nothing loaded it starts in Memo
  Pad. It runs with 48 KB, the common upgrade, so the bigger games fit.
- **130XE**: light grey case with ribs behind the keys, dark grey keys and the
  RESET / OPTION / SELECT / START / HELP column on the right. It starts in BASIC.
- Loading a game switches BASIC off, like holding OPTION on the real machine, as
  games use the memory BASIC sits on; BASIC programs (`.bas` / `.lst`) keep it.
  Removing the cartridge from the menu brings BASIC back.
- SHIFT and CONTROL latch for the next key when tapped on their own. Hold START,
  SELECT or OPTION as long as a game needs.
- **Joystick**: drag the stick (8 ways); the red button is fire. A gamepad's
  D-pad / left stick and A / B / X work too.
- **Tap the cartridge slot or the disk drive** for the disk menu: load a game or
  program (the file type is detected; the computer restarts with it), pick one you
  loaded before, swap the disk in drive 1 for multi-disk games, remove the
  cartridge, eject. Disks are copies in the app's storage and keep what games
  save on them. A raw `.rom` cartridge is matched by size (8 / 16 KB standard,
  32 / 64 / 128 KB XEGS); other boards need a `.car` file.
- **Tap MENU** (or Back) for save / load state, reset and quit. On the 1200XL and
  400 the menu also plugs a BASIC cartridge in or out (a free stand-in, Altirra
  BASIC, as neither had BASIC built in); the computer restarts.
- **A real keyboard** types on the Atari's: Enter = RETURN, Backspace = BACK S,
  Esc, Tab, Caps Lock = CAPS, `'` = `+`, `\` = `*`, `[` `]` = `<` `>`,
  `` ` `` = Inverse, F1-F4, F5 = START, F6 = SELECT, F7 = OPTION, F8 = HELP,
  F9 / Break = BREAK, F10 = RESET. The arrow keys and Alt steer the joystick.

### BBC Microcomputer family

Import the machine's MAME zip and `saa5050.zip` (the teletext character ROM);
the Model B also needs `bbc_acorn8271.zip` (its disc ROM), the Master Turbo
`bbc_tube_65c102.zip` and the Master 512 `bbc_tube_80186.zip`. The machine is
B-em (GPL), built without its Allegro front end. Every model starts in BASIC.

Drawn as the monitor on top, the cream keyboard (red f0-f9, BREAK, cursor keys
and COPY; the Masters add the numeric keypad, the Compact is light grey), a
pad and a twin disc drive. No maker's name or logo is drawn.

- **Tap the disc drive** for discs and tapes. A disc (`.ssd` `.dsd` DFS; on the
  Masters also `.adf` `.adl` `.img` ADFS, the Compact only those) goes in
  drive 0 and starts itself with SHIFT+BREAK (SHIFT+A+BREAK for ADFS on the
  Masters); a tape (`.uef` `.csw`) is loaded by typing `*TAPE` and
  `CHAIN""` for you, at the real speed (minutes). A second disc can go in
  drive 1 without a restart. Loaded files stay in the menu.
- **The pad** presses Z X : / (left, right, up, down), the keys most games
  use; the menu switches it to the cursor keys. The red buttons are RETURN and
  SPACE.
- **SHIFT and CTRL** latch for the next key when tapped on their own. BREAK
  restarts like the real key.
- **A real keyboard** types on the BBC's: letters, digits, F1-F9 = f1-f9, F10 = f0,
  F12 / Break = BREAK, Esc, Enter = RETURN, Backspace = DELETE, End = COPY,
  `'` = `:`, `=` = `^`, `` ` `` = `_`. The arrows and a gamepad drive the pad.
- The **Master 512** runs its 80186 memory test, then boots DOS Plus from its
  boot disc (tested with B-em's "Master 512 Disc 1 (DOS Plus Boot).img"); the **Master Econet Terminal** has no disc system (its network filing
  system has no server here), so it's BASIC and tapes.
- No save states.

### A7000 and A7000+ Desktop Computers

Import the MAME `a7000` or `a7000p` zip (the `rpc600` and keyboard zips aren't
needed). The machine is RPCEmu (interpreter build); RISC OS 3.60 (A7000) or
3.71 (A7000+) starts straight to the desktop with 32 MB of memory.

Drawn as the desktop: the light grey monitor on the slim system unit (floppy
drive, CD drive, power light), the keyboard and the three-button mouse.

- **The screen is the mouse pad**: drag to move the pointer, tap to click
  SELECT. Hold the mouse's buttons for SELECT, **MENU** (RISC OS has no menu
  bars: menus pop up on the middle button) and ADJUST.
- **Tap the floppy drive** for disks and files: insert a floppy image (`.adf`),
  swap between ones you've used, eject, or **copy a file into HostFS**. HostFS is
  a folder in the app's storage that RISC OS sees as a drive: click HostFS on the
  icon bar. Common extensions get their RISC OS file type (`.zip` Archive,
  `.txt` Text, `.bas` BASIC, `.jpg`, `.gif`, `.png`, `.htm`); a name with
  `,xxx` keeps that type. Files saved to HostFS are kept between visits.
- **MENU on the unit** (or Back) for reset and quit. No save states: RPCEmu has
  none.
- The clock follows the instructions run (32 MHz, 48 MHz on the A7000+): on a
  slow phone RISC OS runs slower rather than skipping.
- A real keyboard works: Esc, F1-F12, Insert / Home / Page Up / Delete / End
  (Copy) / Page Down and the arrows, as on the Acorn keyboard.

### PC 7300 / 3B1 Desktop

Import the MAME `3b1` zip. Drawn as the desktop: the beige monitor with its green
tube on the system unit (floppy drive at the right of the front, power switch at
the left), a three-button mouse in front, and the long keyboard folded for an
upright phone: the office keys (Exit, Msg, Help, Cancl, Suspd, Rsume, Opts, Cmd,
Close/Open, Print, Clear/Rfrsh, Rstrt/Ref) and the editing keys (Clear Line,
Creat, Save, Undo, Redo, Find, Rplac, Move, Copy, Dlete, Dlete Char, Slect Mark,
Input Mode) are the two rows above F1-F8, and the cursor block (Beg, Home, End,
Page, Prev, Next, the arrows / Roll, Num Lock) is the bottom row. SHIFT and CTRL
latch for the next key when tapped on their own.

- **The screen is the mouse pad**: drag on it to move the pointer, tap it to
  click the left button. Hold the buttons on the drawn mouse for the middle and
  right buttons, or to drag with the left one.
- **Tap the floppy drive** for the disk menu (insert, swap, eject; save / load /
  erase the hard disk). The hard disk is a 64 MB drive (1024 cylinders, 8 heads,
  17 sectors) kept in the app's storage, written as you go; it starts empty.
  Floppies changed by the machine are written back to the app's copy as raw images.
- **Tap the power switch** (or Back) for reset and quit. There are no save
  states: like the real machine, shut UNIX down and boot again.
- **Installing UNIX 3.51** (about 15 minutes; use the replacement disk 8,
  `08_Foundation_Set_Ver_3.51_no_phinit`, so it comes up to the login):
  1. Insert `01_Diagnostic_Disk`, choose Reset, press a key at the configuration
     screen, choose **2** (Initialize Hard Disk), **9** (Miniscribe 64 MB), **No**
     (one user), **Yes** (initialize), then **No** to the surface test.
  2. Insert `02_Floppy_Boot_Disk` and choose **7** (reboot). When asked, insert
     `03_Floppy_File_System`, press a key and answer **yes**.
  3. Insert `04_Hard_Disk_Boot` when asked and press Return, then disks 5 to 12
     one by one, pressing Return after each.
  4. It reboots from the hard disk and asks for the date and time (press Enter).
- **A real keyboard** works too: Enter = Return, numeric-pad Enter = Enter,
  Esc = Esc, F9 = Suspd, F10 = Exit, F11 = Cancl, F12 = Opts, Insert = Cmd,
  Page Up = Help, Page Down = Page, Home / End, Break = Reset Break.

The **MENU** button on the TV (or the system Back gesture) has save/load state,
reset and the scanline toggle.

## To do

- **iPod Classic (click-wheel games)** - parked. The 54 iPod games need the
  real firmware on emulated hardware (the Classic's Samsung S5L8702; the 5G /
  5.5G PortalPlayer chips are the better-documented alternative). The Classic
  firmware is encrypted with a key in the chip, so the plan is to boot firmware
  dumped already-decrypted from the owner's own iPod (freemyipod tools; may not
  work on the 2009 thin 160 GB model), plus a disk image with the games synced,
  so the firmware handles the games' DRM itself. Still to check: how the Classic
  unlocks game files.
- **NGEN 386 models** (`ngen386`, `ngenb38`, `386i`) - parked. They need a 386
  CPU core with protected mode and a different I/O map; MAME only has skeleton
  drivers for them, and testing needs 386-era CTOS / BTOS II system disks
  (ImageDisk dumps), which we don't have yet. The 80186 NGEN is done.
- NGEN speaker sound (how the speaker is driven is still unknown).
- Left out on purpose: MAME's generic 386 / 486 PC motherboards (`386sc`,
  `386sc2c`, `386schg`, `386sxvhcom`, `3siud`, `486apio`, `486ccv`, `486igb21`,
  `486wb6a3`, `4dmshl3g`, `4dmuhl3s`, `4nd04a`). They're plain IBM PC/AT clones (DOS / Windows 3.x),
  better served by a PC emulator such as 86Box.
- Left out on purpose: the AT&T 3B2 minicomputers (`3b2_300`, `3b2_310`,
  `3b2_400`, `3b2_600`). Serial-terminal Unix servers with their own WE32100
  CPU and no screen or keyboard to recreate; SIMH already runs them well.
- Left out on purpose: the ADDS 4000/260 (`4000_260`), a 1995 serial text
  terminal, and the Mera-Elzab 7951om (`7951om`), a 1987 terminal. MAME
  doesn't emulate their serial ports, and without a host computer on the other
  end there's nothing to use.
- Left out on purpose: the SGI 4D/410 (`4d410`, a server MAME can't run), the
  Wavetek 600 Cellular Activation Tester (`600cat`, test equipment), Motorola's
  MC68705 programmer boards (`705p3prg`, `705p5prg`, `705r3prg`, `705u3prg`,
  switches and lights only) and the 68k Single Board Computer (`68ksbc`, used
  only over a serial terminal).
- Tried, not added: Retro Arcade FC A6Plus (`a6plus`). Its games live on an SD
  card that isn't in the MAME set (`a6plus.chd`, and MAME doesn't emulate the
  card either); with the flash chip alone it crashes at start.
- Tried, not added: TimeTop Chaoji Zhishi Da Fuweng 1 / 2 (`6578cjz1`,
  `6578cjz2`). The SH6578 is supported in the VT core and the quiz runs to its
  title screen exactly as in MAME, but its answer pad talks over an
  undocumented port (MAME has no inputs for it either), so it can't be played.
- 3B1: save states (they'd have to carry the whole hard disk), the serial port
  and the modem / phone line. The dialer's beep and tones play.

## Layout

```
app/src/main/cpp/
  core_api.h            interface every core implements
  core_registry.cpp     machine id -> core + configuration
  common/m6502.*        shared 6502 CPU
  common/s2650.*        shared Signetics 2650 CPU
  cores/vt1682/         V.R. Technology VT1682 (two 6502s, tile/sprite video, DAC sound)
  cores/vc4000/         Interton VC 4000 family / 1292 APVS (2650 + 2636 PVI)
  cores/spg2xx/         SunPlus SPG2xx (u'nSP CPU, tiles/sprites, 16-voice SPU)
  cores/ngen/           Convergent NGEN: 80186 (+ timers, DMA, interrupts), 8259, 8254,
                        8251, 6845 text video, WD2797 / WD1010 disk module
  cores/loopy/          Casio Loopy: LoopyMSE (GPL-3, SH-1 + VDP + uPD937) in mse/, glue in loopy.cpp
  cores/vdream/         VTech V.Smile / Baby / Motion: V.Dream's vdcore (GPL-3) in vd/, globals prefixed by vd_rename.h, glue in vdream.cpp
  cores/vt369/          VT NES-on-a-chip family: VT02/03, VT09, VT32, VT "4FFx", VT369 (+ SH6578)
  cores/tm990/          TM 990/189: TMS9980A (tms9980.h), TMS9901s, TMS9918 (tms9918.h)
  cores/nixie4004/       Intel 4004 CPU (i4004.h) and the 4004 Nixie Clock board
  cores/acorn/          A7000 / A7000+: RPCEmu (GPL-2+) in rpcemu/, host side in rpcemu_glue.c, acorn.cpp
  cores/bbc/            BBC Micro family: B-em (GPL-2+) in bem/, Allegro stand-in in shim/, glue in bem_glue.c, bbc.cpp
  cores/atari800/       Atari 8-bit computers: Atari800 (GPL-2+) as libatari800 in a800/, glue in atari800.cpp
  cores/unixpc/         PC 7300 / 3B1: FreeBee (GPL-3) + Musashi 68010, glue in unixpc.cpp
                        (Musashi is shared with the Almeria core through freebee/m68k_bus.c)
  jni_bridge.cpp        Kotlin <-> core glue
app/src/main/java/com/hcode91/pocketplug/
  Machines.kt           machine list (ROM files, CRCs, skin)
  RomStore.kt           ROM import (.zip/.7z/raw) and state files
  TvView.kt             CRT television presentation
  DanceMatView.kt       dance mat controller skin
  ApvsViews.kt          1292 APVS console panel + hand controllers
tools/                  desktop headless runner for testing cores against real ROMs
```

### Adding a machine

1. Add a core under `app/src/main/cpp/cores/<chip>/` implementing `Core`, or reuse
   one with a new configuration.
2. Register it in `core_registry.cpp`.
3. Add a `MachineDef` in `Machines.kt` (and a skin if it needs a new controller).
4. Add its files to the **Required files** table above.

### Testing a core on a PC

```
make -C tools
./tools/headless 110dance 110songdancemat.bin 600 out/ "200:8,205:0"
```

Writes a screenshot every 50 frames and `audio.wav`. The last argument is an
optional input script (`frame:hexmask`). For cartridge machines pass the
cartridge file instead of the ROM, e.g. `./tools/headless 1292apvs golf.bin 400 out/`.

## Credits and licence

PocketPlug is distributed under the GNU GPL v2 or later (`LICENSE`), because the
VC 4000 core is a port of MAME's GPL-2.0+ driver (Peter Trauner, Manfred
Schneider, Robbbert). The VT1682 core (David Haywood), the 2650 CPU (Juergen
Buchmueller), the E0C6200/E0C6S46 MCU (hap) and PocketPlug's own code are
BSD-3-Clause. See `LICENSES/README.md`.
No makers' ROMs or cartridges are included.
