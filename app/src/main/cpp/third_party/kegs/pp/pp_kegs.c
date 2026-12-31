/* PocketPlug's own front to KEGS, and the one file that's compiled: all of KEGS comes in here, so that every one of its variables
 * can be put back for a new start and written into a save state, neither of which KEGS has. SPDX-License-Identifier: GPL-3.0-only */
#include "defc.h"
#include "scc.h"
#include "sound.h"
#include <sys/stat.h>
#include <fcntl.h>
#include <dirent.h>
#include <errno.h>
#include <math.h>
#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>
#include <time.h>
#include <sys/time.h>
#include <sys/wait.h>
#define printf(...) ((void)0)            /* KEGS says a lot */
#define exit(n) my_exit(n)               /* and gives up by ending the program */

static byte s_rom[0x40000]; static int s_romSize;     /* the user's own */

#include "sim65816.c"
#include "engine_c.c"
#include "adb.c"
#include "clock.c"
#include "config.c"
#include "debugger.c"
#include "scc.c"
#include "iwm.c"
#include "moremem.c"
#include "paddles.c"
#include "mockingboard.c"
#include "smartport.c"
#include "doc.c"
#include "sound.c"
#include "woz.c"
#include "unshk.c"
#include "undeflate.c"
#include "dynapro.c"
#include "dyna_type.c"
#include "dyna_validate.c"
#include "applesingle.c"
#include "video.c"
#include "voc.c"

#define API __attribute__((visibility("default")))
enum { RATE = 48000 };
int g_preferred_rate = RATE;

/* ---- the drivers ---- */
static word32 s_ring[SOUND_SHM_SAMP_SIZE], s_out[SOUND_SHM_SAMP_SIZE];
static int s_from, s_have;
void snddrv_init(void) { g_sound_shm_addr = s_ring; g_audio_enable = 1; s_from = s_have = 0; sound_set_audio_rate(RATE); }
void snddrv_shutdown(void) {}
void snddrv_send_sound(int real, int n)
{
    for (int i = 0; i < n; i++) {
        if (s_have < SOUND_SHM_SAMP_SIZE) s_out[s_have++] = real ? s_ring[s_from] : 0;
        s_from = (s_from + 1) % SOUND_SHM_SAMP_SIZE;
    }
}
static int s_stick[2], s_buttons;
void joystick_init(void) { g_joystick_native_type1 = 0; g_joystick_type = 2; }
void joystick_update(dword64 dfcyc)
{
    g_paddle_val[0] = s_stick[0]; g_paddle_val[1] = s_stick[1]; g_paddle_val[2] = g_paddle_val[3] = 32767;
    paddle_update_trigger_dcycs(dfcyc);
}
void joystick_update_buttons(void) { g_paddle_buttons = (g_paddle_buttons & ~3) | 0xc | s_buttons; }
/* nothing is connected to the serial ports */
void scc_serial_unix_open(int port) { (void)port; }
void scc_serial_unix_close(int port) { (void)port; }
void scc_serial_unix_change_params(int port) { (void)port; }
void scc_serial_unix_fill_readbuf(dword64 t, int port, int left) { (void)t; (void)port; (void)left; }
void scc_serial_unix_empty_writebuf(int port) { g_scc[port].out_rdptr = g_scc[port].out_wrptr; }
void scc_socket_open(dword64 t, int port, int cfg) { (void)t; (void)port; (void)cfg; }
void scc_socket_close(int port) { (void)port; }
void scc_socket_empty_writebuf(dword64 t, int port) { (void)t; (void)port; }
void scc_socket_fill_readbuf(dword64 t, int port, int left) { (void)t; (void)port; (void)left; }

/* ---- all of KEGS's variables, as they were before anything ran ---- */
typedef struct { void* at; unsigned size; int saved; } Var;
static const Var s_vars[] = {
#define V(name) { (void*)&name, sizeof name, 0 },
#define S(name) { (void*)&name, sizeof name, 1 },
#include "pp_vars.h"
#undef V
#undef S
};
enum { VARS = sizeof s_vars / sizeof *s_vars };
static byte* s_first;
static void all_as_new(void)
{
    size_t n = 0;
    for (int i = 0; i < VARS; i++) n += s_vars[i].size;
    bool fresh = !s_first;
    if (fresh && !(s_first = malloc(n))) return;
    byte* p = s_first;
    for (int i = 0; i < VARS; i++) { if (fresh) memcpy(p, s_vars[i].at, s_vars[i].size); else if (memcmp(s_vars[i].at, p, s_vars[i].size)) memcpy(s_vars[i].at, p, s_vars[i].size); p += s_vars[i].size; }
}

/* ---- starting and stopping ---- */
static bool s_running;
/* what the computer's own ROM and letters are: rom 128 KB (ROM 01) or 256 KB (ROM 03), letters 2 KB of the Mega II's */
API void pp_kegs_rom_api(const byte* rom, int size, const byte* letters);
static byte s_letters[2048];
void pp_kegs_rom_api(const byte* rom, int size, const byte* letters)
{
    s_romSize = size; memcpy(s_rom, rom, size); memcpy(s_letters, letters, sizeof s_letters);
}
API void pp_kegs_stop_api(void);
API bool pp_kegs_start_api(const byte* bram, int megabytes);
bool pp_kegs_start_api(const byte* bram, int megabytes)
{
    pp_kegs_stop_api();
    all_as_new();
    for (int i = 0; i < 2048; i++) { byte v = 0; for (int k = 0; k < 7; k++) v |= (byte)((s_letters[i] >> k & 1) << (7 - k)); g_font_array[i / 8][i % 8] = v; }
    g_mem_size_exp = (word32)megabytes << 20;
    g_limit_speed = 2;                                    /* 2.8 MHz, as it was */
    g_serial_cfg[0] = g_serial_cfg[1] = 0;
    g_adb_swap_command_option = 0;                        /* the Apple key is the Apple key */
    g_status_enable = 0; g_config_kegs_auto_update = 0;
    g_joystick_native_type1 = 0; g_joystick_type = 2;
    g_mainwin_width = X_A2_WINDOW_WIDTH; g_mainwin_height = X_A2_WINDOW_HEIGHT;
    video_set_red_mask(0xff0000); video_set_green_mask(0xff00); video_set_blue_mask(0xff);

    woz_crc_init();
    fixed_memory_ptrs_init();
    prepare_a2_font();
    scc_init(); iwm_init(); init_reg(); adb_init(); initialize_events(); setup_pageinfo();
    clk_bram_zero();
    if (bram) memcpy(g_bram, bram, sizeof g_bram);
    g_highest_smartport_unit = -1;
    load_roms_init_memory();
    clear_halt();
    video_set_palette();
    video_init(24, X_A2_WINDOW_WIDTH, X_A2_WINDOW_HEIGHT + MAX_STATUS_LINES * 16 + 2, 0);
    video_set_active(&g_mainwin_kimage, 1);
    sound_init(); joystick_init();
    if (g_rom_version >= 3) g_c036_val_speed |= 0x40;
    do_reset();
    g_stepping = 0; clear_halt();
    g_adb_mainwin_has_focus = 1; g_warp_pointer = 1;
    s_running = true;
    return g_rom_version >= 0;
}
void pp_kegs_stop_api(void)
{
    if (!s_running) return;
    s_running = false;
    for (int d = 0; d < 2; d++) { iwm_eject_disk_by_num(5, d); iwm_eject_disk_by_num(6, d); }
    for (int d = 0; d < MAX_C7_DISKS; d++) iwm_eject_disk_by_num(7, d);
    free(g_memory_alloc_ptr); free(g_mainwin_kimage.wptr); free(g_debugwin_kimage.wptr);
    g_memory_alloc_ptr = 0; g_memory_ptr = 0;
}
API void pp_kegs_bram_api(byte* to) { memcpy(to, g_bram, sizeof g_bram); }
API void pp_kegs_reset_api(void) { do_reset(); }
/* 1 = never faster than 1 MHz */
API void pp_kegs_speed_api(int slow) { g_limit_speed = slow ? 1 : 2; }

/* ---- running ---- */
API void pp_kegs_frame_api(void)
{
    if (!s_running) return;
    for (int i = 0; i < 4; i++) { run_a2_one_vbl(); if (!g_halt_sim) break; clear_halt(); }
    clear_halt();
    g_fatal_log = -1;
    video_update();
    g_vbl_count++;
}
/* 704 x 462 with its border: 32 lines above, 30 below, 32 dots on both sides of 640 x 400 */
API const word32* pp_kegs_picture_api(int* width, int* height, int* stride)
{
    *width = X_A2_WINDOW_WIDTH; *height = X_A2_WINDOW_HEIGHT; *stride = g_mainwin_kimage.a2_width_full;
    return g_mainwin_kimage.wptr;
}
API int pp_kegs_sound_api(int16_t* to, int max)      /* both channels, pairs */
{
    int n = s_have < max ? s_have : max;
    memcpy(to, s_out, (size_t)n * 4);
    memmove(s_out, s_out + n, (size_t)(s_have - n) * 4); s_have -= n;
    return n;
}
/* the keys of the Apple Desktop Bus keyboard; 0x39 Caps Lock stays down */
API void pp_kegs_key_api(int code, bool down) { if (s_running) adb_physical_key_update(&g_mainwin_kimage, code, 0, !down); }
/* how far the mouse went, in dots of 640 x 200; button 1 held */
API void pp_kegs_mouse_api(int dx, int dy, bool button) { if (s_running) adb_update_mouse(&g_mainwin_kimage, dx, dy, button, 0x1001); }
API void pp_kegs_stick_api(int x, int y, int buttons) { s_stick[0] = x; s_stick[1] = y; s_buttons = buttons; }
API const byte* pp_kegs_ram_api(int bank) { return s_running && (word32)bank < g_mem_size_total >> 16 ? g_memory_ptr + ((size_t)bank << 16) : NULL; }
/* bit 0 a drive is turning, bit 1 it's a 3.5" one */
API int pp_kegs_drives_api(void) { word32 s = g_iwm.state; return (s & (IWM_STATE_MOTOR_ON | IWM_STATE_MOTOR_ON35) ? 1 : 0) | (s & IWM_STATE_C031_APPLE35SEL ? 2 : 0); }

/* ---- disks: slot 5 3.5", 6 5.25", 7 hard disks. The file is written to. ---- */
API bool pp_kegs_disk_api(int slot, int drive, const char* path)
{
    Disk* d = iwm_get_dsk_from_slot_drive(slot, drive);
    if (!path) { iwm_eject_disk(d); clear_halt(); return true; }
    insert_disk(slot, drive, path, 0, 0, -1, 0);
    clear_halt();
    return d->fd >= 0;
}
API void pp_kegs_flush_api(void)
{
    if (!s_running) return;
    for (int i = 0; i < 2; i++) { iwm_flush_disk_to_unix(&g_iwm.drive35[i]); iwm_flush_disk_to_unix(&g_iwm.drive525[i]); }
}

/* ---- save states: the variables marked S, the memory, and what holds pointers written another way. The disks' contents are the caller's. ---- */
typedef struct { byte* p; const byte* end; bool save, bad; } Io;
static void io(Io* f, void* at, size_t n)
{
    if (f->p && (size_t)(f->end - f->p) < n) { f->bad = true; return; }
    if (!f->p) { f->end += n; return; }                      /* only counting */
    if (f->save) memcpy(f->p, at, n); else memcpy(at, f->p, n);
    f->p += n;
}
static void drive(Io* f, Disk* d)
{
    int32_t v[] = { d->cur_frac_track, d->vol_num, d->just_ejected, d->last_phases, d->cur_fbit_pos, d->write_prot };
    dword64 t[] = { d->dfcyc_last_read, d->dfcyc_last_phases };
    io(f, v, sizeof v); io(f, t, sizeof t);
    if (!f->p || f->save || f->bad) return;
    d->cur_frac_track = 0;
    if (d->fd >= 0) iwm_move_to_ftrack(d, v[0], 0, 0);
    d->cur_frac_track = v[0]; d->vol_num = v[1]; d->just_ejected = v[2]; d->last_phases = v[3]; d->cur_fbit_pos = v[4];
    if (d->fd < 0) d->write_prot = v[5];
    d->dfcyc_last_read = t[0]; d->dfcyc_last_phases = t[1];
}
static void state(Io* f)
{
    struct { byte* at; size_t n; } mem[] = { { g_slow_memory_ptr, 128 * 1024 }, { g_dummy_memory1_ptr, 256 }, { g_rom_fc_ff_ptr, 256 * 1024 }, { g_rom_cards_ptr, 4096 }, { g_memory_ptr, g_mem_size_total } };
    enum { MEMS = 5, PAGES = sizeof page_info_rd_wr / sizeof *page_info_rd_wr };
    word32 head[4] = { 0x53474b50, 1, g_mem_size_total, 0 }, is[4];
    for (int i = 0; i < VARS; i++) if (s_vars[i].saved) head[3] = head[3] * 31 + s_vars[i].size;
    memcpy(is, head, sizeof is); io(f, is, sizeof is);
    if (memcmp(is, head, sizeof is)) { f->bad = true; return; }
    for (int i = 0; i < VARS; i++) if (s_vars[i].saved) io(f, s_vars[i].at, s_vars[i].size);
    io(f, mem[0].at, mem[0].n); io(f, mem[4].at, mem[4].n);

    Fplus* fp = engine.fplus_ptr; io(f, &engine, sizeof engine); engine.fplus_ptr = fp;

    /* where each page of memory is: which of the five, how far in; what's in no memory is a number */
    for (int i = 0; i < PAGES && !f->bad; i++) {
        uintptr_t v = (uintptr_t)page_info_rd_wr[i].rd_wr; word32 w[2] = { 0xff, (word32)v };
        for (int m = 0; m < MEMS && f->p && f->save; m++) if (v >= (uintptr_t)mem[m].at && v < (uintptr_t)mem[m].at + mem[m].n) { w[0] = m; w[1] = (word32)(v - (uintptr_t)mem[m].at); break; }
        io(f, w, sizeof w);
        if (!f->p || f->save || f->bad) continue;
        if (w[0] < MEMS && w[1] < mem[w[0]].n) v = (uintptr_t)mem[w[0]].at + w[1]; else v = w[1];
        page_info_rd_wr[i].rd_wr = (Pg_info)v;
    }
    /* what's going to happen, in order */
    struct { dword64 t; int32_t type, more; } e;
    if (f->p && f->save) {
        for (Event* x = g_event_start.next; x; x = x->next) { e.t = x->dfcyc; e.type = x->type; e.more = 1; io(f, &e, sizeof e); }
        memset(&e, 0, sizeof e); io(f, &e, sizeof e);
    } else if (!f->p) f->end += sizeof e * (MAX_EVENTS + 1);
    else {
        for (int i = 1; i < MAX_EVENTS; i++) g_event_list[i - 1].next = &g_event_list[i];
        g_event_list[MAX_EVENTS - 1].next = 0; g_event_free.next = &g_event_list[0]; g_event_start.next = 0; g_event_start.dfcyc = 0;
        Event* last = &g_event_start;
        for (;;) {
            e.more = 0; io(f, &e, sizeof e);
            if (f->bad || !e.more) break;
            Event* x = g_event_free.next;
            if (!x) { f->bad = true; break; }
            g_event_free.next = x->next; x->dfcyc = e.t; x->type = e.type; x->next = 0; last->next = x; last = x;
        }
        if (!g_event_start.next) f->bad = true;
    }
    /* the drives */
    size_t at = offsetof(Iwm, dfcyc_last_fastemul_read);
    io(f, (byte*)&g_iwm + at, sizeof g_iwm - at);
    for (int i = 0; i < 2; i++) { drive(f, &g_iwm.drive35[i]); drive(f, &g_iwm.drive525[i]); }
    for (int i = 0; i < MAX_C7_DISKS; i++) drive(f, &g_iwm.smartport[i]);
}
API size_t pp_kegs_state_size_api(void) { if (!s_running) return 0; Io f = { 0 }; state(&f); return (size_t)(f.end - (byte*)0); }
API size_t pp_kegs_save_api(byte* to, size_t n) { Io f = { to, to + n, true, false }; state(&f); return f.bad ? 0 : (size_t)(f.p - to); }
API bool pp_kegs_load_api(const byte* from, size_t n)
{
    Io f = { (byte*)from, from + n, false, false };
    state(&f);
    if (f.bad) return false;
    /* everything on the screen again */
    for (int i = 0; i < SLOW_MEM_CH_SIZE; i++) { g_slow_mem_changed[i] = (word32)-1; g_slow_mem_ch2[i] = 0; }
    for (int i = 0; i < 200; i++) { g_a2_filt_stat[i] = -1; for (int j = 0; j < 8; j++) g_saved_line_palettes[0][i][j] = g_saved_line_palettes[1][i][j] = (word32)-1; }
    for (int i = 0; i < 262; i++) g_cur_border_colors[i] = -1;
    video_force_reparse();
    g_mainwin_kimage.x_refresh_needed = 1;
    g_num_border_changes = 0; g_border_sides_refresh_needed = g_border_special_refresh_needed = g_border_line24_refresh_needed = 1;
    change_border_color(g_cur_dfcyc, g_c034_val & 0xf);
    s_have = 0;
    return true;
}
