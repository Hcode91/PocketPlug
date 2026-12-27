// PocketPlug - what melonDS asks of the system it runs on
// SPDX-License-Identifier: GPL-3.0-or-later

#include "Platform.h"
#include "host.h"
#include "nand_overlay.h"
#include <chrono>
#include <condition_variable>
#include <cstdarg>
#include <cstring>
#include <dlfcn.h>
#include <mutex>
#include <thread>
#include <unistd.h>
#ifdef __ANDROID__
#include <android/log.h>
#endif

namespace melonDS::Platform {

static ppds::Host* host(void* p) { return static_cast<ppds::Host*>(p); }

void SignalStop(StopReason reason, void* userdata) { if (userdata) host(userdata)->stopped(reason == PowerOff); }

std::string GetLocalFilePath(const std::string& name) { return name; }

FileHandle* OpenFile(const std::string& path, FileMode mode)
{
    // nothing melonDS opens by name is ever written here
    if ((mode & Write) || path.empty()) return nullptr;
    FILE* f = fopen(path.c_str(), "rb");
    if (!f) return nullptr;
    auto* h = new FileHandle;
    h->f = f;
    return h;
}
FileHandle* OpenLocalFile(const std::string& path, FileMode mode) { return OpenFile(path, mode); }
bool FileExists(const std::string& name) { return access(name.c_str(), R_OK) == 0; }
bool LocalFileExists(const std::string& name) { return FileExists(name); }
bool CheckFileWritable(const std::string&) { return false; }
bool CheckLocalFileWritable(const std::string&) { return false; }

bool CloseFile(FileHandle* h) { if (!h) return false; if (h->f) fclose(h->f); delete h; return true; }
bool IsEndOfFile(FileHandle* h) { return h->nand ? h->pos >= int64_t(h->nand->size()) : feof(h->f) != 0; }
bool FileReadLine(char* s, int n, FileHandle* h) { return h->f && fgets(s, n, h->f); }
u64 FilePosition(FileHandle* h) { return h->nand ? u64(h->pos) : u64(ftello(h->f)); }
bool FileSeek(FileHandle* h, s64 off, FileSeekOrigin o)
{
    if (h->nand) {
        s64 p = off + (o == FileSeekOrigin::Start ? 0 : o == FileSeekOrigin::Current ? h->pos : s64(h->nand->size()));
        if (p < 0) return false;
        h->pos = p;
        return true;
    }
    return fseeko(h->f, off, o == FileSeekOrigin::Start ? SEEK_SET : o == FileSeekOrigin::Current ? SEEK_CUR : SEEK_END) == 0;
}
void FileRewind(FileHandle* h) { FileSeek(h, 0, FileSeekOrigin::Start); }
u64 FileRead(void* d, u64 size, u64 count, FileHandle* h)
{
    if (!h->nand) return fread(d, size, count, h->f);
    if (!h->nand->read(u64(h->pos), d, size_t(size * count))) return 0;
    h->pos += s64(size * count);
    return count;
}
bool FileFlush(FileHandle*) { return true; }
u64 FileWrite(const void* d, u64 size, u64 count, FileHandle* h)
{
    if (!h->nand || !h->nand->write(u64(h->pos), d, size_t(size * count))) return 0;
    h->pos += s64(size * count);
    return count;
}
u64 FileWriteFormatted(FileHandle*, const char*, ...) { return 0; }
u64 FileLength(FileHandle* h)
{
    if (h->nand) return h->nand->size();
    off_t p = ftello(h->f);
    fseeko(h->f, 0, SEEK_END);
    off_t n = ftello(h->f);
    fseeko(h->f, p, SEEK_SET);
    return u64(n);
}

void Log(LogLevel level, const char* fmt, ...)
{
#ifdef PPDS_LOG
    va_list a; va_start(a, fmt); vfprintf(stderr, fmt, a); va_end(a); (void)level;
#elif defined(__ANDROID__)
    if (level < Error) return;
    va_list a; va_start(a, fmt); __android_log_vprint(ANDROID_LOG_WARN, "melonDS", fmt, a); va_end(a);
#else
    (void)level; (void)fmt;
#endif
}

struct Thread { std::thread t; };
Thread* Thread_Create(std::function<void()> f) { return new Thread{ std::thread(std::move(f)) }; }
void Thread_Free(Thread* t) { if (t->t.joinable()) t->t.join(); delete t; }
void Thread_Wait(Thread* t) { if (t->t.joinable()) t->t.join(); }

struct Semaphore { std::mutex m; std::condition_variable c; int n = 0; };
Semaphore* Semaphore_Create() { return new Semaphore; }
void Semaphore_Free(Semaphore* s) { delete s; }
void Semaphore_Reset(Semaphore* s) { std::lock_guard<std::mutex> g(s->m); s->n = 0; }
void Semaphore_Wait(Semaphore* s) { std::unique_lock<std::mutex> g(s->m); s->c.wait(g, [s] { return s->n > 0; }); s->n--; }
bool Semaphore_TryWait(Semaphore* s, int ms)
{
    std::unique_lock<std::mutex> g(s->m);
    if (!s->c.wait_for(g, std::chrono::milliseconds(ms), [s] { return s->n > 0; })) return false;
    s->n--;
    return true;
}
void Semaphore_Post(Semaphore* s, int count) { { std::lock_guard<std::mutex> g(s->m); s->n += count; } s->c.notify_all(); }

struct Mutex { std::mutex m; };
Mutex* Mutex_Create() { return new Mutex; }
void Mutex_Free(Mutex* m) { delete m; }
void Mutex_Lock(Mutex* m) { m->m.lock(); }
void Mutex_Unlock(Mutex* m) { m->m.unlock(); }
bool Mutex_TryLock(Mutex* m) { return m->m.try_lock(); }

void Sleep(u64 us) { usleep(useconds_t(us)); }
u64 GetUSCount() { return u64(std::chrono::duration_cast<std::chrono::microseconds>(std::chrono::steady_clock::now().time_since_epoch()).count()); }
u64 GetMSCount() { return GetUSCount() / 1000; }

void WriteNDSSave(const u8*, u32, u32, u32, void* u) { if (u) host(u)->cartSaveWritten(); }
void WriteGBASave(const u8*, u32, u32, u32, void*) {}
void WriteFirmware(const Firmware&, u32, u32, void*) {}
void WriteDateTime(int, int, int, int, int, int, void*) {}

// no wireless
void MP_Begin(void*) {}
void MP_End(void*) {}
int MP_SendPacket(u8*, int, u64, void*) { return 0; }
int MP_RecvPacket(u8*, u64*, void*) { return 0; }
int MP_SendCmd(u8*, int, u64, void*) { return 0; }
int MP_SendReply(u8*, int, u64, u16, void*) { return 0; }
int MP_SendAck(u8*, int, u64, void*) { return 0; }
int MP_RecvHostPacket(u8*, u64*, void*) { return 0; }
u16 MP_RecvReplies(u8*, u64, u16, void*) { return 0; }
int Net_SendPacket(u8*, int, void*) { return 0; }
int Net_RecvPacket(u8*, void*) { return 0; }

void Camera_Start(int n, void* u) { if (u) host(u)->cameraOn(n, true); }
void Camera_Stop(int n, void* u) { if (u) host(u)->cameraOn(n, false); }
void Camera_CaptureFrame(int num, u32* frame, int w, int h, bool yuv, void* u)
{
    if (u) host(u)->camera(num, frame, w, h, yuv);
}
void Mic_Start(void*) {}
void Mic_Stop(void*) {}
int Mic_ReadInput(s16* data, int n, void* u) { return u ? host(u)->micRead(data, n) : 0; }

// only the high-level DSP emulation decodes AAC itself; PocketPlug runs the real DSP programs
struct AACDecoder { int unused; };
AACDecoder* AAC_Init() { return new AACDecoder{}; }
void AAC_DeInit(AACDecoder* d) { delete d; }
bool AAC_Configure(AACDecoder*, int, int) { return false; }
bool AAC_DecodeFrame(AACDecoder*, const void*, int, void* out, int n) { std::memset(out, 0, size_t(n)); return false; }

bool Addon_KeyDown(KeyType, void*) { return false; }
void Addon_RumbleStart(u32, void*) {}
void Addon_RumbleStop(void*) {}
float Addon_MotionQuery(MotionQueryType, void*) { return 0; }

DynamicLibrary* DynamicLibrary_Load(const char* lib) { return reinterpret_cast<DynamicLibrary*>(dlopen(lib, RTLD_NOW | RTLD_LOCAL)); }
void DynamicLibrary_Unload(DynamicLibrary* l) { if (l) dlclose(l); }
void* DynamicLibrary_LoadFunction(DynamicLibrary* l, const char* name) { return l ? dlsym(l, name) : nullptr; }

}
