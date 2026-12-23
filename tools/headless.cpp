// PocketPlug headless runner (desktop testing only, not part of the app)
// Usage: headless <machine> <romfile> <frames> <outdir> [script]
// script: comma list of frame:mask pairs, e.g. "300:8,310:0" (mask held from that frame)
#include "../app/src/main/cpp/common/retroach.h"
#include "../app/src/main/cpp/core_api.h"
#include "../app/src/main/cpp/common/achievements.h"
#include "../app/src/main/cpp/common/translate.h"
#include "../app/src/main/cpp/cores/vt1682/vt1682.h"
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <map>
#include <sstream>
#include <chrono>
#include <array>
#include <algorithm>
#include <dirent.h>
#include <sys/stat.h>

static void writePPM(const char* path, const uint32_t* px, int w, int h)
{
    FILE* f = fopen(path, "wb");
    fprintf(f, "P6\n%d %d\n255\n", w, h);
    bool alpha = getenv("ALPHA") != nullptr;   // LCD cores: alpha = segment on
    for (int i = 0; i < w * h; i++) {
        uint8_t c[3] = { (uint8_t)(px[i] >> 16), (uint8_t)(px[i] >> 8), (uint8_t)px[i] };
        if (alpha) c[0] = c[1] = c[2] = (uint8_t)(px[i] >> 24);
        fwrite(c, 1, 3, f);
    }
    fclose(f);
}

int main(int argc, char** argv)
{
    if (argc < 5) { fprintf(stderr, "usage\n"); return 1; }
    // a directory = a whole ROM set (every file in it)
    std::vector<RomFile> roms;
    struct stat stt;
    if (stat(argv[2], &stt) == 0 && S_ISDIR(stt.st_mode)) {
        DIR* d = opendir(argv[2]);
        while (dirent* e = readdir(d)) {
            if (e->d_name[0] == '.') continue;
            RomFile rf; rf.name = e->d_name; rf.path = std::string(argv[2]) + "/" + e->d_name;
            std::ifstream in(rf.path, std::ios::binary);
            rf.data.assign(std::istreambuf_iterator<char>(in), {});
            roms.push_back(rf);
        }
        closedir(d);
    } else {
        std::ifstream in(argv[2], std::ios::binary);
        RomFile rf; rf.name = strrchr(argv[2], '/') ? strrchr(argv[2], '/') + 1 : argv[2];
        rf.path = argv[2];
        rf.data.assign(std::istreambuf_iterator<char>(in), {});
        roms.push_back(rf);
    }
    Core* core = createCore(argv[1]);
    std::string err;
    if (!core || !core->load(roms, err)) { fprintf(stderr, "load failed: %s\n", err.c_str()); return 1; }
    // MEDIA="drive:path" inserted before the first frame
    // (MEDIA2 the same for a second drive)
    for (const char* var : { "MEDIA", "MEDIA2" }) if (const char* m = getenv(var)) {
        int drv = atoi(m); const char* p = strchr(m, ':');
        if (p && !core->mediaInsert(drv, p + 1, err)) fprintf(stderr, "media: %s\n", err.c_str());
    }
    // CAMIMG=file.ppm (binary P6, 255) is what a camera toy's lens sees
    if (const char* ci = getenv("CAMIMG")) {
        if (FILE* f = fopen(ci, "rb")) {
            int w = 0, h = 0, mx = 0;
            if (fscanf(f, "P6 %d %d %d", &w, &h, &mx) == 3 && w > 0 && h > 0) {
                fgetc(f);
                std::vector<uint8_t> rgb(size_t(w) * h * 3);
                if (fread(rgb.data(), 1, rgb.size(), f) == rgb.size()) {
                    std::vector<uint32_t> px(size_t(w) * h);
                    for (size_t i = 0; i < px.size(); i++) px[i] = 0xff000000u | uint32_t(rgb[i * 3]) << 16 | uint32_t(rgb[i * 3 + 1]) << 8 | rgb[i * 3 + 2];
                    core->cameraFrame(px.data(), w, h);
                }
            }
            fclose(f);
        }
    }
    int frames = atoi(argv[3]);
    std::map<int, uint32_t> script, tapScript;
    // "frame:j<stick>:<x>:<y>" moves an analog stick (-1..1)
    std::map<int, std::vector<std::array<float, 3>>> stickScript;
    // "frame:k<code>:<1|0>" presses / releases a computer key
    std::map<int, std::vector<std::pair<int, bool>>> keyScript;
    // "frame:o<id>:<value>" sets a core option
    std::map<int, std::vector<std::pair<int, int>>> optScript;
    if (argc > 5) {
        std::stringstream ss(argv[5]); std::string tok;
        while (std::getline(ss, tok, ',')) {
            int f; unsigned m;
            float jx, jy; int st;
            if (sscanf(tok.c_str(), "%d:j%d:%f:%f", &f, &st, &jx, &jy) == 4) { stickScript[f].push_back({ (float)st, jx, jy }); continue; }
            int oi, ov;
            if (sscanf(tok.c_str(), "%d:o%d:%d", &f, &oi, &ov) == 3) { optScript[f].push_back({ oi, ov }); continue; }
            int kc, kd;
            if (sscanf(tok.c_str(), "%d:k%d:%d", &f, &kc, &kd) == 3) { keyScript[f].push_back({ kc, kd != 0 }); continue; }
            if (sscanf(tok.c_str(), "%d:t%x", &f, &m) == 2) tapScript[f] = m;
            else { sscanf(tok.c_str(), "%d:%x", &f, &m); script[f] = m; }
        }
    }
    // ACH=rules.txt: check achievements every frame and print the unlocks
    Achievements ach;
    bool achOn = false;
    if (const char* af = getenv("ACH")) {
        std::ifstream in(af); std::string txt((std::istreambuf_iterator<char>(in)), {});
        if (!ach.parse(txt, err)) { fprintf(stderr, "achievements: %s\n", err.c_str()); return 1; }
        achOn = true;
    }
    // TRANS=file: draw a translation over the dumped pictures
    Translator trans; bool transOn = false;
    if (const char* tf = getenv("TRANS")) {
        std::ifstream in(tf); std::string txt((std::istreambuf_iterator<char>(in)), {});
        if (!trans.parse(txt, err)) { fprintf(stderr, "%s\n", err.c_str()); return 1; }
        transOn = true;
    }
    // RA="user:token:console:path": log in, identify the game and print what would be sent
    bool raOn = false;
    if (const char* r = getenv("RA")) {
        std::string spec = r; size_t a = spec.find(':'), b = spec.find(':', a + 1), c = spec.find(':', b + 1);
        retroach::init("PocketPlug/headless");
        retroach::loginToken(spec.substr(0, a), spec.substr(a + 1, b - a - 1));
        retroach::loadGame(core, atoi(spec.substr(b + 1, c - b - 1).c_str()), spec.substr(c + 1));
        raOn = true;
    }
    std::vector<int16_t> audio;
    auto t0 = std::chrono::steady_clock::now();
    for (int f = 0; f < frames; f++) {
        if (script.count(f)) core->setInputs(script[f]);
        if (tapScript.count(f)) core->tapInputs(tapScript[f]);
        if (optScript.count(f)) for (auto& o : optScript[f]) core->setOption(o.first, o.second);
        if (keyScript.count(f)) for (auto& k : keyScript[f]) core->keyEvent(k.first, k.second);
        if (stickScript.count(f)) for (auto& j : stickScript[f]) core->setAnalog((int)j[0], j[1], j[2]);
        // BOTOUT/BOTIN=fifos, BOTFROM=frame: from there on a program plays: it reads each picture (raw RGB)
        // from BOTOUT and answers on BOTIN with a line "<hexmask> <x> <y>" (x/y = analog stick 7)
        static FILE *botOut = nullptr, *botIn = nullptr;
        if (getenv("BOTOUT") && getenv("BOTIN") && f >= (getenv("BOTFROM") ? atoi(getenv("BOTFROM")) : 0)) {
            if (!botOut) { botOut = fopen(getenv("BOTOUT"), "wb"); botIn = fopen(getenv("BOTIN"), "r"); }
            size_t n = size_t(core->frameWidth()) * size_t(core->frameHeight());
            std::vector<uint8_t> rgb(n * 3);
            const uint32_t* px = core->frameBuffer();
            for (size_t i = 0; i < n; i++) { rgb[i * 3] = uint8_t(px[i] >> 16); rgb[i * 3 + 1] = uint8_t(px[i] >> 8); rgb[i * 3 + 2] = uint8_t(px[i]); }
            unsigned ma = 0, ml = 0;   // BOTMEM=<hexaddr>:<hexlen> adds those bytes of the first memory region
            if (getenv("BOTMEM") && sscanf(getenv("BOTMEM"), "%x:%x", &ma, &ml) == 2) {
                std::vector<MemRegion> mem; core->memory(mem);
                for (unsigned i = 0; i < ml; i++) rgb.push_back(!mem.empty() && ma + i < mem[0].size ? mem[0].ptr[ma + i] : 0);
            }
            unsigned m = 0; float x = 0, y = 0;
            if (botOut && botIn && fwrite(rgb.data(), 1, rgb.size(), botOut) == rgb.size() && fflush(botOut) == 0
                && fscanf(botIn, "%x %f %f", &m, &x, &y) == 3) { core->setInputs(m); core->setAnalog(7, x, y); }
        }
        // STATESAVE=f / STATELOAD=g: save a state before frame f and load it back before frame g
        static std::vector<uint8_t> st;
        if (getenv("STATESAVE") && f == atoi(getenv("STATESAVE"))) printf("save: %d (%zu bytes)\n", core->saveState(st), st.size());
        if (getenv("STATELOAD") && f == atoi(getenv("STATELOAD"))) printf("load: %d\n", core->loadState(st));
        core->runFrame();
        if (raOn) {
            retroach::frame(true);
            std::vector<retroach::Request> rq; retroach::takeRequests(rq);
            for (auto& q : rq) { printf("RA request %d: %s [%s]\n", q.id, q.url.c_str(), q.post.c_str()); retroach::httpDone(q.id, 0, ""); }
            std::vector<std::string> ev; retroach::events(ev);
            for (auto& e : ev) printf("RA event: %s\n", e.c_str());
        }
        int16_t buf[4096]; size_t n;
        while ((n = core->readAudio(buf, 4096)) > 0) { audio.insert(audio.end(), buf, buf + n); if (n < 4096) break; }
        if (achOn) {
            std::vector<MemRegion> mem; core->memory(mem);
            for (int i : ach.check(mem)) printf("ACH frame %d: %s (%s)\n", f + 1, ach.defs()[i].id.c_str(), ach.defs()[i].title.c_str());
        }
        if (getenv("DBG") && std::string(argv[1]) == "110dance" && (f + 1) % atoi(getenv("DBG")) == 0) printf("%d %s\n", f + 1, ((Vt1682Core*)core)->debugInfo().c_str());
        std::vector<uint32_t> fbt;
        if (transOn) {   // every frame, as in the app: scrolling lines are followed
            fbt.assign(core->frameBuffer(), core->frameBuffer() + core->frameWidth() * core->frameHeight());
            std::vector<MemRegion> mem; core->memory(mem); trans.apply(fbt.data(), core->frameWidth(), core->frameHeight(), mem);
        }
        if ((f + 1) % (getenv("EVERY") ? atoi(getenv("EVERY")) : 50) == 0) {
            char p[512]; snprintf(p, sizeof p, "%s/f%05d.ppm", argv[4], f + 1);
            if (transOn) {
                writePPM(p, fbt.data(), core->frameWidth(), core->frameHeight());
            } else
            writePPM(p, core->frameBuffer(), core->frameWidth(), core->frameHeight());
            if (getenv("MEMHEX")) {   // MEMHEX=n: the first n bytes of the first memory region, as hex
                std::vector<MemRegion> mem; core->memory(mem);
                if (!mem.empty()) {
                    size_t n = std::min((size_t)atoi(getenv("MEMHEX")), mem[0].size);
                    printf("%d:", f + 1);
                    for (size_t i = 0; i < n; i++) printf(i % 16 ? "%02x" : " %02x", mem[0].ptr[i]);
                    printf("\n");
                }
            }
            if (getenv("MEMDUMP")) {   // every memory region to <out>/m<frame>_<name>.bin
                std::vector<MemRegion> mem; core->memory(mem);
                for (auto& r : mem) { char q[512]; snprintf(q, sizeof q, "%s/m%05d_%s.bin", argv[4], f + 1, r.name.c_str()); FILE* o = fopen(q, "wb"); if (o) { fwrite(r.ptr, 1, r.size, o); fclose(o); } }
            }
            if (getenv("ASCII")) {   // text status blocks: ASCII=start,count
                const uint32_t* fb = core->frameBuffer();
                int a0 = atoi(getenv("ASCII")), n = strchr(getenv("ASCII"), ',') ? atoi(strchr(getenv("ASCII"), ',') + 1) : 16;
                printf("%d: [", f + 1);
                for (int i = 0; i < n; i++) { unsigned c = fb[a0 + i] & 0x7f; putchar(c >= 32 && c < 127 ? int(c) : '.'); }
                printf("]\n");
            }
            if (getenv("SEGS")) {   // chess cores: 4 digits at [130 + d * 8 + s]
                const uint32_t* fb = core->frameBuffer();
                printf("%d:", f + 1);
                int sb = getenv("SEGB") ? atoi(getenv("SEGB")) : 130, sn = getenv("SEGN") ? atoi(getenv("SEGN")) : 4, sw = getenv("SEGW") ? atoi(getenv("SEGW")) : 8;
                for (int d = 0; d < sn; d++) { int m = 0; for (int sg = 0; sg < sw; sg++) if (fb[sb + d * sw + sg] > (getenv("SEGT") ? (unsigned)atoi(getenv("SEGT")) : 64u)) m |= 1 << sg; printf(sw > 8 ? " %04x" : " %02x", m); }
                printf("\n");
            }
        }
    }
    if (getenv("DUMP") && std::string(argv[1]) == "110dance") { unsigned a0 = strtoul(getenv("DUMP"), 0, 16); FILE* d = fopen("/home/claude/out/dump.bin", "wb"); for (unsigned a = a0; a < a0 + (getenv("DUMPLEN") ? strtoul(getenv("DUMPLEN"),0,16) : 0x100); a++) { uint8_t b = ((Vt1682Core*)core)->mainRead(a); fwrite(&b, 1, 1, d); } fclose(d); }
    double secs = std::chrono::duration<double>(std::chrono::steady_clock::now() - t0).count();
    // MEDIASAVE=1 writes drive MEDIA back at the end
    if (getenv("MEDIASAVE")) if (const char* m = getenv("MEDIA")) {
        int drv = atoi(m); const char* p = strchr(m, ':');
        if (p) fprintf(stderr, "media saved: %d\n", core->mediaSave(drv, p + 1) ? 1 : 0);
    }
    printf("%d frames in %.2fs (%.1f fps)\n", frames, secs, frames / secs);
    // WAV
    char p[512]; snprintf(p, sizeof p, "%s/audio.wav", argv[4]);
    FILE* w = fopen(p, "wb");
    uint32_t dsz = audio.size() * 2, rate = core->sampleRate();
    fwrite("RIFF", 1, 4, w); uint32_t v = 36 + dsz; fwrite(&v, 4, 1, w); fwrite("WAVEfmt ", 1, 8, w);
    v = 16; fwrite(&v, 4, 1, w); uint16_t s = 1; fwrite(&s, 2, 1, w); fwrite(&s, 2, 1, w);
    fwrite(&rate, 4, 1, w); v = rate * 2; fwrite(&v, 4, 1, w); s = 2; fwrite(&s, 2, 1, w); s = 16; fwrite(&s, 2, 1, w);
    fwrite("data", 1, 4, w); fwrite(&dsz, 4, 1, w); fwrite(audio.data(), 2, audio.size(), w); fclose(w);
    printf("audio samples: %zu\n", audio.size());
    // AppleWin keeps static state that must be torn down before exit
    if (std::string(argv[1]).rfind("apple2", 0) == 0) delete core;
    // RELOAD=n: start the machine a second time in the same process and run n more frames
    // (the app does this each time a machine is opened again), the last frame to <out>/reload.ppm
    if (const char* rl = getenv("RELOAD")) {
        if (std::string(argv[1]).rfind("apple2", 0) != 0) delete core;
        core = createCore(argv[1]);
        if (!core || !core->load(roms, err)) { fprintf(stderr, "reload failed: %s\n", err.c_str()); return 1; }
        for (int f = 0; f < atoi(rl); f++) core->runFrame();
        snprintf(p, sizeof p, "%s/reload.ppm", argv[4]);
        FILE* o = fopen(p, "wb");
        int fw = core->frameWidth(), fh = core->frameHeight();
        fprintf(o, "P6 %d %d 255\n", fw, fh);
        for (int i = 0; i < fw * fh; i++) { uint32_t c = core->frameBuffer()[i]; fputc(c >> 16, o); fputc(c >> 8, o); fputc(c, o); }
        fclose(o);
        printf("reloaded\n");
        delete core;
    }
    return 0;
}
