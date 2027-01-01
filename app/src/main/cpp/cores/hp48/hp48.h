// PocketPlug - Hewlett-Packard HP 48SX (1990), HP 48GX (1993) and HP 49G (1999)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's hp/hp48.cpp, hp48_m.cpp and hp48_v.cpp (Antoine Mine; BSD-3-Clause): a Saturn at 2 or 4 MHz, 256 KB,
// 512 KB or 2 MB of ROM, 32, 128 or 512 KB of RAM, a display of 131 x 64 dots with six signs above it, memory cards.
//
// Media 0 = a program in the calculator's own form (HPHP48-x, HPHP49-x): it's put on the stack, a library is installed, anything
//   else is stored in a variable named after the file and the VAR menu is opened. 8 = the file its memory is kept in (read when it's
//   put in, written by mediaSave).
// Option 7: the time now, in seconds since 1 January 1970, local time; 8: 1 = a 128 KB memory card in port 1;
//   9: ON with the third menu key, which stops anything; 10: empties its memory.
// Keys: the matrix, line * 8 + bit as in MAME, 80 = ON.
#pragma once
#include "../../common/homecore.h"
#include "saturn.h"

class Hp48Core : public HomeCore, private saturn_device::Bus {
public:
    enum Kind { SX, GX, G49 };
    explicit Hp48Core(Kind k);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 64; }
    void keyEvent(int code, bool down) override { key(code, down); }
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int) override { }
    int mediaActivity() override { return m_s.io[0xc] & 8 && m_s.io[0xc] & 1 ? 4 : 0; }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_ram.data(), m_ram.size() }); }

protected:
    void blocks(Blocks& b) override;
    void loaded() override { map(); }
    void frame() override;
    void start() override { }
    bool press(char c, uint8_t* rows) override;
    bool ready() override;

private:
    static constexpr int W = 548, H = 300;
    uint8_t satFetch(uint32_t a) override { return read(a); }
    uint8_t satRead(uint32_t a) override { return read(a); }
    void satWrite(uint32_t a, uint8_t d) override;
    void satCrc(uint32_t a, uint8_t d) override { if (a - m_ioAt >= 0x40) m_s.crc = uint16_t((m_s.crc >> 4) ^ (((m_s.crc ^ d) & 0xf) * 0x1081)); }
    void satOut(uint32_t v) override;
    uint32_t satIn() override;
    void satReset() override;
    void satConfig(uint32_t v) override;
    void satUnconfig(uint32_t v) override;
    uint32_t satId() override;
    void satRsi() override { m_s.pressed = 0; }

    uint8_t read(uint32_t a);
    uint8_t ioRead(int r);
    void ioWrite(int r, uint8_t d);
    void bank(uint32_t a) { a &= 0x7e; if (m_s.bank != a) { m_s.bank = uint8_t(a); map(); } }
    void map();
    uint32_t reg(int r, int n) const { uint32_t v = 0; for (int i = n - 1; i >= 0; i--) v = v << 4 | m_s.io[r + i]; return v; }
    void slice();
    void empty();
    void draw();
    // in its memory: numbers of n digits, the lowest first
    uint32_t peek(uint32_t a, int n) { uint32_t v = 0; for (int i = n - 1; i >= 0; i--) v = v << 4 | read(a + uint32_t(i)); return v; }
    void poke(uint32_t a, uint32_t v, int n) { for (int i = 0; i < n; i++, v >>= 4) satWrite(a + uint32_t(i), v & 15); }
    bool push(const std::vector<uint8_t>& nibbles, std::string& error);
    bool store(std::string& error);
    void setClock();

    Kind m_kind;
    saturn_device m_cpu;
    std::vector<uint8_t> m_rom, m_ram, m_card;                  // a nibble in each byte
    std::vector<uint32_t> m_frame;
    uint8_t* m_page[256] {};                                    // where each 4096 nibbles are
    uint8_t m_none[4096] {};                                    // a port with nothing in it
    uint8_t m_can[256] {};                                      // 1 = written to, 2 = the bank switch
    uint32_t m_ioAt = 0x100000;
    float m_dots[64][131] {};
    std::vector<uint8_t> m_waiting; std::string m_name;         // a program that comes in as soon as the calculator has nothing to do
    int64_t m_clock = 0;                                        // seconds to set its clock to
    int m_still = 0;
    struct Module { uint8_t state; uint32_t base, mask; };      // state: 0 nothing, 1 its size, 2 also its place
    struct State {
        uint8_t io[64], bank, pressed, card; uint16_t out, crc; uint8_t timer1; uint32_t timer2; Module mod[5];
        uint32_t beat; uint64_t now; int32_t sendAt; uint8_t beep;
    } m_s {};
};
