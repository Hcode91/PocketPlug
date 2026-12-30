// PocketPlug - PLATO terminal (see plato.h)
// SPDX-License-Identifier: GPL-3.0-only

#include "plato.h"
#include "plato_font.h"
#include <algorithm>
#include <cerrno>
#include <cstdlib>
#include <cstring>
#include <fcntl.h>
#include <netdb.h>
#include <netinet/in.h>
#include <netinet/tcp.h>
#include <poll.h>
#include <sys/socket.h>
#include <unistd.h>

namespace {
constexpr uint32_t ORANGE = 0xffff9a1f, BLACK = 0xff000000;
constexpr int BEEP_FRAMES = 12;
}

PlatoCore::PlatoCore() : m_fb(512 * 512, BLACK) { enter(); m_state = TTY; }
PlatoCore::~PlatoCore() { if (m_fd >= 0) close(m_fd); }

bool PlatoCore::load(const std::vector<RomFile>&, std::string&) { reset(); return true; }

void PlatoCore::reset()
{
    enter();
    m_state = TTY;
    clear();
}

// ---- the line ----

bool PlatoCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 1) {
        m_script.clear(); m_line = m_typed = 0; m_wait = 0; m_found = 0;
        for (size_t a = 0; a < path.size();) {
            size_t b = path.find('\n', a);
            if (b == std::string::npos) b = path.size();
            m_script.push_back(path.substr(a, b - a));
            a = b + 1;
        }
        m_loops.assign(m_script.size(), 0);
        return true;
    }
    if (drive == 2) {
        if (m_fd >= 0) return true;
        reset();
        for (char c : path) { if (c == '\n') { m_x = 0; m_y = (m_y - 16) & 511; } else if (c >= 0x20) putChar(uint8_t(c)); }
        return true;
    }
    if (drive != 0) { error = "A PLATO terminal has no drives"; return false; }
    return dial(path, error);
}

bool PlatoCore::dial(const std::string& path, std::string& error)
{
    if (m_fd >= 0) { close(m_fd); m_fd = -1; }
    m_out.clear(); m_rx = 0; m_connecting = false;
    if (path.empty()) { reset(); return true; }
    size_t c = path.rfind(':');
    if (c == std::string::npos) { error = "Needs an address and a port"; return false; }
    addrinfo hint{}, *list = nullptr;
    hint.ai_family = AF_UNSPEC; hint.ai_socktype = SOCK_STREAM;
    if (getaddrinfo(path.substr(0, c).c_str(), path.substr(c + 1).c_str(), &hint, &list) != 0 || !list) { error = "Can't find " + path.substr(0, c); return false; }
    for (addrinfo* a = list; a && m_fd < 0; a = a->ai_next) {
        int fd = socket(a->ai_family, a->ai_socktype, a->ai_protocol);
        if (fd < 0) continue;
        fcntl(fd, F_SETFL, fcntl(fd, F_GETFL, 0) | O_NONBLOCK);
        int one = 1; setsockopt(fd, IPPROTO_TCP, TCP_NODELAY, &one, sizeof one);
        if (connect(fd, a->ai_addr, a->ai_addrlen) == 0) m_fd = fd;
        else if (errno == EINPROGRESS) { m_fd = fd; m_connecting = true; }
        else close(fd);
    }
    freeaddrinfo(list);
    if (m_fd < 0) { error = "Can't reach " + path; return false; }
    reset();
    return true;
}

int PlatoCore::mediaActivity() { return (m_fd >= 0 && !m_connecting ? 1 : 0) | (m_connecting ? 2 : 0) | (m_touch ? 4 : 0) | (m_line < m_script.size() ? 8 : 0); }

void PlatoCore::say(const char* s) { for (; *s; s++) receive(uint8_t(*s)); }

void PlatoCore::hangUp(const char* why)
{
    if (m_fd >= 0) { close(m_fd); m_fd = -1; }
    m_connecting = false; m_touch = false;
    m_state = TTY; m_set = 0; m_mode = REWRITE; m_big = m_vertical = m_reverse = false; m_fg = ORANGE; m_bg = BLACK;
    m_x = 0; m_y = 16;
    say(why);
}

void PlatoCore::send(const uint8_t* p, size_t n) { if (m_fd >= 0) for (size_t i = 0; i < n; i++) m_out.push_back(p[i] & 0x7f); }
void PlatoCore::sendKey(int k) { uint8_t b[3] = { 0x1b, uint8_t(0x40 | (k & 0x3f)), uint8_t(0x60 | ((k >> 6) & 0x0f)) }; send(b, 3); }

void PlatoCore::key(uint8_t b) { send(&b, 1); }
void PlatoCore::keyEvent(int code, bool down) { if (down) { m_script.clear(); m_line = 0; key(uint8_t(code)); } }

void PlatoCore::note(char c)
{
    if (c == ' ' && !m_text.empty() && m_text.back() == ' ') return;
    m_text += c;
    if (m_text.size() > 6000) m_text.erase(0, 2000);
}

// ---- the script ----
//   connect <host:port>    clear (forget the text so far)     say <text>
//   wait <seconds> <text>|<text>...   until one of them is on the way in; which one (1, 2 ...) or 0 is remembered
//   quiet <frames>         until nothing has come for that long
//   if <n> <label>         goes there if that was remembered      goto <label>      :<label>
//   upto <n> <label>       goes there, but only that many times
//   key <hex>              type <text>
void PlatoCore::runScript()
{
    for (int guard = 0; guard < 64 && m_line < m_script.size(); guard++) {
        const std::string& l = m_script[m_line];
        size_t sp = l.find(' ');
        const std::string cmd = l.substr(0, sp), arg = sp == std::string::npos ? "" : l.substr(sp + 1);
        auto go = [&](const std::string& to) { for (size_t i = 0; i < m_script.size(); i++) if (m_script[i] == ":" + to) { m_line = i; return; } m_line = m_script.size(); };
        size_t s2 = arg.find(' ');
        const std::string rest = s2 == std::string::npos ? "" : arg.substr(s2 + 1);
        const int n = atoi(arg.c_str());
        if (cmd == "wait") {
            m_found = 0;
            int k = 1;
            for (size_t a = 0; a <= rest.size() && !m_found; k++) {
                size_t b = rest.find('|', a);
                if (b == std::string::npos) b = rest.size();
                if (b > a && m_text.find(rest.substr(a, b - a)) != std::string::npos) m_found = k;
                a = b + 1;
            }
            if (!m_found && ++m_wait < n * 60) return;
            m_wait = 0; m_line++;
        }
        else if (cmd == "quiet") { if (m_idle < n) return; m_line++; }
        else if (cmd == "type") {
            if (++m_wait < 3) return;
            m_wait = 0;
            if (m_typed < arg.size()) { key(uint8_t(arg[m_typed++])); return; }
            m_typed = 0; m_line++;
        }
        else if (cmd == "key") { key(uint8_t(strtol(arg.c_str(), nullptr, 16))); m_idle = 0; m_line++; return; }
        else if (cmd == "clear") { m_text.clear(); m_line++; }
        else if (cmd == "if") { if (m_found == n) go(rest); else m_line++; }
        else if (cmd == "upto") { if (m_loops[m_line]++ < n) go(rest); else m_line++; }
        else if (cmd == "goto") go(arg);
        else if (cmd == "connect") { std::string e; m_text.clear(); if (dial(arg, e)) m_line++; else { m_line = m_script.size(); say(e.c_str()); } return; }
        else if (cmd == "say") { hangUp(arg.c_str()); m_line++; }
        else m_line++;
    }
}

void PlatoCore::setAnalog(int stick, float x, float y)
{
    if (stick != 0 || !m_touch) return;
    int cx = std::max(0, std::min(15, int(x * 16))), cy = std::max(0, std::min(15, int((1.0f - y) * 16)));
    sendKey(0x100 | (cx << 4) | cy);
}

void PlatoCore::runFrame()
{
    if (m_fd >= 0 && m_connecting) {
        pollfd p{ m_fd, POLLOUT, 0 };
        if (poll(&p, 1, 0) > 0) {
            int e = 0; socklen_t l = sizeof e; getsockopt(m_fd, SOL_SOCKET, SO_ERROR, &e, &l);
            if (e) hangUp("The system doesn't answer.");
            else m_connecting = false;
        }
    }
    if (m_fd >= 0 && !m_connecting) {
        if (!m_out.empty()) {
            ssize_t n = ::send(m_fd, m_out.data(), m_out.size(), MSG_NOSIGNAL);
            if (n > 0) m_out.erase(m_out.begin(), m_out.begin() + n);
        }
        uint8_t buf[4096];
        for (int i = 0; i < 16 && m_fd >= 0; i++) {
            ssize_t n = recv(m_fd, buf, sizeof buf, 0);
            if (n == 0 || (n < 0 && errno != EAGAIN && errno != EWOULDBLOCK && errno != EINTR)) { hangUp("The system hung up."); break; }
            if (n < 0) break;
            m_idle = 0;
            // the line doubles FFh and puts a 0 after each carriage return
            for (ssize_t k = 0; k < n; k++) {
                uint8_t b = buf[k];
                if (m_rx == 1) { m_rx = 0; if (b != 0xff) receive(b & 0x7f); continue; }
                if (m_rx == 2 && b == 0) { m_rx = 0; continue; }
                m_rx = b == 0xff ? 1 : b == 0x0d ? 2 : 0;
                receive(b & 0x7f);
            }
        }
    }
    m_idle++;
    if (m_line < m_script.size()) runScript();
    m_audioAcc += 22050.0 / 60.0;
    int n = int(m_audioAcc); m_audioAcc -= n;
    for (int i = 0; i < n; i++) {
        int16_t s = 0;
        if (m_beep > 0) { m_beepPhase += 880.0 / 22050.0; if (m_beepPhase >= 1) m_beepPhase -= 1; s = m_beepPhase < 0.5 ? 5000 : -5000; }
        m_audio.push_back(s);
    }
    if (m_beep > 0) m_beep--;
    if (m_audio.size() > 8192) m_audio.erase(m_audio.begin(), m_audio.end() - 4096);
}

size_t PlatoCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::memcpy(out, m_audio.data(), n * sizeof(int16_t));
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

// ---- drawing: x to the right, y up from the bottom ----

void PlatoCore::dot(int x, int y, bool on) { m_fb[size_t(511 - (y & 511)) * 512 + size_t(x & 511)] = on ? m_fg : m_bg; }
void PlatoCore::clear() { std::fill(m_fb.begin(), m_fb.end(), m_bg); }

void PlatoCore::step(int n)
{
    if (m_reverse) n = -n;
    if (m_vertical) m_y = (m_y + n) & 511; else m_x = (m_x + n) & 511;
}

void PlatoCore::putChar(uint8_t ch)
{
    int i = ch - 0x20;
    if (i < 0 || i > 95 || m_set > 3) return;
    if (m_set == 0) note(char(ch));
    const int k = m_big ? 2 : 1;
    for (int r = 0; r < 16; r++) for (int c = 0; c < 8; c++) {
        // r counts up from the bottom row
        bool on = m_set < 2 ? (PLATO_FONT[m_set == 1 && i == 0x20 ? 0 : m_set][m_set == 1 && i == 0x20 ? 'c' - 0x20 : i][15 - r] >> (7 - c)) & 1
                            : i < 64 && ((m_chars[i + (m_set == 3 ? 64 : 0)][c] >> r) & 1);
        if (!on && m_mode != REWRITE && m_mode != INVERSE) continue;
        bool ink = m_mode == WRITE || m_mode == REWRITE ? on : m_mode == ERASE ? false : !on;
        for (int a = 0; a < k; a++) for (int b = 0; b < k; b++) {
            int u = c * k + a, v = r * k + b;
            if (m_vertical) dot(m_x - v, m_y + u, ink); else dot(m_x + u, m_y + v, ink);
        }
    }
    step(8 * k);
}

void PlatoCore::line(int x0, int y0, int x1, int y1)
{
    bool ink = m_mode == WRITE || m_mode == REWRITE;
    int dx = std::abs(x1 - x0), dy = std::abs(y1 - y0), sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1, err = dx - dy;
    for (;;) {
        dot(x0, y0, ink);
        if (x0 == x1 && y0 == y1) break;
        int e2 = err * 2;
        if (e2 > -dy) { err -= dy; x0 += sx; }
        if (e2 < dx) { err += dx; y0 += sy; }
    }
}

// fills the area around the current point up to its lit edge, plainly or with a character's pattern
void PlatoCore::paint(int chr)
{
    std::vector<uint8_t> seen(512 * 512, 0);
    std::vector<int> todo{ (511 - m_y) * 512 + m_x };
    const std::vector<uint32_t> was = m_fb;
    const uint32_t from = was[size_t(todo[0])];
    const int set = chr >> 7, i = (chr & 0x7f) - 0x20;
    while (!todo.empty()) {
        int p = todo.back(); todo.pop_back();
        if (seen[size_t(p)] || was[size_t(p)] != from) continue;
        seen[size_t(p)] = 1;
        int x = p & 511, y = p >> 9;
        bool on = true;
        if (chr & 0x7f) {
            int c = x & 7, r = y & 15;
            on = i >= 0 && i < 96 && (set < 2 ? (PLATO_FONT[set][i][r] >> (7 - c)) & 1 : i < 64 && ((m_chars[i + (set == 3 ? 64 : 0)][c] >> (15 - r)) & 1));
        }
        if (on) m_fb[size_t(p)] = m_mode == ERASE || m_mode == INVERSE ? m_bg : m_fg;
        if (x > 0) todo.push_back(p - 1);
        if (x < 511) todo.push_back(p + 1);
        if (y > 0) todo.push_back(p - 512);
        if (y < 511) todo.push_back(p + 512);
    }
}

// ---- the protocol ----

void PlatoCore::enter()
{
    m_fg = ORANGE; m_bg = BLACK;
    m_draw = NONE; m_mode = WRITE; m_set = 0;
    m_big = m_vertical = m_reverse = m_touch = false;
    m_x = 0; m_y = 496; m_marginX = m_marginY = 0; m_cx = m_cy = 0;
    m_haveLast = false; m_n = 0; m_word = 0; m_highX = false;
    std::memset(m_chars, 0, sizeof m_chars);
}

// three characters of six bits, the lowest first
bool PlatoCore::word(uint8_t b)
{
    if (m_n == 0) m_word = 0;
    m_word |= uint32_t(b & 0x3f) << (6 * m_n);
    if (++m_n < 3) return false;
    m_n = 0;
    return true;
}

// high y (20h), low y (60h), high x (20h), low x (40h): any but the last may be left out
bool PlatoCore::coordinate(uint8_t b)
{
    int v = b & 0x1f;
    switch (b & 0x60) {
    case 0x20: if (m_highX) m_cx = (m_cx & 0x1f) | (v << 5); else m_cy = (m_cy & 0x1f) | (v << 5); break;
    case 0x60: m_cy = (m_cy & 0x1e0) | v; m_highX = true; break;
    case 0x40: m_cx = (m_cx & 0x1e0) | v; m_highX = false; return true;
    }
    return false;
}

void PlatoCore::receive(uint8_t b)
{
    switch (m_state) {
    case TTY:
        if (b == 0x08) m_x = (m_x - 8) & 511;
        else if (b == 0x0a) {
            if (m_y >= 16) m_y -= 16;
            else {
                std::memmove(m_fb.data(), m_fb.data() + 16 * 512, 496 * 512 * 4);
                std::fill(m_fb.begin() + 496 * 512, m_fb.end(), m_bg);
            }
        }
        else if (b == 0x0d) m_x = 0;
        else if (b == 0x1b) m_state = TTY_ESC;
        else if (b >= 0x20 && b < 0x7f) putChar(b);
        return;
    case TTY_ESC:
        if (b == 0x02) { enter(); m_state = PLATO; }
        else if (b != 0x1b) m_state = TTY;
        return;
    case ESC: escape(b); return;
    case COORD: if (coordinate(b)) { m_x = m_cx; m_y = m_cy; m_state = PLATO; note(' '); } return;
    case SSF: if (word(b)) { m_word &= 0x7fff; if ((m_word >> 10) == 1) m_touch = m_word & 0x20; m_state = PLATO; } return;
    case EXT: if (word(b)) m_state = PLATO; return;
    case ADDRESS: if (word(b)) { m_addr = m_word & 0xffff; m_state = PLATO; } return;
    case ECHO:
        if (word(b)) {
            m_state = PLATO;
            switch (m_word) {
            case 0x70: sendKey(0x80 | 12); break;          // a terminal of the ASCII kind,
            case 0x71: sendKey(0x80 | 16); break;          // like Pterm,
            case 0x72: sendKey(0x80); break;               // with no program loaded,
            case 0x73: sendKey(0x80 | 0x60); break;        // 32 KB and a touch panel
            case 0x7a: break;
            case 0x7b: m_beep = BEEP_FRAMES; break;
            default: sendKey(0x80 | int(m_word & 0x7f)); break;
            }
        }
        return;
    case FG: case BG:
        if (m_n == 0) m_word = 0;
        m_word |= uint32_t(b & 0x3f) << (6 * m_n);
        if (++m_n == 4) { (m_state == FG ? m_fg : m_bg) = 0xff000000u | (m_word & 0xffffff); m_n = 0; m_state = PLATO; }
        return;
    case GREY: { uint32_t v = uint32_t(b & 0x3f) << 2; m_fg = 0xff000000u | v << 16 | v << 8 | v; m_state = PLATO; return; }
    case PAINT:
        if (m_n == 0) { m_word = b & 0x3f; m_n = 1; }
        else { m_n = 0; m_state = PLATO; paint(int(m_word | uint32_t(b & 7) << 6)); }
        return;
    case PLATO: break;
    }
    if (b >= 0x20) { data(b); return; }
    const int size = m_big ? 32 : 16;
    switch (b) {
    case 0x08: step(-(m_big ? 16 : 8)); break;
    case 0x09: step(m_big ? 16 : 8); break;
    case 0x0a: if (m_vertical) m_x = (m_x + size) & 511; else m_y = (m_y - size) & 511; break;
    case 0x0b: if (m_vertical) m_x = (m_x - size) & 511; else m_y = (m_y + size) & 511; break;
    case 0x0c: m_x = 0; m_y = 496; break;
    case 0x0d:
        note(' ');
        if (m_vertical) { m_x = (m_x + size) & 511; m_y = m_marginY; }
        else { m_x = m_marginX; m_y = (m_y - size) & 511; }
        break;
    case 0x19: m_draw = BLOCK; m_haveLast = false; m_highX = false; break;
    case 0x1b: m_state = ESC; break;
    case 0x1c: m_draw = POINT; m_highX = false; break;
    case 0x1d: m_draw = LINE; m_haveLast = false; m_highX = false; break;
    case 0x1f: m_draw = ALPHA; break;
    }
}

void PlatoCore::escape(uint8_t b)
{
    m_state = PLATO;
    m_n = 0;
    switch (b) {
    case 0x02: enter(); break;
    case 0x01: case 0x03: enter(); m_state = TTY; break;
    case 0x0c: clear(); break;
    case 0x11: m_mode = INVERSE; break;
    case 0x12: m_mode = WRITE; break;
    case 0x13: m_mode = ERASE; break;
    case 0x14: m_mode = REWRITE; break;
    case 0x1b: m_state = ESC; break;
    case '2': m_highX = false; m_state = COORD; break;
    case '@': if (m_vertical) m_x = (m_x - 5) & 511; else m_y = (m_y + 5) & 511; break;
    case 'A': if (m_vertical) m_x = (m_x + 5) & 511; else m_y = (m_y - 5) & 511; break;
    case 'B': case 'C': case 'D': case 'E': case 'F': case 'G': case 'H': case 'I': m_set = b - 'B'; break;
    case 'J': m_vertical = false; break;
    case 'K': m_vertical = true; break;
    case 'L': m_reverse = false; break;
    case 'M': m_reverse = true; break;
    case 'N': m_big = false; break;
    case 'O': m_big = true; break;
    case 'P': m_draw = LOAD_CHARS; break;
    case 'Q': m_state = SSF; break;
    case 'R': m_state = EXT; break;
    case 'S': m_draw = LOAD_MEM; break;
    case 'W': m_state = ADDRESS; break;
    case 'Y': m_state = ECHO; break;
    case 'Z': m_marginX = m_x; m_marginY = m_y; break;
    case 'a': m_state = FG; break;
    case 'b': m_state = BG; break;
    case 'c': m_state = PAINT; break;
    case 'g': m_state = GREY; break;
    }
}

void PlatoCore::data(uint8_t b)
{
    switch (m_draw) {
    case ALPHA: if (b < 0x7f) putChar(b); break;
    case POINT: if (coordinate(b)) { m_x = m_cx; m_y = m_cy; dot(m_x, m_y, m_mode == WRITE || m_mode == REWRITE); } break;
    case LINE:
        if (coordinate(b)) {
            if (m_haveLast) line(m_lastX, m_lastY, m_cx, m_cy);
            m_haveLast = true; m_lastX = m_x = m_cx; m_lastY = m_y = m_cy;
        }
        break;
    case BLOCK:
        if (coordinate(b)) {
            if (!m_haveLast) { m_haveLast = true; m_lastX = m_cx; m_lastY = m_cy; break; }
            m_haveLast = false;
            bool ink = m_mode == WRITE || m_mode == REWRITE;
            for (int y = std::min(m_lastY, m_cy); y <= std::max(m_lastY, m_cy); y++)
                for (int x = std::min(m_lastX, m_cx); x <= std::max(m_lastX, m_cx); x++) dot(x, y, ink);
            m_x = m_lastX; m_y = (m_lastY - 15) & 511;
        }
        break;
    case LOAD_CHARS:
        if (word(b)) {
            if (m_addr >= 0x3800 && m_addr < 0x4000) { int i = (m_addr - 0x3800) >> 1; m_chars[i >> 3][i & 7] = uint16_t(m_word); }
            m_addr = (m_addr + 2) & 0xffff;
        }
        break;
    case LOAD_MEM: if (word(b)) m_addr = (m_addr + 2) & 0xffff; break;
    case NONE: break;
    }
}
