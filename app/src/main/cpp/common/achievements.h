// PocketPlug - achievements: rules over a machine's memory, checked once per frame
// SPDX-License-Identifier: GPL-2.0-or-later
//
// A rules file has one achievement per line:
//
//     id | title | description | xp | rule
//
// '#' starts a comment line. A rule is one or more alternatives joined by "||",
// each a list of conditions joined by "&&", optionally followed by "@N": the
// alternative has to hold for N frames in a row.
//
// A condition is  value OP value  with OP one of == != < <= > >=, where a value is
// a number (decimal or 0x hex) or a memory read:
//
//     u8[a] u16[a] u16be[a] u32[a]       little / big-endian integers
//     bcd[a] bcd16[a] bcd16be[a]         packed BCD bytes as decimal
//     nib[a]                             the low nibble (4-bit CPUs keep one nibble per byte)
//     dig[a,b,c]                         decimal digits from the low nibbles, most significant first
//     frames                             frames since the machine started or was reset
//
// A read may name a region (u8:vram[0x10]; the first region is the default), be
// masked (u8[0x10]&0x80) and be taken from the previous frame (prev.u8[0x10]).
//
// An achievement only unlocks after its rule has been false at least once since
// the machine started, so garbage in memory at power-on or a loaded state can't
// unlock it straight away.

#pragma once
#include <cstdint>
#include <cstddef>
#include <string>
#include <vector>
#include "../core_api.h"

class Achievements {
public:
    struct Def { std::string id, title, desc; int xp = 0; };

    // Returns false and an error naming the line on a bad file.
    bool parse(const std::string& text, std::string& error);
    const std::vector<Def>& defs() const { return m_defs; }

    // Already unlocked ones are never reported again.
    void setUnlocked(const std::string& id);
    void reset();          // the machine was reset: frames restart, rules re-arm
    // Checks every rule against memory; returns the indices that unlocked this frame.
    std::vector<int> check(const std::vector<MemRegion>& mem);

private:
    struct Term {
        enum Kind { NUM, FRAMES, U8, U16, U16BE, U32, BCD, BCD16, BCD16BE, NIB, DIG } kind = NUM;
        int64_t num = 0;
        int region = 0;
        std::string regionName;
        std::vector<uint32_t> addr;
        uint32_t mask = 0xffffffffu;
        bool prev = false;
        int64_t last = 0;
        bool haveLast = false;
    };
    struct Cond { Term a, b; int op = 0; };
    struct Alt { std::vector<Cond> conds; int hold = 1; int run = 0; };
    struct Rule { std::vector<Alt> alts; bool armed = false, done = false; };

    bool parseRule(const std::string& s, Rule& r, std::string& err);
    bool parseTerm(std::string s, Term& t, std::string& err);
    int64_t read(Term& t, const std::vector<MemRegion>& mem);

    std::vector<Def> m_defs;
    std::vector<Rule> m_rules;
    uint64_t m_frames = 0;
};
