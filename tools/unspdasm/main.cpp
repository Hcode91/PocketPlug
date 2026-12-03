// unspdasm: disassembles u'nSP code from a file of little-endian 16-bit words.
//   unspdasm <file> <base word address (hex)> <start (hex)> <end (hex)> [iso: 10 / 12 / 20]
// Built from MAME's unspdasm*.cpp (Segher Boessenkool, David Haywood; GPL-2.0+).
#include "emu.h"
#include "unspdasm.h"
#include <fstream>
#include <iostream>
#include <sstream>
#include <cstdlib>
int main(int argc, char** argv)
{
    if (argc < 5) { std::cerr << "usage: unspdasm file base start end [iso]\n"; return 1; }
    std::ifstream in(argv[1], std::ios::binary);
    std::vector<char> bytes((std::istreambuf_iterator<char>(in)), {});
    uint32_t base = strtoul(argv[2], 0, 16), start = strtoul(argv[3], 0, 16), end = strtoul(argv[4], 0, 16);
    int iso = argc > 5 ? atoi(argv[5]) : 20;
    std::vector<uint16_t> mem(std::max<uint32_t>(end + 4, base + bytes.size() / 2), 0);
    for (size_t i = 0; i + 1 < bytes.size(); i += 2) mem[base + i / 2] = uint16_t(uint8_t(bytes[i]) | uint8_t(bytes[i + 1]) << 8);
    unsp_disassembler d10; unsp_12_disassembler d12; unsp_20_disassembler d20;
    unsp_disassembler* d = iso == 10 ? &d10 : iso == 12 ? (unsp_disassembler*)&d12 : (unsp_disassembler*)&d20;
    util::disasm_interface::data_buffer buf; buf.mem = &mem;
    for (uint32_t pc = start; pc < end;) {
        std::ostringstream s;
        uint32_t r = d->disassemble(s, pc, buf, buf);
        uint32_t len = r & 0xffff; if (!len) len = 1;
        printf("%06x: ", pc);
        for (uint32_t k = 0; k < 3; k++) printf(k < len ? "%04x " : "     ", mem[pc + k]);
        printf(" %s\n", s.str().c_str());
        pc += len;
    }
    return 0;
}
