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
//     line A N X0 Y0 X1 Y1  a one-row dot-matrix text line: its N character codes are at RAM address A, left to right, and
//                           new text scrolls in from the right. Drawn dark on light in a dot font
//     chars HEX text        what the character codes from HEX on are, one letter each ('_' = blank)
//     say JAPANESE English  a phrase of the line; longest first, and anything in no phrase is left out (codes given as
//                           plain digits and signs stay)
//
//     script P              the text printer of Kenshin Dragon Quest, its block round RAM address P: P-6 state (0 = nothing
//                           shown), P the message's address, P+2 how far on the page is, P+10.. x, y and P+13 line pitch
//     page HEX N W text     the page at that address: N lines of at most W letters in the original
//
//     tiles LO HI PITCH BASE C0 C1 R0 R1
//                           a text window of 16x16 tiles: the low and high bytes of the tile map at RAM addresses LO and HI,
//                           PITCH tiles a row; a letter's code is (tile - BASE) / 16. Columns C0-C1, rows R0-R1 of it
//     icon CODES            pictures of buttons: a row that has one is not text but labels, one after each picture
//     label CODES English   (codes are three hex digits each)
//     name X CODES English  a name that can stand at a *X_ in a talk
//     talk CODES English    a message, wherever its lines break; <X> in the English is the name that stood there
//
//     msg JAPANESE English  a message on one of the tile maps the core lists as its memory region "maps" (Dress Mania TV):
//                           '_' = blank, '\' = new line, '%' = the player's name; letters as in 'chars'
//     mark X0 Y0 X1 Y1 INKS [PAPER EDGE]
//                           a place for a drawn sign whose letters are exactly of one of the colours INKS (RRGGBB,RRGGBB);
//                           the English stands on a panel of its own, or on the sign's commonest colour
//     sign HEX text         what the shape of a sign's letters means
//     tile HEX              the address of the letters' tiles (nothing is looked up on maps with other pictures)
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

    // its letters, for cores that write English into the game's own pictures; z = 0 (large) to 6 (small)
    struct Fb { uint32_t* p; int w, h; };
    static int width(const std::string& s, int z);
    static int fit(const std::string& s, int w, int h, int most);
    static void draw(const Fb& f, const std::string& s, int z, int x, int y, uint32_t ink, int sx = 1, int sy = 1);
    static int size(int z);
    static int cap(int z);

private:
    struct Caption { int lines; std::vector<std::string> text; };
    struct Board { int x0, y0, x1, y1, l2, y2; std::vector<std::pair<int, int>> probes; uint32_t seen = 0; uint16_t addr = 0; };
    struct Slot { int x0, y0, x1, y1, size; };
    void caption(const Fb& f, Board& b, uint16_t addr);
    void word(const Fb& f, const Slot& s);
    void window(const Fb& f, const std::vector<MemRegion>& mem);
    void page(const Fb& f, const uint8_t* p);
    void textLine(const Fb& f, const uint8_t* codes);
    int m_pointer = -1;
    std::vector<Board> m_boards;
    std::vector<Slot> m_slots;
    std::unordered_map<uint16_t, Caption> m_captions;
    std::unordered_map<uint32_t, std::string> m_words;
    typedef std::vector<uint16_t> Codes;                              // in a talk, 0x8000 | letter is a name of that kind
    struct Talk { Codes codes; std::string text; };
    struct { int lo = -1, hi, pitch, base, c0, c1, r0, r1; } m_tiles;
    Codes m_icons;
    std::vector<std::pair<Codes, std::string>> m_labels;
    std::unordered_map<int, std::vector<std::pair<Codes, std::string>>> m_names;
    std::vector<Talk> m_talks;
    Codes m_talkWas; int m_talkHit = -1; std::string m_talkText;      // what the window said last time
    int match(const Codes& t, size_t i, const Codes& s, size_t j, std::string& got) const;
    void block(const Fb& f, const std::string& text, int x0, int y0, int x1, int y1, uint32_t ink, int lines, int pitch, bool centre = false, int most = 12);
    struct Mark { int x0, y0, x1, y1; std::vector<uint32_t> inks; int64_t paper = -1, edge = -1; std::vector<int> dots; int bx0, by0, bx1, by1; std::string text; };
    std::vector<Mark> m_marks;
    std::unordered_map<uint32_t, std::string> m_signs;
    void sign(const Fb& f, Mark& m);
    struct Msg { std::vector<Codes> lines; std::string text; };
    std::vector<Msg> m_msgs;
    std::unordered_map<int, std::vector<std::pair<int, int>>> m_msgBy; // message and line, by the line's first letter
    std::vector<uint32_t> m_msgTiles;
    struct Found { int msg, r, c, r1, c1; std::string name; };
    struct MapSeen { std::vector<uint16_t> cells; std::vector<Found> found; int still = 0; } m_maps[4];
    void maps(const Fb& f, const std::vector<MemRegion>& mem);
    std::unordered_map<std::string, int> m_code;                      // letter to its first code
    int row(const Codes& t, size_t i, const uint16_t* cells, int c, bool part, int& end, std::string& name) const;
    std::string romaji(const uint16_t* cells, int n) const;
    struct Page { int lines, wide; std::string text; };
    int m_script = -1;
    std::unordered_map<uint16_t, Page> m_pages;
    struct Line { int addr = -1, n = 0, x0, y0, x1, y1; } m_line;
    std::unordered_map<int, std::string> m_chars;                   // code to letter (UTF-8)
    std::vector<std::pair<std::vector<uint8_t>, std::string>> m_say; // phrase in codes, longest first
    std::vector<uint8_t> m_raw, m_was, m_said;                            // the line last time, and everything that scrolled in
    int m_still = 0;                                                 // pictures since it last changed
};
