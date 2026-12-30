// PocketPlug - turning the user's BeOS disc into the PC's hard disk, and their files into a CD BeOS can read (see beos_disk.h)
// SPDX-License-Identifier: BSD-3-Clause
//
// A BeOS CD has a session for each processor, each a BFS volume; the copies people have are often one flat file of all
// sessions, in which BeOS can't find its volume any more. As a hard disk it can. BFS (Dominic Giampaolo's "Practical File
// System Design" describes it): a superblock 512 bytes into the volume, then the block bitmap, then the journal. The bitmap
// has room for a whole number of allocation groups; to grow the volume further, the bitmap takes blocks from the journal's
// start and the journal gets that much shorter (it is empty on a volume that was closed properly, which is checked).
#include "beos_disk.h"
#include <algorithm>
#include <cstdio>
#include <cstring>
#include <sys/stat.h>
#include <sys/types.h>
#include <unistd.h>

namespace {
uint32_t rd32(const uint8_t* p) { return uint32_t(p[0]) | uint32_t(p[1]) << 8 | uint32_t(p[2]) << 16 | uint32_t(p[3]) << 24; }
uint64_t rd64(const uint8_t* p) { return rd32(p) | uint64_t(rd32(p + 4)) << 32; }
void wr16(uint8_t* p, uint32_t v) { p[0] = uint8_t(v); p[1] = uint8_t(v >> 8); }
void wr32(uint8_t* p, uint32_t v) { wr16(p, v); wr16(p + 2, v >> 16); }
void wr64(uint8_t* p, uint64_t v) { wr32(p, uint32_t(v)); wr32(p + 4, uint32_t(v >> 32)); }

// the disc as plain 2048-byte sectors, whatever the image holds around them
class Disc {
public:
    ~Disc() { if (m_f) fclose(m_f); }
    bool open(const std::string& path)
    {
        m_f = fopen(path.c_str(), "rb");
        if (!m_f) return false;
        fseeko(m_f, 0, SEEK_END);
        m_bytes = ftello(m_f);
        static const uint8_t kSync[12] = { 0, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 0 };
        uint8_t h[16] = {};
        fseeko(m_f, 0, SEEK_SET);
        if (fread(h, 1, 16, m_f) == 16 && !memcmp(h, kSync, 12)) { m_step = 2352; m_skip = h[15] == 2 ? 24 : 16; }
        else if (m_bytes % 2048 && m_bytes % 2336 == 0) { m_step = 2336; m_skip = 8; }
        m_size = m_step == 2048 ? m_bytes : m_bytes / m_step * 2048;
        return true;
    }
    int64_t size() const { return m_size; }
    bool read(int64_t at, uint8_t* dst, size_t n)
    {
        if (at < 0 || at + int64_t(n) > m_size) return false;
        if (m_step == 2048) return !fseeko(m_f, at, SEEK_SET) && fread(dst, 1, n, m_f) == n;
        while (n) {
            const int64_t s = at / 2048; const size_t o = size_t(at % 2048), k = std::min(n, 2048 - o);
            if (fseeko(m_f, s * m_step + m_skip + int64_t(o), SEEK_SET) || fread(dst, 1, k, m_f) != k) return false;
            dst += k; at += int64_t(k); n -= k;
        }
        return true;
    }
private:
    FILE* m_f = nullptr;
    int64_t m_bytes = 0, m_size = 0;
    int m_step = 2048, m_skip = 0;
};

// the superblock's fields, 512 bytes into the volume
constexpr int kName = 0, kMagic1 = 32, kOrder = 36, kBlock = 40, kBlockShift = 44, kBlocks = 48, kUsed = 56, kInode = 64, kMagic2 = 68,
    kBpag = 72, kAgShift = 76, kGroups = 80, kFlags = 84, kLogRun = 88, kLogStart = 96, kLogEnd = 104, kMagic3 = 112;

bool intelVolume(const uint8_t* s)
{
    const uint32_t b = rd32(s + kBlock);
    return rd32(s + kMagic1) == 0x42465331 && rd32(s + kOrder) == 0x42494745 && rd32(s + kMagic2) == 0xdd121031 && rd32(s + kMagic3) == 0x15b6830e
        && (b == 1024 || b == 2048 || b == 4096 || b == 8192) && 1u << rd32(s + kBlockShift) == b;
}

// BeOS's own start-up script gets a helper: it looks for a disc made by makeIso() and unpacks what's on it (the disc's pp.sh says
// how). A file can't easily be added to a BFS volume from outside, but the script begins with a long comment that has the room:
// the comment and one more line are written over, and the file keeps its length.
const char kHead[] = "# Do not edit or change this file.\n#\n";
const char kHeadEnd[] = "# there.\n#\n\n# ++++++++++\n#\tfunction: launch executable_path [ thread_to_wait_for ]\n# +++++\n";
const char kHelper[] =
    "# PocketPlug: the first screen size, then unpacking the app's discs\n"
    "S=/boot/home/config/settings/app_server_settings\n"
    "[ -f $S ]||{ echo \"Device /dev/graphics/102b_0519_000200\nWorkspaces 9 {\"\n"
    "for i in 0 1 2 3 4 5 6 7 8;do echo \"Workspace $i {\ntiming 39772 800 840 968 1056 600 601 605 628 0x60000000\n"
    "colorspace 5\nvirtual 800 600\nflags 31\ncolor 336698\n}\";done;echo \"}\";}>$S\n"
    "pp() {\n"
    "D=/dev/disk/ide/atapi/0/slave/0/raw;M=/PocketPlug;mkdir $M\n"
    "while sleep 4;do\n"
    "mount -ro -t iso9660 $D $M||continue\n"
    "X=;[ -f $M/pp.sh ]&&sh $M/pp.sh&&X=1\n"
    "unmount $M;[ $X ]&&eject $D\n"
    "done\n"
    "}\n";
const char kCall[] = "\t# finish up after an installation\n";

// the hard disk's first sector: starts the disc's own start floppy, which finds the volume
const uint8_t kMbr[] = {
    0xfa, 0x31, 0xc0, 0x8e, 0xd0, 0xbc, 0x00, 0x7c, 0x8e, 0xd8, 0x8e, 0xc0, 0xfb, 0xfc, 0xbe, 0x00, 0x7c, 0xbf, 0x00, 0x06, 0xb9, 0x00, 0x01, 0xf3, 0xa5,
    0xea, 0x1e, 0x06, 0x00, 0x00,                       // jump to the copy at 0:61e
    0xbe, 0x05, 0x00,                                   // five tries
    0x31, 0xd2, 0x31, 0xc0, 0xcd, 0x13,                 // reset drive A
    0xb8, 0x01, 0x02, 0xbb, 0x00, 0x7c, 0xb9, 0x01, 0x00, 0x31, 0xd2, 0xcd, 0x13, // read its first sector
    0x73, 0x05, 0x4e, 0x75, 0xe8, 0xcd, 0x18,
    0x31, 0xd2, 0xea, 0x00, 0x7c, 0x00, 0x00 };
}

bool beosFind(const std::string& path, BeosDisc& out, std::string& error, const std::function<void(int)>& progress)
{
    Disc d;
    if (!d.open(path)) { error = "Can't read the disc image"; return false; }
    out = BeosDisc();
    uint8_t s[2048];
    // the start floppy: the CD's boot record names a catalog, whose first entry is the floppy
    for (int64_t vd = 17; vd < 32; vd++) {
        if (!d.read(vd * 2048, s, 2048) || memcmp(s + 1, "CD001", 5)) break;
        if (s[0] != 0 || memcmp(s + 7, "EL TORITO", 9)) continue;
        const int64_t cat = rd32(s + 0x47);
        if (!d.read(cat * 2048, s, 2048) || s[0] != 1 || s[32] != 0x88) break;
        const int kind = s[33] & 15;
        out.boot.resize(kind == 1 ? 1228800 : 1474560);
        if ((kind != 1 && kind != 2) || !d.read(int64_t(rd32(s + 40)) * 2048, out.boot.data(), out.boot.size())) out.boot.clear();
        break;
    }
    // the volumes: at any 512-byte step (a session needn't start on one of the file's 2048-byte steps)
    std::vector<uint8_t> buf(1 << 20);
    int last = -1;
    for (int64_t at = 0; at < d.size(); at += int64_t(buf.size())) {
        const size_t n = size_t(std::min<int64_t>(int64_t(buf.size()), d.size() - at));
        if (!d.read(at, buf.data(), n)) break;
        for (size_t i = 0; i + 512 <= n; i += 512) {
            const uint8_t* p = &buf[i];
            if (p[kMagic1 + 1] != 'S' && p[kMagic1 + 1] != 'F') continue;
            if (!memcmp(p + kMagic1, "BFS1", 4) && !memcmp(p + kOrder, "BIGE", 4)) out.powerPc = true;
            if (!intelVolume(p)) continue;
            const int64_t size = int64_t(rd64(p + kBlocks)) * rd32(p + kBlock);
            if (size > out.volumeSize && at + int64_t(i) >= 512) {
                out.volume = at + int64_t(i) - 512;
                out.volumeSize = size;
                out.name.assign(reinterpret_cast<const char*>(p), strnlen(reinterpret_cast<const char*>(p), 32));
            }
        }
        const int pc = int(at * 100 / std::max<int64_t>(1, d.size()));
        if (progress && pc != last) progress(last = pc);
    }
    if (out.volume < 0) {
        error = out.powerPc ? "This disc only has BeOS for PowerPC; a PC needs the Intel (x86) one" : "There's no Intel (x86) BeOS on this disc";
        return false;
    }
    if (out.volume + out.volumeSize > d.size() + 65536) { error = "This disc image is cut short: part of BeOS is missing"; return false; }
    return true;
}

bool beosMakeDisk(const std::string& path, const BeosDisc& bd, const std::string& outPath, int diskMb, std::string& error, const std::function<void(int)>& progress)
{
    Disc d;
    if (!d.open(path)) { error = "Can't read the disc image"; return false; }
    FILE* f = fopen(outPath.c_str(), "wb");
    if (!f) { error = "Can't write the hard disk"; return false; }
    bool ok = true;
    std::vector<uint8_t> buf(1 << 20);
    const int64_t first = 63 * 512;
    int last = -1;
    int64_t script = -1;
    std::string tail;                         // the end of the block before, for a script across two blocks
    ok = !fseeko(f, first, SEEK_SET);
    for (int64_t at = 0; ok && at < bd.volumeSize;) {
        size_t n = size_t(std::min<int64_t>(int64_t(buf.size()), bd.volumeSize - at));
        if (bd.volume + at + int64_t(n) > d.size()) {
            // a last few blocks missing at the image's end
            const int64_t have = std::max<int64_t>(0, d.size() - bd.volume - at);
            std::fill(buf.begin(), buf.end(), uint8_t(0));
            if (have && !d.read(bd.volume + at, buf.data(), size_t(have))) ok = false;
        } else if (!d.read(bd.volume + at, buf.data(), n)) ok = false;
        if (at == 0 && n >= 1024) {
            // grow the volume
            uint8_t* s = &buf[512];
            const uint32_t bs = rd32(s + kBlock), shift = rd32(s + kAgShift), groups = rd32(s + kGroups), bpag = rd32(s + kBpag);
            const uint32_t logStart = rd32(s + kLogRun + 4) & 0xffff, logLen = rd32(s + kLogRun + 4) >> 16;
            const bool clean = rd64(s + kLogStart) == rd64(s + kLogEnd);
            const uint64_t perGroup = 1ull << shift;
            uint64_t want = std::min<uint64_t>(uint64_t(diskMb) << 20, 3800ull << 20) / bs;
            if (clean && rd32(s + kLogRun) == 0 && logStart == 1 + groups * bpag && logLen > 256 && want > rd64(s + kBlocks)) {
                uint64_t g = (want + perGroup - 1) / perGroup, extra = (g - groups) * bpag;
                if (g > groups) {
                    if (extra > logLen - 256u) { extra = (logLen - 256u) / bpag * bpag; g = groups + extra / bpag; }
                    want = std::min<uint64_t>(want, g * perGroup);
                    // the new groups' bitmaps: all free
                    const uint64_t zero = uint64_t(logStart) * bs, len = extra * bs;
                    if (zero + len <= n) {
                        memset(&buf[size_t(zero)], 0, size_t(len));
                        wr32(s + kGroups, uint32_t(g));
                        wr16(s + kLogRun + 4, uint32_t(logStart + extra));
                        wr16(s + kLogRun + 6, uint32_t(logLen - extra));
                        wr64(s + kLogStart, 0); wr64(s + kLogEnd, 0);
                        wr64(s + kBlocks, want);
                    }
                } else wr64(s + kBlocks, want);
            }
        }
        if (ok && script < 0) {
            const std::string look = tail + std::string(buf.begin(), buf.begin() + long(n));
            const size_t p = look.find("# This is the system startup file.");
            if (p != std::string::npos) script = at - int64_t(tail.size()) + int64_t(p);
            tail = look.substr(look.size() > 64 ? look.size() - 64 : 0);
        }
        if (ok && fwrite(buf.data(), 1, n, f) != n) ok = false;
        at += int64_t(n);
        const int pc = int(at * 100 / bd.volumeSize);
        if (progress && pc != last) progress(last = pc);
    }
    // the helper in the start-up script
    if (ok && script >= 0 && script + 8192 < bd.volumeSize) {
        std::string t(8192, '\0');
        if (d.read(bd.volume + script, reinterpret_cast<uint8_t*>(&t[0]), t.size())) {
            t.resize(strnlen(t.c_str(), t.size()));
            const size_t a = t.find(kHead), b = t.find(kHeadEnd), c = t.find(kCall);
            if (a != std::string::npos && b != std::string::npos && c != std::string::npos && b > a && c > b) {
                const size_t room = b + strlen(kHeadEnd) - a;
                std::string h = kHelper;
                if (h.size() + 2 <= room) {
                    h += std::string(room - h.size() - 1, '#') + "\n";
                    t.replace(a, room, h);
                    std::string l = "\tpp &";
                    l += std::string(strlen(kCall) - l.size() - 1, ' ') + "\n";
                    t.replace(c, strlen(kCall), l);
                    ok = !fseeko(f, first + script, SEEK_SET) && fwrite(t.data(), 1, t.size(), f) == t.size();
                }
            }
        }
    }
    // whole cylinders of 16 heads x 63 sectors, with the volume as the only partition
    const int64_t cyl = 16 * 63 * 512;
    int64_t size = std::max<int64_t>(first + bd.volumeSize, (int64_t(diskMb) << 20) + first);
    size = (size + cyl - 1) / cyl * cyl;
    uint8_t m[512] = {};
    memcpy(m, kMbr, sizeof kMbr);
    uint8_t* e = m + 446;
    e[0] = 0x80; e[1] = 1; e[2] = 1; e[3] = 0; e[4] = 0xeb; e[5] = 254; e[6] = 255; e[7] = 255;
    wr32(e + 8, 63);
    wr32(e + 12, uint32_t(size / 512 - 63));
    m[510] = 0x55; m[511] = 0xaa;
    ok = ok && !fseeko(f, 0, SEEK_SET) && fwrite(m, 1, 512, f) == 512 && !fflush(f) && !ftruncate(fileno(f), size);
    if (fclose(f)) ok = false;
    if (!ok) { remove(outPath.c_str()); error = "Couldn't write the hard disk: the phone may be out of space"; }
    return ok;
}

// ---- ISO 9660 ----

namespace {
struct Entry { std::string iso; std::vector<uint16_t> uni; std::string path; uint32_t sector = 0; uint64_t size = 0; };

void both32(uint8_t* p, uint32_t v) { wr32(p, v); for (int i = 0; i < 4; i++) p[4 + i] = uint8_t(v >> (24 - i * 8)); }
void both16(uint8_t* p, uint32_t v) { wr16(p, v); p[2] = uint8_t(v >> 8); p[3] = uint8_t(v); }

std::vector<uint8_t> record(uint32_t sector, uint32_t size, bool dir, const std::string& name)
{
    std::vector<uint8_t> r(33 + name.size() + (name.size() % 2 == 0));
    r[0] = uint8_t(r.size());
    both32(&r[2], sector); both32(&r[10], size);
    const uint8_t date[7] = { 100, 3, 28, 12, 0, 0, 0 };
    memcpy(&r[18], date, 7);
    r[25] = dir ? 2 : 0;
    both16(&r[28], 1);
    r[32] = uint8_t(name.size());
    memcpy(&r[33], name.data(), name.size());
    return r;
}

std::vector<uint16_t> utf16(const std::string& s)
{
    std::vector<uint16_t> o;
    for (size_t i = 0; i < s.size();) {
        const uint8_t c = uint8_t(s[i]);
        const int n = c < 0x80 ? 1 : c >> 5 == 6 ? 2 : c >> 4 == 14 ? 3 : c >> 3 == 30 ? 4 : 1;
        uint32_t v = n == 1 ? c : c & (0xff >> (n + 1));
        for (int k = 1; k < n && i + size_t(k) < s.size(); k++) v = v << 6 | (uint8_t(s[i + size_t(k)]) & 63);
        i += size_t(n);
        if (v >= 0x10000 || v < 32 || strchr("*/:;?\\", int(v < 128 ? v : 'a'))) v = '_';
        o.push_back(uint16_t(v));
    }
    return o;
}
}

bool makeIso(const std::vector<DiscFile>& files, const std::string& label, const std::string& out, std::string& error)
{
    std::vector<Entry> es;
    for (auto& f : files) {
        struct stat st;
        if (stat(f.path.c_str(), &st) || !S_ISREG(st.st_mode)) continue;
        Entry e;
        e.path = f.path; e.size = uint64_t(st.st_size);
        const size_t dot = f.name.rfind('.');
        std::string a = f.name.substr(0, dot), b = dot == std::string::npos ? "" : f.name.substr(dot + 1);
        auto tidy = [](std::string s, size_t n) { for (char& c : s) c = isalnum(uint8_t(c)) ? char(toupper(uint8_t(c))) : '_'; return s.substr(0, n); };
        e.iso = tidy(a, 24); if (e.iso.empty()) e.iso = "FILE";
        const std::string stem = e.iso, ext = "." + tidy(b, 3) + ";1";
        for (int n = 2; ; n++) {
            const std::string t = e.iso + ext;
            if (std::none_of(es.begin(), es.end(), [&](const Entry& x) { return x.iso == t; })) { e.iso = t; break; }
            e.iso = stem.substr(0, 20) + "_" + std::to_string(n);
        }
        e.uni = utf16(f.name);
        if (e.uni.size() > 64) { const std::vector<uint16_t> x = utf16("." + b); e.uni.resize(64 - std::min<size_t>(x.size(), 10)); if (x.size() <= 10) e.uni.insert(e.uni.end(), x.begin(), x.end()); }
        es.push_back(e);
    }
    if (es.empty()) { error = "No files to put on the disc"; return false; }
    // the two directories: ISO names, and Joliet's (UCS-2, big-endian)
    auto name16 = [](const Entry& e) { std::string s; for (uint16_t c : e.uni) { s += char(c >> 8); s += char(c); } return s; };
    std::vector<uint8_t> dir[2];
    const uint32_t path = 20;                 // four path tables of one sector each, then the directories
    uint32_t dirAt[2] = {}, dirLen[2] = {}, next = 0;
    for (int pass = 0; pass < 2; pass++) {    // the first pass finds the sizes
        for (int j = 0; j < 2; j++) {
            std::vector<const Entry*> order;
            for (auto& e : es) order.push_back(&e);
            std::sort(order.begin(), order.end(), [&](const Entry* a, const Entry* b) { return j ? a->uni < b->uni : a->iso < b->iso; });
            auto& d = dir[j]; d.clear();
            auto add = [&](const std::vector<uint8_t>& r) { if (d.size() % 2048 + r.size() > 2048) d.resize((d.size() + 2047) / 2048 * 2048); d.insert(d.end(), r.begin(), r.end()); };
            add(record(dirAt[j], dirLen[j], true, std::string(1, '\0')));
            add(record(dirAt[j], dirLen[j], true, std::string(1, '\1')));
            for (auto* e : order) add(record(e->sector, uint32_t(e->size), false, j ? name16(*e) : e->iso));
            d.resize((d.size() + 2047) / 2048 * 2048);
            dirLen[j] = uint32_t(d.size());
        }
        if (pass == 0) {
            dirAt[0] = path + 4; dirAt[1] = dirAt[0] + dirLen[0] / 2048;
            next = dirAt[1] + dirLen[1] / 2048;
            for (auto& e : es) { e.sector = next; next += uint32_t((e.size + 2047) / 2048); }
        }
    }
    next += 150;                              // room at the end, as discs have
    FILE* f = fopen(out.c_str(), "wb");
    if (!f) { error = "Can't write the disc"; return false; }
    std::vector<uint8_t> head(size_t(dirAt[0]) * 2048);
    for (int j = 0; j < 2; j++) {
        uint8_t* v = &head[size_t(16 + j) * 2048];
        v[0] = j ? 2 : 1; memcpy(v + 1, "CD001\1", 6);
        memset(v + 8, ' ', 64); memset(v + 190, ' ', 813 - 190 - 0);
        if (j) {
            const auto u = utf16(label.substr(0, 16));
            for (int i = 0; i < 16; i++) { const uint16_t c = size_t(i) < u.size() ? u[size_t(i)] : ' '; v[40 + i * 2] = uint8_t(c >> 8); v[41 + i * 2] = uint8_t(c); }
            v[88] = 0x25; v[89] = 0x2f; v[90] = 0x45;
        } else for (size_t i = 0; i < label.size() && i < 32; i++) v[40 + i] = isalnum(uint8_t(label[i])) ? uint8_t(toupper(uint8_t(label[i]))) : '_';
        both32(v + 80, next); both16(v + 120, 1); both16(v + 124, 1); both16(v + 128, 2048);
        both32(v + 132, 10);
        const uint32_t pt = path + uint32_t(j) * 2;
        wr32(v + 140, pt); const uint32_t m = pt + 1; for (int i = 0; i < 4; i++) v[148 + i] = uint8_t(m >> (24 - i * 8));
        const auto root = record(dirAt[j], dirLen[j], true, std::string(1, '\0'));
        memcpy(v + 156, root.data(), 34);
        memcpy(v + 813, "20000328120000000", 16); memcpy(v + 830, "20000328120000000", 16);
        memset(v + 847, '0', 16); memset(v + 864, '0', 16);
        v[881] = 1;
        for (int be = 0; be < 2; be++) {
            uint8_t* t = &head[size_t(pt + uint32_t(be)) * 2048];
            t[0] = 1;
            if (be) { for (int i = 0; i < 4; i++) t[2 + i] = uint8_t(dirAt[j] >> (24 - i * 8)); t[7] = 1; } else { wr32(t + 2, dirAt[j]); t[6] = 1; }
        }
    }
    { uint8_t* v = &head[18 * 2048]; v[0] = 255; memcpy(v + 1, "CD001\1", 6); }
    bool ok = fwrite(head.data(), 1, head.size(), f) == head.size();
    for (int j = 0; j < 2; j++) ok = ok && fwrite(dir[j].data(), 1, dir[j].size(), f) == dir[j].size();
    std::vector<uint8_t> buf(1 << 18);
    for (auto& e : es) {
        FILE* in = fopen(e.path.c_str(), "rb");
        if (!in) { ok = false; break; }
        for (uint64_t left = (e.size + 2047) / 2048 * 2048, have = e.size; ok && left;) {
            const size_t n = size_t(std::min<uint64_t>(buf.size(), left)), r = size_t(std::min<uint64_t>(n, have));
            std::fill(buf.begin(), buf.begin() + long(n), uint8_t(0));
            if (r && fread(buf.data(), 1, r, in) != r) ok = false;
            if (fwrite(buf.data(), 1, n, f) != n) ok = false;
            left -= n; have -= r;
        }
        fclose(in);
        if (!ok) break;
    }
    ok = ok && !fflush(f) && !ftruncate(fileno(f), int64_t(next) * 2048);
    if (fclose(f)) ok = false;
    if (!ok) { remove(out.c_str()); error = "Couldn't write the disc: the phone may be out of space"; }
    return ok;
}
