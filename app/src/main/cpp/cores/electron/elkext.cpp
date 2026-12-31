// PocketPlug - the Acorn Electron's tapes and Plus 3 disc drive (see elkext.h)
// SPDX-License-Identifier: GPL-2.0-or-later

#include "elkext.h"
#include <algorithm>
#include <cstdio>
#include <cstring>
#include <zlib.h>

namespace {
bool readFile(const std::string& path, std::vector<uint8_t>& out)
{
    FILE* f = std::fopen(path.c_str(), "rb");
    if (!f) return false;
    uint8_t buf[65536]; size_t n;
    out.clear();
    while ((n = std::fread(buf, 1, sizeof(buf), f)) > 0) { out.insert(out.end(), buf, buf + n); if (out.size() > (32u << 20)) break; }
    std::fclose(f);
    return true;
}
bool writeFile(const std::string& path, const std::vector<uint8_t>& d)
{
    std::string part = path + ".part";
    FILE* f = std::fopen(part.c_str(), "wb");
    if (!f) return false;
    bool ok = std::fwrite(d.data(), 1, d.size(), f) == d.size();
    ok = std::fclose(f) == 0 && ok;
    if (ok) ok = std::rename(part.c_str(), path.c_str()) == 0;
    if (!ok) std::remove(part.c_str());
    return ok;
}
bool gunzip(const std::vector<uint8_t>& in, std::vector<uint8_t>& out)
{
    z_stream z{};
    if (inflateInit2(&z, 15 + 32) != Z_OK) return false;
    z.next_in = const_cast<Bytef*>(in.data()); z.avail_in = uInt(in.size());
    std::vector<uint8_t> buf(1 << 16);
    int rc;
    out.clear();
    do {
        z.next_out = buf.data(); z.avail_out = uInt(buf.size());
        rc = inflate(&z, Z_NO_FLUSH);
        out.insert(out.end(), buf.data(), buf.data() + (buf.size() - z.avail_out));
    } while (rc == Z_OK && out.size() < (32u << 20) && (z.avail_in || !z.avail_out));
    inflateEnd(&z);
    return !out.empty();
}
constexpr size_t MAX_BITS = 1200u * 60 * 60 * 3;   // three hours
}

// ---- tape ----

bool ElkTape::load(const std::string& path, std::string& error)
{
    std::vector<uint8_t> f, u;
    if (!readFile(path, f)) { error = "Can't read the tape"; return false; }
    if (f.size() > 2 && f[0] == 0x1f && f[1] == 0x8b) { if (!gunzip(f, u)) { error = "The tape file is damaged"; return false; } f.swap(u); }
    if (f.size() < 12 || std::memcmp(f.data(), "UEF File!", 9)) { error = "Not a UEF tape"; return false; }
    std::vector<uint8_t> b;
    auto run = [&](double n, uint8_t v) { if (n > 0) b.insert(b.end(), size_t(std::min(n, 1200.0 * 600)), v); };
    auto byte = [&](int v) { b.push_back(0); for (int i = 0; i < 8; i++) b.push_back(v >> i & 1); b.push_back(1); };
    for (size_t i = 12; i + 6 <= f.size() && b.size() < MAX_BITS;) {
        int id = f[i] | f[i + 1] << 8;
        size_t len = f[i + 2] | f[i + 3] << 8 | f[i + 4] << 16 | size_t(f[i + 5]) << 24;
        const uint8_t* d = f.data() + i + 6;
        size_t left = f.size() - i - 6;
        if (len > left) len = left;               // cut short: play what there is
        i += 6 + len;
        auto w = [&](size_t o) { return o + 1 < len ? d[o] | d[o + 1] << 8 : 0; };
        switch (id) {
        case 0x100: for (size_t k = 0; k < len; k++) byte(d[k]); break;
        case 0x102:                               // bits written out: first byte = how many in the last one don't count
            if (len) for (size_t k = 0; k < (len - 1) * 8 - std::min<size_t>(d[0], (len - 1) * 8); k++) b.push_back(d[1 + k / 8] >> (k & 7) & 1);
            break;
        case 0x104: {                             // data bits, parity, stop bits (negative: one more short wave)
            if (len < 3) break;
            int bits = std::min<int>(d[0], 8), stop = std::abs(int(int8_t(d[2])));
            for (size_t k = 3; k < len; k++) {
                b.push_back(0);
                int ones = 0;
                for (int n = 0; n < bits; n++) { int v = d[k] >> n & 1; ones += v; b.push_back(uint8_t(v)); }
                if (d[1] == 'E') b.push_back(ones & 1); else if (d[1] == 'O') b.push_back(!(ones & 1));
                for (int n = 0; n < stop; n++) b.push_back(1);
            }
            break;
        }
        case 0x110: run(w(0) / 2.0, 1); break;
        case 0x111: run(w(0) / 2.0, 1); byte(0xaa); run(w(2) / 2.0, 1); break;
        case 0x112: run(w(0) / 2.0, 2); break;
        case 0x114: {                             // single waves: a long one is a 0, two short ones a 1
            if (len < 5) break;
            size_t n = d[0] | d[1] << 8 | d[2] << 16;
            bool half = false;
            for (size_t k = 0; k < n && 5 + k / 8 < len; k++) {
                if (d[5 + k / 8] >> (7 - (k & 7)) & 1) { if (half) b.push_back(1); half = !half; }
                else { b.push_back(0); half = false; }
            }
            break;
        }
        case 0x116: { float s = 0; if (len >= 4) std::memcpy(&s, d, 4); if (s > 0 && s < 600) run(s * 1200.0, 2); break; }
        default: break;                           // titles, pictures, other machines' chunks
        }
    }
    if (b.empty()) { error = "There's nothing on this tape"; return false; }
    // the motor needs a moment, and the last block a tone after it
    b.insert(b.begin(), 300, 2);
    b.insert(b.end(), 1200, 1); b.insert(b.end(), 1200, 2);
    m_bits.swap(b); dirty = false;
    findStart();
    return true;
}

// the header of the first block: &2A, name, 0, load address, start address, ...
void ElkTape::findStart()
{
    m_start = 1;
    std::vector<uint8_t> v;
    for (size_t i = 0; i + 10 <= m_bits.size() && v.size() < 4096;) {
        if (m_bits[i] != 0 || m_bits[i + 9] != 1) { i++; continue; }
        int x = 0; for (int k = 0; k < 8; k++) x |= (m_bits[i + 1 + size_t(k)] & 1) << k;
        v.push_back(uint8_t(x)); i += 10;
    }
    for (size_t i = 0; i + 40 < v.size(); i++) {
        if (v[i] != 0x2a) continue;
        size_t e = i + 1;
        while (e < i + 12 && v[e] >= 32 && v[e] < 127) e++;
        if (e == i + 1 || v[e]) continue;
        uint32_t exec = v[e + 5] | v[e + 6] << 8, len = v[e + 11] | v[e + 12] << 8;
        if (len > 256) continue;
        const uint8_t* d = &v[e + 20];
        size_t have = std::min<size_t>(len, v.size() - e - 20);
        // a BASIC program: each line is 13, its number, its length, and the next one follows
        bool basic = have > 5 && d[0] == 13 && d[1] < 128 && d[3] >= 4 && (d[3] >= have || d[d[3]] == 13);
        bool lines = have > 0;
        for (size_t k = 0; k < have; k++) if ((d[k] < 32 && d[k] != 13) || d[k] > 126) lines = false;
        if (v[e + 13] & 1) m_start = 2;                        // a locked file can only be run
        else if (basic || (exec >= 0x8000 && exec < 0x8100)) m_start = 1;
        else if (lines || exec == 0xffff) m_start = 3;
        else m_start = 2;
        return;
    }
}

bool ElkTape::save(const std::string& path)
{
    std::vector<uint8_t> o; const char head[] = "UEF File!";
    o.insert(o.end(), head, head + 10); o.push_back(10); o.push_back(0);
    auto chunk = [&](int id, const std::vector<uint8_t>& d) {
        size_t n = d.size();
        for (int v : { id & 255, id >> 8, int(n & 255), int(n >> 8 & 255), int(n >> 16 & 255), int(n >> 24) }) o.push_back(uint8_t(v));
        o.insert(o.end(), d.begin(), d.end());
    };
    std::vector<uint8_t> data;
    auto flush = [&] { if (!data.empty()) chunk(0x100, data); data.clear(); };
    for (size_t i = 0; i < m_bits.size();) {
        if (m_bits[i] == 0 && i + 10 <= m_bits.size()) {
            int x = 0; for (int k = 0; k < 8; k++) x |= (m_bits[i + 1 + size_t(k)] & 1) << k;
            data.push_back(uint8_t(x)); i += 10; continue;
        }
        size_t n = 1; while (i + n < m_bits.size() && m_bits[i + n] == m_bits[i] && n < 30000) n++;
        if (m_bits[i] != 0) { flush(); size_t k = n * 2; chunk(m_bits[i] == 1 ? 0x110 : 0x112, { uint8_t(k & 255), uint8_t(k >> 8) }); }
        i += n;
    }
    flush();
    if (!writeFile(path, o)) return false;
    dirty = false;
    return true;
}

// ---- disc ----

bool ElkFdc::insert(const std::string& path, std::string& error)
{
    std::vector<uint8_t> d;
    if (!readFile(path, d) || d.size() < 512) { error = "Can't read the disc"; return false; }
    std::string e = path.size() > 4 ? path.substr(path.size() - 4) : path;
    for (auto& ch : e) ch = char(ch >= 'A' && ch <= 'Z' ? ch + 32 : ch);
    m_adfs = e != ".ssd" && e != ".dsd";
    if (d.size() > (m_adfs ? 655360u : 409600u)) { error = "This disc is too big for the Plus 3"; return false; }
    m_seq = false;
    if (!m_adfs) {
        m_spt = 10; m_sides = e == ".dsd" ? 2 : 1;
        size_t full = size_t(m_sides) * 80 * 2560;
        if (d.size() < full) d.resize(full, 0);
        m_tracks = 80;
    } else {
        m_spt = 16;
        size_t full = d.size() <= 163840 ? 163840 : d.size() <= 327680 ? 327680 : 655360;
        m_tracks = full == 163840 ? 40 : 80; m_sides = full == 655360 ? 2 : 1;
        if (d.size() < full) d.resize(full, 0);
    }
    m_img.swap(d); dirty = false;
    return true;
}

bool ElkFdc::save(const std::string& path)
{
    if (!writeFile(path, m_img)) return false;
    dirty = false;
    return true;
}

int ElkFdc::boots() const
{
    if (m_img.empty()) return 0;
    return m_adfs ? m_img[0x1fd] & 3 : m_img[0x106] >> 4 & 3;
}

long ElkFdc::offset(int track, int side, int sector) const
{
    if (m_img.empty() || track >= m_tracks || side >= m_sides || sector >= m_spt) return -1;
    if (!(m_s.ctrl & 3) || (m_s.ctrl & 2)) return -1;           // drive 0 only
    // control bit 3 low = double density
    if (bool(m_s.ctrl & 8) == m_adfs) return -1;
    return long(((track * m_sides + side) * m_spt + sector) * 256);
}

void ElkFdc::reset() { m_s = {}; m_s.ctrl = 0; m_s.status = 0; m_s.typeI = 1; }

void ElkFdc::done(uint8_t status) { m_s.phase = 0; m_s.status = uint8_t(status & ~3); }

void ElkFdc::command(uint8_t c)
{
    m_s.light = 2000000;
    if ((c & 0xf0) == 0xd0) { if (m_s.phase) m_s.status &= uint8_t(~3); else m_s.typeI = 1, m_s.status = 0; m_s.phase = 0; return; }
    if (m_s.phase) return;
    m_s.cmd = c; m_s.status = 1; m_s.side = m_s.ctrl >> 2 & 1;
    if (!(c & 0x80)) {
        m_s.typeI = 1;
        int from = m_s.head;
        switch (c >> 5) {
        case 0: if (c & 0x10) { int d = int(m_s.data) - m_s.track; m_s.head = uint8_t(std::clamp(from + d, 0, 83)); m_s.track = m_s.data; m_s.dirIn = d > 0; } else { m_s.head = 0; m_s.track = 0; } break;
        default: {
            int d = (c >> 5) == 1 ? (m_s.dirIn ? 1 : -1) : (c >> 5) == 2 ? 1 : -1;
            m_s.dirIn = d > 0; m_s.head = uint8_t(std::clamp(from + d, 0, 83)); if (c & 0x10) m_s.track = uint8_t(m_s.track + d);
        } }
        m_s.phase = 1; m_s.wait = 2000 + std::abs(int(m_s.head) - from) * 12000;
        return;
    }
    m_s.typeI = 0; m_s.pos = 0;
    if ((c & 0xc0) == 0x80) {
        m_s.off = m_s.track == m_s.head ? int32_t(offset(m_s.head, m_s.side, m_s.sector)) : -1;
        if (m_s.off < 0) { m_s.phase = 5; m_s.wait = 400000; return; }
        m_s.len = 256;
        if (!(c & 0x20)) std::memcpy(m_s.buf, &m_img[size_t(m_s.off)], 256);
        m_s.phase = 4; m_s.wait = 6000;
    } else if ((c & 0xf0) == 0xc0) {        // read address
        if (offset(m_s.head, m_s.side, 0) < 0) { m_s.phase = 5; m_s.wait = 400000; return; }
        uint8_t id[6] = { m_s.head, m_s.side, 0, 1, 0, 0 };
        std::memcpy(m_s.buf, id, 6); m_s.sector = m_s.head; m_s.len = 6; m_s.off = -1; m_s.phase = 4; m_s.wait = 3000;
    } else if ((c & 0xf0) == 0xf0) {        // format: the track is empty afterwards
        m_s.off = int32_t(offset(m_s.head, m_s.side, 0)); m_s.len = m_adfs ? 6250 : 3125; m_s.phase = 4; m_s.wait = 2000;
        if (m_s.off >= 0) { std::memset(&m_img[size_t(m_s.off)], 0xe5, size_t(m_spt) * 256); dirty = true; }
    } else { m_s.phase = 5; m_s.wait = 1000; }
}

void ElkFdc::tick(int n)
{
    if (m_s.light > 0) m_s.light -= n;
    if (!m_s.phase || (m_s.wait -= n) > 0) return;
    int each = m_adfs ? 64 : 128;           // a byte passes in 32 or 64 us
    bool wr = (m_s.cmd & 0xe0) == 0xa0 || (m_s.cmd & 0xf0) == 0xf0;
    switch (m_s.phase) {
    case 1: done(0); break;
    case 5: done(0x10); break;
    case 4:
        if (wr) { m_s.status |= 2; m_s.phase = 3; m_s.wait += each * 8; }
        else { m_s.data = m_s.buf[0]; m_s.pos = 1; m_s.status |= 2; m_s.phase = 2; m_s.wait += each; }
        break;
    case 2:
        if (m_s.status & 2) m_s.status |= 4;                   // the last byte wasn't fetched in time
        if (m_s.pos < m_s.len) { m_s.data = m_s.buf[m_s.pos++]; m_s.status |= 2; m_s.wait += each; break; }
        if ((m_s.cmd & 0xd0) == 0x90) { m_s.sector++; long o = offset(m_s.head, m_s.side, m_s.sector); if (o >= 0) { m_s.off = int32_t(o); std::memcpy(m_s.buf, &m_img[size_t(o)], 256); m_s.pos = 0; m_s.phase = 4; m_s.wait += 3000; break; } done(uint8_t(m_s.status | 0x10)); break; }
        { uint8_t drq = m_s.status & 2; done(uint8_t(m_s.status & 4)); m_s.status |= drq; }
        break;
    case 3:
        if (m_s.status & 2) { m_s.status |= 4; m_s.data = 0; }
        if ((m_s.cmd & 0xf0) == 0xf0) { if (++m_s.pos >= m_s.len) done(0); else { m_s.status |= 2; m_s.wait += each; } break; }
        m_s.buf[m_s.pos++] = m_s.data;
        if (m_s.pos < m_s.len) { m_s.status |= 2; m_s.wait += each; break; }
        std::memcpy(&m_img[size_t(m_s.off)], m_s.buf, 256); dirty = true;
        if (m_s.cmd & 0x10) { m_s.sector++; long o = offset(m_s.head, m_s.side, m_s.sector); if (o >= 0) { m_s.off = int32_t(o); m_s.pos = 0; m_s.phase = 4; m_s.wait += 3000; break; } done(0x10); break; }
        done(uint8_t(m_s.status & 4));
        break;
    default: break;
    }
}

uint8_t ElkFdc::read(int r)
{
    switch (r) {
    case 0: {
        uint8_t v = m_s.status;
        if (m_s.light > 0) v |= 0x80;
        if (m_s.typeI) {
            v = uint8_t(v & ~0x06);
            if (m_s.head == 0) v |= 4;
            if (m_s.light > 0) v |= 0x20;                       // spun up
            if (!m_img.empty() && (m_s.light % 400000) < 8000 && m_s.light > 0) v |= 2;   // index
        }
        return v;
    }
    case 1: return m_s.track;
    case 2: return m_s.sector;
    default: m_s.status &= uint8_t(~2); return m_s.data;
    }
}

void ElkFdc::write(int r, uint8_t d)
{
    switch (r) {
    case 0: command(d); break;
    case 1: m_s.track = d; break;
    case 2: m_s.sector = d; break;
    default: m_s.data = d; m_s.status &= uint8_t(~2); break;
    }
}

void ElkFdc::save(std::vector<uint8_t>& out) const
{
    static_assert(sizeof(S) <= STATE, "state");
    std::vector<uint8_t> b(STATE, 0); std::memcpy(b.data(), &m_s, sizeof(S)); out.insert(out.end(), b.begin(), b.end());
}
void ElkFdc::load(const uint8_t* p) { std::memcpy(&m_s, p, sizeof(S)); m_s.phase = std::clamp(m_s.phase, 0, 5); m_s.pos = std::clamp(m_s.pos, 0, 255); if (m_s.off < 0 || size_t(m_s.off) + 256 > m_img.size()) { m_s.phase = 0; m_s.off = -1; } }
