// PocketPlug - Nintendo DS and Nintendo DSi, on melonDS (see nds.h)
// SPDX-License-Identifier: GPL-3.0-or-later

#include "nds.h"
#include "../../third_party/melonds/pp/melonds_api.h"
#include <cstdio>
#include <cstring>

NdsCore::NdsCore(bool dsi) : m_dsi(dsi), m_frame(256 * 384, 0xff000000u) {}
NdsCore::~NdsCore() = default;

bool NdsCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    ppds::Config c;
    c.dsi = m_dsi;
    for (auto& r : roms) {
        if (r.name == "dsi_bios9.bin") c.bios9i = r.path;
        else if (r.name == "dsi_bios7.bin") c.bios7i = r.path;
        else if (r.name == "dsi_nand.bin") c.nand = r.path;
        else if (r.name == "dsi_firmware.bin" || r.name == "firmware.bin") c.firmware = r.path;
        else if (r.name == "bios9.rom") c.bios9 = r.path;
        else if (r.name == "bios7.rom") c.bios7 = r.path;
        else c.game = r.path;
    }
    m_ds.reset(melonds_create());
    return m_ds->load(c, error);
}

void NdsCore::reset() { if (m_ds) m_ds->reset(); m_off = false; }

void NdsCore::runFrame()
{
    if (!m_ds) return;
    if (m_inputs & 0x1000) {
        // blowing: loud low-pass noise, one frame's worth
        int16_t n[800];
        for (auto& s : n) {
            m_rnd = m_rnd * 1103515245u + 12345u;
            m_breath += (int32_t(m_rnd >> 16 & 0xffff) - 0x8000 - m_breath) / 3;
            s = int16_t(m_breath * 0.9f);
        }
        m_ds->micInput(n, 800);
    }
    m_ds->setInput(m_inputs & 0xfff, m_touch, m_tx, m_ty, (m_inputs & 0x2000) != 0);
    m_ds->runFrame();
    if (m_ds->poweredOff()) m_off = true;
    std::memcpy(m_frame.data(), m_ds->top(), 256 * 192 * 4);
    std::memcpy(m_frame.data() + 256 * 192, m_ds->bottom(), 256 * 192 * 4);
}

size_t NdsCore::readAudio(int16_t* out, size_t maxSamples) { return m_ds ? m_ds->readAudio(out, maxSamples / 2) * 2 : 0; }

void NdsCore::setAnalog(int stick, float x, float y)
{
    if (stick != 0) return;
    m_touch = x >= 0 && y >= 0;
    if (m_touch) { m_tx = int(x); m_ty = int(y); }
}

void NdsCore::setWallClock(int64_t t) { if (m_ds) m_ds->setClock(t); }
void NdsCore::cameraFrame(const uint32_t* argb, int w, int h) { if (m_ds) m_ds->cameraFrame(argb, w, h); }

void NdsCore::micInput(const int16_t* mono, size_t n, int rate)
{
    if (!m_ds || rate <= 0 || !n) return;
    // to the 47.6 kHz the console listens at
    std::vector<int16_t> out;
    double step = rate / 47605.0;
    for (; m_micPhase < double(n); m_micPhase += step) out.push_back(mono[size_t(m_micPhase)]);
    m_micPhase -= double(n);
    m_ds->micInput(out.data(), out.size());
}

bool NdsCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive != 0 || !m_ds) { error = "No such drive"; return false; }
    FILE* f = fopen(path.c_str(), "rb");
    if (!f) { error = "The save file could not be read"; return false; }
    std::vector<uint8_t> d;
    uint8_t buf[65536];
    size_t n;
    while ((n = fread(buf, 1, sizeof buf, f)) > 0) d.insert(d.end(), buf, buf + n);
    fclose(f);
    if (d.empty()) { error = "The save file is empty"; return false; }
    if (!m_ds->setSave(d)) { error = "The save file could not be used"; return false; }
    m_off = false;
    return true;
}

bool NdsCore::mediaSave(int drive, const std::string& path)
{
    std::vector<uint8_t> d;
    if (drive != 0 || !m_ds || !m_ds->getSave(d)) return false;
    // written beside the old one first, so a save is never left half written
    std::string tmp = path + ".tmp";
    FILE* f = fopen(tmp.c_str(), "wb");
    if (!f) return false;
    bool ok = fwrite(d.data(), 1, d.size(), f) == d.size();
    ok = fclose(f) == 0 && ok;
    if (!ok || rename(tmp.c_str(), path.c_str()) != 0) { remove(tmp.c_str()); return false; }
    return true;
}

int NdsCore::mediaActivity()
{
    if (!m_ds) return 0;
    int cam = m_ds->cameraInUse();
    return (cam == 1 ? 1 : cam == 2 ? 2 : 0) | (m_ds->saveDirty() ? 4 : 0) | (m_off ? 8 : 0);
}

void NdsCore::memory(std::vector<MemRegion>& out)
{
    if (!m_ds || !m_ds->mainRam()) return;
    // as RetroAchievements lays them out: main RAM (16 MB, a DS uses the first 4), then the data TCM
    out.push_back({ "main", m_ds->mainRam(), 0x1000000 });
    out.push_back({ "dtcm", m_ds->dtcm(), 0x4000 });
}

bool NdsCore::saveState(std::vector<uint8_t>& out) { return m_ds && m_ds->saveState(out); }
bool NdsCore::loadState(const std::vector<uint8_t>& in)
{
    if (!m_ds || !m_ds->loadState(in)) return false;
    m_off = false;
    return true;
}
