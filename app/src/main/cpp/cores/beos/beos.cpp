// PocketPlug - a 1997 Pentium PC for BeOS 5, on 86Box (see beos.h)
// SPDX-License-Identifier: GPL-2.0-or-later

#include "beos.h"
#include "../../common/dot_font.h"

#if defined(__LP64__)
#include "../../third_party/pcbox/plat/pcbox.h"
#include "beos_disk.h"
#include "seabios.h"
#include <algorithm>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <dirent.h>
#include <sys/stat.h>
#include <unistd.h>

namespace {
BeosCore* s_owner = nullptr;                                  // the engine runs one PC at a time

std::string baseOf(const std::string& p) { size_t i = p.rfind('/'); return i == std::string::npos ? p : p.substr(i + 1); }
long long sizeOf(const std::string& p) { struct stat st; return stat(p.c_str(), &st) == 0 && S_ISREG(st.st_mode) ? (long long)st.st_size : -1; }
void mkdirs(const std::string& p) { for (size_t i = 1; i <= p.size(); i++) if (i == p.size() || p[i] == '/') mkdir(p.substr(0, i).c_str(), 0755); }
bool writeFile(const std::string& p, const void* d, size_t n)
{
    FILE* f = fopen(p.c_str(), "wb");
    if (!f) return false;
    const bool ok = fwrite(d, 1, n, f) == n;
    return fclose(f) == 0 && ok;
}
std::string cacheDir()
{
    const char* tmp = getenv("TMPDIR");
    char cwd[512];
    return tmp && *tmp ? tmp : getcwd(cwd, sizeof cwd) ? cwd : ".";
}

// what BeOS runs from a disc of files (its start-up script looks for this file: beos_disk.cpp)
const char kUnpack[] = R"SH(# PocketPlug: unpacks the files on this disc into /boot/home/Games
G=/boot/home/Games
[ -d $G ] || mkdir -p $G
[ -e /boot/home/Desktop/Games ] || ln -s $G /boot/home/Desktop/Games
cd /PocketPlug
for f in *; do
	b=${f##*/}
	n="$G/${b%.*}"
	case "$b" in
	pp.sh) continue ;;
	*.zip|*.ZIP|*.Zip) mkdir -p "$n"; unzip -o -q "$f" -d "$n" ;;
	*.tar.gz) n="${n%.tar}"; mkdir -p "$n"; tar -xzf "$f" -C "$n" ;;
	*.tgz) mkdir -p "$n"; tar -xzf "$f" -C "$n" ;;
	*) cp "$f" "$G/"; continue ;;
	esac
	# a folder with one folder in it: once is enough
	set -- "$n"/*
	if [ $# = 1 ] && [ -d "$1" ]; then
		mv "$1" "$G/.pp" && rmdir "$n" && mv "$G/.pp" "$n"
	fi
done
cd /
sync
/boot/beos/system/Tracker $G &
exit 0
)SH";

const int kSpeeds[][2] = { { 100, 15 }, { 166, 25 }, { 200, 30 }, { 233, 35 } };   // MHz, bus multiplier x 10
const int kRam[] = { 64, 128, 256 };
}

BeosCore::BeosCore(bool freebsd) : m_bsd(freebsd) { m_frame.assign(size_t(kW) * kH, 0xff000000u); m_raw.resize(2048 * 2048); }
BeosCore::~BeosCore() { stop(); }

bool BeosCore::load(const std::vector<RomFile>&, std::string& error)
{
    m_dir = cacheDir() + (m_bsd ? "/freebsd" : "/beos");
    mkdirs(m_dir + "/pc/nvr");
    mkdirs(m_dir + "/roms/pocketpc");
    const std::vector<uint8_t> b = seabios();
    if (b.size() != 196608 || !writeFile(m_dir + "/roms/pocketpc/bios.bin", b.data(), 131072) || !writeFile(m_dir + "/roms/pocketpc/vgabios-matrox.bin", b.data() + 131072, 65536)) {
        error = "No room to unpack the PC's BIOS";
        return false;
    }
    return true;
}

void BeosCore::stop()
{
    if (s_owner == this && m_running) pcb_stop();
    if (s_owner == this) s_owner = nullptr;
    m_running = false;
}

bool BeosCore::start(std::string& error)
{
    if (s_owner && s_owner != this) { error = "Another PC is still running"; return false; }
    stop();
    m_acts.clear(); m_buttons = m_sent = m_finger = 0; m_ms = 0;
    if (m_hd.empty()) { error = m_bsd ? "NO FREEBSD YET" : "NO BEOS YET"; return false; }
    const int* sp = kSpeeds[std::max(0, std::min(3, m_speed))];
    const long long cyl = sizeOf(m_hd) / (16 * 63 * 512);
    if (cyl <= 0) { error = "THE HARD DISK IS MISSING"; return false; }
    char c[4096];
    snprintf(c, sizeof c,
        "[General]\nfdd_sounds_enabled = 0\nsound_type = int16\n[Machine]\nmachine = pocketpc\ncpu_family = %s\ncpu_speed = %d\ncpu_multi = %.1f\ncpu_use_dynarec = 1\n"
        "fpu_type = internal\nmem_size = %d\ntime_sync = local\n[Video]\ngfxcard = millennium\n[Input devices]\nmouse_type = ps2\nkeyboard_type = keyboard_ps2\n"
        "[Sound]\nsndcard = es1371\n[Storage controllers]\nhdc = internal\n[Hard disks]\nhdd_01_parameters = 63, 16, %lld, 0, ide\nhdd_01_fn = %s\nhdd_01_ide_channel = 0:0\n"
        "[Floppy and CD-ROM drives]\nfdd_01_type = 35_2hd\nfdd_01_turbo = 1\nfdd_01_fn = %s\nfdd_01_writeprot = 1\nfdd_02_type = none\ncdrom_01_parameters = 1, atapi\ncdrom_01_ide_channel = 0:1\n",
        sp[0] == 100 ? "pentium_p54c" : "pentium_p55c", sp[0] == 100 ? 100000000 : sp[0] == 166 ? 166666666 : sp[0] == 200 ? 200000000 : 233333333, sp[1] / 10.0,
        kRam[std::max(0, std::min(2, m_ram))] * 1024, cyl, m_hd.c_str(), m_boot.c_str());
    std::string cfg = c;
    if (!m_cd.empty()) cfg += "cdrom_01_image_path = " + m_cd + "\n";
    const std::string dir = m_dir + "/pc", file = dir + "/pc.cfg";
    if (!writeFile(file, cfg.data(), cfg.size())) { error = "NO ROOM ON THE PHONE"; return false; }
    if (const char* e = pcb_start(dir.c_str(), file.c_str(), (m_dir + "/roms").c_str())) { error = e; return false; }
    s_owner = this;
    m_running = true;
    m_stopped.clear();
    return true;
}

void BeosCore::reset()
{
    std::string error;
    if (!start(error)) m_stopped = error;
}

void BeosCore::setInputs(uint32_t pressed)
{
    const uint32_t b = (pressed >> 16 & 1) | (pressed >> 18 & 1) << 1 | (pressed >> 17 & 1) << 2 | m_finger;
    if (b == m_buttons) return;
    m_buttons = b;
    m_acts.push_back({ 1, 0, 0, b });
}

void BeosCore::setAnalog(int stick, float x, float y)
{
    if (!m_running) return;
    if (stick == 8) {
        // a finger that moves on only needs its newest place
        if (!m_acts.empty() && m_acts.back().kind == 0) { m_acts.back().x = x; m_acts.back().y = y; return; }
        m_acts.push_back({ 0, x, y, 0 });
        if (m_acts.size() == 1) { m_actMs = 0; m_stuck = 0; m_settle = 0; }
    } else if (stick == 9) pcb_mouse(x, y, 0, int(m_sent));
    else if (stick == 10) pcb_mouse(0, 0, int(y), int(m_sent));
    else if (stick == 11) {
        const uint32_t b = uint32_t(x);
        m_finger = b;
        if (b != m_buttons) { m_buttons = b; m_acts.push_back({ 1, 0, 0, b }); }
    }
}

void BeosCore::keyEvent(int code, bool down)
{
    if (m_running) pcb_key((code & 0x80) ? 0x100 | (code & 0x7f) : code, down);
}

// BeOS speeds the mouse up as it likes, so a place on the picture is reached by looking where the card draws the pointer and
// moving on until it is there; the buttons wait their turn behind it.
void BeosCore::pointer(int ms)
{
    if (m_acts.empty()) return;
    const Act a = m_acts.front();
    m_actMs += ms;
    auto next = [&] { m_acts.pop_front(); m_actMs = 0; m_stuck = 0; m_settle = 0; m_wait = 0; };
    if (a.kind == 1) {
        if (m_sent != a.buttons) { m_sent = a.buttons; pcb_mouse(0, 0, 0, int(m_sent)); return; }
        if (m_actMs >= 40) next();                            // long enough for the PC to notice
        return;
    }
    int px, py;
    if (!pcb_pointer(&px, &py)) { next(); return; }
    const int tx = int(std::lround(a.x * float(m_w - 1))), ty = int(std::lround(a.y * float(m_h - 1)));
    int dx = tx - px, dy = ty - py;
    if (abs(dx) <= 1 && abs(dy) <= 1) { if ((m_settle += ms) >= 24 || m_acts.size() == 1) next(); return; }
    m_settle = 0;
    // BeOS needs a moment to show a move before the next one is worked out from it
    if ((m_wait -= ms) > 0) return;
    m_wait = 28;
    if (px == m_lastX && py == m_lastY) m_stuck += m_wait; else m_stuck = 0;
    m_lastX = px; m_lastY = py;
    if (m_actMs > 1200 || m_stuck > 250) { next(); return; }
    // big steps are doubled or more by BeOS, small ones aren't
    auto step = [](int d) { const int m = abs(d); const int s = m > 160 ? 48 : m > 60 ? 20 : m > 2 ? std::max(1, m / 3) : m; return d < 0 ? -s : s; };
    pcb_mouse(float(step(dx)), float(step(dy)), 0, int(m_sent));
}

void BeosCore::runFrame()
{
    m_frames++;
    if (!m_running && m_stopped.empty()) reset();
    if (!m_stopped.empty()) {
        if (m_hd.empty()) message(m_bsd ? "NO FREEBSD YET" : "NO BEOS YET", m_bsd ? "TAP FILES AND ADD FREEBSD 4 DISC 2" : "TAP FILES AND ADD YOUR BEOS CD IMAGE");
        else message(m_stopped.c_str(), "MENU - RESET STARTS IT AGAIN");
        return;
    }
    m_ms += 1000.0 / 60.0;
    int ms = int(m_ms);
    m_ms -= ms;
    while (ms > 0) {
        const int n = std::min(ms, 12);
        pointer(n);
        pcb_run_ms(n);
        ms -= n;
    }
    if (pcb_powered_off()) {
        const std::string why = pcb_message();
        if (!why.empty()) fprintf(stderr, "[beos] %s\n", why.c_str());
        message("THE PC IS SWITCHED OFF", "MENU - RESET TURNS IT ON");
        return;
    }
    picture();
}

void BeosCore::picture()
{
    int w = 0, h = 0;
    if (!pcb_picture(m_raw.data(), 2048, 2048, &w, &h) || w < 16 || h < 16) return;
    m_w = w; m_h = h;
    if (w <= kW && h <= kH) {
        m_pw = w; m_ph = h;
        for (int y = 0; y < h; y++) memcpy(&m_frame[size_t(y) * kW], &m_raw[size_t(y) * size_t(w)], size_t(w) * 4);
        return;
    }
    // bigger desktops are drawn smaller, every new pixel the average of the ones under it
    const double k = std::min(double(kW) / w, double(kH) / h);
    m_pw = std::min(kW, int(w * k)); m_ph = std::min(kH, int(h * k));
    for (int y = 0; y < m_ph; y++) {
        const int y0 = y * h / m_ph, y1 = std::max(y0 + 1, (y + 1) * h / m_ph);
        for (int x = 0; x < m_pw; x++) {
            const int x0 = x * w / m_pw, x1 = std::max(x0 + 1, (x + 1) * w / m_pw);
            unsigned r = 0, g = 0, b = 0;
            for (int v = y0; v < y1; v++) for (int u = x0; u < x1; u++) { const uint32_t p = m_raw[size_t(v) * size_t(w) + size_t(u)]; r += p >> 16 & 255; g += p >> 8 & 255; b += p & 255; }
            const unsigned n = unsigned((y1 - y0) * (x1 - x0));
            m_frame[size_t(y) * kW + size_t(x)] = 0xff000000u | (r / n) << 16 | (g / n) << 8 | (b / n);
        }
    }
}

void BeosCore::message(const char* a, const char* b)
{
    m_pw = 640; m_ph = 480;
    for (int y = 0; y < 480; y++) std::fill_n(&m_frame[size_t(y) * kW], 640, 0xff000000u);
    const char* l[2] = { a, b };
    for (int i = 0; i < 2; i++) {
        const int s = 3;
        int w = 0;
        auto glyph = [](char c) -> const DotGlyph& { return DOT_FONT[0][(c >= 32 && c < 127 ? toupper(c) : '?') - 32]; };
        for (const char* c = l[i]; *c; c++) w += (glyph(*c).w + 1) * s;
        int x = std::max(4, (640 - w) / 2);
        const int y = 200 + i * 40;
        for (const char* c = l[i]; *c; c++) {
            const DotGlyph& g = glyph(*c);
            for (int r = 0; r < 7 * s; r++) for (int q = 0; q < g.w * s; q++)
                if ((g.row[r / s] >> (q / s) & 1) && x + q < 640) m_frame[size_t(y + r) * kW + size_t(x + q)] = 0xffc8c8c8u;
            x += (g.w + 1) * s;
        }
    }
}

size_t BeosCore::readAudio(int16_t* out, size_t maxSamples) { return m_running ? pcb_audio(out, maxSamples / 2) * 2 : 0; }

void BeosCore::setOption(int id, int value)
{
    if (id == 0) m_speed = value;
    if (id == 1) m_ram = value;
}

bool BeosCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive != 4 && sizeOf(path) < 0) { error = "Can't read " + baseOf(path); return false; }
    if (drive == 0) { m_boot = path; return true; }           // counts from the next start
    if (drive == 1) { if (m_running) pcb_floppy(0, path.c_str(), 0); return true; }
    if (drive == 2) {
        m_hd = path;
        if (m_running || !m_stopped.empty()) reset();
        return true;
    }
    if (drive == 3) {
        m_cd = path; m_files = false;
        if (m_running) pcb_cdrom(0, path.c_str());
        return true;
    }
    if (drive != 4) { error = "No such drive"; return false; }
    std::vector<DiscFile> files;
    const std::string sh = m_dir + "/pp.sh", iso = m_dir + "/files.iso";
    if (!m_bsd) {
        if (!writeFile(sh, kUnpack, sizeof kUnpack - 1)) { error = "No room on the phone"; return false; }
        files.push_back({ "pp.sh", sh });
    }
    if (DIR* d = opendir(path.c_str())) {
        while (dirent* e = readdir(d)) if (e->d_name[0] != '.') files.push_back({ e->d_name, path + "/" + e->d_name });
        closedir(d);
    }
    if (files.size() < (m_bsd ? 1 : 2)) { error = "No files to put on the disc"; return false; }
    if (m_running) pcb_cdrom(0, "");
    if (!makeIso(files, "Files", iso, error)) return false;
    m_cd = iso; m_files = true; m_filesDone = false;
    if (m_running) pcb_cdrom(0, iso.c_str());
    return true;
}

void BeosCore::mediaEject(int drive)
{
    if (drive == 3) { m_cd.clear(); m_files = false; if (m_running) pcb_cdrom(0, ""); }
    if (drive == 1 && m_running) pcb_floppy(0, m_boot.c_str(), 1);
}

// the disks and the BIOS's settings, written back (the app is being left)
bool BeosCore::mediaSave(int, const std::string&) { if (m_running) pcb_flush(); return m_running; }

int BeosCore::mediaActivity()
{
    int a = m_running ? pcb_activity() : 0;
    if (m_files && m_running && pcb_cd_empty(0)) { m_files = false; m_filesDone = true; m_cd.clear(); }
    if (m_filesDone) a |= 8;
    m_filesDone = false;
    return a | m_pw << 8 | m_ph << 19;
}

#else   // 32-bit processors: the engine is for 64-bit ones

BeosCore::BeosCore(bool freebsd) : m_bsd(freebsd) { m_frame.assign(size_t(kW) * kH, 0xff000000u); }
BeosCore::~BeosCore() {}
bool BeosCore::load(const std::vector<RomFile>&, std::string& error) { error = m_bsd ? "FreeBSD needs a 64-bit phone" : "BeOS needs a 64-bit phone"; return false; }
void BeosCore::stop() {}
bool BeosCore::start(std::string&) { return false; }
void BeosCore::reset() {}
void BeosCore::setInputs(uint32_t) {}
void BeosCore::setAnalog(int, float, float) {}
void BeosCore::keyEvent(int, bool) {}
void BeosCore::pointer(int) {}
void BeosCore::runFrame() {}
void BeosCore::picture() {}
void BeosCore::message(const char*, const char*) {}
size_t BeosCore::readAudio(int16_t*, size_t) { return 0; }
void BeosCore::setOption(int, int) {}
bool BeosCore::mediaInsert(int, const std::string&, std::string& error) { error = "BeOS needs a 64-bit phone"; return false; }
void BeosCore::mediaEject(int) {}
int BeosCore::mediaActivity() { return 0; }
bool BeosCore::mediaSave(int, const std::string&) { return false; }
#endif
