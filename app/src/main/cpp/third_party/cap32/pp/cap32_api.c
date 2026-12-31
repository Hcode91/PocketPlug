/* PocketPlug's own front to Caprice32: the libretro functions PocketPlug calls, and what those have no way for.
 * Caprice32's own files are the emulator; everything it asks of the outside is here. SPDX-License-Identifier: GPL-2.0-or-later */
#include <ctype.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include "libretro-core.h"
#include "pp_retro.h"
#include "pp_roms.h"
#include "retro_utils.h"
#include "cap32.h"
#include "slots.h"
#include "cart.h"
#include "tape.h"

#define API __attribute__((visibility("default")))
enum { W = 768, H = 272, SPARE = 64, RATE = 44100, FPS = 50 };

/* the user's own ROMs, handed over before anything starts */
uint8_t OS464_BASIC10[32768], OS664_BASIC664[32768], OS_BASIC11[32768], AMSDOS[16384];
int pp_ddi;

computer_cfg_t retro_computer_cfg = { CPC_MODEL_6128, 128, 0, true, false };
retro_video_t retro_video = { 1, 250 };
int emu_status;
uint8_t bit_values[8] = { 1, 2, 4, 8, 16, 32, 64, 128 };
char diskA_name[RETRO_PATH_MAX], diskB_name[RETRO_PATH_MAX], savdif_name[RETRO_PATH_MAX + 16], cart_name[RETRO_PATH_MAX];

extern t_CPC CPC;
extern t_FDC FDC;
extern t_GateArray GateArray;
extern t_drive driveA, driveB, driveSAV;
extern uint8_t keyboard_matrix[16];
extern uint8_t* pbRAM;
extern int attach_disk(char*, int), detach_disk(int), cart_start(char*), capmain(int, char**), video_set_palette(void);
extern void retro_loop(void), doCleanUp(void), emu_reset(void), Tape_Rewind(void);

static retro_environment_t s_env;
static retro_video_refresh_t s_video;
static retro_audio_sample_batch_t s_audio;
static uint32_t* s_picture;                 /* with room above and below, should a program push the beam about */
static uint8_t s_keys[10];
static bool s_quiet;
static char s_folder[RETRO_PATH_MAX];

/* ---- what the emulator asks for ---- */
int retro_getStyle(void) { return 4; }
int retro_getGfxBpp(void) { return 32; }
int retro_getGfxBps(void) { return W; }
int retro_getAudioBuffer(void) { return RATE / FPS * AUDIO_BYTES * AUDIO_CHANNELS * 2; }
uint32_t* retro_getScreenPtr(void) { return s_picture + SPARE * W; }
void retro_message(const char* text) { (void)text; }
void* retro_malloc(size_t n) { return malloc(n); }
void retro_free(void* p) { free(p); }
void retro_audio_mix_batch(int16_t* s, unsigned frames) { if (!s_quiet && s_audio) s_audio(s, frames); }
int file_size(RFILE* f) { return (int)filestream_get_size(f); }
unsigned int rgb2color_24bpp(unsigned int r, unsigned int g, unsigned int b) { return r << 16 | g << 8 | b; }
/* 80 columns seen at half the width: the colour between the two inks */
void video_set_palette_antialias_24bpp(void)
{
    unsigned a = GateArray.palette[0], b = GateArray.palette[1];
    GateArray.palette[33] = (a & b) + (((a ^ b) & 0xfefefe) >> 1);
}

/* ---- typing the command that starts a game ---- */
static char s_type[64];
static int s_at, s_wait, s_playWhenTyped;
static bool s_typing;

static int key_of(char c, bool* shift)
{
    static const struct { char c; uint8_t key; } more[] = {
        { '\n', 18 }, { ' ', 47 }, { '^', 24 }, { '-', 25 }, { '@', 26 }, { 'p', 27 }, { ';', 28 }, { ':', 29 }, { '/', 30 }, { '.', 31 },
        { '0', 32 }, { '9', 33 }, { 'o', 34 }, { 'i', 35 }, { 'l', 36 }, { 'k', 37 }, { 'm', 38 }, { ',', 39 },
        { '8', 40 }, { '7', 41 }, { 'u', 42 }, { 'y', 43 }, { 'h', 44 }, { 'j', 45 }, { 'n', 46 },
        { '6', 48 }, { '5', 49 }, { 'r', 50 }, { 't', 51 }, { 'g', 52 }, { 'f', 53 }, { 'b', 54 }, { 'v', 55 },
        { '4', 56 }, { '3', 57 }, { 'e', 58 }, { 'w', 59 }, { 's', 60 }, { 'd', 61 }, { 'c', 62 }, { 'x', 63 },
        { '1', 64 }, { '2', 65 }, { 'q', 67 }, { 'a', 69 }, { 'z', 71 }, { '[', 17 }, { ']', 19 }, { '\\', 22 } };
    static const char up[] = "!1\"2#3$4%5&6'7(8)9_0=-+;*:?/<,>.|@{[}]`\\";
    *shift = false;
    c = (char)tolower((unsigned char)c);
    for (const char* u = up; *u; u += 2) if (*u == c) { c = u[1]; *shift = true; break; }
    for (size_t i = 0; i < sizeof more / sizeof *more; i++) if (more[i].c == c) return more[i].key;
    return -1;
}
static void type(const char* text, int wait) { snprintf(s_type, sizeof s_type, "%s", text); s_at = 0; s_wait = wait; s_typing = true; }
/* once a frame: each key down for three frames, then up for three */
static void typist(void)
{
    if (!s_typing) { memcpy(keyboard_matrix, s_keys, sizeof s_keys); return; }
    memset(keyboard_matrix, 0xff, sizeof s_keys);
    if (s_wait > 0) { s_wait--; return; }
    int n = s_at / 6;
    if (!s_type[n]) {
        s_typing = false;
        if (s_playWhenTyped) { s_playWhenTyped = 0; play_tape(); }
        return;
    }
    if (s_at % 6 < 3) {
        bool shift; int k = key_of(s_type[n], &shift);
        if (k >= 0) { keyboard_matrix[k >> 3] &= (uint8_t)~(1 << (k & 7)); if (shift) keyboard_matrix[2] &= (uint8_t)~(1 << 5); }
    }
    s_at++;
}

/* ---- what is on a disk ---- */
static const t_sector* sector(const t_drive* d, unsigned track, unsigned id)
{
    if (track >= d->tracks) return NULL;
    const t_track* t = &d->track[track][0];
    for (unsigned i = 0; i < t->sectors && i < DSK_SECTORMAX; i++) if (t->sector[i].CHRN.sector_info == id && t->sector[i].size >= 512) return &t->sector[i];
    return NULL;
}
/* the command that starts the disk in drive A: the best of the programs in its catalogue, or CP/M's |CPM when it has none and can start itself */
static void command_for_disk(char* out, size_t max)
{
    static const struct { uint8_t first, track; } kinds[] = { { 0xc1, 0 }, { 0x41, 2 }, { 0x01, 1 } };
    int best = -1; char name[16] = "";
    out[0] = 0;
    for (int k = 0; k < 3 && best < 0; k++) {
        if (!sector(&driveA, kinds[k].track, kinds[k].first)) continue;
        for (int s = 0; s < 4; s++) {
            const t_sector* sec = sector(&driveA, kinds[k].track, kinds[k].first + s);
            if (!sec) continue;
            for (int e = 0; e < 16; e++) {
                const uint8_t* p = sec->data + e * 32;
                char n[9] = "", x[4] = ""; bool good = p[0] < 16 && !p[12];
                for (int i = 1; i < 12; i++) { char c = (char)(p[i] & 0x7f); if (c < 32 || c > 126) good = false; if (i < 9) n[i - 1] = c; else x[i - 9] = c; }
                if (!good) continue;
                for (int i = 7; i >= 0 && n[i] == ' '; i--) n[i] = 0;
                for (int i = 2; i >= 0 && x[i] == ' '; i--) x[i] = 0;
                if (!n[0] || p[0]) continue;                                     /* only what CAT shows for user 0 */
                int score = !strcmp(x, "BAS") ? 40 : !strcmp(x, "BIN") ? 25 : !x[0] ? 30 : -1;
                if (score < 0) continue;
                if (p[10] & 0x80) score -= 15;                                   /* hidden from the catalogue */
                if (!strncmp(n, "DISC", 4) || !strncmp(n, "DISK", 4)) score += 20;
                if (n[0] == '-') score += 8;                                     /* a habit of loaders, to be first in the list */
                if (score > best) { best = score; snprintf(name, sizeof name, x[0] ? "%s.%s" : "%s", n, x); }
            }
        }
    }
    if (best >= 0) snprintf(out, max, "RUN\"%s\n", name);
    else if (sector(&driveA, 0, 0x41)) snprintf(out, max, "|CPM\n");
}

/* ---- disks: what is written goes to files of their own beside the saves, the images stay as they are ---- */
static void changes_of(char* out, const char* path)
{
    const char* n = strrchr(path, '/');
    snprintf(out, sizeof savdif_name, "%s/%s.sav", s_folder, n ? n + 1 : path);
}
static void differences(t_drive* d, char* image, const char* to)
{
    if (!d->altered || !image[0] || !s_folder[0]) return;
    if (dsk_load(image, &driveSAV, 'T') == 0) { dsk_diff((char*)to, d, &driveSAV); dsk_eject(&driveSAV); }
}
API void pp_cap32_flush_api(void)
{
    char b[sizeof savdif_name];
    differences(&driveA, diskA_name, savdif_name);
    if (diskB_name[0]) { changes_of(b, diskB_name); differences(&driveB, diskB_name, b); }
}
/* another disk for drive 0 (A) or 1 (B) while it runs, NULL = none */
API bool pp_cap32_disk_api(int drive, const char* path)
{
    pp_cap32_flush_api();
    detach_disk(drive);
    if (!path) return true;
    if (!drive) { changes_of(savdif_name, path); return attach_disk((char*)path, 0) == 0; }
    if (attach_disk((char*)path, 1)) return false;
    char b[sizeof savdif_name]; changes_of(b, path);
    dsk_diff_load(b, &driveB);
    return true;
}

/* ---- the rest of PocketPlug's own ways in ---- */
API void pp_cap32_ddi_api(int on) { pp_ddi = on; }
/* which: 0 the CPC 464's 32 KB, 1 the 664's, 2 the 6128's, 3 AMSDOS (16 KB) */
API void pp_cap32_rom_api(int which, const uint8_t* data, size_t size)
{
    uint8_t* to = which == 0 ? OS464_BASIC10 : which == 1 ? OS664_BASIC664 : which == 2 ? OS_BASIC11 : AMSDOS;
    size_t max = which == 3 ? sizeof AMSDOS : sizeof OS_BASIC11;
    memcpy(to, data, size < max ? size : max);
}
/* the ten bytes of the keyboard, 0 = pressed */
API void pp_cap32_keys_api(const uint8_t* rows) { memcpy(s_keys, rows, sizeof s_keys); }
API bool pp_cap32_tape_api(const char* path) { return tape_insert((char*)path) == 0; }
/* 0 stop, 1 play, 2 rewind */
API void pp_cap32_deck_api(int what) { if (what == 2) Tape_Rewind(); else if (what) play_tape(); else stop_tape(); }
/* 1 tape running, 4 disk motor, 16 a command is being typed */
API int pp_cap32_state_api(void) { return (CPC.tape_motor && CPC.tape_play_button ? 1 : 0) | (FDC.motor ? 4 : 0) | (s_typing ? 16 : 0); }
API const char* pp_cap32_command_api(void) { return s_type; }

/* ---- libretro ---- */
static bool option(const char* key, const char* is)
{
    struct retro_variable v = { key, NULL };
    return s_env && s_env(RETRO_ENVIRONMENT_GET_VARIABLE, &v) && v.value && !strcmp(v.value, is);
}
static void options(void)
{
    unsigned tube = option("cap32_scr_tube", "green") ? CPC_MONITOR_GREEN : CPC_MONITOR_COLOR;
    retro_computer_cfg.tape_fastload = !option("cap32_tape_fastload", "disabled");
    if (tube != CPC.scr_tube) { CPC.scr_tube = tube; video_set_palette(); }
}

void retro_set_environment(retro_environment_t f) { s_env = f; }
void retro_set_video_refresh(retro_video_refresh_t f) { s_video = f; }
void retro_set_audio_sample(retro_audio_sample_t f) { (void)f; }
void retro_set_audio_sample_batch(retro_audio_sample_batch_t f) { s_audio = f; }
void retro_set_input_poll(retro_input_poll_t f) { (void)f; }
void retro_set_input_state(retro_input_state_t f) { (void)f; }
void retro_set_controller_port_device(unsigned p, unsigned d) { (void)p; (void)d; }
void retro_init(void) { memset(s_keys, 0xff, sizeof s_keys); }
void retro_deinit(void) {}

void retro_get_system_av_info(struct retro_system_av_info* i)
{
    memset(i, 0, sizeof *i);
    i->geometry.base_width = i->geometry.max_width = W; i->geometry.base_height = i->geometry.max_height = H;
    i->geometry.aspect_ratio = 4.0f / 3.0f;
    i->timing.fps = 50.0801282051; i->timing.sample_rate = RATE;       /* 312 lines of 64 microseconds */
}

bool retro_load_game(const struct retro_game_info* g)
{
    const char *path = g && g->path ? g->path : "", *dot = strrchr(path, '.'), *folder = NULL;
    char e[4] = "";
    for (int i = 0; dot && i < 3 && dot[i + 1]; i++) e[i] = (char)tolower((unsigned char)dot[i + 1]);
    enum retro_pixel_format f = RETRO_PIXEL_FORMAT_XRGB8888;
    s_env(RETRO_ENVIRONMENT_SET_PIXEL_FORMAT, &f);
    s_folder[0] = 0;
    if (s_env(RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY, &folder) && folder) snprintf(s_folder, sizeof s_folder, "%s", folder);

    bool cart = !strcmp(e, "cpr");
    retro_computer_cfg.model = cart ? CPC_MODEL_PLUS : option("cap32_model", "464") ? CPC_MODEL_464 : CPC_MODEL_6128;
    retro_computer_cfg.ram = retro_computer_cfg.model == CPC_MODEL_464 ? 64 : 128;
    diskA_name[0] = diskB_name[0] = savdif_name[0] = cart_name[0] = s_type[0] = 0;
    s_typing = false; s_playWhenTyped = 0; s_quiet = false; emu_status = 0;
    free(s_picture);
    s_picture = calloc((size_t)W * (H + 2 * SPARE), sizeof *s_picture);
    if (!s_picture || (cart && cart_start((char*)path))) return false;
    capmain(0, NULL);
    CPC.scr_phosphor_intensity = 15;
    options();
    if (!path[0] || cart) return true;
    if (!strcmp(e, "sna")) return snapshot_load((char*)path) == 0;
    if (!strcmp(e, "cdt")) {
        if (tape_insert((char*)path)) return false;
        /* a computer with a drive has to be told that it's the tape that is meant; the last key answers "Press PLAY then any key" */
        type(CPC.model == CPC_MODEL_464 && !pp_ddi ? "RUN\"\n\1\1\1\1 " : "|TAPE\n\1\1RUN\"\n\1\1\1\1 ", 120);
        s_playWhenTyped = 1;
        return true;
    }
    if (!pp_cap32_disk_api(0, path)) return false;
    char c[sizeof s_type]; command_for_disk(c, sizeof c);
    if (c[0]) type(c, 120);
    return true;
}
bool retro_load_game_special(unsigned t, const struct retro_game_info* g, size_t n) { (void)t; (void)g; (void)n; return false; }
void retro_unload_game(void)
{
    if (!emu_status) return;
    pp_cap32_flush_api();
    doCleanUp();
    emu_status = 0;
    free(s_picture); s_picture = NULL;
}
void retro_reset(void) { s_typing = false; emu_reset(); }

static double now_ms(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return t.tv_sec * 1e3 + t.tv_nsec / 1e6; }
void retro_run(void)
{
    bool changed = false;
    if (s_env(RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE, &changed) && changed) options();
    typist();
    retro_loop();
    /* a tape that is being listened to goes by as fast as the phone can, without its noise */
    if (retro_computer_cfg.tape_fastload && !s_typing) {
        double until = now_ms() + 11;
        s_quiet = true;
        for (int i = 0; i < 60 && (pp_cap32_state_api() & 1) && tape_input_reads > 500 && now_ms() < until; i++) { tape_input_reads = 0; memcpy(keyboard_matrix, s_keys, sizeof s_keys); retro_loop(); }
        s_quiet = false;
    }
    tape_input_reads = 0;
    s_video(retro_getScreenPtr(), W, H, W * sizeof(uint32_t));
}

size_t retro_serialize_size(void) { return snapshot_size(); }
bool retro_serialize(void* to, size_t n) { return snapshot_save_mem(to, (uint32_t)n) == 0; }
bool retro_unserialize(const void* from, size_t n) { s_typing = false; return snapshot_load_mem((uint8_t*)from, (uint32_t)n) == 0; }
void* retro_get_memory_data(unsigned id) { return id == RETRO_MEMORY_SYSTEM_RAM ? pbRAM : NULL; }
size_t retro_get_memory_size(unsigned id) { return id == RETRO_MEMORY_SYSTEM_RAM ? get_ram_size() : 0; }

PP_RETRO_API(pp_cap32_api)
