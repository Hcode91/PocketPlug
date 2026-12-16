// PocketPlug - MELPS 4 handhelds (port of MAME's handheld/hh_melps4.cpp). See hh_melps4.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "hh_melps4.h"
#include <cstring>

HhMelps4Core::HhMelps4Core(const std::string&) : m_rom(0x1000, 0), m_cpu(this, m_rom.data())
{
    std::memset(&m_s, 0, sizeof(m_s));
}

bool HhMelps4Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    const RomFile* rom = nullptr;
    for (auto& r : roms) if (r.name == "m58846-701p" && r.data.size() == 0x1000) rom = &r;
    if (!rom) { error = "Missing m58846-701p"; return false; }
    std::memcpy(m_rom.data(), rom->data.data(), 0x1000);
    if (!loadScreen(roms, "cfrogger.svg", 12, 16, error)) return false;
    setClock(600000.0 / 6);          // 600 kHz crystal, 6 clocks per machine cycle
    reset();
    return true;
}

void HhMelps4Core::reset()
{
    uint8_t held = m_s.resetHeld;
    uint64_t c = m_s.cycles;
    std::memset(&m_s, 0, sizeof(m_s));
    m_s.cycles = c;
    m_s.resetHeld = held;
    m_cpu.reset();
}

void HhMelps4Core::inputsChanged()
{
    // the START button is the reset pin: held = in reset, released = runs from the start
    uint8_t held = uint8_t(in(4));
    if (held && !m_s.resetHeld) m_cpu.reset();
    m_s.resetHeld = held;
}

int HhMelps4Core::runCpu(int n)
{
    int done = 0;
    if (m_s.resetHeld) done = n;
    while (done < n) done += m_cpu.step();
    m_s.cycles += uint64_t(done);
    return done;
}

uint16_t HhMelps4Core::readK()
{
    // K0, K1: IN.0 (F0) up / right, IN.1 (F1) left / down; K3: the difficulty switch
    uint16_t v = 0;
    if (m_s.inpMux & 1) v |= uint16_t(in(0) | in(3) << 1);
    if (m_s.inpMux & 2) v |= uint16_t(in(2) | in(1) << 1);
    if (m_opt[0]) v |= 8;
    return v;
}

void HhMelps4Core::writePort(int port, uint8_t data)
{
    if (port == M58846::PORT_U) return;
    if (port == M58846::PORT_F) m_s.inpMux = data & 3;     // F0, F1: input mux
    // S, F, G: the VFD plates (S is 8 bits at 0, F at 8, G at 12)
    uint32_t mask = port == M58846::PORT_S ? 0xff : 0xf;
    int shift = port == M58846::PORT_S ? 0 : (port + 1) * 4;
    m_s.plate = (m_s.plate & ~(mask << shift)) | (uint32_t(data) << shift);
    m_disp.matrix(now(), m_s.grid, m_s.plate);
}

bool HhMelps4Core::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x3453504d;   // 'MPS4'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4); put(&m_cpu.s, sizeof(m_cpu.s)); put(&m_s, sizeof(m_s)); put(&m_disp, sizeof(m_disp)); put(&m_spk, sizeof(m_spk));
    return true;
}

bool HhMelps4Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_cpu.s) + sizeof(m_s) + sizeof(m_disp) + sizeof(m_spk)) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x3453504d) return false;
    const uint8_t* p = in.data() + 4;
    std::memcpy(&m_cpu.s, p, sizeof(m_cpu.s)); p += sizeof(m_cpu.s);
    std::memcpy(&m_s, p, sizeof(m_s)); p += sizeof(m_s);
    std::memcpy(&m_disp, p, sizeof(m_disp)); p += sizeof(m_disp);
    std::memcpy(&m_spk, p, sizeof(m_spk));
    m_spkPos = double(now());
    m_audio.clear();
    return true;
}
