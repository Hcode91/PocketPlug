// PocketPlug - IBM 5100 and IBM 5110: see ibm5100.h
// SPDX-License-Identifier: BSD-3-Clause
#include "ibm5100.h"
#include <fstream>

namespace {
enum { NXR_APL = 2, NXR_PS = 4, NXR_B0 = 8, KIE = 1, KI = 8, OFF = 0x10 };
// the letter each key gives, without and with SHIFT (columns 0 - 17, four rows each)
const char PLAIN[] = "9IK," "8UJM" "\1\1]/" "+P[ " "\0""852" "7410" "/*-+" "963." "6TGB" "7YHN" "4EDC" "5RFV" "3WSX" "\0""1&\0" "0OL." "2QAZ" "\0\0\r\0" "\0\0=#";
const char SHIFTED[] = "\0\0';" "\0\0\0|" "\0\0)\\" "-*(\0" "\0\0\0\0" "\0\0\0\0" "\0\0\0\0" "\0\0\0\0" "\0\0\0\0" ">^\0\0" "\0\0\0\0" "\0\0_\0" "<\0\0\0" "\0\0$\0" "\0\0\0:" "\0?\0\0" "\0\0\0\0" "\0\0\0@";
static_assert(sizeof(PLAIN) == 73 && sizeof(SHIFTED) == 73, "18 columns of 4");
std::vector<uint16_t> words(const std::vector<uint8_t>& d) { std::vector<uint16_t> v(d.size() / 2); for (size_t i = 0; i < v.size(); i++) v[i] = uint16_t(d[i * 2] << 8 | d[i * 2 + 1]); return v; }
uint16_t at(const std::vector<uint16_t>& v, size_t i) { return i < v.size() ? v[i] : 0xffff; }
}

Ibm5100Core::Ibm5100Core(bool newer) : HomeCore("5100"), m_new(newer), m_frame(W * H, 0xff000000) {}

bool Ibm5100Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    auto get = [&](const char* n, size_t size) { for (auto& r : roms) if (r.name == n && r.data.size() == size) return r.data; if (error.empty()) error = std::string("Missing ") + n + (m_new ? " (from ibm5110.zip)" : " (from ibm5100.zip)"); return std::vector<uint8_t>(size, 0xff); };
    auto join = [](std::vector<uint8_t> a, const std::vector<uint8_t>& b) { a.insert(a.end(), b.begin(), b.end()); return a; };
    if (m_new) {
        m_ros = words(get("l2_1.ros", 0x8000)); m_ros2[0] = words(get("l2_2a.ros", 0x5000)); m_ros2[1] = words(get("l2_2b.ros", 0x4000));
        m_lang[0] = words(get("f2_c.ros", 0x4000)); m_lang[1] = words(get("f2_b.ros", 0x12000)); m_lang[2] = words(get("e4.ros", 0x20000)); m_font = get("g2.ros", 0x1000);
    } else {
        m_ros = words(join(get("h2.ros", 0x8000), get("h4.ros", 0x8000)));
        m_lang[0] = m_lang[1] = words(join(get("c4.ros", 0x9000), get("e2.ros", 0x4800)));
        m_lang[2] = words(join(join(get("c2.ros", 0x8000), get("d2.ros", 0x8000)), get("d4.ros", 0x8000))); m_font = get("j2.ros", 0x800);
    }
    if (!error.empty()) return false;
    reset();
    return true;
}

void Ibm5100Core::reset() { fresh(); m_s = State(); m_s.ff = IPL | MSS; m_s.key = -1; m_s.rws[0] = at(m_ros, 0); m_text.clear(); m_at = 0; m_pause = 0; }

void Ibm5100Core::setOption(int id, int value)
{
    if (id == 9) { if (m_apl != (value != 0)) { m_apl = value != 0; start(); } } else if (id == 10) m_light = value; else HomeCore::setOption(id, value);
}

// ---- the processor ----
uint16_t Ibm5100Core::program(uint16_t a) const
{
    const size_t i = a >> 1;
    if (!m_s.il) {
        if (m_s.ff & MSS && !(m_s.ff & IPL)) return m_s.rws[i];
        if (m_new && m_s.exr) return at(m_ros2[!m_apl], i);
    }
    return at(m_ros, i);
}

void Ibm5100Core::control(uint8_t d)
{
    if (!(d & 0x40)) m_s.ff &= uint8_t(~IE); else if (!(d & 0x20)) m_s.ff |= IE;
    if (!(d & 4)) { m_s.ff &= uint8_t(~IPL); m_s.ff ^= MSS; }
}

void Ibm5100Core::step()
{
    static const uint8_t LEVEL[8] = { 0, 1, 2, 2, 3, 3, 3, 3 };
    if (m_s.ff & IE) m_s.il = LEVEL[m_s.ff & 7];
    uint16_t* r = &m_s.rws[m_s.il * 16];
    const uint16_t op = program(r[0]); r[0] = uint16_t(r[0] + 2);
    uint16_t& x = r[op >> 8 & 15]; uint16_t& y = r[op >> 4 & 15];
    const int da = op >> 8 & 15, mod = op & 15; const uint8_t imm = uint8_t(op);
    auto step2 = [&] { y = uint16_t(y + (mod < 4 ? mod + 1 : mod < 8 ? -((mod & 3) + 1) : 0)); };
    switch (op >> 12) {
    case 0x0:
        switch (mod) {
        case 0x0: x = uint16_t(y - 2); break;
        case 0x1: x = uint16_t(y - 1); break;
        case 0x2: x = uint16_t(y + 1); break;
        case 0x3: x = uint16_t(y + 2); break;
        case 0x4: x = y; break;
        case 0x5: x &= uint16_t(0xff00 | (y & 0xff)); break;
        case 0x6: x |= y & 0xff; break;
        case 0x7: x ^= y & 0xff; break;
        case 0x8: x = uint16_t(x + (y & 0xff)); break;
        case 0x9: x = uint16_t(x - (y & 0xff)); break;
        case 0xa: x = uint16_t((y & 0xff) + (x >> 8)); break;
        case 0xb: x = uint16_t((y & 0xff) + (x >> 8) - 0x100); break;
        case 0xc: x = uint16_t((x & 0xff00) | y >> 8); break;
        case 0xd: x = uint16_t((x & 0xff) | y << 8); break;
        case 0xe: y = uint16_t((y & 0xff00) | iod(da)); break;
        case 0xf: { int n = 0; const uint8_t v = iod(da); while (n < 8 && v << n & 0x80) n++; y = uint16_t(y + (7 - n) * 2); break; }
        }
        break;
    case 0x1: if (!da) control(imm); put(da, imm); break;
    case 0x2: x = m_s.rws[imm]; break;
    case 0x3: m_s.rws[imm] = x; break;
    case 0x4: iod(da, rb(y)); step2(); break;
    case 0x5: m_s.rws[y >> 1] = x; step2(); break;
    case 0x6: x = rb(y); step2(); break;
    case 0x7: wb(y, uint8_t(x)); step2(); break;
    case 0x8: x = uint16_t((x & 0xff00) | imm); break;
    case 0x9: x &= uint16_t(~imm); break;
    case 0xa: x = uint16_t(x + imm + 1); break;
    case 0xb: x |= imm; break;
    case 0xc: {
        const uint8_t a = uint8_t(x), h8 = uint8_t(x >> 8), m = uint8_t(y); bool c = false;
        switch (mod & 7) { case 0: c = a <= m; break; case 1: c = a < m; break; case 2: c = a == m; break; case 3: c = !a; break; case 4: c = a == 0xff; break; case 5: c = (a & m) == m; break; case 6: c = !(a & m); break; case 7: c = (h8 & m) == m; break; }
        if (c != bool(mod & 8)) r[0] = uint16_t(r[0] + 2); else r[1] = uint16_t(r[0] + 2);
        break; }
    case 0xd: x = m_s.rws[y >> 1]; step2(); break;
    case 0xe:
        if (mod < 0xc) { wb(y, iod(da)); step2(); }
        else if (da) y = uint16_t((y & 0xff00) | ioc(da, uint8_t(y)));
        else { const uint8_t v = uint8_t(y); const int n = mod == 0xd ? 1 : mod == 0xe ? 3 : 4; y = uint16_t((y & 0xff00) | (mod == 0xc ? uint8_t(y >> 1) : uint8_t(v >> n | v << (8 - n)))); }
        break;
    case 0xf: x = uint16_t(x - imm - 1); break;
    }
}

// ---- devices: 0 screen, 1 the languages' ROS, 2 (5110) the second half of its own, 4 keyboard, 15 all of them ----
uint8_t Ibm5100Core::ioc(int da, uint8_t gate)
{
    if (da == 1) { const uint8_t v = uint8_t(m_s.nxr & NXR_PS ? m_s.nxrAt : m_s.nxrAt >> 8); m_s.nxr ^= NXR_PS; return v; }
    if (da == 2 && m_new) return gate == 0x80 ? 0xf0 : gate == 0x40 ? 0xc0 : gate == 0x20 ? 0x80 : 0;
    if (da == 4) { if (gate == 0x40) { m_s.bio &= uint8_t(~KI); return m_s.scan; } if (gate == 0x80) return uint8_t((m_apl ? 0 : 0x40) | (m_s.bio & KI)); return 0xff; }
    return 0;                                                       // nothing else is fitted
}
void Ibm5100Core::put(int da, uint8_t d)
{
    switch (da) {
    case 0:
        if (!(d & 0x10)) m_s.bio |= OFF; else if (!(d & 8)) m_s.bio &= uint8_t(~OFF);
        if (m_new) { if (!(d & 1)) m_s.alarm = 1; else if (!(d & 2)) m_s.alarm = 0; }
        break;
    case 1: m_s.nxr = d & 8 ? 1 : d & 4 ? NXR_APL : 0; m_s.nxrAt = 0; break;
    case 2: if (m_new) { if (d & 0x80) m_s.exr = 1; else if (d & 0x40) m_s.exr = 0; } break;
    case 4:
        if (!(d & 0x40)) { m_s.bio &= uint8_t(~KIE); m_s.ff &= uint8_t(~4); }
        m_s.typamatic = d >> 1 & 1;
        if (!(d & 1)) m_s.bio |= KIE; else m_s.bio &= uint8_t(~KIE);
        break;
    case 15: if (d & 0x20) { m_s.bio &= uint8_t(~(KI | KIE)); m_s.ff &= uint8_t(~4); } if (d & 8) m_s.bio &= uint8_t(~OFF); break;
    }
}
uint8_t Ibm5100Core::iod(int da)
{
    if (da == 4) return m_s.scan;
    if (da != 1) return 0xff;
    const int which = m_s.nxr & 3; const bool half = !m_new && which != NXR_APL;       // (the 5100's BASIC is addressed by bytes)
    const uint16_t w = at(m_lang[which], half ? m_s.nxrAt >> 1 : m_s.nxrAt); const uint8_t v = uint8_t(m_s.nxr & NXR_B0 ? w : w >> 8);
    if (half || m_s.nxr & NXR_B0) m_s.nxrAt++;
    m_s.nxr ^= NXR_B0;
    return v;
}
void Ibm5100Core::iod(int da, uint8_t d)
{
    if (da != 1) return;
    m_s.nxrAt = uint16_t(m_s.nxrAt << 8 | d);
    if (m_s.nxr & NXR_PS) { if (!m_new && !(m_s.nxr & NXR_APL) && m_s.nxrAt & 1) m_s.nxr |= NXR_B0; else m_s.nxr &= uint8_t(~NXR_B0); }
    m_s.nxr ^= NXR_PS;
}

// ---- keyboard ----
void Ibm5100Core::strike(int key, bool shift, bool cmd)
{
    const int col = key >> 2, row = key & 3, v = row << 5 | col;
    uint8_t d = uint8_t((v >> 4 & 1) << 7 | (v >> 5 & 1) << 6 | (v >> 6 & 1) << 5 | (v & 0x1f));
    if (col < 16) { if (shift) d |= 0x80; else if (cmd) d |= 0x10; } else { d |= 2; if (shift) d &= uint8_t(~2); else if (cmd) d |= 4; }
    if (m_new) { uint8_t o = 0; for (int i = 0; i < 8; i++) if (!(d >> i & 1)) o |= uint8_t(0x80 >> i); d = o; m_s.bio |= KI; }
    m_s.scan = d; if (m_s.bio & KIE) m_s.ff |= 4;
}
void Ibm5100Core::keyEvent(int code, bool down)
{
    if (code < 0 || code > 73) return;
    const uint8_t bit = uint8_t(1 << (code & 7)); uint8_t& b = m_s.held[code >> 3];
    if (!down) { b &= uint8_t(~bit); if (m_s.key == code) m_s.key = -1; return; }
    if (b & bit) return;
    b |= bit;
    if (code >= 72) return;
    m_text.clear(); m_s.key = code; m_s.repeat = 42; strike(code, m_s.held[9] & 1, m_s.held[9] & 2);
}

std::string Ibm5100Core::line(int row) const
{
    std::string t; for (int i = 0; i < 64; i++) { const uint8_t c = rb(uint16_t(0x200 + row * 64 + i)); t += char(c ? c : ' '); }
    while (!t.empty() && t.back() == ' ') t.pop_back();
    return t;
}

void Ibm5100Core::typeNext()
{
    if (m_at >= m_text.size()) return;
    h.running = 0;                                                  // as fast as the phone goes
    if (m_pause > 0) { m_pause--; return; }
    // the last line of the screen shows when it is busy: nothing is typed while it is switched off
    if (m_s.bio & OFF || !(m_s.bio & KIE) || m_s.ff & 4) { m_pause = 2; return; }
    const char c = m_text[m_at++];
    if (c == '\r') { strike(66, false, false); m_pause = 45; return; }
    // (& and $ share a key, the other way round on the 5110)
    for (int s = 0; s < 2; s++) for (int k = 0; k < 72; k++) if ((s ? SHIFTED : PLAIN)[k] == c && !(k >= 16 && k < 32)) { strike(k, (k == 54 && m_new) != bool(s), false); m_pause = 3; return; }
    if (c == '*') { strike(25, false, false); m_pause = 3; }
}

void Ibm5100Core::frame()
{
    typeNext();
    if (m_s.key >= 0 && m_s.typamatic && !--m_s.repeat) { m_s.repeat = 6; const int k = m_s.key; if (k == 15 || k == 16 || k == 52 || k == 65 || k == 69) strike(k, m_s.held[9] & 1, m_s.held[9] & 2); }
    for (int i = 0; i < PER_FRAME; i++) step();
    for (m_s.soundAt += 44100.0 / 60; m_s.soundAt >= 1; m_s.soundAt -= 1) { m_s.tone += 3885.f / 44100; if (m_s.tone >= 1) m_s.tone -= 1; mix(m_s.alarm && m_s.tone < 0.5f ? 6000.f : 0.f, 1); }
    draw();
}

void Ibm5100Core::draw()
{
    const uint32_t lit = m_light ? 0xff101214 : 0xfff0f4f6, dark = m_light ? 0xfff0f4f6 : 0xff0b0d0f;
    if (m_s.bio & OFF) { std::fill(m_frame.begin(), m_frame.end(), dark); return; }
    for (int cy = 0; cy < 16; cy++) for (int cx = 0; cx < 64; cx++) {
        const uint8_t c = rb(uint16_t(0x200 + cy * 64 + cx));
        for (int y = 0; y < 12; y++) {
            const uint8_t p = m_new ? m_font[size_t(c * 16 + y)] : m_font[size_t((c & 0x7f) * 16 + y + (y > 7 && c & 0x80 ? 4 : 0))];
            uint32_t* o = &m_frame[size_t((cy * 12 + y) * 2 * W + cx * 10)];
            for (int x = 0; x < 10; x++) o[x] = o[W + x] = x < 8 && p << x & 0x80 ? lit : dark;
        }
    }
}

bool Ibm5100Core::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive != 0 && drive != 2) return false;
    std::ifstream f(path, std::ios::binary); if (!f) { error = "Can't read the file"; return false; }
    std::vector<uint8_t> d((std::istreambuf_iterator<char>(f)), {});
    size_t odd = 0; for (uint8_t c : d) if ((c < 32 && c != 9 && c != 10 && c != 13) || c > 126) odd++;
    if (d.empty() || d.size() > 200000 || odd * 20 > d.size()) { error = "This machine takes BASIC programs as text."; return false; }
    std::string t;
    for (uint8_t c : d) { if (c == 10) { if (!t.empty() && t.back() != '\r') t += '\r'; } else if (c == 9) t += ' '; else if (c == '"') t += '\''; else if (c >= 'a' && c <= 'z') t += char(c - 32); else if (c >= 32 && c < 127) t += char(c); }
    if (!t.empty() && t.back() != '\r') t += '\r';
    m_first = "LOAD0\r" + t + (drive ? "" : "RUN\r");
    start();
    return true;
}
