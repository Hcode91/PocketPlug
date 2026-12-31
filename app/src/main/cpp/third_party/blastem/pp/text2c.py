# a text file as a C string
import sys
s = open(sys.argv[1], encoding="utf-8").read().splitlines()
q = lambda l: '"' + l.replace("\\", "\\\\").replace('"', '\\"') + '\\n"'
open(sys.argv[3], "w", encoding="utf-8").write("const char %s[] =\n%s;\n" % (sys.argv[2], "\n".join(q(l) for l in s)))
