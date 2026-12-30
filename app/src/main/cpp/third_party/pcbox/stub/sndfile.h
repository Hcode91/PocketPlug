/* PocketPlug: CD images with separate sound files (.wav) aren't used here; the calls fail politely. */
#pragma once
#include <stdint.h>
typedef struct SNDFILE_tag SNDFILE; typedef int64_t sf_count_t;
typedef struct { sf_count_t frames; int samplerate, channels, format, sections, seekable; } SF_INFO;
typedef struct { sf_count_t (*get_filelen)(void*); sf_count_t (*seek)(sf_count_t,int,void*); sf_count_t (*read)(void*,sf_count_t,void*); sf_count_t (*write)(const void*,sf_count_t,void*); sf_count_t (*tell)(void*); } SF_VIRTUAL_IO;
#define SFM_READ 0x10
#define SF_FORMAT_PCM_16 2
#define SF_FORMAT_SUBMASK 0xffff
#define SF_FORMAT_TYPEMASK 0x0fff0000
#define SF_TRUE 1
#define SF_FALSE 0
static inline SNDFILE *sf_open(const char *p, int m, SF_INFO *i) { (void)p; (void)m; (void)i; return 0; }
static inline SNDFILE *sf_open_virtual(SF_VIRTUAL_IO *v, int m, SF_INFO *i, void *u) { (void)v; (void)m; (void)i; (void)u; return 0; }
static inline SNDFILE *sf_open_fd(int f, int m, SF_INFO *i, int c) { (void)f; (void)m; (void)i; (void)c; return 0; }
static inline int sf_close(SNDFILE *s) { (void)s; return 0; }
static inline const char *sf_strerror(SNDFILE *s) { (void)s; return "not supported"; }
static inline sf_count_t sf_seek(SNDFILE *s, sf_count_t n, int w) { (void)s; (void)n; (void)w; return -1; }
static inline sf_count_t sf_readf_short(SNDFILE *s, short *p, sf_count_t n) { (void)s; (void)p; (void)n; return 0; }
static inline sf_count_t sf_read_short(SNDFILE *s, short *p, sf_count_t n) { (void)s; (void)p; (void)n; return 0; }
static inline int sf_format_check(const SF_INFO *i) { (void)i; return 0; }
