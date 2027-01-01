// PocketPlug - JNI bridge between the Kotlin UI and the emulation cores
// SPDX-License-Identifier: BSD-3-Clause

#include "cores/beos/beos_disk.h"
#include "cores/freebsd/freebsd_disk.h"
#include <atomic>
#include <jni.h>
#include <android/log.h>
#include <cstdio>
#include <string>
#include <vector>
#include <map>
#include "core_api.h"
#include "common/achievements.h"
#include "common/translate.h"
#include "common/retroach.h"

#define LOG_TAG "PocketPlug"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static std::string jstr(JNIEnv* env, jstring s)
{
    if (!s) return {};
    const char* c = env->GetStringUTFChars(s, nullptr);
    std::string r(c);
    env->ReleaseStringUTFChars(s, c);
    return r;
}

static bool readFile(const std::string& path, std::vector<uint8_t>& out)
{
    FILE* f = fopen(path.c_str(), "rb");
    if (!f) return false;
    fseek(f, 0, SEEK_END);
    long n = ftell(f);
    fseek(f, 0, SEEK_SET);
    out.resize(n > 0 ? (size_t)n : 0);
    size_t got = n > 0 ? fread(out.data(), 1, (size_t)n, f) : 0;
    fclose(f);
    return got == out.size();
}

static bool writeFile(const std::string& path, const std::vector<uint8_t>& data)
{
    FILE* f = fopen(path.c_str(), "wb");
    if (!f) return false;
    size_t w = fwrite(data.data(), 1, data.size(), f);
    fclose(f);
    return w == data.size();
}

// achievement checkers by core
static std::map<Core*, Achievements> s_ach;
// English drawn over a game's own text, by core (only while switched on)
static std::map<Core*, Translator> s_trans;

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_hcode91_pocketplug_Native_create(JNIEnv* env, jclass, jstring machineId)
{
    return (jlong)(intptr_t)createCore(jstr(env, machineId));
}

// names[i] is the file name inside the set, paths[i] where it is stored on disk
JNIEXPORT jstring JNICALL
Java_com_hcode91_pocketplug_Native_load(JNIEnv* env, jclass, jlong h, jobjectArray names, jobjectArray paths)
{
    Core* core = (Core*)(intptr_t)h;
    if (!core) return env->NewStringUTF("Unknown machine");
    std::vector<RomFile> roms;
    jsize n = env->GetArrayLength(names);
    for (jsize i = 0; i < n; i++) {
        RomFile rf;
        rf.name = jstr(env, (jstring)env->GetObjectArrayElement(names, i));
        std::string path = jstr(env, (jstring)env->GetObjectArrayElement(paths, i));
        rf.path = path;
        // CHD images (hard disks, SD cards) are read in place by the core
        bool inPlace = core->wantsRomPaths() || (rf.name.size() > 4 && rf.name.compare(rf.name.size() - 4, 4, ".chd") == 0);
        if (!inPlace && !readFile(path, rf.data)) {
            std::string err = "Could not read " + rf.name;
            return env->NewStringUTF(err.c_str());
        }
        roms.push_back(std::move(rf));
    }
    std::string err;
    if (!core->load(roms, err)) return env->NewStringUTF(err.c_str());
    return nullptr;
}

JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_destroy(JNIEnv*, jclass, jlong h)
{
    s_ach.erase((Core*)(intptr_t)h);
    s_trans.erase((Core*)(intptr_t)h);
    retroach::unloadGame((Core*)(intptr_t)h);
    delete (Core*)(intptr_t)h;
}

JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_reset(JNIEnv*, jclass, jlong h)
{
    if (!h) return;
    ((Core*)(intptr_t)h)->reset();
    auto it = s_ach.find((Core*)(intptr_t)h);
    if (it != s_ach.end()) it->second.reset();
    retroach::reset();
}

JNIEXPORT jintArray JNICALL
Java_com_hcode91_pocketplug_Native_videoInfo(JNIEnv* env, jclass, jlong h)
{
    Core* c = (Core*)(intptr_t)h;
    jint v[5] = { c->frameWidth(), c->frameHeight(), (jint)(c->refreshRate() * 1000.0), c->sampleRate(), c->audioChannels() };
    jintArray arr = env->NewIntArray(5);
    env->SetIntArrayRegion(arr, 0, 5, v);
    return arr;
}

JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_micInput(JNIEnv* env, jclass, jlong h, jshortArray samples, jint n, jint rate)
{
    if (!h || n <= 0 || n > env->GetArrayLength(samples)) return;
    std::vector<int16_t> v((size_t)n);
    env->GetShortArrayRegion(samples, 0, n, (jshort*)v.data());
    ((Core*)(intptr_t)h)->micInput(v.data(), v.size(), rate);
}

// Runs one frame. Fills pixels (ARGB) and audio; returns the number of audio samples written.
JNIEXPORT jint JNICALL
Java_com_hcode91_pocketplug_Native_runFrame(JNIEnv* env, jclass, jlong h, jint inputs, jintArray pixels, jshortArray audio)
{
    Core* c = (Core*)(intptr_t)h;
    c->setInputs((uint32_t)inputs);
    c->runFrame();
    const uint32_t* fb = c->frameBuffer();
    static std::vector<uint32_t> english;
    if (!s_trans.empty()) {
        auto it = s_trans.find(c);
        if (it != s_trans.end()) {
            english.assign(fb, fb + size_t(c->frameWidth()) * size_t(c->frameHeight()));
            std::vector<MemRegion> mem;
            c->memory(mem);
            it->second.apply(english.data(), c->frameWidth(), c->frameHeight(), mem);
            fb = english.data();
        }
    }
    env->SetIntArrayRegion(pixels, 0, c->frameWidth() * c->frameHeight(), (const jint*)fb);
    jsize cap = env->GetArrayLength(audio);
    jshort* buf = env->GetShortArrayElements(audio, nullptr);
    size_t n = c->readAudio((int16_t*)buf, (size_t)cap);
    env->ReleaseShortArrayElements(audio, buf, 0);
    return (jint)n;
}

JNIEXPORT jboolean JNICALL
Java_com_hcode91_pocketplug_Native_saveState(JNIEnv* env, jclass, jlong h, jstring path)
{
    std::vector<uint8_t> st;
    if (!((Core*)(intptr_t)h)->saveState(st)) return JNI_FALSE;
    std::string p = jstr(env, path);
    if (!writeFile(p, st)) return JNI_FALSE;
    // RetroAchievements' progress goes beside the state, so loading it doesn't restart counting achievements
    std::vector<uint8_t> ra;
    if (retroach::saveProgress(ra)) writeFile(p + ".ra", ra);
    else std::remove((p + ".ra").c_str());
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL
Java_com_hcode91_pocketplug_Native_loadState(JNIEnv* env, jclass, jlong h, jstring path)
{
    std::vector<uint8_t> st;
    std::string p = jstr(env, path);
    if (!readFile(p, st)) return JNI_FALSE;
    if (!((Core*)(intptr_t)h)->loadState(st)) return JNI_FALSE;
    std::vector<uint8_t> ra;
    readFile(p + ".ra", ra);
    retroach::stateLoaded(ra);
    return JNI_TRUE;
}

} // extern "C"

extern "C" JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_setAnalog(JNIEnv*, jclass, jlong h, jint stick, jfloat x, jfloat y)
{
    if (h) ((Core*)(intptr_t)h)->setAnalog(stick, x, y);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_hcode91_pocketplug_Native_tapInputs(JNIEnv*, jclass, jlong h, jint mask)
{
    return (h && ((Core*)(intptr_t)h)->tapInputs((uint32_t)mask)) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_hcode91_pocketplug_Native_advanceTime(JNIEnv*, jclass, jlong h, jdouble seconds)
{
    return (h && ((Core*)(intptr_t)h)->advanceTime(seconds)) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_setWallClock(JNIEnv*, jclass, jlong h, jlong localSeconds)
{
    if (h) ((Core*)(intptr_t)h)->setWallClock((int64_t)localSeconds);
}

extern "C" JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_cameraFrame(JNIEnv* env, jclass, jlong h, jintArray px, jint w, jint hgt)
{
    if (!h || !px || w <= 0 || hgt <= 0 || env->GetArrayLength(px) < w * hgt) return;
    jint* p = env->GetIntArrayElements(px, nullptr);
    if (!p) return;
    ((Core*)(intptr_t)h)->cameraFrame((const uint32_t*)p, w, hgt);
    env->ReleaseIntArrayElements(px, p, JNI_ABORT);
}

extern "C" JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_setOption(JNIEnv*, jclass, jlong h, jint id, jint value)
{
    if (h) ((Core*)(intptr_t)h)->setOption(id, value);
}

extern "C" JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_keyEvent(JNIEnv*, jclass, jlong h, jint code, jboolean down)
{
    if (h) ((Core*)(intptr_t)h)->keyEvent(code, down == JNI_TRUE);
}

// Returns null on success, or an error message
extern "C" JNIEXPORT jstring JNICALL
Java_com_hcode91_pocketplug_Native_mediaInsert(JNIEnv* env, jclass, jlong h, jint drive, jstring path)
{
    if (!h) return env->NewStringUTF("No machine");
    std::string err;
    if (((Core*)(intptr_t)h)->mediaInsert(drive, jstr(env, path), err)) return nullptr;
    return env->NewStringUTF(err.c_str());
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_hcode91_pocketplug_Native_mediaSave(JNIEnv* env, jclass, jlong h, jint drive, jstring path)
{
    return (h && ((Core*)(intptr_t)h)->mediaSave(drive, jstr(env, path))) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_mediaEject(JNIEnv*, jclass, jlong h, jint drive)
{
    if (h) ((Core*)(intptr_t)h)->mediaEject(drive);
}

extern "C" JNIEXPORT jint JNICALL
Java_com_hcode91_pocketplug_Native_mediaActivity(JNIEnv*, jclass, jlong h)
{
    return h ? ((Core*)(intptr_t)h)->mediaActivity() : 0;
}

#include "common/chd/chd.h"

// The sorter: the first sectors of the disc in a CHD (see chdDiscHead), with
// a one-byte kind in front ('c' CD, 'd' DVD, 'g' GD-ROM); null if it isn't a disc.
extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_hcode91_pocketplug_Native_chdDiscHead(JNIEnv* env, jclass, jstring path)
{
    std::vector<uint8_t> head;
    std::string kind;
    if (!chdDiscHead(jstr(env, path), head, kind) || kind.empty()) return nullptr;
    jbyteArray a = env->NewByteArray(jsize(head.size() + 1));
    jbyte k = jbyte(kind[0]);
    env->SetByteArrayRegion(a, 0, 1, &k);
    if (!head.empty()) env->SetByteArrayRegion(a, 1, jsize(head.size()), reinterpret_cast<const jbyte*>(head.data()));
    return a;
}

extern "C" {

// The translation file to draw with, or null for the original text. Null on success, else the error.
JNIEXPORT jstring JNICALL
Java_com_hcode91_pocketplug_Native_translate(JNIEnv* env, jclass, jlong h, jstring text)
{
    Core* c = (Core*)(intptr_t)h;
    s_trans.erase(c);
    std::string err;
    const std::string own = text ? jstr(env, text) : std::string();
    if (c->translate(text ? &own : nullptr, err)) return err.empty() ? nullptr : env->NewStringUTF(err.c_str());
    if (!text) return nullptr;
    Translator t;
    if (!t.parse(jstr(env, text), err)) return env->NewStringUTF(err.c_str());
    s_trans[c] = std::move(t);
    return nullptr;
}

// Achievements: the rules file and the ids already unlocked. Null on success, else the error.
JNIEXPORT jstring JNICALL
Java_com_hcode91_pocketplug_Native_achLoad(JNIEnv* env, jclass, jlong h, jstring rules, jobjectArray unlocked)
{
    Core* c = (Core*)(intptr_t)h;
    Achievements a;
    std::string err;
    if (!a.parse(jstr(env, rules), err)) { s_ach.erase(c); return env->NewStringUTF(err.c_str()); }
    jsize n = unlocked ? env->GetArrayLength(unlocked) : 0;
    for (jsize i = 0; i < n; i++) a.setUnlocked(jstr(env, (jstring)env->GetObjectArrayElement(unlocked, i)));
    s_ach[c] = std::move(a);
    return nullptr;
}

// Checks the rules after a frame: the indices (file order) unlocked just now, or null.
JNIEXPORT jintArray JNICALL
Java_com_hcode91_pocketplug_Native_achCheck(JNIEnv* env, jclass, jlong h)
{
    Core* c = (Core*)(intptr_t)h;
    auto it = s_ach.find(c);
    if (it == s_ach.end()) return nullptr;
    std::vector<MemRegion> mem;
    c->memory(mem);
    if (mem.empty()) return nullptr;
    std::vector<int> hits = it->second.check(mem);
    if (hits.empty()) return nullptr;
    jintArray arr = env->NewIntArray((jsize)hits.size());
    env->SetIntArrayRegion(arr, 0, (jsize)hits.size(), (const jint*)hits.data());
    return arr;
}

}

// ---- BeOS: the user's disc becomes the PC's hard disk (cores/beos/beos_disk.h). Runs on a thread of the app's own ----

static std::atomic<int> s_beosPercent{0};

extern "C" JNIEXPORT jstring JNICALL
Java_com_hcode91_pocketplug_Native_beosDisk(JNIEnv* env, jclass, jstring disc, jstring hd, jstring boot, jint mb)
{
    const std::string src = jstr(env, disc), out = jstr(env, hd), fd = jstr(env, boot);
    BeosDisc d;
    std::string err;
    s_beosPercent = 0;
    if (!beosFind(src, d, err, [](int p) { s_beosPercent = p / 2; })) return env->NewStringUTF(err.c_str());
    if (d.boot.empty()) return env->NewStringUTF("This disc has no start-up floppy on it, which the PC needs to start BeOS");
    if (!beosMakeDisk(src, d, out, mb, err, [](int p) { s_beosPercent = 50 + p / 2; })) return env->NewStringUTF(err.c_str());
    FILE* f = fopen(fd.c_str(), "wb");
    const bool ok = f && fwrite(d.boot.data(), 1, d.boot.size(), f) == d.boot.size();
    if (f) fclose(f);
    if (!ok) { remove(out.c_str()); return env->NewStringUTF("No room on the phone"); }
    return nullptr;
}

// FreeBSD likewise, from its second disc (cores/freebsd/freebsd_disk.h)
extern "C" JNIEXPORT jstring JNICALL
Java_com_hcode91_pocketplug_Native_freebsdDisk(JNIEnv* env, jclass, jstring disc, jstring hd)
{
    const std::string err = freebsdDisk(jstr(env, disc), jstr(env, hd), s_beosPercent);
    return err.empty() ? nullptr : env->NewStringUTF(err.c_str());
}

extern "C" JNIEXPORT jint JNICALL
Java_com_hcode91_pocketplug_Native_beosProgress(JNIEnv*, jclass) { return s_beosPercent; }

// ---- interactive fiction (third_party/glk) ----

extern "C" int pp_glulxe_api(int argc, char** argv, int in, int out);
extern "C" int pp_hugo_api(int argc, char** argv, int in, int out);

extern "C" JNIEXPORT jint JNICALL
Java_com_hcode91_pocketplug_Native_story(JNIEnv* env, jclass, jstring interpreter, jobjectArray args, jint in, jint out)
{
    std::vector<std::string> s;
    for (jsize i = 0; i < env->GetArrayLength(args); i++) {
        jstring a = (jstring)env->GetObjectArrayElement(args, i);
        s.push_back(jstr(env, a));
        env->DeleteLocalRef(a);
    }
    std::vector<char*> v;
    for (std::string& x : s) v.push_back(&x[0]);
    v.push_back(nullptr);
    return (jstr(env, interpreter) == "hugo" ? pp_hugo_api : pp_glulxe_api)((int)s.size(), v.data(), in, out);
}

// ---- RetroAchievements (common/retroach.h) ----

static jobjectArray toArray(JNIEnv* env, const std::vector<std::string>& v)
{
    if (v.empty()) return nullptr;
    jobjectArray a = env->NewObjectArray((jsize)v.size(), env->FindClass("java/lang/String"), nullptr);
    for (size_t i = 0; i < v.size(); i++) {
        jstring s = env->NewStringUTF(v[i].c_str());
        env->SetObjectArrayElement(a, (jsize)i, s);
        env->DeleteLocalRef(s);
    }
    return a;
}

extern "C" {

JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_raInit(JNIEnv* env, jclass, jstring userAgent)
{
    retroach::init(jstr(env, userAgent));
}

JNIEXPORT jstring JNICALL
Java_com_hcode91_pocketplug_Native_raUserAgent(JNIEnv* env, jclass)
{
    return env->NewStringUTF(retroach::userAgent().c_str());
}

JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_raLogin(JNIEnv* env, jclass, jstring user, jstring password, jstring token)
{
    if (token) retroach::loginToken(jstr(env, user), jstr(env, token));
    else retroach::loginPassword(jstr(env, user), jstr(env, password));
}

JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_raLogout(JNIEnv*, jclass)
{
    retroach::logout();
}

JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_raLoadGame(JNIEnv* env, jclass, jlong h, jint console, jstring path)
{
    if (h) retroach::loadGame((Core*)(intptr_t)h, console, jstr(env, path));
}

JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_raUnloadGame(JNIEnv*, jclass, jlong h)
{
    retroach::unloadGame((Core*)(intptr_t)h);
}

JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_raFrame(JNIEnv*, jclass, jboolean ran)
{
    retroach::frame(ran);
}

JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_raIdle(JNIEnv*, jclass)
{
    retroach::idle();
}

JNIEXPORT jboolean JNICALL
Java_com_hcode91_pocketplug_Native_raLoggedIn(JNIEnv*, jclass)
{
    return retroach::loggedIn();
}

/** [id, url, post data, content type] for each request waiting to be sent */
JNIEXPORT jobjectArray JNICALL
Java_com_hcode91_pocketplug_Native_raRequests(JNIEnv* env, jclass)
{
    std::vector<retroach::Request> rq;
    retroach::takeRequests(rq);
    std::vector<std::string> flat;
    for (auto& r : rq) { flat.push_back(std::to_string(r.id)); flat.push_back(r.url); flat.push_back(r.post); flat.push_back(r.contentType); }
    return toArray(env, flat);
}

JNIEXPORT void JNICALL
Java_com_hcode91_pocketplug_Native_raHttpDone(JNIEnv* env, jclass, jint id, jint status, jstring body)
{
    retroach::httpDone(id, status, jstr(env, body));
}

JNIEXPORT jobjectArray JNICALL
Java_com_hcode91_pocketplug_Native_raEvents(JNIEnv* env, jclass)
{
    std::vector<std::string> ev;
    retroach::events(ev);
    return toArray(env, ev);
}

}
