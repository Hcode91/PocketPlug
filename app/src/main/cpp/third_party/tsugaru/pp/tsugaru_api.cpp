// PocketPlug - C interface to Tsugaru (see tsugaru_api.h)
// SPDX-License-Identifier: BSD-3-Clause
//
// Tsugaru's own TownsThread runs against the real clock with a window and a sound device. Here the same
// loop is cut into single screen refreshes of the machine's own time, so the app decides the pace; the sound pieces
// Tsugaru makes are laid on a sample timeline that follows the machine's clock.

#include "tsugaru_api.h"
#include "towns.h"
#include "outside_world.h"
#include "render.h"
#include <algorithm>
#include <cstring>
#include <memory>

namespace {
using Machine = FMTownsTemplate<i486DXDefaultFidelity>;
// One app frame is one of Tsugaru's screen refreshes, ending just before the vertical blank: the picture is
// complete then, and nothing has started changing it for the next one.
constexpr long long kFrameNs = TownsCRTC::VSYNC_CYCLE;
constexpr long long kPicturePhase = TownsCRTC::CRT_VERTICAL_DURATION - 60000;
constexpr int kRate = 44100;

const towns_host_files* g_files = nullptr;

class SoundSink : public Outside_World::Sound {
public:
    FMTownsCommon* towns = nullptr;
    long long base = 0;                 // machine time of mix[0]
    std::vector<int32_t> mix;           // stereo
    long long fmEnd = 0, beepEnd = 0;   // machine time each channel is filled up to

    void restart(long long now) { base = fmEnd = beepEnd = now; mix.clear(); }
    long long now() const { return towns->state.townsTime; }
    void add(long long at, const unsigned char* wave, size_t frames, int rate)
    {
        size_t first = size_t(std::max(0ll, at - base) * kRate / 1000000000ll);
        size_t n = rate == kRate ? frames : size_t((long long)frames * kRate / rate);
        if (first > size_t(kRate) || n > size_t(kRate) * 2) return;
        if (mix.size() < (first + n) * 2) mix.resize((first + n) * 2, 0);
        for (size_t i = 0; i < n; i++) {
            size_t s = rate == kRate ? i : std::min(frames - 1, size_t((long long)i * rate / kRate));
            for (int c = 0; c < 2; c++) mix[(first + i) * 2 + c] += int16_t(wave[s * 4 + c * 2] | wave[s * 4 + c * 2 + 1] << 8);
        }
    }

    void Start() override {}
    void Stop() override {}
    void Polling() override {}
    // CD music comes with the FM / PCM wave
    void CDDAPlay(const DiscImage&, DiscImage::MinSecFrm, DiscImage::MinSecFrm, bool, unsigned, unsigned) override {}
    void CDDASetVolume(float, float) override {}
    void CDDAStop() override {}
    void CDDAPause() override {}
    void CDDAResume() override {}
    bool CDDAIsPlaying() override { return false; }
    DiscImage::MinSecFrm CDDACurrentPosition() override { return DiscImage::MinSecFrm::Zero(); }

    void FMPCMPlay(std::vector<unsigned char>& wave) override
    {
        fmEnd = std::max(fmEnd, now());
        add(fmEnd, wave.data(), wave.size() / 4, kRate);
        fmEnd += (long long)(wave.size() / 4) * 1000000000ll / kRate;
    }
    void FMPCMPlayStop() override {}
    bool FMPCMChannelPlaying() override { return now() + 1500000 < fmEnd; }
    void BeepPlay(int rate, std::vector<unsigned char>& wave) override
    {
        if (rate <= 0 || wave.size() < 4) return;
        beepEnd = std::max(beepEnd, now());
        add(beepEnd, wave.data(), wave.size() / 4, rate);
        beepEnd += (long long)(wave.size() / 4) * 1000000000ll / rate;
    }
    void BeepPlayStop() override {}
    bool BeepChannelPlaying() const override { return now() + 1500000 < beepEnd; }
};

// Setup() only writes the window settings into it
class NoWindow : public Outside_World::WindowInterface {
public:
    void Start() override {}
    void Stop() override {}
    void Interval() override {}
    void Render(bool) override {}
    void UpdateImage(TownsRender::ImageCopy&) override {}
    void Communicate(Outside_World*) override {}
};

class World : public Outside_World {
public:
    std::string dir;
    std::string GetProgramResourceDirectory() const override { return dir; }
    void Start() override {}
    void Stop() override {}
    void DevicePolling(FMTownsCommon&) override {}
    bool ImageNeedsFlip() override { return false; }
    void SetKeyboardLayout(unsigned) override {}
    WindowInterface* CreateWindowInterface() const override { return nullptr; }
    void DeleteWindowInterface(WindowInterface*) const override {}
    Sound* CreateSound() const override { return nullptr; }
    void DeleteSound(Sound*) const override {}
};

struct Session {
    World world;
    SoundSink sound;
    TownsRender render;
    std::unique_ptr<Machine> towns;
    std::vector<uint8_t> picture;
    int w = 0, h = 0;
    long long frameEnd = 0, sampleRest = 0;
    bool pad6 = false, avoidFirstMs = false;
    bool lb = false, rb = false;
    int cdBusy = 0, activity = 0;
    std::string error;
    std::vector<uint8_t> state;
    std::vector<int16_t> out;
    size_t outPos = 0;
    ~Session() { if (towns) { towns->cdrom.WaitUntilAsyncWaveReaderFinished(); towns->fdc.SaveModifiedDiskImages(); } }
};
std::unique_ptr<Session> g;

void takePicture()
{
    FMTownsCommon& t = *g->towns;
    g->render.Prepare(t.crtc);
    g->render.damperWireLine = false;
    g->render.scanLineEffectIn15KHz = false;
    g->render.BuildImage(t.GetUsingVRAM(), t.crtc.GetPalette(), t.crtc.chaseHQPalette);
    auto img = g->render.MoveImage();
    if (!img.wid || !img.hei) return;
    g->w = int(img.wid);
    g->h = int(img.hei);
    g->picture.swap(img.rgba);
}

void restartClock()
{
    g->sound.restart(g->towns->state.townsTime);
    long long t = g->towns->state.townsTime;
    g->frameEnd = t - t % kFrameNs + kPicturePhase;
    if (g->frameEnd <= t) g->frameEnd += kFrameNs;
    g->frameEnd -= kFrameNs;
}
}

const towns_host_files* TownsHostFiles() { return g_files; }

extern "C" {

void towns_set_host_files(const towns_host_files* files) { g_files = files; }

const char* towns_start(const towns_config* c)
{
    static std::string err;
    towns_stop();
    g.reset(new Session);
    g->world.dir = c->rom_dir;
    g->towns.reset(new Machine);
    Machine& t = *g->towns;
    g->sound.towns = &t;

    TownsStartParameters p;
    p.ROMPath = c->rom_dir;
    p.townsType = c->model == 1 ? TOWNSTYPE_1F_2F : c->model == 2 ? TOWNSTYPE_2_MX : TOWNSTYPE_UNKNOWN;
    p.freq = unsigned(c->mhz);
    p.memSizeInMB = unsigned(c->ram_mb);
    p.useFPU = c->fpu != 0;
    p.noWait = true;
    p.catchUpRealTime = false;
    p.damperWireLine = false;
    p.autoSaveCMOS = false;
    p.interactive = false;
    p.gamePort[0] = c->pad6 ? TOWNS_GAMEPORTEMU_6BTNPAD_BY_PHYSICAL0 : TOWNS_GAMEPORTEMU_PHYSICAL0;
    p.gamePort[1] = TOWNS_GAMEPORTEMU_MOUSE;
    g->pad6 = c->pad6 != 0;
    static const unsigned kBoot[] = { BOOT_KEYCOMB_NONE, BOOT_KEYCOMB_CD, BOOT_KEYCOMB_F0, BOOT_KEYCOMB_H0 };
    p.bootKeyComb = kBoot[c->boot_key & 3];
    for (int d = 0; d < 2; d++) if (c->fd[d]) p.fdImgFName[d] = c->fd[d];
    if (c->cd) p.cdImgFName = c->cd;
    if (c->hd) { p.scsiImg[0].imageType = TownsStartParameters::SCSIIMAGE_HARDDISK; p.scsiImg[0].imgFName = c->hd; }

    std::unique_ptr<NoWindow> window(new NoWindow);
    if (!FMTownsCommon::Setup(t, &g->world, window.get(), p)) {
        err = t.vmAbortReason.empty() ? "The FM TOWNS didn't start" : t.vmAbortReason;
        g.reset();
        return err.c_str();
    }
    if (c->cmos && c->cmos_size) {
        t.physMem.SetCMOS(std::vector<unsigned char>(c->cmos, c->cmos + c->cmos_size));
        t.physMem.state.CMOSRAM[TOWNS_CMOSRAM_FASTMODE_FLAG] = 1;
    }
    t.sound.SetOutsideWorld(&g->sound);
    t.sound.SetCDROMPointer(&t.cdrom);
    t.sound.SetSCSIPointer(&t.scsi);
    restartClock();
    return nullptr;
}

void towns_stop(void) { g.reset(); }

void towns_reset(void)
{
    if (!g) return;
    Machine& t = *g->towns;
    t.fdc.SaveModifiedDiskImages();
    t.var.powerOff = false;
    t.debugger.ClearStopFlag();
    t.ClearAbortFlag();
    t.vmAbortReason.clear();
    t.Reset();
    for (int d = 0; d < 2; d++) t.fdc.CancelDiskChanged(d);
    restartClock();
}

const char* towns_run_frame(void)
{
    if (!g) return "Not started";
    Machine& t = *g->towns;
    if (t.var.powerOff) return nullptr;
    g->frameEnd += kFrameNs;
    g->activity = 0;
    while (t.state.townsTime < g->frameEnd) {
        t.var.nextTimeSync = std::min<long long>(t.state.townsTime + 1000000, g->frameEnd);
        while (t.state.townsTime < (long long)t.var.nextTimeSync) {
            while (t.state.townsTime <= t.state.nextFastDevicePollingTime && 0 == t.GetStopFlags()) {
                t.RunOneInstruction();
                t.pic.ProcessIRQ(t.CPU(), t.mem);
            }
            t.RunScheduledTasks();
            t.RunFastDevicePolling();
            if (0 != t.GetStopFlags()) {
                if (t.CheckAbort()) { g->error = t.vmAbortReason; return g->error.c_str(); }
                t.debugger.ClearStopFlag();
            }
        }
        t.ProcessSound(&g->world);
        t.cdrom.UpdateCDDAState(t.state.townsTime);
        if (!t.cdrom.state.DRY || t.cdrom.CDDAIsPlaying()) g->activity |= 4;
        if (t.fdc.state.busy) g->activity |= 1 << (t.fdc.DriveSelect() & 1);
        if (t.scsi.state.BUSY) g->activity |= 8;
        if (t.var.powerOff) break;
    }
    takePicture();
    if (t.state.nextSecondInTownsTime <= t.state.townsTime) {
        t.state.nextSecondInTownsTime = t.state.townsTime + 1000000000ll;
        t.fdc.SaveModifiedDiskImages();
    }
    // hand over the finished part of the sound timeline
    SoundSink& s = g->sound;
    long long samples = kFrameNs * kRate + g->sampleRest;
    size_t n = size_t(samples / 1000000000ll);
    g->sampleRest = samples % 1000000000ll;
    if (s.mix.size() < n * 2) s.mix.resize(n * 2, 0);
    if (g->outPos) { g->out.erase(g->out.begin(), g->out.begin() + long(g->outPos)); g->outPos = 0; }
    if (g->out.size() > size_t(kRate)) g->out.clear();
    for (size_t i = 0; i < n * 2; i++) g->out.push_back(int16_t(std::max(-32768, std::min(32767, s.mix[i]))));
    s.mix.erase(s.mix.begin(), s.mix.begin() + long(n * 2));
    s.base += kFrameNs;
    if (s.base > t.state.townsTime + 50000000 || s.base < t.state.townsTime - 100000000) s.restart(t.state.townsTime);
    return nullptr;
}

double towns_refresh_rate(void) { return 1e9 / double(kFrameNs); }
int towns_powered_off(void) { return g && g->towns->var.powerOff; }

const uint8_t* towns_picture(int* w, int* h)
{
    if (!g || g->picture.empty()) return nullptr;
    *w = g->w;
    *h = g->h;
    return g->picture.data();
}

size_t towns_audio(int16_t* lr, size_t max)
{
    if (!g) return 0;
    size_t n = std::min(max, (g->out.size() - g->outPos) / 2);
    std::copy_n(g->out.begin() + long(g->outPos), n * 2, lr);
    g->outPos += n * 2;
    return n;
}

void towns_key(int code, int down)
{
    if (!g || code <= 0 || code > 0x7f) return;
    static bool shift = false, ctrl = false;
    if (code == TOWNS_JISKEY_SHIFT) shift = down != 0;
    if (code == TOWNS_JISKEY_CTRL) ctrl = down != 0;
    unsigned char b = down ? TOWNS_KEYFLAG_JIS_PRESS : TOWNS_KEYFLAG_JIS_RELEASE;
    if (shift) b |= TOWNS_KEYFLAG_SHIFT;
    if (ctrl) b |= TOWNS_KEYFLAG_CTRL;
    g->towns->keyboard.PushFifo(b, (unsigned char)code);
}

void towns_pad(uint32_t p)
{
    if (!g) return;
    auto on = [p](int n) { return (p >> n & 1) != 0; };
    if (g->pad6) g->towns->SetCAPCOMCPSFState(0, on(2), on(3), on(0), on(1), on(4), on(5), on(8), on(9), on(10), on(11), on(6), on(7));
    else g->towns->SetGamePadState(0, on(4), on(5), on(2), on(3), on(0), on(1), on(6), on(7), false);
}

void towns_mouse(int dx, int dy, int left, int right)
{
    if (!g) return;
    auto& port = g->towns->gameport.state.ports[1];
    port.button[0] = left != 0;
    port.button[1] = right != 0;
    if (dx || dy) port.mouseMotion.Set(port.mouseMotion.x() - dx, port.mouseMotion.y() - dy);
}

int towns_mouse_to(int x, int y)
{
    if (!g || !g->towns->state.mouseBIOSActive) return 0;
    return g->towns->ControlMouse(x, y, g->towns->state.tbiosVersion);
}

void towns_set_mhz(int mhz)
{
    if (g) g->towns->state.currentFreq = g->towns->state.fastModeFreq = mhz;
}

int towns_fd_insert(int d, const char* path)
{
    if (!g || d < 0 || d > 1) return 0;
    return g->towns->fdc.LoadD77orRDDorRAW(unsigned(d), path, g->towns->state.townsTime, false);
}

void towns_fd_eject(int d) { if (g && d >= 0 && d < 2) g->towns->fdc.Eject(unsigned(d)); }

const char* towns_cd_insert(const char* path)
{
    if (!g) return "Not started";
    unsigned e = g->towns->cdrom.LoadDiscImage(path);
    return e == DiscImage::ERROR_NOERROR ? nullptr : DiscImage::ErrorCodeToText(e);
}

void towns_cd_eject(void) { if (g) g->towns->cdrom.Eject(); }
void towns_flush_disks(void) { if (g) g->towns->fdc.SaveModifiedDiskImages(); }
int towns_activity(void) { return g ? g->activity : 0; }

uint8_t* towns_ram(size_t* size)
{
    if (!g) return nullptr;
    auto& r = g->towns->physMem.state.RAM;
    *size = r.size();
    return r.data();
}

const uint8_t* towns_cmos(size_t* size)
{
    if (!g) return nullptr;
    *size = TOWNS_CMOS_SIZE;
    return g->towns->physMem.state.CMOSRAM;
}

size_t towns_save_state(uint8_t* out, size_t max)
{
    if (!g) return 0;
    if (!out) {
        g->towns->cdrom.WaitUntilAsyncWaveReaderFinished();
        g->towns->fdc.SaveModifiedDiskImages();
        g->state = g->towns->SaveStateMem();
        return g->state.size();
    }
    if (max < g->state.size()) return 0;
    std::memcpy(out, g->state.data(), g->state.size());
    return g->state.size();
}

int towns_load_state(const uint8_t* in, size_t size)
{
    if (!g) return 0;
    if (!g->towns->LoadStateMem(std::vector<uint8_t>(in, in + size))) return 0;
    g->towns->var.powerOff = false;
    restartClock();
    return 1;
}
}
