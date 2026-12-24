// PocketPlug - Epoch Cassette Vision. See cassvisn.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "cassvisn.h"
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <type_traits>

#pragma GCC diagnostic push
#pragma GCC diagnostic ignored "-Wall"
#pragma GCC diagnostic ignored "-Wextra"
namespace pd777 {
#include "pd777/PD777.h"
#include "pd777/Decoder.inc"
#include "pd777/KeyStatus.inc"
#include "pd777/PD777.inc"
#include "pd777/PD777Config.inc"
#include "pd777/PD777Graphics.inc"
#include "pd777/Stack.inc"
#include "pd777/romSetup.inc"
// PD777 can carry a built-in game; there is none here
const u16 PD777::rawRom[4096] = {};
const u8 PD777::patternRom[686] = {};
const u8 PD777::patternRom8[98] = {};
const u8 PD777::characterAttribute[0x80 * 2] = { 0xff, 0 };
}
#pragma GCC diagnostic pop

static const int W = 375, H = 240;
static const double CPU_CLOCK = 3579545.0 / 2.5, RATE = 44100.0;

struct CassVisionCore::Impl : public pd777::PD777 {
    typedef pd777::u8 u8;
    uint32_t image[W * H] = {};
    std::vector<int16_t> audio;
    uint32_t inputs = 0, crc = 0;
    int course = 2;
    bool presented = false, loaded = false;

    // everything besides the chip itself that a save state needs
    struct Extra {
        float pad[4];                 // the knobs, 0-125
        int32_t ramp[4];              // how long each has been turning
        float gunX, gunY;
        struct Voice { int32_t value; double phase, volume; int32_t rev, revTime; } voice[2];
        int64_t audioClock;
        double audioAcc;
    } x;

    void start()
    {
        crt.reset(); stack.reset(); regs.reset(); sound.reset(); graphBuffer.reset();
        std::memset(ram, 0, sizeof(ram));
        calledVBLK = false;
        std::memset(&x, 0, sizeof(x));
        for (float& p : x.pad) p = 62;
        x.gunX = x.gunY = -1;
        for (auto& v : x.voice) { v.value = 1; v.volume = 1; }
        for (auto& p : image) p = 0xff000000;
    }

    const uint8_t* ramData() const { return ram; }
    void graphBuffer_reset() { graphBuffer.reset(); }

    // ---- picture: dots 10-84 of 91, 60 lines
    void present() override
    {
        for (int y = 0; y < H; y++)
            for (int i = 0; i < W; i++) image[y * W + i] = 0xff000000 | frameBuffer[y * frameBufferWidth + 10 * dotWidth + i];
        presented = true;
    }

    // ---- sound: two square waves of 15734 / (n - 1) Hz; "reverberation" lets the note die away
    void audioTo(int64_t clock)
    {
        x.audioAcc += double(clock - x.audioClock) * RATE / CPU_CLOCK;
        x.audioClock = clock;
        int n = int(x.audioAcc);
        x.audioAcc -= n;
        for (; n > 0; n--) {
            double out = 0;
            for (int c = 0; c < 2; c++) {
                auto& v = x.voice[c];
                if (v.value < 2) continue;
                double lvl = v.phase < 0.5 ? 1.0 : -1.0;
                v.phase += 15734.0 / (v.value - 1) / RATE;
                v.phase -= std::floor(v.phase);
                if (v.rev) { lvl *= v.volume; if (++v.revTime > int(RATE * 0.04)) v.volume *= 0.99935; }
                out += lvl * (c ? 0.25 : 1.0);
            }
            if (audio.size() < 44100) audio.push_back(int16_t(out * 6500));
        }
    }
    void note(int c, int64_t clock, int value, bool rev)
    {
        audioTo(clock);
        auto& v = x.voice[c];
        v.value = value;
        if (rev && !v.rev) { v.revTime = 0; v.volume = 1; }
        v.rev = rev;
    }
    void setFLS(const pd777::s64 clock, const u8 value, const bool rev) override { note(0, clock, value, rev); }
    void setFRS(const pd777::s64 clock, const u8 value, const bool rev) override { note(1, clock, value, rev); }

    // ---- controls
    bool knob(int i, u8& value) { value = u8(x.pad[i]) & 0x7f; return true; }
    bool isPD1(u8& v) override { return knob(0, v); }
    bool isPD2(u8& v) override { return knob(1, v); }
    bool isPD3(u8& v) override { return knob(2, v); }
    bool isPD4(u8& v) override { return knob(3, v); }
    bool isGunPortLatch(u8& value) override
    {
        value = inputs >> 13 & 1 ? 2 : 0;
        if (!value || x.gunX < 0) return false;
        // the gun sees light where it points: anything but black within a dot of it
        const int gx = int(x.gunX * (W - 1)), gy = int(x.gunY * (H - 1));
        for (int dy = -4; dy <= 4; dy += 4) for (int dx = -5; dx <= 5; dx += 5) {
            const int px = gx + dx, py = gy + dy;
            if (px >= 0 && px < W && py >= 0 && py < H && (image[py * W + px] & 0xffffff)) return true;
        }
        return false;
    }
    void readKIN(pd777::KeyStatus& key) override
    {
        key.clear();
        const uint32_t i = inputs;
        if (i & 0x001) key.setUp();
        if (i & 0x002) key.setDown();
        if (i & 0x004) key.setLeverSwitch1Left();
        if (i & 0x008) key.setLeverSwitch1Right();
        if (i & 0x010) key.setPush1();
        if (i & 0x020) key.setPush2();
        if (i & 0x040) key.setPush3();
        if (i & 0x080) key.setPush4();
        if (i & 0x100) key.setGameStartKey();
        if (i & 0x200) key.setGameSelectKey();
        if (i & 0x400) key.setLeverSwitch2Left();
        if (i & 0x800) key.setLeverSwitch2Right();
        if (i & 0x1000) key.setAux();
        key.setCourseSwitch(u8(course + 1));
    }
    void turnKnobs()
    {
        // knob 1 up / down, knob 2 left / right, knob 3 lever 2, knob 4 PUSH 3 / 4
        static const int DEC[4] = { 0, 2, 10, 6 }, INC[4] = { 1, 3, 11, 7 };
        for (int k = 0; k < 4; k++) {
            const int d = int(inputs >> INC[k] & 1) - int(inputs >> DEC[k] & 1);
            x.ramp[k] = d ? std::min(x.ramp[k] + 1, 24) : 0;
            x.pad[k] = std::min(125.f, std::max(0.f, x.pad[k] + d * (0.8f + x.ramp[k] * 0.09f)));
        }
    }

    template <class F> void each(F f)
    {
        f(&crc, 4); f(ram, sizeof(ram)); f(&crt, sizeof(crt)); f(&regs, sizeof(regs)); f(&stack, sizeof(stack));
        f(&sound, sizeof(sound)); f(&calledVBLK, sizeof(calledVBLK)); f(&x, sizeof(x)); f(image, sizeof(image));
    }
};

CassVisionCore::CassVisionCore() : m(new Impl) { m->init(); m->start(); }
CassVisionCore::~CassVisionCore() {}

bool CassVisionCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    static_assert(std::is_trivially_copyable<pd777::Registers>::value && std::is_trivially_copyable<pd777::Stack>::value
        && std::is_trivially_copyable<pd777::Sound>::value && std::is_trivially_copyable<pd777::CRT>::value, "saved as they are");
    const std::vector<uint8_t>* cart = nullptr;
    for (auto& r : roms) if (r.data.size() == 0x13d0) cart = &r.data;
    if (!cart) { error = roms.empty() ? "Pick a cassette: the console has no game of its own" : "This isn't a Cassette Vision cassette"; return false; }
    if (!m->setupCode(cart->data() + 0x4d0, 0xf00) || !m->setupPattern(cart->data(), 0x4d0)) { error = "The cassette could not be read"; return false; }
    uint32_t c = 0xffffffffu;
    for (uint8_t b : *cart) { c ^= b; for (int i = 0; i < 8; i++) c = c >> 1 ^ (c & 1 ? 0xedb88320u : 0); }
    m->crc = ~c;
    m->loaded = true;
    m->start();
    return true;
}

void CassVisionCore::reset() { m->start(); }

void CassVisionCore::runFrame()
{
    if (!m->loaded) return;
    m->turnKnobs();
    m->presented = false;
    for (int guard = 0; guard < 91 * 264 && !m->presented; guard++) m->execute();
    // execute() counts the last instruction after showing the picture, so nothing is lost between frames
}

const uint32_t* CassVisionCore::frameBuffer() const { return m->image; }

size_t CassVisionCore::readAudio(int16_t* out, size_t maxSamples)
{
    const size_t n = std::min(maxSamples, m->audio.size());
    std::memcpy(out, m->audio.data(), n * 2);
    m->audio.erase(m->audio.begin(), m->audio.begin() + long(n));
    return n;
}

void CassVisionCore::setInputs(uint32_t pressed) { m->inputs = pressed; }
void CassVisionCore::setAnalog(int stick, float x, float y) { if (stick == 2) { m->x.gunX = x; m->x.gunY = y; } }
void CassVisionCore::setOption(int id, int value) { if (id == 0) m->course = std::max(0, std::min(4, value)); }

void CassVisionCore::memory(std::vector<MemRegion>& out)
{
    out.push_back({ "ram", m->ramData(), 0x80 });            // 7-bit bytes
    out.push_back({ "game", (const uint8_t*)&m->crc, 4 });
}

bool CassVisionCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'C', 'V', 'S', '1' });
    m->each([&](void* p, size_t n) { out.insert(out.end(), (uint8_t*)p, (uint8_t*)p + n); });
    return true;
}

bool CassVisionCore::loadState(const std::vector<uint8_t>& in)
{
    size_t size = 4;
    m->each([&](void*, size_t n) { size += n; });
    if (in.size() != size || std::memcmp(in.data(), "CVS1", 4) || std::memcmp(in.data() + 4, &m->crc, 4)) return false;   // another cassette's
    const uint8_t* q = in.data() + 4;
    m->each([&](void* p, size_t n) { std::memcpy(p, q, n); q += n; });
    m->graphBuffer_reset();
    return true;
}
