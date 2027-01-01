// PocketPlug - Galaksija (1983), the build-it-yourself computer of the Yugoslav magazine of the same name
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's sfrj/galaxy.cpp and formats/gtp_cas.cpp (Krzysztof Strzecha, Miodrag Milanovic; BSD-3-Clause):
//   Z80 at 3.072 MHz that draws the picture itself by running through the letters while an interrupt lasts, 54 KB at most,
//   tapes, and sound through the tape output.
//
// Media, options and lights: see common/homecore.h. Tapes are .gtp or .wav, memory pictures .gal. Option 7: 1 = the letters
//   of Elektronika inzenjering.
// Keys: line * 8 + bit as in MAME (0x35 = SHIFT, 0x30 = ENTER).
// Inputs: left, right, up, down, fire (SPACE) in bits 0-4.
#pragma once
#include "../../common/homecore.h"
#include "../../common/screentext.h"
#include "../../common/z80/z80.h"

class GalaksijaCore : public HomeCore {
public:
    GalaksijaCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 50; }
    void keyEvent(int code, bool down) override { if (code < 64) key(code, down); }
    void setOption(int id, int value) override { if (id == 7) m_other = value & 1; else HomeCore::setOption(id, value); }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool translate(const std::string* text, std::string& error) override { m_english = text && m_text.parse(*text, error); return true; }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }

    uint8_t read(uint16_t a);
    void write(uint16_t a, uint8_t d);

protected:
    void blocks(Blocks& b) override { b.push_back({ &m_cpu, sizeof(m_cpu) }); b.push_back({ &m_s, sizeof(m_s) }); }
    void loaded() override;
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;

private:
    static constexpr int W = 288, H = 208;
    static constexpr double CLOCK = 3072000;
    bool fromGtp(const std::vector<uint8_t>& d);
    void audioTo(uint64_t t);
    void column();

    z80 m_cpu {};
    uint8_t m_rom[0x2000] {}, m_font[2][0x800] {};
    int m_other = 0;
    bool m_english = false;
    ScreenText m_text;
    uint8_t m_letters[512] {};
    std::vector<uint32_t> m_frame;
    std::vector<uint8_t> m_picture;
    struct State {
        uint8_t ram[0xd800];
        uint8_t latch, first, drawing, drawn, base;
        uint16_t at; uint32_t count; uint64_t next;
    } m_s {};
};
