// PocketPlug: runs a Glk program on the calling thread, talking RemGlk's JSON over two file descriptors. Once per process:
// the interpreters keep their state in globals.
#define PP_STORY_HOST
#include "pp_story.h"
#include <setjmp.h>
#include <stdarg.h>
#include <unistd.h>

FILE* pp_story_in;
FILE* pp_story_out;
static jmp_buf s_end;
int pp_story_main(int argc, char* argv[]);

int pp_story_printf(const char* format, ...)
{
    va_list v;
    va_start(v, format);
    int n = vfprintf(pp_story_out, format, v);
    va_end(v);
    return n;
}
void pp_story_exit(int code) { longjmp(s_end, code + 1); }

#define PP_JOIN2(a, b, c) a##b##c
#define PP_JOIN(a, b, c) PP_JOIN2(a, b, c)
__attribute__((visibility("default"))) int PP_JOIN(pp_, PP_STORY_NAME, _api)(int argc, char** argv, int in, int out)
{
    if (!(pp_story_in = fdopen(in, "r")) || !(pp_story_out = fdopen(out, "w"))) return -1;
    int r = setjmp(s_end);
    if (!r) r = pp_story_main(argc, argv) + 1;
    fflush(pp_story_out);
    fclose(pp_story_out); // tells the reader that it's over
    return r - 1;
}
