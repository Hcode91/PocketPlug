// PocketPlug - one Nintendo DS / DSi built from melonDS (see melonds_api.h)
// SPDX-License-Identifier: GPL-3.0-or-later
#pragma once
#include "melonds_api.h"
#include "nand_overlay.h"
#include "NDS.h"
#include "DSi.h"
#include <cstdlib>
#include <memory>
#include <mutex>

namespace ppds {

class Host : public Console {
public:
    ~Host() override;
    bool load(const Config& cfg, std::string& error) override;
    void reset() override;
    void setInput(uint32_t keys, bool touching, int x, int y, bool lidClosed) override;
    void runFrame() override;
    const uint32_t* top() const override { return m_screen[0]; }
    const uint32_t* bottom() const override { return m_screen[1]; }
    size_t readAudio(int16_t* out, size_t maxPairs) override;
    void micInput(const int16_t* mono, size_t n) override;
    void cameraFrame(const uint32_t* argb, int w, int h) override;
    void setClock(int64_t localSeconds) override;
    bool poweredOff() override { bool p = m_poweredOff; m_poweredOff = false; return p; }
    const uint8_t* mainRam() const override { return m_nds ? m_nds->MainRAM : nullptr; }
    const uint8_t* dtcm() const override { return m_nds ? m_nds->ARM9.DTCM : nullptr; }
    int cameraInUse() const override { return m_camera; }
    bool saveDirty() override;
    bool getSave(std::vector<uint8_t>& out) override;
    bool setSave(const std::vector<uint8_t>& in) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    // called by the platform layer
    void stopped(bool powerOff) { if (powerOff) m_poweredOff = true; }
    void cartSaveWritten() { m_cartDirty = true; m_wrote = m_frame; }
    void cameraOn(int num, bool on) { m_camera = on ? num + 1 : m_camera == num + 1 ? 0 : m_camera; }
    void camera(int num, uint32_t* frame, int w, int h, bool yuv);
    int micRead(int16_t* out, int n);

private:
    bool build(std::string& error);
    void boot();
    void bootTitle();
    bool prepareNand(std::string& error);
    bool titleFiles(std::vector<std::string>& files) const;

    Config m_cfg;
    std::vector<uint8_t> m_header;     // the game file's first 4 KB
    uint64_t m_romSize = 0;            // 0: no game (the DSi Menu)
    bool m_title = false;              // a DSiWare title: installed on the NAND, not a cartridge
    uint32_t m_titleHigh = 0, m_titleLow = 0;
    NandOverlay m_nand;
    uint64_t m_nandSaved = 0;          // m_nand.writes() at the last getSave()
    /** built in zeroed memory (see zeroed() in host.cpp) */
    struct Free { void operator()(melonDS::NDS* n) const { n->~NDS(); std::free(n); } };
    std::unique_ptr<melonDS::NDS, Free> m_nds;
    melonDS::DSi* m_dsi = nullptr;
    uint32_t m_screen[2][256 * 192] = {};
    bool m_cartDirty = false, m_poweredOff = false;
    uint64_t m_frame = 0, m_wrote = 0, m_nandSeen = 0;   // when save data was last written
    int m_camera = 0;
    int64_t m_clock = 0;
    std::vector<uint8_t> m_save;       // what setSave() gave

    std::mutex m_camLock;
    std::vector<uint32_t> m_cam;       // 640 x 480
    std::vector<int16_t> m_mic;
    size_t m_micPos = 0;
};

}
