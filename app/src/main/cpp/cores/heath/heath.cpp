// PocketPlug - Heathkit H8, H88 and H89. See heath.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "heath.h"

namespace {
#define ME(c) static_cast<HeathCore*>(c)
uint8_t busR(void* c, uint16_t a) { return ME(c)->read(a); }
void busW(void* c, uint16_t a, uint8_t d) { ME(c)->write(a, d); }
uint8_t ioR(z80* z, uint8_t p) { return ME(z->userdata)->in(p); }
void ioW(z80* z, uint8_t p, uint8_t d) { ME(z->userdata)->out(p, d); }
uint8_t tR(void* c, uint16_t a) { return ME(c)->termRead(a); }
void tW(void* c, uint16_t a, uint8_t d) { ME(c)->termWrite(a, d); }
uint8_t tI(z80* z, uint8_t p) { return ME(z->userdata)->termIn(p); }
void tO(z80* z, uint8_t p, uint8_t d) { ME(z->userdata)->termOut(p, d); }
uint8_t iR(void* c, uint16_t a, I8080::Access) { return ME(c)->read(a); }
void iW(void* c, uint16_t a, uint8_t d, I8080::Access) { ME(c)->write(a, d); }
uint8_t iI(void* c, uint8_t p) { return ME(c)->in(p); }
void iO(void* c, uint8_t p, uint8_t d) { ME(c)->out(p, d); }
#undef ME
// the disk's checksum
uint8_t check(uint8_t c, uint8_t d) { c ^= d; return uint8_t(c << 1 | c >> 7); }
constexpr int HEAD = 14, DATA = 33;             // where a sector's two parts begin, in bytes after its hole
constexpr uint64_t CHAR = 2133;                 // a byte on the line between the computer and its terminal
}

HeathCore::HeathCore(Kind k) : HomeCore("HTH1"), m_kind(k), m_frame(W * H, 0xff000000) { m_hold = 4; m_mods[12] = 7; }

void HeathCore::loaded()
{
    m_z.read_byte = busR; m_z.write_byte = busW; m_z.port_in = ioR; m_z.port_out = ioW; m_z.userdata = this;
    m_t.read_byte = tR; m_t.write_byte = tW; m_t.port_in = tI; m_t.port_out = tO; m_t.userdata = this;
    m_i.rd = iR; m_i.wr = iW; m_i.in = iI; m_i.out = iO; m_i.ctx = this;
}

bool HeathCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    struct Want { const char* name; const char* zip; uint8_t* to; size_t size; bool need; };
    const Want want[] = {
        { m_kind == H8 ? "2708_444-13_pam8.rom" : m_kind == H88 ? "2716_444-40_mtr88.u518" : "2732_444-142_mtr90.u518", m_kind == H8 ? "h8_cpu_8080.zip" : m_kind == H88 ? "h88.zip" : "h89.zip",
            m_rom, m_kind == H8 ? 0x400u : m_kind == H88 ? 0x800u : 0x1000u, m_kind != H11 },
        { "2716_444-19_h17.u520", "h89.zip", m_h17, 0x800, m_kind == H89 },
        { "2732_444-46_h19code.u437", "heath_tlb.zip", m_code, 0x1000, true }, { "2716_444-29_h19font.u420", "heath_tlb.zip", m_font, 0x800, true },
        { "2716_444-37_h19keyb.u445", "heath_tlb.zip", m_decode, 0x800, true }, { "mm5740aac.ic1", "mm5740.zip", m_matrix, 450, true },
    };
    for (auto& w : want) {
        bool got = false;
        for (auto& r : roms) if (r.name == w.name && r.data.size() == w.size) { std::copy(r.data.begin(), r.data.end(), w.to); got = true; }
        if (!got && w.need) { error = std::string("Missing ") + w.name + " (from " + w.zip + ")"; return false; }
    }
    // the smaller monitors repeat through their 4 KB
    const size_t n = want[0].size; for (size_t i = n; i < 0x1000; i++) m_rom[i] = m_rom[i % n];
    reset();
    return true;
}

void HeathCore::reset()
{
    const uint8_t caps = m_s.caps, tr0 = m_s.track[0], tr1 = m_s.track[1];
    fresh(); m_s = State(); m_s.caps = caps; m_s.track[0] = tr0; m_s.track[1] = tr1;
    z80_init(&m_z); z80_init(&m_t); m_i.reset(); loaded();
    m_s.lastKey = 255; m_s.tbmt = 1; m_s.ctl = 0xff; m_l.reset();
}

void HeathCore::keyEvent(int code, bool down)
{
    if (code == 120) { if (down) reset(); }
    else if (code == 98) { if (down) m_s.caps ^= 1; }
    else key(code, down);
}

// ---- memory: the monitor and the disk routines over the lowest 8 KB, until a program wants all of it ----
uint8_t HeathCore::read(uint16_t a) const
{
    if (a < 0x2000 && !(m_s.port & 0x20)) {
        if (a < 0x1000) return m_rom[a];
        if (m_kind == H89) { if (a >= 0x1800) return m_h17[a & 0x7ff]; if (a >= 0x1400) return m_s.fdc[a & 0x3ff]; }
        if (m_kind != H8) return 0xff;
    }
    return m_s.ram[a];
}
void HeathCore::write(uint16_t a, uint8_t d)
{
    if (a >= 0x1400 && a < 0x1800 && m_kind == H89 && !(m_s.port & 0x20)) { if (m_s.fmwe) m_s.fdc[a & 0x3ff] = d; return; }
    m_s.ram[a] = d;
}

// ---- serial chips ----
// what was sent arrives a byte's time later
void HeathCore::serial()
{
    for (int i = 0; i < 2; i++) {
        Serial &a = i ? m_s.term : m_s.main, &b = i ? m_s.main : m_s.term;
        if (!a.full || m_s.now < a.txAt) continue;
        if (b.have && m_s.now < a.txAt + CHAR) continue;            // (the other side is a little late: nothing is lost)
        b.rx = a.tx; b.have = 1; a.full = 0; a.got = 1;
    }
}
uint8_t HeathCore::aceIn(Serial& s, int r)
{
    serial();
    if (r < 2 && s.lcr & 0x80) return s.dl[r];
    switch (r) {
    case 0: s.have = 0; return s.rx;
    case 1: return s.ier;
    case 2: if (s.ier & 1 && s.have) return 4; if (s.ier & 2 && !s.full && s.got) { s.got = 0; return 2; } return 1;
    case 3: return s.lcr;
    case 4: return s.mcr;
    case 5: return uint8_t((s.have ? 1 : 0) | (s.full ? 0 : 0x60));
    case 6: return 0xb0;                                            // the other side is there and ready
    default: return s.scratch;
    }
}
void HeathCore::aceOut(Serial& s, int r, uint8_t d)
{
    serial();
    if (r < 2 && s.lcr & 0x80) { s.dl[r] = d; return; }
    switch (r) {
    case 0: s.tx = d; s.full = 1; s.got = 0; s.txAt = m_s.now + CHAR; break;
    case 1: if (d & 2 && !(s.ier & 2)) s.got = 1; s.ier = d & 15; break;
    case 3: s.lcr = d; break;
    case 4: s.mcr = d; break;
    case 7: s.scratch = d; break;
    }
}

// ---- the tape: the computer starts and stops it ----
void HeathCore::tape()
{
    Serial& s = m_s.cass; const auto& t = m_bytes[h.deck];
    if (s.full && m_s.now >= s.txAt) s.full = 0;
    if ((s.cmd & 0x24) != 0x24 || m_s.at >= t.size()) return;
    h.running = 0;
    if (s.have) { m_s.due = m_s.now + (m_fast ? 500 : 68000); return; }
    if (m_s.now < m_s.due) return;
    s.rx = t[m_s.at++]; s.have = 1;
}

// ---- the disk controller: a byte every 62.5 microseconds ----
void HeathCore::disk()
{
    const int d = m_s.ctrl & 2 ? 0 : m_s.ctrl & 4 ? 1 : -1;
    const bool turning = m_s.ctrl & 16 && d >= 0 && !m_disk[d].empty();
    while (m_s.byteAt + BYTE <= m_s.now) {
        m_s.byteAt += BYTE;
        if (!turning) { if (m_s.now - m_s.byteAt > 20000) m_s.byteAt = m_s.now; if (!m_s.tbmt) m_s.tbmt = 1; continue; }
        m_s.quiet = 0;
        uint8_t& b = m_disk[d][(size_t(m_s.track[d]) * TRACK + size_t(m_s.byteAt / BYTE % TRACK)) % m_disk[d].size()];
        if (m_s.ctrl & 1) {
            if (m_s.tbmt) { b = m_s.fill; m_s.fct = 1; } else { b = m_s.hold; m_s.tbmt = 1; m_s.fct = 0; }
            m_dirty[d] = true;
        } else if (!m_s.tbmt) m_s.tbmt = 1;
        if (m_s.inSync) { if (m_s.rda) m_s.ror = 1; m_s.data = b; m_s.rda = 1; }
        else if (m_s.search && b == m_s.sync) { m_s.inSync = 1; m_s.scr = 1; }
    }
}

// ---- the computer's ports ----
uint8_t HeathCore::in(uint8_t p)
{
    if (p >= 0x7c && p < 0x80 && m_kind == H89) {
        disk();
        switch (p & 3) {
        case 0: m_s.rda = 0; return m_s.data;
        case 1: { uint8_t v = uint8_t(m_s.rda | m_s.ror << 1 | m_s.scr << 3 | m_s.fct << 6 | m_s.tbmt << 7); m_s.fct = m_s.ror = m_s.scr = 0; return v; }
        case 2: m_s.scr = 0; m_s.search = 1; m_s.inSync = 0; return m_s.sync;
        default: {
            const int d = m_s.ctrl & 2 ? 0 : m_s.ctrl & 4 ? 1 : -1;
            if (d < 0) return 0;
            uint8_t v = m_s.track[d] ? 0 : 2;
            if (m_disk[d].empty() || !(m_s.ctrl & 16)) return v;
            const uint32_t at = uint32_t(m_s.byteAt / BYTE % TRACK);        // ten holes, and the one that tells where the first is
            if (at % 320 < 48 || (at >= 9 * 320 + 160 && at < 9 * 320 + 208)) v |= 1;
            return uint8_t(v | m_s.scr << 3);
        }
        }
    }
    if (m_kind == H8) switch (p) {
        case 0xf0: {
            uint8_t v = 0xff; const int k = h.keys[13] | h.typed[13], q = h.keys[14] | h.typed[14];
            if (k) { for (int i = 1; i < 8; i++) if (k >> i & 1) v &= uint8_t(~(i << 1)); v &= 0xfe; }
            if (q) { for (int i = 1; i < 8; i++) if (q >> i & 1) v &= uint8_t(~(i << 5)); v &= 0xef; }
            return v;
        }
        case 0xfa: serial(); m_s.main.have = 0; return m_s.main.rx;
        case 0xfb: serial(); return uint8_t((m_s.main.full ? 0 : 5) | (m_s.main.have ? 2 : 0) | 0x80);
        }
    else {
        if (p >= 0xe8 && p < 0xf0) return aceIn(m_s.main, p & 7);
        if (p == 0xf0 || p == 0xf1 || p == 0xfa || p == 0xfb) { z80_gen_nmi(&m_z); return 0; }    // the monitor does what the H8's panel would have
        if (p == 0xf2) return 0x20;                  // the switches: no memory test, 9600 baud, start from the H17
    }
    if (m_kind != H89) {
        if (p == 0xf8) { tape(); m_s.cass.have = 0; return m_s.cass.rx; }
        if (p == 0xf9) { tape(); return uint8_t((m_s.cass.full ? 0 : 5) | (m_s.cass.have ? 2 : 0) | 0x80); }
    }
    return 0xff;
}

void HeathCore::out(uint8_t p, uint8_t d)
{
    // the 8251: a mode, then commands
    auto control = [&](Serial& s) { if (!s.mode) { s.mode = 1; return; } if (d & 0x40) { s.mode = 0; s.cmd = 0; s.have = 0; return; } s.cmd = d; if (!(d & 4)) s.have = 0; };
    if (p >= 0x7c && p < 0x80 && m_kind == H89) {
        disk();
        switch (p & 3) {
        case 0: m_s.hold = d; m_s.tbmt = 0; break;
        case 1: m_s.fill = d; break;
        case 2: m_s.sync = d; break;
        case 3: {
            const int k = d & 2 ? 0 : d & 4 ? 1 : -1;
            if (k >= 0 && d & 0x40 && !(m_s.ctrl & 0x40)) { int t = m_s.track[k] + (d & 0x20 ? 1 : -1); m_s.track[k] = uint8_t(std::clamp(t, 0, int(std::max<size_t>(m_disk[k].size() / TRACK, 40)) - 1)); }
            m_s.ctrl = d; m_s.fmwe = d >> 7;
            break;
        }
        }
        return;
    }
    if (m_kind == H8) switch (p) {
        case 0xf0: m_s.irq &= uint8_t(~2); audioTo(m_s.now); m_s.ctl = d; m_s.digit = d & 15; if (m_s.digit < 10) { m_s.led[m_s.digit] = m_s.seg; m_s.age[m_s.digit] = 0; } return;
        case 0xf1: m_s.seg = uint8_t(~d); if (m_s.digit < 10) { m_s.led[m_s.digit] = m_s.seg; m_s.age[m_s.digit] = 0; } return;
        case 0xf2: m_s.port = d & 0x20; return;
        case 0xfa: serial(); m_s.main.tx = d; m_s.main.full = 1; m_s.main.txAt = m_s.now + CHAR; return;
        case 0xfb: control(m_s.main); return;
        }
    else {
        if (p >= 0xe8 && p < 0xf0) { aceOut(m_s.main, p & 7, d); return; }
        if (p == 0xf0 || p == 0xf1 || p == 0xfa || p == 0xfb) { z80_gen_nmi(&m_z); return; }
        if (p == 0xf2) { m_s.port = d; m_s.irq &= uint8_t(~2); return; }
    }
    if (m_kind != H89 && p == 0xf8) {
        Serial& s = m_s.cass;
        if (!(s.cmd & 1)) return;
        if (h.writing > 25) m_tape[1].silence(TapeWave::UNIT);
        // 1 = eight waves of 2400 Hz, 0 = four of 1200
        auto put = [&](int b) { const int n = b ? 16 : 8; for (int i = 0; i < n; i++) m_tape[1].add(uint32_t(TapeWave::UNIT / 300 / n)); };
        if (h.writing > 25) for (int i = 0; i < 600; i++) put(1);
        put(0); for (int i = 0; i < 8; i++) put(d >> i & 1); put(1); put(1);
        m_tape[1].dirty = true; m_bytes[1].push_back(d); h.writing = 0;
        s.full = 1; s.txAt = m_s.now + (m_fast ? 500 : 68000);
    }
    if (m_kind != H89 && p == 0xf9) { const bool was = m_s.cass.cmd & 0x20; control(m_s.cass); if (!was && m_s.cass.cmd & 0x20) m_s.due = m_s.now + 40000; }
}

// ---- the terminal ----
uint8_t HeathCore::termRead(uint16_t a) const
{
    if (a < 0x4000) return m_code[a & 0xfff];
    if (a < 0x8000) return m_s.scratch[a & 0xff];
    return a >= 0xc000 ? m_s.video[a & 0x7ff] : 0xff;
}
uint8_t HeathCore::termIn(uint8_t p)
{
    switch (p >> 5) {
    case 0: return 0x8c;                                            // 9600 baud, no parity, full duplex
    case 1: return 0x00;                                            // a line for a cursor, key click, Heath's own codes, 60 Hz
    case 2: return aceIn(m_s.term, p & 7);
    case 3: m_s.allowNmi = p >> 2 & 1; return p & 1 && m_s.reg < 18 ? m_s.crtc[m_s.reg] : 0xff;
    case 4: m_s.strobe = 0; return m_s.code;
    case 5: {
        const uint8_t m = row(12);
        return uint8_t((m_s.caps ? 0 : 2) | (m & 8 ? 0 : 4) | 8 | (m & 2 ? 0 : 0x10) | 0x20 | 0x40 | (m & 1) | (m_s.strobe ? 0 : 0x80));
    }
    }
    return 0xff;
}
void HeathCore::termOut(uint8_t p, uint8_t d)
{
    switch (p >> 5) {
    case 2: aceOut(m_s.term, p & 7, d); break;
    case 3: m_s.allowNmi = p >> 2 & 1; if (!(p & 1)) m_s.reg = d & 31; else if (m_s.reg < 18) m_s.crtc[m_s.reg] = d; break;
    case 6: audioTo(m_s.now); m_s.clickTo = m_s.now + uint64_t(CLOCK * 0.006); break;
    case 7: audioTo(m_s.now); m_s.bellTo = m_s.now + uint64_t(CLOCK * 0.2); break;
    }
}

// the keyboard chip's own table, then the ROM behind it
int HeathCore::keyValue(int key, bool shift, bool ctrl) const
{
    const uint8_t common = m_matrix[key], own = m_matrix[key + ((shift ? 1 : 0) + (ctrl ? 2 : 0) + 1) * 90];
    const int b = ((common & 0x10) << 4 | (own & 15) << 4 | (common & 15)) ^ 0x1ff;
    return m_decode[(b >> 7 & 1) << 8 | (b >> 6 & 1) << 7 | (b >> 8 & 1) << 6 | (b & 0x3f)];
}
void HeathCore::keyScan()
{
    int now = 255;
    for (int k = 0; k < 90 && now == 255; k++) if (row(k >> 3) >> (k & 7) & 1) now = k;
    if (now != 255 && now != m_s.lastKey) { m_s.code = uint8_t(keyValue(now, row(12) & 1, row(12) & 2)); m_s.strobe = 1; m_s.repeat = 0; }
    else if (now != 255 && ++m_s.repeat > 30 && m_s.repeat % 4 == 0) m_s.strobe = 1;        // (its REPEAT key, held by itself)
    m_s.lastKey = uint8_t(now);
}
bool HeathCore::press(char c, uint8_t* rows)
{
    if (static_cast<uint8_t>(c) >= 0x80) { rows[13 + ((c & 15) >> 3)] |= uint8_t(1 << (c & 7)); return true; }   // the H8's panel
    // the signs over the numbers and so on are the terminal's own doing
    static const char* const over = ")0!1@2#3$4%5^6&7*8(9:;\"'<,>.?/_-+=~`|\\][}{";
    int s = c >= 'A' && c <= 'Z';
    if (c > 32) if (const char* q = strchr(over, c)) if ((q - over) % 2 == 0) { c = q[1]; s = 1; }
    for (int k = 0; k < 90; k++) {
        if (k < 40 && k % 10 >= 6) continue;                        // not the keypad's
        if (keyValue(k, c >= 'A' && c <= 'Z', false) != c) continue;
        rows[k >> 3] |= uint8_t(1 << (k & 7)); if (s) rows[12] |= 1;
        return true;
    }
    return false;
}

std::string HeathCore::screen() const
{
    std::string s; const int at = (m_s.crtc[12] << 8 | m_s.crtc[13]) & 0x7ff;
    for (int i = 0; i < 2000; i++) { const uint8_t c = m_s.video[(at + i) & 0x7ff] & 0x7f; s += c >= 32 ? char(c) : ' '; }
    return s;
}
bool HeathCore::ready()
{
    if (m_kind == H8) return h.flash > 60;
    const std::string s = screen();
    return s.find(m_kind == H11 ? "@" : "H:") != std::string::npos;
}

// ---- disks ----
// a .h8d holds the 256 bytes of every sector; under the head there are gaps, a mark, where it is, and sums as well
std::vector<uint8_t> HeathCore::raw(const std::vector<uint8_t>& image) const
{
    const size_t tracks = image.size() / 2560;
    std::vector<uint8_t> o(tracks * TRACK, 0);
    const uint8_t volume = image.size() > 0x900 && image[0x900] != 0xe5 ? image[0x900] : 0;     // (in an HDOS disk's label)
    for (size_t t = 0; t < tracks; t++) for (size_t s = 0; s < 10; s++) {
        uint8_t* p = &o[t * TRACK + s * 320 + HEAD]; uint8_t c = 0;
        *p++ = 0xfd; for (uint8_t b : { uint8_t(t ? volume : 0), uint8_t(t), uint8_t(s) }) { *p++ = b; c = check(c, b); } *p = c;
        p = &o[t * TRACK + s * 320 + DATA]; c = 0; *p++ = 0xfd;
        for (size_t i = 0; i < 256; i++) { const uint8_t b = image[t * 2560 + s * 256 + i]; *p++ = b; c = check(c, b); }
        *p = c;
    }
    return o;
}

// ---- media ----
namespace {
// Kansas City: a half wave is short in a one and long in a nought, at 300 baud
std::vector<uint8_t> fromWave(const TapeWave& t)
{
    std::vector<uint8_t> o; const double U = TapeWave::UNIT, bit = U / 300;
    double at = 0, from = -1, next = 0; int line = 1, v = 0, n = 0;
    for (uint32_t l : t.len) {
        const int b = l < U * 312e-6 || l > U * 700e-6; const double end = at + l;
        if (from < 0 && line && !b) { from = at; next = at + bit / 2; n = 0; v = 0; }
        line = b;
        while (from >= 0 && next < end) {
            if (n == 0) { if (b) { from = -1; break; } } else if (n <= 8) v |= b << (n - 1); else { if (b) o.push_back(uint8_t(v)); from = -1; break; }
            n++; next += bit;
        }
        at = end;
    }
    return o;
}
}

bool HeathCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 1) {
        m_tape[1].clear(); m_bytes[1].clear();
        if (path.empty()) return true;
        auto d = TapeWave::file(path);
        if (d.empty()) return true;
        if (!m_tape[1].fromWav(d, error)) return false;
        m_bytes[1] = fromWave(m_tape[1]); return true;
    }
    if (m_kind == H11) {
        if (drive != 4 && drive != 5) { error = "The H11 has disks (.dsk, .img)"; return false; }
        Lsi11::Disk& k = m_l.disk[drive - 4];
        if (path.empty()) { k.data.assign(512512, 0); k.dirty = false; return true; }
        if (!Lsi11::take(TapeWave::file(path), k)) { error = "Not an H11 disk: a .dsk or .img has 256 or 512 KB"; return false; }
        return true;
    }
    if (drive == 4 || drive == 5) {
        const int k = drive - 4; m_dirty[k] = false;
        if (m_kind != H89) { error = "Disks are for the H89"; return false; }
        if (path.empty()) { m_disk[k].assign(40 * TRACK, 0); return true; }       // not formatted: INIT or FORMAT does that
        auto d = TapeWave::file(path);
        if (d.size() != 102400 && d.size() != 204800) { error = "Not an H89 disk: a .h8d has 100 or 200 KB"; return false; }
        m_disk[k] = raw(d); return true;
    }
    if (drive != 0 && drive != 2) { error = "No such drive"; return false; }
    if (m_kind == H89) { error = "The H89 has disks (.h8d): tapes are for the H8 and H88"; return false; }
    auto d = TapeWave::file(path);
    if (d.empty()) { error = "The file couldn't be read"; return false; }
    if (TapeWave::isWav(d)) { TapeWave t; if (!t.fromWav(d, error)) return false; d = fromWave(t); }
    // a tape begins with sync marks
    if (d.size() < 30 || std::count(d.begin(), d.begin() + long(std::min<size_t>(d.size(), 600)), 0x16) < 10) { error = "No H8 or H88 program found on this tape (.h8t, .wav)"; return false; }
    m_bytes[0] = d; h.deck = 0;
    if (drive == 0 && !m_quiet) start(); else m_s.at = 0;
    return true;
}
bool HeathCore::mediaSave(int drive, const std::string& path)
{
    if (drive != 4 && drive != 5) return HomeCore::mediaSave(drive, path);
    if (m_kind == H11) {
        Lsi11::Disk& k = m_l.disk[drive - 4];
        if (!k.dirty || m_l.busy()) return false;
        std::ofstream f(path, std::ios::binary);
        if (!f.write(reinterpret_cast<const char*>(k.data.data()), long(k.data.size()))) return false;
        k.dirty = false; return true;
    }
    const int k = drive - 4; auto& t = m_disk[k];
    if (!m_dirty[k] || t.empty() || m_s.quiet < 30) return false;
    // the sectors found on each track, by what their heads say
    std::vector<uint8_t> o(t.size() / TRACK * 2560, 0);
    for (size_t r = 0; r < t.size() / TRACK; r++) {
        const uint8_t* p = &t[r * TRACK];
        for (int i = 0; i < TRACK; i++) {
            auto at = [&](int q) { return p[(i + q) % TRACK]; };
            if (i % 320 > 60 || at(0) != 0xfd || at(2) != r || at(3) > 9 || check(check(check(0, at(1)), at(2)), at(3)) != at(4)) continue;
            int q = 5; while (q < 60 && at(q) != 0xfd) q++;
            if (q == 60) continue;
            for (int b = 0; b < 256; b++) o[r * 2560 + at(3) * 256u + size_t(b)] = at(q + 1 + b);
            i += q + 257;
        }
    }
    std::ofstream f(path, std::ios::binary);
    if (!f.write(reinterpret_cast<const char*>(o.data()), long(o.size()))) return false;
    m_dirty[k] = false;
    return true;
}
void HeathCore::mediaEject(int drive) { if (drive == 4 || drive == 5) { m_disk[drive - 4].clear(); m_l.disk[drive - 4].data.clear(); } else { HomeCore::mediaEject(drive); if (drive < 2) m_bytes[drive == 1].clear(); } }
int HeathCore::mediaActivity()
{
    if (m_kind == H11) return m_l.busy() ? 4 : 0;
    const auto& t = m_bytes[h.deck];
    return (h.running < 25 ? 1 : 0) | (h.writing < 25 ? 2 : 0) | (m_s.quiet < 6 && m_s.ctrl & 16 ? 4 : 0) | (t.empty() ? 0 : int(m_s.at * 100 / t.size())) << 8;
}

void HeathCore::start()
{
    reset(); m_s.at = 0;
    if (m_kind == H8) { if (!m_bytes[h.deck].empty()) type("\x02\x08\x88\x01\x02\x04\x84", 20); }       // LOAD, then GO
    else if (m_kind == H88) { if (!m_bytes[h.deck].empty()) type("\x03" "L\r\x01\x02\x04G\r", 20); }
    else if (m_kind == H11) { if (!m_l.disk[0].data.empty()) type("\x03" "173000G", 20); }
    else if (!m_disk[0].empty()) type("\x03" "B\r\x02\x3c ", 20);
}

// ---- time ----
void HeathCore::interrupts()
{
    serial();
    // the 2 ms clock, the panel's or the processor board's
    if (m_s.now >= m_s.tick) { m_s.tick += 4096; if (m_kind == H8 ? m_s.ctl & 0x40 : m_s.port & 2) m_s.irq |= 2; }
    if (m_kind == H8 ? m_s.main.have && m_s.main.cmd & 4 : aceIrq(m_s.main)) m_s.irq |= 8; else m_s.irq &= uint8_t(~8);
    const int level = m_s.irq & 8 ? 3 : m_s.irq & 2 ? 1 : 0; const uint8_t op = uint8_t(0xc7 | level << 3);
    if (m_kind == H8) { if (level) m_i.interrupt(op); else m_i.r.irq = 0; }
    else { if (level) z80_gen_int(&m_z, op); else m_z.int_pending = 0; }
}
void HeathCore::termLines() { if (m_s.strobe || aceIrq(m_s.term) || row(12) & 8) z80_gen_int(&m_t, 0xff); else m_t.int_pending = 0; }

void HeathCore::audioTo(uint64_t t)
{
    for (; h.audioAt < t; h.audioAt++) {
        const bool on = h.audioAt < m_s.clickTo || h.audioAt < m_s.bellTo || (m_kind == H8 && !(m_s.ctl & 0x80));
        mix(on ? (h.audioAt >> 10 & 1 ? 2600.f : -2600.f) : 0, CLOCK / 44100);
    }
}

void HeathCore::frame()
{
    keyScan();
    m_s.quiet = std::min(m_s.quiet + 1, 1000);
    if (m_s.allowNmi) z80_gen_nmi(&m_t);
    const uint64_t end = uint64_t((h.cycles += CLOCK / 60));
    while (m_s.now < end) {
        if (m_kind == H11) {
            serial();
            if (m_s.now >= m_s.tick) { m_s.tick += uint64_t(CLOCK / 60); m_l.tick(); m_l.quiet(); }
            m_s.now += uint64_t(m_l.step());
            if (m_l.sendReady() && !m_s.main.full) { m_s.main.tx = m_l.send(); m_s.main.full = 1; m_s.main.got = 0; m_s.main.txAt = m_s.now + CHAR; }
            if (m_s.main.got) { m_s.main.got = 0; m_l.sendDone(); }
            if (m_s.main.have && !m_l.full()) { m_l.receive(m_s.main.rx); m_s.main.have = 0; }
        } else {
            interrupts();
            if (m_kind == H8) m_s.now += uint64_t(m_i.step());
            else { const uint64_t c = m_z.cyc; z80_step(&m_z); m_s.now += m_z.cyc - c; }
            if (m_kind == H89) disk(); else tape();
        }
        while (m_s.late < m_s.now) { const uint64_t c = m_t.cyc; termLines(); z80_step(&m_t); m_s.late += m_t.cyc - c; }
    }
    audioTo(m_s.now);
    draw();
}

// ---- the picture ----
void HeathCore::draw()
{
    static const uint32_t inks[3] = { 0xff4dff88, 0xffffb640, 0xfff0f4ff };
    const uint32_t ink = inks[m_ink], dark = 0xff050806;
    std::fill(m_frame.begin(), m_frame.end(), dark);
    const int cols = std::min<int>(m_s.crtc[1], 80), rows = std::min<int>(m_s.crtc[6] & 0x7f, 25), high = std::min((m_s.crtc[9] & 31) + 1, 10);
    const int at = m_s.crtc[12] << 8 | m_s.crtc[13], cursor = m_s.crtc[14] << 8 | m_s.crtc[15], shape = m_s.crtc[10] >> 5 & 3;
    const bool shown = shape == 0 || (shape != 1 && h.flash >> (shape == 2 ? 3 : 4) & 1);
    const int y0 = m_kind == H8 ? 50 : TOP;
    for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
        const int a = at + r * cols + c; const uint8_t v = m_s.video[a & 0x7ff];
        for (int l = 0; l < high; l++) {
            uint8_t g = m_font[(v & 0x7f) << 4 | l]; if (v & 0x80) g ^= 0xff;
            if (shown && a == cursor && l >= (m_s.crtc[10] & 31) && l <= (m_s.crtc[11] & 31)) g ^= 0xff;
            uint32_t* p = &m_frame[size_t(y0 + r * 10 + l) * W + size_t(c) * 8];
            for (int i = 0; i < 8; i++) if (g & 0x80 >> i) p[i] = ink;
        }
    }
    if (m_kind == H8) panel();
}

// the H8's own display over the terminal's: nine digits in three groups and four lamps
void HeathCore::panel()
{
    for (int y = 0; y < 44; y++) std::fill_n(&m_frame[size_t(y) * W], W, y < 42 ? 0xff1c1416u : 0xff000000u);
    auto box = [&](int x, int y, int w, int hh, uint32_t c) { for (int j = 0; j < hh; j++) std::fill_n(&m_frame[size_t(y + j) * W + size_t(x)], w, c); };
    for (int d = 1; d < 10; d++) {
        const int x = 60 + (d - 1) * 34 + (d - 1) / 3 * 26, y = 7; const uint8_t s = m_s.age[d] < 12 ? m_s.led[d] : 0; m_s.age[d] = std::min(m_s.age[d] + 1, 100);
        const uint32_t on = 0xffff3a24, off = 0xff3a1a18;
        auto seg = [&](int b) { return s >> b & 1 ? on : off; };   // g a b c d e f, point
        box(x + 3, y, 14, 3, seg(1)); box(x + 17, y + 2, 3, 11, seg(2)); box(x + 17, y + 15, 3, 11, seg(3)); box(x + 3, y + 25, 14, 3, seg(4));
        box(x, y + 15, 3, 11, seg(5)); box(x, y + 2, 3, 11, seg(6)); box(x + 3, y + 13, 14, 2, seg(0)); box(x + 23, y + 25, 3, 3, seg(7));
    }
    const bool lamps[4] = { true, !(m_s.ctl & 0x20), m_i.r.inte != 0, !m_i.r.halted };     // POWER, MONITOR, INTERRUPTS ON, RUNNING
    for (int i = 0; i < 4; i++) box(500 + i * 26, 16, 10, 10, lamps[i] ? 0xffff3a24u : 0xff3a1a18u);
}
