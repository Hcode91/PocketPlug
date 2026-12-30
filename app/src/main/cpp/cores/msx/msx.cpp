// PocketPlug - MSX1: Frael Bruc 100 (after MAME's msx.cpp / msx1_bruc100.cpp). See msx.h.
// SPDX-License-Identifier: GPL-2.0-or-later

#include "msx.h"
#include <algorithm>
#include <cstring>
#include <fstream>
#include <iterator>

namespace {
constexpr double Z80_HZ = 10738635.0 / 3;
constexpr int LINES = 313;                       // TMS9129 (PAL)
constexpr int CYCLES_PER_LINE = 228;
constexpr int AUDIO_HZ = 44100;
uint8_t rd(void* u, uint16_t a) { return static_cast<MsxCore*>(u)->memRead(a); }
void wr(void* u, uint16_t a, uint8_t d) { static_cast<MsxCore*>(u)->memWrite(a, d); }
uint8_t pin(z80* z, uint8_t p) { return static_cast<MsxCore*>(z->userdata)->ioRead(p); }
void pout(z80* z, uint8_t p, uint8_t d) { static_cast<MsxCore*>(z->userdata)->ioWrite(p, d); }
const RomFile* find(const std::vector<RomFile>& roms, const char* name, size_t size)
{
    for (auto& r : roms) if (r.name == name && r.data.size() == size) return &r;
    return nullptr;
}
}

MsxCore::MsxCore(const std::string& id) : m_id(id), m_two(id == "bruc100a"), m_frame(W * H, 0xff000000u)
{
    std::memset(&m_s, 0, sizeof(m_s));
}

bool MsxCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    if (m_two) {
        const RomFile* b = find(roms, "bruc100-2bios.rom", 0x8000);
        if (!b) { error = "Missing bruc100-2bios.rom"; return false; }
        m_bios = b->data;
        const RomFile* f13 = find(roms, "bruc100_2_firmware1.3.rom", 0x8000);
        const RomFile* f12 = find(roms, "c_v1_2.u8", 0x8000);
        const RomFile* f11 = find(roms, "bruc100_2_firmware1.2.rom", 0x2000);
        if (f13) m_fw[0] = f13->data;
        if (f12) m_fw[1] = f12->data;
        if (f11) { m_fw[2] = f11->data; m_fw[2].insert(m_fw[2].end(), f11->data.begin(), f11->data.end()); m_fw[2].resize(0x8000, 0); }
        if (!f13 && !f12 && !f11) { error = "Missing the firmware ROM (bruc100_2_firmware1.3.rom)"; return false; }
        if (m_fw[m_fwSel].empty()) m_fwSel = f13 ? 0 : f12 ? 1 : 2;
    } else {
        const RomFile* b = find(roms, "v1_1_mcl", 0x8000);
        const RomFile* f = find(roms, "f_v1_0", 0x2000);
        if (!b) { error = "Missing v1_1_mcl"; return false; }
        if (!f) { error = "Missing f_v1_0"; return false; }
        m_bios = b->data;
        m_fw[0] = f->data; m_fw[0].insert(m_fw[0].end(), f->data.begin(), f->data.end()); m_fw[0].resize(0x8000, 0);
        m_fwSel = 0;
    }
    buildFirmware();
    reset();
    return true;
}

void MsxCore::buildFirmware()
{
    m_main = m_bios;
    m_main.resize(0x8000, 0);
    m_main.insert(m_main.end(), m_fw[m_fwSel].begin(), m_fw[m_fwSel].end());
    m_main.resize(0x10000, 0);
}

void MsxCore::setOption(int id, int value)
{
    if (id != 0 || !m_two || value < 0 || value > 2 || m_fw[value].empty() || value == m_fwSel) return;
    m_fwSel = value;
    buildFirmware();
    reset();
}

void MsxCore::reset()
{
    std::memset(&m_s, 0, sizeof(m_s));
    // MAME's msx_slot_ram_mm: segments 3, 2, 1, 0 for pages 0-3
    m_s.mapper[0] = 3; m_s.mapper[1] = 2; m_s.mapper[2] = 1; m_s.mapper[3] = 0;
    std::memset(m_vdp.vram, 0, sizeof(m_vdp.vram));
    m_vdp.reset();
    m_psg.reset();
    m_psg.inA = [this]() -> uint8_t {
        // joystick 1 (port B bit 6 = 0 selects it): up, down, left, right, triggers A / B, active low;
        // bit 6 the keyboard layout (1 = JIS / international), bit 7 the cassette input
        uint8_t d = 0x7f;
        if (!(m_psg.s.regs[15] & 0x40))
            for (int i = 0; i < 6; i++) if (m_pad >> i & 1) d &= uint8_t(~(1 << i));
        return d;
    };
    m_ppi.inB = [this]() -> uint8_t {
        int row = m_ppi.s.out[2] & 0x0f;
        return row < 11 ? uint8_t(~m_keys[row]) : 0xff;
    };
    m_ppi.reset();
    m_ppi.s.out[0] = 0;
    z80_init(&m_z80);
    m_z80.read_byte = rd; m_z80.write_byte = wr; m_z80.port_in = pin; m_z80.port_out = pout; m_z80.userdata = this;
}

uint8_t MsxCore::memRead(uint16_t a)
{
    int slot = slotOf(a), page = a >> 14;
    switch (slot) {
    case 0:
        if (page < 2) return m_main[size_t(m_s.fwBank) * 0x8000 + a];
        return 0xff;
    case 1:
        if (m_two) return m_s.ram[a];
        return 0xff;                                            // 100-1: the expansion slot
    case 2:
        if (m_two && !m_cart.empty() && a >= 0x4000 && a < 0xc000) {
            size_t off = a - 0x4000;
            if (m_cart.size() <= 0x4000) off &= 0x3fff;
            return off < m_cart.size() ? m_cart[off] : 0xff;
        }
        return 0xff;
    default:
        if (!m_two) return m_s.ram[size_t(m_s.mapper[page] & 3) * 0x4000 + (a & 0x3fff)];
        return 0xff;                                            // 100-2: the expansion slot
    }
}

void MsxCore::memWrite(uint16_t a, uint8_t d)
{
    int slot = slotOf(a), page = a >> 14;
    if (slot == 1 && m_two) m_s.ram[a] = d;
    else if (slot == 3 && !m_two) m_s.ram[size_t(m_s.mapper[page] & 3) * 0x4000 + (a & 0x3fff)] = d;
}

uint8_t MsxCore::ioRead(uint8_t a)
{
    switch (a) {
    case 0x98: return m_vdp.vramRead();
    case 0x99: return m_vdp.registerRead();
    case 0xa2: return m_psg.read();
    case 0xa8: case 0xa9: case 0xaa: case 0xab: return m_ppi.read(a & 3);
    case 0xfc: case 0xfd: case 0xfe: case 0xff: return m_two ? 0xff : uint8_t(m_s.mapper[a & 3] | 0xfc);
    }
    return 0xff;
}

void MsxCore::ioWrite(uint8_t a, uint8_t d)
{
    switch (a) {
    case 0x90: m_s.fwBank = d >> 7; break;                       // firmware bank (+ the printer strobe)
    case 0x98: m_vdp.vramWrite(d); break;
    case 0x99: m_vdp.registerWrite(d); break;
    case 0xa0: m_psg.address(d); break;
    case 0xa1: m_psg.write(d); break;
    case 0xa8: case 0xa9: case 0xaa: case 0xab: m_ppi.write(a & 3, d); break;
    case 0xfc: case 0xfd: case 0xfe: case 0xff: if (!m_two) m_s.mapper[a & 3] = d & 3; break;
    }
}

void MsxCore::keyEvent(int code, bool down)
{
    if (code < 0 || code >= 88) return;
    if (down) m_keys[code >> 3] |= uint8_t(1 << (code & 7));
    else m_keys[code >> 3] &= uint8_t(~(1 << (code & 7)));
}

void MsxCore::runFrame()
{
    const double perSample = Z80_HZ / AUDIO_HZ;
    for (int line = 0; line < LINES; line++) {
        unsigned long end = m_z80.cyc + CYCLES_PER_LINE - m_over;
        while (m_z80.cyc < end) {
            if (m_vdp.irq()) z80_gen_int(&m_z80, 0xff); else m_z80.int_pending = 0;
            unsigned long before = m_z80.cyc;
            z80_step(&m_z80);
            int n = int(m_z80.cyc - before); if (n <= 0) n = 4;
            for (int i = 0; i < n; i++) {
                // the AY runs at half the Z80 clock
                if (++m_s.psgDiv >= 2) { m_s.psgDiv = 0; m_audioAcc += m_psg.clock() * 6000.0; }
                m_audioAcc += (m_ppi.s.out[2] & 0x80) ? 1500.0 : 0.0;   // key click
                m_audioN++;
                m_s.phase += 1.0;
                if (m_s.phase >= perSample) {
                    m_s.phase -= perSample;
                    double x = m_audioAcc / m_audioN;
                    m_audioAcc = 0; m_audioN = 0;
                    m_dcY = x - m_dcX + 0.995 * m_dcY; m_dcX = x;
                    m_audio.push_back(int16_t(std::max(-32000.0, std::min(32000.0, m_dcY))));
                }
            }
        }
        m_over = m_z80.cyc - end;
        m_vdp.line(line);
    }
    uint32_t back = Tms9928a::palette(m_vdp.regs[7] & 15);
    std::fill(m_frame.begin(), m_frame.end(), back);
    for (int y = 0; y < 192; y++) std::memcpy(&m_frame[(y + 8) * W + 8], &m_vdp.out[y * 256], 256 * 4);
    if (m_audio.size() > AUDIO_HZ / 4) m_audio.erase(m_audio.begin(), m_audio.end() - AUDIO_HZ / 10);
}

size_t MsxCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::memcpy(out, m_audio.data(), n * sizeof(int16_t));
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

bool MsxCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive != 2 || !m_two) { error = "Only the Bruc 100-2 has a cartridge slot"; return false; }
    std::ifstream f(path, std::ios::binary);
    if (!f) { error = "Can't open the cartridge"; return false; }
    std::vector<uint8_t> d((std::istreambuf_iterator<char>(f)), std::istreambuf_iterator<char>());
    if (d.empty() || d.size() > 0x8000) { error = "Only plain MSX cartridges up to 32 KB are supported"; return false; }
    m_cart = d;
    reset();
    return true;
}

void MsxCore::mediaEject(int drive)
{
    if (drive != 2) return;
    m_cart.clear();
    reset();
}

bool MsxCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    uint32_t magic = 0x3158534d;   // 'MSX1'
    put(&magic, 4); put(&m_fwSel, sizeof(m_fwSel)); put(&m_s, sizeof(m_s)); put(&m_z80, sizeof(m_z80));
    put(m_vdp.vram, sizeof(m_vdp.vram)); put(m_vdp.regs, sizeof(m_vdp.regs));
    put(&m_vdp.status, 1); put(&m_vdp.readAhead, 1); put(&m_vdp.latch, 1); put(&m_vdp.fifth, 1); put(&m_vdp.addrReg, 2);
    put(&m_psg.s, sizeof(m_psg.s)); put(&m_ppi.s, sizeof(m_ppi.s));
    return true;
}

bool MsxCore::loadState(const std::vector<uint8_t>& in)
{
    size_t need = 4 + sizeof(m_fwSel) + sizeof(m_s) + sizeof(m_z80) + sizeof(m_vdp.vram) + sizeof(m_vdp.regs) + 6 + sizeof(m_psg.s) + sizeof(m_ppi.s);
    if (in.size() != need) return false;
    const uint8_t* p = in.data();
    uint32_t magic; std::memcpy(&magic, p, 4); p += 4;
    if (magic != 0x3158534d) return false;
    auto get = [&](void* d, size_t n) { std::memcpy(d, p, n); p += n; };
    int fw; get(&fw, sizeof(fw));
    if (fw != m_fwSel && fw >= 0 && fw < 3 && !m_fw[fw].empty()) { m_fwSel = fw; buildFirmware(); }
    get(&m_s, sizeof(m_s));
    z80 keep = m_z80; get(&m_z80, sizeof(m_z80));
    m_z80.read_byte = keep.read_byte; m_z80.write_byte = keep.write_byte; m_z80.port_in = keep.port_in; m_z80.port_out = keep.port_out; m_z80.userdata = keep.userdata;
    get(m_vdp.vram, sizeof(m_vdp.vram)); get(m_vdp.regs, sizeof(m_vdp.regs));
    get(&m_vdp.status, 1); get(&m_vdp.readAhead, 1); get(&m_vdp.latch, 1); get(&m_vdp.fifth, 1); get(&m_vdp.addrReg, 2);
    get(&m_psg.s, sizeof(m_psg.s)); get(&m_ppi.s, sizeof(m_ppi.s));
    return true;
}
