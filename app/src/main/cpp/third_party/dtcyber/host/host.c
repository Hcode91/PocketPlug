/* PocketPlug: what DtCyber runs on instead of a desktop.
   SPDX-License-Identifier: GPL-3.0-only

   The system's folder:
     base/DQ10.pz ...  the disks as imported: 64 KB pieces, each deflated, never changed again
     DQ10.ovl ...      changed pieces, 64 KB each
     state/DQ10.idx    which piece of the disk is where in the .ovl; state/persistence: the memory that goes with it
     ds.tap            the deadstart tape
     status            where starting up has got to, for the app

   What a session changes goes to unused places of the .ovl files, and state/ is replaced as a whole when the
   system is stopped. If the app is killed instead, the next start finds everything as it was at the last stop. */

#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#include "host.h"
#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <pthread.h>
#include <signal.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <time.h>
#include <unistd.h>
#include <zlib.h>

#define PIECE 65536
#define CACHE 24
#define NONE  0xffffffffu
#define DISKS 16

/* ---- disks ---- */

typedef struct { uint8_t off[8], len[4]; } Entry;
typedef struct
    {
    char     name[16];
    int      base, ovl;
    uint32_t count;
    Entry    *table;
    uint32_t *kept;      /* the .ovl place of each piece at the last stop */
    uint32_t *now;       /* and in this session */
    uint8_t  *used;      /* places that hold something kept */
    uint32_t places, next;
    int64_t  pos;
    uint8_t  *cache;
    uint32_t cached[CACHE], age[CACHE], clock;
    } Disk;

static Disk *disks[DISKS];
static int  diskCount;

static int64_t le(const uint8_t *p, int n) { int64_t v = 0; for (int i = n - 1; i >= 0; i--) v = v << 8 | p[i]; return v; }

/* a piece as it is in the imported disk */
static uint8_t *basePiece(Disk *d, uint32_t n)
    {
    int s = 0;
    for (int i = 0; i < CACHE; i++)
        {
        if (d->cached[i] == n) { d->age[i] = ++d->clock; return d->cache + i * PIECE; }
        if (d->age[i] < d->age[s]) s = i;
        }
    uint8_t  *p  = d->cache + s * PIECE;
    int64_t  off = le(d->table[n].off, 8);
    uint32_t len = (uint32_t)le(d->table[n].len, 4);
    d->cached[s] = NONE;
    memset(p, 0, PIECE);
    if (len)
        {
        static uint8_t in[PIECE + 1024];
        uLongf out = PIECE;
        if (len > sizeof in || pread(d->base, in, len, off) != (ssize_t)len || uncompress(p, &out, in, len) != Z_OK)
            fprintf(stderr, "(host) %s: piece %u can't be read\n", d->name, n);
        }
    d->cached[s] = n;
    d->age[s]    = ++d->clock;
    return p;
    }

static uint32_t freePlace(Disk *d)
    {
    while (d->next < d->places && d->used[d->next]) d->next++;
    if (d->next >= d->places)
        {
        uint32_t more = d->places + 256;
        d->used = realloc(d->used, more);
        memset(d->used + d->places, 0, 256);
        d->places = more;
        }
    d->used[d->next] = 1;
    return d->next++;
    }

static ssize_t diskRead(Disk *d, char *buf, size_t size)
    {
    size_t done = 0;
    while (done < size)
        {
        uint32_t n = (uint32_t)(d->pos / PIECE), o = (uint32_t)(d->pos % PIECE), k = PIECE - o;
        if (n >= d->count) break;
        if (k > size - done) k = (uint32_t)(size - done);
        if (d->now[n] == NONE) memcpy(buf + done, basePiece(d, n) + o, k);
        else if (pread(d->ovl, buf + done, k, (int64_t)d->now[n] * PIECE + o) != (ssize_t)k) { errno = EIO; return -1; }
        done += k; d->pos += k;
        }
    return (ssize_t)done;
    }

static ssize_t diskWrite(Disk *d, const char *buf, size_t size)
    {
    size_t done = 0;
    while (done < size)
        {
        uint32_t n = (uint32_t)(d->pos / PIECE), o = (uint32_t)(d->pos % PIECE), k = PIECE - o;
        if (n >= d->count) break;
        if (k > size - done) k = (uint32_t)(size - done);
        if (d->now[n] == d->kept[n])
            {
            /* first change of this piece in this session: it moves to a place of its own */
            static uint8_t copy[PIECE];
            uint32_t to = freePlace(d);
            if (d->now[n] == NONE) memcpy(copy, basePiece(d, n), PIECE);
            else if (pread(d->ovl, copy, PIECE, (int64_t)d->now[n] * PIECE) != PIECE) { errno = EIO; return 0; }
            memcpy(copy + o, buf + done, k);
            if (pwrite(d->ovl, copy, PIECE, (int64_t)to * PIECE) != PIECE) return 0;
            d->now[n] = to;
            }
        else if (pwrite(d->ovl, buf + done, k, (int64_t)d->now[n] * PIECE + o) != (ssize_t)k) return 0;
        done += k; d->pos += k;
        }
    return (ssize_t)done;
    }

static int64_t diskSeek(Disk *d, int64_t off, int whence)
    {
    int64_t p = whence == SEEK_SET ? off : whence == SEEK_CUR ? d->pos + off : (int64_t)d->count * PIECE + off;
    if (p < 0) { errno = EINVAL; return -1; }
    return d->pos = p;
    }

#if defined(__ANDROID__)
static int    ckRead(void *c, char *b, int n) { return (int)diskRead(c, b, (size_t)n); }
static int    ckWrite(void *c, const char *b, int n) { return (int)diskWrite(c, b, (size_t)n); }
static fpos_t ckSeek(void *c, fpos_t o, int w) { return (fpos_t)diskSeek(c, (int64_t)o, w); }
static int    ckClose(void *c) { (void)c; return 0; }
static FILE   *cookie(Disk *d) { return funopen(d, ckRead, ckWrite, ckSeek, ckClose); }
#else
static ssize_t ckRead(void *c, char *b, size_t n) { return diskRead(c, b, n); }
static ssize_t ckWrite(void *c, const char *b, size_t n) { return diskWrite(c, b, n); }
static int     ckSeek(void *c, off64_t *o, int w) { int64_t p = diskSeek(c, *o, w); if (p < 0) return -1; *o = p; return 0; }
static FILE    *cookie(Disk *d) { cookie_io_functions_t f = { ckRead, ckWrite, ckSeek, NULL }; return fopencookie(d, "r+", f); }
#endif

FILE *hostDiskOpen(const char *name)
    {
    char path[64];
    if (diskCount >= DISKS || strlen(name) > 12) return NULL;
    Disk *d = calloc(1, sizeof(Disk));
    strcpy(d->name, name);
    snprintf(path, sizeof path, "base/%s.pz", name);
    d->base = open(path, O_RDONLY | O_CLOEXEC);
    snprintf(path, sizeof path, "%s.ovl", name);
    d->ovl = open(path, O_RDWR | O_CREAT | O_CLOEXEC, 0600);
    uint8_t end[16];
    int64_t size = d->base < 0 ? -1 : lseek(d->base, 0, SEEK_END);
    if (d->ovl < 0 || size < 16 || pread(d->base, end, 16, size - 16) != 16 || memcmp(end + 12, "PPZ1", 4) != 0) return NULL;
    d->count = (uint32_t)le(end, 4);
    int64_t at = le(end + 4, 8), bytes = (int64_t)d->count * (int64_t)sizeof(Entry);
    if (d->count == 0 || d->count > 200000 || at < 0 || at + bytes + 16 != size) return NULL;
    d->table = malloc((size_t)bytes);
    if (pread(d->base, d->table, (size_t)bytes, at) != bytes) return NULL;
    d->kept  = malloc(d->count * 4);
    d->now   = malloc(d->count * 4);
    memset(d->kept, 0xff, d->count * 4);
    snprintf(path, sizeof path, "state/%s.idx", name);
    FILE *f = fopen(path, "rb");
    if (f)
        {
        if (fread(d->kept, 4, d->count, f) != d->count) memset(d->kept, 0xff, d->count * 4);
        fclose(f);
        }
    memcpy(d->now, d->kept, d->count * 4);
    for (uint32_t i = 0; i < d->count; i++) if (d->kept[i] != NONE && d->kept[i] >= d->places) d->places = d->kept[i] + 1;
    d->used = calloc(d->places + 1, 1);
    for (uint32_t i = 0; i < d->count; i++) if (d->kept[i] != NONE) d->used[d->kept[i]] = 1;
    d->cache = malloc(CACHE * PIECE);
    memset(d->cached, 0xff, sizeof d->cached);
    FILE *c = cookie(d);
    if (!c) return NULL;
    setvbuf(c, NULL, _IONBF, 0);
    disks[diskCount++] = d;
    return c;
    }

/* ---- files ---- */

static int copyFile(const char *from, const char *to)
    {
    char buf[32768]; size_t n; int ok = 1;
    FILE *a = fopen(from, "rb"), *b = a ? fopen(to, "wb") : NULL;
    if (!b) { if (a) fclose(a); return 0; }
    while ((n = fread(buf, 1, sizeof buf, a)) > 0) if (fwrite(buf, 1, n, b) != n) ok = 0;
    fclose(a);
    fflush(b); fsync(fileno(b));
    if (fclose(b) != 0) ok = 0;
    return ok;
    }

/* what is in from (files only) into to, which is made */
static int copyFolder(const char *from, const char *to)
    {
    char a[600], b[600]; struct dirent *e; int ok = 1;
    mkdir(to, 0700);
    DIR *d = opendir(from);
    if (!d) return 0;
    while ((e = readdir(d)))
        {
        if (e->d_name[0] == '.') continue;
        snprintf(a, sizeof a, "%s/%s", from, e->d_name); snprintf(b, sizeof b, "%s/%s", to, e->d_name);
        if (!copyFile(a, b)) ok = 0;
        }
    closedir(d);
    return ok;
    }

/* one of this file's own folders: files, and folders of files */
static void clearFolder(const char *dir)
    {
    char p[600]; struct dirent *e; struct stat s;
    DIR *d = opendir(dir);
    if (!d) return;
    while ((e = readdir(d)))
        {
        if (strcmp(e->d_name, ".") == 0 || strcmp(e->d_name, "..") == 0) continue;
        snprintf(p, sizeof p, "%s/%s", dir, e->d_name);
        if (lstat(p, &s) == 0 && S_ISDIR(s.st_mode)) clearFolder(p); else unlink(p);
        }
    closedir(d);
    rmdir(dir);
    }

static void status(const char *s)
    {
    FILE *f = fopen("status.new", "w");
    if (!f) return;
    fputs(s, f); fclose(f);
    rename("status.new", "status");
    }

/* DtCyber has written its memory to work/ and is about to end */
void hostFinish(void)
    {
    char path[64]; int ok = 1;
    clearFolder("state.new");
    mkdir("state.new", 0700);
    for (int i = 0; i < diskCount; i++)
        {
        Disk *d = disks[i];
        fsync(d->ovl);
        snprintf(path, sizeof path, "state.new/%s.idx", d->name);
        FILE *f = fopen(path, "wb");
        if (!f || fwrite(d->now, 4, d->count, f) != d->count) ok = 0;
        if (f) { fflush(f); fsync(fileno(f)); if (fclose(f) != 0) ok = 0; }
        }
    if (!copyFolder("work", "state.new/persistence")) ok = 0;
    if (ok)
        {
        clearFolder("state.old");
        rename("state", "state.old");
        if (rename("state.new", "state") == 0) clearFolder("state.old"); else rename("state.old", "state");
        }
    status(ok ? "stopped" : "error The phone is out of space: this session wasn't kept");
    _exit(0);
    }

/* ---- the operator's console: nobody looks at it, but it tells how far things are ---- */

static uint8_t font;
static int     cx, cy, stage;
static char    scr[2][64][72];
static time_t  lastLook, began;
static int     keys = -1;

static void type(const char *s) { if (keys >= 0 && write(keys, s, strlen(s)) < 0) keys = -1; }

static int shows(const char *s)
    {
    for (int k = 0; k < 2; k++) for (int r = 0; r < 64; r++) if (memmem(scr[k][r], 72, s, strlen(s))) return 1;
    return 0;
    }

static void look(void)
    {
    time_t t = time(NULL);
    if (t == lastLook) return;
    lastLook = t;
    char line[80];
    if (stage == 0 && shows("NETWORK CONNECTED")) { stage = 1; type("enter_keys CYBIS.\n"); }
    else if (stage == 1 && shows("TERMINALS ACTIVE")) { stage = 2; status("ready"); }
    if (stage < 2)
        {
        if (shows("ERROR ON SYSTEM DEVICE")) status("error The mainframe can't read its system disk");
        else { snprintf(line, sizeof line, "starting %d %ld", stage, (long)(t - began)); status(line); }
        }
    memset(scr, ' ', sizeof scr);
    }

void windowInit(void) { memset(scr, ' ', sizeof scr); }
void windowSetFont(uint8_t f) { font = f; }
void windowSetX(uint16_t x) { cx = x; }
void windowSetY(uint16_t y) { cy = 0777 - y; }
void windowQueue(uint8_t ch)
    {
    int s = cx >= 512, r = cy / 8, c = (cx & 511) / 8;
    if (ch && r >= 0 && r < 64 && c < 72) scr[s][r][c] = (char)ch;
    cx += font;
    look();
    }
void windowTerminate(void) {}

/* ---- start and stop ---- */

static const char config[] =
    "[cyber]\n"
    "model=CYBER865\ndeadstart=deadstart\nequipment=equipment\nnpuConnections=npu\noperator=operator\n"
    "clock=0\ncpus=1\nmemory=4000000\nesmbanks=16\npps=24\nosType=NOS\nidle=on\nipAddress=127.0.0.1\npersistDir=work\n"
    "[equipment]\n"
    "DD885,0,0,01,DQ10\nDD885,0,1,01,DQ11\nDD885,0,0,02,DQ12\nDD885,0,1,02,DQ13\nDD844,0,0,11,*\n"
    "DD885,0,0,03,DQ20_BINARY\nDD885,0,0,04,DQ21_CYB0\nDD885,0,1,03,DQ22_CYB1\n"
    "DD885,0,1,04,DQ23_PUB0\nDD885,0,2,03,DQ24_PUB1\nDD885,0,2,04,DQ25_UOL\n"
    "MDI,7,0,05\nCO6612,0,0,10\nCR3447,4,0,12\nLP512,5,0,12,3555\nCP3446,6,0,12\n"
    "MT679,0,0,13,ds.tap\nMT679,0,1,13\nMT679,0,2,13\nMT679,0,3,13\nTPM,0,0,15\n"
    "MT5744,0,0,23,localhost:4400/M0P0D0\nMT5744,0,1,23,localhost:4400/M0P0D1\n"
    "MT5744,0,2,23,localhost:4400/M0P0D2\nMT5744,0,3,23,localhost:4400/M0P0D3\nDDP,0,0,20\n"
    "[npu]\n"
    "hostID=NCCM01\ncouplerNode=1\nnpuNode=2\ncdcnetNode=255\n"
    "cdcnetPrivilegedTcpPortOffset=17600\ncdcnetPrivilegedUdpPortOffset=17600\n"
    "terminals=%d,0x14,16,pterm\n"
    "[operator]\n"
    "enter_keys #2000#\nenter_keys #5000#%%year%%%%mon%%%%day%%\nenter_keys #3000#%%hour%%%%min%%%%sec%%\n"
    "[deadstart]\n"
    "0000\n0000\n0000\n7553\n7713\n0120\n7413\n7113\n7301\n0000\n0001\n0000\n";

void hostStop(void) { type("shutdown\n"); }

int hostRun(const char *dir, int port)
    {
    int p[2]; struct stat s;
    if (chdir(dir) != 0) return 1;
    began = time(NULL);
    status("starting 0 0");
    /* a stop that was cut short between its two renames */
    if (stat("state", &s) != 0 && (stat("state.new", &s) != 0 || stat("state.old", &s) == 0)) rename("state.old", "state");
    clearFolder("state.new"); clearFolder("state.old"); clearFolder("work");
    if (!copyFolder("state/persistence", "work")) { status("error The system's files are incomplete: import it again"); return 1; }
    unlink("LP5xx_C12_E5"); unlink("CP3446_C12_E6");
    FILE *f = fopen("cyber.ini", "w");
    if (!f) return 1;
    fprintf(f, config, port);
    fclose(f);
    f = fopen("cyber.ovl", "w"); if (f) fclose(f);
    if (pipe(p) != 0) return 1;
    dup2(p[0], 0); close(p[0]); keys = p[1];
    int log = open("host.log", O_WRONLY | O_CREAT | O_TRUNC, 0600);
    if (log >= 0) { dup2(log, 1); dup2(log, 2); close(log); }
    setvbuf(stdout, NULL, _IOLBF, 0);
    char *argv[] = { "dtcyber", "cyber", "cyber.ini", NULL };
    return dtcyberMain(3, argv);
    }
