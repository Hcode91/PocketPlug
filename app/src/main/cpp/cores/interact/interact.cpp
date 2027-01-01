// PocketPlug - Interact Model One: see interact.h
// SPDX-License-Identifier: BSD-3-Clause
#include "interact.h"

#define ME(c) static_cast<InteractCore*>(c)
namespace {
uint8_t iR(void* c, uint16_t a, I8080::Access) { return ME(c)->read(a); }
void iW(void* c, uint16_t a, uint8_t d, I8080::Access) { ME(c)->write(a, d); }
uint8_t iI(void*, uint8_t) { return 0xff; }
void iO(void*, uint8_t, uint8_t) {}
// row * 8 + bit, without and with SHIFT
const char PLAIN[] = "* \r\t\b\0\0\0" "210/.-,+" "\0""9876543" "BA\0?\0=\0;" "JIHGFEDC" "RQPONMLK" "ZYXWVUTS";
const char SHIFTED[] = "\0\0\0\0\0\0\0\0" "\"><@&_#^" "\0)(:!%$'" "ba\0\0\0\0\0\0" "jihgfedc" "rqponmlk" "zyxwvuts";
static_assert(sizeof(PLAIN) == 57 && sizeof(SHIFTED) == 57, "seven rows of eight");
}

InteractCore::InteractCore() : HomeCore("IACT"), m_frame(size_t(W * ZX * H * ZY), 0xff000000)
{
    m_i.ctx = this; m_i.rd = iR; m_i.wr = iW; m_i.in = iI; m_i.out = iO;
    m_mods[0] = 0xe0;
}

bool InteractCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    bool ok = false;
    for (auto& r : roms) if (r.name == "interact.rom" && r.data.size() == 0x800) { std::copy(r.data.begin(), r.data.end(), m_rom); ok = true; }
    if (!ok) { error = "Missing interact.rom (from interact.zip)"; return false; }
    reset();
    return true;
}

void InteractCore::reset()
{
    fresh(); m_s = State(); m_s.knob[0] = m_s.knob[1] = 64;
    m_i.r = {}; m_i.reset(); m_sn.s = {}; parts(); m_sn.s.enable = 1;
}

bool InteractCore::ready() { return true; }
// the built-in program asks for an L before it reads a tape
void InteractCore::start() { const TapeHead none {}; h.head[0] = none; reset(); h.deck = 0; if (!m_quiet && !m_tape[0].empty()) type("\x02\x0cL", 30); }

bool InteractCore::press(char c, uint8_t* rows)
{
    for (int s = 0; s < 2; s++) for (int i = 0; i < 56; i++) if (c && (s ? SHIFTED : PLAIN)[i] == c) { rows[i >> 3] |= uint8_t(1 << (i & 7)); if (s) rows[0] |= 0x80; return true; }
    return false;
}

// ---- sound: each of sixteen lines switches one part beside the sound chip ----
void InteractCore::parts()
{
    const auto& u = m_s.au; SN76477::Parts p {};
    const double big = u[10] ? 1.4e6 : 203548;
    p.vcoR = u[12] ? big / 12 : big; p.vcoC = u[2] ? 580e-9 : 47e-9;
    p.slfR = u[9] ? 180e3 : 37268; p.slfC = u[1] ? 1.1e-6 : 0.1e-6;
    p.shotR = 1e6; p.shotC = u[13] ? 1e-9 : 1e-6;
    p.ampR = 47e3; p.feedbackR = 47e3;
    p.attackR = u[8] ? 180e3 : 32054; p.decayR = u[11] ? 680e3 : 252325; p.attackC = u[0] ? 1.47e-6 : 0.47e-6;
    p.noiseFilterR = u[4] ? 330e3 : 76e3; p.noiseFilterC = u[3] ? 860e-12 : 390e-12; p.noiseClockR = 47e3;
    const auto keep = m_sn.s; m_sn.setParts(p, 44100); const uint8_t silent = keep.enable; m_sn.s = keep; m_sn.s.enable = silent;
    m_sn.s.vcoMode = u[12]; m_sn.s.vcoVolts = u[15] ? 1.41 : 0;
    m_sn.s.mixer = uint8_t((m_s.mixer >> 2 & 1) | (m_s.mixer & 1) << 1 | (m_s.mixer >> 1 & 1) << 2);
    m_sn.s.envelope = uint8_t(u[6] | u[7] << 1);
    m_sn.enable(u[14]);
}
void InteractCore::audioTo(uint64_t t)
{
    for (; m_s.heard < double(t); m_s.heard += CLOCK / 44100) mix(float(m_sn.next() * 9000) * (m_s.au[5] ? 0.6f : 1.f) + (m_s.b & 0x80 ? 0.f : 7000.f), 1);
}

// ---- memory ----
uint8_t InteractCore::read(uint16_t a)
{
    if (a >= 0x4000) return m_s.ram[a];
    if (a < 0x800) return m_rom[a];
    if (a >= 0x3800 && a < 0x3808) {
        const int r = a & 7;
        if (r < 7) return uint8_t(~row(r));
        {
            const uint32_t j = m_turn ? m_in & ~((m_in & 0x20 ? 3u : 0u) | (m_in & 0x2000 ? 0x300u : 0u)) : m_in;
            return uint8_t(~((j & 15) | (j >> 8 & 15) << 4));
        }
    }
    if (a == 0x3000) {
        // what it measures: button, knob, button, knob, or the tape: how long the last waves were
        switch (m_s.mode & 0x38) {
        case 0x08: return m_in & 0x10 ? 0 : 0x80;
        case 0x10: return uint8_t(m_s.knob[0]);
        case 0x20: return m_in & 0x1000 ? 0 : 0x80;
        case 0x28: return uint8_t(m_s.knob[1]);
        case 0x38: {
            if (m_s.a & 0x40 && !m_s.recording) tapeLevel(m_s.now, CLOCK);
            return uint8_t((m_s.now / 128 & 0x7f) | ((h.head[h.deck].at + 1) >> 1 & 1) << 7); }
        default: return 0;
        }
    }
    return 0xff;
}

void InteractCore::write(uint16_t a, uint8_t d)
{
    if (a >= 0x4000) { m_s.ram[a] = d; return; }
    switch (a) {
    case 0x1000: {
        if (!(d & 0x40)) m_s.toggles = m_s.recording = 0;
        else if ((d ^ m_s.a) & 0x80 && !((d ^ m_s.a) & 7)) {
            // the tape's bit, in the same place as two colours: the first few changes are a program setting its colours
            if (m_s.toggles < 6) m_s.toggles++; else { m_s.recording = 1; tapeOut(d >> 7, m_s.now, CLOCK); }
        }
        m_s.colour[0] = d & 7; m_s.colour[2] = d >> 3 & 7; m_s.a = d; break; }
    case 0x1800: audioTo(m_s.now); m_s.colour[1] = d & 7; m_s.colour[3] = d >> 3 & 7; m_s.b = d; break;
    case 0x2000: case 0x2001: case 0x2002: case 0x2003: case 0x2800: case 0x2801: case 0x2802: case 0x2803: {
        const int i = (a & 3) | (a >> 9 & 4); const uint8_t hi = d >> 7, lo = d >> 6 & 1;
        if (m_s.au[i] != hi || m_s.au[i + 8] != lo) { audioTo(m_s.now); m_s.au[i] = hi; m_s.au[i + 8] = lo; parts(); }
        break; }
    case 0x3000: m_s.mode = d & 0xf8; if (m_s.mixer != (d & 7)) { audioTo(m_s.now); m_s.mixer = d & 7; parts(); } break;
    }
}

void InteractCore::frame()
{
    for (int p = 0; p < 2; p++) {
        const uint32_t j = m_in >> (p * 8);
        if (!m_turn || j & 0x20) m_s.knob[p] = std::clamp(m_s.knob[p] + float(j >> 1 & 1) * 2 - float(j & 1) * 2, 0.f, 128.f);
    }
    m_i.interrupt(0xff);
    const uint64_t end = m_s.late + uint64_t(CLOCK / 60); m_s.late = end;
    while (m_s.now < end) m_s.now += uint64_t(m_i.step());
    audioTo(m_s.now);
    draw();
}

void InteractCore::draw()
{
    static const uint32_t RGB[8] = { 0xff000000, 0xffe8322c, 0xff2ec840, 0xfff0e040, 0xff2c48e8, 0xffe048d8, 0xff38d8e0, 0xfff4f4f4 };
    for (int y = 0; y < H; y++) {
        uint32_t* o = &m_frame[size_t(y * ZY * W * ZX)];
        for (int x = 0; x < W; x++) { const uint32_t c = RGB[m_s.colour[m_s.ram[0x4000 + y * 32 + (x >> 2)] >> ((x & 3) * 2) & 3]]; for (int i = 0; i < ZX; i++) o[x * ZX + i] = c; }
        for (int i = 1; i < ZY; i++) std::copy_n(o, W * ZX, o + i * W * ZX);
    }
}

bool InteractCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive < 0 || drive > 2) return false;
    TapeWave& t = m_tape[drive == 1];
    if (path.empty()) { t.clear(); h.head[drive == 1].rewind(); return true; }
    const auto d = TapeWave::file(path);
    if (TapeWave::isWav(d)) { if (!t.fromWav(d, error)) return false; }
    else {
        // blocks: their length (0 = 256) and that many bytes, lowest bit first. Each bit is one wave, long for 1; after the leader
        // and between blocks come longer ones still
        if (d.size() < 300 || d.size() > 300000) { error = "This isn't an Interact tape (.cin, .k7 or .wav)."; return false; }
        t.clear(); t.add(TapeWave::UNIT / 20);
        auto wave = [&](uint32_t n, int count) { while (count--) { t.add(n); t.add(n); } };
        auto byte = [&](uint8_t v) { for (int i = 0; i < 8; i++) wave(v >> i & 1 ? 5669 : 2948, 1); };
        wave(8617, 764);
        uint8_t last = 0;
        for (size_t p = 0; p < d.size();) {
            wave(8617, last == 0xfe ? 150 : 4);
            if (p > 1) last = d[p - 1];
            size_t n = d[p] ? d[p] : 256; byte(d[p++]);
            while (n-- && p < d.size()) byte(d[p++]);
        }
        byte(0); t.add(TapeWave::UNIT);
    }
    h.head[drive == 1].rewind();
    if (drive == 0) start();
    return true;
}
