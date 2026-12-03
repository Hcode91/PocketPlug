// Minimal stand-ins for the MAME pieces the u'nSP disassembler uses (PocketPlug tools only)
#pragma once
#include <cstdint>
#include <cstdio>
#include <ostream>
#include <string>
#include <vector>
typedef uint8_t u8; typedef uint16_t u16; typedef uint32_t u32; typedef int8_t s8; typedef int16_t s16; typedef int32_t s32;
typedef uint32_t offs_t;
namespace util {
template <typename... Args> void stream_format(std::ostream& s, const char* fmt, Args... args)
{
    char buf[512];
    std::snprintf(buf, sizeof buf, fmt, args...);
    s << buf;
}
inline void stream_format(std::ostream& s, const char* fmt) { s << fmt; }
class disasm_interface {
public:
    enum : u32 { SUPPORTED = 0x80000000, STEP_OVER = 0x20000000, STEP_OUT = 0x40000000, STEP_COND = 0x10000000, LENGTHMASK = 0xffff };
    class data_buffer {
    public:
        const std::vector<uint16_t>* mem = nullptr;
        u16 r16(offs_t pc) const { return pc < mem->size() ? (*mem)[pc] : 0; }
    };
    virtual ~disasm_interface() {}
    virtual u32 opcode_alignment() const = 0;
    virtual offs_t disassemble(std::ostream& stream, offs_t pc, const data_buffer& opcodes, const data_buffer& params) = 0;
};
}
using util::disasm_interface;
