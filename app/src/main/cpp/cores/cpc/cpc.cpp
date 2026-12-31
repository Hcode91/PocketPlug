// PocketPlug - Amstrad CPC 464 and CPC 6128. See cpc.h.
// SPDX-License-Identifier: GPL-3.0-or-later

#include "cpc.h"
#include "../../third_party/libretro_api/libretro_host.h"
#include "../../third_party/libretro_api/pp_retro.h"
#include <cstdlib>
#include <cstring>
#include <sys/stat.h>

extern "C" {
const PpRetro* pp_cap32_api(void);
void pp_cap32_rom_api(int which, const uint8_t* data, size_t size);
void pp_cap32_ddi_api(int on);
void pp_cap32_keys_api(const uint8_t* rows);
void pp_cap32_flush_api(void);
bool pp_cap32_disk_api(int drive, const char* path);
bool pp_cap32_tape_api(const char* path);
void pp_cap32_deck_api(int what);
int pp_cap32_state_api(void);
}

namespace {
std::string ending(const std::string& p) { size_t d = p.find_last_of('.'); std::string e = d == std::string::npos ? "" : p.substr(d + 1); for (char& c : e) c = char(tolower(c)); return e; }
}

CpcCore::CpcCore(bool cpc464) : RetroHost(pp_cap32_api(), 768, 272), m_464(cpc464)
{
}

bool CpcCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    const char* os = m_464 ? "cpc464.rom" : "cpc6128.rom";
    bool have = false;
    for (auto& r : roms) {
        if (r.name == os && r.data.size() == 0x8000) { pp_cap32_rom_api(m_464 ? 0 : 2, r.data.data(), r.data.size()); have = true; }
        if (r.name == "cpcados.rom" && r.data.size() == 0x4000) { pp_cap32_rom_api(3, r.data.data(), r.data.size()); m_dos = true; }
    }
    if (!have || (!m_464 && !m_dos)) { error = m_464 ? "Missing cpc464.rom (from the cpc464 zip)" : "Missing cpc6128.rom or cpcados.rom (from the cpc6128 zip)"; return false; }
    const char* tmp = getenv("TMPDIR");
    m_saves = std::string(tmp && *tmp ? tmp : "/tmp") + "/cpc";
    mkdir(m_saves.c_str(), 0700);
    return boot("", error);
}

bool CpcCore::boot(const std::string& path, std::string& error)
{
    std::string e = ending(path);
    if (e == "dsk" && !m_dos) { error = "Disks need cpcados.rom as well (from the cpc6128 zip)"; return false; }
    if (mine()) pp_cap32_flush_api();
    stop();
    bool cart = e == "cpr";
    set("cap32_model", cart ? "6128+" : m_464 ? "464" : "6128"); set("cap32_ram", m_464 && !cart ? "64" : "128");
    std::memset(m_down, 0xff, sizeof m_down);
    pp_cap32_ddi_api(e == "dsk");
    m_game = path;
    return start(path, nullptr, error);
}

void CpcCore::reset() { std::string e, g = m_game; if (mine()) boot(g, e); }

void CpcCore::runFrame()
{
    if (mine()) {
        uint8_t rows[10];
        std::memcpy(rows, m_down, sizeof rows);
        static const uint8_t bit[6] = { 0, 1, 2, 3, 5, 4 };       // the CPC's first fire button is the higher one
        for (int i = 0; i < 6; i++) { if (m_in >> i & 1) rows[9] &= uint8_t(~(1 << bit[i])); if (m_in >> (16 + i) & 1) rows[6] &= uint8_t(~(1 << bit[i])); }
        pp_cap32_keys_api(rows);
    }
    RetroHost::runFrame();
}

void CpcCore::keyEvent(int code, bool down)
{
    if (code < 0 || code >= 80) return;
    if (down) m_down[code >> 3] &= uint8_t(~(1 << (code & 7))); else m_down[code >> 3] |= uint8_t(1 << (code & 7));
}

void CpcCore::setOption(int id, int value)
{
    if (id == 1) reset();
    else if (id == 2) set("cap32_scr_tube", value ? "green" : "color");
    else if (id == 3 && mine()) pp_cap32_deck_api(value);
    else if (id == 4) set("cap32_tape_fastload", value ? "maximum" : "disabled");
}

int CpcCore::mediaActivity()
{
    int a = RetroHost::mediaActivity(), s = mine() ? pp_cap32_state_api() : 0;
    return a | (s & 4 ? 1 << 29 : 0) | (s & 1 ? 1 << 30 : 0);
}

bool CpcCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 8) { m_saves = path; std::string g = m_game; return boot(g, error); }
    if (drive == 0) return boot(path, error);
    if (!mine()) return false;
    const char* p = path.empty() ? nullptr : path.c_str();
    if (drive == 1 && ending(path) == "cdt") { if (pp_cap32_tape_api(p)) return true; error = "This tape can't be read"; return false; }
    if (drive == 1 || drive == 3) { if (pp_cap32_disk_api(drive == 3, p)) return true; error = "This disk can't be read"; return false; }
    error = "No such drive";
    return false;
}
bool CpcCore::mediaSave(int, const std::string&) { if (mine()) pp_cap32_flush_api(); return mine(); }
void CpcCore::mediaEject(int drive) { if (mine()) pp_cap32_disk_api(drive == 3, nullptr); }
void CpcCore::memory(std::vector<MemRegion>& out) { size_t n; if (auto* p = static_cast<const uint8_t*>(mem(RETRO_MEMORY_SYSTEM_RAM, n))) out.push_back({ "ram", p, n }); }
