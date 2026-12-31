// PocketPlug's door into CloudpilotEmu (see ppalm.h)
// SPDX-License-Identifier: GPL-3.0-or-later

#include "ppalm.h"
#include <algorithm>
#include <cmath>
#include <cstring>
#include <memory>
#include <stdexcept>
#include <string>
#include <vector>
#include "ButtonEvent.h"
#include "DbInstaller.h"
#include "EmDevice.h"
#include "EmHAL.h"
#include "EmMemory.h"
#include "EmROMReader.h"
#include "EmSession.h"
#include "EmSystemState.h"
#include "EmTransportSerialNull.h"
#include "ExternalStorage.h"
#include "Feature.h"
#include "Frame.h"
#include "Logging.h"
#include "Miscellaneous.h"
#include "Nibbler.h"
#include "ROMStubs.h"
#include "SuspendContextClipboardCopy.h"
#include "SuspendContextClipboardPaste.h"
#include "SuspendManager.h"

extern "C" void MyAssertFailed(const char* what, const char* file, unsigned int line)
{
    throw std::runtime_error(std::string(what) + " (" + file + ":" + std::to_string(line) + ")");
}

namespace {
struct Pwm { uint64_t at; double freq, duty; };
std::vector<Pwm> s_events;
double s_freq = -1, s_duty = 0, s_phase = 0, s_debt = 0, s_level = 0;
bool s_open = false, s_dead = false;
Frame& frameBuf() { static Frame f(320 * 480 * 4); return f; }

struct Hook { Hook() { EmHAL::onPwmChange.AddHandler([](double f, double d) { s_events.push_back({ gSession->GetSystemCycles(), f, d }); }); } };

template <typename F> bool guarded(F f)
{
    if (!s_open || s_dead) return false;
    try { return f(); } catch (const std::exception& e) { logPrintf("%s", e.what()); s_dead = true; return false; }
}
}

const char* ppalm_open(const uint8_t* rom, size_t size, const char* device)
{
    static Hook hook;
    try {
        ppalm_close();
        auto copy = std::make_unique<uint8_t[]>(size);
        std::memcpy(copy.get(), rom, size);
        EmROMReader reader(copy.get(), size);
        if (!reader.Read()) return "This isn't a Palm ROM";
        auto dev = std::make_unique<EmDevice>(device);
        if (!dev->Supported()) return "This Palm isn't known";
        if (!dev->SupportsROM(reader)) return "This ROM belongs to another Palm";
        Feature::SetClipboardIntegration(false);
        Feature::SetNetworkRedirection(false);
        if (!gSession->Initialize(dev.release(), copy.get(), size)) return "The Palm couldn't start";
        copy.release();
    } catch (const std::exception& e) { static std::string why; why = e.what(); return why.c_str(); }
    s_open = true; s_dead = false; s_events.clear(); s_freq = -1; s_phase = s_debt = s_level = 0;
    return nullptr;
}

void ppalm_close()
{
    if (!s_open) return;
    s_open = false;
    try { gSession->Deinitialize(); } catch (const std::exception&) {}
}

size_t ppalm_run(double seconds, int16_t* out, size_t max, bool* ok)
{
    constexpr double RATE = 44100;
    size_t n = 0;
    s_debt += seconds;
    *ok = guarded([&] {
        while (s_debt > 0) {
            if (SuspendManager::IsSuspended()) {
                auto& c = SuspendManager::GetContext();
                if (c.GetKind() == SuspendContext::Kind::clipboardCopy) c.AsContextClipboardCopy().Resume();
                else if (c.GetKind() == SuspendContext::Kind::clipboardPaste) c.AsContextClipboardPaste().Resume("");
                else c.Cancel();
            }
            double clock = gSession->GetClocksPerSecond();
            uint64_t from = gSession->GetSystemCycles();
            uint32_t want = uint32_t(std::clamp(s_debt * clock, 1.0, 20000.0)), got = gSession->RunEmulation(want);
            if (!got) got = want;
            // the sound of these cycles: the pulse as a square wave; above hearing it is a way to play samples, so its width is the level
            double t = got / clock * RATE + s_level; size_t count = size_t(t); s_level = t - double(count);
            size_t e = 0;
            for (size_t i = 0; i < count; i++) {
                uint64_t at = from + uint64_t(double(got) * double(i) / double(count));
                while (e < s_events.size() && s_events[e].at <= at) { s_freq = s_events[e].freq; s_duty = s_events[e].duty; e++; }
                double v = 0;
                if (s_freq > 0) {
                    if (s_freq > 7000) v = std::clamp(s_duty, 0.0, 1.0) - 0.5;
                    else if (s_duty > 0 && s_duty < 1) { s_phase += s_freq / RATE; s_phase -= std::floor(s_phase); v = s_phase < s_duty ? 0.5 : -0.5; }
                }
                if (n < max) out[n++] = int16_t(v * 14000);
            }
            while (e < s_events.size()) { s_freq = s_events[e].freq; s_duty = s_events[e].duty; e++; }
            s_events.clear();
            s_debt -= got / clock;
        }
        return true;
    });
    if (!*ok) s_debt = 0;
    return n;
}

void ppalm_size(int* w, int* h)
{
    *w = *h = 160;
    if (s_open) { ScreenDimensions d = gSession->GetDevice().GetScreenDimensions(); *w = int(d.Width()); *h = int(d.Height()); }
}

bool ppalm_frame(uint32_t* out, bool colour)
{
    int w, h; ppalm_size(&w, &h);
    return guarded([&] {
        if (!gSession->IsPowerOn()) return false;
        Frame& f = frameBuf();
        if (!EmHAL::CopyLCDFrame(f, true)) return false;
        if (int(f.lineWidth * f.scaleX) != w || int(f.lines * f.scaleY) != h) return false;
        // grey levels: a white background (colour Palms show grey too), or the green-grey of the plain screens
        uint32_t grey[16];
        for (int i = 0; i < 16; i++) {
            auto mix = [&](int a, int b) { return uint32_t(a + (b - a) * i / 15); };
            grey[i] = colour ? 0xff000000u | mix(255, 0) * 0x010101u : 0xff000000u | mix(0xb4, 0x1c) << 16 | mix(0xbe, 0x22) << 8 | mix(0xa2, 0x20);
        }
        std::vector<uint32_t> line(f.lineWidth);
        uint16_t map = f.bpp == 2 ? EmHAL::GetLCD2bitMapping() : 0;
        for (uint32_t y = 0; y < f.lines; y++) {
            const uint8_t* src = f.GetBuffer() + y * f.bytesPerLine;
            auto bits = [&](auto& nib, auto pen) { nib.reset(src, f.margin); for (auto& p : line) p = pen(nib.nibble()); };
            switch (f.bpp) {
            case 1: { Nibbler<1> n; bits(n, [&](uint8_t v) { return grey[v ? 15 : 0]; }); break; }
            case 2: { Nibbler<2> n; bits(n, [&](uint8_t v) { return grey[map >> (4 * v) & 15]; }); break; }
            case 4: { Nibbler<4> n; bits(n, [&](uint8_t v) { return grey[v & 15]; }); break; }
            default: { const uint8_t* s = src + 4 * f.margin; for (auto& p : line) { p = 0xff000000u | uint32_t(s[0]) << 16 | uint32_t(s[1]) << 8 | s[2]; s += 4; } break; }
            }
            for (int sy = 0; sy < f.scaleY; sy++) { uint32_t* d = out + (y * f.scaleY + uint32_t(sy)) * uint32_t(w); for (uint32_t x = 0; x < f.lineWidth; x++) for (int sx = 0; sx < f.scaleX; sx++) *d++ = line[x]; }
        }
        return true;
    });
}

void ppalm_pen(int x, int y, bool down) { guarded([&] { gSession->QueuePenEvent(down ? PenEvent::down(x, y) : PenEvent::up()); return true; }); }

void ppalm_button(int id, bool down)
{
    static const ButtonEvent::Button b[] = { ButtonEvent::Button::app1, ButtonEvent::Button::app2, ButtonEvent::Button::app3, ButtonEvent::Button::app4,
        ButtonEvent::Button::rockerUp, ButtonEvent::Button::rockerDown, ButtonEvent::Button::power };
    if (id < 0 || id > 6) return;
    guarded([&] { gSession->QueueButtonEvent(ButtonEvent(b[id], down ? ButtonEvent::Type::press : ButtonEvent::Type::release)); return true; });
}

void ppalm_key(int c) { guarded([&] { gSession->QueueKeyboardEvent(KeyboardEvent(uint16_t(c))); return true; }); }
void ppalm_reset(int kind)
{
    if (!s_open) return;
    s_dead = false;                         // a reset also gets it out of a crash
    guarded([&] { gSession->Reset(kind == 2 ? EmSession::ResetType::hard : kind == 1 ? EmSession::ResetType::noext : EmSession::ResetType::soft); return true; });
}
bool ppalm_ready() { return s_open && !s_dead && gSystemState.IsUIInitialized(); }
bool ppalm_setup_done() { return s_open && !s_dead && gSystemState.IsSetupComplete(); }

int ppalm_install(const uint8_t* file, size_t size)
{
    int r = -1;
    std::vector<uint8_t> copy(file, file + size);
    guarded([&] { r = int(DbInstaller(copy.size(), copy.data()).Install()); return true; });
    return r;
}

bool ppalm_launch(const char* name) { return guarded([&] { return gSession->LaunchAppByName(name); }); }

void ppalm_autooff(unsigned seconds) { guarded([&] { if (gSystemState.IsUIInitialized()) SysSetAutoOffTime(UInt16(seconds)); return true; }); }
void ppalm_clock() { guarded([&] { if (gSystemState.IsUIInitialized()) { EmHAL::ResetRTC(); SetCurrentDate(); } return true; }); }

// a state: how long the registers' part is, how long the memory is, then both
size_t ppalm_save_size()
{
    size_t n = 0;
    guarded([&] { if (gSession->Save()) n = 8 + gSession->GetSavestate().GetSize() + gSession->GetMemorySize(); return true; });
    return n;
}
bool ppalm_save(uint8_t* out, size_t size)
{
    return guarded([&] {
        auto& s = gSession->GetSavestate();
        uint32_t n = uint32_t(s.GetSize()), m = gSession->GetMemorySize();
        if (size != size_t(8) + n + m) return false;
        std::memcpy(out, &n, 4); std::memcpy(out + 4, &m, 4);
        std::memcpy(out + 8, s.GetBuffer(), n); std::memcpy(out + 8 + n, gSession->GetMemoryPtr(), m);
        return true;
    });
}

bool ppalm_load(const uint8_t* p, size_t size)
{
    if (!s_open || size < 8) return false;
    uint32_t n, m; std::memcpy(&n, p, 4); std::memcpy(&m, p + 4, 4);
    if (size != size_t(8) + n + m || m != gSession->GetMemorySize()) return false;
    s_dead = false;
    return guarded([&] {
        std::vector<uint8_t> copy(p, p + size);
        if (!EmMemory::LoadMemoryV4(&copy[8 + n], m)) return false;
        return gSession->Load(n, &copy[8]);
    });
}
