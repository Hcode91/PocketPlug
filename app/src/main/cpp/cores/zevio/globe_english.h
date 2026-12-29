// PocketPlug - English for the Epoch TV Globe
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Rewrites the player's own copy of the flash chip in memory (never the file): titles and facts on the pages, the names on the
// maps, the menus, and the strings of the program once it has been loaded. What to write is in assets/translations/eptvglob.txt:
//
//   K                                   open the packages of files (first)
//   D style ink outline size align width     a way to draw text: colours RRGGBB, outline "-" for none; align l c r; width "n" as the text needs, "k" as the picture was
//   M style file text                   a picture that is only text ("#1a2b" = a file known by its hash)
//   B file size top bottom ink text     a button, drawn again in the same size
//   E file F x y w h sx sy ; T x y w h size align ink text ; ...     part of a picture: fill with the colour at sx sy, write text ("/" = new line);
//                                       O = T with a white edge, P x y w h from period = repeat the columns at "from"
//   X file tag=text|tag=text ...        a page: the text between <tag> and </tag>
//   W address bytes                     the program is in RAM when these bytes are there
//   R address room text                 a string of the program
//   S address room text                 a string of a help panel (they have a small set of letters of their own)

#pragma once
#include <cstdint>
#include <string>
#include <vector>

struct GlobeEnglish {
    struct Str { uint32_t at; uint32_t room; std::string text; };
    uint32_t signAt = 0;
    std::vector<uint8_t> sign;
    std::vector<Str> strings;
    int missing = 0;                      // files the text names that the flash doesn't have

    // raw = 2112-byte pages (2048 + 64); false if the text can't be read or the flash isn't the one it was made for
    bool apply(uint8_t* raw, size_t size, const std::string& text, std::string& error);
    // the program's strings, once; true when written
    bool applyRam(uint8_t* ram, size_t size) const;

private:
    std::vector<uint8_t> m_panels;
};
