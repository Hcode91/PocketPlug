// PocketPlug - Dragon Data Dragon 32 (1982) and Dragon 64 (1983)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's trs/dragon.cpp, trs/coco.cpp, bus/coco/dragon_fdc.cpp, formats/coco_cas.cpp and vdk_dsk.cpp (Nathan
// Woods, Phill Harvey-Smith and others; BSD-3-Clause) and the data sheets of the SAM and the VDG:
//   6809E at 0.89 MHz, 32 or 64 KB, an MC6847 with the SAM choosing what it shows, a 6-bit converter for sound and the two
//   joysticks, tapes, cartridges, and the DragonDOS cartridge with its WD2797 and two drives.
//
// Media 3 = a cartridge (.rom), 4 and 5 = disks (.vdk .dsk .dmk), option 1 starts what is on the first; the others, options
//   and lights: see common/homecore.h. Tapes are .cas or .wav. Option 10: 1 = player 1 has the left joystick.
// Keys: row * 8 + column as in MAME (0x37 = SHIFT, 0x30 = ENTER); 64 = RESET.
// Inputs: player 1's left, right, up, down, fire in bits 0-4, player 2's in 8-12; setAnalog 0 and 1 = the joysticks.
#pragma once
#include "../../common/homecore.h"
#include "../../common/m6809.h"
#include "../../common/pia6821.h"
#include "../../common/wd1770sec.h"

class DragonCore : public HomeCore {
public:
    explicit DragonCore(bool big);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return CLOCK / 57 / 312; }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override { if (id == 10) m_left = value & 1; else HomeCore::setOption(id, value); }
    void setAnalog(int stick, float x, float y) override { if (stick >= 0 && stick < 2) { m_stick[stick * 2] = x; m_stick[stick * 2 + 1] = y; } }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    int mediaActivity() override { return HomeCore::mediaActivity() | (m_fdc.light() ? 4 : 0); }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, m_big ? 0x10000u : 0x8000u }); }

protected:
    void blocks(Blocks& b) override
    {
        b.push_back({ &m_cpu.r, sizeof(m_cpu.r) }); b.push_back({ &m_pia[0].s, sizeof(m_pia[0].s) }); b.push_back({ &m_pia[1].s, sizeof(m_pia[1].s) });
        b.push_back({ &m_fdc.s, sizeof(m_fdc.s) }); b.push_back({ &m_s, sizeof(m_s) });
    }
    void loaded() override { m_fdc.drive = m_s.disk & 3; m_fdc.side = m_s.side; m_fdc.disk = m_s.disk & 2 ? nullptr : &m_disk[m_s.disk & 1]; }
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;
    bool ready() override;

private:
    static constexpr int W = 304, H = 224;
    static constexpr double CLOCK = 14218000.0 / 16;
    struct Pia : PIA6821::Host {
        DragonCore* d; int n;
        Pia(DragonCore* c, int i) : d(c), n(i) {}
        bool hasInA() override { return true; }
        bool hasInB() override { return n == 1; }
        uint8_t inA() override { return n ? d->tapeIn() : d->keysIn(); }
        uint8_t inB() override { return d->m_big ? 0x04 : 0x00; }
        void outA(uint8_t v) override { if (n) d->dac(v); }
        void outB(uint8_t v, uint8_t ddr) override { if (n) { d->audioTo(d->m_s.now); d->m_s.pb = uint8_t(v | (~ddr & 4)); } }      // (bit 2 floats high: the 32 KB BASIC)
        void ca2(int v) override { if (n) { d->m_s.motor = uint8_t(v); } else { d->audioTo(d->m_s.now); d->m_s.mux = uint8_t((d->m_s.mux & 2) | v); } }
        void cb2(int v) override { d->audioTo(d->m_s.now); if (n) d->m_s.sound = uint8_t(v); else d->m_s.mux = uint8_t((d->m_s.mux & 1) | v << 1); }
        void irqA(int) override { d->irqs(); }
        void irqB(int) override { d->irqs(); }
    };
    static uint8_t rd(void* c, uint16_t a) { return static_cast<DragonCore*>(c)->read(a); }
    static void wr(void* c, uint16_t a, uint8_t d) { static_cast<DragonCore*>(c)->write(a, d); }
    uint8_t read(uint16_t a);
    void write(uint16_t a, uint8_t d);
    uint8_t keysIn();
    uint8_t tapeIn();
    void dac(uint8_t v);
    void irqs();
    void audioTo(uint64_t t);
    void line(int y);
    bool fromCas(const std::vector<uint8_t>& d);
    std::string diskCommand();
    bool fromDmk(const std::vector<uint8_t>& d, Wd1770Sectors::Disk& k) const;

    const bool m_big;
    int m_left = 0;
    M6809 m_cpu;
    Pia m_host[2];
    PIA6821 m_pia[2];
    Wd1770Sectors m_fdc;
    Wd1770Sectors::Disk m_disk[2];
    std::vector<uint8_t> m_head[2];                 // what stood before the sectors in the image
    uint8_t m_rom[2][0x4000] {};
    std::vector<uint8_t> m_dos, m_cart;
    std::vector<uint32_t> m_frame;
    std::string m_script;
    float m_stick[4] {};
    struct State {
        uint8_t ram[0x10000];
        uint16_t sam, shown;
        uint8_t mode, pb, mux, sound, motor, dac, disk, side, nmi, high;
        uint64_t now;
    } m_s {};
};
