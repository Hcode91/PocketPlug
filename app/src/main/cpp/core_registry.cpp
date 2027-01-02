// PocketPlug - machine -> core registry
// SPDX-License-Identifier: BSD-3-Clause
//
// Add new machines here. Each entry picks a core and its configuration.

#include <algorithm>
#include "core_api.h"
#include "cores/zevio/zevio.h"
#include "cores/vt1682/vt1682.h"
#include "cores/vc4000/vc4000.h"
#include "cores/tama/tama.h"
#include "cores/gpce4/gpce4.h"
#include "cores/ocean/ocean.h"
#include "cores/vt369/vt369.h"
#include "cores/spg2xx/spg2xx.h"
#include "cores/apf/apf.h"
#include "cores/ctvboy/ctvboy.h"
#include "cores/cassvisn/cassvisn.h"
#include "cores/astrocde/astrocde.h"
#include "cores/sms/atgsms.h"
#include "cores/md/firecore.h"
#include "cores/gpl32/gpl32.h"
#include "cores/titan/titan.h"
#include "cores/gizmondo/gizmondo.h"
#include "cores/gizmondo/gizgame.h"
#include "cores/zodiac/zodiac.h"
#include "cores/hyperscan/hyperscan.h"
#include "cores/playdia/playdia.h"
#include "cores/gamewave/gamewave.h"
#include "cores/st2302/bbl380.h"
#include "cores/trkfld/trkfld.h"
#include "cores/chess/academy.h"
#include "cores/chess/bup.h"
#include "cores/electron/electron.h"
#include "cores/busicom/busicom.h"
#include "cores/apple2/apple2.h"
#include "cores/pc98/pc98.h"
#include "cores/fmtowns/fmtowns.h"
#include "cores/beos/beos.h"
#include "cores/nds/nds.h"
#include "cores/c64dtv/c64dtv.h"
#include "cores/c64/c64.h"
#include "cores/chess/accord.h"
#include "cores/chess/almeria.h"
#include "cores/chess/mephmod1.h"
#include "cores/chess/arb.h"
#include "cores/chess/vcc.h"
#include "cores/bbcbc/bbcbc.h"
#include "cores/beena/beena.h"
#include "cores/gpl162xx/gpl162xx.h"
#include "cores/gpl162xx/gpl951.h"
#include "cores/gpl162xx/gpllcd.h"
#include "cores/chess/beluga.h"
#include "cores/chess/bkc.h"
#include "cores/xavix/xavix.h"
#include "cores/xavix2/xavix2.h"
#include "cores/xavix/xavix.h"
#include "cores/chess/avrmax.h"
#include "cores/hh/hh_hmcs40.h"
#include "cores/hh/hh_ucom4.h"
#include "cores/hh/hh_sm510.h"
#include "cores/hh/hh_ht11xx.h"
#include "cores/hh/hh_cop400.h"
#include "cores/hh/hh_kmart.h"
#include "cores/hh/hh_melps4.h"
#include "cores/hh/hh_mn1400.h"
#include "cores/hh/hh_compmahj.h"
#include "cores/chalgear/chalgear.h"
#include "cores/msx/msx.h"
#include "cores/hh/hh_sm511.h"
#include "cores/hh/hh_rw5000.h"
#include "cores/hh/hh_tms1k.h"
#include "cores/kits/acrnsys1.h"
#include "cores/kits/aim65.h"
#include "cores/kits/bob85.h"
#include "cores/chess/boris.h"
#include "cores/hh/brainbaf.h"
#include "cores/chess/fidcard.h"
#include "cores/chess/bridgeb.h"
#include "cores/hitachi/bmjr.h"
#include "cores/hitachi/bml3.h"
#include "cores/altair/altair.h"
#include "cores/eu3a05/eu3a05.h"
#include "cores/eu3a05/eu3a14.h"
#include "cores/advision/advision.h"
#include "cores/adam/adam.h"
#include "cores/bit90/bit90.h"
#include "cores/plato/plato.h"
#include "cores/coleco/coleco.h"
#include "cores/cpm/cpm.h"
#include "cores/arduboy/arduboy.h"
#include "cores/arcadia/arcadia.h"
#include "cores/alice/alice.h"
#include "cores/apple1/apple1.h"
#include "cores/abc80/abc80.h"
#include "cores/pcw/pcw.h"
#include "cores/cpc/cpc.h"
#include "cores/amiga/amiga.h"
#include "cores/cdi/cdi.h"
#include "cores/c64/pet.h"
#include "cores/cgenie/cgenie.h"
#include "cores/compucolor/compucolor.h"
#include "cores/crvision/crvision.h"
#include "cores/dai/dai.h"
#include "cores/digiblast/digiblast.h"
#include "cores/ep128/ep128.h"
#include "cores/vip/vip.h"
#include "cores/channelf/channelf.h"
#include "cores/aquarius/aquarius.h"
#include "cores/dragon/dragon.h"
#include "cores/fm7/fm7.h"
#include "cores/galaksija/galaksija.h"
#include "cores/gamecom/gamecom.h"
#include "cores/gamepock/gamepock.h"
#include "cores/exelv/exelv.h"
#include "cores/heath/heath.h"
#include "cores/hp48/hp48.h"
#include "cores/gameboy/gameboy.h"
#include "cores/gp32/gp32.h"
#include "cores/intv/intv.h"
#include "cores/jupace/jupace.h"
#include "cores/scv/scv.h"
#include "cores/sorcerer/sorcerer.h"
#include "cores/apple2gs/apple2gs.h"
#include "cores/lynx48/lynx48.h"
#include "cores/atom/atom.h"
#include "cores/pv1000/pv1000.h"
#include "cores/hp80/hp80.h"
#include "cores/ibm5100/ibm5100.h"
#include "cores/interact/interact.h"
#include "cores/jaguar/jaguar.h"
#include "cores/atarilynx/atarilynx.h"
#include "cores/jr100/jr100.h"
#include "cores/jr200/jr200.h"
#include "cores/mtx/mtx.h"
#include "cores/meritum/meritum.h"
#include "cores/microbee/microbee.h"
#include "cores/microtan/microtan.h"
#include "cores/microvision/microvision.h"
#include "cores/multi8/multi8.h"
#include "cores/nascom/nascom.h"
#include "cores/tk80/tk80.h"
#include "cores/tk80/tk80bs.h"
#include "cores/kits/kim1.h"
#include "cores/vz200/vz200.h"
#include "cores/rx78/rx78.h"
#include "cores/a2600/a2600.h"
#include "cores/a7800/a7800.h"
#include "cores/atarist/atarist.h"
#include "cores/gamegear/gamegear.h"
#include "cores/palm/palm.h"
#include "cores/genesis/genesis.h"
#include "cores/nes/nes.h"
#include "cores/msxpc/msxpc.h"
#include "cores/bk/bk.h"
#include "cores/blit/blit.h"
#include "cores/bitgraph/bitgraph.h"
#include "cores/ngen/ngen.h"
#include "cores/bigboard/bigboard.h"
#include "cores/bigboard/bigbord2.h"
#include "cores/unixpc/unixpc.h"
#include "cores/atari800/atari800.h"
#include "cores/acorn/acorn.h"
#include "cores/bbc/bbc.h"
#include "cores/archi/archi.h"
#include "cores/nixie4004/nixieclock.h"
#include "cores/tm990/tm990.h"
#include "cores/loopy/loopy.h"
#include "cores/vdream/vdream.h"
#include "cores/poems/poems.h"

Core* createCore(const std::string& id)
{
    if (id == "110dance") {
        Vt1682Config c;
        c.pal = true;
        c.opcodeSwap = 0;            // the dance mat uses an unscrambled 6502
        c.romName = "110songdancemat.bin";
        c.romSize = 0x2000000;
        c.romCrc = 0xcd668e41;
        return new Vt1682Core(c);
    }
    if (id == "dance555") {      // Subor Sports and Dance Fit Games Mat D-555 (VT1682 PAL, scrambled 6502, shift-register pad)
        Vt1682Config c;
        c.pal = true;
        c.opcodeSwap = 1;
        c.exsport = true;
        c.romName = "39vf6401.u3";
        c.romSize = 0x800000;
        c.romCrc = 0x13b1ccef;
        return new Vt1682Core(c);
    }
    if (id == "exsprt48") {      // Excite Sports Wireless Interactive TV Game 48-in-1 (VT1682 NTSC, two shift-register pads)
        Vt1682Config c;
        c.pal = false;
        c.opcodeSwap = 1;
        c.exsport = true;
        c.romName = "excitesportgames_48.bin";
        c.romSize = 0x2000000;
        c.romCrc = 0x1bf239a0;
        return new Vt1682Core(c);
    }
    if (id == "fccomp88") {   // Columbus Circle FC Compact 88-in-1 (VT02/03, 4 MB)
        Vt369Config c;
        c.romName = "m29dw323db.u3";
        c.romSize = 0x400000;
        c.soc = 2;
        c.palMode = 0;
        c.twoPads = true;
        return new Vt369Core(c);
    }
    if (id == "fapocket") {   // Family Pocket 638-in-1 (VT42xx, 4 x 16 MB, a switch picks between two sets of games)
        Vt369Config c;
        c.romName = "s29gl512n.bin";
        c.romSize = 0x4000000;
        c.soc = 2;
        c.palMode = 0;
        c.bank412c = 0xff;
        return new Vt369Core(c);
    }
    if (id == "f5_620") {     // F5 Handheld Game Console 620-in-1 (VT "4FFx" SoC, 16 MB, data lines swapped)
        Vt369Config c;
        c.romName = "f5_620in1.u4";
        c.romSize = 0x1000000;
        c.soc = 1;
        c.descramble = [](std::vector<uint8_t>& rom) {
            for (size_t i = 0; i + 1 < rom.size(); i += 2) {
                const uint16_t w = uint16_t(rom[i] | rom[i + 1] << 8);
                const uint16_t v = uint16_t((w & 0xfbfb) | (w & 0x0400) >> 8 | (w & 0x0004) << 8);     // D2 and D10 (MAME also swaps D1 and D9, which leaves the titles unreadable)
                rom[i] = uint8_t(v); rom[i + 1] = uint8_t(v >> 8);
            }
        };
        return new Vt369Core(c);
    }
    // Jungle Soft Classic Max Pocket 12-in-1 handhelds (VT1682)
    if (id == "cmpmx10" || id == "cmpmx11") {
        Vt1682Config c;
        c.pal = false;
        c.mx10 = true;
        c.mx10Split = id == "cmpmx10";
        c.rotate270 = id == "cmpmx10";
        c.romName = id == "cmpmx10" ? "classicmaxpocket_vertical.u3" : "cmpmx11.bin";
        c.romSize = 0x800000;
        c.romCrc = id == "cmpmx10" ? 0x9d3614f9 : 0xe1f3590b;
        return new Vt1682Core(c);
    }
    // Radofin 1292 / 1392 Advanced Programmable Video System (VC 4000 family, cartridges)
    if (id == "1292apvs" || id == "1392apvs" || id == "vc4000" || id == "spc4000" || id == "cx3000tc" || id == "tvc4000" || id == "mpu1000" || id == "mpu2000" || id == "pp1292" || id == "pp1392" || id == "f1392" || id == "fforce2" || id == "hmg1292" || id == "hmg1392" || id == "lnsy1392" || id == "vc6000" || id == "database" || id == "vmdtbase" || id == "rwtrntcs" || id == "telngtcs" || id == "krvnjvtv" || id == "oc2000" || id == "mpt05" || id == "h21")   // the VC 4000 family: same hardware   // 1392: same hardware, internal power supply
        return new Vc4000Core();
    // Epson E0C6S46 LCD pets
    if (id == "tama") {
        TamaConfig c;
        c.romName = "tama.bin";
        c.romCrc = 0x5c864cb1;
        return new TamaCore(c);
    }
    if (id == "tamaang") {   // Angel: E0C6S48 with a 1 MHz OSC3 and a shake sensor
        TamaConfig c;
        c.romName = "tamaang.bin";
        c.romCrc = 0x87bcb59f;
        c.variant = 1;
        c.osc3 = 1000000;
        return new TamaCore(c);
    }
    if (id == "digimon" || id == "digimonv2" || id == "digimonv3") {   // Bandai Digital Monster: E0C6S48 with a 1 MHz OSC3
        TamaConfig c;
        c.romName = id + ".bin";
        c.romCrc = id == "digimon" ? 0x08ffac1b : id == "digimonv2" ? 0x19a9e54e : 0x3000cf30;
        c.variant = 1;
        c.osc3 = 1000000;
        c.portIn[2] = 0xf;     // P20: the battle link on top, nothing plugged in
        c.svgName = "digimon.svg";
        return new TamaCore(c);
    }
    if (id == "digicolr") {   // Bandai Digimon Color (2022): GeneralPlus GPCE4064B, 8 MB flash, 96 x 96 colour LCD
        Gpce4Config c;
        c.internalName = "internal_rom_221017a.bin";
        c.flashName = "dmc_v1_base.bin";
        c.lcdY = 18; c.lcdW = 96; c.lcdH = 96;
        return new Gpce4Core(c);
    }
    if (id == "alienfev") {  // Chibi Pachi: Alien Fever (Epoch, 1997): E0C6S46 on a 1 MHz OSC3, 39x16 LCD
        TamaConfig c;
        c.romName = "alienfev.bin";
        c.romCrc = 0xe561599c;
        c.osc3 = 1000000;
        c.rawWidth = 39;
        c.directKeys = true;   // K00 Mode, K01 Select, K02 Sound, K03 Handle
        return new TamaCore(c);
    }
    if (id == "168pcase") {   // Diier-D-10 168-in-1 phone case (VT369)
        Vt369Config c;
        c.romName = "25q32.u7";
        c.romSize = 0x400000;
        return new Vt369Core(c);
    }
    if (id == "265games") {   // 265-in-1 handheld (SPG2xx, 256 MB in 32 banks)
        Spg2xxConfig c;
        c.romName = "265games.bin";
        c.romSize = 0x10000000;
        // init_m527: the IRQ-disable patches MAME applies (word offsets in the ROM)
        for (uint32_t w : { 0x242500fu, 0x30284b5u, 0x340c055u, 0x4415e46u, 0x481cab4u, 0x4c12c3au,
                            0x5c0c1b4u, 0x600d62cu, 0x64103c5u, 0x68084ddu, 0x6d45cddu }) {
            c.romPatches.push_back(w); c.romPatchValues.push_back(0x0003);
        }
        c.romPatches.push_back(0x4821e25u); c.romPatchValues.push_back(0xffff);  // gym dancing
        return new Spg2xxCore(c);
    }
    if (id == "d12power" || id == "d9_500") {   // SZDiiER D12 power bank console, D9 500-in-1 handheld (VT369, 16 MB)
        Vt369Config c;
        c.romName = id == "d12power" ? "25q128.u2" : "w25q128jv.u3";
        c.romSize = 0x1000000;
        return new Vt369Core(c);
    }
    if (id == "cybar120") {   // Defender M2500P 120-in-1 (VT09, 16 MB)
        Vt369Config c;
        c.romName = "m2500p-vt09-epson,20091222ver05,_30r-sx1067-01_pcb,_12r0cob128m_12001-3d05_fw.bin";
        c.romSize = 0x1000000;
        c.soc = 2;
        c.vt09 = true;
        c.palMode = 0;
        c.ntscDmaBug = false;      // MAME force_bad_dma
        c.twoPads = true;
        return new Vt369Core(c);
    }
    if (id == "36pcase") {    // 36-in-1 classic games phone case (VT369, altswap, internal ROM + serial protection)
        Vt369Config c;
        c.romName = "25q16.ic3";
        c.romSize = 0x200000;
        c.crypt = 1;
        c.internalRomName = "internal.bin";
        c.protRomName = "serial-rom.bin";
        c.protStartByte = 1;
        c.case36 = true;
        return new Vt369Core(c);
    }
    if (id == "240in1ar") {   // 240-in-1 mini arcade cabinet (VT369, scrambled opcodes, 128 MB)
        Vt369Config c;
        c.romName = "mw-106-2g.u3";
        c.romSize = 0x8000000;
        c.crypt = 1;
        c.bank41e6 = true;
        return new Vt369Core(c);
    }
    if (id == "a6plus") {     // A6Plus mini arcade cabinet (VT369 + SD card)
        Vt369Config c;
        c.romName = "w25q64jv.u3";
        c.romSize = 0x800000;
        c.ntscDmaBug = true;
        c.sdName = "a6plus.chd";
        c.i2cSecurity = true;
        c.spiFlashWrites = true;
        return new Vt369Core(c);
    }
    if (id == "bittboy") {    // BittBoy Mini FC 300-in-1 (VT42xx: VT02/03 with $42xx registers, 2 x 16 MB)
        Vt369Config c;
        c.romName = "bittboy_flash_read_s29gl256n-tf-v2.bin";
        c.romSize = 0x2000000;
        c.soc = 2;
        c.palMode = 0;
        c.ntscDmaBug = false;      // MAME force_bad_dma
        c.bank412c = 0x04;
        return new Vt369Core(c);
    }
    if (id == "bl339") {      // BaoBaoLong 339-in-1 handheld (VT42xx, 16 MB, address and data lines swapped)
        Vt369Config c;
        c.romName = "s29gl128n10tfi01.u3";
        c.romSize = 0x1000000;
        c.soc = 2;
        c.palMode = 0;
        c.ntscDmaBug = false;      // MAME force_bad_dma
        c.descramble = [](std::vector<uint8_t>& rom) {
            // MAME init_rfcp168: A12 <-> A13 and A14 <-> A15
            for (size_t i = 0; i + 0x10000 <= rom.size(); i += 0x10000) {
                uint8_t* b = &rom[i];
                std::swap_ranges(b + 0x1000, b + 0x2000, b + 0x2000);
                std::swap_ranges(b + 0x4000, b + 0x5000, b + 0x8000);
                std::swap_ranges(b + 0x5000, b + 0x6000, b + 0xa000);
                std::swap_ranges(b + 0x6000, b + 0x7000, b + 0x9000);
                std::swap_ranges(b + 0x7000, b + 0x8000, b + 0xb000);
                std::swap_ranges(b + 0xd000, b + 0xe000, b + 0xe000);
            }
            // init_bl339: more address lines, then the data lines
            for (size_t i = 0; i + 0x1000 <= rom.size(); i += 0x1000) std::swap_ranges(&rom[i + 0x400], &rom[i + 0x800], &rom[i + 0x800]);
            for (size_t i = 0; i + 0x10 <= rom.size(); i += 0x10) std::swap_ranges(&rom[i + 0x04], &rom[i + 0x08], &rom[i + 0x08]);
            static const int from[16] = { 0, 8, 9, 11, 12, 5, 6, 14, 1, 2, 10, 3, 4, 13, 7, 15 };   // bit n <- bit from[n]
            for (size_t i = 0; i + 1 < rom.size(); i += 2) {
                uint16_t w = uint16_t(rom[i] | rom[i + 1] << 8), o = 0;
                for (int b = 0; b < 16; b++) o |= uint16_t(((w >> from[b]) & 1) << b);
                rom[i] = uint8_t(o); rom[i + 1] = uint8_t(o >> 8);
            }
        };
        return new Vt369Core(c);
    }
    if (id == "ddmsup" || id == "ddmmeg12") {   // Senario Double Dance Mania: Supreme, Mega 12 (SPG24x, 60 Hz)
        Spg2xxConfig c;
        c.romName = id == "ddmsup" ? "dancemaniasupreme.bin" : "doubledancemania.bin";
        c.romSize = 0x800000;
        c.board = 13;
        c.pal = false;
        return new Spg2xxCore(c);
    }
    if (id == "ddr33v") {     // DDRGame 16-bit TV Dance Pad (SPG24x, 60 Hz)
        Spg2xxConfig c;
        c.romName = "ddr33v.bin";
        c.romSize = 0x800000;
        c.board = 14;
        c.pal = false;
        c.romPatches = { 0x208055 };        // MAME init_ddr33v: an unknown check leaves the screen blank after the logo
        c.romPatchValues = { 0x4440 };
        return new Spg2xxCore(c);
    }
    if (id == "decathln") {   // Advance Bright Decathlon (SPG24x, 60 Hz)
        Spg2xxConfig c;
        c.romName = "decathlon.bin";
        c.romSize = 0x400000;
        c.board = 14;
        c.pal = false;
        c.romPatches = { 0x179911 };        // MAME init_tvsprt10: skips a check of a chip nobody has read
        c.romPatchValues = { 0x9241 };
        return new Spg2xxCore(c);
    }
    if (id == "dbdancem" || id == "ddrdismx" || id == "ddrstraw") {   // VT02/03 dance mats (NTSC, 2 MB)
        Vt369Config c;
        c.romName = id == "dbdancem" ? "dancemania_29lv160bt_00c222a7.bin" : id == "ddrdismx" ? "disney-ddr.bin" : "straws-ddr.bin";
        c.romSize = 0x200000;
        c.soc = 2;
        c.palMode = 0;
        c.ntscDmaBug = true;
        c.twoPads = id == "dbdancem";
        return new Vt369Core(c);
    }
    if (id == "dgun851" || id == "dgun853" || id == "dgun2500" || id == "dgun2869" || id == "dgun2959") {   // dreamGEAR / My Arcade plug and plays (VT02/03)
        Vt369Config c;
        c.romName = id == "dgun851" ? "dgun851.bin" : id == "dgun853" ? "dgpnp50n1dgun853.bin" : id == "dgun2500" ? "dgun2500.bin" : id == "dgun2869" ? "myarcaderetromicro_s29gl128p11tfiv1_0001227e.bin" : "dgun2959.bin";
        c.romSize = id == "dgun851" ? 0x400000 : id == "dgun853" ? 0x800000 : 0x1000000;      // DGUN-2500's 32 MB dump is the same 16 MB twice
        c.soc = 2;
        c.palMode = 0;
        c.ntscDmaBug = id != "dgun2959";
        c.pal = id == "dgun2959";
        c.padBoth = id == "dgun2500";
        if (id == "dgun851" || id == "dgun853") c.crypt = 0;       // JungleTac: opcode bits 5 and 6 swapped
        return new Vt369Core(c);
    }
    if (id == "fcpocket") {   // FC Pocket 600 in 1 (VT32, two halves of 32 MB, a switch picks between two sets of games)
        Vt369Config c;
        c.romName = "s29gl01gp.bin";
        c.romSize = 0x4000000;       // the other half of the chip is empty
        c.soc = 2;
        c.vt09 = c.vt32 = true;
        c.palMode = 2;
        c.bank412c = 0xfe;
        return new Vt369Core(c);
    }
    if (id == "fingerd") {    // Orb Gaming Finger Dancing (VT32, 32 MB)
        Vt369Config c;
        c.romName = "s29gl256n11tai02.u2";
        c.romSize = 0x2000000;
        c.streams = true;
        c.soc = 2;
        c.vt09 = c.vt32 = true;
        c.palMode = 2;
        return new Vt369Core(c);
    }
    if (id == "dgun2573") {   // My Arcade Gamer V (VT32, 32 MB)
        Vt369Config c;
        c.romName = "myarcadegamerportable_s29gl256p10tfi01_0001227e.bin";
        c.romSize = 0x2000000;
        c.soc = 2;
        c.vt09 = c.vt32 = true;
        c.palMode = 2;
        return new Vt369Core(c);
    }
    if (id == "dgun806") {    // dreamGEAR Plug 'N' Play 25-in-1 (SH6578, 2 MB in two halves picked by $4026 bit 7)
        Vt369Config c;
        c.romName = "dgpnpdgu806as29lv160be_000422c4.bin";
        c.romSize = 0x200000;
        c.soc = 3;
        c.board = 7;
        return new Vt369Core(c);
    }
    if (id == "denv150") {    // Denver GMP-240C 150-in-1 (VT369; the second 8 MB of the dump is unused)
        Vt369Config c;
        c.romName = "denver150in1.bin";
        c.romSize = 0x800000;
        return new Vt369Core(c);
    }
    if (id == "dgun2561") {   // My Arcade Portable Gaming System, 140 games (VT369, two 32 MB halves picked on $4152)
        Vt369Config c;
        c.romName = "dgun2561.bin";
        c.romSize = 0x4000000;
        c.bank4152 = true;
        c.internalRomName = "internal.bin";
        return new Vt369Core(c);
    }
    if (id == "dancmix3") {   // Venom TV Dance Mat 4 Games in 1 (SH6578 PAL, 1 MB)
        Vt369Config c;
        c.romName = "e28f008sa.u5";
        c.board = 6;
        c.romSize = 0x100000;
        c.soc = 3;
        c.pal = true;
        return new Vt369Core(c);
    }
    if (id == "ddrfammt") {   // Takara Dance Dance Revolution Family Mat (SSD XaviX, 2 MB)
        XavixCore::Config c;
        c.romName = "ekara_ddr_ha010_81947.bin";
        c.romSize = 0x200000;
        c.secondMat = true;
        return new XavixCore(c);
    }
    if (id == "epo_dabj" || id == "epo_dab2j" || id == "epo_dtcj" || id == "epo_sskj" || id == "epo_ssk2" || id == "epo_pabj") {   // Epoch Doraemon games on the XaviX 2
        Xavix2Core::Config c;
        c.romName = id == "epo_sskj" ? "sskj.u2" : id == "epo_ssk2" ? "ssk2.u2" : id == "epo_pabj" ? "pabj.u3" : id == "epo_dabj" ? "dabj.u3" : id == "epo_dab2j" ? "dab2j.u4" : "dtcj.u2";
        c.full = true;
        const bool sports = id == "epo_sskj" || id == "epo_ssk2";
        c.book = id != "epo_dtcj" && !sports;
        c.propeller = id == "epo_dtcj";
        c.bar = id == "epo_sskj" ? 1 : id == "epo_ssk2" ? 2 : 0;
        c.i2cSize = id == "epo_dtcj" || sports ? 0x200 : 0;   // the 24C04 on lines 16 / 17
        c.sclBit = sports ? 17 : 16; c.sdaBit = sports ? 16 : 17;
        c.lines = id == "epo_dabj" ? 448 : 480;
        return new Xavix2Core(c);
    }
    if (id == "epo_bowl") {   // Epoch Excite Bowling: SSD 2000, 2 MB, 24C04, a camera that watches the ball
        XavixCore::Config c;
        c.romName = "bowling.bin";
        c.romSize = 0x200000;
        c.cpu = 1;
        c.i2cSize = 0x200;
        c.i2cPage = 16;
        c.camera = true;
        c.camBlobs = 1;
        c.camBall = true;
        c.slowTimer = true;
        return new XavixCore(c);
    }
    if (id == "epo_epp" || id == "epo_epps" || id == "epo_epp2" || id == "epo_epp3" || id == "epo_ebox" || id == "epo_esdx" || id == "epo_esht") {   // Epoch Excite Ping Pong, Boxing and Stadium DX: infra-red rackets, gloves, ball and bat
        XavixCore::Config c;
        c.romName = id == "epo_epp" ? "excitepingpong.bin" : id == "epo_epps" ? "excitepingpong_special.bin" : id == "epo_epp2" ? "excitepingpong2.u3" : id == "epo_epp3" ? "excitepingpong3.bin" :
            id == "epo_ebox" ? "exciteboxing.bin" : id == "epo_esdx" ? "baseballdx.bin" : "tigers.u3";
        const bool balls = id == "epo_esdx" || id == "epo_esht", box = id == "epo_ebox";
        c.romSize = id == "epo_epp" || id == "epo_epps" ? 0x100000 : balls || box ? 0x400000 : 0x200000;
        c.cpu = box ? 1 : 0;
        c.irMotion = c.slowTimer = true;
        c.irKind = balls ? 3 : box ? 1 : 2;
        if (balls) c.irBit = 0x57 * 64 * 2;
        if (id == "epo_epp" || id == "epo_epps") c.irBit = 0x47 * 64 * 2;
        if (balls || box) c.backupRam = 0x4000;
        return new XavixCore(c);
    }
    if (id == "epo_fish" || id == "epo_efdx") {   // Epoch Excite Fishing and Fishing DX: SSD XaviX, a rod with a reel and a swing sensor (DX: 24C08)
        XavixCore::Config c;
        c.romName = id == "epo_fish" ? "fish.bin" : "excitefishing.bin";
        c.romSize = id == "epo_fish" ? 0x200000 : 0x400000;
        if (id == "epo_efdx") { c.i2cSize = 0x400; c.i2cPage = 16; }
        c.reel = c.slowTimer = true;
        return new XavixCore(c);
    }
    if (id == "epo_es2j") {   // Epoch Card Scan! Excite Stage: SSD 2000, 4 MB, two pads and a card slot
        XavixCore::Config c;
        c.romName = "es2j.u3";
        c.romSize = 0x400000;
        c.cpu = 1;
        c.cardSwipe = c.slowTimer = true;
        return new XavixCore(c);
    }
    if (id == "epo_crok") {   // Epoch Croket!: SSD XaviX, 4 MB, infra-red hammer and wristband; the Battle Code Banker's 24C04 plugged in
        XavixCore::Config c;
        c.romName = "sgm3244.u2";
        c.romSize = 0x400000;
        c.i2cSize = 0x200;
        c.i2cPage = 16;
        c.irMotion = true;
        c.slowTimer = true;
        return new XavixCore(c);
    }
    if (id == "epo_dmon") {   // Epoch Doraemon Wakuwaku Kuukihou: SSD XaviX, 4 MB, 24C02, two air cannons with a light sensor and a microphone
        XavixCore::Config c;
        c.romName = "doraemon.bin";
        c.romSize = 0x400000;
        c.i2cSize = 0x100;
        c.i2cPage = 8;
        c.lightGuns = c.voices = true;
        c.slowTimer = true;
        return new XavixCore(c);
    }
    if (id == "epo_stad" || id == "epo_strk" || id == "epo_tenn") {   // Epoch Excite Stadium, Striker and Tennis: SSD XaviX, infra-red bat, kick sensors and rackets
        XavixCore::Config c;
        c.romName = id == "epo_stad" ? "excitestadium.bin" : id == "epo_strk" ? "excitestriker.u5" : "excitetennis.u4";
        c.romSize = id == "epo_stad" ? 0x200000 : 0x100000;
        if (id != "epo_stad") { c.romName2 = id == "epo_strk" ? "excitestriker.u4" : "excitetennis.u2"; c.romAt2 = 0x400000; }
        c.irMotion = c.slowTimer = true;
        c.irKind = id == "epo_stad" ? 4 : 2;
        if (id == "epo_stad") c.irBit = (0x0b << 8) * 2;
        return new XavixCore(c);
    }
    if (id == "epo_quiz") {   // Epoch Quiz Ketteiban: SSD XaviX, 4 MB, battery-backed RAM, four stations of four pads
        XavixCore::Config c;
        c.romName = "quizmaster.u1";
        c.romSize = 0x400000;
        c.backupRam = 0x4000;
        c.padAdc = c.slowTimer = true;
        return new XavixCore(c);
    }
    if (id == "epo_sdb") {    // Epoch Super Dash Ball: SSD 2000, 4 MB, battery-backed RAM, two ball-and-roller controllers
        XavixCore::Config c;
        c.romName = "superdashball.bin";
        c.romSize = 0x400000;
        c.cpu = 1;
        c.backupRam = 0x4000;
        c.balls = 1;
        c.slowTimer = true;
        return new XavixCore(c);
    }
    if (id == "epo_rgfj") {   // Epoch Ryo Ishikawa Excite Golf: SSD 2002, 8 MB, 24C08, a camera on the floor
        XavixCore::Config c;
        c.romName = "rgfj.u1";
        c.romSize = 0x800000;
        c.cpu = 1;
        c.superXavix = true;
        c.i2cSize = 0x400;
        c.i2cPage = 16;
        c.camera = c.camTimed = c.camSwing = c.exPad = c.slowTimer = true;
        c.camBlobs = 1;
        return new XavixCore(c);
    }
    if (id == "epo_ntpj") {   // Epoch Hello Kitty Piano PC: SSD 2002, 8 MB, 24C64, a keyboard, a piano and a mouse
        XavixCore::Config c;
        c.romName = "ntpj.u6";
        c.romSize = 0x800000;
        c.cpu = 1;
        c.superXavix = c.piano = c.slowTimer = true;
        c.balls = 2;
        return new XavixCore(c);
    }
    if (id == "epo_golf" || id == "epo_hamc" || id == "epo_mini") {   // Epoch Excite Golf, Ham-Ham Dai Circus and mini-moni. Party!: SSD 2000, 4 MB, a camera on the floor or the TV
        XavixCore::Config c;
        c.romName = id == "epo_golf" ? "golf.bin" : id == "epo_hamc" ? "hamster.u1" : "minimoni.u1";
        c.romSize = 0x400000;
        c.cpu = 1;
        c.camera = true;
        c.slowTimer = true;
        if (id == "epo_golf") { c.i2cSize = 0x200; c.i2cPage = 16; c.camBlobs = 1; c.camSwing = true; }
        if (id != "epo_golf") c.camMirror = true;   // the camera looks at the player, the picture is a mirror
        if (id == "epo_mini") { c.i2cSize = 0x400; c.i2cPage = 16; }
        return new XavixCore(c);
    }
    if (id == "epo_tetr") {   // Epoch Minna no Tetris (SPG24x, 4 MB, 24C02, two pads)
        Spg2xxConfig c;
        c.romName = "mx29lv320mb.bin";
        c.romSize = 0x400000;
        c.board = 25;
        c.pal = false;
        return new Spg2xxCore(c);
    }
    if (id == "epo_tfp2" || id == "epo_tp2s" || id == "epo_tp2p") {   // Epoch Tokyo Friend Park II, Special! and Perfect!: SSD XaviX, two mats of three pads (24C08, then battery-backed RAM)
        XavixCore::Config c;
        c.romName = id == "epo_tfp2" ? "funpark2.u1" : id == "epo_tp2s" ? "tf2j.u3" : "grandslam.u3";
        c.romSize = id == "epo_tp2p" ? 0x800000 : 0x400000;
        if (id == "epo_tfp2") { c.i2cSize = 0x400; c.i2cPage = 16; } else c.backupRam = 0x4000;
        c.slowTimer = true;
        return new XavixCore(c);
    }
    if (id == "epo_tfit") {   // Epoch Excite Sports Tennis x Fitness: SSD 2002, 4 MB, 24C04, two infra-red rackets
        XavixCore::Config c;
        c.romName = "tennisfitness.bin";
        c.romSize = 0x400000;
        c.cpu = 1;
        c.superXavix = true;
        c.i2cSize = 0x200;
        c.i2cPage = 16;
        c.irMotion = c.slowTimer = true;
        c.irKind = 5;
        c.irBit = 0x8d * 64 * 2;
        return new XavixCore(c);
    }
    if (id == "epo_guru") {   // Epoch Gururin World: SSD XaviX, 4 MB, battery-backed RAM, a pedal crank
        XavixCore::Config c;
        c.romName = "gururinworld.bin";
        c.romSize = 0x400000;
        c.backupRam = 0x4000;
        c.dial = 2;
        c.dialSpins = c.slowTimer = true;
        return new XavixCore(c);
    }
    if (id == "epo_hamd") {   // Epoch Ham-chans Dai Shuugou: SSD XaviX, 1 MB and 2 MB, two infra-red shakers
        XavixCore::Config c;
        c.romName = "hamster.u2";
        c.romSize = 0x100000;
        c.romName2 = "hamster.u3";
        c.romAt2 = 0x400000;
        c.irMotion = c.slowTimer = true;
        c.irKind = 2;
        c.irBit = 0x47 * 64 * 2;
        return new XavixCore(c);
    }
    if (id == "epo_kabj") {   // Epoch Hello Kitty Card de Omamagoto: SSD 2002, 8 MB, a sheet of 60 keys and a card reader
        XavixCore::Config c;
        c.romName = "kabj.u2";
        c.romSize = 0x800000;
        c.cpu = 1;
        c.superXavix = true;
        c.keyboard = 2;
        c.cardCode = c.slowTimer = true;
        return new XavixCore(c);
    }
    if (id == "epo_mail") {   // Epoch TV Mail PC mail*cot: SSD XaviX, 4 MB, 24C16, a keyboard
        XavixCore::Config c;
        c.romName = "mailcot.u3";
        c.romSize = 0x400000;
        c.i2cSize = 0x800;
        c.i2cPage = 16;
        c.keyboard = 1;
        // not slowTimer: its nine rows, one a timer interrupt, have to fit in a picture
        return new XavixCore(c);
    }
    if (id == "epo_mj") {     // Epoch TV Mahjong: SSD XaviX, 2 MB, 24C02 on other pins, a jog dial
        XavixCore::Config c;
        c.romName = "marj.u4";
        c.romSize = 0x200000;
        c.i2cSize = 0x100;
        c.i2cPage = 8;
        c.sdaBit = 1; c.sclBit = 0;
        c.dial = 0;
        c.slowTimer = true;
        return new XavixCore(c);
    }
    if (id == "epo_mms" || id == "epo_mmsp") {   // Epoch mini-moni. Stage! (and Plus): SSD XaviX, 4 MB, 24C02, four foot pads
        XavixCore::Config c;
        c.romName = id == "epo_mms" ? "mmnj-main-4.u4" : "mm1j main-00.u1";
        c.romSize = 0x400000;
        c.i2cSize = 0x100;
        c.i2cPage = 8;
        c.slowTimer = true;
        return new XavixCore(c);
    }
    if (id == "epo_doka") {   // Epoch Doko Demo Doraemon: SSD 2002, 4 MB, battery-backed RAM
        XavixCore::Config c;
        c.romName = "doka.u1";
        c.romSize = 0x400000;
        c.cpu = 1;
        c.superXavix = true;
        c.backupRam = 0x1000;
        c.slowTimer = true;
        return new XavixCore(c);
    }
    if (id == "ekara" || id == "ekarag" || id == "ekaraphs") {      // Takara e-kara (SSD XaviX, 1 or 2 MB, and song cartridges)
        XavixCore::Config c;
        c.romName = id == "ekara" ? "ekara.bin" : id == "ekarag" ? "ekaragermany.bin" : "ekaraheadset.bin";
        c.romSize = id == "ekara" ? 0x100000 : 0x200000;
        c.ekara = true;
        return new XavixCore(c);
    }
    if (id == "eptvglob") {      // Epoch TV Globe (ZEVIO chip, ARM926, 128 MB NAND, a pen and a globe)
        ZevioCore::Config c;
        c.bootName = "a25l010.ic4";
        c.nandName = "k9f1g08u0b.ic8";
        c.idleLoop = 0x10031a38;
        c.idleTable = 0x100be8e0;
        return new ZevioCore(c);
    }
    if (id == "dbzscout" || id == "dbzonep") {      // Bandai Battle Taikan Kamehameha toys (Koto, ZEVIO chip, 8 MB, a camera for the hands)
        ZevioCore::Config c;
        const bool scouter = id == "dbzscout";
        c.bootName = scouter ? "mr27t6402l.ic6" : "mr27t6402l.u1";
        c.eepromName = "s24cs16a.u6";
        c.idleLoop = scouter ? 0x1007b460 : 0x100abc0c;
        c.idleTable = scouter ? 0x100f9798 : 0x101422a0;
        return new ZevioCore(c);
    }
    if (id == "marimba" || id == "poemgolf") {      // Konami Marimba Tengoku, Soukai Golf Champ (Hudson / Konami POEMS chip, a 24C08)
        PoemsCore::Config c;
        const bool golf = id == "poemgolf";
        c.romName = golf ? "poems_golf.u2" : "marimbatengoku.u2";
        c.eepromName = golf ? "at24c08a.u3" : "at24c08a.u4";
        if (!golf) c.romSize = 0x800000;
        c.swing = golf;
        return new PoemsCore(c);
    }
    if (id == "fixitflx" || id == "flufflav") return new Gpl951Core(id);      // Generalplus GPL951xx
    if (id == "ewalk2tv") {      // Konami Kenshinkeikaku TV (Hudson / Konami POEMS chip, 4 MB, a link to a pedometer)
        PoemsCore::Config c;
        c.romName = "poem.u2";
        c.pedometer = true;
        return new PoemsCore(c);
    }
    if (id == "evio") {          // Tomy evio (SSD XaviX, 2 MB, a violin with two bows and song cartridges)
        XavixCore::Config c;
        c.romName = "evio.bin";
        c.romSize = 0x200000;
        c.bow = true;
        c.backupRam = 0x4000;
        c.slowTimer = true;
        return new XavixCore(c);
    }
    if (id == "88in1joy") {   // Play Vision Joystick88 (VT02/03, 4 MB)
        Vt369Config c;
        c.romName = "88in1joystick.bin";
        c.romSize = 0x400000;
        c.soc = 2;
        c.palMode = 0;
        c.ntscDmaBug = true;
        return new Vt369Core(c);
    }
    if (id == "500in1hh") {   // 500-in-1 handheld (VT "4FFx" SoC, gbox2020 opcode swap, 16 MB)
        Vt369Config c;
        c.romName = "500in1.bin";
        c.romSize = 0x1000000;
        c.soc = 1;
        c.palMode = 0;
        c.crypt = 3;
        return new Vt369Core(c);
    }
    if (id == "arcade10" || id == "dgun2953")     // Fizz Creations Mini Arcade Console 10-in-1, My Arcade Gamer Mini (ST2302U + SPI flash)
        return new Bbl380Core();
    if (id == "cutepet")      // Dream Cube Cute Pet Park (ST2302U + 4 MB parallel flash)
        return new Bbl380Core(Bbl380Core::CUTEPET, 24000000.0);
    //B34
    if (id == "dphh8213")     // Digital Pocket Hand Held System 20-in-1, model 8213 (ST2302U, 2 MB parallel flash)
        return new Bbl380Core(Bbl380Core::PARALLEL, 24000000.0);
    if (id == "dphh8630" || id == "dphh8633")     // Digital Pocket Hand Held System 230-in-1 and 268-in-1 (ST2302U + SPI flash)
        return new Bbl380Core();
    if (id == "dphh8661")     // Digital Pocket Hand Held System 268-in-1, model 8661
        return new Bbl380Core(Bbl380Core::SPI, 24000000.0);
    if (id == "dnce2000") {   // Dance 2000 / Hot 2000 (Jin Bao SY-2000-04): a PAL famiclone, 256 KB
        Vt369Config c;
        c.romName = "dance.bin";
        c.romSize = 0x40000;
        c.soc = 2;
        c.palMode = 0;
        c.pal = true;
        c.board = 8;
        return new Vt369Core(c);
    }
    if (id == "dnv200fs") {   // Denver GMP-270CMK2, Family Sport 200-in-1 (Senca SPG24x, 128 MB)
        Spg2xxConfig c;
        c.romName = "famsport200in1.u2";
        c.romSize = 0x8000000;
        c.board = 17;
        c.pal = false;
        c.romPatches = { 0x3043c30 };      // a startup check, as MAME patches it
        c.romPatchValues = { 0xf165 };
        return new Spg2xxCore(c);
    }
    if (id == "doraphon" || id == "doraglob") {   // VTech Dora TV Explorer Phone, Dora TV Adventure Globe (SPG24x)
        Spg2xxConfig c;
        c.romName = id == "doraphon" ? "doraphone.bin" : "doraglobe.bin";
        c.romSize = 0x800000;
        c.board = 18;
        c.pal = false;
        c.motionBase = id == "doraphon";   // has a handset
        return new Spg2xxCore(c);
    }
    if (id == "dorapdc") {    // Conny / VideoJet Pocket Dream Console: Dora l'exploratrice (SPG24x)
        Spg2xxConfig c;
        c.romName = "pdc_dora_5030.bin";
        c.romSize = 0x800000;
        c.board = 19;
        c.pal = false;
        return new Spg2xxCore(c);
    }
    if (id == "doyousud") {   // SDW Games Sudoku: Do You Sudoku? (SPG24x, 1 MB, 24C16)
        Spg2xxConfig c;
        c.romName = "doyousudoku.bin";
        c.romSize = 0x100000;
        c.board = 20;
        c.pal = true;       // its clock counts 50 pictures a second
        return new Spg2xxCore(c);
    }
    //E34
    //B35
    if (id == "easports") {   // JAKKS EA Sports Classics: NHL 95 & FIFA Soccer 96 (SPG110, PAL, two pads, battery RAM)
        Spg2xxConfig c;
        c.romName = "12_11.u3";
        c.romSize = 0x600000;
        c.board = 24;
        c.spg110 = true;
        c.pal = true;
        return new Spg2xxCore(c);
    }
    if (id == "dvnimbus") {   // DVTech Nimbus 176-in-1 (VT369, 16 MB)
        Vt369Config c;
        c.romName = "2012-7-4-v1.bin";
        c.romSize = 0x1000000;
        return new Vt369Core(c);
    }
    if (id == "dreamlif" || id == "dsgnwrld" || id == "dreamlss" || id == "drumsups") {   // Hasbro Dream Life, Designer's World, Dream Life Superstar; Senario Drum Super Star
        Spg2xxConfig c;
        c.romName = id == "dreamlif" ? "dreamlife.bin" : id == "dsgnwrld" ? "designersworld.bin" : id == "dreamlss" ? "dreamlifesuperstar.bin" : "drumsuperstar.bin";
        c.romSize = id == "dreamlss" ? 0x1000000 : 0x800000;
        c.board = id == "dreamlss" ? 22 : id == "drumsups" ? 23 : 21;
        c.pal = false;
        return new Spg2xxCore(c);
    }
    if (id == "dturbogt") {   // dreamGEAR Turbo GT 50-in-1 (VT09, 8 MB)
        Vt369Config c;
        c.romName = "dgturbogt.bin";
        c.romSize = 0x800000;
        c.soc = 2;
        c.vt09 = true;
        c.palMode = 0;
        c.ntscDmaBug = false;      // MAME force_bad_dma
        return new Vt369Core(c);
    }
    if (id == "drgqst") {     // Kenshin Dragon Quest (SSD 2000, 8 MB, 24C08, the sword's camera)
        XavixCore::Config c;
        c.romName = "dragonquest.bin";
        c.romSize = 0x800000;
        c.cpu = 1;
        c.i2cSize = 0x400;
        c.i2cPage = 16;
        c.camera = true;
        c.camBlobs = 1;
        c.camPointer = true;
        return new XavixCore(c);
    }
    if (HhMm76Core::known(id)) return new HhMm76Core();         // Kmart Dunk 'n Sunk (Rockwell MM76EL)
    if (HhPic1655Core::known(id)) return new HhPic1655Core(id);   // Kmart Dr. Dunk, Ideal Flash (GI PIC1655A)
    if (id == "duelmast") {   // Takara Duel Masters: Duel Station (SSD 2000, 2 MB, 24C04, card scanner)
        XavixCore::Config c;
        c.romName = "duelmasters.u4";
        c.romSize = 0x200000;
        c.cpu = 1;
        c.i2cSize = 0x200;
        c.i2cPage = 16;
        c.cardScanner = true;
        return new XavixCore(c);
    }
    if (id == "dressmtv")     // Takara Tomy Disney Princess Dress Mania TV (GPL16220A, 8 MB)
        return new Gpl162xxCore(Gpl162xxCore::DRESSMTV);
    //E35
    if (id == "ctvboy")       // Gakken Compact Vision TV Boy (the CPU is in each cartridge)
        return new CtvBoyCore();
    if (id == "cassvisn")     // Epoch Cassette Vision (the CPU is in each cassette)
        return new CassVisionCore();
    if (id == "apfm1000")     // APF M-1000 (Rocket Patrol built in, cartridges optional)
        return new ApfCore();
    if (id == "arcade3d") {   // Millennium Arcade 3D 15-in-1 (SPG24x, JungleTac, encrypted ROM)
        Spg2xxConfig c;
        c.romName = "arcade3d.u3";
        c.romSize = 0x800000;
        c.board = 3;
        c.pal = false;
        c.decryptZeus = true;
        return new Spg2xxCore(c);
    }
    if (id == "cybrtvfe" || id == "cybrtvbb") {   // Lexibook Cyber Arcade TV (SPG24x, JungleTac, encrypted, 8 MB banks)
        Spg2xxConfig c;
        c.romName = id == "cybrtvfe" ? "jl2500fe.u6" : "jl2500bb.u6";
        c.romSize = id == "cybrtvfe" ? 0x4000000 : 0x2000000;
        c.board = 12;
        c.i2cSave = id == "cybrtvbb";
        c.pal = false;
        c.decryptZeus = true;
        return new Spg2xxCore(c);
    }
    if (id == "discpal" || id == "disppal") {   // Disney Game It! Classic Pals / Princess Pals (SPG24x, JungleTac, encrypted)
        Spg2xxConfig c;
        c.romName = id == "discpal" ? "disneyhh.bin" : "vgpocketdisney.u3";
        c.romSize = 0x400000;
        c.board = 3;
        c.pal = false;
        c.decryptZeus = true;
        return new Spg2xxCore(c);
    }
    if (id == "dinothun" || id == "dmbtjunc") {   // Power Rangers Dino Thunder: Thunder Action, Let's! TV Play Digital Monster Battle Junction
        Spg2xxConfig c;
        c.romName = id == "dinothun" ? "dinothunder.bin" : "battlejunction.u3";
        c.romSize = id == "dinothun" ? 0x400000 : 0x800000;
        c.board = id == "dinothun" ? 16 : 15;
        c.pal = false;
        return new Spg2xxCore(c);
    }
    if (id == "abltenni") {   // ABL Wireless Tennis (SPG24x, 60 Hz, motion racket on the buttons)
        Spg2xxConfig c;
        c.romName = "ablpnpwirelesstennis.bin";
        c.romSize = 0x400000;
        c.board = 1;
        c.pal = false;
        return new Spg2xxCore(c);
    }
    if (id == "ablkickb") {   // ABL Kick Boxing (SPG24x, 60 Hz, encrypted ROM)
        Spg2xxConfig c;
        c.romName = "ablkickboxing.bin";
        c.romSize = 0x800000;
        c.board = 2;
        c.pal = false;
        c.decryptAcFf = true;
        return new Spg2xxCore(c);
    }
    if (id == "backybbs") {   // Backyard Baseball & Soccer (SPG24x, 60 Hz, 93LC66 EEPROM; needs all 4 MB mapped)
        Spg2xxConfig c;
        c.romName = "backyardbs.bin";
        c.romSize = 0x400000;
        c.board = 4;
        c.pal = false;
        return new Spg2xxCore(c);
    }
    if (id == "ban_tam2") {   // Bandai Let's! TV Play Tamagotchi School Senshuken (SPG24x, 60 Hz)
        Spg2xxConfig c;
        c.romName = "tvgametamagotchi2.bin";
        c.romSize = 0x800000;
        c.board = 5;
        c.pal = false;
        return new Spg2xxCore(c);
    }
    if (id == "barbpet") {    // Mattel Barbie: I Love Pets - Pet Rescue (SPG24x, 60 Hz, 2 MB)
        Spg2xxConfig c;
        c.romName = "barbiepetrescue.u3";
        c.romSize = 0x200000;
        c.board = 6;
        c.pal = false;
        return new Spg2xxCore(c);
    }
    if (id == "carled99") {   // Excalibur Carl Edwards 99 (SPG24x, 60 Hz, wheel and pedals)
        Spg2xxConfig c;
        c.romName = "carledwards.u2";
        c.romSize = 0x400000;
        c.board = 7;
        c.pal = false;
        return new Spg2xxCore(c);
    }
    if (id == "cdlyoko") {    // Code Lyoko 25-in-1 handheld (Senca "Family Sport" SPG24x board, scrambled ROM)
        Spg2xxConfig c;
        c.romName = "clg001z.u2";
        c.romSize = 0x1000000;
        c.board = 8;
        c.pal = false;
        c.descrambleLyoko = true;
        c.romPatches = { 0x493ed };      // a startup check, as MAME patches it
        c.romPatchValues = { 0xf165 };
        return new Spg2xxCore(c);
    }
    if (id == "clikstrt") {   // LeapFrog ClickStart (SPG28x, 60 Hz, keyboard and mouse)
        Spg2xxConfig c;
        c.romName = "clickstartbios.bin";
        c.romSize = 0x800000;
        c.board = 9;
        c.pal = false;
        return new Spg2xxCore(c);
    }
    if (id == "conyteni" || id == "conyping" || id == "conyfght") {   // Conny TV games (SPG110)
        Spg2xxConfig c;
        c.romName = id == "conyteni" ? "tennis_m29w160eb.bin" : id == "conyping" ? "tvvirtualpingpong.bin" : "mx29lw320.u2";
        c.romSize = id == "conyfght" ? 0x400000 : 0x200000;
        c.board = 11;
        c.spg110 = true; c.motionBase = id == "conyfght" ? 0xd0 : 0xe0;
        c.pal = false;
        return new Spg2xxCore(c);
    }
    if (id == "colecofl")     // AtGames Colecovision Flashback (Titan 1.0C ARM SoC)
        return new TitanCore();
    if (id == "comil") {      // Character Options Who Wants to Be a Millionaire? (SPG28x, PAL)
        Spg2xxConfig c;
        c.romName = "ukmillionaire.bin";
        c.romSize = 0x400000;
        c.board = 10;
        c.pal = true;
        return new Spg2xxCore(c);
    }
    if (id == "ban_krkk") {   // Bandai Let's! TV Play Zunou Family Mattore (SPG24x, 60 Hz, mat)
        Spg2xxConfig c;
        c.romName = "quiz.bin";
        c.romSize = 0x400000;
        c.board = 5;
        c.pal = false;
        return new Spg2xxCore(c);
    }
    if (id == "afbm7800") {   // Atari Flashback (mini 7800): NES clone with an MMC3-style mapper
        Vt369Config c;
        c.romName = "atariflashbackmini7800.bin";
        c.romSize = 0x100000;
        c.soc = 2;
        c.palMode = 0;
        c.pal = true;              // MAME runs it with Dendy-style PAL timing
        c.twoPads = true;
        c.board = 4;
        return new Vt369Core(c);
    }
    if (id == "blit") return new BlitCore();    // AT&T Blit bitmap terminal (68000)
    if (id == "bitgrpha" || id == "bitgrphb")   // BBN BitGraph graphics terminal (68000)
        return new BitGraphCore(id == "bitgrphb");
    if (id == "bk0010") return new BkCore(BkCore::BK0010);     // Elektronika BK-0010 (FOCAL)
    if (id == "bk001001") return new BkCore(BkCore::BK001001); // BK-0010.01 (BASIC)
    if (id == "bk0010fd") return new BkCore(BkCore::BK0010FD); // BK-0010 with the floppy controller
    if (id == "bk0011") return new BkCore(BkCore::BK0011);
    if (id == "bk0011m") return new BkCore(BkCore::BK0011M);
    if (id == "bit90")        // Bit Corporation Bit90 (ColecoVision-compatible BASIC computer)
        return new Bit90Core();
    if (id == "coleco" || id == "colecop")   // ColecoVision, NTSC / PAL (BIOS + cartridge)
        return new ColecoCore(id == "colecop");
    if (id == "plato")        // PLATO terminal
        return new PlatoCore();
    if (id == "adam")         // Coleco ADAM (SmartWriter, ColecoVision cartridges)
        return new AdamCore();
    if (id == "advision")     // Entex Adventure Vision (BIOS + cartridge)
        return new AdvisionCore();
    if (id == "vsmile")       // VTech V.Smile (V.Dream)
        return new VdreamCore(VdreamCore::Kind::VSMILE);
    if (id == "vsmileb")      // VTech V.Smile Baby (V.Dream)
        return new VdreamCore(VdreamCore::Kind::VSMILE_BABY);
    if (id == "vsmilem")      // VTech V.Smile Motion (V.Dream)
        return new VdreamCore(VdreamCore::Kind::VSMILE_MOTION);
    if (id == "casloopy")     // Casio Loopy (LoopyMSE)
        return new LoopyCore();
    if (id == "airblsjs")     // Air-Blaster Joystick (Elan EU3A05)
        return new Eu3a05Core();
    if (id == "carlecfg")     // Excalibur Carl Edwards' Chase for Glory (Elan EU3A13)
        return Eu3a05Core::eu3a13();
    if (id == "batvgc")       // Thinkway motion-gear TV games (Elan EU3A14)
        return new Eu3a14Core(id);
    if (id == "al8800b")      // Altair 8800b (front panel)
        return new AltairCore(false);
    if (id == "al8800bt")     // Altair 8800b Turnkey
        return new AltairCore(true);
    if (id == "aim65")        // Rockwell AIM 65
        return new Aim65Core();
    if (id == "bml3" || id == "bml3mk2")     // Hitachi Basic Master Level 3 / Mark II
        return new Bml3Core(false);
    if (id == "bml3mk5")      // Hitachi Basic Master Level 3 Mark 5
        return new Bml3Core(true);
    if (id == "bridgeb")      // Fidelity Bridge Bidder
        return new BridgeBidderCore();
    if (id == "bridgec" || id == "bridgec3" || id == "bridgeca" || id == "bridgecv")   // Fidelity Bridge Challenger / III
        return new FidCardCore(id);
    if (id == "brainbaf")     // Mattel Brain Baffler
        return new BrainBafflerCore();
    if (id == "boris" || id == "borisa" || id == "borisdpl")   // Applied Concepts Boris / Boris Diplomat
        return new BorisCore(id);
    if (id == "bmjr")         // Hitachi Basic Master Jr.
        return new BmjrCore();
    if (id == "bob85")        // BOB-85 8085 trainer
        return new Bob85Core();
    if (id == "acrnsys1")     // Acorn System 1
        return new AcornSystem1Core();
    if (id == "accord")       // Novag Accord (model 875)
        return new AccordCore("novag_875_31x0b87p");
    if (HhTms1kCore::known(id))    // TI TMS1000-family handhelds (alphie, amaztron, arcmania, ...)
        return new HhTms1kCore(id);
    if (HhRw5000Core::known(id))   // Rockwell B6000 handhelds (autorace)
        return new HhRw5000Core(id);
    if (HhSm511Core::known(id))    // Sharp SM511 LCD handhelds (bassmate)
        return new HhSm511Core(id);
    if (id == "bruc100" || id == "bruc100a")   // Frael Bruc 100-1 / 100-2 (MSX1)
        return new MsxCore(id);
    if (HhCop400Core::known(id))   // COP400 handhelds (bshipg)
        return new HhCop400Core(id);
    if (id == "chalgear") return new ChalgearCore();   // Benesse Challenge Gear (MSM66573)
    if (HhCompMahjCore::known(id))   // Computer Mah-jong Yakuman
        return new HhCompMahjCore();
    if (HhMn1400Core::known(id))   // MN1400 handhelds (compperf)
        return new HhMn1400Core();
    if (HhMelps4Core::known(id))   // MELPS 4 handhelds (cfrogger)
        return new HhMelps4Core(id);
    if (HhHt11xxCore::known(id))   // Holtek HT11xx LCD handhelds (brke23p2)
        return new HhHt11xxCore(id);
    if (HhSm510Core::known(id))    // Sharp SM5xx LCD handhelds (atakaast, auslalom)
        return new HhSm510Core(id);
    if (HhUcom4Core::known(id))    // NEC uCOM-4 handhelds (alnchase, ...)
        return new HhUcom4Core(id);
    if (HhHmcs40Core::known(id))   // Hitachi HMCS40 handhelds (alnattck, ...)
        return new HhHmcs40Core(id);
    if (id == "arbv2")        // ARB V2 Sargon 4.0 (AVE Auto Response Board rebuild)
        return new ArbV2Core();
    if (id == "vcc")          // Fidelity Voice Chess Challenger (Z80 + S14001A)
        return new VccCore(false);
    if (id == "avcc")         // Fidelity Advanced Voice Chess Challenger
        return new VccCore(true);
    if (id == "ban_naru" || id == "ban_bldj" || id == "ban_dbz" || id == "ban_db2j") {   // Bandai camera games: SSD XaviX 2, 24C08, the glove unit
        Xavix2Core::Config c;
        c.romName = id == "ban_naru" ? "naruto.bin" : id == "ban_bldj" ? "bldj.u2" : id == "ban_dbz" ? "dbz.u2a" : "db2j.u3";
        c.full = c.gloves = true;
        c.lines = 480;
        return new Xavix2Core(c);
    }
    if (id == "ban_omt" || id == "ban_onep") {   // SSD 2000 + 24C04 EEPROM
        XavixCore::Config c;
        c.romName = id == "ban_omt" ? "otmj.bin" : "onepiece.bin";
        c.romSize = id == "ban_omt" ? 0x400000 : 0x800000;
        c.cpu = 1;
        c.i2cSize = 0x200;
        c.i2cPage = 16;
        c.camera = true;
        if (id == "ban_omt") c.camBlobs = 1;
        return new XavixCore(c);
    }
    if (id == "ban_ordj" || id == "ban_pr2j" || id == "ban_ult") {   // SSD 2002 (SuperXaviX)
        XavixCore::Config c;
        c.romName = id == "ban_ordj" ? "ordj.u2" : id == "ban_pr2j" ? "pr2j.u2" : "ultraman.u1";
        c.romSize = 0x800000;
        c.cpu = 1;
        c.superXavix = true;
        c.i2cSize = id == "ban_ult" ? 0x100 : 0x200;
        c.i2cPage = id == "ban_ult" ? 8 : 16;
        c.camera = id != "ban_ordj";
        if (id == "ban_ordj") { c.in1Default = 0x20; c.drumSerial = true; }
        if (id == "ban_pr2j") { c.camBar = true; c.sdaBit = 7; c.sclBit = 6; c.camOnEx = true; c.exDefault[2] = 0x80; }
        if (id == "ban_ult") c.exDefault[2] = 0x80;   // MAME's default for EX2 bit 7: skips the camera calibration   // MAME's default: skips the drumstick calibration
        return new XavixCore(c);
    }
    if (id == "ban_dn1j" || id == "ban_gkrj" || id == "ban_kksj" || id == "ban_um2j" || id == "ban_utmj") {   // more SSD 2002 (SuperXaviX) sets
        XavixCore::Config c;
        c.romName = id == "ban_dn1j" ? "dn1j.u2" : id == "ban_gkrj" ? "gkrj.u2" : id == "ban_kksj" ? "kksj.u1" : id == "ban_um2j" ? "um2j.u1" : "utmj.u7";
        c.romSize = id == "ban_gkrj" ? 0x400000 : 0x800000;
        c.cpu = 1;
        c.superXavix = true;
        bool c02 = id == "ban_gkrj" || id == "ban_kksj" || id == "ban_utmj";
        c.i2cSize = c02 ? 0x100 : 0x200;
        c.i2cPage = c02 ? 8 : 16;
        if (id == "ban_gkrj" || id == "ban_um2j") c.exDefault[2] = 0x80;   // MAME's "demo mode" default: skips the calibration
        if (id == "ban_gkrj" || id == "ban_um2j") { c.camera = true; c.camOnEx = true; }   // two hands in front of the camera; clock on EX1 bit 2
        // ban_dn1j: IN0 bit 7 blue, IN1 bit 0 yellow, IN0 bit 6 green. ban_kksj / ban_utmj: their sensor (an ADC routine
        // run from the I/O event / timer interrupts, set up over EX0) isn't emulated yet, so they stop at the title / set-up screen
#ifdef XAVIX_DEBUG
        if (getenv("XKEX2")) c.exDefault[2] = uint8_t(strtoul(getenv("XKEX2"), 0, 16));
        if (getenv("XKCAM")) { c.camera = true; c.camBlobs = atoi(getenv("XKCAM")); if (getenv("XKCAMEX")) c.camOnEx = true; if (getenv("XKCAMBAR")) c.camBar = true; }
#endif
        return new XavixCore(c);
    }
    if (id == "ban_bkgj") {   // Boukenger: SSD 2002 (SuperXaviX), 4 MB, S-24CS04A; no camera
        XavixCore::Config c;
        c.romName = "bkgj.u2";
        c.romSize = 0x400000;
        c.cpu = 1;
        c.superXavix = true;
        c.i2cSize = 0x200;
        c.i2cPage = 16;   // controls: IN0 bit 0 the gun's trigger, bits 1 / 2 the mat's right / left panels
        return new XavixCore(c);
    }
    if (id == "bistro") {     // Sega Toys Bistro Kids (SSD XaviX, 2 MB)
        XavixCore::Config c;
        c.romName = "bistro.u2";
        c.romSize = 0x200000;
        c.foodSensor = true;
        return new XavixCore(c);
    }
    if (id == "ban_krrj") {   // Keroro (SSD XaviX, 4 MB)
        XavixCore::Config c;
        c.romName = "krrj.u2";
        c.romSize = 0x400000;
        return new XavixCore(c);
    }
    if (id == "backgamc")     // Fidelity Backgammon Challenger (Z80)
        return new BkcCore();
    if (id == "gizmondo")     // Tiger Telematics Gizmondo (S3C2440 + DiskOnChip G3 + GoForce 4500)
        return new GizmondoCore();
    if (id == "bratzlfe") return new HyperScanCore();
    if (id == "hyperscan")    // Mattel HyperScan (SPG290 + CD)
        return new HyperScanCore();
    if (id == "gamewave")     // ZAPiT Game Wave (game scripts run directly)
        return new GameWaveCore();
    if (id == "playdia")      // Bandai Playdia (disc stream player)
        return new PlaydiaCore();
    if (id == "zodiac")       // Tapwave Zodiac (full hardware)
        return new ZodiacCore();
    if (id == "gizgame")      // Gizmondo games run directly (Windows CE calls handled by the emulator)
        return new GizGameCore();
    if (id == "arcadege")     // Millennium Arcade Genius (GeneralPlus GPL32600, work in progress)
        return new GplCore();
    if (id == "bananlap" || id == "bananlapa" || id == "bandolap" || id == "bandplap" || id == "bandslap" || id == "banpear" || id == "chikawac" || id == "fairicam")
        return new GplCore();     // Bandai kids' laptops: GeneralPlus GPL32612, booting from SPI flash
    if (id == "atgame40")     // AtGames 40 Bonus Games in 1 (Firecore Mega Drive clone)
        return new FirecoreCore();
    if (id == "banmrid")      // Bandai Kamen Rider Ryuki TV game: a Mega Drive on a chip running one 4 MB game (NTSC Japan)
        return new FirecoreCore("banmrid");
    if (id == "atgsms")       // AtGames SMS / Game Gear plug & play
        return new AtgSmsCore();
    if (id == "astrocde")     // Bally Professional Arcade (Z80 + Astrocade custom chips)
        return new AstrocadeCore("astro.bin");
    if (id == "astrocdl")     // Bally Home Library Computer
        return new AstrocadeCore("ballyhlc.bin");
    if (id == "astrocdw")     // Bally Computer System (white case)
        return new AstrocadeCore("bioswhit.bin");
    if (id == "avrmax")       // Elektor AVR-Max (ATmega88, LED)
        return new AvrMaxCore("elektor_081101-41.ic1", false);
    if (id == "avrmaxg")      // Elektor AVR-Max-Schachzwerg (German)
        return new AvrMaxCore("elektor_081101-41_d.ic1", false);
    if (id == "atm18mcc")     // Elektor ATM18 Mini Chess Computer (LCD)
        return new AvrMaxCore("avrmax_cc2_en-v1.0.bin", true);
    if (id == "amsterd")      // Mephisto Amsterdam (68000)
        return new MephMod1Core(false, "amsterda-u.bin", "amsterda-l.bin");
    if (id == "berl16")       // Mephisto Berlin 68000 (v0.03)
        return new AlmeriaCore(false, "berlin_68000_even.bin", "berlin_68000_odd_b003.bin", true);
    if (id == "berl16a")      // Mephisto Berlin 68000 (v0.02)
        return new AlmeriaCore(false, "berlin_68000_even.bin", "berlin_68000_odd_b002.bin", true);
    if (id == "berlinp")      // Mephisto Berlin Professional 68020
        return new AlmeriaCore(true, "berlin_020_v400.u2", "", true);
    if (id == "berlinpl")     // Mephisto Berlin Professional 68020 (London upgrade)
        return new AlmeriaCore(true, "berlin_020_london.u2", "", true);
    if (id == "alm32")        // Mephisto Almeria 32 Bit (68020)
        return new AlmeriaCore(true, "alm32.bin", "");
    if (id == "alm16")        // Mephisto Almeria 16 Bit v0.13 (68000)
        return new AlmeriaCore(false, "almeria_16bit_v0.13_even", "almeria_16bit_v0.13_odd");
    if (id == "alm16a")       // Mephisto Almeria 16 Bit v0.121
        return new AlmeriaCore(false, "almeria_16bit_v0.121_even", "almeria_16bit_v0.121_odd");
    if (id == "academy")      // Mephisto Academy (English, 04-10-88)
        return new AcademyCore("academy_engl.16k", "academy_engl.32k");
    // Apple //e (enhanced), on AppleWin
    if (id == "apple2ee") return new Apple2Core();
    if (id == "c64dtv") return new C64DtvCore();
    if (id == "c64") return new C64Core();
    if (id == "gamegear") return new GameGearCore();                    // Gearsystem
    if (id == "arduboy" || id == "arduboyfx") return new ArduboyCore(id == "arduboyfx");    // Arduboy, Ardens
    if (id == "arcadia") return new ArcadiaCore();                      // Emerson Arcadia 2001
    if (id == "alice32" || id == "alice90") return new AliceCore(id == "alice90");
    if (id == "apple1") return new Apple1Core();
    if (id == "abc80") return new Abc80Core();
    if (id == "pcw8256" || id == "pcw9512") return new PcwCore(id == "pcw9512");
    if (id == "cpc464" || id == "cpc6128") return new CpcCore(id == "cpc464");   // Caprice32
    if (id == "channelf") return new ChannelFCore();                    // Fairchild Channel F
    if (id == "dragon32") return new DragonCore(false);                 // Dragon Data Dragon 32
    if (id == "dragon64") return new DragonCore(true);                  // Dragon Data Dragon 64
    if (id == "gamepock") return new GamePocketCore();                  // Epoch Game Pocket Computer
    if (id == "scv") return new SuperCassetteVisionCore();              // Epoch Super Cassette Vision
    if (id == "sorcerer") return new SorcererCore();                    // Exidy Sorcerer
    if (id == "fm7") return new Fm7Core(false);                         // Fujitsu FM-7
    if (id == "fm77av") return new Fm7Core(true);                       // Fujitsu FM77AV
    if (id == "galaxy") return new GalaksijaCore();                     // Galaksija
    if (id == "gamecom") return new GameComCore();                      // Tiger Game.com
    if (id == "intv") return new IntellivisionCore(IntellivisionCore::INTV);// Mattel Intellivision
    if (id == "intv2") return new IntellivisionCore(IntellivisionCore::INTV2);// Mattel Intellivision II
    if (id == "intvecs") return new IntellivisionCore(IntellivisionCore::ECS);// Mattel Intellivision with the Computer Module
    if (id == "jupace") return new JupiterAceCore();                    // Cantab Jupiter Ace
    if (id == "aquarius") return new AquariusCore();                    // Mattel Aquarius
    if (id == "cdi") return new CdiCore();                              // Philips CD-i
    if (id == "cd32") return new AmigaCore();                           // PUAE
    if (id == "apple2gs" || id == "apple2gsr1") return new Apple2gsCore(id == "apple2gs");   // KEGS
    if (id == "lynx48k" || id == "lynx96k" || id == "lynx128k") return new CamputersLynxCore(id == "lynx48k" ? 48 : id == "lynx96k" ? 96 : 128);
    if (id == "atom") return new AtomCore();                            // Acorn Atom
    if (id == "pv1000") return new Pv1000Core();                        // Casio PV-1000
    if (id == "rx78") return new Rx78Core();                            // Bandai RX-78 Gundam
    if (id == "a2600") return new Atari2600Core();                      // Stella
    if (id == "a5200") return new Atari800Core(Atari800Core::k5200);    // Atari800
    if (id == "a7800") return new Atari7800Core();                      // ProSystem
    if (id == "atarist") return new AtariStCore();                      // Hatari
    if (id == "sms") return new GameGearCore(true);                     // the same, as a Master System
    if (id == "genesis") return new GenesisCore();                      // BlastEm
    if (id == "nes") return new NesCore();                              // Nestopia UE
    if (id == "hb75p" || id == "hbf700p" || id == "hbf1xv") return new MsxPcCore(id);   // blueMSX
    // Palm OS handhelds, on CloudpilotEmu
    if (id == "palmm515") return new PalmCore("PalmM515");
    if (id == "palmiiic") return new PalmCore("PalmIIIc");
    if (id == "palmvx") return new PalmCore("PalmVx");
    if (id == "palmiii") return new PalmCore("PalmIII");
    if (id == "cpm") return new CpmCore();                              // a CP/M computer, no ROMs
    if (id == "c128") return new C128Core();
    if (id == "pc9801") return new Pc98Core(Pc98Core::PC9801);
    if (id == "nds" || id == "dsi") return new NdsCore(id == "dsi");   // Nintendo DS / DSi (melonDS)
    if (id == "fmtowns") return new FmTownsCore();
    if (id == "freebsd") return new BeosCore(true);                     // the same PC
    if (id == "h8") return new HeathCore(HeathCore::H8);               // Heathkit H8, H88, H89 and H11, with the H19 terminal
    if (id == "h88") return new HeathCore(HeathCore::H88);
    if (id == "h89") return new HeathCore(HeathCore::H89);
    if (id == "h11") return new HeathCore(HeathCore::H11);
    if (id == "hp48sx") return new Hp48Core(Hp48Core::SX);              // Hewlett-Packard's calculators
    if (id == "hp48gx") return new Hp48Core(Hp48Core::GX);
    if (id == "hp49g") return new Hp48Core(Hp48Core::G49);
    if (id == "hp85") return new Hp80Core(Hp80Core::HP85);              // HP Series 80
    if (id == "hp86b") return new Hp80Core(Hp80Core::HP86B);
    if (id == "ibm5100") return new Ibm5100Core(false);                 // IBM 5100 and 5110
    if (id == "ibm5110") return new Ibm5100Core(true);
    if (id == "interact") return new InteractCore();                    // Interact Model One
    if (id == "jaguar") return new JaguarCore();                        // Virtual Jaguar
    if (id == "kim1") return new Kim1Core();                            // MOS Technology KIM-1
    if (id == "laser200") return new Vz200Core(false);                  // Video Technology Laser 200, Dick Smith VZ-200
    if (id == "vz200") return new Vz200Core(true);
    if (id == "atarilynx") return new AtariLynxCore();                  // Handy
    if (id == "jr100" || id == "jr100u") return new Jr100Core(id == "jr100u");        // National, Panasonic
    if (id == "jr200" || id == "jr200u") return new Jr200Core(id == "jr200u");
    if (id == "mtx512") return new MtxCore();                           // Memotech
    if (id == "meritum1" || id == "meritum2") return new MeritumCore(id == "meritum1" ? 1 : 2);
    if (id == "mbee") return new MicrobeeCore(MicrobeeCore::STANDARD);  // Applied Technology Microbee
    if (id == "mbeeic") return new MicrobeeCore(MicrobeeCore::IC);
    if (id == "mbeeppc") return new MicrobeeCore(MicrobeeCore::PREMIUM);
    if (id == "microtan65") return new MicrotanCore();                  // Tangerine
    if (id == "microvision") return new MicrovisionCore();              // Milton Bradley
    if (id == "multi8") return new Multi8Core();                        // Mitsubishi
    if (id == "nascom1" || id == "nascom2") return new NascomCore(id == "nascom1" ? 1 : 2);
    if (id == "tk80") return new Tk80Core();                            // NEC
    if (id == "tk80bs") return new Tk80bsCore();
    if (id == "exl100") return new ExelvCore();                         // Exelvision EXL 100
    if (id == "gameboy") return new GameBoyCore(GameBoyCore::DMG);      // mGBA
    if (id == "gp32") return new Gp32Core;
    if (id == "gbcolor") return new GameBoyCore(GameBoyCore::CGB);
    if (id == "gba") return new GameBoyCore(GameBoyCore::AGB);
    if (id == "beos") return new BeosCore();
    if (id == "pc9821") return new Pc98Core(Pc98Core::PC9821);
    // Busicom 141-PF printing calculator (Intel 4004)
    if (id == "busicom") return new BusicomCore();
    // Acorn Electron with the BT Merlin M2105 expansion
    if (id == "electron") return new ElectronCore(false);
    if (id == "btm2105") return new ElectronCore(true);
    // Mephisto Blitz- und Problemlösungs-Modul (sets 1-3, the 1985 prototype, the 2025 version)
    if (id == "bup") return new BupCore("bup_1.bin", "bup_2.bin", false, false);
    if (id == "bupa") return new BupCore("bupa_1.bin", "bupa_2.bin", false, false);
    if (id == "bupb") return new BupCore("a1", "b1", false, false);
    if (id == "bupp") return new BupCore("8-b_18.1.85", "c-f_18.1.85", true, false);
    if (id == "bup25") return new BupCore("bup_v25.2-1.bin", "bup_v25.2-2.bin", false, true);
    if (id == "abl4play")     // 4 Player System 10-in-1 (trkfldch SoC, 65C816)
        return new TrkfldCore("abl4play.bin", 0x800000);
    if (id == "ablpinb") {    // ABL Pinball (VT02/03 PAL, plunger and flippers)
        Vt369Config c;
        c.romName = "abl_pinball.bin";
        c.romSize = 0x200000;
        c.soc = 2;
        c.palMode = 0;
        c.pal = true;
        c.board = 1;
        return new Vt369Core(c);
    }
    if (id == "ablping") {    // ABL Ping Pong (VT02/03 "sports" PAL, sensor bat on the extended IO port)
        Vt369Config c;
        c.romName = "abl_pingpong.bin";
        c.romSize = 0x200000;
        c.soc = 2;
        c.palMode = 0;
        c.pal = true;
        c.board = 2;
        const uint8_t order[6] = { 2, 5, 0, 4, 3, 1 };
        std::copy(order, order + 6, c.order2012);
        return new Vt369Core(c);
    }
    if (id == "ablmini") {    // ABL Double Players Mini Joystick 80-in-1 (VT02/03 Waixing PAL, 8 MB)
        Vt369Config c;
        c.romName = "ablmini.bin";
        c.romSize = 0x800000;
        c.soc = 2;
        c.palMode = 0;
        c.pal = true;
        const uint8_t scr[6] = { 3, 2, 1, 0, 5, 4 }, order[6] = { 1, 0, 5, 4, 3, 2 };
        std::copy(scr, scr + 6, c.scramble8000);
        std::copy(order, order + 6, c.order2012);
        c.twoPads = true;
        return new Vt369Core(c);
    }
    if (id == "bb6578") {     // DaiDaiXing TV Games Baseball (SH6578, NTSC, 512 KB)
        Vt369Config c;
        c.romName = "tv game baseball.bin";
        c.romSize = 0x80000;
        c.soc = 3;
        c.extProt = true;
        return new Vt369Core(c);
    }
    if (id == "bandgpad" || id == "bancook") {   // Bandai SH6578 sets (NTSC, 1 MB)
        Vt369Config c;
        c.romName = id == "bandgpad" ? "gamepad.bin" : "mx27c8000.ic2";
        c.romSize = 0x100000;
        c.soc = 3;
        return new Vt369Core(c);
    }
    if (id == "cpatrolm") {   // TimeTop City Patrolman (SH6578 PAL, 1 MB)
        Vt369Config c;
        c.romName = "citypatrolman.bin";
        c.romSize = 0x100000;
        c.soc = 3;
        c.pal = true;
        c.board = 5;
        return new Vt369Core(c);
    }
    if (id == "ablwikid") {   // ABL Wikid Joystick 14-in-1 (SH6578 PAL, 2 MB in two 1 MB halves)
        Vt369Config c;
        c.romName = "mx29f1610atc.u2";
        c.romSize = 0x200000;
        c.soc = 3;
        c.pal = true;
        c.board = 3;
        return new Vt369Core(c);
    }
    if (id == "990189")       // TI TM 990/189 University Board
        return new Tm990Core(false);
    if (id == "990189v")      // ... with the Video Board Interface (TMS9918)
        return new Tm990Core(true);
    if (id == "4004clk")      // 4004 Nixie Clock (Intel 4004)
        return new NixieClockCore();
    if (id == "a1200xl")      // Atari 1200XL (Atari800)
        return new Atari800Core(Atari800Core::k1200XL);
    if (id == "a130xe")       // Atari 130XE (Atari800)
        return new Atari800Core(Atari800Core::k130XE);
    if (id == "a400")         // Atari 400, NTSC (Atari800)
        return new Atari800Core(Atari800Core::k400);
    if (id == "a400pal")      // Atari 400, PAL (Atari800)
        return new Atari800Core(Atari800Core::k400PAL);
    if (id == "a800") return new Atari800Core(Atari800Core::k800);
    if (id == "a800pal") return new Atari800Core(Atari800Core::k800PAL);
    if (id == "a600xl") return new Atari800Core(Atari800Core::k600XL);
    if (id == "a800xl") return new Atari800Core(Atari800Core::k800XL);
    if (id == "a800xlp") return new Atari800Core(Atari800Core::k800XLPAL);
    if (id == "a65xe") return new Atari800Core(Atari800Core::k65XE);
    if (id == "a800xe") return new Atari800Core(Atari800Core::k800XE);
    if (id == "aa305" || id == "aa310" || id == "aa440" || id == "aa4101" || id == "aa540" ||
        id == "aa3000" || id == "aa5000" || id == "aa3010" || id == "aa3010_de" || id == "aa3020" ||
        id == "aa4000" || id == "aa4" || id == "aa500")   // Acorn Archimedes family (Arculator)
        return new ArchiCore(id);
    if (BbcCore::known(id))   // Acorn BBC Micro family (B-em)
        return new BbcCore(id);
    if (id == "beluga")        // Novag Beluga
        return new BelugaCore();
    if (id == "beijuehh")      // Beijue 220-in-1 handheld (GPL16218B)
        return new Gpl162xxCore(Gpl162xxCore::BEIJUEHH);
    if (id == "bornkidh") {    // BornKid 100-in-1 handheld (same board as beijuehh, blocks reordered)
        auto* c = new Gpl162xxCore(Gpl162xxCore::BEIJUEHH);
        c->setBlockSwap();
        return c;
    }
    if (id == "bkrankp") return new Gpl162xxCore(Gpl162xxCore::SPISPI);
    if (id == "beambox")       // Rescue Bots Beam Box (GPL16258VB + NAND)
        return new Gpl162xxCore(Gpl162xxCore::BEAMBOX);
    if (id == "bkid218")      // BornKid BC-19 218-in-1 (GPL162xx with an LCD controller)
        return new GplLcdCore("218n1_25q64csig_c84017.bin", 0x800000);
    if (id == "bfmpac" || id == "bfgalaga" || id == "bfdigdug" || id == "bfpacman" ||
        id == "bfspyhnt" || id == "bftetris")   // Basic Fun mini arcades (GPL951xx)
        return new Gpl951Core(id);
    if (id == "beena")         // Sega Toys Advanced Pico BEENA
        return new BeenaCore();
    if (id == "bbcbc")         // Unicard Bridge Companion
        return new BbcbcCore();
    if (id == "a7000")        // Acorn A7000 (RPCEmu), RISC OS 3.60
        return new AcornCore(AcornCore::kA7000);
    if (id == "a7000p")       // Acorn A7000+ (RPCEmu), RISC OS 3.71
        return new AcornCore(AcornCore::kA7000Plus);
    if (id == "3b1")          // AT&T UNIX PC / PC 7300 / 3B1 (68010, FreeBee)
        return new UnixPcCore();
    if (id == "bigboard" || id == "bigboard5" || id == "mk82" || id == "mojmikro" || id == "x820")   // Big Board family CP/M computers (Z80)
        return new BigBoardCore(id);
    if (id == "bigbord2")     // Big Board II (Z80, 6845, MB8877)
        return new BigBoard2Core();
    if (id == "ngen")         // Convergent NGEN CP-001 / Burroughs B26 workstation (80186)
        return new NgenCore();
    if (id == "cdtv") return new AmigaCore(true);          // Commodore CDTV (PUAE)
    if (id == "c16" || id == "plus4") return new Plus4Core(id == "plus4");                          // Commodore 16, Plus/4 (VICE)
    if (id == "pet2001" || id == "pet4032" || id == "cbm8032") return new PetCore(id == "cbm8032" ? 2 : id == "pet4032");  // Commodore PET (VICE)
    if (id == "cgenie") return new ColourGenieCore();      // EACA Colour Genie EG2000
    if (id == "compclr2") return new CompucolorCore();     // Compucolor II
    if (id == "vip") return new CosmacVipCore();           // RCA COSMAC VIP
    if (id == "crvision") return new CreatiVisionCore();   // VTech CreatiVision
    if (id == "dai") return new DaiCore();                 // DAI Personal Computer
    if (id == "digiblast") return new DigiblastCore();     // Nikko digiBLAST
    if (id == "ep64" || id == "ep128") return new EnterpriseCore(id == "ep128");                    // Enterprise 64 and 128
    if (id == "oceanpet")    // built-in original game, no ROM
        return new OceanPetCore();
    return nullptr;
}
