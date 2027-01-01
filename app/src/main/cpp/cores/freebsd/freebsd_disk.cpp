// PocketPlug - makes a hard disk from FreeBSD 4's second disc (see freebsd_disk.h)
// SPDX-License-Identifier: GPL-3.0-or-later
//
// Written from FreeBSD 4.11's <ufs/ffs/fs.h>, <ufs/ufs/dinode.h> and <sys/disklabel.h>, ISO 9660 and the Rock Ridge papers.
#include "freebsd_disk.h"
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <ctime>
#include <functional>
#include <memory>
#include <vector>

namespace {
using Bytes = std::vector<uint8_t>;
uint32_t le32(const uint8_t* p) { return uint32_t(p[0] | p[1] << 8 | p[2] << 16) | uint32_t(p[3]) << 24; }
void p16(uint8_t* p, uint32_t v) { p[0] = uint8_t(v); p[1] = uint8_t(v >> 8); }
void p32(uint8_t* p, uint32_t v) { p16(p, v); p16(p + 2, v >> 16); }
void p64(uint8_t* p, uint64_t v) { p32(p, uint32_t(v)); p32(p + 4, uint32_t(v >> 32)); }

enum { DIR = 4, REG = 8, LNK = 10, CHR = 2 };
struct Node {
    std::string name, text;                     // text: where a link points, or the contents of a file of ours
    int type = REG; uint32_t mode = 0644, dev = 0, at = 0, size = 0, when = 0; bool ours = false;
    std::vector<std::unique_ptr<Node>> kids;
    uint32_t ino = 0;
    Node* find(const std::string& n) { for (auto& k : kids) if (k->name == n) return k.get(); return nullptr; }
};

// ---- the CD: ISO 9660 with Rock Ridge ----
struct Disc {
    FILE* f = nullptr;
    ~Disc() { if (f) fclose(f); }
    bool read(uint64_t at, void* to, size_t n) { return fseeko(f, off_t(at), SEEK_SET) == 0 && fread(to, 1, n, f) == n; }

    void extras(const uint8_t* s, size_t n, Node& k, uint32_t& child, bool& moved, int depth = 0)
    {
        bool more = false;
        for (size_t i = 0; i + 4 <= n && s[i + 2] >= 4 && i + s[i + 2] <= n; i += s[i + 2]) {
            const uint8_t* e = s + i; size_t l = e[2];
            auto is = [&](const char* t) { return e[0] == t[0] && e[1] == t[1]; };
            if (is("NM") && l > 5 && !(e[4] & 6)) k.name.append(reinterpret_cast<const char*>(e + 5), l - 5);
            else if (is("PX") && l >= 12) { uint32_t m = le32(e + 4); k.mode = m & 07777; int t = int(m >> 12 & 15); k.type = t == 4 ? DIR : t == 10 ? LNK : t == 2 || t == 6 ? CHR : REG; if (t == 1 || t == 12) k.type = 0; }
            else if (is("PN") && l >= 20) k.dev = (le32(e + 4) & 255) << 8 | (le32(e + 12) & 0xffff00ffu);
            else if (is("CL") && l >= 8) child = le32(e + 4);
            else if (is("RE")) moved = true;
            else if (is("SL") && l > 5) {
                for (size_t c = 5; c + 2 <= l; c += size_t(e[c + 1]) + 2) {
                    int fl = e[c];
                    if (!k.text.empty() && k.text.back() != '/' && !more) k.text += '/';
                    if (fl & 8) k.text = "/"; else if (fl & 4) k.text += ".."; else if (fl & 2) k.text += "."; else k.text.append(reinterpret_cast<const char*>(e + c + 2), std::min(size_t(e[c + 1]), l - c - 2));
                    more = fl & 1;
                }
            } else if (is("CE") && l >= 28 && depth < 8) {
                Bytes b(std::min<uint32_t>(le32(e + 20), 2048));
                if (read(uint64_t(le32(e + 4)) * 2048 + le32(e + 12), b.data(), b.size())) extras(b.data(), b.size(), k, child, moved, depth + 1);
            } else if (is("ST")) break;
        }
    }
    bool folder(Node& d, uint32_t at, uint32_t size, int depth)
    {
        if (depth > 40 || size > 4 << 20) return false;
        Bytes b(size);
        if (!read(uint64_t(at) * 2048, b.data(), size)) return false;
        for (size_t p = 0; p < size;) {
            size_t l = b[p];
            if (l < 34) { p = (p / 2048 + 1) * 2048; continue; }
            if (p + l > size) break;
            const uint8_t* r = &b[p]; p += l;
            size_t n = r[32];
            if (n == 1 && r[33] < 2) continue;              // itself and its parent
            auto k = std::make_unique<Node>();
            uint32_t child = 0; bool moved = false; size_t sys = (33 + n + 1) & ~size_t(1);
            k->type = r[25] & 2 ? DIR : REG;
            if (sys < l) extras(r + sys, l - sys, *k, child, moved);
            if (k->name.empty()) { k->name.assign(reinterpret_cast<const char*>(r + 33), n); k->name = k->name.substr(0, k->name.find(';')); }
            if (!k->type || moved || k->name == "rr_moved") continue;
            tm t {}; t.tm_year = r[18]; t.tm_mon = r[19] - 1; t.tm_mday = r[20]; t.tm_hour = r[21]; t.tm_min = r[22]; t.tm_sec = r[23];
            k->when = uint32_t(timegm(&t));
            k->at = le32(r + 2); k->size = le32(r + 10);
            if (child) {                                    // a folder too deep for the standard, kept elsewhere
                uint8_t h[34]; k->type = DIR; k->mode = 0755;
                if (!read(uint64_t(child) * 2048, h, 34)) return false;
                k->at = child; k->size = le32(h + 10);
            }
            if (k->type == DIR && !folder(*k, k->at, k->size, depth + 1)) return false;
            d.kids.push_back(std::move(k));
        }
        return true;
    }
};

// ---- the disk: Fast File System, 16 KB blocks in 2 KB fragments, groups of 44 MB ----
constexpr uint32_t FRAG = 2048, BLOCK = 16384, PER = 8, FPG = 22528, IPG = 5632, CPG = 22, NCG = 23, SB = 8, CG = 16, INO = 24, DATA = 376;
constexpr uint32_t SLICE = 63, FSSECT = FPG * NCG * 4, SWAP = 128 * 2048;

struct Ffs {
    FILE* f; uint64_t base = uint64_t(SLICE) * 512; uint32_t now;
    Bytes inodes = Bytes(size_t(NCG) * IPG * 128), used = Bytes(size_t(NCG) * FPG / 8), iused = Bytes(size_t(NCG) * IPG / 8);
    uint32_t next = 0, tail = 0, tailLeft = 0, lastIno = 2; uint32_t dirs[NCG] = {};
    bool bad = false;

    void write(uint32_t frag, const void* d, size_t n) { if (fseeko(f, off_t(base + uint64_t(frag) * FRAG), SEEK_SET) || fwrite(d, 1, n, f) != n) bad = true; }
    void take(uint32_t frag, uint32_t n) { for (uint32_t i = frag; i < frag + n; i++) used[i / 8] |= uint8_t(1 << (i & 7)); }
    void begin()
    {
        for (uint32_t g = 0; g < NCG; g++) take(g * FPG + (g ? SB : 0), DATA - (g ? SB : 0));
        take(DATA, 1);                                      // where the groups' totals go
        next = DATA + PER;
        iused[0] |= 3;                                      // inodes 0 and 1 aren't used
    }
    uint32_t block()
    {
        uint32_t g = next / FPG;
        if (next + PER > (g + 1) * FPG || g >= NCG) { bad = true; return 0; }
        uint32_t b = next; next += PER;
        if (next == (g + 1) * FPG && g + 1 < NCG) next += DATA;
        take(b, PER);
        return b;
    }
    uint32_t frags(uint32_t n)
    {
        if (n == PER) return block();
        if (tailLeft < n) { uint32_t b = next; block(); for (uint32_t i = b; i < b + PER; i++) used[i / 8] &= uint8_t(~(1 << (i & 7))); tail = b; tailLeft = PER; }
        uint32_t b = tail; tail += n; tailLeft -= n; take(b, n);
        return b;
    }
    uint32_t inode() { uint32_t i = lastIno++; if (lastIno == 3) lastIno = 4; if (i >= NCG * IPG) { bad = true; return 2; } iused[i / 8] |= uint8_t(1 << (i & 7)); return i; }
    void put(const Node& k, uint64_t size, uint32_t links, const std::function<bool(uint8_t*, size_t)>& src)
    {
        uint8_t* d = &inodes[size_t(k.ino) * 128];
        p16(d, uint32_t(k.type == DIR ? 4 : k.type == LNK ? 10 : k.type == CHR ? 2 : 8) << 12 | k.mode); p16(d + 2, links); p64(d + 8, size);
        for (int i = 16; i < 40; i += 8) p32(d + i, k.when ? k.when : now);
        p32(d + 108, k.ino * 7 + 1);
        if (k.type == CHR) { p32(d + 40, k.dev); return; }
        if (k.type == LNK && size < 60) { std::memcpy(d + 40, k.text.data(), size); return; }
        uint32_t sectors = 0; uint64_t left = size; uint32_t lbn = 0;
        Bytes b(BLOCK), one(BLOCK), two(BLOCK); uint32_t oneAt = 0, twoAt = 0;
        while (left) {
            uint32_t n = uint32_t(std::min<uint64_t>(left, BLOCK));
            std::fill(b.begin(), b.end(), 0);
            if (!src(b.data(), n)) { bad = true; return; }
            uint32_t fr = lbn < 12 && size <= 12 * BLOCK ? (n + FRAG - 1) / FRAG : PER, at = frags(fr);
            write(at, b.data(), fr * FRAG); sectors += fr * 4;
            if (lbn < 12) p32(d + 40 + lbn * 4, at);
            else {
                uint32_t i = lbn - 12, in = i % 4096;
                if (!in) {
                    if (oneAt) write(oneAt, one.data(), BLOCK);
                    std::fill(one.begin(), one.end(), 0); oneAt = block(); sectors += 32;
                    if (i < 4096) p32(d + 88, oneAt);
                    else { if (!twoAt) { twoAt = block(); sectors += 32; p32(d + 92, twoAt); } p32(&two[(i / 4096 - 1) * 4], oneAt); }
                }
                p32(&one[in * 4], at);
            }
            left -= n; lbn++;
        }
        if (oneAt) write(oneAt, one.data(), BLOCK);
        if (twoAt) write(twoAt, two.data(), BLOCK);
        p32(d + 104, sectors);
    }
    void finish()
    {
        uint32_t tot[4] = {}; Bytes sums(FRAG);
        std::vector<Bytes> groups;
        for (uint32_t g = 0; g < NCG; g++) {
            Bytes c(BLOCK);
            p32(&c[4], 0x090255); p32(&c[8], now); p32(&c[12], g); p16(&c[16], g + 1 < NCG ? CPG : 0);      // (newfs leaves a whole last one at 0)
            p16(&c[18], IPG); p32(&c[20], FPG);
            const uint32_t bto = 168, bo = bto + CPG * 4, io = bo + CPG * 2, fo = io + IPG / 8, end = fo + FPG / 8;
            p32(&c[84], bto); p32(&c[88], bo); p32(&c[92], io); p32(&c[96], fo); p32(&c[100], end);
            uint32_t cs[4] = { dirs[g], 0, 0, 0 }, frsum[8] = {}, perCyl[CPG] = {};
            for (uint32_t b = 0; b < FPG; b += 8) {
                uint8_t u = used[(size_t(g) * FPG + b) / 8], fr = uint8_t(~u);
                c[fo + b / 8] = fr;
                if (!u) { cs[1]++; perCyl[b / 1024]++; continue; }
                for (int i = 0; i < 8;) { int n = 0; while (i < 8 && (fr >> i & 1)) { n++; i++; } if (n) { frsum[n]++; cs[3] += uint32_t(n); } else i++; }
            }
            std::memcpy(&c[io], &iused[size_t(g) * IPG / 8], IPG / 8);
            for (uint32_t i = 0; i < IPG; i++) cs[2] += !(c[io + i / 8] >> (i & 7) & 1);
            for (uint32_t i = 0; i < CPG; i++) { p32(&c[bto + i * 4], perCyl[i]); p16(&c[bo + i * 2], perCyl[i]); }
            for (int i = 0; i < 4; i++) { p32(&c[24 + size_t(i) * 4], cs[i]); p32(&sums[g * 16 + size_t(i) * 4], cs[i]); tot[i] += cs[i]; }
            for (int i = 0; i < 8; i++) p32(&c[52 + size_t(i) * 4], frsum[i]);
            groups.push_back(std::move(c));
        }
        Bytes s(8192);
        auto w = [&](int at, uint32_t v) { p32(&s[size_t(at)], v); };
        w(8, SB); w(12, CG); w(16, INO); w(20, DATA); w(24, 1024); w(28, 0xffffffffu); w(32, now); w(36, FPG * NCG);
        w(40, FPG * NCG - NCG * (DATA - SB) - SB - 1); w(44, NCG); w(48, BLOCK); w(52, FRAG); w(56, PER); w(60, 8); w(64, 0); w(68, 60);
        w(72, ~(BLOCK - 1)); w(76, ~(FRAG - 1)); w(80, 14); w(84, 11); w(88, 8); w(92, 4096); w(96, 3); w(100, 2); w(104, FRAG); w(108, 0xfffff800u); w(112, 11);
        w(116, 4096); w(120, 128); w(124, 4); w(128, 0); w(132, 4096); w(136, 1); w(140, 0); w(144, now); w(148, 0x50504253); w(152, DATA); w(156, FRAG); w(160, 4096);
        w(164, 1); w(168, 4096); w(172, 4096); w(176, CPG * NCG); w(180, CPG); w(184, IPG); w(188, FPG);
        for (int i = 0; i < 4; i++) w(192 + i * 4, tot[i]);
        s[209] = 1; s[212] = '/';
        w(1196, 16384); w(1200, 64); w(1316, 0); w(1320, 60); w(1324, 2);
        p64(&s[1328], (uint64_t(1) << 40) - 1); p64(&s[1336], BLOCK - 1); p64(&s[1344], FRAG - 1);
        w(1352, 0x7c269d38u - now); w(1356, 1); w(1360, 1); w(1364, 860); w(1368, 1376); w(1372, 0x011954);
        // (the first one starts 8 KB in, behind the boot code; the copies in each group)
        if (fseeko(f, off_t(base + 8192), SEEK_SET) || fwrite(s.data(), 1, 8192, f) != 8192) bad = true;
        for (uint32_t g = 0; g < NCG; g++) {
            write(g * FPG + SB, s.data(), 8192); write(g * FPG + CG, groups[g].data(), BLOCK);
            write(g * FPG + INO, &inodes[size_t(g) * IPG * 128], size_t(IPG) * 128);
        }
        write(DATA, sums.data(), FRAG);
    }
};

// what's changed so that it starts by itself and is ready to use
const char kLoader[] = "autoboot_delay=\"1\"\nbeastie_disable=\"YES\"\nsnd_es137x_load=\"YES\"\n";
const char kFstab[] = "# Device\tMountpoint\tFStype\tOptions\tDump\tPass#\n/dev/ad0s1b\tnone\tswap\tsw\t0\t0\n/dev/ad0s1a\t/\tufs\trw\t1\t1\n/dev/acd0c\t/cdrom\tcd9660\tro,noauto\t0\t0\nproc\t/proc\tprocfs\trw\t0\t0\n";
const char kRc[] = "# PocketPlug's settings. /etc/defaults/rc.conf tells what else there is\nhostname=\"pocketplug\"\nsendmail_enable=\"NONE\"\ninetd_enable=\"NO\"\nusbd_enable=\"NO\"\nsshd_enable=\"NO\"\ncron_enable=\"NO\"\nupdate_motd=\"NO\"\nmoused_enable=\"NO\"\n";
const char kLogin[] = "# runs when somebody signs in\nset path = (/sbin /bin /usr/sbin /usr/bin /usr/games /usr/local/sbin /usr/local/bin $HOME/bin)\n[ -x /usr/games/fortune ] && /usr/games/fortune\n";
const char kMotd[] =
    "\nFreeBSD 4.11 - type a command and press ENTER. You are root.\n\n"
    "Games:  adventure  arithmetic  atc  backgammon  battlestar  canfield  cribbage\n"
    "        fish  hack  hangman  larn  mille  phantasia  quiz  robots  rogue  sail\n"
    "        snake  trek  worm  wump\n"
    "Also:   ls  cd  ee (an editor)  cc (a C compiler)  man (help, as in: man rogue)\n"
    "To end: halt\n\n";

Node* add(Node& d, const std::string& name, int type, uint32_t mode, const std::string& text = "")
{
    Node* k = d.find(name);
    if (!k) { d.kids.push_back(std::make_unique<Node>()); k = d.kids.back().get(); k->name = name; }
    else if (type == DIR && k->type == DIR) { k->mode = mode; return k; }
    k->type = type; k->mode = mode; k->text = text; k->ours = type == REG; k->size = uint32_t(text.size()); k->when = 0;
    return k;
}
}

std::string freebsdDisk(const std::string& iso, const std::string& out, std::atomic<int>& done)
{
    Disc cd; done = 0;
    cd.f = fopen(iso.c_str(), "rb");
    uint8_t v[2048];
    if (!cd.f || !cd.read(16 * 2048, v, 2048) || std::memcmp(v, "\1CD001", 6)) return "That's not a CD image (.iso)";
    Node root; root.type = DIR; root.mode = 0755;
    if (!cd.folder(root, le32(v + 158), le32(v + 166), 0)) return "The CD image is damaged or not all there";
    Node *boot = root.find("boot"), *etc = root.find("etc"), *kernel = root.find("kernel.GENERIC"), *usr = root.find("usr"), *dev = root.find("dev");
    if (!boot || !etc || !kernel || !usr || !dev || !boot->find("loader") || !usr->find("bin"))
        return root.find("bin") || root.find("base") || root.find("kernel") ? "That's FreeBSD's install disc. This needs disc 2 of FreeBSD 4, the one that runs from the CD (4.11-RELEASE-i386-disc2.iso)"
            : "That's not disc 2 of FreeBSD 4 for PCs (4.11-RELEASE-i386-disc2.iso)";
    auto bytes = [&](Node* k) { Bytes b(k ? k->size : 0); if (b.empty() || !cd.read(uint64_t(k->at) * 2048, b.data(), b.size())) b.clear(); return b; };
    auto text = [&](Node* k) { Bytes b = bytes(k); return std::string(b.begin(), b.end()); };
    Bytes mbr = bytes(boot->find("mbr")), b1 = bytes(boot->find("boot1")), b2 = bytes(boot->find("boot2"));
    std::string ttys = text(etc->find("ttys")), getty = text(etc->find("gettytab"));
    if (mbr.size() != 512 || b1.size() != 512 || b2.size() != 7680 || ttys.empty()) return "The CD image is damaged or not all there";

    // everything can only be read on a CD; here its owner can write
    std::function<void(Node&)> own = [&](Node& d) { for (auto& k : d.kids) { k->mode |= k->type == DIR ? 0755 : k->type == CHR ? 0600 : 0200; if (k->type == DIR) own(*k); } };
    own(root);
    for (auto n : { "null", "zero", "tty", "random", "urandom", "stdin", "stdout", "stderr", "ptyp0", "io" }) if (Node* k = dev->find(n)) k->mode = std::string(n) == "io" ? 0600 : 0666;
    Node *dfl = add(root, "kernel", REG, 0555); dfl->ours = false; dfl->at = kernel->at; dfl->size = kernel->size;
    for (auto n : { "mfsroot.gz" }) for (size_t i = 0; i < boot->kids.size(); i++) if (boot->kids[i]->name == n) boot->kids.erase(boot->kids.begin() + long(i));
    add(*boot, "loader.conf", REG, 0644, kLoader);
    add(*etc, "fstab", REG, 0644, kFstab); add(*etc, "rc.conf", REG, 0644, kRc); add(*etc, "motd", REG, 0644, kMotd);
    size_t at = ttys.find("\"/usr/libexec/getty Pc\"");
    if (at != std::string::npos) ttys.replace(at, 23, "\"/usr/libexec/getty Pp\"");
    add(*etc, "ttys", REG, 0644, ttys); add(*etc, "gettytab", REG, 0644, getty + "\n# PocketPlug: signs root in by itself\nPp|PocketPlug:\\\n\t:al=root:ht:np:sp#9600:\n");
    add(root, "cdrom", DIR, 0755); add(root, "proc", DIR, 0555); add(root, "tmp", DIR, 01777); add(root, "mnt", DIR, 0755);
    Node* home = add(root, "root", DIR, 0755); add(*home, ".login", REG, 0644, kLogin);
    Node* var = add(root, "var", DIR, 0755);
    for (auto n : { "account", "at", "backups", "crash", "cron", "db", "empty", "games", "heimdal", "log", "mail", "msgs", "preserve", "run", "rwho", "spool", "tmp", "yp" }) add(*var, n, DIR, std::string(n) == "tmp" ? 01777 : 0755);
    for (auto n : { "hackdir", "larn", "phantasia" }) add(*var->find("games"), n, DIR, 0775);
    add(*var->find("log"), "messages", REG, 0644); add(*var->find("log"), "wtmp", REG, 0644); add(*var->find("log"), "lastlog", REG, 0644); add(*var->find("run"), "utmp", REG, 0644);

    uint64_t total = 1, sofar = 0;
    std::function<void(Node&)> count = [&](Node& d) { for (auto& k : d.kids) { if (k->type == REG) total += k->size + 4096; if (k->type == DIR) count(*k); } };
    count(root);

    FILE* f = fopen(out.c_str(), "wb");
    if (!f) return "No room on the phone";
    Ffs fs; fs.f = f; fs.now = uint32_t(time(nullptr)); fs.begin();
    root.ino = fs.inode();
    std::function<void(Node&, uint32_t)> put = [&](Node& d, uint32_t parent) {
        std::string t; size_t last = 0; uint32_t subs = 0;
        auto entry = [&](uint32_t ino, int type, const std::string& name) {
            size_t need = (8 + name.size() + 1 + 3) & ~size_t(3);
            if (t.size() % 512 + need > 512 || t.empty()) { if (!t.empty()) { size_t full = (t.size() + 511) & ~size_t(511); p16(reinterpret_cast<uint8_t*>(&t[last + 4]), uint32_t(full - last)); t.resize(full); } }
            last = t.size(); t.resize(last + need);
            auto* e = reinterpret_cast<uint8_t*>(&t[last]);
            p32(e, ino); p16(e + 4, uint32_t(need)); e[6] = uint8_t(type); e[7] = uint8_t(name.size()); std::memcpy(e + 8, name.data(), name.size());
        };
        entry(d.ino, DIR, "."); entry(parent, DIR, "..");
        for (auto& k : d.kids) { k->ino = fs.inode(); entry(k->ino, k->type, k->name); subs += k->type == DIR; }
        size_t full = (t.size() + 511) & ~size_t(511); p16(reinterpret_cast<uint8_t*>(&t[last + 4]), uint32_t(full - last)); t.resize(full);
        size_t p = 0;
        fs.put(d, t.size(), subs + 2, [&](uint8_t* b, size_t n) { std::memcpy(b, &t[p], n); p += n; return true; });
        fs.dirs[d.ino / IPG]++;
        for (auto& k : d.kids) {
            if (fs.bad) return;
            if (k->type == DIR) { put(*k, d.ino); continue; }
            size_t q = 0;
            if (k->type == LNK) fs.put(*k, k->text.size(), 1, [&](uint8_t* b, size_t n) { std::memcpy(b, &k->text[q], n); q += n; return true; });
            else if (k->type == CHR) fs.put(*k, 0, 1, nullptr);
            else fs.put(*k, k->size, 1, [&](uint8_t* b, size_t n) {
                if (k->ours) std::memcpy(b, &k->text[q], n); else if (!cd.read(uint64_t(k->at) * 2048 + q, b, n)) return false;
                q += n; return true;
            });
            if (k->type == REG) { sofar += k->size + 4096; done = int(sofar * 99 / total); }
        }
    };
    put(root, root.ino);
    fs.finish();

    // the partition table, FreeBSD's own label and its two boot programs
    const uint32_t slice = FSSECT + SWAP;
    uint8_t* e = &mbr[446]; std::memset(e, 0, 64);
    e[0] = 0x80; e[1] = 1; e[2] = 1; e[3] = 0; e[4] = 0xa5; e[5] = 254; e[6] = 0xff; e[7] = 0xff; p32(e + 8, SLICE); p32(e + 12, slice); mbr[510] = 0x55; mbr[511] = 0xaa;
    uint8_t* l = b2.data(); std::memset(l, 0, 276);
    p32(l, 0x82564557u); p16(l + 4, 5); std::memcpy(l + 8, "PocketPlug", 10); std::memcpy(l + 24, "fictitious", 10);
    p32(l + 40, 512); p32(l + 44, 63); p32(l + 48, 16); p32(l + 52, slice / 1008); p32(l + 56, 1008); p32(l + 60, slice);
    p16(l + 72, 3600); p16(l + 74, 1); p32(l + 132, 0x82564557u); p16(l + 138, 8); p32(l + 140, 8192); p32(l + 144, 8192);
    auto part = [&](int i, uint32_t size, uint32_t off, int type) { uint8_t* q = l + 148 + i * 16; p32(q, size); p32(q + 4, off); if (type == 7) { p32(q + 8, FRAG); q[13] = PER; p16(q + 14, CPG); } q[12] = uint8_t(type); };
    part(0, FSSECT, SLICE, 7); part(1, SWAP, SLICE + FSSECT, 1); part(2, slice, SLICE, 0);     // counted from the start of the disk
    uint32_t sum = 0; for (int i = 0; i < 276; i += 2) sum ^= uint32_t(l[i] | l[i + 1] << 8); p16(l + 136, sum);
    bool ok = !fs.bad && !fseeko(f, 0, SEEK_SET) && fwrite(mbr.data(), 1, 512, f) == 512 && !fseeko(f, off_t(SLICE * 512), SEEK_SET)
        && fwrite(b1.data(), 1, 512, f) == 512 && fwrite(b2.data(), 1, 7680, f) == 7680;
    // a whole number of the drive's cylinders
    uint64_t sectors = (uint64_t(SLICE + slice) + 1007) / 1008 * 1008; uint8_t z = 0;
    ok = ok && !fseeko(f, off_t(sectors * 512 - 1), SEEK_SET) && fwrite(&z, 1, 1, f) == 1;
    ok = fclose(f) == 0 && ok;
    if (!ok) { remove(out.c_str()); return "No room on the phone"; }
    done = 100;
    return "";
}
