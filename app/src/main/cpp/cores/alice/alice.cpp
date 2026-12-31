// PocketPlug - Matra & Hachette Alice 32 and Alice 90. See alice.h.
// SPDX-License-Identifier: GPL-2.0-or-later
#include "alice.h"
#include <chrono>

namespace {
constexpr double CLOCK = 3579545.0 / 4;
constexpr int LINES = 312;
constexpr double TICKS = double(TapeWave::UNIT) / CLOCK;        // tape time of a cycle
int keyFor(char c)
{
    static const char* const lines[8] = { "@HPX08", "QIAY19", "BJRW2:", "CKS\0003M", "DLT\0004,", "E/U\0005-", "FNV\r6.", "GOZ 7;" };
    for (int l = 0; l < 8; l++) for (int b = 0; b < 6; b++) if (lines[l][b] == c) return l * 8 + b;
    return -1;
}
}

AliceCore::AliceCore(bool alice90) : m_90(alice90), m_cpu(this), m_frame(EF9345::W * EF9345::H, 0xff000000), m_vdp(m_frame.data())
{
    m_s = State();
    m_cpu.setExpanded(true);
}

bool AliceCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (auto& r : roms) {
        if (r.name == "alice32.rom" && r.data.size() == 0x4000) m_rom = r.data;
        if (r.name == "charset.rom" && r.data.size() == 0x2000) m_charset = r.data;
    }
    if (m_rom.empty()) { error = "Missing alice32.rom (from the alice32 zip)"; return false; }
    if (m_charset.empty()) { error = "Missing charset.rom (from the alice32 zip)"; return false; }
    m_vdp.setCharset(m_charset.data());
    std::memset(m_s.ram, 0, sizeof(m_s.ram));
    reset();
    return true;
}

void AliceCore::reset()
{
    m_s.strobe = 0; m_s.typeWhat = 0;
    std::memset(m_s.typed, 0, sizeof(m_s.typed));
    m_cpu.reset();
    m_vdp.reset();
}

void AliceCore::keyEvent(int code, bool down)
{
    if (code < 0 || code >= 64) return;
    uint8_t b = uint8_t(1 << (code & 7));
    if (down) m_s.keys[code >> 3] |= b; else m_s.keys[code >> 3] &= uint8_t(~b);
}

// ---- memory and ports ----
uint8_t AliceCore::extRead(uint16_t a)
{
    if (a >= 0xc000) return m_rom[a - 0xc000];
    int size = m_90 ? 0x8000 : m_small ? 0x2000 : 0x6000;
    if (a >= 0x3000 && a < 0x3000 + size) return m_s.ram[a - 0x3000];
    if (a >= 0xbf20 && a <= 0xbf29) return m_vdp.read(a & 15);
    if (a == 0xbfff) {
        int v = 0;
        m_s.keyboard = 1;
        for (int i = 7; i >= 0; i--) if (!(m_s.strobe >> i & 1)) { v |= row(i); if (m_90) break; }
        return uint8_t(~v);
    }
    return 0xff;
}

void AliceCore::extWrite(uint16_t a, uint8_t d)
{
    if (a >= 0x3000 && a < 0xb000) m_s.ram[a - 0x3000] = d;
    else if (a >= 0xbf20 && a <= 0xbf29) m_vdp.write(a & 15, d);
    else if (a == 0xbfff && (d >> 7) != m_s.speaker) { audioTo(m_cpu.cycles()); m_s.speaker = d >> 7; }
}

uint8_t AliceCore::portIn(int port)
{
    if (port == 1) return m_s.strobe;
    if (port != 2) return 0xff;
    int v = 0xef;                               // printer ready
    for (int i : { 0, 2, 7 }) if (!(m_s.strobe >> i & 1) && row(i) & 0x40) v &= ~2;
    // the tape moves while it's being looked at, not while the keyboard is
    const TapeWave& t = m_tape[m_s.deck]; TapeHead& h = m_s.head[m_s.deck];
    int64_t now = m_cpu.cycles(), d = now - m_s.tapeRead;
    m_s.tapeRead = now;
    if (!t.empty() && !m_s.keyboard && d > 0 && d < 4000) { h.move(t, uint32_t(double(d) * TICKS)); m_s.running = 0; }
    m_s.keyboard = 0;
    if (h.level(t)) v |= 0x10;
    return uint8_t(v);
}

void AliceCore::portOut(int port, uint8_t data, uint8_t ddr)
{
    if (port == 1) { m_s.strobe = uint8_t(data | ~ddr); m_s.keyboard = 1; }
    else if (port == 2 && (data & 1) != m_s.tapeOut) { m_s.tapeOut = data & 1; tapeOut(data & 1); }
}

// saving goes at the end of your tape
void AliceCore::tapeOut(int level)
{
    TapeWave& t = m_tape[1];
    int64_t now = m_cpu.cycles(); double d = double(now - m_s.tapeWritten) * TICKS;
    m_s.tapeWritten = now; m_s.writing = 0;
    if (d > TapeWave::UNIT) { t.silence(TapeWave::UNIT); if (t.endLevel() == level) t.add(1000); return; }
    t.add(uint32_t(d)); t.dirty = true;
}

// ---- tapes ----
// .k7 / .cas: the bytes of the tape, with short leaders that the machine couldn't have followed
bool AliceCore::fromCas(const std::vector<uint8_t>& d)
{
    TapeWave& t = m_tape[0];
    t.clear(); m_kind = -1;
    auto byte = [&](int b) { for (int i = 0; i < 8; i++) { uint32_t h = b >> i & 1 ? 2083 : 4167; t.add(h); t.add(h); } };
    size_t bits = d.size() * 8, p = 0;
    auto at = [&](size_t q) { int v = 0; for (int i = 0; i < 8; i++) v |= (d[(q + i) >> 3] >> ((q + i) & 7) & 1) << i; return v; };
    int last = 0xff; bool found = false;
    t.add(1000);                                // so that a bit starts with its high half
    while (p + 16 <= bits) {
        size_t q = p; int sync = 0;
        while (q + 8 <= bits && at(q) != 0x3c) { if (at(q) == 0x55) sync++; q++; }
        if (q + 32 > bits) break;
        int type = at(q + 8), n = at(q + 16), sum = type + n;
        if (q + 32 + size_t(n) * 8 > bits) break;
        for (int i = 0; i < n; i++) sum += at(q + 24 + size_t(i) * 8);
        if ((sum & 0xff) != at(q + 24 + size_t(n) * 8)) { if (!found) { p = q + 1; continue; } break; }
        if (type == 0 && n >= 9 && m_kind < 0) m_kind = at(q + 24 + 64);
        if (last == 0 || last == 0xff || type == 0) { t.silence(TapeWave::UNIT / 2); for (int i = 0; i < 128; i++) byte(0x55); }
        else for (int i = 0; i < std::max(1, std::min(sync / 4, 256)); i++) byte(0x55);
        byte(0x55); byte(0x3c); byte(type); byte(n);
        for (int i = 0; i <= n; i++) byte(at(q + 24 + size_t(i) * 8));
        byte(0x55);
        last = type; found = true;
        p = q + 32 + size_t(n) * 8;
    }
    for (size_t q = p; q + 8 <= bits; q += 8) byte(at(q));
    t.silence(TapeWave::UNIT);
    return found;
}

bool AliceCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 1) {
        m_tape[1].clear(); m_s.head[1].rewind();
        if (path.empty()) return true;
        auto d = TapeWave::file(path);
        return d.empty() || m_tape[1].fromWav(d, error);
    }
    if (drive != 0 && drive != 2) { error = "No such drive"; return false; }
    auto d = TapeWave::file(path);
    if (d.empty()) { error = "The file couldn't be read"; return false; }
    if (TapeWave::isWav(d)) { if (!m_tape[0].fromWav(d, error)) return false; m_kind = 0; }
    else if (!fromCas(d)) { m_tape[0].clear(); error = "No Alice program found on this tape"; return false; }
    m_s.head[0].rewind(); m_s.deck = 0;
    if (drive == 0 && !m_quiet) start();
    return true;
}
bool AliceCore::mediaSave(int drive, const std::string& path)
{
    return drive == 1 && m_tape[1].dirty && m_s.writing > 100 && m_tape[1].toWav(path);
}
void AliceCore::mediaEject(int drive) { m_tape[drive == 1].clear(); m_s.head[drive == 1].rewind(); }
int AliceCore::mediaActivity()
{
    return (m_s.running < 25 ? 1 : 0) | (m_s.writing < 25 ? 2 : 0) | m_s.head[m_s.deck].percent(m_tape[m_s.deck]) << 8;
}

void AliceCore::setOption(int id, int value)
{
    if (id == 1) start();
    else if (id == 2) m_s.deck = uint8_t(value & 1);
    else if (id == 3) m_s.head[m_s.deck].rewind();
    else if (id == 4) m_fast = value != 0;
    else if (id == 5) m_small = value != 0;
    else if (id == 6) m_quiet = value != 0;
}

void AliceCore::start()
{
    std::memset(m_s.ram, 0, sizeof(m_s.ram));
    reset();
    m_s.deck = 0; m_s.head[0].rewind();
    if (m_tape[0].empty()) return;
    m_s.typeWhat = 1; m_s.typeAt = 0; m_s.typeWait = 100; m_s.tapeIdle = 0;
}

// CLOAD and RUN for a BASIC program, CLOADM and EXEC for machine code; a key every three frames
void AliceCore::typing()
{
    if (!m_s.typeWhat) return;
    std::memset(m_s.typed, 0, sizeof(m_s.typed));
    if (m_s.typeWhat == 2) {                    // wait for the tape to have been read
        if (m_s.head[0].at < 200 || m_s.running < 30) return;
        if (++m_s.tapeIdle < 30) return;
        m_s.typeWhat = 3; m_s.typeAt = 0;
    }
    if (m_s.typeWait > 0) { m_s.typeWait--; return; }
    const char* text = m_s.typeWhat == 1 ? (m_kind == 2 ? "CLOADM\r" : "CLOAD\r") : (m_kind == 2 ? "EXEC\r" : "RUN\r");
    int step = m_s.typeAt / 8, phase = m_s.typeAt % 8;
    m_s.typeAt++;
    if (!text[step]) { m_s.typeWhat = m_s.typeWhat == 1 ? 2 : 0; return; }
    int k = keyFor(text[step]);
    if (phase < 4 && k >= 0) m_s.typed[k >> 3] |= uint8_t(1 << (k & 7));
}

// ---- time ----
void AliceCore::audioTo(int64_t t)
{
    // the average of the speaker over each sample
    const double per = CLOCK / 44100.0;
    double n = double(t - m_s.audioAt);
    m_s.audioAt = t;
    while (n > 0) {
        double k = std::min(n, per - m_s.audioAcc);
        m_s.audioAcc += k; m_s.high += m_s.speaker ? k : 0; n -= k;
        if (m_s.audioAcc >= per - 1e-9) {
            float in = float(m_s.high / per) * 14000.f, out = in - m_hpIn + 0.995f * m_hpOut;
            m_hpIn = in; m_hpOut = out;
            if (m_audio.size() < 44100) m_audio.push_back(int16_t(out));
            m_s.audioAcc = m_s.high = 0;
        }
    }
}

void AliceCore::frame()
{
    typing();
    if (m_s.running < 1000) m_s.running++;
    if (m_s.writing < 1000) m_s.writing++;
    for (int l = 0; l < LINES; l++) {
        if (l % 10 == 0 && l <= 250) m_vdp.row(l / 10);
        m_s.cycles += CLOCK / 50 / LINES;
        int c = int(m_s.cycles);
        m_s.cycles -= m_cpu.run(c);
        m_vdp.tick(64103);
    }
    audioTo(m_cpu.cycles());
}

void AliceCore::runFrame()
{
    frame();
    if (!m_fast) return;
    // while a tape runs, as many as fit in most of a frame
    auto t0 = std::chrono::steady_clock::now();
    size_t keep = m_audio.size();
    while ((m_s.running < 3 || m_s.writing < 3) && std::chrono::steady_clock::now() - t0 < std::chrono::milliseconds(12)) frame();
    m_audio.resize(std::min(keep, m_audio.size()));
}

size_t AliceCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

// ---- save states (the tapes themselves aren't in them) ----
bool AliceCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'A', 'L', 'I', uint8_t(m_90 ? '9' : '3') });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(m_cpu.state(), sizeof(M6801::State)); put(&m_vdp.s, sizeof(m_vdp.s)); put(&m_s, sizeof(m_s));
    return true;
}
bool AliceCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(M6801::State) + sizeof(m_vdp.s) + sizeof(m_s) || std::memcmp(in.data(), m_90 ? "ALI9" : "ALI3", 4)) return false;
    size_t p = 4;
    auto get = [&](void* q, size_t n) { std::memcpy(q, &in[p], n); p += n; };
    uint8_t keys[8]; std::memcpy(keys, m_s.keys, 8);
    get(m_cpu.state(), sizeof(M6801::State)); get(&m_vdp.s, sizeof(m_vdp.s)); get(&m_s, sizeof(m_s));
    std::memcpy(m_s.keys, keys, 8);
    m_cpu.afterLoad(); m_audio.clear();
    return true;
}
