// PocketPlug - TI TMS1000-family handhelds (port of MAME's handheld/hh_tms1k.cpp, hap)
// SPDX-License-Identifier: GPL-2.0-or-later

#include "hh_tms1k.h"
#include <cmath>
#include <cstring>
#include <algorithm>
#include <cstdio>
#include <cstdlib>

namespace {
enum Kind { ALPHIE, AMAZTRON, ARCMANIA, EBBALL, EBBALL2, EBBALL3, EBKNIGHT, EBASKB2, DXFOOTB, EFOOTB4, EINVADER, ESBATTLE, ESOCCER, F2PBBALL, F3IN1, FINGBOWL, ELECBOWL, ELECDET, ELECIQ, ARRBALL, BANKSHOT, BBEAR, BCHEETAH, BIGTRAK, BLASTIT, BSHIP, BSHIPB, CCHIME,
    CMSPORT, CNBASKB, CNFBALL, CNFBALL2, CNSECTOR, COMP4, COMPARC, COPYCAT, CQBACK, DATAMAN, DITTO };
// the guessed output PLA (O0 = bit 0 of the index)
// Computerized Arcade's output PLA isn't dumped either: MAME's, worked out by hand
const uint16_t kComparcOpla[0x20] = { 0,1,2,4,8,0x10,0x20,0x40, 0x80 };
// Electronic Bowling's isn't either: MAME's, worked out by hand; entries 10, 14 and 15 are read off the program
// (the 0 of frame 10, blank digits, and the all-segments test)
const uint16_t kElecbowlOpla[0x20] = { 0x3f, 0x06, 0x5b, 0x4f, 0x66, 0x6d, 0x7d, 0x07, 0x7f, 0x6f, 0x3f, 0x8b, 0x8c, 0x8d, 0x00, 0x7f,
    0, 1, 2, 3, 4, 5, 6, 7, 0x98, 0x99, 0x9a, 0x9b, 0x9c, 0x9d, 0x9e, 0x9f };
const uint16_t kAlphieOpla[0x20] = { 0,1,0,1,0,1,0,1,0,1,0,1,0,1,0,1, 0,1,0,1,0,1,0,1,0,1,0,1,0,1,0,1 };
}

struct Tms1kGame {
    const char* id;
    Kind kind;
    TMS1K::Type type;
    double clock;
    const char* rom;
    const char* mpla;
    const char* opla;          // nullptr: table
    const uint16_t* otable;
    const char* svg;           // "" = drawn by the skin
    int rows, cols;
};

namespace {
const Tms1kGame kGames[] = {
    // Chromatronics Chroma-Chime (1977): TMS1000 programmable doorbell, no display. Options: 0 switch 1 (A-H),
    // 1 switch 2 (1-3), 2 tempo knob and 3 tone knob (0-2: low / middle / high)
    { "cchime", CCHIME, TMS1K::TMS1000, 400000, "mp0027a.n1", "tms1000_common2_micro.pla", "tms1000_cchime_output.pla", nullptr, "", 1, 1 },
    // Playskool Alphie (1978): TMS1000, 5 LEDs on the robot
    { "alphie", ALPHIE, TMS1K::TMS1000, 350000, "us4280809", "tms1000_common2_micro.pla", nullptr, kAlphieOpla, "", 1, 5 },
    // Coleco Amaze-A-Tron (1978): TMS1100, 2 digits + 2 LEDs, 5x5 pressure board
    { "amaztron", AMAZTRON, TMS1K::TMS1100, 300000, "mp3405", "tms1100_common3_micro.pla", "tms1100_amaztron_output.pla", nullptr, "", 4, 7 },
    // Milton Bradley Electronic Arcade Mania (1983): TMS1100, 9 LEDs
    // A-One LSI Arrange Ball (1980): TMS1000, 2 digits + 22 LEDs (7 x 7 matrix)
    { "arrball", ARRBALL, TMS1K::TMS1000, 325000, "mp0166", "tms1000_common2_micro.pla", "tms1000_arrball_output.pla", nullptr, "", 7, 7 },
    // Parker Brothers Bank Shot (1980): TMS1400, 70 LEDs on a pool table (R2-R10 x O0-O7)
    { "bankshot", BANKSHOT, TMS1K::TMS1400, 475000, "mp7313", "tms1100_common1_micro.pla", "tms1400_bankshot_output.pla", nullptr, "", 11, 8 },
    // Hasbro / Tiger Bingo Bear (1986): TMS1100 + TMS5110A speech from 2 x 16 KB VSMs, no display
    { "bbear", BBEAR, TMS1K::TMS1100, 320000, "e7cl04n2l", "tms1100_common1_micro.pla", "tms1100_bbear_output.pla", nullptr, "", 1, 1 },
    // Bandai System Control Car: Cheetah (1979): TMS1000, a programmable buggy; the "display" is its
    // motors: column 0 steer left (O0), 1 drive (O1), 2 steer right (O2)
    { "bcheetah", BCHEETAH, TMS1K::TMS1000, 350000, "mp0915", "tms1000_common2_micro.pla", "tms1000_bcheetah_output.pla", nullptr, "", 1, 3 },
    // Milton Bradley Big Trak (1979): TMS1000, a programmable tank; the "display" is one row:
    // 0 IR LED, 1 lamp, 2 left motor forward, 3 left reverse, 4 right forward, 5 right reverse
    { "bigtrak", BIGTRAK, TMS1K::TMS1000, 200000, "mp3301a", "tms1000_common4_micro.pla", "tms1000_bigtrak_output.pla", nullptr, "", 1, 6 },
    // Entex Blast It (1980): TMS1000, 3 digits + 49 LEDs (R1-R7 x O0-O6, digits R8-R10), 1-bit sound
    { "blastit", BLASTIT, TMS1K::TMS1000, 425000, "mp0230", "tms1000_common2_micro.pla", "tms1000_blastit_output.pla", nullptr, "", 10, 7 },
    // Milton Bradley Electronic Battleship 4750A (1977) / 4750B (1978): TMS1000, the explosion light bulb;
    // the sound (discrete circuit / SN76477) isn't emulated
    { "bship", BSHIP, TMS1K::TMS1000, 200000, "mp3201", "tms1000_common1_micro.pla", "tms1000_bship_output.pla", nullptr, "", 1, 1 },
    { "bshipb", BSHIPB, TMS1K::TMS1000, 200000, "mp3208", "tms1000_common1_micro.pla", "tms1000_bshipb_output.pla", nullptr, "", 1, 1 },
    // Conic Electronic Multisport (1979): TMS1000, 33 LEDs (one brighter: your player) and 2 digits
    { "cmsport", CMSPORT, TMS1K::TMS1000, 350000, "mp0168.u1", "tms1000_common2_micro.pla", "tms1000_cmsport_output.pla", nullptr, "", 9, 8 },
    // Conic Electronic Basketball (1979): TMS1000, 30 LEDs and 2 digits
    { "cnbaskb", CNBASKB, TMS1K::TMS1000, 375000, "mp0907", "tms1000_common2_micro.pla", "tms1000_cnbaskb_output.pla", nullptr, "", 9, 7 },
    // Conic Electronic Football (1979): TMS1000 + DS8874, 27 LEDs and 7 digits
    { "cnfball", CNFBALL, TMS1K::TMS1000, 350000, "mp0170", "tms1000_common2_micro.pla", "tms1000_cnfball_output.pla", nullptr, "", 9, 11 },
    // Conic Electronic Football II (1979): TMS1100, 9 digits that double as the field, 18 more LEDs;
    // its output PLA is dumped as a table
    { "cnfball2", CNFBALL2, TMS1K::TMS1100, 325000, "mp1181", "tms1100_common2_micro.pla", "tms1100_cnfball2_output.bin", nullptr, "", 9, 11 },
    // Parker Brothers Code Name: Sector (1977): TMS0970, 6 digits and 4 compass LEDs, no sound
    { "cnsector", CNSECTOR, TMS1K::TMS0970, 250000, "mp0905bnl_za0379", "tms0970_common3_micro.pla", "tms0980_cnsector_output.pla", nullptr, "", 10, 8 },
    // Milton Bradley Comp IV (1977): TMS0970, 10 lamps, no sound
    { "comp4", COMP4, TMS1K::TMS0970, 250000, "tmc0904nl_cp0904a", "tms0970_comp4_micro.pla", "tms0980_comp4_output.pla", nullptr, "", 1, 11 },
    // Tandy Computerized Arcade (1981): TMS1100, 12 lamps under the buttons (columns 1-12)
    { "comparc", COMPARC, TMS1K::TMS1100, 375000, "cd7282sl", "tms1100_common1_micro.pla", nullptr, kComparcOpla, "", 1, 13 },
    // Tiger Copy Cat (1979): TMS1000, 4 LEDs (yellow, orange, red, green)
    { "copycat", COPYCAT, TMS1K::TMS1000, 320000, "mp0919", "tms1000_common2_micro.pla", "tms1000_copycat_output.pla", nullptr, "", 1, 4 },
    // Tiger Ditto / Tandy Electronic Pocket Repeat (1981): TMS1700, 4 LEDs (yellow, blue, orange, red)
    { "ditto", DITTO, TMS1K::TMS1700, 275000, "mp1801", "tms1000_ditto_micro.pla", "tms1000_ditto_output.pla", nullptr, "", 1, 4 },
    // Coleco Electronic Quarterback (1978): TMS1100, 9 digits that double as the field, 18 more LEDs
    { "cqback", CQBACK, TMS1K::TMS1100, 310000, "mp3415.u4", "tms1100_common3_micro.pla", "tms1100_cqback_output.pla", nullptr, "", 9, 11 },
    // Texas Instruments DataMan (1977): TMS1980, cyan VFD of 9 positions (three are special signs), no sound;
    // column 7 of row 4 is the = sign (R9)
    { "dataman", DATAMAN, TMS1K::TMS1980, 300000, "tmc1982nl", "tms0270_common2_micro.pla", "tms1980_dataman_output.pla", nullptr, "", 9, 8 },
    { "arcmania", ARCMANIA, TMS1K::TMS1100, 250000, "m34078a", "tms1100_common1_micro.pla", "tms1100_arcmania_output.pla", nullptr, "", 1, 9 },
    // Entex Electronic Baseball, 2 and 3 (1979-80): lamps on a diamond, the pitcher's keys on a second pad
    { "ebball", EBBALL, TMS1K::TMS1000, 375000, "mp0914", "tms1000_common2_micro.pla", "tms1000_ebball_output.pla", nullptr, "", 9, 7 },
    { "ebball2", EBBALL2, TMS1K::TMS1000, 350000, "mp0923", "tms1000_common2_micro.pla", "tms1000_ebball2_output.pla", nullptr, "", 10, 8 },
    { "ebball3", EBBALL3, TMS1K::TMS1100, 340000, "6007_mp1204", "tms1100_common2_micro.pla", "tms1100_ebball3_output.pla", nullptr, "", 10, 7 },
    // Entex Black Knight Pinball (1982): 40 lamps and three digits
    { "ebknight", EBKNIGHT, TMS1K::TMS1100, 350000, "mp1296", "tms1100_common2_micro.pla", "tms1100_ebknight_output.pla", nullptr, "", 10, 7 },
    // Entex Basketball 2 (1980): the ball carrier's lamp is brighter
    { "ebaskb2", EBASKB2, TMS1K::TMS1100, 360000, "6010_mp1218", "tms1100_common2_micro.pla", "tms1100_ebaskb2_output.pla", nullptr, "", 10, 7 },
    // Tiger Deluxe Football with Instant Replay (1980): 40 pairs of red and green lamps, four digits
    { "dxfootb", DXFOOTB, TMS1K::TMS1400, 425000, "mp7302", "tms1100_common2_micro.pla", "tms1400_dxfootb_output.pla", nullptr, "", 14, 8 },
    // Entex Color Football 4 (1980): TMS1670, 5 x 10 players and six digits
    { "efootb4", EFOOTB4, TMS1K::TMS1670, 400000, "6009_mp7551", "tms1100_common2_micro.pla", "tms1400_efootb4_output.pla", nullptr, "", 16, 7 },
    // Entex Space Invader (1980): TMS1100, lamps behind a mask of invaders, three digits
    { "einvader", EINVADER, TMS1K::TMS1100, 320000, "mp1211", "tms1100_common2_micro.pla", "tms1100_einvader_output.pla", nullptr, "", 10, 8 },
    // Entex Electronic Soccer (1979): TMS1000, 30 lamps (your own player's is brighter) and two digits
    { "esoccer", ESOCCER, TMS1K::TMS1000, 475000, "mp0158.ic1", "tms1000_common2_micro.pla", "tms1000_esoccer_output.pla", nullptr, "", 10, 7 },
    // Entex Space Battle (1979): TMS1000, 36 lamps and two digits
    { "esbattle", ESBATTLE, TMS1K::TMS1000, 450000, "en-6004_mp0920", "tms1000_common2_micro.pla", "tms1000_esbattle_output.pla", nullptr, "", 10, 8 },
    // Fonas 2 Player Baseball (1979): TMS1000, 35 lamps and four digits
    { "f2pbball", F2PBBALL, TMS1K::TMS1000, 325000, "mp0154", "tms1000_common2_micro.pla", "tms1000_f2pbball_output.pla", nullptr, "", 9, 8 },
    // Fonas 3 in 1: Football, Basketball, Soccer (1979): TMS1100, 40 lamps (your own player's is brighter) and four digits
    { "f3in1", F3IN1, TMS1K::TMS1100, 300000, "mp1185", "tms1100_common2_micro.pla", "tms1100_f3in1_output.pla", nullptr, "", 10, 8 },
    // Tiger Finger Bowl (1981): TMS1100, sixteen touch pads on a race track and three digits; its output PLA is dumped as a table
    { "fingbowl", FINGBOWL, TMS1K::TMS1100, 250000, "mp1288", "tms1100_common2_micro.pla", "tms1100_fingbowl_output.bin", nullptr, "", 3, 7 },
    // Marx Series 300 Electronic Bowling (1978): TMS1100, ten pins and the score; its output PLA isn't dumped
    { "elecbowl", ELECBOWL, TMS1K::TMS1100, 350000, "mp3403.u9", "tms1100_common3_micro.pla", nullptr, kElecbowlOpla, "", 9, 8 },
    // Ideal Electronic Detective (1979): TMS0980, a line of seven letters and digits
    { "elecdet", ELECDET, TMS1K::TMS0980, 450000, "mp6100a", "tms0980_common1_micro.pla", "tms0980_elecdet_output.pla", nullptr, "", 7, 7 },
    // Conic Electronic I.Q. (1979): TMS1000, a 6 x 5 grid of lamps and two digits
    { "eleciq", ELECIQ, TMS1K::TMS1000, 325000, "mp0908", "tms1000_common2_micro.pla", "tms1000_eleciq_output.pla", nullptr, "", 9, 7 },
};
const Tms1kGame* find(const std::string& id)
{
    for (auto& g : kGames) if (id == g.id) return &g;
    return nullptr;
}
const RomFile* file(const std::vector<RomFile>& roms, const char* name)
{
    for (auto& r : roms) if (r.name == name) return &r;
    return nullptr;
}
}

bool HhTms1kCore::known(const std::string& game) { return find(game) != nullptr; }

HhTms1kCore::HhTms1kCore(const std::string& game) : m_g(find(game)) { std::memset(&m_s, 0, sizeof(m_s)); }

bool HhTms1kCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    if (!m_g) { error = "Unknown game"; return false; }
    const RomFile* rom = file(roms, m_g->rom);
    const RomFile* mp = file(roms, m_g->mpla);
    const RomFile* op = m_g->opla ? file(roms, m_g->opla) : nullptr;
    if (!rom) { error = std::string("Missing ") + m_g->rom; return false; }
    if (!mp) { error = std::string("Missing ") + m_g->mpla; return false; }
    if (m_g->opla && !op) { error = std::string("Missing ") + m_g->opla; return false; }
    if (!loadScreen(roms, m_g->svg, m_g->rows, m_g->cols, error)) return false;
    if (m_g->kind == BBEAR) {
        const RomFile* v0 = file(roms, "cm62056");
        const RomFile* v1 = file(roms, "cm62057");
        if (!v0 || !v1) { error = "Missing the speech ROMs (cm62056, cm62057)"; return false; }
        m_vsmRom.assign(0x10000, 0xff);     // 8000-bfff: the module slot (empty)
        std::memcpy(m_vsmRom.data(), v0->data.data(), std::min<size_t>(v0->data.size(), 0x4000));
        std::memcpy(m_vsmRom.data() + 0x4000, v1->data.data(), std::min<size_t>(v1->data.size(), 0x4000));
        m_vsm.setRom(m_vsmRom.data(), 0x10000);
        m_tms.init(&m_vsm);
        m_tms.update = [this] { speechTo(now()); };
        m_speechOn = true;
    }
    m_cpu.configure(m_g->type, this);
    if (m_g->otable) m_cpu.setOutputTable(m_g->otable);
    if (m_g->kind == CNFBALL2 || m_g->kind == FINGBOWL) {
        m_otab.assign(32, 0);
        for (size_t i = 0; i < 32 && i < op->data.size(); i++) m_otab[i] = op->data[i];
        m_cpu.setOutputTable(m_otab.data());
    }
    if (m_g->type == TMS1K::TMS0980) {
        const RomFile* sp = file(roms, "tms0980_common1_segment.pla");
        if (!sp) { error = "Missing tms0980_common1_segment.pla"; return false; }
        if (!m_cpu.setSegmentPla(std::string(sp->data.begin(), sp->data.end()), error)) return false;
    }
    if (m_g->type == TMS1K::TMS1980 || m_g->type == TMS1K::TMS0980) {
        const RomFile* ip = file(roms, "tms0980_common1_instr.pla");
        if (!ip) { error = "Missing tms0980_common1_instr.pla"; return false; }
        if (!m_cpu.setInstrPla1980(std::string(ip->data.begin(), ip->data.end()), error)) return false;
    }
    if (m_g->type == TMS1K::TMS0970) {
        const char* seg = m_g->kind == COMP4 ? "tms0980_comp4_segment.pla" : "tms0980_common2_segment.pla";
        const RomFile* ip = file(roms, "tms0970_common2_instr.pla");
        const RomFile* sp = file(roms, seg);
        if (!ip) { error = "Missing tms0970_common2_instr.pla"; return false; }
        if (!sp) { error = std::string("Missing ") + seg; return false; }
        if (!m_cpu.setPlas0970(std::string(ip->data.begin(), ip->data.end()), std::string(sp->data.begin(), sp->data.end()), error)) return false;
    }
    if (m_g->kind == CMSPORT || m_g->kind == CNBASKB || m_g->kind == CNFBALL) m_disp.setBrightLevel(0.1f);
    if (m_g->kind == CQBACK) { m_disp.setLevel(0.003f); m_disp.setBrightLevel(0.03f); }   // your own players are brighter
    if (m_g->kind == EBASKB2) m_disp.setBrightLevel(0.1f);     // the ball carrier
    if (m_g->kind == EINVADER) m_disp.setBrightLevel(0.1f);    // an explosion
    if (m_g->kind == F3IN1) { m_disp.setLevel(0.003f); m_disp.setBrightLevel(0.05f); }
    if (m_g->kind == ESOCCER) { m_disp.setLevel(0.008f); m_disp.setBrightLevel(0.08f); }
    std::string mtext(mp->data.begin(), mp->data.end());
    std::string otext = op ? std::string(op->data.begin(), op->data.end()) : std::string();
    if (!m_cpu.setRom(rom->data, mtext, otext, error)) return false;
    setClock(m_g->clock);     // one clock per subcycle, 6 per instruction
    reset();
    return true;
}

void HhTms1kCore::reset()
{
    uint64_t idle = m_s.idle;
    std::memset(&m_s, 0, sizeof(m_s));
    m_s.idle = idle;
    m_ds.shift = 0xff; m_ds.data = m_ds.cp = 0;
    m_cpu.reset();
    m_s.power = 1;        // as MAME's machine_reset: on, whatever the reset wrote
    m_s.prevIn = m_in;
    if (m_speechOn) { m_vsm.reset(); m_tms.device_reset(); m_spPos = now(); m_speech.clear(); }
}

void HhTms1kCore::speechTo(uint64_t t)
{
    while (m_spPos + 40 <= t) {
        int16_t smp;
        m_tms.process(&smp, 1);
        m_speech.push_back(smp);
        m_spPos += 40;
    }
}

void HhTms1kCore::setPower(bool on)
{
    // off holds the MCU in reset (MAME asserts its RESET line); on lets it run
    if (on == (m_s.power != 0)) return;
    m_s.power = on ? 1 : 0;
    if (!on) {
        m_cpu.reset();
        m_s.power = 0;
        m_disp.matrix(now(), 0, 0);
    }
}

int HhTms1kCore::runCpu(int n)
{
    if (!m_s.power) { m_s.idle += uint64_t(n); return n; }
    return m_cpu.run(n);
}

void HhTms1kCore::runFrame()
{
    if (m_g->kind == ELECBOWL && !m_opt[7]) bowlFrame();
    size_t before = m_audio.size();
    runFrameCommon();
    if (!m_speechOn) return;
    // mix the speech (8 kHz) into this frame's 44.1 kHz samples
    speechTo(now());
    size_t n = m_audio.size() > before ? m_audio.size() - before : 0;
    size_t sn = m_speech.size();
    if (n && sn) {
        for (size_t i = 0; i < n; i++) {
            int v = m_audio[before + i] + m_speech[std::min(sn - 1, i * sn / n)] / 2;
            m_audio[before + i] = int16_t(v < -32768 ? -32768 : v > 32767 ? 32767 : v);
        }
    }
    m_speech.clear();
}

void HhTms1kCore::inputsChanged()
{
    uint32_t pressed = m_in & ~m_s.prevIn;
    m_s.prevIn = m_in;
    switch (m_g->kind) {
    case ALPHIE: if (pressed & 1) setPower(true); break;       // the button turns it back on
    case ARCMANIA: if (pressed & 7) setPower(true); break;     // the orange buttons do
    case ELECBOWL:                                             // a new game is the power switch; ROLL lets the ball go
        if (pressed & 0x20) { setPower(false); m_s.o2 = 0; m_s.gearT = 0; setPower(true); }
        else if ((pressed & 0x10) && !m_s.gearT) m_s.gearT = 1;
        break;
    case BBEAR: if (pressed & 0x30) setPower(true); break;     // the mouth or body sensor
    case DATAMAN:                                              // the ON and OFF keys work the power, not the chip
        if (pressed >> 20 & 1) setPower(true);
        if (pressed >> 21 & 1) setPower(false);
        break;
    case CCHIME: if (pressed & 0x30) setPower(true); break;    // either doorbell button
    // the skill switches change the chip's clock resistor
    case EBBALL3: setClock(m_opt[1] ? 440000 : 340000); break;
    case F3IN1: setClock(m_opt[1] ? 400000 : 300000); break;
    case EINVADER: setClock(m_opt[0] ? 400000 : 320000); break;
    case ELECDET:                                              // ON and OFF work the power
        if (pressed >> 15 & 1) setPower(true);
        if (pressed >> 16 & 1) setPower(false);
        break;
    case ELECIQ: if (pressed >> 19 & 1) { m_cpu.reset(); } break;     // the RESET key
    case EBKNIGHT: { static const double hz[4] = { 350000, 425000, 425000, 465000 }; setClock(hz[m_opt[0] & 3]); break; }
    default: break;
    }
}

uint8_t HhTms1kCore::readK()
{
    switch (m_g->kind) {
    case ALPHIE: {
        // rotated matrix: K1 button, K2 question arm, K4 answer arm, K8 activity selector (R1-R5 select, d5 = Vss)
        uint32_t rows[4] = {
            in(0) ? 0x20u : 0u,
            1u << (m_opt[0] % 5),
            1u << (m_opt[1] % 5),
            1u << (m_opt[2] % 4),
        };
        uint8_t ret = 0;
        for (int i = 0; i < 4; i++) if (rows[i] & m_s.inpMux & 0x3f) ret |= uint8_t(1 << i);
        return ret;
    }
    case AMAZTRON: {
        // R0-R4: board columns (square n = bit n-1 of the inputs), R5: SELECT (bit 25), START (bit 26)
        uint8_t k = 0;
        for (int c = 0; c < 5; c++) {
            if (!(m_s.inpMux >> c & 1)) continue;
            for (int row = 0; row < 5; row++) if (in(row * 5 + c)) k |= uint8_t(1 << row);
        }
        if (m_s.inpMux & 0x20) k |= uint8_t(in(25) | in(26) << 1);
        if (k & 0x10) k |= 0xc;     // the 5th row is tied to K4 + K8
        return k & 0xf;
    }
    case ARRBALL:
        // R8: Shot, Stop, -, Speed (option 0: 1 = fast)
        return (m_s.inpMux & 1) ? uint8_t(in(0) | in(1) << 1 | (m_opt[0] ? 8 : 0)) : 0;
    case BANKSHOT: {
        // R2: Angle, Aim, Cue Up / Shoot (bits 0-2); R3: Select / Score, Ball Up, Ball Over (bits 3-5)
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(in(0) | in(1) << 1 | in(2) << 2);
        if (m_s.inpMux & 2) k |= uint8_t(in(3) | in(4) << 1 | in(5) << 2);
        return k;
    }
    case BCHEETAH: {
        // R0: mode (K2 = program; option 0: 1 = run); R1: left, forward, right, go; R2: K8 stop;
        // R3: K2 1, K8 2; R4: K2 3, K8 4. K4 is also tied to R5 + R6.
        // input bits: 4 left, 5 forward, 6 right, 7 go, 8 stop, 9-12 keys 1-4
        uint8_t k = 0, mux = uint8_t(m_s.inpMux);
        if (mux & 1) k |= m_opt[0] ? 0 : 2;
        if (mux & 2) k |= uint8_t(in(4) | in(5) << 1 | in(6) << 2 | in(7) << 3);
        if (mux & 4) k |= uint8_t(in(8) << 3);
        if (mux & 8) k |= uint8_t(in(9) << 1 | in(10) << 3);
        if (mux & 16) k |= uint8_t(in(11) << 1 | in(12) << 3);
        if (m_s.r & 0x60) k |= 4;
        return k;
    }
    case BBEAR: {
        // K: sensors (bit 4 mouth, 5 body (hug), 6 neck: 1 = touched) masked by the mux, and the
        // TMS5100 CTL (also tied to R1234)
        uint8_t sensors = uint8_t((in(6) ? 1 : 0) | (in(4) ? 0 : 4) | (in(5) ? 0 : 8));
        return uint8_t((m_s.inpMux & sensors) | m_tms.ctl_r() | (m_s.r & 0xf));
    }
    case BIGTRAK: {
        // R0-R5: keypad rows (input bit row * 4 + column), R8: the accessory input (bit 24); K8: the gearbox IR sensor
        gearTo(now());
        uint8_t k = 0;
        for (int row = 0; row < 6; row++) if (m_s.inpMux >> row & 1) k |= uint8_t(m_in >> (row * 4) & 0xf);
        if (m_s.inpMux & 0x40) k |= uint8_t(in(24) << 2);
        if (m_s.gear < 0 && (m_s.r >> 7 & 1)) k |= 8;
        return k;
    }
    case BLASTIT:
        // R3: right, left, fire (bits 0-2), K8 difficulty (option 0: 1 = PRO)
        return (m_s.inpMux & 1) ? uint8_t(in(0) | in(1) << 1 | in(2) << 2 | (m_opt[0] ? 0 : 8)) : 0;
    case BSHIP: case BSHIPB: {
        // R0-R9: number / letter rows (K1 P1 number, K2 P1 letter, K4 P2 number, K8 P2 letter), R10: K1 P1 fire,
        // K4 P2 fire, K8 the Load / Go switch; the Vss row is always read: CM / CLE of each player.
        // Input bits for the player at the console (option 1: 0 = P1, 1 = P2): 0-9 numbers 1-10, 10-19 letters
        // A-J, 20 fire, 21 clear last entry, 22 clear memory; option 2 = the Load / Go switch (1 = Go).
        int sh = m_opt[1] ? 2 : 0;
        uint8_t k = 0;
        for (int i = 0; i < 10; i++)
            if (m_s.inpMux >> i & 1) k |= uint8_t((in(i) | in(10 + i) << 1) << sh);
        if (m_s.inpMux >> 10 & 1) k |= uint8_t((in(20) << sh) | (m_opt[2] ? 8 : 0));
        k |= uint8_t((in(22) | in(21) << 1) << sh);
        return k;
    }
    case CCHIME: {
        // R0-R7 + K1-K4: the selected tune (switch 1 picks the R line, switch 2 the K line);
        // K4: the rear doorbell; K8: the tempo knob's timer still running
        uint8_t k = (m_s.r >> (m_opt[0] & 7) & 1) ? uint8_t(1 << (m_opt[1] > 2 ? 2 : m_opt[1])) : 0;
        if (in(5)) k |= 4;
        if (now() < m_tempoEnd) k |= 8;
        return k;
    }
    case CMSPORT: {
        // R0: game (option 0: 0 basketball, 1 soccer, 2 ice hockey); R9: left, right, up, down;
        // R10: shoot, score, -, difficulty (option 1: 1 = professional)
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(m_opt[0] == 0 ? 1 : m_opt[0] == 2 ? 4 : 0);
        if (m_s.inpMux & 2) k |= uint8_t(in(2) | in(3) << 1 | in(0) << 2 | in(1) << 3);
        if (m_s.inpMux & 4) k |= uint8_t(in(4) | in(5) << 1 | (m_opt[1] ? 8 : 0));
        return k;
    }
    case CNBASKB: {
        // R0: difficulty (option 0: 1 = professional), shoot; R1: right, up, down, left; R10 is tied to K1
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t((m_opt[0] ? 1 : 0) | in(4) << 1);
        if (m_s.inpMux & 2) k |= uint8_t(in(3) | in(0) << 1 | in(1) << 2 | in(2) << 3);
        if (m_s.inpMux & 4) k |= 1;
        return k;
    }
    case CNFBALL: {
        // R9: up, down, forward; R10: kick, score, status, difficulty (option 0: 1 = professional);
        // K8 is also the DS8874's clock (R0), which the game relies on
        uint8_t k = uint8_t((m_s.r & 1) << 3);
        if (m_s.inpMux & 1) k |= uint8_t(in(0) | in(1) << 1 | in(4) << 2);
        if (m_s.inpMux & 2) k |= uint8_t(in(5) | in(6) << 1 | in(7) << 2 | (m_opt[0] ? 0 : 8));
        return k;
    }
    case CNFBALL2: {
        // R8: -, factory test, play selector (option 0: 1 = pass), difficulty (option 1: 1 = professional);
        // R9: down, up, right, left; R10: kick / pass, score, status
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t((m_opt[0] ? 4 : 0) | (m_opt[1] ? 8 : 0));
        if (m_s.inpMux & 2) k |= uint8_t(in(1) | in(0) << 1 | in(3) << 2 | in(2) << 3);
        if (m_s.inpMux & 4) k |= uint8_t(in(4) | in(6) << 1 | in(7) << 2);
        return k;
    }
    case CNSECTOR: {
        // O0-O4 select. Bits: 0 faster, 1 slower, 2 left, 3 right, 4 fire, 5 aim, 6 range, 7 move ship,
        // 8 next ship, 9 recall, 10 sub finder, 11 evasive sub, 12 teach mode
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(in(8) | in(2) << 1 | in(6) << 3);
        if (m_s.inpMux & 2) k |= uint8_t(in(3) << 1 | in(5) << 3);
        if (m_s.inpMux & 4) k |= uint8_t(in(9) | in(11) << 1 | in(4) << 3);
        if (m_s.inpMux & 8) k |= uint8_t(in(1) << 1 | in(10) << 3);
        if (m_s.inpMux & 16) k |= uint8_t(in(7) | in(0) << 1 | in(12) << 3);
        return k;
    }
    case COMP4: {
        // O1-O3 select. Bits 0-9: the digits 0-9, 10 R (reset), 11 E (enter)
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(in(10) | in(1) << 1 | in(4) << 2 | in(7) << 3);
        if (m_s.inpMux & 2) k |= uint8_t(in(0) | in(2) << 1 | in(5) << 2 | in(8) << 3);
        if (m_s.inpMux & 4) k |= uint8_t(in(11) | in(3) << 1 | in(6) << 2 | in(9) << 3);
        return k;
    }
    case COMPARC: {
        // R5-R9 select. Bits: 0-11 the buttons 1-12, 12 start, 13 select, 14 play-2 / hit-7, 15 repeat-2, 16 space-2
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(in(11) | in(10) << 1 | in(9) << 2 | in(8) << 3);
        if (m_s.inpMux & 2) k |= uint8_t(in(16) | in(14) << 1 | in(13) << 2 | in(12) << 3);
        if (m_s.inpMux & 4) k |= uint8_t(in(15));
        if (m_s.inpMux & 8) k |= uint8_t(in(3) | in(2) << 1 | in(1) << 2 | in(0) << 3);
        if (m_s.inpMux & 16) k |= uint8_t(in(7) | in(6) << 1 | in(5) << 2 | in(4) << 3);
        return k;
    }
    case EBBALL: {
        // R1-R5: change up (6) + change sides (10) + players, fast ball (5), knuckler (9), curve (7), slider (8); K8 always: the bat (4)
        uint8_t k = uint8_t(in(4) << 3);
        if (m_s.inpMux & 1) k |= uint8_t(in(6) | in(10) << 1 | (m_opt[0] ? 0 : 4));
        if (m_s.inpMux & 2) k |= uint8_t(in(5));
        if (m_s.inpMux & 4) k |= uint8_t(in(9));
        if (m_s.inpMux & 8) k |= uint8_t(in(7));
        if (m_s.inpMux & 16) k |= uint8_t(in(8));
        return k;
    }
    case EBBALL2: {
        // R3-R6; the same bits, 11 steal
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t((m_opt[0] ? 0 : 2) | in(5) << 2 | in(4) << 3);
        if (m_s.inpMux & 2) k |= uint8_t(in(11) << 1 | in(6) << 2);
        if (m_s.inpMux & 4) k |= uint8_t(in(8) << 2);
        if (m_s.inpMux & 8) k |= uint8_t(in(9) | in(7) << 2);
        return k;
    }
    case EBBALL3: {
        // R0-R2; the same bits, 10 bunt, 11 steal, 12 steal defence
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(in(5) | in(6) << 1 | in(8) << 2 | in(7) << 3);
        if (m_s.inpMux & 2) k |= uint8_t(in(9) | in(11) << 1 | in(4) << 2 | in(12) << 3);
        if (m_s.inpMux & 4) k |= uint8_t((m_opt[0] ? 0 : 1) | in(10) << 1);
        return k;
    }
    case EBKNIGHT: {
        // R0: shoot (4), left flipper (2), right flipper (3); R1: skill 3 or 4
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(in(4) | in(2) << 1 | in(3) << 2);
        if (m_s.inpMux & 2) k |= m_opt[0] >= 2 ? 1 : 0;
        return k;
    }
    case EBASKB2: {
        // R6: skill, players, P2 shoot (7), P1 pass (4); R7: P2 pass (6), P1 shoot (5); R8: P2 down, left, up, right; R9: P1
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t((m_opt[0] ? 0 : 1) | (m_opt[1] ? 0 : 2) | in(7) << 2 | in(4) << 3);
        if (m_s.inpMux & 2) k |= uint8_t(in(6) << 2 | in(5) << 3);
        if (m_s.inpMux & 4) k |= uint8_t(in(13) | in(14) << 1 | in(12) << 2 | in(15) << 3);
        if (m_s.inpMux & 8) k |= uint8_t(in(1) | in(2) << 1 | in(0) << 2 | in(3) << 3);
        return k;
    }
    case DXFOOTB: {
        // R3: replay (7), score (6); R4: P2 kick (9), pass (8), P1 kick (5), pass (4); R5: P2 left, right, down, up; R6: P1
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(in(7) | in(6) << 1);
        if (m_s.inpMux & 2) k |= uint8_t(in(9) | in(8) << 1 | in(5) << 2 | in(4) << 3);
        if (m_s.inpMux & 4) k |= uint8_t(in(14) | in(15) << 1 | in(13) << 2 | in(12) << 3);
        if (m_s.inpMux & 8) k |= uint8_t(in(2) | in(3) << 1 | in(1) << 2 | in(0) << 3);
        return k;
    }
    case EFOOTB4: {
        // R0 / R1: the players' sticks (left, up, right, down); R2 / R3: run, pass, kick (4-6 and 8-10); R4: players, level, STATUS (7)
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(in(2) | in(0) << 1 | in(3) << 2 | in(1) << 3);
        if (m_s.inpMux & 2) k |= uint8_t(in(14) | in(12) << 1 | in(15) << 2 | in(13) << 3);
        if (m_s.inpMux & 4) k |= uint8_t(m_in >> 4 & 7);
        if (m_s.inpMux & 8) k |= uint8_t(m_in >> 8 & 7);
        if (m_s.inpMux & 16) k |= uint8_t((m_opt[0] ? 0 : 1) | (m_opt[1] ? 2 : 0) | in(7) << 2);
        return k;
    }
    case EINVADER: return uint8_t(in(4) | in(2) << 1 | in(3) << 2 | (m_opt[0] ? 8 : 0));
    case ESOCCER: {
        // R0: P1 up, right, left, down; R1: P2 (12-15) down, left, right, up as seen from the first player's end; R2: players, kicks (4 and 5)
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(in(0) | in(3) << 1 | in(2) << 2 | in(1) << 3);
        if (m_s.inpMux & 2) k |= uint8_t(in(13) | in(14) << 1 | in(15) << 2 | in(12) << 3);
        if (m_s.inpMux & 4) k |= uint8_t((m_opt[0] ? 2 : 1) | in(4) << 2 | in(5) << 3);
        return k;
    }
    case ESBATTLE: {
        // R0: P1 fire 1, fire 2, launch (4-6); R1: P2 (7-9) and the players switch
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(m_in >> 4 & 7);
        if (m_s.inpMux & 2) k |= uint8_t((m_in >> 7 & 7) | (m_opt[0] ? 0 : 8));
        return k;
    }
    case F2PBBALL: {
        // R4: pick off (8) and the players switch (one, two, practice); R9: score, steal, pitch, swing (7-4); R10: curve left, slow, curve right, fast (9-12)
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(in(8) | (m_opt[0] == 0 ? 4 : m_opt[0] == 1 ? 8 : 0));
        if (m_s.inpMux & 2) k |= uint8_t(in(7) | in(6) << 1 | in(5) << 2 | in(4) << 3);
        if (m_s.inpMux & 4) k |= uint8_t(m_in >> 9 & 0xf);
        return k;
    }
    case FINGBOWL: {
        // R4-R7: the pads 1-16 (bits 0-15), the first of each four on K8
        uint8_t k = 0;
        for (int m = 0; m < 4; m++) if (m_s.inpMux >> m & 1) for (int b = 0; b < 4; b++) k |= uint8_t(in(m * 4 + b) << (3 - b));
        return k;
    }
    case F3IN1: {
        // R0: P, K, D (6, 5, 4); R1: down, up; R2: left, right; R4: which game
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(in(6) | in(5) << 1 | in(4) << 2);
        if (m_s.inpMux & 2) k |= uint8_t(in(1) | in(0) << 1);
        if (m_s.inpMux & 4) k |= uint8_t(in(2) | in(3) << 1);
        if (m_s.inpMux & 8) k |= uint8_t(2 << (m_opt[0] % 3));
        return k;
    }
    case ELECBOWL: {
        const uint32_t keys = bowlKeys();
        uint8_t k = 0;
        for (int row = 0; row < 4; row++) if (m_s.inpMux >> row & 1) k |= uint8_t(keys >> (row * 4) & 0xf);
        return k;
    }
    case ELECDET: {
        // O0, O1, O4, O6 select; bits 0-9 the digits, 10 ENTER, 11 END TURN (always read), 12 SUSPECT, 13 PRIVATE QUESTION, 14 I ACCUSE
        uint8_t k = uint8_t(in(11) << 3);
        if (m_s.inpMux & 1) k |= uint8_t(in(4) | in(6) << 2 | in(13) << 3 | in(5) << 4);
        if (m_s.inpMux & 2) k |= uint8_t(in(0) << 2 | in(10) << 3);
        if (m_s.inpMux & 4) k |= uint8_t(in(7) | in(9) << 2 | in(14) << 3 | in(8) << 4);
        if (m_s.inpMux & 8) k |= uint8_t(in(1) | in(3) << 2 | in(12) << 3 | in(2) << 4);
        return k;
    }
    case ELECIQ: {
        // R1-R6, R9 select; bits 0-5 A-F, 6-10 the keys 1-5, 11-18 the ring: up-left, up, up-right, left, right, down-left, down, down-right
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(in(0) | in(6) << 1 | in(11) << 2 | in(12) << 3);
        if (m_s.inpMux & 2) k |= uint8_t(in(1) | in(7) << 1 | in(13) << 2 | in(17) << 3);
        if (m_s.inpMux & 4) k |= uint8_t(in(2) | in(8) << 1 | in(16) << 2 | in(14) << 3);
        if (m_s.inpMux & 8) k |= uint8_t(in(3) | in(9) << 1 | in(18) << 2 | in(15) << 3);
        if (m_s.inpMux & 16) k |= uint8_t(in(4) | in(10) << 1);
        if (m_s.inpMux & 32) k |= uint8_t(in(5));
        if (m_s.inpMux & 64) k |= uint8_t(m_opt[0] ? 1 : 0);
        return k;
    }
    case DITTO: return uint8_t(m_in >> 4 & 0xf);      // bits 4-7: yellow, blue, orange, red
    case COPYCAT: {
        // R4: the pads (bit 0 yellow, 1 down = green, 2 red, 3 orange); R5: skill (option 0: 0-3);
        // R6: game (option 1: 0-2); R7: best play (6), play (4), replay (5)
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(in(1) | in(2) << 1 | in(3) << 2 | in(0) << 3);
        if (m_s.inpMux & 2) k |= uint8_t(1 << (m_opt[0] & 3));
        if (m_s.inpMux & 4) k |= uint8_t(1 << (m_opt[1] % 3));
        if (m_s.inpMux & 8) k |= uint8_t(in(6) | in(4) << 1 | in(5) << 2);
        return k;
    }
    case CQBACK: {
        // rotated matrix, R0-R4 select: K1 forward (3), down, up, kick / pass (4), display (5);
        // K2 the play selector (option 0: 0 run, 1 kick, 2 pass), K4 skill (option 1: 0-1)
        uint8_t k = 0, mux = uint8_t(m_s.inpMux);
        if (mux & (in(3) | in(1) << 1 | in(0) << 2 | in(4) << 3 | in(5) << 4)) k |= 1;
        if (mux & (m_opt[0] == 2 ? 1 : 2)) k |= 2;
        if (mux & (m_opt[1] ? 2 : 1)) k |= 4;
        return k;
    }
    case DATAMAN: {
        // R0-R4: rows of four keys (input bit row * 4 + column): = memory-bank 0 go / + 3 2 1 / - 6 5 4 / x 9 8 7 /
        // divide force-out number-guesser wipe-out; always read: on (20), off (21), ? (22), electro-flash (23)
        uint8_t k = uint8_t(m_in >> 20 & 0xf);
        for (int row = 0; row < 5; row++) if (m_s.inpMux >> row & 1) k |= uint8_t(m_in >> (row * 4) & 0xf);
        return k;
    }
    case ARCMANIA: {
        // O3: Alien Raiders (6), yellow 2 (7), Rattler (8); O4: Run Amuk (3), yellow 1 (4), Sneak Attack (5);
        // O6: orange 1-3 (0-2)
        uint8_t k = 0;
        if (m_s.inpMux & 1) k |= uint8_t(in(6) | in(7) << 1 | in(8) << 2);
        if (m_s.inpMux & 2) k |= uint8_t(in(3) | in(4) << 1 | in(5) << 2);
        if (m_s.inpMux & 4) k |= uint8_t(in(0) | in(1) << 1 | in(2) << 2);
        return k;
    }
    }
    return 0;
}

void HhTms1kCore::writeO(uint16_t o)
{
    m_s.o = o;
    switch (m_g->kind) {
    case ALPHIE: speaker(o & 1); break;
    case CMSPORT: case CNBASKB: case CNFBALL: case CNFBALL2: case COMPARC: case CQBACK:
    case EBBALL: case EBBALL2: case EBBALL3: case EBKNIGHT: case EBASKB2: case DXFOOTB:
    case EINVADER: case ESBATTLE: case ESOCCER: case ELECIQ: ledOut(); break;
    case F3IN1: case FINGBOWL: ledOut(); break;
    case F2PBBALL: m_s.o = uint16_t((o >> 1 & 0x7f) | (o & 1) << 7); ledOut(); break;
    case EFOOTB4: speaker(o >> 7 & 1); ledOut(); break;
    case ELECBOWL: m_s.o = o & 0x7f; bowlOut(); break;
    case ELECDET: m_s.inpMux = uint16_t((o & 3) | (o >> 2 & 4) | (o >> 3 & 8)); break;      // the digits follow with the R outputs
    case DATAMAN:
        m_s.o = uint16_t((o & 1) | (o >> 1 & 0x3e) | (o << 5 & 0x40));      // segments A-G
        m_disp.matrix(now(), m_s.r & 0x1ff, m_s.o | (m_s.r >> 2 & 0x80));
        break;
    case DITTO: { int lv = o >> 5 & 3; speakerLevel(lv == 1 ? 1.0 : lv == 2 ? 0.0 : 0.5); break; }     // levels 0, 1, -1, 0
    case COPYCAT: speakerLevel((o & 3) == 1 ? 1.0 : (o & 3) == 2 ? 0.0 : 0.5); break;     // levels 0, 1, -1, 0
    case CNSECTOR: m_s.inpMux = uint16_t(o & 0x1f); break;      // the digits follow with the R outputs
    case COMP4: m_s.inpMux = uint16_t(o >> 1 & 7); break;
    case BBEAR: m_s.inpMux = uint16_t((m_s.inpMux & ~1) | (o & 1)); break;   // O0: input mux low
    case BCHEETAH: m_disp.matrix(now(), 1, o & 7); break;                       // the motors
    case BIGTRAK: gearTo(now()); m_s.o = o; bigtrakOut(); break;
    case AMAZTRON: m_disp.matrix(now(), m_s.r, o & 0x7f); break;
    case ARRBALL: m_disp.matrix(now(), m_s.r & 0x7f, o & 0x7f); break;
    case BANKSHOT: m_disp.matrix(now(), m_s.r & 0x7fc, o & 0xff); break;
    case BLASTIT: m_disp.matrix(now(), m_s.r >> 1, o & 0x7f); break;
    case BSHIP: m_disp.matrix(now(), 1, o >> 4 & 1); break;                    // O4: the light bulb
    case BSHIPB: m_disp.matrix(now(), 1, o >> 7 & 1); break;                   // O7: the light bulb
    case CCHIME: {
        // O2 rising: strike the chime (full volume); it then fades, slower with the tone knob up
        if (~m_prevO & o & 4) m_volT = now();
        m_prevO = o;
        double ms = double(now() - m_volT) / m_hz * 1000.0;
        double tone = m_opt[3] == 0 ? 10 : m_opt[3] == 2 ? 90 : 50;
        double div = 1.005 - tone * ((1.005 - 1.0005) / 100.0);
        // O6 + O7 (both low): speaker out
        speakerLevel(((~o >> 6 & 1) & (~o >> 7 & 1)) ? std::pow(div, -ms) : 0.0);
        break;
    }
    case ARCMANIA:
        speakerLevel(__builtin_popcount(unsigned(o & 7)) / 3.0);
        m_s.inpMux = uint16_t((o >> 3 & 3) | (o >> 4 & 4));
        if (!(o & 0x20)) setPower(false);
        break;
    }
}

// Electronic Bowling: four digits, and two addressable latches of lamps (rows 5 and 6) with the fifth digit, a 1, on the last of them
void HhTms1kCore::bowlOut()
{
    const uint32_t r = m_s.r;
    const int sel = m_s.o & 7;
    for (int y = 0; y < 4; y++) m_disp.writeRow(now(), y, (r >> (4 + y) & 1) ? m_s.o & 0x7f : 0);
    for (int i = 0; i < 2; i++) if (~r & (i ? 4u : 1u)) {
        const uint32_t bit = 1u << (sel + 8 * i);
        m_s.o2 = (r & 2) ? m_s.o2 | bit : m_s.o2 & ~bit;
    }
    m_disp.writeRow(now(), 5, m_s.o2 & 0xff);
    m_disp.writeRow(now(), 6, m_s.o2 >> 8 & 0xff);
    m_disp.writeRow(now(), 4, (m_s.o2 >> 15 & 1) ? 6 : 0);
}

// The real game is a lane with contacts that a small ball rolls over. Here a marker sweeps over eleven places
// (a gutter on each side), ROLL sends the ball down where it is, and the ball comes back by itself.
// gear = the sweep's frame counter, gearT = frames since the ball was let go
int HhTms1kCore::bowlSpot() const
{
    const int p = m_s.gear / (m_opt[1] ? 3 : 6) % 20;
    return p <= 10 ? p : 20 - p;
}

uint32_t HhTms1kCore::bowlKeys() const
{
    // the contacts: the pocket is 0x0002, then further and further out; 0x0800 = the right-hand side
    static const uint32_t lane[11] = { 0, 0x100, 0x008, 0x004, 0x001, 0x002, 0x801, 0x804, 0x808, 0x900, 0 };
    uint32_t k = m_opt[0] ? 0x8000 : 0;
    const uint64_t t = m_s.gearT;
    if (t >= 30 && t < 38) k |= lane[bowlSpot()];
    const uint64_t back = lane[bowlSpot()] ? 330 : 60;   // when the ball is back
    if (t >= back && t < back + 8) k |= 0x10;
    return k;
}

void HhTms1kCore::bowlFrame()
{
    if (!m_s.gearT) m_s.gear = (m_s.gear + 1) % (20 * 6);
    else if (++m_s.gearT > uint64_t(bowlSpot() % 10 ? 400 : 130)) m_s.gearT = 0;
    const uint32_t spot = 1u << bowlSpot();
    m_disp.writeRow(now(), 7, spot & 0xff);
    m_disp.writeRow(now(), 8, spot >> 8);
}

// the Conic sports games: digits and field lamps from the R and O outputs
void HhTms1kCore::ledOut()
{
    uint32_t r = m_s.r;
    switch (m_g->kind) {
    case CMSPORT: m_disp.matrix(now(), r & ~0x80u, m_s.o); break;
    case CNBASKB: m_disp.matrix(now(), r & 0x1fc, m_s.o); break;
    case EBBALL: m_disp.matrix(now(), r & 0x1ff, ~m_s.o & 0x7f); break;
    case EBBALL2: m_disp.matrix(now(), (r ^ 0x7f) & 0x3ff, ~m_s.o & 0xff); break;
    case EBBALL3: case EBKNIGHT: case EBASKB2: m_disp.matrix(now(), r & 0x3ff, m_s.o & 0x7f); break;
    case F2PBBALL: m_disp.matrix(now(), r & 0x1ff, m_s.o & 0xff); break;
    case F3IN1: m_disp.matrix(now(), r & 0x3df, m_s.o & 0xff); break;
    case FINGBOWL: m_disp.matrix(now(), r & 7, m_s.o & 0x7f); break;
    case EFOOTB4: m_disp.matrix(now(), r & 0xffff, m_s.o & 0x7f); break;
    case ESOCCER: m_disp.matrix(now(), r & 0x3ff, m_s.o & 0x7f); break;
    case EINVADER: case ESBATTLE: m_disp.matrix(now(), r & 0x3ff, m_s.o & 0xff); break;
    case ELECIQ: m_disp.matrix(now(), r & 0x1fe, m_s.o & 0x7f); break;
    case DXFOOTB: {
        // two groups of seven rows on the same lines: R8 the first, R7 the second
        uint32_t sel = (r & 0x100 ? r & 0x7f : 0) | (r & 0x80 ? (r & 0x7f) << 7 : 0);
        m_disp.matrix(now(), sel, m_s.o & 0xff);
        break;
    }
    case COMPARC: m_disp.matrix(now(), 1, (m_s.o << 1 & 0x1fe) | (r << 9 & 0x1e00)); break;
    case CQBACK: {
        // R9 picks segments B / C or the two extra lamps beside the digit
        uint32_t seg = m_s.o;
        if (r & 0x200) seg = (seg << 7 & 0x300) | (seg & 0xf9);
        m_disp.matrix(now(), r & 0x1ff, seg);
        break;
    }
    case CNFBALL: m_disp.matrix(now(), ~m_ds.shift & 0x1ff, m_s.o | (r << 6 & 0x700)); break;
    case CNFBALL2: {
        // R1 picks segments B / C or the two extra lamps under the digit
        uint32_t seg = m_s.o;
        if (~r & 2) seg = (seg << 7 & 0x300) | (seg & 0xf9);
        m_disp.matrix(now(), r >> 2 & 0x1ff, seg);
        break;
    }
    default: break;
    }
}

void HhTms1kCore::writeR(uint32_t r)
{
    switch (m_g->kind) {
    case CMSPORT:
        speaker(r >> 7 & 1);
        m_s.inpMux = uint16_t((r & 1) | (r >> 8 & 6));
        m_s.r = r; ledOut();
        break;
    case EBBALL: speaker(r >> 9 & 1); m_s.inpMux = uint16_t(r >> 1 & 0x1f); m_s.r = r; ledOut(); break;
    case EBBALL2: speaker(r >> 10 & 1); m_s.inpMux = uint16_t(r >> 3 & 0xf); m_s.r = r; ledOut(); break;
    case EBBALL3: speaker(r >> 10 & 1); m_s.inpMux = uint16_t(r & 7); m_s.r = r; ledOut(); break;
    case EBKNIGHT: speaker(r >> 10 & 1); m_s.inpMux = uint16_t(r & 3); m_s.r = r; ledOut(); break;
    case EBASKB2: speaker(r >> 10 & 1); m_s.inpMux = uint16_t(r >> 6 & 0xf); m_s.r = r; ledOut(); break;
    case F2PBBALL: speaker(r >> 10 & r >> 9 & 1); m_s.inpMux = uint16_t((r >> 4 & 1) | (r >> 8 & 6)); m_s.r = r; ledOut(); break;
    case FINGBOWL: speaker(r >> 8 & 1); m_s.inpMux = uint16_t(r >> 4 & 0xf); m_s.r = r; ledOut(); break;
    case F3IN1: speaker(r >> 10 & 1); m_s.inpMux = uint16_t((r & 7) | (r >> 1 & 8)); m_s.r = r; ledOut(); break;
    case EFOOTB4: m_s.inpMux = uint16_t(r & 0x1f); m_s.r = r; ledOut(); break;
    case ESOCCER: speaker(r >> 10 & 1); m_s.inpMux = uint16_t(r & 7); m_s.r = r; ledOut(); break;
    case ESBATTLE: speaker(r >> 10 & 1); m_s.inpMux = uint16_t(r & 3); m_s.r = r; ledOut(); break;
    case EINVADER: speaker(r >> 10 & 1); m_s.r = r; ledOut(); break;
    case ELECIQ: speaker(r & 1); m_s.inpMux = uint16_t((r >> 1 & 0x3f) | (r >> 3 & 0x40)); m_s.r = r; ledOut(); break;
    case ELECBOWL: speaker(r >> 9 & 1); m_s.inpMux = uint16_t((r >> 5 & 7) | (r >> 7 & 8)); m_s.r = r; bowlOut(); break;
    case ELECDET: {
        // R7 and R8 (tied together): the speaker, while O7 is on
        const uint32_t o = m_s.o;
        speakerLevel((o & 0x80) ? __builtin_popcount(r >> 7 & 3) / 2.0 : 0.0);
        m_s.r = r;
        m_disp.matrix(now(), r & 0x7f, (o >> 5 & 1) << 6 | (o >> 2 & 1) << 5 | (o >> 1 & 1) << 4 | (o >> 4 & 1) << 3 | (o & 1) << 2 | (o >> 6 & 1) << 1 | (o >> 3 & 1));
        break;
    }
    case DXFOOTB: {
        int lv = int(r >> 9 & 3);                     // levels 0, 1, -1, 0
        speakerLevel(lv == 1 ? 1.0 : lv == 2 ? 0.0 : 0.5);
        m_s.inpMux = uint16_t(r >> 3 & 0xf);
        m_s.r = r; ledOut();
        break;
    }
    case CNBASKB:
        speaker(r >> 9 & 1);
        m_s.inpMux = uint16_t((r & 3) | (r >> 8 & 4));
        m_s.r = r; ledOut();
        break;
    case CNFBALL: {
        int lv = int(r >> 6 & 3);                     // levels 0, 1, -1, 0
        speakerLevel(lv == 1 ? 1.0 : lv == 2 ? 0.0 : 0.5);
        m_s.inpMux = uint16_t(r >> 9 & 3);
        // DS8874: shifts at any edge of R0, starts over when R1 falls
        uint8_t cp = r & 1, data = r >> 1 & 1;
        if (cp != m_ds.cp && m_ds.shift != 0xff) m_ds.shift = uint16_t((m_ds.shift << 1 & 0x1ff) | 1);
        m_ds.cp = cp;
        if (!data && m_ds.data) m_ds.shift = 0x1fe;
        m_ds.data = data;
        m_s.r = r; ledOut();
        break;
    }
    case COMPARC:
        speaker(r >> 10 & 1);
        m_s.inpMux = uint16_t(r >> 5 & 0x1f);
        m_s.r = r; ledOut();
        break;
    case DATAMAN:
        m_s.inpMux = uint16_t(r & 0x1f);
        m_s.r = r;
        m_disp.matrix(now(), r & 0x1ff, m_s.o | (r >> 2 & 0x80));
        break;
    case DITTO: m_s.r = r; m_disp.matrix(now(), 1, r & 0xf); break;
    case COPYCAT:
        m_s.inpMux = uint16_t(r >> 4 & 0xf);
        m_s.r = r;
        m_disp.matrix(now(), 1, r & 0xf);
        break;
    case CQBACK:
        speaker(r >> 10 & 1);
        m_s.inpMux = uint16_t(r & 0x1f);
        m_s.r = r; ledOut();
        break;
    case CNFBALL2:
        speaker(r & 1);
        m_s.inpMux = uint16_t(r >> 8 & 7);
        m_s.r = r; ledOut();
        break;
    case CNSECTOR: m_s.r = r; m_disp.matrix(now(), r, m_s.o); break;
    case COMP4: m_s.r = r; m_disp.matrix(now(), m_s.o & 1, r); break;
    case ALPHIE:
        m_s.inpMux = uint16_t((r >> 1 & 0x1f) | 0x20);
        m_disp.matrix(now(), 1, r >> 6);
        if (~r & m_s.r & 1) setPower(false);   // R0 falling edge: power off
        m_s.r = r;
        break;
    case AMAZTRON:
        m_s.inpMux = uint16_t(r & 0x3f);
        speaker(r >> 10 & 1);
        m_s.r = r >> 6 & 0xf;
        m_disp.matrix(now(), m_s.r, m_s.o & 0x7f);
        break;
    case ARRBALL: {
        m_s.inpMux = uint16_t(r >> 8 & 1);
        int lv = int(r >> 9 & 3);                     // levels 0, 1, -1, 0
        speakerLevel(lv == 1 ? 1.0 : lv == 2 ? 0.0 : 0.5);
        m_s.r = r;
        m_disp.matrix(now(), r & 0x7f, m_s.o & 0x7f);
        break;
    }
    case BANKSHOT:
        speaker(r & 1);
        m_s.inpMux = uint16_t(r >> 2 & 3);
        m_s.r = r;
        m_disp.matrix(now(), r & 0x7fc, m_s.o & 0xff);
        break;
    case BCHEETAH:
        m_s.inpMux = uint16_t(r & 0x1f);    // R0-R4: input mux
        m_s.r = r;
        break;
    case BBEAR: {
        // R1234: TMS5100 CTL8421, R0: its PDC pin, R6-R8: input mux high, R9: power off (falling edge)
        uint32_t sw = ((r >> 0 & 1) << 4) | ((r >> 1 & 1) << 3) | ((r >> 2 & 1) << 2) | ((r >> 3 & 1) << 1) | (r >> 4 & 1);
        uint32_t rr = sw | (r & ~0x1fu);
        m_tms.ctl_w(uint8_t(rr & 0xf));
        m_tms.pdc_w(r & 1);
        m_s.inpMux = uint16_t((m_s.inpMux & 1) | (r >> 5 & 0xe));
        bool off = (~r & m_s.o2 & 0x200) != 0;
        m_s.o2 = r;
        m_s.r = rr;
        if (off) setPower(false);
        break;
    }
    case BLASTIT:
        m_s.inpMux = uint16_t(r >> 3 & 1);
        speaker(r & 1);
        m_s.r = r;
        m_disp.matrix(now(), r >> 1, m_s.o & 0x7f);
        break;
    case BSHIP: case BSHIPB:
        m_s.inpMux = uint16_t(r & 0x7ff);    // R0-R10: input mux
        m_s.r = r;
        break;
    case CCHIME: {
        // R9 falling: start the tempo knob's timer (50-100 ms)
        if (m_s.r & ~r & 0x200) {
            double tempo = m_opt[2] == 0 ? 10 : m_opt[2] == 2 ? 90 : 50;
            m_tempoEnd = now() + uint64_t((50.0 + tempo * 0.5) / 1000.0 * m_hz);
        }
        bool off = !(r & 0x400) && !in(4) && !in(5);   // R10 low: power off, unless a doorbell is held
        m_s.r = r;
        if (off) setPower(false);
        break;
    }
    case ARCMANIA:
        m_disp.matrix(now(), 1, r >> 1);
        m_s.r = r;
        break;
    case BIGTRAK:
        m_s.inpMux = uint16_t((r & 0x3f) | (r >> 2 & 0x40));   // R0-R5, R8
        m_s.r = r;
        bigtrakOut();
        break;
    default: break;
    }
}

void HhTms1kCore::bigtrakOut()
{
    // O0, O7, R10 tied together: a 4-level speaker; R7 IR LED, R9 lamp, O1-O4 the motors
    unsigned spk = (m_s.o & 1) | (m_s.o >> 6 & 2) | (m_s.r >> 8 & 4);
    speakerLevel(__builtin_popcount(spk) / 3.0);
    m_disp.matrix(now(), 1, (m_s.r >> 7 & 1) | (m_s.r >> 8 & 2) | ((m_s.o >> 1 & 0xf) << 2));
}

void HhTms1kCore::gearTo(uint64_t t)
{
    // the last gear has 12 holes between an IR LED and receiver: once a millisecond while a motor
    // runs the wheel moves on a step (period 34 steps, half of it blocking the light)
    const uint64_t ms = uint64_t(m_g->clock / 1000);
    if (t < m_s.gearT) m_s.gearT = t;
    while (m_s.gearT + ms <= t) {
        m_s.gearT += ms;
        if (m_s.gear >= 17) m_s.gear = -17;
        if (m_s.o & 0x1e) m_s.gear++;
    }
}

bool HhTms1kCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x4b31534d;   // 'MS1K'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4); put(&m_cpu.s, sizeof(m_cpu.s)); put(&m_s, sizeof(m_s)); put(&m_disp, sizeof(m_disp)); put(&m_spk, sizeof(m_spk));
    return true;
}

bool HhTms1kCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_cpu.s) + sizeof(m_s) + sizeof(m_disp) + sizeof(m_spk)) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x4b31534d) return false;
    const uint8_t* p = in.data() + 4;
    std::memcpy(&m_cpu.s, p, sizeof(m_cpu.s)); p += sizeof(m_cpu.s);
    std::memcpy(&m_s, p, sizeof(m_s)); p += sizeof(m_s);
    std::memcpy(&m_disp, p, sizeof(m_disp)); p += sizeof(m_disp);
    std::memcpy(&m_spk, p, sizeof(m_spk));
    m_spkPos = double(now()); m_audio.clear();
    return true;
}
