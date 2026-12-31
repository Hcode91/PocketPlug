// PocketPlug - Apple I with its cassette card. See apple1.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "apple1.h"
#include <cctype>
#include <chrono>

namespace {
constexpr double CLOCK = 960000.0;
constexpr double TICKS = double(TapeWave::UNIT) / CLOCK;
constexpr int LINES = 262;
uint8_t busR(void* c, uint16_t a) { return static_cast<Apple1Core*>(c)->read(a); }
void busW(void* c, uint16_t a, uint8_t d) { static_cast<Apple1Core*>(c)->write(a, d); }

// A tape says neither where it goes nor where it starts; these are the known ones by length and first bytes
struct Known { int len; uint32_t head; int at, run; };
const Known kKnown[] = {
    { 0x2e80, 0xa2ff9a20, 0x280, 0x280 },       // Abandoned Farmhouse Adventure
    { 0x1f00, 0x4ca57c4c, 0x6000, 0x6000 },     // Applesoft Lite
    { 0x0d80, 0xa9ff48a9, 0x280, 0x280 },       // Apple 30th
    { 0x0900, 0xa258bd80, 0x300, 0x300 },       // ASMmchess
    { 0x0980, 0xa2ff9a20, 0x280, 0x280 },       // Codebreaker, with something of its own at E000
    { 0x0200, 0xa9138546, 0x800, 0x9f0 },       // Dis-Assembler
    { 0x0800, 0x4a082046, 0x800, 0xf3d },       // Extended Monitor
    { 0x0200, 0xa200a9a0, 0x2000, 0x2000 },     // Life
    { 0x0701, 0x20000420, 0x300, 0x300 },       // Lunar Lander
    { 0x0100, 0xa208bd91, 0x300, 0x300 },       // Mastermind
    { 0x0900, 0x209b1520, 0x1000, 0x1000 },     // Microchess
    { 0x0300, 0x202605a9, 0x300, 0x300 },       // Pasart
    { 0x1380, 0xa2ff9a20, 0x280, 0x280 },       // TypingTutor
    { 0x1000, 0x4cb0e2ad, 0xe000, 0xe000 },     // BASIC
};
std::string hex(int v) { char b[8]; std::snprintf(b, sizeof(b), "%X", unsigned(v)); return b; }
}

Apple1Core::Apple1Core() : m_pia(this), m_frame(W * H, 0xff000000)
{
    m_cpu.setBus(this, busR, busW);
    m_s.running = m_s.writing = 1000; m_s.tapeWritten = -1000000;
}

bool Apple1Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    const std::vector<uint8_t>* f[5] = {};
    static const char* const names[5] = { "apple-a2.a2", "apple-a1.a1", "s2513.d2", "apple-a3.3", "apple-a4.4" };
    for (auto& r : roms) for (int i = 0; i < 5; i++) if (r.name == names[i] && r.data.size() == (i == 2 ? 0x200u : 0x100u)) f[i] = &r.data;
    for (int i = 0; i < 3; i++) if (!f[i]) { error = std::string("Missing ") + names[i] + " (from the apple1 zip)"; return false; }
    auto join = [](const std::vector<uint8_t>& hi, const std::vector<uint8_t>& lo) {
        std::vector<uint8_t> o(256);
        for (int i = 0; i < 256; i++) o[size_t(i)] = uint8_t(hi[size_t(i)] << 4 | (lo[size_t(i)] & 15));
        return o;
    };
    m_rom = join(*f[0], *f[1]);
    m_font = *f[2];
    if (f[3] && f[4]) m_card = join(*f[3], *f[4]);
    std::memset(m_s.ram, 0, sizeof(m_s.ram));
    reset();
    return true;
}

void Apple1Core::reset()
{
    m_pia.reset(); m_cpu.reset();
    std::memset(m_s.vram, 0, sizeof(m_s.vram));
    m_s.cx = m_s.cy = 0; m_s.busy = 0; m_s.readyAt = 0; m_s.ready = 0;
    m_type.clear();
}

void Apple1Core::keyEvent(int code, bool down)
{
    if (code == 201) {
        if (down) { std::memset(m_s.vram, 0, sizeof(m_s.vram)); m_s.cx = m_s.cy = 0; }
        m_s.clearing = down;
    }
    if (!down) return;
    if (code == 200) { m_type.clear(); m_pia.reset(); m_cpu.reset(); m_s.busy = 0; m_s.readyAt = 0; }
    else if (code > 0 && code < 128) m_type += char(code);
}

// ---- memory ----
uint8_t Apple1Core::read(uint16_t a)
{
    if (a < 0xc000) return m_s.ram[a];
    if (a < 0xc100 && !m_card.empty()) {
        // any access turns the output over. The card's program writes with LDY C000,X, which comes past C081 too,
        // and looks at the tape with LDA C081
        uint16_t op = uint16_t(m_cpu.pc - 3);
        bool look = a == 0xc081 && (op < 0xc000 ? m_s.ram[op] : op >= 0xc100 && op < 0xc200 ? m_card[op & 0xff] : 0) != 0xbc;
        if (!look) { tapeOut(); return m_card[a & 0xff]; }
        return m_card[tapeLevel() ? 0x80 : 0x81];
    }
    if (a < 0xc200 && !m_card.empty()) return m_card[a & 0xff];
    if ((a & 0xf010) == 0xd010) return m_pia.read(a & 3);
    if (a >= 0xe000 && a < 0xf000) return m_s.basic[a & 0xfff];
    if (a >= 0xff00) return m_rom[a & 0xff];
    return uint8_t(a >> 8);
}

void Apple1Core::write(uint16_t a, uint8_t d)
{
    if (a < 0xc000) m_s.ram[a] = d;
    else if (a < 0xc100 && !m_card.empty()) tapeOut();
    else if ((a & 0xf010) == 0xd010) m_pia.write(a & 3, d);
    else if (a >= 0xe000 && a < 0xf000) m_s.basic[a & 0xfff] = d;
}

// the tape moves while the card is being looked at
int Apple1Core::tapeLevel()
{
    const TapeWave& t = m_tape[m_s.deck]; TapeHead& h = m_s.head[m_s.deck];
    int64_t d = m_s.now - m_s.tapeRead;
    m_s.tapeRead = m_s.now;
    // before it reads, the card's program spends some seconds writing a tone, which nobody wants on their tape
    if (m_s.writing < 25 && m_mark < m_tape[1].len.size()) { m_tape[1].len.resize(m_mark); m_tape[1].dirty = m_markDirty; m_s.writing = 1000; m_s.tapeWritten = -1000000; }
    if (!t.empty() && d > 0 && d < 4000) { h.move(t, uint32_t(double(d) * TICKS)); m_s.running = 0; }
    return h.level(t);
}
void Apple1Core::tapeOut()
{
    TapeWave& t = m_tape[1];
    double d = double(m_s.now - m_s.tapeWritten) * TICKS;
    m_s.tapeWritten = m_s.now; m_s.writing = 0;
    if (d > TapeWave::UNIT / 5) { m_mark = t.len.size(); m_markDirty = t.dirty; t.silence(TapeWave::UNIT / 2); } else { t.add(uint32_t(d)); t.dirty = true; }
}

// ---- the terminal ----
void Apple1Core::cb2(int state)
{
    if (state) { m_s.busy = 0; return; }
    m_s.busy = 1;
    show(m_s.shown);
    // it's ready again when the beam comes to where the cursor is
    double line = CLOCK / refreshRate() / LINES;
    int64_t at = int64_t(m_s.frames) , now = m_s.now;
    double frame = CLOCK / refreshRate();
    double phase = double(now) - double(at) * frame, want = (m_s.cy * 8) * line + m_s.cx * line * 0.62 / 40;
    if (want <= phase) want += frame;
    m_s.readyAt = m_quick ? now + 40 : int64_t(double(at) * frame + want);
}

void Apple1Core::show(uint8_t c)
{
    if (m_s.clearing || (c < 32 && c != '\r')) return;
    if (c == '\r') { m_s.cx = 0; m_s.cy++; }
    else {
        m_s.vram[m_s.cy * 40 + m_s.cx] = c;
        if (++m_s.cx > 39) { m_s.cx = 0; m_s.cy++; }
    }
    if (m_s.cy > 23) {
        std::memmove(m_s.vram, m_s.vram + 40, 23 * 40);
        std::memset(m_s.vram + 23 * 40, 0, 40);
        m_s.cy = 23;
    }
}

void Apple1Core::draw()
{
    std::fill(m_frame.begin(), m_frame.end(), 0xff000000);
    bool cursor = m_s.frames % 31 < 21;
    for (int r = 0; r < 24; r++) for (int c = 0; c < 40; c++) {
        int v = m_s.vram[r * 40 + c];
        if (cursor && r == m_s.cy && c == m_s.cx) v = 0x40;
        const uint8_t* g = &m_font[size_t(((v & 0x1f) | ((v ^ 0x40) & 0x40) >> 1) * 8)];
        for (int y = 0; y < 8; y++) for (int x = 0; x < 7; x++)
            if (g[y] >> (6 - x) & 1) m_frame[size_t((8 + r * 8 + y) * W + 20 + c * 7 + x)] = 0xffffffff;
    }
}

// ---- programs ----
// what is on a tape: a tone of 800 Hz, one short cycle, then a cycle for each bit, 2000 Hz = 0 and 1000 Hz = 1
std::vector<std::vector<uint8_t>> Apple1Core::decode(const TapeWave& t)
{
    std::vector<std::vector<uint8_t>> out;
    const auto& l = t.len;
    for (size_t i = 0; i + 64 < l.size();) {
        // the tone: 64 halves of much the same length, 400 to 900 us
        double sum = 0; bool tone = true;
        for (size_t k = 0; k < 64 && tone; k++) { sum += l[i + k]; tone = l[i + k] > 4000 && l[i + k] < 9000; }
        if (!tone) { i++; continue; }
        double full = sum / 32;
        while (i + 1 < l.size() && l[i] + l[i + 1] > full * 0.75) { i += 2; }
        if (i + 2 >= l.size()) break;
        // the first short half may be the second of the pair
        if (l[i] > full * 0.36) i++;
        i += 2;
        std::vector<uint8_t> bits;
        size_t tail = 0;
        while (i + 1 < l.size() && l[i] + l[i + 1] < full * 2 && tail < 400) {
            double c = l[i] + l[i + 1];
            bits.push_back(c > full * 0.6);
            tail = c > full * 0.91 ? tail + 1 : 0;
            i += 2;
        }
        if (tail >= 400) bits.resize(bits.size() - tail);
        std::vector<uint8_t> d(bits.size() / 8);
        for (size_t b = 0; b < d.size() * 8; b++) d[b / 8] |= uint8_t(bits[b] << (7 - b % 8));
        if (d.size() >= 8) out.push_back(d);
    }
    return out;
}

bool Apple1Core::place(std::string& error)
{
    m_pieces.clear(); m_run.clear(); m_isBasic = false;
    auto d = decode(m_tape[0]);
    // BASIC: its pointers (4A-FF), then the program. That was saved up to the end of a 4 KB block, which gives its start
    if (d.size() >= 2 && d[0].size() >= 0xb4 && d[0].size() <= 0xb8 && d[1].size() < 0xc000) {
        d[0].resize(0xb6, 0xff);
        int lo = d[0][0] | d[0][1] << 8, hi = d[0][2] | d[0][3] << 8, n = int(d[1].size() + 4) & ~0xff;
        if (lo >= 0x200 && lo < hi && hi <= 0xc000) {
            if (std::abs(n - int(d[1].size())) <= 4 && (n & 0xfff)) { lo = 0x1000 - (n & 0xfff); d[1].resize(size_t(n), 0xff); }
            m_pieces = { { 0x4a, d[0] }, { lo, d[1] } };
            m_isBasic = true; m_run = "E2B3R\rRUN\r";
            return true;
        }
    }
    if (!d.empty()) for (auto& k : kKnown) {
        auto& x = d[0];
        uint32_t head = uint32_t(x[0]) << 24 | uint32_t(x[1] << 16 | x[2] << 8 | x[3]);
        if (head != k.head || int(x.size()) < k.len || int(x.size()) > k.len + 2) continue;
        x.resize(size_t(k.len));
        m_pieces.push_back({ k.at, x });
        if (d.size() > 1 && d[1].size() >= 0x1000) { d[1].resize(0x1000); m_pieces.push_back({ 0xe000, d[1] }); }
        m_run = hex(k.run) + "R\r";
        return true;
    }
    error = d.empty() ? "No Apple I program found in this recording" : "This tape doesn't say where in memory it goes. It's in the recorder: type C100R, then the addresses from its instructions";
    return false;
}

// "0300: A9 00 20 ..." as the monitor prints and takes it, and "300R" to start
bool Apple1Core::fromText(const std::vector<uint8_t>& d)
{
    std::string s(d.begin(), d.end());
    std::vector<Piece> p; std::string run; int at = -1, first = -1;
    for (size_t i = 0; i < s.size();) {
        size_t e = s.find_first_of("\r\n", i); if (e == std::string::npos) e = s.size();
        std::string line = s.substr(i, e - i); i = e + 1;
        size_t c = line.find(':'), q = 0;
        while (q < line.size() && std::isspace(uint8_t(line[q]))) q++;
        auto digits = [&](size_t from) { size_t n = from; while (n < line.size() && std::isxdigit(uint8_t(line[n]))) n++; return n - from; };
        size_t n = digits(q);
        if (n && n <= 4 && q + n < line.size() && (line[q + n] == 'R' || line[q + n] == 'r')) { run = line.substr(q, n); continue; }
        if (c != std::string::npos) {
            if (c != q && n && n <= 8 && q + n == c) at = int(std::strtol(line.substr(q, n).c_str(), nullptr, 16) & 0xffff);
            else if (c != q) continue;
            q = c + 1;
        } else continue;
        if (at < 0) continue;
        while (q < line.size()) {
            if (std::isspace(uint8_t(line[q]))) { q++; continue; }
            n = digits(q);
            if (n != 2 && n != 1) break;
            if (first < 0) first = at;
            if (p.empty() || p.back().at + int(p.back().data.size()) != at) p.push_back({ at, {} });
            p.back().data.push_back(uint8_t(std::strtol(line.substr(q, n).c_str(), nullptr, 16)));
            at++; q += n;
        }
    }
    size_t total = 0; for (auto& x : p) total += x.data.size();
    if (total < 4) return false;
    m_pieces = p; m_isBasic = false;
    m_run = (run.empty() ? hex(first) : run) + "R\r";
    return true;
}

bool Apple1Core::mediaInsert(int drive, const std::string& path, std::string& error)
{
    auto d = TapeWave::file(path);
    if (drive == 1) {
        m_tape[1].clear(); m_s.head[1].rewind();
        return path.empty() || d.empty() || m_tape[1].fromWav(d, error);
    }
    if (d.empty()) { error = "The file couldn't be read"; return false; }
    if (drive == 3) {
        if (d.size() != 0x1000) {
            TapeWave t;
            if (!t.fromWav(d, error)) return false;
            auto r = decode(t);
            if (r.empty() || r[0].size() < 0x1000) { error = "This isn't a readable BASIC tape"; return false; }
            d = r[0]; d.resize(0x1000);
        }
        if (d[0] != 0x4c) { error = "This isn't Apple I BASIC (it has to begin with 4C)"; return false; }
        m_basic = d;
        return true;
    }
    if (drive != 0 && drive != 2) { error = "No such drive"; return false; }
    m_s.head[0].rewind(); m_s.deck = 0; m_tape[0].clear(); m_pieces.clear(); m_run.clear(); m_isBasic = false;
    bool ok = true;
    if (TapeWave::isWav(d)) {
        if (!m_tape[0].fromWav(d, error)) return false;
        if (drive == 2) return true;
        ok = place(error);
    } else if (d.size() > 16 && !std::memcmp(d.data(), "LOAD:", 5) && !std::memcmp(&d[7], "DATA:", 5)) {
        int at = d[5] << 8 | d[6];
        m_pieces.push_back({ at, { d.begin() + 12, d.end() } });
        m_run = hex(at) + "R\r";
    } else if (!fromText(d)) { error = "Not an Apple I program: tapes as .wav, listings as .txt"; return false; }
    if (ok && m_isBasic && m_basic.empty()) { error = "This program needs Apple I BASIC. Import its tape (basic.zip from MAME's apple1 list) as well"; return false; }
    if (!m_quiet) start();
    return ok;
}
bool Apple1Core::mediaSave(int drive, const std::string& path) { return drive == 1 && m_tape[1].dirty && m_s.writing > 100 && m_tape[1].toWav(path); }
void Apple1Core::mediaEject(int drive) { if (drive < 2) { m_tape[drive].clear(); m_s.head[drive].rewind(); } if (drive == 0) { m_pieces.clear(); m_run.clear(); } }
int Apple1Core::mediaActivity()
{
    return (m_s.running < 25 ? 1 : 0) | (m_s.writing < 25 ? 2 : 0) | (m_basic.empty() ? 0 : 16) | m_s.head[m_s.deck].percent(m_tape[m_s.deck]) << 8;
}

void Apple1Core::setOption(int id, int value)
{
    if (id == 1) start();
    else if (id == 2) m_s.deck = uint8_t(value & 1);
    else if (id == 3) m_s.head[m_s.deck].rewind();
    else if (id == 4) m_quick = value != 0;
    else if (id == 5) m_fast = value != 0;
    else if (id == 6) m_quiet = value != 0;
    else if (id == 8 && !m_basic.empty()) {
        m_pieces.clear(); m_run = "E000R\r";
        start();
    }
}

void Apple1Core::start()
{
    std::memset(m_s.ram, 0, sizeof(m_s.ram));
    std::memset(m_s.basic, 0, sizeof(m_s.basic));
    reset();
    if (!m_basic.empty()) std::copy(m_basic.begin(), m_basic.end(), m_s.basic);
    for (auto& p : m_pieces) for (size_t i = 0; i < p.data.size(); i++) {
        size_t a = size_t(p.at) + i;
        if (a < sizeof(m_s.ram)) m_s.ram[a] = p.data[i]; else if (a >= 0xe000 && a < 0xf000) m_s.basic[a & 0xfff] = p.data[i];
    }
    m_type = m_run; m_s.wait = 40;
}

// ---- time ----
void Apple1Core::runFrame()
{
    frame();
    // while a tape runs, as many as fit in most of a frame
    auto t0 = std::chrono::steady_clock::now();
    while (m_fast && (m_s.running < 3 || m_s.writing < 3) && std::chrono::steady_clock::now() - t0 < std::chrono::milliseconds(12)) frame();
    draw();
    m_silence += 44100.0 / refreshRate();
}

void Apple1Core::frame()
{
    m_s.running = std::min(m_s.running + 1, 1000); m_s.writing = std::min(m_s.writing + 1, 1000);
    if (m_s.wait > 0) m_s.wait--;
    // the next key when the last one has been taken, or after a while
    else if (!m_type.empty() && (!m_pia.s.irqA1 || m_s.toneOut > 30)) {
        m_s.key = uint8_t(m_type[0]) & 0x7f; m_type.erase(0, 1);
        m_pia.ca1W(0); m_pia.ca1W(1); m_s.toneOut = 0; m_s.wait = 1;
    } else m_s.toneOut++;
    m_s.cycles += CLOCK / refreshRate();
    while (m_s.cycles > 0) {
        int n = m_cpu.step();
        m_s.now += n; m_s.cycles -= n;
        if (m_s.readyAt && m_s.now >= m_s.readyAt) { m_s.readyAt = 0; m_pia.cb1W(0); m_pia.cb1W(1); }
    }
    m_s.frames++;
}

size_t Apple1Core::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, size_t(std::max(0.0, m_silence)));
    std::fill_n(out, n, int16_t(0));
    m_silence -= double(n);
    return n;
}

// ---- save states ----
bool Apple1Core::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'A', 'P', '1', 'A' });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    uint8_t r[8] = { uint8_t(m_cpu.pc), uint8_t(m_cpu.pc >> 8), m_cpu.a, m_cpu.x, m_cpu.y, m_cpu.s, m_cpu.p, 0 };
    put(r, 8); put(&m_pia.s, sizeof(m_pia.s)); put(&m_s, sizeof(m_s));
    return true;
}
bool Apple1Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 12 + sizeof(m_pia.s) + sizeof(m_s) || std::memcmp(in.data(), "AP1A", 4)) return false;
    m_cpu.pc = uint16_t(in[4] | in[5] << 8); m_cpu.a = in[6]; m_cpu.x = in[7]; m_cpu.y = in[8]; m_cpu.s = in[9]; m_cpu.p = in[10];
    std::memcpy(&m_pia.s, &in[12], sizeof(m_pia.s)); std::memcpy(&m_s, &in[12 + sizeof(m_pia.s)], sizeof(m_s));
    m_type.clear();
    return true;
}
