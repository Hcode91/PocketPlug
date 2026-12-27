// PocketPlug - NEC uCOM-4 handhelds (port of MAME's handheld/hh_ucom4.cpp, hap)
// SPDX-License-Identifier: GPL-2.0-or-later

#include "hh_ucom4.h"
#include <cstring>

namespace {
enum Kind { ALNCHASE, ASTROCMD, BCCLIMBR, BGALAXN, BGUNF, BMSOCCER, BMSAFARI, CTNTUNE, EFBALL, EDRACULA, EINSPACE };
}

struct Ucom4Game {
    const char* id;
    Kind kind;
    UCOM4::Family family;
    bool d557l;
    double clock;
    const char* rom;
    size_t romSize;
    const char* svg;
    int rows, cols;
};

namespace {
const Ucom4Game kGames[] = {
    // Tomy Alien Chase (1984): uPD553C, two-sided VFD (player 2 looks at the mirror image)
    { "alnchase", ALNCHASE, UCOM4::UCOM43, false, 400000, "d553c_258", 0x800, "alnchase.svg", 9, 17 },
    // Epoch Astro Command (1982): uPD553C, VFD
    { "astrocmd", ASTROCMD, UCOM4::UCOM43, false, 400000, "d553c_202.s01", 0x800, "astrocmd.svg", 9, 19 },
    // Bandai Crazy Climber (1982): uPD553C, VFD; two sticks (left: up / down / left, right: up / down / right)
    { "bcclimbr", BCCLIMBR, UCOM4::UCOM43, false, 400000, "d553c_170", 0x800, "bcclimbr.svg", 6, 20 },
    // Bandai Galaxian (1981): uPD553C, VFD; FIRE is the INT line
    { "bgalaxn", BGALAXN, UCOM4::UCOM43, false, 400000, "d553c_103", 0x800, "bgalaxn.svg", 9, 16 },
    // Bandai Gunfighter (1980): uPD553C, VFD; two players face to face
    { "bgunf", BGUNF, UCOM4::UCOM43, false, 400000, "d553c_084", 0x800, "bgunf.svg", 9, 16 },
    // Bambino Kick The Goal Soccer (1979): uPD552C (uCOM-44), VFD. Bits: ball-carrier right / down / left / up
    // 0-3, goalkeeper left / right 4-5, SHOOT 6, DISPLAY / banana shoot 7; options 0 difficulty, 1 players
    { "bmsoccer", BMSOCCER, UCOM4::UCOM44, false, 400000, "d552c_043", 0x400, "bmsoccer.svg", 9, 19 },
    // Bambino Safari (1981): uPD552C (uCOM-44), VFD. Bits: right / up / down / left 0-3, fire 4;
    // option 0 difficulty 1-3
    { "bmsafari", BMSAFARI, UCOM4::UCOM44, false, 400000, "d552c_049", 0x400, "bmsafari.svg", 9, 11 },
    // Castle Toy Name That Tune (1980): uPD557L, a 7-segment digit and two lamps (one row: segments a-g 0-6,
    // yellow lamp 7, red lamp 8). Bits: 0-9 buttons 1-10, 10 yellow, 11 red, 12 PLAY, 13 START (power on)
    { "ctntune", CTNTUNE, UCOM4::UCOM43, true, 200000, "d557lc_513", 0x800, "", 1, 9 },
    // Epoch Electronic Football (1980): uPD553C, VFD of ten digits with players and arrows round them (a lamp game to the
    // skin). Bits: up 0, down 1, FORWARD 3, PASS 4, KICK 5, DOWN-FIELD 6, SCORE-TIME 7, P2 KICK RETURN 8, up 12, down 13
    { "efball", EFBALL, UCOM4::UCOM43, false, 400000, "d553c_080", 0x800, "", 10, 11 },
    // Epoch Invader From Space (1980): uPD552C, VFD. Bits: left 2, right 3, fire 4, SELECT 5, START 6
    { "einspace", EINSPACE, UCOM4::UCOM44, false, 400000, "d552c_054", 0x400, "einspace.svg", 10, 16 },
    // Epoch Dracula (1982): uPD553C, VFD. Bits: directions 0-3, button 4, SELECT 5, START 6
    { "edracula", EDRACULA, UCOM4::UCOM43, false, 400000, "d553c_206.s01", 0x800, "edracula.svg", 8, 18 },
};
const Ucom4Game* find(const std::string& id)
{
    for (auto& g : kGames) if (id == g.id) return &g;
    return nullptr;
}
}

bool HhUcom4Core::known(const std::string& game) { return find(game) != nullptr; }

HhUcom4Core::HhUcom4Core(const std::string& game) : m_g(find(game)) { std::memset(&m_s, 0, sizeof(m_s)); }

bool HhUcom4Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    if (!m_g) { error = "Unknown game"; return false; }
    const RomFile* rom = nullptr;
    for (auto& r : roms) if (r.name == m_g->rom) rom = &r;
    if (!rom) { error = std::string("Missing ") + m_g->rom; return false; }
    if (!loadScreen(roms, m_g->svg, m_g->rows, m_g->cols, error)) return false;
    m_cpu.configure(m_g->family, this, m_g->d557l);
    m_cpu.setRom(rom->data);
    setClock(m_g->clock / 4.0);
    reset();
    return true;
}

void HhUcom4Core::reset()
{
    std::memset(&m_s, 0, sizeof(m_s));
    m_cpu.reset();
}

int HhUcom4Core::runCpu(int n)
{
    if (m_g->kind != CTNTUNE) return m_cpu.run(n);
    // Name That Tune's program switches the unit off by dropping D3, which holds the MCU in reset until START
    int done = 0;
    while (done < n) {
        if (m_s.off) { m_cpu.s.total += uint64_t(n - done); return n; }
        done += m_cpu.run(1);
        if (m_s.off) m_cpu.reset();
    }
    return done;
}

uint8_t HhUcom4Core::input(int port)
{
    switch (m_g->kind) {
    case ALNCHASE:
        if (port == UCOM4::PA) {
            // A: joysticks, P1 enabled by grid 0 (C0), P2 by grid 4 (D0)
            uint8_t v = 0;
            if (m_s.inpMux & 1) v |= uint8_t(in(2) | in(3) << 1 | in(1) << 2 | in(0) << 3);
            if (m_s.inpMux & 2) v |= uint8_t(in(15) | in(14) << 1 | in(13) << 2 | in(12) << 3);
            return v;
        }
        if (port == UCOM4::PB) {
            // B0: players (1 = one), B1: level (1 = pro)
            return uint8_t((m_opt[0] ? 0 : 1) | (m_opt[1] ? 2 : 0));
        }
        return 0;
    case ASTROCMD:
        // A: SELECT, START, Missile, Bomb; B: up, down, left, right
        if (port == UCOM4::PA) return uint8_t(in(4) | in(5) << 1 | in(6) << 2 | in(7) << 3);
        if (port == UCOM4::PB) return uint8_t(m_in & 0xf);
        return 0;
    case BCCLIMBR:
        // A: START, left stick up, down, left; B: factory test (off), right stick up, down, right
        if (port == UCOM4::PA) return uint8_t(in(4) | in(0) << 1 | in(1) << 2 | in(2) << 3);
        if (port == UCOM4::PB) return uint8_t(in(12) << 1 | in(13) << 2 | in(15) << 3);
        return 0;
    case BGALAXN:
        // A: right, left, factory test (off), difficulty (option 0)
        if (port == UCOM4::PA) return uint8_t(in(3) | in(2) << 1 | (m_opt[0] ? 8 : 0));
        return 0;
    case BGUNF:
        // A: G0 selects the right-hand player (up 8, down 9, fire 5), G1 the left (up 0, down 1, fire 4)
        // B: players switch, option 0: Auto 1 / Auto 2 / Auto 3 / Manual
        if (port == UCOM4::PA) {
            uint8_t v = 0;
            if (m_s.inpMux & 1) v |= uint8_t(in(8) | in(9) << 1 | in(5) << 2);
            if (m_s.inpMux & 2) v |= uint8_t(in(0) | in(1) << 1 | in(4) << 2);
            return v;
        }
        if (port == UCOM4::PB) return uint8_t(1 << (m_opt[0] & 3));
        return 0;
    case BMSOCCER:
        // A: C0 selects the ball-carrier's stick, C1 the goalkeeper's; B: difficulty, players, DISPLAY, SHOOT
        if (port == UCOM4::PA) {
            uint8_t v = 0;
            if (m_s.inpMux & 1) v |= uint8_t(m_in & 0xf);
            if (m_s.inpMux & 2) v |= uint8_t(in(4) | in(5) << 1);
            return v;
        }
        if (port == UCOM4::PB) return uint8_t((m_opt[0] ? 1 : 0) | (m_opt[1] ? 2 : 0) | in(7) << 2 | in(6) << 3);
        return 0;
    case BMSAFARI:
        // A: difficulty (one of three bits), fire; B: right, up, down, left
        if (port == UCOM4::PA) { static const uint8_t lv[3] = { 4, 2, 1 }; return uint8_t(lv[m_opt[0] % 3] | in(4) << 3); }
        if (port == UCOM4::PB) return uint8_t(m_in & 0xf);
        return 0;
    case EFBALL:
        // A: difficulty (option 0), players (option 1), DOWN-FIELD, SCORE-TIME; B: up, down, FORWARD, PASS; C: P2 down, up, KICK RETURN, P1 KICK
        if (port == UCOM4::PA) return uint8_t((m_opt[0] ? 1 : 0) | (m_opt[1] ? 0 : 2) | in(6) << 2 | in(7) << 3);
        if (port == UCOM4::PB) return uint8_t(in(0) | in(1) << 1 | in(3) << 2 | in(4) << 3);
        if (port == UCOM4::PC) return uint8_t(in(13) | in(12) << 1 | in(8) << 2 | in(5) << 3);
        return 0;
    case EINSPACE:
        if (port == UCOM4::PA) return uint8_t(in(5) | in(6) << 1 | in(4) << 2);
        if (port == UCOM4::PB) return uint8_t(in(3) | in(2) << 1);
        return 0;
    case EDRACULA:
        if (port == UCOM4::PA) return uint8_t(in(5) | in(6) << 1 | in(4) << 2);
        if (port == UCOM4::PB) return uint8_t(m_in & 0xf);
        return 0;
    case CTNTUNE:
        // A: C0 buttons 1, 5, 9; C1 2, 6, 10; C2 3, 7, yellow; C3 4, 8, red; D2 PLAY; D3 START
        if (port == UCOM4::PA) {
            uint8_t v = 0;
            for (int i = 0; i < 4; i++)
                if (m_s.inpMux >> i & 1) v |= uint8_t(in(i) << 1 | in(4 + i) << 2 | in(8 + i) << 3);
            if (m_s.inpMux & 0x10) v |= uint8_t(in(12) << 3);
            if (m_s.inpMux & 0x20) v |= uint8_t(in(13));
            return v;
        }
        return 0;
    }
    return 0;
}

void HhUcom4Core::output(int port, uint8_t data)
{
    const uint8_t oldD = m_s.port[UCOM4::PD];
    if (port < 9) m_s.port[port] = data;
    switch (m_g->kind) {
    case ALNCHASE:
        if (port <= UCOM4::PE) {
            int shift = (port - UCOM4::PC) * 4;
            m_s.grid = (m_s.grid & ~(0xfu << shift)) | (uint32_t(data) << shift);
            m_s.inpMux = uint16_t((m_s.grid & 1) | (m_s.grid >> 3 & 2));
            if (port == UCOM4::PE) speaker(data >> 1 & 1);
        }
        if (port >= UCOM4::PE) {
            int shift = (port - UCOM4::PE) * 4;
            m_s.plate = ((m_s.plate << 2 & ~(0xfu << shift)) | (uint32_t(data) << shift)) >> 2;
        }
        m_disp.matrix(now(), m_s.grid, m_s.plate);
        break;
    case ASTROCMD:
        // C, D (, E3): grid; E, F, G, H, I: plate; E2: speaker
        if (port == UCOM4::PC || port == UCOM4::PD) {
            int shift = (port - UCOM4::PC) * 4;
            m_s.grid = (m_s.grid & ~(0xfu << shift)) | (uint32_t(data) << shift);
        } else if (port >= UCOM4::PE) {
            int shift = (port - UCOM4::PE) * 4;
            m_s.plate = (m_s.plate & ~(0xfu << shift)) | (uint32_t(data) << shift);
            if (port == UCOM4::PE) {
                speaker(data >> 2 & 1);
                m_s.grid = (m_s.grid & ~0x100u) | (uint32_t(data >> 3 & 1) << 8);
            }
        }
        m_disp.matrix(now(), m_s.grid, m_s.plate);
        break;
    case BCCLIMBR:
        // H, I0-1: grid (I2: speaker); C, D, E, F, G: plate
        if (port >= UCOM4::PH) {
            if (port == UCOM4::PI) speaker(data >> 2 & 1);
            int shift = (port - UCOM4::PH) * 4;
            m_s.grid = (m_s.grid & ~(0xfu << shift)) | (uint32_t(data) << shift);
        } else if (port >= UCOM4::PC) {
            int shift = (port - UCOM4::PC) * 4;
            m_s.plate = (m_s.plate & ~(0xfu << shift)) | (uint32_t(data) << shift);
        }
        m_disp.matrix(now(), m_s.grid, m_s.plate);
        break;
    case BGALAXN:
        // C, D, I0: grid (I1-2: 2-level speaker); E, F, G, H: plate
        if (port == UCOM4::PC || port == UCOM4::PD || port == UCOM4::PI) {
            if (port == UCOM4::PI) { static const double lv[4] = { 0.5, 1.0, 0.0, 0.5 }; speakerLevel(lv[data >> 1 & 3]); }
            int shift = port == UCOM4::PI ? 8 : (port - UCOM4::PC) * 4;
            m_s.grid = ((m_s.grid & ~(0xfu << shift)) | (uint32_t(data) << shift)) & 0x1ff;
        } else if (port >= UCOM4::PE && port <= UCOM4::PH) {
            int shift = (port - UCOM4::PE) * 4;
            m_s.plate = (m_s.plate & ~(0xfu << shift)) | (uint32_t(data) << shift);
        }
        m_disp.matrix(now(), m_s.grid, m_s.plate);
        break;
    case BGUNF:
        // C, D, E, F: plate; G, H, I0: grid (G0-1 also the input mux, I1 the speaker)
        if (port >= UCOM4::PC && port <= UCOM4::PF) {
            int shift = (port - UCOM4::PC) * 4;
            m_s.plate = (m_s.plate & ~(0xfu << shift)) | (uint32_t(data) << shift);
        } else if (port >= UCOM4::PG && port <= UCOM4::PI) {
            if (port == UCOM4::PG) m_s.inpMux = data & 3;
            if (port == UCOM4::PI) speaker(data >> 1 & 1);
            int shift = (port - UCOM4::PG) * 4;
            m_s.grid = ((m_s.grid & ~(0xfu << shift)) | (uint32_t(data) << shift)) & 0x1ff;
        }
        m_disp.matrix(now(), m_s.grid, m_s.plate);
        break;
    case BMSOCCER:
        // C, D (, E3): grid (C0-1 also the input mux); E, F, G, H, I: plate; G3: speaker
        if (port == UCOM4::PC || port == UCOM4::PD) {
            if (port == UCOM4::PC) m_s.inpMux = data & 3;
            int shift = (port - UCOM4::PC) * 4;
            m_s.grid = (m_s.grid & ~(0xfu << shift)) | (uint32_t(data) << shift);
        } else if (port >= UCOM4::PE && port <= UCOM4::PI) {
            if (port == UCOM4::PG) speaker(data >> 3 & 1);
            int shift = (port - UCOM4::PE) * 4;
            m_s.plate = (m_s.plate & ~(0xfu << shift)) | (uint32_t(data) << shift);
            if (port == UCOM4::PE) m_s.grid = (m_s.grid & ~0x100u) | (uint32_t(data >> 3 & 1) << 8);
        }
        m_disp.matrix(now(), m_s.grid & 0x1ff, m_s.plate & 0x7ffff);
        break;
    case BMSAFARI:
        // C, D (, E3): grid; E0-2 (bits 8-10), H, I: plate; G0: speaker
        if (port == UCOM4::PC || port == UCOM4::PD) {
            int shift = (port - UCOM4::PC) * 4;
            m_s.grid = (m_s.grid & ~(0xfu << shift)) | (uint32_t(data) << shift);
        } else if (port == UCOM4::PE || port == UCOM4::PH || port == UCOM4::PI) {
            int shift = port == UCOM4::PE ? 8 : (port - UCOM4::PH) * 4;
            m_s.plate = (m_s.plate & ~(0xfu << shift)) | (uint32_t(data) << shift);
            if (port == UCOM4::PE) m_s.grid = (m_s.grid & ~0x100u) | (uint32_t(data >> 3 & 1) << 8);
        } else if (port == UCOM4::PG) speaker(data & 1);
        m_disp.matrix(now(), m_s.grid & 0x1ff, m_s.plate & 0x7ff);
        break;
    case EFBALL:
        // F, G, H0-1: grid (H2: speaker); D, E, I: plate
        if (port == UCOM4::PH) speaker(data >> 2 & 1);
        if (port >= UCOM4::PF && port <= UCOM4::PH) {
            int shift = (port - UCOM4::PF) * 4;
            m_s.grid = (m_s.grid & ~(0xfu << shift)) | (uint32_t(data) << shift);
        } else if (port == UCOM4::PD || port == UCOM4::PE || port == UCOM4::PI) {
            int shift = port == UCOM4::PI ? 8 : (port - UCOM4::PD) * 4;
            m_s.plate = (m_s.plate & ~(0xfu << shift)) | (uint32_t(data) << shift);
        }
        m_disp.matrix(now(), m_s.grid & 0x3ff, m_s.plate & 0x7ff);
        break;
    case EINSPACE:
        // C, D, I1: grid (I0: speaker); E, F, G, H1-3: plate
        if (port == UCOM4::PI) speaker(data & 1);
        if (port == UCOM4::PC || port == UCOM4::PD || port == UCOM4::PI) {
            int shift = port == UCOM4::PI ? 8 : (port - UCOM4::PC) * 4;
            m_s.grid = (m_s.grid & ~(0xfu << shift)) | (uint32_t(data) << shift);
        } else if (port >= UCOM4::PE && port <= UCOM4::PH) {
            int shift = (port - UCOM4::PE) * 4;
            m_s.plate = (m_s.plate & ~(0xfu << shift)) | (uint32_t(data) << shift);
        }
        m_disp.matrix(now(), m_s.grid & 0x3ff, m_s.plate & 0xffff);
        break;
    case EDRACULA:
        // C, D: grid; E, F, G, H, I0-1: plate (I2: speaker)
        if (port == UCOM4::PI) speaker(data >> 2 & 1);
        if (port == UCOM4::PC || port == UCOM4::PD) {
            int shift = (port - UCOM4::PC) * 4;
            m_s.grid = (m_s.grid & ~(0xfu << shift)) | (uint32_t(data) << shift);
        } else if (port >= UCOM4::PE && port <= UCOM4::PI) {
            int shift = (port - UCOM4::PE) * 4;
            m_s.plate = (m_s.plate & ~(0xfu << shift)) | (uint32_t(data) << shift);
        }
        m_disp.matrix(now(), m_s.grid & 0xff, m_s.plate & 0x3ffff);
        break;
    case CTNTUNE:
        // C, D2-3: input mux; D0-1: lamps, D3: power (falling edge = off); E, F0-2: the digit; G0: speaker
        if (port == UCOM4::PD && (oldD & 8) && !(data & 8)) m_s.off = 1;
        if (port == UCOM4::PC || port == UCOM4::PD) m_s.inpMux = uint16_t((m_s.port[UCOM4::PD] << 2 & 0x30) | m_s.port[UCOM4::PC]);
        if (port == UCOM4::PG) speaker(data & 1);
        m_disp.matrix(now(), m_s.port[UCOM4::PD] >> 3 & 1,
                      uint32_t(m_s.port[UCOM4::PD] & 3) << 7 | ((m_s.port[UCOM4::PF] << 4 | m_s.port[UCOM4::PE]) & 0x7f));
        break;
    }
}

void HhUcom4Core::inputsChanged()
{
    if (m_g && m_g->kind == BGALAXN) m_cpu.setInt(in(4));   // FIRE
    if (m_g && m_g->kind == CTNTUNE && in(13)) m_s.off = 0;             // START powers the unit up
}

bool HhUcom4Core::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x344d4355;   // 'UCM4'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4); put(&m_cpu.s, sizeof(m_cpu.s)); put(&m_s, sizeof(m_s)); put(&m_disp, sizeof(m_disp)); put(&m_spk, sizeof(m_spk));
    return true;
}

bool HhUcom4Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_cpu.s) + sizeof(m_s) + sizeof(m_disp) + sizeof(m_spk)) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x344d4355) return false;
    const uint8_t* p = in.data() + 4;
    std::memcpy(&m_cpu.s, p, sizeof(m_cpu.s)); p += sizeof(m_cpu.s);
    std::memcpy(&m_s, p, sizeof(m_s)); p += sizeof(m_s);
    std::memcpy(&m_disp, p, sizeof(m_disp)); p += sizeof(m_disp);
    std::memcpy(&m_spk, p, sizeof(m_spk));
    m_spkPos = double(now()); m_audio.clear();
    return true;
}
