// Drives the PC-98 core from a script, for testing installs that take many steps:
//   ./pc98drive <pc9801|pc9821> <romdir> <script> [state-in] [state-out]
// Script lines:
//   fdd <0|1> <path>     floppy in drive 1 / 2      hdd <0|1> <path>   hard disk (restarts once running)
//   newhdd <path>        make a blank 40 MB .hdi    eject <drive>
//   run <frames>         reset                      key <hex> <1|0>    tap <hex>
//   type <text>          types ASCII text ("\n" = RETURN)
//   shot <file.ppm>      the screen                 opt <id> <value>
#include "../app/src/main/cpp/cores/pc98/pc98.h"
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <sstream>
#include <dirent.h>

static std::vector<uint8_t> readFile(const std::string& p)
{
    std::ifstream f(p, std::ios::binary);
    return std::vector<uint8_t>((std::istreambuf_iterator<char>(f)), std::istreambuf_iterator<char>());
}

static void step(Pc98Core& c, int n) { for (int i = 0; i < n; i++) { c.runFrame(); int16_t a[4096]; c.readAudio(a, 4096); } }

static void tap(Pc98Core& c, int code, bool shift)
{
    if (shift) { c.keyEvent(0x70, true); step(c, 2); }
    c.keyEvent(code, true); step(c, 3);
    c.keyEvent(code, false); step(c, 3);
    if (shift) { c.keyEvent(0x70, false); step(c, 2); }
}

// ASCII -> PC-98 key code (and whether SHIFT is needed), JIS layout
static bool asciiKey(char ch, int& code, bool& shift)
{
    static const char* row1 = "1234567890-^\\";   // 0x01-0x0d
    static const char* row1s = "!\"#$%&'() =`|";
    static const char* q = "qwertyuiop@[";        // 0x10-0x1b
    static const char* a = "asdfghjkl;:]";        // 0x1d-0x28
    static const char* z = "zxcvbnm,./";          // 0x29-0x32
    shift = false;
    const char* p;
    char lc = ch >= 'A' && ch <= 'Z' ? char(ch + 32) : ch;
    if (ch >= 'A' && ch <= 'Z') shift = true;
    if (ch == ' ') { code = 0x34; return true; }
    if (ch == '\n') { code = 0x1c; return true; }
    if (ch == '_') { code = 0x33; shift = true; return true; }
    if (ch == '+') { code = 0x26; shift = true; return true; }
    if (ch == '*') { code = 0x27; shift = true; return true; }
    if (ch == '<') { code = 0x30; shift = true; return true; }
    if (ch == '>') { code = 0x31; shift = true; return true; }
    if (ch == '?') { code = 0x32; shift = true; return true; }
    if ((p = strchr(row1, lc)) && *p) { code = 0x01 + int(p - row1); return true; }
    if ((p = strchr(row1s, ch)) && *p && ch != ' ') { code = 0x01 + int(p - row1s); shift = true; return true; }
    if ((p = strchr(q, lc)) && *p) { code = 0x10 + int(p - q); return true; }
    if ((p = strchr(a, lc)) && *p) { code = 0x1d + int(p - a); return true; }
    if ((p = strchr(z, lc)) && *p) { code = 0x29 + int(p - z); return true; }
    return false;
}

int main(int argc, char** argv)
{
    if (argc < 4) { fprintf(stderr, "usage: pc98drive <id> <romdir> <script> [state-in] [state-out]\n"); return 1; }
    Pc98Core core(std::string(argv[1]) == "pc9801" ? Pc98Core::PC9801 : Pc98Core::PC9821);
    std::vector<RomFile> roms;
    if (DIR* d = opendir(argv[2])) {
        while (dirent* e = readdir(d)) {
            if (e->d_name[0] == '.') continue;
            RomFile r; r.name = e->d_name; r.path = std::string(argv[2]) + "/" + e->d_name; r.data = readFile(r.path);
            roms.push_back(r);
        }
        closedir(d);
    }
    std::string err;
    if (!core.load(roms, err)) { fprintf(stderr, "load: %s\n", err.c_str()); return 1; }
    std::ifstream script(argv[3]);
    std::string line;
    bool stateLoaded = argc < 5 || !*argv[4];
    while (std::getline(script, line)) {
        std::istringstream in(line);
        std::string cmd; in >> cmd;
        if (cmd.empty() || cmd[0] == '#') continue;
        // the state goes in after the disks of the first lines and one frame
        if (!stateLoaded && cmd != "fdd" && cmd != "hdd") {
            step(core, 1);
            if (!core.loadState(readFile(argv[4]))) fprintf(stderr, "state load failed\n");
            stateLoaded = true;
        }
        if (cmd == "fdd" || cmd == "hdd") {
            int d; std::string p; in >> d; std::getline(in, p); p.erase(0, p.find_first_not_of(' '));
            if (!core.mediaInsert(cmd == "fdd" ? d : d + 2, p, err)) fprintf(stderr, "%s: %s\n", cmd.c_str(), err.c_str());
        } else if (cmd == "newhdd") {
            std::string p; std::getline(in, p); p.erase(0, p.find_first_not_of(' '));
            if (!core.mediaInsert(4, p, err)) fprintf(stderr, "newhdd: %s\n", err.c_str());
        } else if (cmd == "eject") { int d; in >> d; core.mediaEject(d); }
        else if (cmd == "run") { int n; in >> n; step(core, n); }
        else if (cmd == "reset") core.reset();
        else if (cmd == "opt") { int id, v; in >> id >> v; core.setOption(id, v); }
        else if (cmd == "key") { std::string h; int dn; in >> h >> dn; core.keyEvent(int(strtol(h.c_str(), 0, 16)), dn != 0); step(core, 2); }
        else if (cmd == "tap") { std::string h; in >> h; tap(core, int(strtol(h.c_str(), 0, 16)), false); }
        else if (cmd == "type") {
            std::string t; std::getline(in, t); if (!t.empty() && t[0] == ' ') t.erase(0, 1);
            for (size_t i = 0; i < t.size(); i++) {
                char ch = t[i];
                if (ch == '\\' && i + 1 < t.size() && t[i + 1] == 'n') { ch = '\n'; i++; }
                int code; bool sh;
                if (asciiKey(ch, code, sh)) tap(core, code, sh); else fprintf(stderr, "can't type '%c'\n", ch);
            }
        } else if (cmd == "shot") {
            std::string p; in >> p;
            FILE* o = fopen(p.c_str(), "wb");
            fprintf(o, "P6 %d %d 255\n", core.frameWidth(), core.frameHeight());
            const uint32_t* fb = core.frameBuffer();
            for (int i = 0; i < core.frameWidth() * core.frameHeight(); i++) { fputc(fb[i] >> 16, o); fputc(fb[i] >> 8, o); fputc(fb[i], o); }
            fclose(o);
        } else fprintf(stderr, "unknown: %s\n", cmd.c_str());
    }
    if (argc >= 6) {
        std::vector<uint8_t> st;
        if (core.saveState(st)) { std::ofstream o(argv[5], std::ios::binary); o.write((const char*)st.data(), long(st.size())); printf("state: %zu bytes\n", st.size()); }
        else fprintf(stderr, "state save failed\n");
    }
    return 0;
}
