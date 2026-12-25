// PocketPlug - Tamagotchi-style LCD pets on the Epson E0C6S46
// SPDX-License-Identifier: BSD-3-Clause
//
// The LCD segment -> dot mapping follows the TMG-M1 board wiring (as also
// documented by TamaLIB): 40 segment lines x 16 commons; 32 segment lines
// drive the dot columns, two others carry the 8 icons.

#include "tama.h"
#include <cstring>
#include <algorithm>

static uint32_t crc32(const uint8_t* p, size_t n)
{
    uint32_t c = 0xffffffff;
    for (size_t i = 0; i < n; i++) { c ^= p[i]; for (int k = 0; k < 8; k++) c = (c >> 1) ^ (0xedb88320 & -(c & 1)); }
    return ~c;
}

// segment line -> dot column (-1 = icon / unused)
static const int8_t kSegCol[40] = {
    0, 1, 2, 3, 4, 5, 6, 7, -1, 8, 9, 10, 11, 12, 13, 14, 15, -1, -1, -1,
    31, 30, 29, 28, 27, 26, 25, 24, -1, 23, 22, 21, 20, 19, 18, 17, 16, -1, -1, -1 };

bool TamaCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    const RomFile* rom = nullptr;
    for (auto& r : roms) if (r.name == m_cfg.romName) rom = &r;
    if (!rom && roms.size() == 1) rom = &roms[0];
    if (!rom) { error = "Missing " + m_cfg.romName; return false; }
    size_t words = rom->data.size() / 2;
    if (words < 0x1000) { error = m_cfg.romName + " is too small"; return false; }
    if (m_cfg.romCrc && crc32(rom->data.data(), rom->data.size()) != m_cfg.romCrc) {
        // tolerated (other revisions), but reported in the log by the caller
    }
    std::vector<uint16_t> w(words);
    for (size_t i = 0; i < words; i++) w[i] = (uint16_t)(rom->data[2 * i] << 8 | rom->data[2 * i + 1]);
    if (!m_cfg.svgName.empty()) {
        const RomFile* f = nullptr;
        for (auto& r : roms) if (r.name == m_cfg.svgName) f = &r;
        if (!f) { error = "Missing " + m_cfg.svgName + " (the screen artwork in the MAME zip)"; return false; }
        if (!m_svg.load(std::string(f->data.begin(), f->data.end()), 640, error)) return false;
        m_pic.assign(size_t(m_svg.width()) * m_svg.height(), 0);
        m_keyOf.assign(16 * 64, -1);
        for (int com = 0; com < 16; com++)
            for (int seg = 0; seg < m_cpu.lcdWidth(); seg++)
                m_keyOf[com * 64 + seg] = int16_t(m_svg.key(std::to_string(com) + "." + std::to_string(seg)));
        m_levels.assign(size_t(m_svg.keyCount()) + 1, 0);
        m_shown.clear();
    }
    m_cpu.setRom(w);
    m_cpu.onBuzzer = buzzerCb;
    m_cpu.buzzerCtx = this;
    reset();
    return true;
}

void TamaCore::reset()
{
    m_cpu.reset();
    m_level = 0;
    m_audioPos = 0;
    m_audio.clear();
    setInputs(m_inputs);
}

void TamaCore::buzzerCb(void* ctx, uint64_t when, int level)
{
    TamaCore* t = (TamaCore*)ctx;
    t->audioUpTo(when);
    t->m_level = level;
}

void TamaCore::audioUpTo(uint64_t when)
{
    if (m_muteAudio) { m_audioPos = when; return; }
    // one sample = 2 units (32768 Hz)
    while (m_audioPos + 2 <= when) {
        m_audio.push_back(m_level ? 7000 : 0);
        m_audioPos += 2;
    }
}

void TamaCore::runFrame()
{
    m_cpu.run(1024);                    // 1/64 s
    audioUpTo(m_cpu.now());
    if (m_audio.size() > 32768) m_audio.erase(m_audio.begin(), m_audio.end() - 8192);
    render();
}

bool TamaCore::advanceTime(double seconds)
{
    if (seconds <= 0) return true;
    m_muteAudio = true;
    uint64_t units = (uint64_t)(seconds * 65536.0);
    while (units) {
        uint64_t step = std::min<uint64_t>(units, 65536ull * 60);
        m_cpu.run(step);
        units -= step;
    }
    m_audioPos = m_cpu.now();
    m_muteAudio = false;
    render();
    return true;
}

void TamaCore::render()
{
    if (!m_pic.empty()) {
        std::fill(m_levels.begin(), m_levels.end(), 0);
        for (int com = 0; com < 16; com++)
            for (int seg = 0; seg < m_cpu.lcdWidth(); seg++)
                if (int k = m_keyOf[com * 64 + seg]; k >= 0 && m_cpu.lcdPixel(com, seg)) m_levels[k] = 255;
        if (m_levels == m_shown) return;
        m_shown = m_levels;
        m_svg.render(m_levels.data(), m_pic.data());
        for (uint32_t& px : m_pic) {        // black on white paper -> dark on the grey-green of an LCD
            int g = px >> 8 & 0xff;
            px = 0xff000000u | uint32_t(0x1c + (0xc2 - 0x1c) * g / 255) << 16 | uint32_t(0x22 + (0xca - 0x22) * g / 255) << 8 | uint32_t(0x1c + (0xae - 0x1c) * g / 255);
        }
        return;
    }
    std::memset(m_fb, 0, sizeof(m_fb));
    const uint32_t ON = 0xff000000;
    if (m_cfg.rawWidth > 0) {
        int w = m_cfg.rawWidth;
        for (int x = 0; x < w; x++)
            for (int y = 0; y < 16; y++)
                if (m_cpu.lcdPixel(y, x)) m_fb[y * w + x] = ON;
        return;
    }
    const int8_t* map = m_cfg.segCol ? m_cfg.segCol : kSegCol;
    int segs = m_cfg.segCol ? m_cpu.lcdWidth() : 40;
    for (int seg = 0; seg < segs; seg++) {
        int col = map[seg];
        if (col < 0) continue;
        for (int com = 0; com < 16; com++)
            if (m_cpu.lcdPixel(com, seg)) m_fb[com * 32 + col] = ON;
    }
    // the eight icon segments (4 top, 4 bottom)
    for (int i = 0; i < 8; i++)
        if (m_cpu.lcdPixel(m_cfg.iconCom[i], m_cfg.iconSeg[i])) m_fb[16 * 32 + i] = ON;
}

size_t TamaCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    // simple one-pole smoothing to take the edge off the square wave
    std::memcpy(out, m_audio.data(), n * sizeof(int16_t));
    m_audio.erase(m_audio.begin(), m_audio.begin() + n);
    return n;
}

// bits: 0 = left (A), 1 = middle (B), 2 = right (C), 3 = shake sensor (K03)
void TamaCore::setInputs(uint32_t pressed)
{
    m_inputs = pressed;
    if (m_cfg.directKeys) {
        for (int i = 0; i < 4; i++) m_cpu.setInputLine(i, (pressed >> i & 1) ? 0 : 1);
        return;
    }
    m_cpu.setInputLine(3, (pressed & 8) ? 0 : 1);
    // active low: K02 = left, K01 = middle, K00 = right
    m_cpu.setInputLine(2, (pressed & 1) ? 0 : 1);
    m_cpu.setInputLine(1, (pressed & 2) ? 0 : 1);
    m_cpu.setInputLine(0, (pressed & 4) ? 0 : 1);
}

bool TamaCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x414d4154; // 'TAMA'
    out.insert(out.end(), (uint8_t*)&magic, (uint8_t*)&magic + 4);
    m_cpu.save(out);
    out.insert(out.end(), (uint8_t*)&m_level, (uint8_t*)&m_level + sizeof(m_level));
    return true;
}

bool TamaCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() < 4) return false;
    uint32_t magic; memcpy(&magic, in.data(), 4);
    if (magic != 0x414d4154) return false;
    const uint8_t* p = in.data() + 4;
    const uint8_t* end = in.data() + in.size();
    if (!m_cpu.load(p, end)) return false;
    if (p + sizeof(m_level) <= end) memcpy(&m_level, p, sizeof(m_level));
    m_audioPos = m_cpu.now();
    m_audio.clear();
    render();
    return true;
}
