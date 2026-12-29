// PocketPlug - Hitachi HMCS40 handhelds (port of MAME's handheld/hh_hmcs40.cpp, hap)
// SPDX-License-Identifier: GPL-2.0-or-later

#include "hh_hmcs40.h"
#include <cmath>
#include <cstring>

namespace {

// input bits (hh_base.h)
enum { UP = 0, DOWN, LEFT, RIGHT, B1, B2, B3, B4, B5, B6, B7, B8, UP2, DOWN2, LEFT2, RIGHT2 };
// an input matrix bit: an input bit, or (OPT + n) = option n set
constexpr int OPT = 100;
struct InBit { uint16_t mask; int src; };
struct InRow { InBit bits[4]; };

enum { P2_LEFT = 14, P2_RIGHT = 15, P2_FIRE = 16 };   // second player's stick (bits 12-15) and button
enum Kind { ALNATTCK, BAMBBALL, BBTIME, BDORAMON, BFRISKYT, BMBOXING, BPENGO, BULTRMAN, BZAXXON, CDKONG, CGALAXN, CMSPACMN, CPACMAN, EGALAXN2, EINVADER2, EPACMAN2, ETURTLES, ESTARGTE };

}

struct Hmcs40Game {
    const char* id;
    Kind kind;
    HMCS40::Family family;
    bool cmos;
    double clock;          // oscillator Hz
    const char* rom;
    const char* svg;
    int rows, cols;        // PWM matrix
    int inputRows;
    InRow in[8];
};

namespace {

const Hmcs40Game kGames[] = {
    // Coleco Alien Attack (1981): HD38800A25, D7-D13 select the input rows read on D5
    { "alnattck", ALNATTCK, HMCS40::HMCS44, false, 400000, "hd38800a25", "alnattck.svg", 10, 20, 7, {
        { { { 0x20, OPT + 0 } } },          // difficulty switch (option 0: 0 = 1, 1 = 2)
        { { { 0x20, LEFT } } },
        { { { 0x20, RIGHT } } },
        { { { 0x20, UP } } },
        { { { 0x20, DOWN } } },
        { { { 0x20, B1 } } },               // Move
        { { { 0x20, B2 } } },               // Fire
    } },
    // Bambino Basketball (1979): HD38750A08, D7-D10 select the input rows read on R0x
    // (row 3 is the skill / teams switches, built from options 0 and 1 in readR)
    { "bambball", BAMBBALL, HMCS40::HMCS43, false, 400000, "hd38750a08", "bambball.svg", 9, 16, 3, {
        { { { 0x01, B1 }, { 0x02, B2 }, { 0x04, B3 }, { 0x08, UP } } },   // dribble low / medium / high, shoot
        { { { 0x01, RIGHT }, { 0x02, LEFT } } },
        { { { 0x04, B4 }, { 0x08, B5 } } },                               // start, display
    } },
    // Bandai Burger Time (1983): HD38820A65, D10-D14 select the inputs on INT0; B1 (pepper) is INT1
    { "bbtime", BBTIME, HMCS40::HMCS45, false, 400000, "hd38820a65", "bbtime.svg", 6, 28, 5, {
        { { { 0x01, RIGHT } } }, { { { 0x01, LEFT } } }, { { { 0x01, DOWN } } }, { { { 0x01, UP } } },
        { { { 0x01, B2 } } },
    } },
    // Bandai Dokodemo Dorayaki Doraemon (1983): HD38800B43; LEFT is INT0, B1 INT1, up / right / down on D4-D6
    { "bdoramon", BDORAMON, HMCS40::HMCS44, false, 400000, "hd38800b43", "bdoramon.svg", 8, 20, 0, {} },
    // Bandai Frisky Tom (1981): HD38800A77, D11-D15 select the inputs on INT1; START (B2) is INT0
    { "bfriskyt", BFRISKYT, HMCS40::HMCS44, false, 400000, "hd38800a77", "bfriskyt.svg", 8, 22, 5, {
        { { { 0x01, B1 } } }, { { { 0x01, DOWN } } }, { { { 0x01, RIGHT } } }, { { { 0x01, UP } } }, { { { 0x01, LEFT } } },
    } },
    // Bambino Knock-Em Out Boxing (1979): HD38750A07, D9-D12 select the input rows read on R0x.
    // Input bits: 0-2 P1 punch high / medium / low, 3-5 P1 normal / back / ducking, 6-11 the same
    // for P2, 12 START (read on D2 with the players (option 0) and skill (option 1) switches)
    { "bmboxing", BMBOXING, HMCS40::HMCS43, false, 400000, "hd38750a07", "bmboxing.svg", 9, 12, 4, {
        { { { 0x01, 0 }, { 0x02, 1 }, { 0x04, 2 } } },
        { { { 0x01, 3 }, { 0x02, 4 }, { 0x04, 5 } } },
        { { { 0x01, 6 }, { 0x02, 7 }, { 0x04, 8 } } },
        { { { 0x01, 9 }, { 0x02, 10 }, { 0x04, 11 } } },
    } },
    // Bandai Pengo (1983): HD38820A63, D12-D15 select the directions on INT0; B1 (push block) is INT1
    { "bpengo", BPENGO, HMCS40::HMCS45, false, 400000, "hd38820a63", "bpengo.svg", 8, 28, 4, {
        { { { 0x01, UP } } }, { { { 0x01, DOWN } } }, { { { 0x01, LEFT } } }, { { { 0x01, RIGHT } } },
    } },
    // Bandai Ultraman Monster Battle (1983): HD38800B52; B1 (the button) is INT0, left / right on D5 / D6
    { "bultrman", BULTRMAN, HMCS40::HMCS44, false, 350000, "hd38800b52", "bultrman.svg", 8, 19, 0, {} },
    // Bandai Zaxxon (1982): HD38800B19; D7-D10 select right / up / left / down on INT1, B1 (fire) is INT0,
    // D3 reads SELECT (B2)
    { "bzaxxon", BZAXXON, HMCS40::HMCS44, false, 450000, "hd38800b19", "bzaxxon.svg", 11, 19, 4, {
        { { { 0x01, RIGHT } } }, { { { 0x01, UP } } }, { { { 0x01, LEFT } } }, { { { 0x01, DOWN } } },
    } },
    // Coleco Donkey Kong (1982): HD38820A45; JUMP (B1) is INT0, up / right / down / left read on D0 / D1 / D2 / D15
    // Coleco Galaxian (1981): HD38800A70; FIRE is INT0, left / right are R0x through R10, the players
    // switch (option 0: 0 = one player) R0x through R11 and a corner segment of the display
    { "cgalaxn", CGALAXN, HMCS40::HMCS44, false, 400000, "hd38800a70", "cgalaxn.svg", 12, 15, 0, {} },
    // Coleco Ms. Pac-Man (1983): HD38820A61, D13-D15 select the inputs read on R0x: the skill switch
    // (option 0), the second player's stick, the first player's
    { "cmspacmn", CMSPACMN, HMCS40::HMCS45, false, 400000, "hd38820a61", "cmspacmn.svg", 11, 26, 3, {
        { { { 0x01, OPT + 0 } } },
        { { { 0x01, UP2 }, { 0x02, RIGHT2 }, { 0x04, DOWN2 }, { 0x08, LEFT2 } } },
        { { { 0x01, UP }, { 0x02, RIGHT }, { 0x04, DOWN }, { 0x08, LEFT } } },
    } },
    // Coleco Pac-Man (1981): HD38820A29, D13-D15 select the inputs read on R0x: the skill switch
    // (option 0), the first player's stick, the second's
    { "cpacman", CPACMAN, HMCS40::HMCS45, false, 400000, "hd38820a29", "cpacman.svg", 11, 26, 3, {
        { { { 0x01, OPT + 0 } } },
        { { { 0x01, UP }, { 0x02, RIGHT }, { 0x04, DOWN }, { 0x08, LEFT } } },
        { { { 0x01, UP2 }, { 0x02, RIGHT2 }, { 0x04, DOWN2 }, { 0x08, LEFT2 } } },
    } },
    // Entex Galaxian 2 (1981): HD38820A13, D1-D4 select the inputs read on R0x (options: 0 players, 1 difficulty)
    { "egalaxn2", EGALAXN2, HMCS40::HMCS45, false, 400000, "hd38820a13", "egalaxn2.svg", 15, 24, 3, {
        { { { 0x02, RIGHT }, { 0x08, LEFT } } },
        { { { 0x01, DOWN2 }, { 0x02, LEFT2 }, { 0x04, UP2 }, { 0x08, RIGHT2 } } },
        { { { 0x01, B1 }, { 0x02, P2_FIRE } } },
    } },
    // Entex Pac Man 2 (1981): HD38820A23, Galaxian 2's board. B1 = P1 skill control, B2 = demo light test (options: 0 players / demo, 1 difficulty)
    { "epacman2", EPACMAN2, HMCS40::HMCS45, false, 400000, "hd38820a23", "epacman2.svg", 15, 24, 3, {
        { { { 0x01, UP }, { 0x02, RIGHT }, { 0x04, DOWN }, { 0x08, LEFT } } },
        { { { 0x01, DOWN2 }, { 0x02, LEFT2 }, { 0x04, UP2 }, { 0x08, RIGHT2 } } },
        { { { 0x01, B1 }, { 0x02, B2 } } },
    } },
    // Entex Super Space Invader 2 (1982): HD38800A31, D3, D5, D6 select the inputs read on D13-D15 (option 0: players)
    { "einvader2", EINVADER2, HMCS40::HMCS44, false, 450000, "inv2_hd38800a31", "einvader2.svg", 12, 14, 3, {
        { { { 0x01, RIGHT }, { 0x02, LEFT2 } } },
        { { { 0x01, LEFT }, { 0x02, RIGHT2 } } },
        { { { 0x01, B1 }, { 0x02, P2_FIRE } } },
    } },
    // Entex Turtles (1982): HD38820A43 and a COP411L for the sound; D1-D6 select the inputs on INT0 / INT1.
    // Options: 0 players (0 one, 1 two, 2 demo), 1 difficulty, 3 the speed knob (0 slow, 1 middle, 2 fast)
    { "eturtles", ETURTLES, HMCS40::HMCS45, false, 400000, "hd38820a43", "eturtles.svg", 15, 28, 5, {
        { { { 0x01, UP }, { 0x02, DOWN2 } } },
        { { { 0x01, DOWN }, { 0x02, UP2 } } },
        { { { 0x01, LEFT }, { 0x02, RIGHT2 } } },
        { { { 0x01, RIGHT }, { 0x02, LEFT2 } } },
        { { { 0x02, B1 } } },
    } },
    // Entex Stargate (1982): HD38820A42 and a COP411L, on Turtles' board. B1 turn round, B2 smart bomb, B3 thrust, B4 fire, B5 inviso
    { "estargte", ESTARGTE, HMCS40::HMCS45, false, 400000, "hd38820a42", "estargte.svg", 14, 28, 5, {
        { { { 0x01, B5 }, { 0x02, B2 } } },
        { { { 0x01, B4 }, { 0x02, B1 } } },
        { { { 0x01, UP }, { 0x02, DOWN } } },
        { { { 0x01, B3 } } },
        { { { 0x01, OPT + 0 }, { 0x02, OPT + 1 } } },
    } },
    { "cdkong", CDKONG, HMCS40::HMCS45, false, 400000, "hd38820a45", "cdkong.svg", 11, 28, 0, {} },
};

const Hmcs40Game* find(const std::string& id)
{
    for (auto& g : kGames) if (id == g.id) return &g;
    return nullptr;
}

}

bool HhHmcs40Core::known(const std::string& game) { return find(game) != nullptr; }

HhHmcs40Core::HhHmcs40Core(const std::string& game) : m_g(find(game)), m_copRom(0x200, 0), m_cop(this, m_copRom.data(), Cop420::Small())
{
    std::memset(&m_s, 0, sizeof(m_s));
}

bool HhHmcs40Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    if (!m_g) { error = "Unknown game"; return false; }
    const RomFile* rom = nullptr;
    for (auto& r : roms) if (r.name == m_g->rom) rom = &r;
    if (!rom) { error = std::string("Missing ") + m_g->rom; return false; }
    if (hasCop()) {
        const char* name = m_g->kind == ETURTLES ? "cop411l-ked_n" : "cop411l-kec_n";
        const RomFile* sub = nullptr;
        for (auto& r : roms) if (r.name == name && r.data.size() == m_copRom.size()) sub = &r;
        if (!sub) { error = std::string("Missing ") + name; return false; }
        std::memcpy(m_copRom.data(), sub->data.data(), m_copRom.size());
    }
    if (!loadScreen(roms, m_g->svg, m_g->rows, m_g->cols, error)) return false;
    // MAME region: the first 0x1000 bytes at 0, then 0x100 bytes of pattern ROM at 0x1e80
    // (HMCS42/43: 0x800 bytes at 0, then 0x80 at 0xf00, in a 0x1000 region)
    bool small = m_g->family <= HMCS40::HMCS43;
    size_t main = small ? 0x800 : 0x1000, pat = small ? 0xf00 : 0x1e80, patLen = small ? 0x80 : 0x100;
    std::vector<uint8_t> region(small ? 0x1000 : 0x2000, 0);
    size_t n = rom->data.size();
    std::memcpy(region.data(), rom->data.data(), std::min(n, main));
    if (n > main) std::memcpy(region.data() + pat, rom->data.data() + main, std::min(n - main, patLen));
    m_cpu.configure(m_g->family, m_g->cmos, this);
    m_cpu.setRom(region);
    setClock(m_g->clock / 4.0);   // 4 oscillator clocks per machine cycle
    reset();
    return true;
}

void HhHmcs40Core::reset()
{
    std::memset(&m_s, 0, sizeof(m_s));
    m_cpu.reset();
    if (hasCop()) { m_copIrq = 0; m_copVol = m_g->kind == ESTARGTE ? 8 / 15.0 : 1.0; m_copDue = 0; m_cop.reset(); }
    inputsChanged();
}

bool HhHmcs40Core::hasCop() const { return m_g && (m_g->kind == ETURTLES || m_g->kind == ESTARGTE); }

int HhHmcs40Core::runCpu(int n)
{
    if (!hasCop()) return m_cpu.run(n);
    // the two chips talk with single lines: an instruction of the first, then as many of the second as fit in its time
    const double ratio = (m_g->kind == ETURTLES ? 215000.0 : 195000.0) / 4.0 / m_hz;
    int done = 0;
    while (done < n) {
        const int c = m_cpu.run(1);
        done += c;
        for (m_copDue += c * ratio; m_copDue >= 1.0; m_copDue -= 1.0) m_cop.step();
    }
    return done;
}

uint8_t HhHmcs40Core::copReadL()
{
    return uint8_t(m_s.r[0] | (m_g->kind == ESTARGTE ? (m_s.d & 1) << 7 : 0));      // Stargate's acknowledge is on L7, Turtles' on G0
}

void HhHmcs40Core::copWriteG(uint8_t g)
{
    if (m_g->kind != ESTARGTE) return;
    m_copVol = ((g & 7) | 8) / 15.0;
    speakerLevel(m_copSk * m_copVol);
}

uint16_t HhHmcs40Core::readInputs(int columns) const
{
    uint16_t ret = 0;
    for (int i = 0; i < columns && i < m_g->inputRows; i++) {
        if (!(m_s.inpMux >> i & 1)) continue;
        for (auto& b : m_g->in[i].bits) {
            if (!b.mask) continue;
            bool on = b.src >= OPT ? m_opt[b.src - OPT] != 0 : in(b.src);
            if (on) ret |= b.mask;
        }
    }
    return ret;
}

void HhHmcs40Core::setInterrupt(int line, bool state)
{
    if (m_s.intLine[line] == (state ? 1 : 0)) return;
    m_s.intLine[line] = state ? 1 : 0;
    m_cpu.setInput(line, state ? 1 : 0);
}

void HhHmcs40Core::inputsChanged()
{
    switch (m_g->kind) {
    case ETURTLES: case ESTARGTE: {
        static const double knob[3] = { 325000, 400000, 475000 };
        setClock(knob[m_opt[3] >= 0 && m_opt[3] < 3 ? m_opt[3] : 1] / 4.0);
        uint16_t v = readInputs(5);
        if (m_g->kind == ETURTLES) {
            if ((m_s.inpMux & 0x10) && !m_opt[1]) v |= 1;
            if (m_s.inpMux & 0x20) v |= uint16_t(m_opt[0] == 1 ? 1 : m_opt[0] == 2 ? 2 : 0);
        }
        setInterrupt(0, (v & 1) || m_copIrq);
        setInterrupt(1, v & 2);
        break;
    }
    case BBTIME: setInterrupt(0, readInputs(5) != 0); setInterrupt(1, in(B1)); break;
    case BPENGO: setInterrupt(0, readInputs(4) != 0); setInterrupt(1, in(B1)); break;
    case BDORAMON: setInterrupt(0, in(LEFT)); setInterrupt(1, in(B1)); break;
    case BULTRMAN: setInterrupt(0, in(B1)); break;
    case CDKONG: setInterrupt(0, in(B1)); break;
    case CGALAXN: setInterrupt(0, in(B1)); setInterrupt(1, in(P2_FIRE)); break;
    case BZAXXON: setInterrupt(0, in(B1)); setInterrupt(1, readInputs(4) != 0); break;
    case BFRISKYT: setInterrupt(0, in(B2)); setInterrupt(1, readInputs(5) != 0); break;
    default: break;
    }
}

void HhHmcs40Core::updateDisplay()
{
    if (m_g->kind == ETURTLES) m_disp.matrix(now(), m_s.grid, m_s.plate | (m_s.d >> 10 & 1) << 7);     // D10 shares R13's plate
    else m_disp.matrix(now(), m_s.grid, m_s.plate);
}

uint8_t HhHmcs40Core::readR(int index)
{
    if (m_g->kind == BMBOXING && index == 0) return uint8_t(readInputs(4));
    if ((m_g->kind == CMSPACMN || m_g->kind == CPACMAN) && index == 0) return uint8_t(readInputs(3));
    if (m_g->kind == EPACMAN2 && index == 0) {
        uint8_t r = uint8_t(readInputs(3));
        if (m_s.inpMux & 8) r |= uint8_t((m_opt[1] ? 2 : 0) | (m_opt[0] == 0 ? 4 : m_opt[0] == 2 ? 8 : 0));
        return r;
    }
    if (m_g->kind == EGALAXN2 && index == 0) {
        uint8_t r = uint8_t(readInputs(3));
        if (m_s.inpMux & 8) r |= uint8_t((m_opt[1] ? 0 : 2) | (m_opt[0] ? 4 : 0));
        return r;
    }
    if (m_g->kind == CGALAXN && index == 0) {
        uint8_t r = 0;
        if (m_s.inpMux & 1) r |= uint8_t((in(P2_LEFT) ? 1 : 0) | (in(P2_RIGHT) ? 2 : 0) | (in(LEFT) ? 4 : 0) | (in(RIGHT) ? 8 : 0));
        if (m_s.inpMux & 2) r |= uint8_t(m_opt[0] ? 0 : 1);
        return r;
    }
    if (m_g->kind == BAMBBALL && index == 0) {
        // R0x: multiplexed inputs; D10 reads skill level (option 0: 0-2) and teams (option 1: 1 = two players)
        uint8_t r = uint8_t(readInputs(3));
        if (m_s.inpMux & 8) r |= uint8_t((1 << (m_opt[0] > 2 ? 2 : m_opt[0])) | (m_opt[1] ? 0 : 8));
        return r;
    }
    return m_g->cmos ? 0xf : 0;
}

void HhHmcs40Core::writeR(int index, uint8_t data)
{
    m_s.r[index & 7] = data;
    switch (m_g->kind) {
    case CGALAXN:
        // R10, R11: input mux; R1x-R3x: vfd grid
        if (index >= 1 && index <= 3) {
            if (index == 1) m_s.inpMux = data & 3;
            int shift = (index - 1) * 4;
            m_s.grid = (m_s.grid & ~(0xfu << shift)) | (uint32_t(data) << shift);
            updateDisplay();
        }
        break;
    case CMSPACMN: case CPACMAN: case EGALAXN2: case EPACMAN2:
        if (index >= 1 && index <= 6) {
            // R1x-R6x: vfd plate
            int shift = (index - 1) * 4;
            m_s.plate = (m_s.plate & ~(uint64_t(0xf) << shift)) | (uint64_t(data) << shift);
            updateDisplay();
        }
        break;
    case ALNATTCK:
        if (index < 4) {
            // R0x-R3x: vfd plate
            int shift = index * 4;
            m_s.plate = (m_s.plate & ~(uint64_t(0xf) << shift)) | (uint64_t(data) << shift);
            updateDisplay();
        }
        break;
    case CDKONG:
        // R13: speaker volume up (it decays while off)
        if (index == 1 && (data & 8)) m_volSet = now();
        [[fallthrough]];
    case BBTIME:
    case BPENGO:
    case ETURTLES:
    case ESTARGTE:
        if (index < 7) {
            // R0x-R6x: vfd plate
            int shift = index * 4;
            m_s.plate = (m_s.plate & ~(uint64_t(0xf) << shift)) | (uint64_t(data) << shift);
            updateDisplay();
        }
        break;
    case BMBOXING:
        if (index >= 1 && index <= 3) {
            // R1x-R3x: vfd plate
            int shift = (index - 1) * 4;
            m_s.plate = (m_s.plate & ~(uint64_t(0xf) << shift)) | (uint64_t(data) << shift);
            updateDisplay();
        }
        break;
    case BDORAMON:
    case BFRISKYT:
    case BULTRMAN:
    case BZAXXON:
    case EINVADER2:
        if (index < 4) {
            // R0x-R3x: vfd plate
            int shift = index * 4;
            m_s.plate = (m_s.plate & ~(uint64_t(0xf) << shift)) | (uint64_t(data) << shift);
            updateDisplay();
        }
        break;
    case BAMBBALL:
        if (index >= 1 && index <= 3) {
            // R1x-R3x: vfd plate
            int shift = (index - 1) * 4;
            m_s.plate = (m_s.plate & ~(uint64_t(0xf) << shift)) | (uint64_t(data) << shift);
            updateDisplay();
        }
        break;
    }
}

uint16_t HhHmcs40Core::readD()
{
    switch (m_g->kind) {
    case ALNATTCK: return readInputs(7) & 0x20;   // D5: multiplexed inputs
    case BDORAMON: return uint16_t((in(UP) ? 0x10 : 0) | (in(RIGHT) ? 0x20 : 0) | (in(DOWN) ? 0x40 : 0));
    case BULTRMAN: return uint16_t((in(LEFT) ? 0x20 : 0) | (in(RIGHT) ? 0x40 : 0));
    case BZAXXON: return in(B2) ? 0x08 : 0;
    case EINVADER2: return uint16_t((readInputs(3) | ((m_s.inpMux & 1) && !m_opt[0] ? 4 : 0)) << 13);
    case CDKONG: return uint16_t((in(UP) ? 1 : 0) | (in(RIGHT) ? 2 : 0) | (in(DOWN) ? 4 : 0) | (in(LEFT) ? 0x8000 : 0));
    case BMBOXING: return uint16_t((m_opt[0] ? 1 : 0) | (m_opt[1] ? 2 : 0) | (in(12) ? 4 : 0));
    default: break;
    }
    return m_g->cmos ? 0xffff : 0;
}

void HhHmcs40Core::writeD(uint16_t data, uint16_t mask)
{
    (void)mask;
    m_s.d = data;
    switch (m_g->kind) {
    case ETURTLES: case ESTARGTE: {
        const uint8_t mux = data >> 1 & 0x3f;       // D1-D6: input mux (INT0, INT1)
        if (mux != m_s.inpMux) { m_s.inpMux = mux; inputsChanged(); }
        m_s.grid = data >> (m_g->kind == ETURTLES ? 1 : 2) & 0x7fff;     // D1-D15: vfd grid
        updateDisplay();
        break;
    }
    case ALNATTCK:
        speaker(data >> 4 & 1);                     // D4: speaker
        m_s.inpMux = data >> 7 & 0x7f;              // D7-D13: input mux
        m_s.grid = data >> 6 & 0x3ff;               // D6-D15: vfd grid
        m_s.plate = (m_s.plate & ~(uint64_t(0xf) << 16)) | (uint64_t(data & 0xf) << 16);   // D0-D3: plate
        updateDisplay();
        break;
    case EGALAXN2: case EPACMAN2:
        speaker(data & 1);                          // D0: speaker
        m_s.inpMux = data >> 1 & 0xf;               // D1-D4: input mux
        m_s.grid = data >> 1 & 0x7fff;              // D1-D15: vfd grid
        updateDisplay();
        break;
    case EINVADER2:
        speaker(data & 1);                          // D0: speaker
        m_s.inpMux = uint16_t((data >> 3 & 1) | (data >> 4 & 6));   // D3, D5, D6: input mux
        m_s.grid = data >> 1 & 0xfff;               // D1-D12: vfd grid
        updateDisplay();
        break;
    case CPACMAN:
        speaker(data & 1);                          // D0: speaker
        m_s.inpMux = data >> 13 & 7;                // D13-D15: input mux
        m_s.grid = data >> 5 & 0x7ff;               // D5-D15: vfd grid
        m_s.plate = (m_s.plate & 0xffffff) | (uint64_t(data >> 1 & 3) << 24);   // D1-D2: plate
        updateDisplay();
        break;
    case CMSPACMN:
        speaker(data >> 2 & 1);                     // D2: speaker
        m_s.inpMux = data >> 13 & 7;                // D13-D15: input mux
        m_s.grid = data >> 5 & 0x7ff;               // D5-D15: vfd grid
        m_s.plate = (m_s.plate & 0xffffff) | (uint64_t(data & 3) << 24);   // D0-D1: plate
        updateDisplay();
        break;
    case BPENGO:
        speaker(data >> 10 & 1);                    // D10: speaker
        m_s.inpMux = data >> 12 & 0xf;              // D12-D15: input mux (INT0)
        setInterrupt(0, readInputs(4) != 0);
        m_s.grid = data & 0xff;                     // D0-D7: vfd grid
        updateDisplay();
        break;
    case BBTIME:
        speaker(data >> 3 & 1);                     // D3: speaker
        m_s.inpMux = data >> 10 & 0x1f;             // D10-D14: input mux (INT0)
        setInterrupt(0, readInputs(5) != 0);
        m_s.grid = data >> 4 & 0x3f;                // D4-D9: vfd grid
        updateDisplay();
        break;
    case BDORAMON:
        speaker(data >> 7 & 1);                     // D7: speaker
        m_s.grid = data >> 8 & 0xff;                // D8-D15: vfd grid
        m_s.plate = (m_s.plate & ~(uint64_t(0xf) << 16)) | (uint64_t(data & 0xf) << 16);   // D0-D3: plate
        updateDisplay();
        break;
    case BZAXXON:
        speaker(data >> 4 & 1);                     // D4: speaker
        m_s.inpMux = data >> 7 & 0xf;               // D7-D10: input mux (INT1)
        setInterrupt(1, readInputs(4) != 0);
        m_s.grid = data >> 5 & 0x7ff;               // D5-D15: vfd grid
        m_s.plate = (m_s.plate & ~(uint64_t(0x7) << 16)) | (uint64_t(data & 0x7) << 16);   // D0-D2: plate
        updateDisplay();
        break;
    case CGALAXN:
        // D0: speaker; D2-D15: vfd plate, with the two-player switch lighting the corner segments
        speaker(data & 1);
        m_s.plate = (m_opt[0] ? 0x4000 : 0) | (data >> 2 & 0x3fff);
        updateDisplay();
        break;
    case CDKONG: {
        // D3: speaker, at a volume that falls by 1/1.02 a millisecond after R13 last raised it
        double vol = 1.0;
        if (!(m_s.r[1] & 8)) {
            double ms = double(now() - m_volSet) / (m_g->clock / 4.0) * 1000.0;
            vol = std::pow(1.02, -ms);
        }
        speakerLevel((data >> 3 & 1) ? vol : 0.0);
        m_s.grid = data >> 4 & 0x7ff;               // D4-D14: vfd grid
        updateDisplay();
        break;
    }
    case BULTRMAN:
        speaker(data >> 7 & 1);                     // D7: speaker
        m_s.grid = data >> 8 & 0xff;                // D8-D15: vfd grid
        m_s.plate = (m_s.plate & ~(uint64_t(0x7) << 16)) | (uint64_t(data & 0x7) << 16);   // D0-D2: plate
        updateDisplay();
        break;
    case BFRISKYT:
        speaker(data >> 6 & 1);                     // D6: speaker
        m_s.inpMux = data >> 11 & 0x1f;             // D11-D15: input mux (INT1)
        setInterrupt(1, readInputs(5) != 0);
        m_s.grid = data >> 8 & 0xff;                // D8-D15: vfd grid
        m_s.plate = (m_s.plate & 0xffff) | (uint64_t(data & 0x3f) << 16);   // D0-D5: plate
        updateDisplay();
        break;
    case BMBOXING:
        speaker(data >> 13 & 1);                    // D13: speaker
        m_s.inpMux = data >> 9 & 0xf;               // D9-D12: input mux
        m_s.grid = data >> 4 & 0x1ff;               // D4-D12: vfd grid
        updateDisplay();
        break;
    case BAMBBALL:
        speaker(data >> 4 & 1);                     // D4: speaker
        m_s.inpMux = data >> 7 & 0xf;               // D7-D10: input mux
        m_s.grid = data >> 7 & 0x1ff;               // D7-D15: vfd grid
        m_s.plate = (m_s.plate & ~(uint64_t(0xf) << 12)) | (uint64_t(data & 0xf) << 12);   // D0-D3: plate
        updateDisplay();
        break;
    }
}

bool HhHmcs40Core::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x30344d48;   // 'HM40'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4);
    put(&m_cpu.s, sizeof(m_cpu.s));
    put(&m_s, sizeof(m_s));
    put(&m_disp, sizeof(m_disp));
    put(&m_spk, sizeof(m_spk));
    if (hasCop()) { put(&m_cop.st, sizeof(m_cop.st)); put(&m_copIrq, 1); put(&m_copSk, 1); put(&m_copVol, 8); put(&m_copDue, 8); }
    return true;
}

bool HhHmcs40Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_cpu.s) + sizeof(m_s) + sizeof(m_disp) + sizeof(m_spk) + (hasCop() ? sizeof(m_cop.st) + 18 : 0)) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x30344d48) return false;
    const uint8_t* p = in.data() + 4;
    std::memcpy(&m_cpu.s, p, sizeof(m_cpu.s)); p += sizeof(m_cpu.s);
    std::memcpy(&m_s, p, sizeof(m_s)); p += sizeof(m_s);
    std::memcpy(&m_disp, p, sizeof(m_disp)); p += sizeof(m_disp);
    std::memcpy(&m_spk, p, sizeof(m_spk)); p += sizeof(m_spk);
    if (hasCop()) { std::memcpy(&m_cop.st, p, sizeof(m_cop.st)); p += sizeof(m_cop.st); m_copIrq = p[0]; m_copSk = p[1]; std::memcpy(&m_copVol, p + 2, 8); std::memcpy(&m_copDue, p + 10, 8); }
    m_spkPos = double(now());
    m_audio.clear();
    return true;
}
