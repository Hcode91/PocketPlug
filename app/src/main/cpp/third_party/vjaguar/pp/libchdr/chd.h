/* PocketPlug: compressed CD images aren't built into the Jaguar: every one is refused.
 * SPDX-License-Identifier: BSD-3-Clause */
#pragma once
#include <stdint.h>
#include <stddef.h>
typedef struct chd_file chd_file;
typedef enum { CHDERR_NONE, CHDERR_UNSUPPORTED_FORMAT } chd_error;
typedef struct { uint32_t hunkbytes, totalhunks, unitbytes, unitcount; uint64_t logicalbytes; } chd_header;
typedef struct core_file_callbacks { uint64_t (*fsize)(void*); size_t (*fread)(void*, size_t, size_t, void*); int (*fclose)(void*); int (*fseek)(void*, int64_t, int); } core_file_callbacks;
#define CHD_OPEN_READ 1
#define CHD_MAKE_TAG(a, b, c, d) (((a) << 24) | ((b) << 16) | ((c) << 8) | (d))
#define CHDMETATAG_WILDCARD 0
#define CDROM_TRACK_METADATA_TAG CHD_MAKE_TAG('C', 'H', 'T', 'R')
#define CDROM_TRACK_METADATA_FORMAT "TRACK:%d TYPE:%s SUBTYPE:%s FRAMES:%d"
#define CDROM_TRACK_METADATA2_TAG CHD_MAKE_TAG('C', 'H', 'T', '2')
#define CDROM_TRACK_METADATA2_FORMAT "TRACK:%d TYPE:%s SUBTYPE:%s FRAMES:%d PREGAP:%d PGTYPE:%s PGSUB:%s POSTGAP:%d"
static inline chd_error chd_open(const char* p, int m, chd_file* q, chd_file** o) { (void)p; (void)m; (void)q; *o = 0; return CHDERR_UNSUPPORTED_FORMAT; }
static inline chd_error chd_open_core_file_callbacks(const core_file_callbacks* c, void* u, int m, chd_file* q, chd_file** o) { (void)c; (void)u; (void)m; (void)q; *o = 0; return CHDERR_UNSUPPORTED_FORMAT; }
static inline void chd_close(chd_file* f) { (void)f; }
static inline const chd_header* chd_get_header(chd_file* f) { (void)f; return 0; }
static inline chd_error chd_read(chd_file* f, uint32_t h, void* b) { (void)f; (void)h; (void)b; return CHDERR_UNSUPPORTED_FORMAT; }
static inline const char* chd_error_string(chd_error e) { (void)e; return "not supported here"; }
static inline chd_error chd_get_metadata(chd_file* f, uint32_t t, uint32_t i, void* o, uint32_t n, uint32_t* l, uint32_t* r, uint8_t* g) { (void)f; (void)t; (void)i; (void)o; (void)n; (void)l; (void)r; (void)g; return CHDERR_UNSUPPORTED_FORMAT; }
