// PocketPlug - a CD-i disc. See disc.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "disc.h"
#include <algorithm>
#include <cctype>
#include <cstdlib>
#include <cstring>
#include <strings.h>

static uint64_t sizeOf(FILE* f) { fseeko(f, 0, SEEK_END); return uint64_t(ftello(f)); }
static bool ends(const std::string& s, const char* e) { size_t n = strlen(e); return s.size() >= n && !strcasecmp(s.c_str() + s.size() - n, e); }

void CdiDisc::close()
{
    for (FILE* f : m_files) fclose(f);
    m_files.clear(); m_chd.reset(); tracks.clear();
}

bool CdiDisc::open(const std::string& path, std::string& error)
{
    close();
    if (ends(path, ".chd")) {
        m_chd.reset(new ChdFile);
        if (!m_chd->open(path, error)) { close(); return false; }
        uint64_t at = 0; uint32_t lba = 0;
        for (int i = 0; i < 99; i++) {
            std::string s;
            char type[32] = "", sub[32] = "", pgtype[32] = "";
            int num = 0, frames = 0, pregap = 0;
            if (m_chd->metadata("CHT2", s, i)) { if (sscanf(s.c_str(), "TRACK:%d TYPE:%31s SUBTYPE:%31s FRAMES:%d PREGAP:%d PGTYPE:%31s", &num, type, sub, &frames, &pregap, pgtype) < 5) break; }
            else if (m_chd->metadata("CHTR", s, i)) { if (sscanf(s.c_str(), "TRACK:%d TYPE:%31s SUBTYPE:%31s FRAMES:%d", &num, type, sub, &frames) < 4) break; }
            else break;
            Track t;
            t.audio = !strcmp(type, "AUDIO");
            t.file = 0;
            // PGTYPE starting with V: the gap is stored with the track
            if (pgtype[0] != 'V' && i) { lba += uint32_t(pregap); pregap = 0; }
            if (!i) pregap = 0;
            t.start = lba + uint32_t(pregap); t.frames = uint32_t(std::max(0, frames - pregap)); t.at = (at + uint64_t(pregap)) * 2448; t.size = 2448;
            if (!t.audio && !strstr(type, "RAW")) t.size = 2048;            // (the frames are still 2448 apart)
            tracks.push_back(t);
            lba += uint32_t(frames); at += uint64_t((frames + 3) & ~3);
        }
        if (tracks.empty()) { error = "No CD in this .chd"; close(); return false; }
        return true;
    }
    if (ends(path, ".cue")) {
        FILE* f = fopen(path.c_str(), "rb");
        if (!f) { error = "Can't open the .cue"; return false; }
        std::string dir = path.substr(0, path.rfind('/') + 1);
        char raw[1024];
        uint32_t base = 0, added = 0;       // where the present file starts on the disc; gaps not in any file
        uint64_t bytes = 0;
        uint32_t size = 2352;
        bool ok = true;
        auto finishFile = [&] {
            if (tracks.empty() || m_files.empty()) return;
            for (size_t i = 0; i < tracks.size(); i++)
                if (tracks[i].file == int(m_files.size()) - 1 && (i + 1 == tracks.size() || tracks[i + 1].file != tracks[i].file))
                    tracks[i].frames = uint32_t((bytes - std::min(bytes, tracks[i].at)) / tracks[i].size);
        };
        while (fgets(raw, sizeof raw, f)) {
            char* p = raw; while (isspace(uint8_t(*p)) || uint8_t(*p) >= 0x80) p++;
            if (!strncasecmp(p, "FILE", 4)) {
                finishFile();
                if (!tracks.empty()) base = tracks.back().start + tracks.back().frames;
                char* a = strchr(p, '"'); std::string name;
                if (a) { char* b = strrchr(a + 1, '"'); if (b) name.assign(a + 1, b); }
                else { a = p + 4; while (isspace(uint8_t(*a))) a++; char* b = a; while (*b && !isspace(uint8_t(*b))) b++; name.assign(a, b); }
                FILE* d = !name.empty() && name[0] == '/' ? fopen(name.c_str(), "rb") : nullptr;
                size_t cut = name.find_last_of("/\\"); if (cut != std::string::npos) name.erase(0, cut + 1);
                if (!d) d = fopen((dir + name).c_str(), "rb");
                // a renamed pair: the .bin beside the .cue with its name
                if (!d && m_files.empty()) for (const char* e : { ".bin", ".BIN", ".img", ".iso" }) if ((d = fopen((path.substr(0, path.size() - 4) + e).c_str(), "rb"))) break;
                if (!d) { error = "The .cue wants " + name + ", which isn't beside it"; ok = false; break; }
                m_files.push_back(d); bytes = sizeOf(d); added = 0;
            } else if (!strncasecmp(p, "TRACK", 5) && !m_files.empty()) {
                Track t; t.file = int(m_files.size()) - 1;
                t.audio = strstr(p, "AUDIO") != nullptr;
                t.size = strstr(p, "2048") ? 2048 : strstr(p, "2336") ? 2336 : 2352; size = t.size;
                tracks.push_back(t);
            } else if (!strncasecmp(p, "PREGAP", 6) && !tracks.empty()) {
                int m = 0, s = 0, r = 0; if (sscanf(p + 6, "%d:%d:%d", &m, &s, &r) == 3) added += uint32_t((m * 60 + s) * 75 + r);
            } else if (!strncasecmp(p, "INDEX", 5) && !tracks.empty()) {
                int n = 0, m = 0, s = 0, r = 0;
                if (sscanf(p + 5, "%d %d:%d:%d", &n, &m, &s, &r) != 4 || n != 1) continue;
                uint32_t in = uint32_t((m * 60 + s) * 75 + r);
                Track& t = tracks.back();
                t.at = uint64_t(in) * size; t.start = base + added + in;
                if (tracks.size() > 1 && tracks[tracks.size() - 2].file == t.file) { Track& q = tracks[tracks.size() - 2]; q.frames = uint32_t((t.at - std::min(t.at, q.at)) / q.size); }
            }
        }
        fclose(f);
        if (ok) finishFile();
        if (ok && tracks.empty()) { error = "No tracks in the .cue"; ok = false; }
        if (!ok) close();
        return ok;
    }
    FILE* f = fopen(path.c_str(), "rb");
    if (!f) { error = "Can't open the disc"; return false; }
    m_files.push_back(f);
    uint64_t n = sizeOf(f);
    uint8_t head[16] = {};
    fseeko(f, 0, SEEK_SET);
    bool rawSectors = fread(head, 1, 16, f) == 16 && head[0] == 0 && head[1] == 0xff && head[10] == 0xff && head[11] == 0;
    Track t; t.file = 0; t.size = rawSectors || n % 2048 ? 2352 : 2048; t.frames = uint32_t(n / t.size);
    tracks.push_back(t);
    return true;
}

void CdiDisc::read(uint32_t lba, uint8_t* buf)
{
    memset(buf, 0, 2352);
    const Track* t = nullptr;
    for (auto& q : tracks) if (lba >= q.start && lba < q.start + q.frames) t = &q;
    if (!t) return;
    uint32_t n = lba - t->start;
    bool ok;
    uint8_t* to = buf + (t->size == 2048 ? 24 : t->size == 2336 ? 16 : 0);
    uint32_t len = t->size == 2448 ? 2352 : t->size;
    if (m_chd) ok = m_chd->read(t->at + uint64_t(n) * 2448, to, len);
    else { FILE* f = m_files[size_t(t->file)]; ok = !fseeko(f, off_t(t->at + uint64_t(n) * t->size), SEEK_SET) && fread(to, 1, len, f) == len; }
    if (!ok) { memset(buf, 0, 2352); return; }
    if (m_chd && t->audio) for (int i = 0; i < 2352; i += 2) std::swap(buf[i], buf[i + 1]);
    if (len == 2352) return;
    // an image without the sectors' heads: they're made up, as data of mode 2, form 1
    auto bcd = [](uint32_t v) { return uint8_t(v / 10 << 4 | v % 10); };
    memset(buf + 1, 0xff, 10);
    uint32_t a = lba + 150;
    buf[12] = bcd(a / 4500); buf[13] = bcd(a / 75 % 60); buf[14] = bcd(a % 75); buf[15] = 2;
    if (len == 2048) buf[18] = buf[22] = 8;
}

bool CdiDisc::isCdi()
{
    uint8_t b[2352];
    if (!present()) return false;
    read(tracks[0].start + 16, b);
    return std::search(b + 16, b + 120, "CD-RTOS", "CD-RTOS" + 7) != b + 120;
}
