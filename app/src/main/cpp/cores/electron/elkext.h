// PocketPlug - the Acorn Electron's tapes and Plus 3 disc drive
// SPDX-License-Identifier: GPL-2.0-or-later
//
// ElkTape: a cassette as a row of bits at 1200 baud (0, 1, 2 = nothing recorded), read from and
// written to UEF files (chunks after the format's public description).
// ElkFdc: the WD1770 as the Plus 3 wires it (control at &FCC0, registers at &FCC4-&FCC7, no
// interrupts), working on whole sectors of .ssd / .dsd (10 x 256) and ADFS (16 x 256) images.

#pragma once
#include <cstdint>
#include <string>
#include <vector>

class ElkTape {
public:
    bool load(const std::string& path, std::string& error);
    bool save(const std::string& path);
    void clear() { m_bits.clear(); m_start = 1; dirty = false; }
    bool empty() const { return m_bits.empty(); }
    size_t size() const { return m_bits.size(); }
    int bit(size_t i) const { return m_bits[i]; }
    void record(int b) { m_bits.push_back(uint8_t(b)); dirty = true; }
    void gap() { m_bits.insert(m_bits.end(), 600, 2); }
    // what starts its first file: 1 CHAIN"", 2 *RUN, 3 *EXEC""
    int start() const { return m_start; }
    bool dirty = false;
private:
    void findStart();
    std::vector<uint8_t> m_bits;
    int m_start = 1;
};

class ElkFdc {
public:
    bool insert(const std::string& path, std::string& error);
    void eject() { m_img.clear(); dirty = false; }
    bool save(const std::string& path);
    int boots() const;                     // what !BOOT is for: 0 nothing, 1 *LOAD, 2 *RUN, 3 *EXEC
    void reset();
    void control(uint8_t d) { m_s.ctrl = d; }
    uint8_t read(int r);
    void write(int r, uint8_t d);
    void tick(int cycles);                 // 2 MHz
    bool busyLight() const { return m_s.light > 0; }
    bool dirty = false;
    static constexpr size_t STATE = 1100;
    void save(std::vector<uint8_t>& out) const;
    void load(const uint8_t* p);
private:
    void command(uint8_t c);
    void done(uint8_t status);
    long offset(int track, int side, int sector) const;   // -1 = no such sector
    std::vector<uint8_t> m_img;
    int m_spt = 16, m_sides = 1, m_tracks = 80;
    bool m_adfs = true, m_seq = false;     // seq: sides one after the other (.adl discs alternate)
    struct S {
        uint8_t status, track, sector, data, cmd, ctrl, head, dirIn, typeI, side;
        int32_t wait, light, len, pos, phase;   // phase 0 idle, 1 end of a type I, 2 reading, 3 writing, 4 before data, 5 not found
        int32_t off;
        uint8_t buf[1024];
    } m_s = {};
};
