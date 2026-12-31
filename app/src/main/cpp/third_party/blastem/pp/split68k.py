# The generated 68000 is one function for each of 40,000 instructions, more than a compiler can hold in a few GB of memory.
# This puts them in PARTS files; the table of them and the main loop go in the last one.
import re, sys
src, stem, parts = sys.argv[1], sys.argv[2], int(sys.argv[3])
text = open(src).read()
sig = "(m68k_context *context, uint32_t target_cycle)\n{\n"
head = '#include "m68k.h"\n#include "util.h"\n#include <stdlib.h>\n'
start = text.index("static impl_fun impl_main[65536];\n") + len("static impl_fun impl_main[65536];\n")
table = text.index("static impl_fun impl_main[65536] = {")
funs = text[start:table].split("\nstatic void ")
funs[0] = funs[0].replace("static void ", "", 1)
names = [f[:f.index("(")].strip() for f in funs]
assert len(names) > 30000 and all(re.fullmatch(r"\w+", n) for n in names)
decl = "typedef void (*impl_fun)(m68k_context *context, uint32_t target_cycle);\n"
hidden = '__attribute__((visibility("hidden"))) void '
size = (len(funs) + parts - 1) // parts
for p in range(parts):
    with open("%s_%d.c" % (stem, p), "w") as f:
        f.write(head + '#include "m68k_util.h"\n' + decl)
        for body in funs[p * size:(p + 1) * size]: f.write(hidden + body + "\n")
with open(stem + "_main.c", "w") as f:
    f.write(head + '#include "m68k_util.c"\n' + decl)
    for d in ("divu", "divs"): f.write(hidden + "m68k_%s_(m68k_context *context, uint32_t dividend_reg, uint32_t divisor) { %s(context, dividend_reg, divisor); }\n" % (d, d))
    for n in names: f.write("extern " + hidden + n + "(m68k_context *context, uint32_t target_cycle);\n")
    f.write(text[table:])
