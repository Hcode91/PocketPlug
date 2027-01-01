// PocketPlug - Exelvision EXL 100. See exelv.h.
// SPDX-License-Identifier: GPL-2.0-or-later
#include "exelv.h"

namespace {
// what each key types by itself, and after SHIFT; row * 8 + bit
const char* const KEYS[2] = {
    "Z\x01\x01\x01\x01" "E _" "\x01\x01X/\x01R?\x01" "\x01\x01V+1680" "A\x08" "C.239#" "\x01OH<TMNG" "SUK>Y\x01" "BD" "WPJ~47*F" "QIL\r5%",
    "\x01\x01\x01\x01\x01\x01\x01-" "\x01\x01\x01:\x01\x01,\x01" "\x01\x01\x01=&$!\x01" "\x01\x01\x01;\x01\"\x01)" "\x01\x01\x01[\x01\x01\x01\x01" "\x01\x01\x01]\x01\x01\x01\x01" "\x01\x01\x01^'\x01\\\x01" "\x01\x01\x01\x01(@" };
}

ExelvCore::ExelvCore() : HomeCore("EXL1"), m_frame(size_t(Tms3556::W * Tms3556::H), 0xff000000) { m_hold = 6; m_mods[4] = 1; }

bool ExelvCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        auto take = [&](const char* name, uint8_t* to, size_t n, int bit) { if (r.name == name && r.data.size() == n) { std::copy(r.data.begin(), r.data.end(), to); got |= bit; return true; } return false; };
        if (take("exl100in.bin", m_rom, 0x800, 1) || take("exl100_7041.bin", m_subRom, 0x1000, 2)) continue;
        if (&r == &roms.back()) m_cart = r.data;
    }
    if (got != 3) { error = got & 1 ? "Missing exl100_7041.bin (from exl100.zip)" : "Missing exl100in.bin (from exl100.zip)"; return false; }
    if (!m_cart.empty() && (m_cart.size() < 0x800 || m_cart.size() > 0x10000)) { error = "Not an Exelvision cartridge"; return false; }
    reset();
    return true;
}

void ExelvCore::loaded()
{
    m_cpu.user = m_sub.user = this;
    m_cpu.read = [](void* c, uint16_t a) { return static_cast<ExelvCore*>(c)->read(a); };
    m_cpu.write = [](void* c, uint16_t a, uint8_t d) { static_cast<ExelvCore*>(c)->write(a, d); };
    m_cpu.portIn = [](void* c, int p) { return static_cast<ExelvCore*>(c)->mainIn(p); };
    m_cpu.portOut = [](void* c, int p, uint8_t d) { static_cast<ExelvCore*>(c)->mainOut(p, d); };
    m_sub.portIn = [](void* c, int p) { return static_cast<ExelvCore*>(c)->subIn(p); };
    m_sub.portOut = [](void* c, int p, uint8_t d) { static_cast<ExelvCore*>(c)->subOut(p, d); };
    m_vdp.frame = m_frame.data();
    m_talk.relink(nullptr);
}

void ExelvCore::blocks(Blocks& b)
{
    b.push_back({ &m_cpu.s, sizeof(m_cpu.s) }); b.push_back({ &m_sub.s, sizeof(m_sub.s) }); b.push_back({ &m_vdp.s, sizeof(m_vdp.s) });
    b.push_back({ &m_talk, sizeof(m_talk) }); b.push_back({ &m_s, sizeof(m_s) });
}

void ExelvCore::reset()
{
    fresh(); m_s = State();
    m_cpu.init(m_rom, 0x800, 128, false, 2, true);
    m_sub.init(m_subRom, 0x1000, 128, true, 2, false);
    m_vdp.reset();
    m_talk.init(nullptr);
    m_said.clear(); m_s.ray[0].next = m_s.ray[1].next = uint64_t(CLOCK * 2);
    loaded();
    m_cpu.reset(); m_sub.reset();
}

// ---- the main processor ----
uint8_t ExelvCore::read(uint16_t a)
{
    switch (a) {
    case 0x124: return m_vdp.vramR();
    case 0x125: return m_vdp.regR();
    case 0x128: return m_vdp.initptr();
    case 0x130: return m_s.toMain;
    }
    if (a >= 0x200 && a < 0x8000) {
        if (m_cart.empty()) return 0;
        size_t at = m_cart.size() == 0x7e00 ? size_t(a - 0x200) : size_t(a);
        return m_cart[at % m_cart.size()];
    }
    if (a >= 0xc000 && a < 0xc800) return m_s.ram[a - 0xc000];
    return 0;
}
void ExelvCore::write(uint16_t a, uint8_t d)
{
    if (a == 0x12d) m_vdp.regW(d);
    else if (a == 0x12e) m_vdp.vramW(d);
    else if (a == 0x130) m_s.toSub = d;
    else if (a >= 0xc000 && a < 0xc800) m_s.ram[a - 0xc000] = d;
}
uint8_t ExelvCore::mainIn(int port)
{
    if (port) return 0xff;
    return uint8_t((m_s.subB >> 7) | (tapeLevel(m_cpu.cycles(), CLOCK, 24) ? 0 : 0x10));
}
void ExelvCore::mainOut(int port, uint8_t d)
{
    if (port != 1) return;
    if ((d ^ m_s.portB) & 8) tapeOut(d >> 3 & 1, m_cpu.cycles(), CLOCK);
    m_s.portB = d;
}

// ---- the one for keys and speech ----
uint8_t ExelvCore::subIn(int port)
{
    if (port == 0) {
        speechTo(m_sub.cycles());
        return uint8_t((m_talk.intq_r() ? 8 : 0) | (m_talk.readyq_r() ? 0x80 : 0) | (m_s.portB & 1) << 2 | (m_s.portB & 2) << 3);
    }
    if (port == 2) return m_s.subB & 0x20 ? 0xff : m_s.toSub;
    if (port == 3) { speechTo(m_sub.cycles()); return m_talk.status_r(); }
    return 0xff;
}
void ExelvCore::subOut(int port, uint8_t d)
{
    if (port == 1) {
        speechTo(m_sub.cycles());
        m_talk.combined_rsq_wsq_w(d & 3);
        if ((m_s.subB & 4) && !(d & 4)) m_cpu.hold();
        if (!(m_s.subB & 0x40) && (d & 0x40)) m_s.toMain = m_s.subC;
        m_s.subB = d;
    } else if (port == 2) m_s.subC = d;
    else if (port == 3) { speechTo(m_sub.cycles()); m_talk.data_w(d); }
}

void ExelvCore::speechTo(uint64_t t)
{
    if (t <= m_s.talkAt) return;
    m_s.talkAcc += double(t - m_s.talkAt) * (640000 / CLOCK); m_s.talkAt = t;
    int n = int(m_s.talkAcc); m_s.talkAcc -= n;
    m_talk.run(n, &m_said);
}

// The keyboard and the joysticks talk over infrared light the way a television's remote control does: a pulse to wake the
// receiver, a start bit and six bits of which key, over and over while it's held, and code 62 when it's let go. A joystick
// has a code for each of eight directions and its two buttons (36 up left, 1 up, 33 up right, 2 right ...) and sends one at a time
int ExelvCore::held(int who, int last) const
{
    // SHIFT, CTL and FCT are pressed before a key, not with it
    if (!who) for (int i = 0; i < 62; i++) if (i != 32 && i != 8 && i != 15 && row(i >> 3) >> (i & 7) & 1) {
        if (!m_s.primed && last != i) for (int m : { 32, 8, 15 }) if (row(m >> 3) >> (m & 7) & 1) return m;
        return i;
    }
    uint32_t j = m_in >> (who * 8);
    static const int8_t dir[3][3] = { { 36, 1, 33 }, { 4, -1, 2 }, { 35, 3, 34 } };
    int d = dir[1 + int(j >> 3 & 1) - int(j >> 2 & 1)][1 + int(j >> 1 & 1) - int(j & 1)], f = j & 16 ? 6 : j & 32 ? 7 : -1;
    return d < 0 || (f >= 0 && last != f) ? f : d;
}

void ExelvCore::remote(uint64_t now)
{
    const double us = CLOCK / 1e6;
    for (int w = 0; w < 2; w++) {
        auto& r = m_s.ray[w];
        while (now >= r.next) {
            int line = w ? Tms7000::INT3 : Tms7000::INT1;
            auto after = [&](double t, bool on) { m_sub.line(line, on); r.next += uint64_t(t * us); };
            if (!r.sending) {
                int code = held(w, 255);
                if (code < 0) { r.next += uint64_t(4000 * us); continue; }
                r.code = uint8_t(code); r.sending = 1; r.bit = r.half = 0;
                if (!w) m_s.primed = code == 32 || code == 8 || code == 15;
            }
            if (r.bit == 0) { if (!r.half) { r.half = 1; after(540, true); } else { r.half = 0; r.bit = 1; after(2840, false); } continue; }
            if (r.bit == 1) { if (!r.half) { r.half = 1; after(540, true); } else { r.half = 0; r.bit = 2; after(590, false); } continue; }
            if (r.bit == 8) {
                m_sub.line(line, false);
                if (r.sending == 2) { r.bit = 0; r.sending = 0; r.next += uint64_t(8000 * us); continue; }
                int code = held(w, r.code);
                if (code == r.code && ++r.half < 18) { r.next += uint64_t(5000 * us); continue; }     // 90 ms until it says it again
                r.bit = r.half = 0;
                if (code == r.code) continue;
                if (code >= 0 && (m_in >> (w * 8) & 48)) { r.code = uint8_t(code); r.next += uint64_t(25000 * us); }
                else { r.sending = 2; r.code = 62; r.next += uint64_t(3000 * us); }
                continue;
            }
            bool b = r.code >> (r.bit - 2) & 1;
            if (!r.half) { r.half = 1; after(590, b); } else { r.half = 0; r.bit++; after(540, !b); }
        }
    }
}

// ---- tapes and time ----
bool ExelvCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 1) {
        m_tape[1].clear(); h.head[1].rewind();
        if (path.empty()) return true;
        auto d = TapeWave::file(path);
        return d.empty() || m_tape[1].fromWav(d, error);
    }
    if (drive == 3) {
        auto c = TapeWave::file(path);
        if (c.size() < 0x800 || c.size() > 0x10000 || TapeWave::isWav(c)) { error = "Not an EXL 100 cartridge (.bin, .rom)"; return false; }
        m_cart = c; reset();
        return true;
    }
    if (drive != 0 && drive != 2) { error = "No such drive"; return false; }
    auto d = TapeWave::file(path);
    if (d.empty()) { error = "The file couldn't be read"; return false; }
    if (!TapeWave::isWav(d)) { error = "Not a tape (.wav)"; return false; }
    if (!m_tape[0].fromWav(d, error)) return false;
    h.head[0].rewind(); h.deck = 0;
    if (drive == 0 && !m_quiet) start();
    return true;
}
void ExelvCore::start()
{
    reset(); h.head[0].rewind();
    // ExelBASIC wants ESC once the recorder is on
    if (!m_tape[0].empty() && !m_cart.empty()) type("LOAD\"1\"\r\x02\x0a\x1b\x01RUN\r", 150);
}

bool ExelvCore::press(char c, uint8_t* rows)
{
    if (c >= 'a' && c <= 'z') c = char(c - 32);
    if (c == 0x1b) { rows[1] |= 0x10; return true; }
    for (int s = 0; s < 2; s++) if (const char* p = c > 1 ? strchr(KEYS[s], c) : nullptr) {
        int k = int(p - KEYS[s]);
        rows[k >> 3] |= uint8_t(1 << (k & 7)); if (s) rows[4] |= 1;
        return true;
    }
    return false;
}

void ExelvCore::frame()
{
    for (int y = 0; y < 313; y++) {
        h.cycles += CLOCK / 50 / 313;
        uint64_t to = uint64_t(h.cycles);
        while (m_cpu.s.cyc < to || m_sub.s.cyc < to) {
            if (m_cpu.s.cyc <= m_sub.s.cyc) m_cpu.step();
            else { remote(m_sub.s.cyc); m_sub.step(); }
        }
        m_vdp.scanline();
        speechTo(m_sub.s.cyc);
        for (auto v : m_said) { m_s.voiceBefore = m_s.voice; m_s.voice = v; m_s.voiceAt = h.audioAt; }
        m_said.clear();
        float v = (m_s.portB & 8 ? -4500.f : 4500.f) + m_s.voice * 0.8f;
        for (; h.audioAt < m_cpu.s.cyc; h.audioAt++) mix(v, CLOCK / 44100);
    }
}
