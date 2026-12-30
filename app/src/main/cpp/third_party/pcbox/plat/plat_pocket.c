/*
 * PocketPlug - the PC engine (86Box) as a library: the part 86Box leaves to its host (files, time, sound, picture, messages) and
 * the calls the app's core makes. No threads of its own run the machine: the app does, some milliseconds at a time.
 * SPDX-License-Identifier: GPL-2.0-or-later
 *
 * The path and string helpers follow 86Box's src/unix/sdl_plat.c and sdl_plat_unix.c (Sarah Walker, Miran Grca, Fred N. van
 * Kempen and others).
 */
#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#include <errno.h>
#include <pthread.h>
#include <setjmp.h>
#include <stdarg.h>
#include <stdatomic.h>
#include <stdbool.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <strings.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <sys/time.h>
#include <time.h>
#include <math.h>
#include <wchar.h>
#include <unistd.h>
#include <86box/86box.h>
#include <86box/timer.h>
#include <86box/thread.h>
#include <86box/mem.h>
#include <86box/plat.h>
#include <86box/cdrom.h>
#include <86box/config.h>
#include <86box/device.h>
#include <86box/fdd.h>
#include <86box/gameport.h>
#include <86box/hdc_ide.h>
#include <86box/hdd.h>
#include <86box/keyboard.h>
#include <86box/mouse.h>
#include <86box/network.h>
#include <86box/nvr.h>
#include <86box/path.h>
#include <86box/plat.h>
#include <86box/plat_dynld.h>
#include <86box/rom.h>
#include <86box/sound.h>
#include <86box/midi.h>
#include <86box/thread.h>
#include <86box/timer.h>
#include <86box/ui.h>
#include <86box/io.h>
#include <86box/video.h>
#include <86box/vid_svga.h>
#include "cpu.h"
#define TMPFILE_BUFSIZE 1024
#include "pcbox.h"

int  rctrl_is_lalt, update_icons, kbd_req_capture, hide_status_bar, hide_tool_bar, mouse_capture = 1;
int  fixed_size_x = 640, fixed_size_y = 480, plat_vidapi_;
bool fast_forward = false;
volatile int cpu_thread_run = 1;

int pocket_log, pocket_boot = 0x331;
static char  g_dir[1024], g_roms[1024], g_error[1024];
static atomic_int g_activity, g_off;
static pthread_mutex_t g_blit = PTHREAD_MUTEX_INITIALIZER, g_pic = PTHREAD_MUTEX_INITIALIZER, g_snd = PTHREAD_MUTEX_INITIALIZER, g_mouse = PTHREAD_MUTEX_INITIALIZER;

/* ---- files ---- */
int   plat_getcwd(char *b, int max) { (void) max; snprintf(b, (size_t) max, "%s", g_dir); return 1; }
int   plat_chdir(char *s) { (void) s; return 0; }
FILE *plat_fopen(const char *p, const char *m) { return fopen(p, m); }
FILE *plat_fopen64(const char *p, const char *m) { return fopen(p, m); }
int   plat_dir_check(char *p) { struct stat s; return !stat(p, &s) && S_ISDIR(s.st_mode); }
int   plat_file_check(const char *p) { struct stat s; return !stat(p, &s) && !S_ISDIR(s.st_mode); }
int   plat_dir_create(char *p) { return mkdir(p, S_IRWXU); }
void  plat_remove(char *p) { remove(p); }
int   plat_is_block_device(const char *p) { (void) p; return 0; }
int64_t plat_get_block_device_size(const char *p) { (void) p; return -1; }
plat_device_vol_locked_t *plat_lock_volumes(FILE *f) { (void) f; return NULL; }
void  plat_unlock_volumes(plat_device_vol_locked_t *v) { (void) v; }
void
plat_tempfile(char *b, char *prefix, char *suffix)
{
    struct timeval t; gettimeofday(&t, NULL);
    snprintf(b, TMPFILE_BUFSIZE, "%s%s%ld-%03d%s", prefix ? prefix : "", prefix ? "-" : "", (long) t.tv_sec, (int) (t.tv_usec / 1000), suffix);
}
void plat_get_global_data_dir(char *o, const size_t n) { snprintf(o, n, "%s/", g_dir); }
void plat_get_global_config_dir(char *o, const size_t n) { snprintf(o, n, "%s/", g_dir); }
void plat_get_vmm_dir(char *o, const size_t n) { if (n) o[0] = 0; }
void plat_get_temp_dir(char *o, uint8_t n) { snprintf(o, n, "%s/", g_dir); }
void plat_get_exe_name(char *s, int n) { snprintf(s, (size_t) n, "%s/86Box", g_dir); }
void plat_init_rom_paths(void) { char p[1100]; snprintf(p, sizeof p, "%s/", g_roms); rom_add_path(p); }
void plat_init_asset_paths(void) { char p[1100]; snprintf(p, sizeof p, "%s/", g_roms); asset_add_path(p); }

int         path_abs(char *p) { return p[0] == '/'; }
void        path_normalize(char *p) { (void) p; }
void        path_slash(char *p) { size_t n = strlen(p); if (!n || p[n - 1] != '/') strcat(p, "/"); }
const char *path_get_slash(char *p) { size_t n = strlen(p); return n && p[n - 1] == '/' ? "" : "/"; }
char       *path_get_basename(const char *p) { char *q = strrchr(p, '/'); return q ? q + 1 : (char *) p; }
char       *path_get_filename(char *s) { for (int c = (int) strlen(s) - 1; c > 0; c--) if (s[c] == '/' || s[c] == '\\') return &s[c + 1]; return s; }
char       *path_get_extension(char *s) { int c = (int) strlen(s) - 1; if (c <= 0) return s; while (c && s[c] != '.') c--; return c ? &s[c + 1] : &s[strlen(s)]; }
void        path_append_filename(char *d, const char *a, const char *b) { if (d != a) strcpy(d, a); path_slash(d); strcat(d, b); }
void
path_get_dirname(char *d, const char *p)
{
    int c = (int) strlen(p);
    while (c > 0 && p[c] != '/' && p[c] != '\\') c--;
    memmove(d, p, (size_t) c); d[c] = 0;
}
int stricmp(const char *a, const char *b) { return strcasecmp(a, b); }
int strnicmp(const char *a, const char *b, size_t n) { return strncasecmp(a, b, n); }

/* ---- time, memory, threads ---- */
static uint64_t now_ns(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return (uint64_t) t.tv_sec * 1000000000u + (uint64_t) t.tv_nsec; }
uint64_t plat_timer_read(void) { return now_ns(); }
uint32_t plat_get_ticks(void) { static uint64_t t0; if (!t0) t0 = now_ns(); return (uint32_t) ((now_ns() - t0) / 1000000); }
void     plat_delay_ms(uint32_t n) { usleep(n * 1000); }
void    *
plat_mmap(size_t n, uint8_t x, uint8_t *large)
{
    if (large) *large = 0;
    void *r = mmap(0, n, PROT_READ | PROT_WRITE | (x ? PROT_EXEC : 0), MAP_ANON | MAP_PRIVATE, -1, 0);
    return r == MAP_FAILED ? NULL : r;
}
void plat_munmap(void *p, size_t n) { munmap(p, n); }
void plat_set_thread_name(void *t, const char *n) { char b[16]; snprintf(b, sizeof b, "%s", n); pthread_setname_np(t ? *(pthread_t *) t : pthread_self(), b); }
int  plat_run_command(const char *c, const char **e, const char *t) { (void) c; (void) e; (void) t; return 0; }
/* nothing is loaded from outside */
void *dynld_module(const char *n, dllimp_t *t) { (void) n; (void) t; return NULL; }
void dynld_close(void *h) { (void) h; }
void startblit(void) { pthread_mutex_lock(&g_blit); }
void endblit(void) { pthread_mutex_unlock(&g_blit); }

/* ---- the machine's switches ---- */
void do_stop(void) { atomic_store(&g_off, 1); cpu_thread_run = 0; }
void plat_power_off(void) { atomic_store(&g_off, 1); cycles -= 99999999; cpu_thread_run = 0; }
void plat_pause(int p) { if (!p && dopause && (time_sync & TIME_SYNC_ENABLED)) nvr_time_sync(); dopause = !!p; }
void plat_fast_forward(int on) { fast_forward = !!on; }
void plat_resize_request(int w, int h, int m) { (void) w; (void) h; (void) m; }
void plat_mouse_capture(int on) { (void) on; }
int  plat_vidapi(const char *n) { (void) n; return 0; }
char *plat_vidapi_name(int i) { (void) i; return "default"; }
void plat_get_cpu_string(char *o, uint8_t n) { snprintf(o, n, "ARM"); }
int  plat_language_code(char *c) { (void) c; return 0; }
void plat_language_code_r(int id, char *o, int n) { (void) id; if (n) o[0] = 0; }
void plat_cdrom_ui_update(uint8_t id, uint8_t r) { (void) id; (void) r; }

/* ---- messages: the first serious one is what starting reports ---- */
char *
plat_get_string(int i)
{
    switch (i) {
        case STRING_HW_NOT_AVAILABLE_MACHINE: return "The BIOS of the machine \"%s\" is missing.";
        case STRING_HW_NOT_AVAILABLE_VIDEO: return "The BIOS of the graphics card \"%s\" is missing.";
        case STRING_HW_NOT_AVAILABLE_DEVICE: return "A file for \"%s\" is missing.";
        case STRING_CDROM_OPEN_ISO_ERROR: case STRING_CDROM_OPEN_CUE_ERROR: case STRING_CDROM_OPEN_MDS_ERROR: case STRING_CDROM_LOAD_IMAGE_ERROR: return "Can't read the disc image \"%s\".";
        default: return "";
    }
}
int
ui_msgbox_header(int flags, char *h, char *m)
{
    fprintf(stderr, "[pc] %s: %s\n", h ? h : "", m ? m : "");
    if (!g_error[0] && m) snprintf(g_error, sizeof g_error, "%s", m);
    return (flags & MBX_QUESTION_YN) ? 1 : 0;
}
int  ui_msgbox(int f, char *m) { return ui_msgbox_header(f, NULL, m); }
void ui_progress_wait(const char *m, int total, int (*poll)(void *), void *a) { (void) m; while (poll(a) < total) usleep(50000); }
int  ui_confirm_unsupported_hardware(const ui_unsupported_hardware_t *i, int n, int mm) { (void) i; (void) n; (void) mm; return 1; }
void ui_init_monitor(int m) { (void) m; }
void ui_deinit_monitor(int m) { (void) m; }
void ui_hard_reset_completed(void) { }
void ui_emu_status(int s) { (void) s; }
void ui_update_force_interpreter(void) { }
static void
busy(int tag, int on)
{
    if (!on) return;
    switch (tag & 0xf0) { case SB_FLOPPY: atomic_fetch_or(&g_activity, 1); break; case SB_HDD: atomic_fetch_or(&g_activity, 2); break; case SB_CDROM: atomic_fetch_or(&g_activity, 4); break; default: break; }
}
void ui_sb_update_icon(int t, int a) { busy(t, a); }
void ui_sb_update_icon_write(int t, int a) { busy(t, a); }
void ui_sb_update_icon_wp(int t, int s) { (void) t; (void) s; }
void ui_sb_update_icon_state(int t, int s) { (void) t; (void) s; }
void ui_sb_update_tip(int a) { (void) a; }
void ui_sb_update_panes(void) { }
void ui_sb_update_text(void) { }
void ui_sb_set_text(char *s) { (void) s; }
void ui_sb_bugui(char *s) { (void) s; }
void ui_sb_set_ready(int r) { (void) r; }
void ui_sb_mt32lcd(char *s) { (void) s; }

/* ---- things this build leaves out ---- */
void mo_eject(uint8_t i) { (void) i; } void mo_reload(uint8_t i) { (void) i; }
void rdisk_eject(uint8_t i) { (void) i; } void rdisk_reload(uint8_t i) { (void) i; }
void tape_eject(uint8_t i) { (void) i; } void tape_reload(uint8_t i) { (void) i; }
void        fdd_set_host_device(void *p, const char *q) { (void) p; (void) q; }
const char *fdd_get_host_device(void *p) { (void) p; return ""; }
int  floppy_ioctl_open(void *p, int *a, int *b, int *c, int *d) { return 0; }
void floppy_ioctl_close(void *p) { }
int  floppy_ioctl_read_sector(void *p, int t, int s, int n, uint8_t *b) { return 0; }
int  floppy_ioctl_write_sector(void *p, int t, int s, int n, const uint8_t *b) { return 0; }
void floppy_ioctl_set_buffering(int e) { }
int  floppy_ioctl_get_buffering(void) { return 0; }
void *ioctl_open(cdrom_t *d, const char *p) { (void) d; (void) p; return NULL; }
const device_t char_serial_passthrough_com_device = { .name = "Serial passthrough", .internal_name = "char_serial_passthrough_com", .available = NULL };
const device_t lpt_prt_escp_device = { .name = "Dot-matrix printer", .internal_name = "dot_matrix" };
int  automation_serial_attach(int p) { return 0; }
void automation_serial_out() { } void automation_serial_lines() { } int automation_serial_in() { return -1; } void automation_serial_control() { }
int  slirp_card_num;
void joystick_init(void) { } void joystick_close(void) { } void joystick_process(uint8_t g) { (void) g; }
plat_joystick_state_t plat_joystick_state[MAX_PLAT_JOYSTICKS];
joystick_state_t      joystick_state[GAMEPORT_MAX][MAX_JOYSTICKS];
int                   joysticks_present = 0;
int  net_pcap_prepare(netdev_t *l) { (void) l; return 0; }
static void *net_none_init(const netcard_t *c, const uint8_t *m, void *p, char *e) { (void) c; (void) m; (void) p; (void) e; return NULL; }
const netdrv_t net_pcap_drv = { .init = net_none_init }, net_slirp_drv = { .init = net_none_init }, net_switch_drv = { .init = net_none_init };

/* ---- sound: each source has its own rate; they are mixed here ---- */
#define OUT_RATE 48000
#define RING     65536
typedef struct { int rate, used; float ring[RING][2]; uint32_t w; double r; } source_t;
static source_t *g_src[16];
static void *snd_init(void) { return (void *) 1; }
static void  snd_close(void *p) { (void) p; }
static void *
snd_open(void *p, int rate, int size)
{
    (void) p; (void) size;
    source_t *s = calloc(1, sizeof *s); s->rate = rate;
    pthread_mutex_lock(&g_snd); for (int i = 0; i < 16; i++) if (!g_src[i]) { g_src[i] = s; break; } pthread_mutex_unlock(&g_snd);
    return s;
}
static void
snd_shut(void *p, void *src)
{
    (void) p;
    pthread_mutex_lock(&g_snd); for (int i = 0; i < 16; i++) if (g_src[i] == src) g_src[i] = NULL; pthread_mutex_unlock(&g_snd);
    free(src);
}
static void
snd_give(void *p, void *src, const void *buf, int size, int gain)
{
    source_t *s = src; (void) p;
    if (!s) return;
    const float g = powf(10.0f, (float) gain / 20.0f);
    pthread_mutex_lock(&g_snd);
    for (int i = 0; i < size / 2; i++, s->w++) for (int c = 0; c < 2; c++)
        s->ring[s->w % RING][c] = g * (sound_is_float ? ((const float *) buf)[i * 2 + c] : (float) ((const int16_t *) buf)[i * 2 + c] / 32768.0f);
    if ((double) s->w - s->r > RING * 3 / 4) s->r = (double) s->w - s->rate / 10;
    pthread_mutex_unlock(&g_snd);
}
static const char *snd_devices(void) { return ""; }
const sound_backend_t sound_backend_openal  = { "PocketPlug", "openal", snd_give, snd_open, snd_shut, snd_devices, snd_init, snd_close };
const sound_backend_t sound_backend_xaudio2 = { "None", "xaudio2", snd_give, snd_open, snd_shut, snd_devices, snd_init, snd_close };
static source_t *g_fixed[I_MAX];
void
inital(void)
{
    src_freqs[I_NORMAL] = src_freqs[I_FDD] = src_freqs[I_HDD] = (unsigned long long) sound_sample_rate;
    for (int i = 0; i < I_MAX; i++) if (i != I_MIDI && !g_fixed[i]) g_fixed[i] = snd_open(NULL, src_freqs[i] ? (int) src_freqs[i] : 48000, 0);
}
void closeal(void) { for (int i = 0; i < I_MAX; i++) if (g_fixed[i]) { snd_shut(NULL, g_fixed[i]); g_fixed[i] = NULL; } }
void al_set_midi(int f, int n) { midi_freq = f; midi_buf_size = n; }
void givealbuffer_common(const void *b, const uint8_t src, const int size) { if (src < I_MAX) snd_give(NULL, g_fixed[src], b, size, sound_muted ? -200 : sound_gain); }
void al_capture_open(void) { } void al_capture_close(void) { } int al_capture_get_rate(void) { return 48000; }
int  al_capture_available(void) { return 0; } void al_capture_start(void) { } void al_capture_stop(void) { }
void al_capture_get_data(int16_t *b, size_t *n) { (void) b; *n = 0; }

size_t
pcb_audio(int16_t *out, size_t frames)
{
    /* the PC's own sound source sets the pace; the others (CD music) come from threads of their own and follow */
    size_t n = 0;
    pthread_mutex_lock(&g_snd);
    source_t *main_src = g_fixed[I_NORMAL];
    if (main_src) { const double have = ((double) main_src->w - main_src->r) * OUT_RATE / main_src->rate - 2; if (have > 0) n = (size_t) have; }
    for (int i = 0; i < 16; i++) if (g_src[i] && g_src[i] != main_src && (double) g_src[i]->w - g_src[i]->r > g_src[i]->rate / 4) g_src[i]->r = (double) g_src[i]->w - g_src[i]->rate / 20;
    if (n > frames) n = frames;
    for (size_t k = 0; k < n; k++) {
        float a[2] = { 0, 0 };
        for (int i = 0; i < 16; i++) {
            source_t *s = g_src[i];
            if (!s || s->r + 1 >= (double) s->w) continue;
            const uint32_t q = (uint32_t) s->r; const float f = (float) (s->r - q);
            for (int c = 0; c < 2; c++) a[c] += s->ring[q % RING][c] * (1 - f) + s->ring[(q + 1) % RING][c] * f;
            s->r += (double) s->rate / OUT_RATE;
        }
        for (int c = 0; c < 2; c++) { float v = a[c] * 32767.0f; out[k * 2 + c] = (int16_t) (v > 32767 ? 32767 : v < -32768 ? -32768 : v); }
    }
    pthread_mutex_unlock(&g_snd);
    return n;
}

/* ---- picture ---- */
static uint32_t *g_px; static int g_w, g_h, g_new;
static void
pic_blit(int x, int y, int w, int h, int monitor)
{
    if (monitor == 0 && w > 0 && h > 0 && w <= 2048 && h <= 2048 && x >= 0 && y >= 0 && buffer32) {
        pthread_mutex_lock(&g_pic);
        if (!g_px) g_px = calloc(2048 * 2048, 4);
        for (int r = 0; r < h; r++) video_copy(g_px + (size_t) r * 2048, &buffer32->line[y + r][x], (size_t) w * 4);
        g_w = w; g_h = h; g_new = 1;
        pthread_mutex_unlock(&g_pic);
    }
    video_blit_complete_monitor(monitor);
}
int
pcb_picture(uint32_t *px, int mw, int mh, int *w, int *h)
{
    pthread_mutex_lock(&g_pic);
    const int n = g_new; g_new = 0; *w = g_w < mw ? g_w : mw; *h = g_h < mh ? g_h : mh;
    if (n) for (int y = 0; y < *h; y++) for (int x = 0; x < *w; x++) px[(size_t) y * (size_t) *w + (size_t) x] = g_px[(size_t) y * 2048 + (size_t) x] | 0xff000000u;
    pthread_mutex_unlock(&g_pic);
    return n;
}

/* ---- the calls from the app ---- */
/* 86Box ends the program when a guest does something it can't go on from; here the machine stops and says why */
static jmp_buf g_out; static __thread int g_inside; static int g_dead;
void
pocket_died(void)
{
    g_dead = 1; atomic_store(&g_off, 1);
    if (g_inside) longjmp(g_out, 1);
    for (;;) pause();
}
static int g_running; static uint64_t g_last_sec;
const char *
pcb_start(const char *dir, const char *config, const char *roms)
{
    if (g_dead) return "The PC stopped badly. Close PocketPlug and open it again.";
    if (g_running) return "The PC is running already.";
    snprintf(g_dir, sizeof g_dir, "%s", dir); snprintf(g_roms, sizeof g_roms, "%s", roms); g_error[0] = 0;
    char cfg[1100]; snprintf(cfg, sizeof cfg, "%s", config);
    char *av[] = { "86Box", "--vmpath", g_dir, "--rompath", g_roms, "--config", cfg, "--noconfirm", NULL };
    if (!pc_init(8, av)) return g_error[0] ? g_error : "The PC couldn't be set up.";
    if (!pc_init_roms()) return g_error[0] ? g_error : "The PC's BIOS files are missing.";
    if (getenv("PCB_LOG")) pocket_log = atoi(getenv("PCB_LOG"));
    pc_init_modules();
    for (int i = 1; i < GFXCARD_MAX; i++) gfxcard[i] = 0;
    is_quit = 0; is_cpu_thread = 1; cpu_thread_run = 1; atomic_store(&g_off, 0); timer_freq = 1000000000u;
    video_setblit(pic_blit);
    pc_reset_hard_init();
    plat_pause(0);
    g_running = 1; g_last_sec = now_ns();
    return NULL;
}
void
pcb_run_ms(int ms)
{
    if (!g_running || atomic_load(&g_off)) return;
    is_cpu_thread = 1;
    g_inside = 1;
    if (setjmp(g_out)) { g_inside = 0; g_running = 0; pthread_mutex_unlock(&g_blit); return; }
    for (int done = 0; done < ms && !atomic_load(&g_off); done += force_10ms ? 10 : 1) pc_run();
    if (now_ns() - g_last_sec >= 1000000000u) { g_last_sec = now_ns(); pc_onesec(); if (nvr_dosave) { nvr_save(); nvr_dosave = 0; } }
    g_inside = 0;
}
void pcb_reset(int hard) { if (hard) { atomic_store(&g_off, 0); cpu_thread_run = 1; pc_reset_hard(); } else pc_send_cad(); }
void pcb_flush(void) { if (g_running) { ide_wait_for_async_reads(); hdd_image_sync_all(); nvr_save(); config_save(); } }
void pcb_stop(void) { if (!g_running) return; pcb_flush(); g_running = 0; pc_close(NULL); endblit(); }
void pcb_key(int code, int down) { if (g_running) keyboard_input(down, (uint16_t) code); }
void
pcb_mouse(float dx, float dy, int wheel, int buttons)
{
    static float fx, fy;
    pthread_mutex_lock(&g_mouse);
    fx += dx; fy += dy; const int ix = (int) fx, iy = (int) fy; fx -= (float) ix; fy -= (float) iy;
    if (ix || iy) mouse_scale(ix, iy);
    if (wheel) mouse_set_z(wheel);
    mouse_set_buttons_ex(buttons);
    pthread_mutex_unlock(&g_mouse);
}
void
pcb_cdrom(int id, const char *path)
{
    if (!path || !*path) { cdrom_eject((uint8_t) id); return; }
    cdrom_t *d = &cdrom[id];
    strcpy(d->prev_image_path, d->image_path);
    if (d->ops && d->ops->close) d->ops->close(d->local);
    d->ops = NULL;
    cdrom_load(d, path, 0);
    if (d->insert) d->insert(d->priv);
}
int pcb_cd_empty(int id) { return cdrom[id].image_path[0] == 0; }
void
pcb_floppy(int id, const char *path, int wp)
{
    fdd_close(&drives[id]);
    drives[id].read_only = wp;
    if (path && *path) fdd_load(&drives[id], (char *) path);
}
int pcb_activity(void) { return atomic_exchange(&g_activity, 0); }
int pcb_powered_off(void) { return atomic_load(&g_off); }
const char *pcb_message(void) { return g_error; }
/* where the graphics card draws its pointer (its top left corner); 0: it draws none */
int
pcb_pointer(int *x, int *y)
{
    const svga_t *s = g_running ? svga_get_pri() : NULL;
    if (!s || !s->dac_hwcursor.ena) return 0;
    *x = s->dac_hwcursor.x + s->dac_hwcursor.xoff; *y = s->dac_hwcursor.y + s->dac_hwcursor.yoff;
    return 1;
}
