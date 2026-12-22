// PocketPlug - English over a game's own text, drawn into the picture (nothing in the ROM changes)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// A translation file (assets/translations/<machine>.txt) has one entry per line, '#' starts a comment:
//
//     pointer A             the RAM address of a 16-bit pointer to the caption being shown
//     board X0 Y0 X1 Y1 L2 Y2  X,Y X,Y ...
//                           a caption board: its first text line is Y0..Y1, the second L2..Y2; the points must all have
//                           the board's plain colour, or the board isn't on screen
//     at HEX N text         the caption at that address, N lines long in the original; '/' splits the English
//     slot X0 Y0 X1 Y1 [S]  a place where a word drawn as a picture can stand (S: largest letter size)
//     word HEX text         what a word's shape (a hash of its ink) means
//
// Words are recognised by their shape, from the contrast with the ground, so fades and highlights don't matter.

#pragma once
#include <cstdint>
#include <string>
#include <unordered_map>
#include <vector>
#include "../core_api.h"

class Translator {
public:
    bool parse(const std::string& text, std::string& error);
    void apply(uint32_t* fb, int w, int h, const std::vector<MemRegion>& mem);

private:
    struct Caption { int lines; std::vector<std::string> text; };
    struct Board { int x0, y0, x1, y1, l2, y2; std::vector<std::pair<int, int>> probes; uint32_t seen = 0; uint16_t addr = 0; };
    struct Slot { int x0, y0, x1, y1, size; };
    struct Fb { uint32_t* p; int w, h; };
    void caption(const Fb& f, Board& b, uint16_t addr);
    void word(const Fb& f, const Slot& s);
    static int width(const std::string& s, int size);
    static int fit(const std::string& s, int w, int h, int most);
    static void draw(const Fb& f, const std::string& s, int size, int x, int y, uint32_t ink);
    int m_pointer = -1;
    std::vector<Board> m_boards;
    std::vector<Slot> m_slots;
    std::unordered_map<uint16_t, Caption> m_captions;
    std::unordered_map<uint32_t, std::string> m_words;
};
