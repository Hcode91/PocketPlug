// PocketPlug - Titan 1.0C system-on-chip (AtGames Colecovision Flashback)
// SPDX-License-Identifier: GPL-2.0-or-later
#include "titan.h"
#include <algorithm>
#include <cstring>

TitanCore::TitanCore() : m_ram(0x400000), m_fb(W * H, 0xff000000u)
{
    for (int i = 0; i < 2; i++) {
        m_sram[i].resize(i ? 0x2000 : 0x8000); m_page0[i].resize(0x1000);
        m_bus[i].t = this; m_bus[i].n = i;
        m_cpu[i].reset(new didj::ARM926(&m_bus[i]));
    }
}
bool TitanCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (auto& r : roms) if (r.data.size() == 0x200000) m_rom = r.data;
    if (m_rom.empty()) { error = "Missing colecovision_flashback_sst39vf1602c.u4"; return false; }
    reset();
    return true;
}
void TitanCore::reset()
{
    std::fill(m_ram.begin(), m_ram.end(), 0);
    m_s = State{};
    for (int i = 0; i < 2; i++) {
        std::fill(m_sram[i].begin(), m_sram[i].end(), 0); std::memcpy(m_page0[i].data(), m_rom.data(), 0x1000);
        m_cpu[i]->reset(); m_cpu[i]->set_irq(false); m_cpu[i]->wake();
    }
    io(0x0180c03c) = 1;                        // picture off: the start-up code only sets the video up while this is set
    std::fill(m_fb.begin(), m_fb.end(), 0xff000000u);
}
uint8_t* TitanCore::page(int cpu, uint32_t pa)
{
    pa &= 0x7fffffff;                          // bit 31: the same memory, uncached
    if (pa < 0x1000) return m_page0[cpu].data();
    if (pa < 0x200000) return m_rom.data() + (pa & ~0xfffu);
    if ((pa & 0x7f000000) == 0x04000000) return m_ram.data() + (pa & 0x3ff000);
    if (pa >= 0x03e00000 && pa < 0x03e08000) return m_sram[cpu].data() + (pa & uint32_t(m_sram[cpu].size() - 1) & 0x7000);
    return nullptr;
}
uint32_t TitanCore::CpuBus::read32(uint32_t pa) { if (uint8_t* p = page_ptr(pa)) { uint32_t v; std::memcpy(&v, p + (pa & 0xffc), 4); return v; } return t->ioRead(n, pa & 0x7fffffff, 4); }
uint16_t TitanCore::CpuBus::read16(uint32_t pa) { if (uint8_t* p = page_ptr(pa)) { uint16_t v; std::memcpy(&v, p + (pa & 0xffe), 2); return v; } return uint16_t(t->ioRead(n, pa & 0x7fffffff, 2)); }
uint8_t TitanCore::CpuBus::read8(uint32_t pa) { if (uint8_t* p = page_ptr(pa)) return p[pa & 0xfff]; return uint8_t(t->ioRead(n, pa & 0x7fffffff, 1)); }
void TitanCore::CpuBus::write32(uint32_t pa, uint32_t v) { uint8_t* p = page_readonly(pa) ? nullptr : page_ptr(pa); if (p) std::memcpy(p + (pa & 0xffc), &v, 4); else t->ioWrite(n, pa & 0x7fffffff, v, 4); }
void TitanCore::CpuBus::write16(uint32_t pa, uint16_t v) { uint8_t* p = page_readonly(pa) ? nullptr : page_ptr(pa); if (p) std::memcpy(p + (pa & 0xffe), &v, 2); else t->ioWrite(n, pa & 0x7fffffff, v, 2); }
void TitanCore::CpuBus::write8(uint32_t pa, uint8_t v) { uint8_t* p = page_readonly(pa) ? nullptr : page_ptr(pa); if (p) p[pa & 0xfff] = v; else t->ioWrite(n, pa & 0x7fffffff, v, 1); }

// Controller port: pins 0-3 read the keypad rows (and, with pin 7 low, the fire buttons),
// pins 4-6 select a keypad column, and undriven pins 4-7 read the stick.
uint32_t TitanCore::port(int n)
{
    uint32_t dir = io(0x0180849c + uint32_t(n) * 4), out = io(0x018084c4 + uint32_t(n) * 4);
    uint32_t v = 0xff;
    // player 1: bits 0-5 stick and fire, 8-19 keypad; player 2: 20-25 (stick, fire), 26-31 keypad 1-6
    uint32_t in = n ? (m_in >> 20) & 0x3f : m_in & 0x3f;
    uint32_t keys = n ? (m_in >> 26) & 0x3f : (m_in >> 8) & 0xfff;
    if (dir == 0x5500) {
        v = (out & 0xf0) | 0x0f;
        static const uint8_t kMap[12][2] = { {0,3},{1,3},{2,3},{0,2},{1,2},{2,2},{0,1},{1,1},{2,1},{0,0},{1,0},{2,0} };   // 1-9 * 0 #
        for (int k = 0; k < 12; k++) if ((keys >> k & 1) && !(out >> (4 + kMap[k][0]) & 1)) v &= ~(1u << kMap[k][1]);
        if (!(out & 0x80)) { if (in & 0x10) v &= ~1u; if (in & 0x20) v &= ~2u; }
    } else {
        if (in & 1) v &= ~0x80u;       // up
        if (in & 2) v &= ~0x10u;       // down
        if (in & 4) v &= ~0x20u;       // left
        if (in & 8) v &= ~0x40u;       // right
    }
    return v;
}
// Interrupts: source 8 is a message from the other core
uint32_t TitanCore::pending(int cpu) const
{
    uint32_t p = m_s.latch[cpu] | (m_s.shared[cpu ? 3 : 1] & 1) << 8, mask = m_s.intc[cpu][2];
    return mask & 0x80000000u ? p & ~mask & 0xfffff : 0;                    // bit 31: interrupts on
}
void TitanCore::updateIrq() { for (int c = 0; c < 2; c++) m_cpu[c]->set_irq(pending(c) != 0); }

uint32_t TitanCore::ioRead(int cpu, uint32_t pa, int size)
{
    if (pa >= 0x01800000 && pa < 0x01820000) {
        switch (pa) {
        case 0x01804044: return SOUNDBUF + m_s.apos;                              // where the sound DMA is
        case 0x01804050: idle(cpu); return m_s.disp + uint32_t(std::min(m_line, H) * W);   // where the picture DMA is
        case 0x018040c8: idle(cpu); return uint32_t(0) - uint32_t((m_s.frame * LINES + uint64_t(m_line)) * 398437 / (60 * LINES));  // 102 MHz / 256, counting down
        case 0x018084c4: case 0x018084c8: return port(pa == 0x018084c8 ? 1 : 0);
        case 0x018084a8: return (io(pa) & ~0x80u) | (m_in >> 6 & 1 ? 0 : 0x80);   // MENU button, active low
        case 0x0180c008: idle(cpu); return m_line >= H ? 2 : 0;                   // vertical blank
        case 0x0181c014: return m_s.dspProg[io(0x0181c008) & 0x7ff];              // DSP program memory read back
        case 0x0181c020: return io(pa) | 0x100;                                   // DSP running
        }
        return io(pa);
    }
    if (pa >= 0x03200000 && pa < 0x03202000) {
        uint32_t v = 0; std::memcpy(&v, reinterpret_cast<uint8_t*>(m_s.shared) + (pa & 0x1fff & ~uint32_t(size - 1)), size_t(size));
        if (pa == 0x03201040 || pa == 0x03201044) idle(cpu);                      // waiting for the other core
        return v;
    }
    if (pa >= 0x03000000 && pa < 0x03000040) {
        if (pa == 0x03000010) {                                                   // number of the pending interrupt
            uint32_t p = pending(cpu); for (uint32_t i = 0; i < 20; i++) if (p >> i & 1) return i;
            return 0x1f;
        }
        return m_s.intc[cpu][(pa >> 2) & 15];
    }
    if (pa >= 0x03000080 && pa < 0x03000100) return m_s.sys[0x20 + ((pa >> 2) & 0x1f)];    // clocks
    if (pa == 0x03100000) return 0xe1a0f00e;                                      // mask ROM helper called at boot: just return
    return 0;
}
void TitanCore::ioWrite(int cpu, uint32_t pa, uint32_t v, int size)
{
    if (pa >= 0x01800000 && pa < 0x01820000) {
        // the 16-bit registers at odd halfwords (0x01814002...) are only ever written
        io(pa) = v;
        if (pa == 0x0181c008 && (v & 0x8000)) m_s.dspProg[v & 0x7ff] = uint16_t(io(0x0181c010));
        return;
    }
    if (pa >= 0x03200000 && pa < 0x03200014) {
        // mailboxes: a data word sets the status bit beside it and interrupts the other core
        uint32_t i = (pa >> 2) & 7; uint32_t* q = m_s.shared;
        if (i == 4) { if (!v || !q[4]) q[4] = v; }                                // semaphore: taken until 0 is written
        else if (i & 1) q[i] &= ~v;
        else { q[i] = v; q[i + 1] = 1; }
        m_polls[0] = m_polls[1] = 0; updateIrq();
        return;
    }
    if (pa >= 0x03200000 && pa < 0x03202000) {
        std::memcpy(reinterpret_cast<uint8_t*>(m_s.shared) + (pa & 0x1fff & ~uint32_t(size - 1)), &v, size_t(size));
        m_polls[0] = m_polls[1] = 0;
        return;
    }
    if (pa >= 0x03000000 && pa < 0x03000040) {
        m_s.intc[cpu][(pa >> 2) & 15] = v;
        if (pa == 0x0300000c) m_s.latch[cpu] &= ~v;                               // acknowledge
        updateIrq();
        return;
    }
    if (pa >= 0x03000080 && pa < 0x03000100) { m_s.sys[0x20 + ((pa >> 2) & 0x1f)] = v; return; }
    if (pa == 0x03400088) m_s.remap = 1;                                          // first core's vectors are in its SRAM from now on
    if (pa == 0x0340008c) m_s.sys[0] = v;                                         // second core's vectors, in 4 KB pages
    if (pa == 0x03400084) {                                                       // second core: 1 = out of reset
        bool on = v & 1;
        if (on && !m_s.cpu2) { std::memcpy(m_page0[1].data(), &m_ram[(m_s.sys[0] << 12) & 0x3ff000], 0x1000); m_cpu[1]->reset(); }
        m_s.cpu2 = on;
    }
}
void TitanCore::runFrame()
{
    for (int i = 0; i < LINES; i++) {
        m_line = i;
        if (i == H) { render(); m_s.disp = io(0x01804010); }
        if (m_s.remap) std::memcpy(m_page0[0].data(), m_sram[0].data(), 0x40);
        // the sound DMA plays a 2 KB ring of 8-bit samples round and round
        for (m_s.aacc += 22050; m_s.aacc >= 60 * LINES; m_s.aacc -= 60 * LINES) {
            m_audio.push_back(int16_t((m_ram[(SOUNDBUF & 0x3fffff) + m_s.apos] - 128) * 200));
            m_s.apos = (m_s.apos + 1) & 0x7ff;
        }
        for (int k = 0; k < SLICES; k++)
            for (int c = 0; c < (m_s.cpu2 ? 2 : 1); c++) {
                m_polls[c] = 0; m_cpu[c]->wake();
                m_cpu[c]->run(CLOCK / 60 / LINES / SLICES);
            }
    }
    m_s.frame++;
}
void TitanCore::render()
{
    // 256 colours held as 4-bit Cr / Y / Cb
    uint32_t pal[256];
    auto c8 = [](double v) { return uint32_t(std::clamp(v, 0.0, 255.0) + 0.5); };
    for (int i = 0; i < 256; i++) {
        uint32_t p = io(0x0180c200 + uint32_t(i) * 4);
        double y = ((p >> 4) & 15) * 17, cr = (int((p >> 8) & 15) - 8) * 17.0, cb = (int(p & 15) - 8) * 17.0;
        pal[i] = 0xff000000u | c8(y + 1.402 * cr) << 16 | c8(y - 0.714 * cr - 0.344 * cb) << 8 | c8(y + 1.772 * cb);
    }
    uint32_t a = m_s.disp & 0x3fffff;
    if (a + W * H > m_ram.size()) a = 0;
    for (int i = 0; i < W * H; i++) m_fb[size_t(i)] = pal[m_ram[a + size_t(i)]];
}
size_t TitanCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::memcpy(out, m_audio.data(), n * 2); m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

namespace {
constexpr uint32_t MAGIC = 0x314e4954;         // "TIN1"
struct CpuRegs { uint32_t r[16], cpsr, spsr, r13[6], r14[6], sp[6], fiq[5], usr[5], cp15[4]; };
}
bool TitanCore::saveState(std::vector<uint8_t>& out)
{
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    out.clear(); put(&MAGIC, 4); put(&m_s, sizeof m_s); put(m_ram.data(), m_ram.size());
    for (int i = 0; i < 2; i++) {
        put(m_sram[i].data(), m_sram[i].size()); put(m_page0[i].data(), 0x40);
        didj::ARM926& c = *m_cpu[i]; CpuRegs g;
        std::memcpy(g.r, c.r, 64); g.cpsr = c.cpsr; g.spsr = c.spsr;
        std::memcpy(g.r13, c.bank_r13, 24); std::memcpy(g.r14, c.bank_r14, 24); std::memcpy(g.sp, c.bank_spsr, 24);
        std::memcpy(g.fiq, c.fiq_r8_12, 20); std::memcpy(g.usr, c.usr_r8_12, 20);
        g.cp15[0] = c.cp15_control; g.cp15[1] = c.cp15_ttb; g.cp15[2] = c.cp15_dacr; g.cp15[3] = c.cp15_fcse_pid;
        put(&g, sizeof g);
    }
    return true;
}
bool TitanCore::loadState(const std::vector<uint8_t>& in)
{
    size_t need = 4 + sizeof m_s + m_ram.size() + 0x8000 + 0x2000 + 2 * (0x40 + sizeof(CpuRegs)), o = 0;
    if (in.size() != need || std::memcmp(in.data(), &MAGIC, 4)) return false;
    auto get = [&](void* p, size_t n) { std::memcpy(p, in.data() + o, n); o += n; };
    o = 4; get(&m_s, sizeof m_s); get(m_ram.data(), m_ram.size());
    for (int i = 0; i < 2; i++) {
        get(m_sram[i].data(), m_sram[i].size()); get(m_page0[i].data(), 0x40);
        CpuRegs g; get(&g, sizeof g);
        didj::ARM926& c = *m_cpu[i]; c.reset(); c.wake();
        std::memcpy(c.r, g.r, 64); c.cpsr = g.cpsr; c.spsr = g.spsr;
        std::memcpy(c.bank_r13, g.r13, 24); std::memcpy(c.bank_r14, g.r14, 24); std::memcpy(c.bank_spsr, g.sp, 24);
        std::memcpy(c.fiq_r8_12, g.fiq, 20); std::memcpy(c.usr_r8_12, g.usr, 20);
        c.cp15_control = g.cp15[0]; c.cp15_ttb = g.cp15[1]; c.cp15_dacr = g.cp15[2]; c.cp15_fcse_pid = g.cp15[3];
        c.flush_tlb();
    }
    m_s.apos &= 0x7ff; m_s.aacc %= 60 * LINES;
    updateIrq();
    return true;
}
