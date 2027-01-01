// PocketPlug: force-included into the Glk library and the interpreters, which then talk JSON over two
// pipes instead of stdin/stdout and end their thread instead of the process
#pragma once
#include <stdio.h>
#include <stdlib.h>
#ifdef __cplusplus
extern "C" {
#endif
extern FILE* pp_story_in;
extern FILE* pp_story_out;
int pp_story_printf(const char* format, ...) __attribute__((format(printf, 1, 2)));
void pp_story_exit(int code) __attribute__((noreturn));
#ifdef __cplusplus
}
#endif
#ifdef __ANDROID__ // timespec_get is new in Android 10
#include <time.h>
#ifndef TIME_UTC
#define TIME_UTC 1
#endif
#define timespec_get(t, base) (clock_gettime(CLOCK_REALTIME, t) ? 0 : (base))
#endif
#ifndef PP_STORY_HOST
#undef stdin
#undef stdout
#define stdin pp_story_in
#define stdout pp_story_out
#define printf pp_story_printf
#define exit pp_story_exit
#define main pp_story_main
#endif
