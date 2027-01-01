// PocketPlug - VTech CreatiVision. See crvision.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "crvision.h"
#include <algorithm>
#include <cstring>
#include <fstream>
#include <iterator>

CreatiVisionCore::CreatiVisionCore() : m_pia(this), m_frame(W * H, 0xff000000)
{
    m_cpu.setBus(this, [](void* c, uint16_t a) { return static_cast<CreatiVisionCore*>(c)->read(a); }, [](void* c, uint16_t a, uint8_t d) { static_cast<CreatiVisionCore*>(c)->write(a, d); });
    std::memset(m_vdp.vram, 0, sizeof(m_vdp.vram));
}

bool CreatiVisionCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (auto& r : roms) {
        if (r.data.empty()) continue;
        if (r.data.size() == 0x800 && r.name == "crvision.u20") m_bios = r.data; else m_cart = r.data;
    }
    if (m_bios.empty()) { error = "Missing crvision.u20 (from crvision.zip)"; return false; }
    return use(std::move(m_cart), error);
}

bool CreatiVisionCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive != 0) { error = "No such drive"; return false; }
    std::ifstream f(path, std::ios::binary); std::vector<uint8_t> d((std::istreambuf_iterator<char>(f)), {});
    if (d.empty()) { error = "The file couldn't be read"; return false; }
    return use(std::move(d), error);
}

bool CreatiVisionCore::use(std::vector<uint8_t> cart, std::string& error)
{
    size_t n = cart.size();
    if (n && n != 0x1000 && n != 0x1800 && n != 0x2000 && n != 0x2800 && n != 0x3000 && n != 0x4000 && n != 0x4800) { error = "A CreatiVision cartridge has 4, 6, 8, 10, 12, 16 or 18 KB"; return false; }
    m_cart = std::move(cart);
    reset();
    return true;
}

void CreatiVisionCore::reset()
{
    m_s = State();
    m_pia.reset(); m_psg.reset(); m_vdp.reset();
    m_cpu.setIrq(false); m_cpu.reset();
}

uint8_t CreatiVisionCore::read(uint16_t a)
{
    if (a < 0x1000) return m_s.ram[a & 0x3ff];
    if (a < 0x2000) return m_pia.read(a & 3);
    if (a < 0x3000) { uint8_t v = a & 1 ? m_vdp.registerRead() : m_vdp.vramRead(); m_cpu.setIrq(m_vdp.irq()); return v; }
    if (a >= 0xf800) return m_bios[a & 0x7ff];
    const size_t n = m_cart.size();
    if (!n || a < 0x4000 || a >= 0xc000) return 0xff;
    if (a < 0x8000) return n == 0x2800 ? m_cart[0x2000 + (a & 0x7ff)] : n == 0x3000 ? m_cart[0x2000 + (a & 0xfff)] : n == 0x4800 ? m_cart[0x4000 + (a & 0x7ff)] : 0xff;
    if (n >= 0x4000) return m_cart[(a & 0x3fff) ^ 0x2000];
    if (n >= 0x2000) return m_cart[a & 0x1fff];
    // 4 and 6 KB: the first 4 KB are the upper half of each 8
    if (a & 0x1000) return m_cart[a & 0xfff];
    return n == 0x1800 ? m_cart[0x1000 + (a & 0x7ff)] : 0xff;
}

void CreatiVisionCore::write(uint16_t a, uint8_t d)
{
    if (a < 0x1000) m_s.ram[a & 0x3ff] = d;
    else if (a < 0x2000) m_pia.write(a & 3, d);
    else if (a >= 0x3000 && a < 0x4000) { if (a & 1) m_vdp.registerWrite(d); else m_vdp.vramWrite(d); m_cpu.setIrq(m_vdp.irq()); }
}

void CreatiVisionCore::setInputs(uint32_t in)
{
    if (in & ~m_in & 1u << 16) m_cpu.pulseNmi();
    m_in = in;
}

void CreatiVisionCore::keyEvent(int code, bool down)
{
    if (code < 0 || code > 255) return;
    if (code == 112) { if (down) m_cpu.pulseNmi(); return; }        // RESET
    uint8_t& k = m_keys[code >> 6][code >> 3 & 7]; uint8_t b = uint8_t(1 << (code & 7));
    if (down) k |= b; else k &= uint8_t(~b);
}

// The eight contacts of the joystick are wired like keys: each is two lines of the port joined
uint8_t CreatiVisionCore::inB()
{
    uint8_t out = 0xff;
    for (int pa = 0; pa < 4; pa++) {
        if (!(m_s.rows >> pa & 1)) continue;
        uint8_t k[8]; std::memcpy(k, m_keys[pa], 8);
        uint32_t j = m_in >> (pa & 2 ? 8 : 0);
        if (pa & 1) { if (j & 16) k[7] |= 0x80; }
        else {
            if (j & 32) k[7] |= 0x80;
            int v = (j & 1 ? 1 : 0) - (j & 2 ? 1 : 0), h = (j & 8 ? 1 : 0) - (j & 4 ? 1 : 0);
            static const uint8_t at[9][2] = { { 5, 0x40 }, { 1, 0x02 }, { 1, 0x01 }, { 5, 0x20 }, { 0, 0 }, { 2, 0x04 }, { 3, 0x10 }, { 3, 0x08 }, { 2, 0x40 } };
            const uint8_t* p = at[(v + 1) * 3 + h + 1];
            k[p[0]] |= p[1];
        }
        uint8_t v = 0x7f;
        for (int i = 0; i < 6; i++) if (k[i] & 0x7f) { v = uint8_t(~k[i] & 0x7f & ~(1 << i)); break; }
        out &= uint8_t(v | (k[7] & 0x80 ? 0 : 0x80));
    }
    return out;
}

void CreatiVisionCore::runFrame()
{
    const double per = 2000000.0 / (10738635.0 / 2 / 342);
    for (int l = 0; l < 313; l++) {
        m_vdp.line(l);
        m_cpu.setIrq(m_vdp.irq());
        m_s.cycles += per;
        while (m_s.cycles > 0) { int c = m_cpu.step(); m_s.cycles -= c; m_s.now += c; if (m_s.busy > 0 && (m_s.busy -= c) <= 0) m_pia.cb1W(1); }
    }
    audioTo(m_s.now);
    int x0 = (W - 256) / 2, y0 = (H - 192) / 2;
    uint32_t b = Tms9928a::palette(m_vdp.regs[7] & 15);
    std::fill(m_frame.begin(), m_frame.end(), b);
    for (int y = 0; y < 192; y++) std::copy_n(&m_vdp.out[y * 256], 256, &m_frame[size_t((y + y0) * W + x0)]);
}

void CreatiVisionCore::audioTo(int64_t t)
{
    const double per = 2000000.0 / 44100;
    for (; m_s.audioAt < t; m_s.audioAt++) {
        m_s.sum += m_psg.clock(); m_s.count++;
        if ((m_s.pos += 1) < per) continue;
        m_s.pos -= per;
        float v = float(m_s.sum / m_s.count) * 0.6f, o = v - m_hpIn + 0.995f * m_hpOut;
        m_hpIn = v; m_hpOut = o; m_s.sum = 0; m_s.count = 0;
        if (m_audio.size() < 44100) m_audio.push_back(int16_t(std::clamp(o, -32000.f, 32000.f)));
    }
}

size_t CreatiVisionCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

bool CreatiVisionCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'C', 'R', 'V', '1' });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    uint8_t cpu[9] = { uint8_t(m_cpu.pc), uint8_t(m_cpu.pc >> 8), m_cpu.a, m_cpu.x, m_cpu.y, m_cpu.s, m_cpu.p, m_cpu.m_irqLine, m_cpu.m_nmiPending };
    uint8_t v[6] = { m_vdp.status, m_vdp.readAhead, m_vdp.latch, m_vdp.fifth, uint8_t(m_vdp.addrReg), uint8_t(m_vdp.addrReg >> 8) };
    put(cpu, sizeof(cpu)); put(v, sizeof(v)); put(m_vdp.vram, sizeof(m_vdp.vram)); put(m_vdp.regs, sizeof(m_vdp.regs));
    put(&m_pia.s, sizeof(m_pia.s)); put(&m_psg.s, sizeof(m_psg.s)); put(&m_s, sizeof(m_s));
    return true;
}

bool CreatiVisionCore::loadState(const std::vector<uint8_t>& in)
{
    uint8_t cpu[9], v[6];
    if (in.size() != 4 + sizeof(cpu) + sizeof(v) + sizeof(m_vdp.vram) + sizeof(m_vdp.regs) + sizeof(m_pia.s) + sizeof(m_psg.s) + sizeof(m_s) || std::memcmp(in.data(), "CRV1", 4)) return false;
    size_t p = 4;
    auto get = [&](void* q, size_t n) { std::memcpy(q, &in[p], n); p += n; };
    get(cpu, sizeof(cpu)); get(v, sizeof(v)); get(m_vdp.vram, sizeof(m_vdp.vram)); get(m_vdp.regs, sizeof(m_vdp.regs));
    get(&m_pia.s, sizeof(m_pia.s)); get(&m_psg.s, sizeof(m_psg.s)); get(&m_s, sizeof(m_s));
    m_cpu.pc = uint16_t(cpu[0] | cpu[1] << 8); m_cpu.a = cpu[2]; m_cpu.x = cpu[3]; m_cpu.y = cpu[4]; m_cpu.s = cpu[5]; m_cpu.p = cpu[6]; m_cpu.m_irqLine = cpu[7]; m_cpu.m_nmiPending = cpu[8];
    m_vdp.status = v[0]; m_vdp.readAhead = v[1]; m_vdp.latch = v[2]; m_vdp.fifth = v[3]; m_vdp.addrReg = uint16_t(v[4] | v[5] << 8);
    m_audio.clear();
    return true;
}
