// PocketPlug - MSX home computers (see msxpc.h)
// SPDX-License-Identifier: GPL-3.0-or-later

#include "msxpc.h"
#include "../../third_party/libretro_api/libretro_host.h"
#include "../../third_party/libretro_api/pp_retro.h"
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <sys/stat.h>

extern "C" const PpRetro* pp_bluemsx_api(void);
extern "C" const char* pp_bluemsx_list_api(size_t* size);
extern "C" bool pp_bluemsx_disk_api(const char* path);

namespace {
enum { K_RETURN = 39, K_CTRL = 40, K_LSHIFT = 53, K_COLON = 51, K_SEMICOLON = 50, K_COMMA = 61, K_2 = 13 };

bool put(const std::string& path, const void* data, size_t n)
{
    FILE* f = fopen(path.c_str(), "wb");
    if (!f) return false;
    bool ok = fwrite(data, 1, n, f) == n;
    return fclose(f) == 0 && ok;
}

// a machine for blueMSX: its config.ini, and which piece of which ROM each of its files is
struct Piece { const char* file; const char* rom; size_t at, size; };
struct Machine { const char* id; const char* name; const char* config; Piece pieces[7]; bool japanese; };
const Machine MACHINES[] = {
    { "hb75p", "MSX - Sony HB-75P",
      "[Video]\nversion=TMS9929A\nvram size=16kB\n[CMOS]\nEnable CMOS=0\nBattery Backed=0\n[Subslotted Slots]\nslot 0=0\nslot 1=0\nslot 2=0\nslot 3=0\n"
      "[External Slots]\nslot A=1 0\nslot B=3 0\n[FDC]\nCount=0\n[CPU]\nZ80 Frequency=3579545Hz\n[Board]\ntype=MSX\n[Slots]\n"
      "0 0 0 0 84 \"\" \"\"\n0 0 0 4 20 \"%bios.rom\" \"\"\n0 0 4 2 39 \"%note.rom\" \"\"\n2 0 0 8 23 \"\" \"\"\n",
      { { "bios.rom", "75pbios.ic42", 0, 0x8000 }, { "note.rom", "75pnote.ic44", 0, 0x4000 } }, false },
    { "hbf700p", "MSX2 - Sony HB-F700P",
      "[CMOS]\nEnable CMOS=1\nBattery Backed=1\n[Video]\nversion=V9938\nvram size=128kB\n[Subslotted Slots]\nslot 0=0\nslot 1=0\nslot 2=0\nslot 3=1\n"
      "[External Slots]\nslot A=1 0\nslot B=2 0\n[FDC]\nCount=1\n[CPU]\nZ80 Frequency=3579545Hz\n[Board]\ntype=MSX-S3527\n[Slots]\n"
      "0 0 0 0 84 \"\" \"\"\n0 0 0 4 20 \"%bios.rom\" \"\"\n3 0 0 2 20 \"%ext.rom\" \"\"\n3 0 2 4 65 \"%disk.rom\" \"\"\n3 3 0 32 22 \"\" \"\"\n",
      { { "bios.rom", "700pbios.rom.ic5", 0, 0x8000 }, { "ext.rom", "700pext.ic6", 0, 0x4000 }, { "disk.rom", "700pext.ic6", 0x4000, 0x4000 } }, false },
    { "hbf1xv", "MSX2+ - Sony HB-F1XV",
      "[Video]\nversion=V9958\nvram size=128kB\n[CMOS]\nEnable CMOS=1\nBattery Backed=1\n[Subslotted Slots]\nslot 0=1\nslot 1=0\nslot 2=0\nslot 3=1\n"
      "[External Slots]\nslot A=1 0\nslot B=2 0\n[FDC]\nCount=1\n[CPU]\nZ80 Frequency=3579545Hz\n[Board]\ntype=MSX-S1985\n[Slots]\n"
      "0 0 0 0 24 \"%kanji.rom\" \"\"\n0 0 0 0 33 \"\" \"\"\n0 0 0 0 84 \"\" \"\"\n0 0 0 0 32 \"\" \"\"\n0 0 0 4 20 \"%bios.rom\" \"\"\n0 3 0 6 40 \"%firm.rom\" \"\"\n"
      "3 0 0 8 22 \"\" \"\"\n3 1 0 2 20 \"%ext.rom\" \"\"\n3 1 2 4 42 \"%kdr.rom\" \"\"\n3 2 2 4 65 \"%disk.rom\" \"\"\n3 3 2 2 78 \"%music.rom\" \"\"\n",
      { { "bios.rom", "hb-f1xdj_main.rom", 0, 0x8000 }, { "ext.rom", "hb-f1xdj_main.rom", 0x8000, 0x4000 }, { "disk.rom", "hb-f1xdj_main.rom", 0xc000, 0x4000 },
        { "kdr.rom", "hb-f1xdj_main.rom", 0x10000, 0x8000 }, { "music.rom", "hb-f1xdj_main.rom", 0x18000, 0x4000 }, { "firm.rom", "f1xvfirm.rom", 0, 0x100000 }, { "kanji.rom", "f1xvkfn.rom", 0, 0x40000 } }, true },
};
const Machine& machine(const std::string& id) { for (auto& m : MACHINES) if (id == m.id) return m; return MACHINES[0]; }

std::string ending(const std::string& p) { std::string e = p.size() > 4 ? p.substr(p.rfind('.') == std::string::npos ? p.size() : p.rfind('.') + 1) : ""; for (auto& c : e) c = char(tolower((unsigned char)c)); return e; }
}

MsxPcCore::MsxPcCore(const std::string& id) : RetroHost(pp_bluemsx_api(), 640, 480), m_id(id)
{
    set("bluemsx_msxtype", machine(id).name);
    set("bluemsx_overscan", "disabled");                  // (blueMSX's word for: show the border)
    set("bluemsx_vdp_synctype", "Auto"); set("bluemsx_nospritelimits", "OFF"); set("bluemsx_ym2413_enable", "enabled");
    set("bluemsx_cartmapper", "Auto"); set("bluemsx_auto_rewind_cas", "ON"); set("bluemsx_sound_io_enable", "enabled");
}

bool MsxPcCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    const char* tmp = getenv("TMPDIR");
    std::string root = std::string(tmp && *tmp ? tmp : "/tmp") + "/msx_" + m_id;
    const Machine& m = machine(m_id);
    std::string dir = root + "/Machines/" + m.name;
    for (auto& d : { root, root + "/Machines", root + "/Databases", dir, root + "/saves" }) mkdir(d.c_str(), 0700);
    for (auto& p : m.pieces) {
        if (!p.file) break;
        const RomFile* r = nullptr;
        for (auto& f : roms) if (f.name == p.rom) r = &f;
        if (!r || r->data.size() < p.at + p.size) { error = std::string(p.rom) + " is missing"; return false; }
        if (!put(dir + "/" + p.file, r->data.data() + p.at, p.size)) { error = "No room for the computer's files"; return false; }
    }
    // the ROMs' names in config.ini go by blueMSX's folder
    m_config.clear();
    for (const char* c = m.config; *c; c++) if (*c == '%') m_config += dir + "/"; else m_config += *c;
    m_configFile = dir + "/config.ini";
    size_t n; const char* list = pp_bluemsx_list_api(&n);
    if (!put(root + "/Databases/msxromdb.xml", list, n)) { error = "No room for the computer's files"; return false; }
    m_system = root; m_saves = root + "/saves";
    return boot("", error);
}

bool MsxPcCore::boot(const std::string& path, std::string& error)
{
    stop();
    std::memset(m_down, 0, sizeof m_down);
    m_typing.clear(); m_line.clear(); m_game = path;
    // for a tape blueMSX puts its own loader in the BIOS (kind 66), so that it takes a moment and not minutes. The HB-75P's
    // own notebook program would come up before BASIC then
    std::string cfg = m_config;
    if (ending(path) == "cas") {
        if (size_t a = cfg.find("0 0 0 4 20 "); a != std::string::npos) cfg.replace(a + 8, 2, "66");
        if (size_t a = cfg.find("0 0 4 2 39 "); a != std::string::npos) cfg.erase(a, cfg.find('\n', a) + 1 - a);
    }
    if (!put(m_configFile, cfg.data(), cfg.size())) { error = "No room for the computer's files"; return false; }
    if (!start(path, nullptr, error)) return false;
    if (ending(path) == "cas") {
        // what kind of file comes first says how it is loaded
        uint8_t d[32] = {};
        if (FILE* f = fopen(path.c_str(), "rb")) { size_t got = fread(d, 1, sizeof d, f); (void)got; fclose(f); }
        m_line = d[8] == 0xd3 ? "CLOAD\rRUN" : d[8] == 0xd0 ? "BLOAD\"CAS:\",R" : "RUN\"CAS:\"";
        m_wait = 60 * (m_id == "hbf1xv" ? 14 : 6);
    }
    return true;
}

void MsxPcCore::type(const std::string& s)
{
    static const char* letters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    static const int8_t at[26] = { 41, 58, 56, 43, 29, 44, 45, 46, 34, 47, 48, 49, 60, 59, 35, 36, 27, 30, 42, 31, 33, 57, 28, 55, 32, 54 };
    bool jp = machine(m_id).japanese;
    for (char c : s) {
        const char* l = c ? strchr(letters, c) : nullptr;
        if (l) m_typing.push_back({ at[l - letters], false });
        else if (c == '\r') m_typing.push_back({ K_RETURN, false });
        else if (c == ',') m_typing.push_back({ K_COMMA, false });
        else if (c == '"') m_typing.push_back(jp ? Stroke { K_2, true } : Stroke { K_COLON, true });
        else if (c == ':') m_typing.push_back(jp ? Stroke { K_COLON, false } : Stroke { K_SEMICOLON, true });
    }
}

void MsxPcCore::reset() { std::string e, g = m_game; if (mine()) boot(g, e); }

void MsxPcCore::runFrame()
{
    if (m_wait > 0 && !--m_wait) {
        if (!m_line.empty()) { type(m_line + "\r"); m_line.clear(); m_wait = 1; }
        else if (!m_typing.empty()) {
            // eight frames for each key: pressed, then let go
            static int phase = 0;
            auto k = m_typing.front();
            m_down[k.key] = phase == 0; m_down[K_LSHIFT] = k.shift && phase == 0;
            if (phase == 1) m_typing.pop_front();
            phase ^= 1; m_wait = m_typing.empty() && !phase ? 0 : k.key == K_RETURN && !phase ? 60 : 4;
        }
    }
    RetroHost::runFrame();
}

void MsxPcCore::keyEvent(int code, bool down) { if (code > 0 && code < 96) m_down[code] = down; }

int16_t MsxPcCore::input(unsigned port, unsigned device, unsigned, unsigned id)
{
    static const int8_t bit[9] = { 5, -1, -1, -1, 0, 1, 2, 3, 4 };       // libretro's B is the second trigger, A the first
    if (device == RETRO_DEVICE_KEYBOARD) {
        if (id > 0 && id < 96 && m_down[id]) return 1;
        for (int i = 0; i < 6; i++) if (m_padKeys[i] && m_padKeys[i] == id && m_in >> i & 1) return 1;
        return 0;
    }
    if (device != RETRO_DEVICE_JOYPAD || port > 1 || id > 8 || bit[id] < 0) return 0;
    if (port == 0 && m_padKeys[bit[id]]) return 0;
    return m_in >> (port * 16 + unsigned(bit[id])) & 1;
}

bool MsxPcCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 8) { m_saves = path; return true; }
    if (drive == 0) return boot(path, error);
    if (drive == 1 && mine()) { if (pp_bluemsx_disk_api(path.empty() ? nullptr : path.c_str())) return true; error = "This disk can't be read"; return false; }
    error = "No drives"; return false;
}

void MsxPcCore::setOption(int id, int value)
{
    if (id == 0) { int i = value >> 8 & 7; if (i < 6) m_padKeys[i] = uint8_t(value); }
    if (id == 1) set("bluemsx_vdp_synctype", value == 1 ? "50Hz" : value == 2 ? "60Hz" : "Auto");
}

void MsxPcCore::memory(std::vector<MemRegion>& out) { size_t n; if (auto* p = static_cast<const uint8_t*>(mem(RETRO_MEMORY_SYSTEM_RAM, n))) out.push_back({ "ram", p, n }); }
