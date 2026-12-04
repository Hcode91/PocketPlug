// PocketPlug: AppleWin's ROM resources come from the user's ROM files, filled in by the
// PocketPlug core before the machine starts (upstream compiles them into the program)
#pragma once
#include <cstdint>
#include <map>
#include <utility>

namespace apple2roms
{
    extern std::map<uint32_t, std::pair<const unsigned char *, unsigned int>> data;
}
