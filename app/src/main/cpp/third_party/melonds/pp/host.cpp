// PocketPlug - one Nintendo DS / DSi built from melonDS (see melonds_api.h)
// SPDX-License-Identifier: GPL-3.0-or-later

#include "host.h"
#include "Args.h"
#include "DSi_TMD.h"
#include "FreeBIOS.h"
#include "GPU_Soft.h"
#include "SPI_Firmware.h"
#include "Savestate.h"
#include "NDSCart.h"
#include "fatfs/ff.h"
extern "C" {
#include "sha1/sha1.h"
}
#include <algorithm>
#include <cstring>
#include <ctime>
#include <zlib.h>

using namespace melonDS;

namespace ppds {

namespace {

bool readFile(const std::string& path, std::vector<uint8_t>& out)
{
    FILE* f = fopen(path.c_str(), "rb");
    if (!f) return false;
    fseeko(f, 0, SEEK_END);
    off_t n = ftello(f);
    fseeko(f, 0, SEEK_SET);
    out.resize(n > 0 ? size_t(n) : 0);
    bool ok = n > 0 && fread(out.data(), 1, out.size(), f) == out.size();
    fclose(f);
    return ok;
}

void put32(std::vector<uint8_t>& o, uint32_t v) { for (int i = 0; i < 4; i++) o.push_back(uint8_t(v >> (8 * i))); }
void put64(std::vector<uint8_t>& o, uint64_t v) { put32(o, uint32_t(v)); put32(o, uint32_t(v >> 32)); }
uint32_t get32(const uint8_t* p) { return uint32_t(p[0]) | uint32_t(p[1]) << 8 | uint32_t(p[2]) << 16 | uint32_t(p[3]) << 24; }

const uint32_t SAVE_MAGIC = 0x53445050;    // "PPDS": a DSiWare title's files
const uint32_t MENU_MAGIC = 0x4D445050;    // "PPDM": what the DSi Menu changed on the NAND
const uint32_t STATE_MAGIC = 0x31445050;   // "PPD1"

/** a machine built in zeroed memory, so a second one starts from the same state as the first */
template <class T, class... A> T* zeroed(A&&... a)
{
    void* p = nullptr;
    if (posix_memalign(&p, 4096, sizeof(T))) return nullptr;
    std::memset(p, 0, sizeof(T));
    return new (p) T(std::forward<A>(a)...);
}

template <size_t N> std::unique_ptr<std::array<u8, N>> bios(const std::string& path)
{
    std::vector<uint8_t> d;
    if (path.empty() || !readFile(path, d) || d.size() != N) return nullptr;
    auto b = std::make_unique<std::array<u8, N>>();
    std::memcpy(b->data(), d.data(), N);
    return b;
}

// the touch screen reports pixels * 16; the calibration has to say the same
void calibrate(Firmware& fw)
{
    for (auto& u : fw.GetUserData()) {
        u.TouchCalibrationADC1[0] = 0; u.TouchCalibrationADC1[1] = 0;
        u.TouchCalibrationPixel1[0] = 0; u.TouchCalibrationPixel1[1] = 0;
        u.TouchCalibrationADC2[0] = 255 << 4; u.TouchCalibrationADC2[1] = 191 << 4;
        u.TouchCalibrationPixel2[0] = 255; u.TouchCalibrationPixel2[1] = 191;
    }
}

} // namespace

Host::~Host()
{
    m_nds.reset();   // before the NAND it reads from
}

bool Host::load(const Config& cfg, std::string& error)
{
    m_cfg = cfg;
    if (!cfg.game.empty()) {
        // only the header stays in memory: a game can be 512 MB
        FILE* f = fopen(cfg.game.c_str(), "rb");
        if (!f) { error = "The game file could not be read"; return false; }
        m_header.assign(0x1000, 0);
        size_t got = fread(m_header.data(), 1, m_header.size(), f);
        fseeko(f, 0, SEEK_END);
        m_romSize = uint64_t(ftello(f));
        fclose(f);
        if (got < 0x200 || m_romSize > 0x20000000) { error = "This is not a Nintendo DS game file"; return false; }
        NDSHeader h {};
        std::memcpy(&h, m_header.data(), std::min(sizeof h, m_header.size()));
        if (h.ARM9ROMOffset >= m_romSize || h.ARM7ROMOffset >= m_romSize || !h.ARM9Size) { error = "This is not a Nintendo DS game file"; return false; }
        m_title = h.IsDSi() && (h.DSiTitleIDHigh & 0xff) != 0 && (h.DSiTitleIDHigh >> 16) == 3 && m_romSize >= 0x1000;
        m_titleHigh = h.DSiTitleIDHigh;
        m_titleLow = h.DSiTitleIDLow;
        if (!cfg.dsi && (h.UnitCode & 3) == 3) { error = "This game only runs on a DSi: open it with Nintendo DSi"; return false; }
    } else if (!cfg.dsi) { error = "Choose a game first"; return false; }
    return build(error);
}

bool Host::build(std::string& error)
{
    m_nds.reset();
    m_dsi = nullptr;

    NDSArgs args;
    if (auto b = bios<ARM9BIOSSize>(m_cfg.bios9)) args.ARM9BIOS = std::move(b);
    if (auto b = bios<ARM7BIOSSize>(m_cfg.bios7)) args.ARM7BIOS = std::move(b);

    Firmware fw(m_cfg.dsi ? 1 : 0);
    bool ownFirmware = false;
    std::vector<uint8_t> d;
    if (!m_cfg.firmware.empty() && readFile(m_cfg.firmware, d)) {
        Firmware f(d.data(), uint32_t(d.size()));
        if (f.Buffer()) { fw = std::move(f); ownFirmware = true; }
    }
    if (!ownFirmware) {
        for (auto& u : fw.GetUserData()) {
            size_t n = std::min<size_t>(m_cfg.nickname.size(), 10);
            for (size_t i = 0; i < n; i++) u.Nickname[i] = char16_t(uint8_t(m_cfg.nickname[i]));
            u.NameLength = u16(n);
        }
    }
    calibrate(fw);
    fw.UpdateChecksums();
    args.Firmware = std::move(fw);

    // plain memory accesses: melonDS's faster way needs the process's fault handler, which is Android's here
    if (m_cfg.jit) args.JIT = JITArgs{ 32, true, true, false }; else args.JIT = std::nullopt;
    args.Interpolation = AudioInterpolation::None;
    args.OutputSampleRate = 48000.0;

    if (m_cfg.dsi) {
        DSiArgs dargs { std::move(args) };
        dargs.ARM9iBIOS = bios<DSiBIOSSize>(m_cfg.bios9i);
        dargs.ARM7iBIOS = bios<DSiBIOSSize>(m_cfg.bios7i);
        if (!dargs.ARM9iBIOS || !dargs.ARM7iBIOS) { error = "The DSi boot ROMs (64 KB each) are missing"; return false; }
        if (!m_nand.size() && !m_nand.open(m_cfg.nand)) { error = "The DSi NAND file could not be read"; return false; }
        m_nand.clear();
        auto* h = new Platform::FileHandle;
        h->nand = &m_nand;
        DSi_NAND::NANDImage image(h, &(*dargs.ARM7iBIOS)[0x8308]);
        if (!image) { error = "The DSi NAND file has no console ID at its end (it needs the \"nocash footer\")"; return false; }
        dargs.NANDImage = std::move(image);
        m_dsi = zeroed<DSi>(std::move(dargs), this);
        m_nds.reset(m_dsi);
        if (!m_nds) { error = "There isn't enough memory"; return false; }
        if (!prepareNand(error)) { m_nds.reset(); m_dsi = nullptr; return false; }
    } else {
        m_nds.reset(zeroed<NDS>(std::move(args), this));
        if (!m_nds) { error = "There isn't enough memory"; return false; }
    }

    auto rend = std::make_unique<SoftRenderer>(*m_nds);
    RendererSettings rs {};
    rs.ScaleFactor = 1;
    rs.Threaded = true;
    rend->SetRenderSettings(rs);
    m_nds->SetRenderer(std::move(rend));

    if (m_romSize) {
        NDSCart::NDSCartArgs ca {};
        if (!m_title && !m_save.empty()) {
            ca.SRAM = std::make_unique<u8[]>(m_save.size());
            std::memcpy(ca.SRAM.get(), m_save.data(), m_save.size());
            ca.SRAMLength = u32(m_save.size());
        }
        std::unique_ptr<u8[]> rom(new (std::nothrow) u8[size_t(m_romSize)]);
        FILE* f = fopen(m_cfg.game.c_str(), "rb");
        bool ok = rom && f && fread(rom.get(), 1, size_t(m_romSize), f) == m_romSize;
        if (f) fclose(f);
        if (!ok) { error = rom ? "The game file could not be read" : "There isn't enough memory for this game"; return false; }
        auto cart = NDSCart::ParseROM(std::move(rom), u32(m_romSize), this, std::move(ca));
        if (!cart) { error = "This is not a Nintendo DS game file"; return false; }
        m_nds->SetNDSCart(std::move(cart));
    }
    boot();
    return true;
}

/** the user's NAND, with the touch screen calibrated and, for a DSiWare title, the title installed */
bool Host::prepareNand(std::string& error)
{
    {
        DSi_NAND::NANDMount mount(*m_dsi->SDMMC.GetNAND());
        DSi_NAND::DSiFirmwareSystemSettings s {};
        if (!mount || !mount.ReadUserData(s)) { error = "The DSi NAND file could not be opened (is it from the same console as its console ID?)"; return false; }
        s.TouchCalibrationADC1 = { 0, 0 };
        s.TouchCalibrationPixel1 = { 0, 0 };
        s.TouchCalibrationADC2 = { 255 << 4, 191 << 4 };
        s.TouchCalibrationPixel2 = { 255, 191 };
        if (m_romSize && !(s.ConfigFlags & 1)) {
            // a console that was never set up: games get a name, English and the region's main country
            DSi_NAND::DSiSerialData serial {};
            mount.ReadSerialData(serial);
            s.ConfigFlags |= 1;
            s.Language = Firmware::Language::English;
            switch (serial.Region) {
            case DSi_NAND::ConsoleRegion::Japan: s.CountryCode = 1; s.Language = Firmware::Language::Japanese; break;
            case DSi_NAND::ConsoleRegion::USA: s.CountryCode = 49; break;
            case DSi_NAND::ConsoleRegion::Australia: s.CountryCode = 65; break;
            default: s.CountryCode = 110; break;    // Europe: United Kingdom
            }
            s.BirthdayMonth = s.BirthdayDay = 1;
            std::memset(s.Nickname, 0, sizeof s.Nickname);
            for (size_t i = 0; i < m_cfg.nickname.size() && i < 10; i++) s.Nickname[i] = char16_t(uint8_t(m_cfg.nickname[i]));
        }
        s.UpdateHash();
        if (!mount.ApplyUserData(s)) { error = "The DSi NAND file could not be prepared"; return false; }

        if (m_title) {
            DSi_TMD::TitleMetadata tmd {};
            auto be = [](u8* p, uint32_t v) { p[0] = u8(v >> 24); p[1] = u8(v >> 16); p[2] = u8(v >> 8); p[3] = u8(v); };
            NDSHeader h {};
            std::memcpy(&h, m_header.data(), std::min(sizeof h, m_header.size()));
            std::vector<uint8_t> app;
            if (m_romSize > 0x4000000 || !readFile(m_cfg.game, app)) { error = "The game file could not be read"; return false; }
            tmd.SignatureType = 0x01000100;
            std::strcpy(tmd.SignatureName, "Root-CA00000001-CP00000007");
            be(tmd.TitleId, m_titleHigh);
            be(tmd.TitleId + 4, m_titleLow);
            tmd.GroupId[0] = m_header[0x10]; tmd.GroupId[1] = m_header[0x11];
            std::memcpy(tmd.PublicSaveSize, &h.DSiPublicSavSize, 4);
            std::memcpy(tmd.PrivateSaveSize, &h.DSiPrivateSavSize, 4);
            tmd.NumberOfContents = 0x0100;
            tmd.Contents.ContentType[1] = 1;
            be(tmd.Contents.ContentSize + 4, uint32_t(app.size()));
            SHA1_CTX sha;
            SHA1Init(&sha);
            SHA1Update(&sha, app.data(), uint32_t(app.size()));
            SHA1Final(tmd.Contents.ContentSha1Hash, &sha);
            mount.DeleteTitle(m_titleHigh, m_titleLow);
            if (!mount.ImportTitle(app.data(), app.size(), tmd, false)) {
                error = "There isn't enough room on the DSi NAND for this game";
                return false;
            }
        }
    }
    m_nand.freeze();

    if (m_save.size() >= 8) {
        uint32_t magic = get32(m_save.data());
        if (!m_title && !m_romSize && magic == MENU_MAGIC && m_save.size() >= 12) {
            uint64_t id = get32(&m_save[4]) | uint64_t(get32(&m_save[8])) << 32;
            if (id == m_nand.baseId()) m_nand.loadChanges(&m_save[12], m_save.size() - 12);
        } else if (m_title && magic == SAVE_MAGIC) {
            DSi_NAND::NANDMount mount(*m_dsi->SDMMC.GetNAND());
            size_t at = 8;
            for (uint32_t n = get32(&m_save[4]); mount && n && at + 20 <= m_save.size(); n--) {
                char name[17] = {};
                std::memcpy(name, &m_save[at], 16);
                uint32_t len = get32(&m_save[at + 16]);
                at += 20;
                if (len > m_save.size() - at) break;
                if (!std::strcmp(name, "public.sav") || !std::strcmp(name, "private.sav") || !std::strcmp(name, "banner.sav")) {
                    char path[96];
                    snprintf(path, sizeof path, "0:/title/%08x/%08x/data/%s", m_titleHigh, m_titleLow, name);
                    mount.ImportFile(path, &m_save[at], len);
                }
                at += len;
            }
        }
    }
    m_nandSaved = m_nand.writes();
    return true;
}

void Host::boot()
{
    m_nds->Reset();
    if (m_title) bootTitle();
    else if (m_romSize) m_nds->SetupDirectBoot("game.nds");
    if (m_dsi) m_dsi->I2C.GetBPTWL()->SetBatteryLevel(0xF);
    setClock(m_clock ? m_clock : int64_t(time(nullptr)));
    m_nds->Start();
    m_poweredOff = false;
}

/**
 * Starts an installed DSiWare title the way the DSi Menu leaves the machine: its code in memory,
 * no cartridge, and the list of the drives it may use (GBATEK, "DSi SD/MMC Device List").
 */
void Host::bootTitle()
{
    m_nds->SetupDirectBoot("game.nds");
    NDSHeader h {};
    std::memcpy(&h, m_header.data(), std::min(sizeof h, m_header.size()));

    uint8_t list[0x400] = {};
    int n = 0;
    auto device = [&](char letter, uint8_t flags, uint8_t rights, const char* name, const std::string& path) {
        uint8_t* e = list + 0x54 * n++;
        e[0] = uint8_t(letter);
        e[1] = flags;
        e[2] = rights;
        std::strncpy(reinterpret_cast<char*>(e + 4), name, 15);
        std::strncpy(reinterpret_cast<char*>(e + 0x14), path.c_str(), 63);
    };
    char dir[64];
    snprintf(dir, sizeof dir, "nand:/title/%08x/%08x", m_titleHigh, m_titleLow);
    std::string title = dir;
    // flags and rights as the DSi Menu 1.4.5 gives them; a title stops reading at the first entry without a letter
    device('A', 0x81, 0x06, "nand", "/");
    device('B', 0xA1, 0x06, "nand2", "/");
    device('C', 0x11, 0x04, "content", title + "/content");
    device('D', 0x11, 0x04, "shared1", "nand:/shared1");
    device('E', 0x11, 0x06, "shared2", "nand:/shared2");
    device('F', 0x31, 0x06, "photo", "nand2:/photo");
    if (h.DSiPrivateSavSize) device('G', 0x09, 0x06, "dataPrv", title + "/data/private.sav");
    if (h.DSiPublicSavSize) device('H', 0x09, 0x06, "dataPub", title + "/data/public.sav");
    std::string app = title + "/content/00000000.app";
    std::strncpy(reinterpret_cast<char*>(list + 0x3C0), app.c_str(), 63);
    if (h.DSiSDMMCDeviceList)
        for (uint32_t i = 0; i < sizeof list; i += 4) m_nds->ARM7Write32(h.DSiSDMMCDeviceList + i, get32(list + i));

    m_nds->ARM9Write32(0x02FFFC00, 0);        // no cartridge
    m_nds->ARM9Write16(0x02FFFC40, 0x0003);   // started from the console's own memory
    m_nds->EjectCart();
    m_dsi->SCFG_EXT[1] = 0x93FFFB06;          // with access to the NAND
}

void Host::reset()
{
    // switching off and on: what was saved stays
    std::vector<uint8_t> s;
    if (getSave(s)) m_save = std::move(s);
    std::string e;
    build(e);
}

void Host::setInput(uint32_t keys, bool touching, int x, int y, bool lid)
{
    if (!m_nds) return;
    m_nds->SetKeyMask(~keys & 0xFFF);
    if (touching) m_nds->TouchScreen(u16(std::clamp(x, 0, 255)), u16(std::clamp(y, 0, 191)));
    else m_nds->ReleaseScreen();
    if (lid != m_nds->IsLidClosed()) m_nds->SetLidClosed(lid);
}

void Host::runFrame()
{
    if (!m_nds) return;
    m_frame++;
    if (m_nandSeen != m_nand.writes()) { m_nandSeen = m_nand.writes(); m_wrote = m_frame; }
    if (!m_nds->IsRunning()) { std::fill(&m_screen[0][0], &m_screen[2][0], 0xff000000u); return; }
    m_nds->RunFrame();
    void *t = nullptr, *b = nullptr;
    if (m_nds->GPU.GetFramebuffers(&t, &b) && t && b) {
        const void* src[2] = { t, b };
        for (int s = 0; s < 2; s++) {
            auto* p = static_cast<const uint32_t*>(src[s]);
            for (int i = 0; i < 256 * 192; i++) m_screen[s][i] = p[i] | 0xff000000u;
        }
    }
}

size_t Host::readAudio(int16_t* out, size_t maxPairs)
{
    if (!m_nds) return 0;
    int n = std::min<int>(m_nds->SPU.GetOutputSize(), int(maxPairs));
    return n > 0 ? size_t(m_nds->SPU.ReadOutput(out, n)) : 0;
}

void Host::micInput(const int16_t* mono, size_t n)
{
    if (m_micPos) { m_mic.erase(m_mic.begin(), m_mic.begin() + long(m_micPos)); m_micPos = 0; }
    m_mic.insert(m_mic.end(), mono, mono + n);
    if (m_mic.size() > 8192) m_mic.erase(m_mic.begin(), m_mic.end() - 4096);   // don't fall behind
}

int Host::micRead(int16_t* out, int n)
{
    int k = int(std::min<size_t>(size_t(n), m_mic.size() - m_micPos));
    if (k > 0) std::memcpy(out, &m_mic[m_micPos], size_t(k) * 2);
    m_micPos += size_t(std::max(k, 0));
    return std::max(k, 0);
}

void Host::cameraFrame(const uint32_t* argb, int w, int h)
{
    if (w <= 0 || h <= 0) return;
    std::vector<uint32_t> c(640 * 480);
    // fill 4:3 from the middle of the picture
    int cw = w, ch = w * 3 / 4;
    if (ch > h) { ch = h; cw = h * 4 / 3; }
    int x0 = (w - cw) / 2, y0 = (h - ch) / 2;
    for (int y = 0; y < 480; y++)
        for (int x = 0; x < 640; x++) c[size_t(y * 640 + x)] = argb[(y0 + y * ch / 480) * w + x0 + x * cw / 640];
    std::lock_guard<std::mutex> g(m_camLock);
    m_cam.swap(c);
}

void Host::camera(int, uint32_t* frame, int w, int h, bool yuv)
{
    std::lock_guard<std::mutex> g(m_camLock);
    auto pixel = [&](int x, int y) -> uint32_t {
        if (m_cam.empty()) return 0xff000000u;
        return m_cam[size_t(y * 480 / h * 640 + x * 640 / w)];
    };
    if (!yuv) {
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) *frame++ = pixel(x, y);
        return;
    }
    auto c8 = [](int v) { return uint32_t(std::clamp(v, 0, 255)); };
    for (int y = 0; y < h; y++)
        for (int x = 0; x < w; x += 2) {
            int yy[2], u = 0, v = 0;
            for (int i = 0; i < 2; i++) {
                uint32_t p = pixel(x + i, y);
                int r = int(p >> 16 & 255), g = int(p >> 8 & 255), b = int(p & 255);
                yy[i] = (r * 19595 + g * 38470 + b * 7471) >> 16;
                u += int(c8((((b - yy[i]) * 32244) >> 16) + 128));
                v += int(c8((((r - yy[i]) * 57475) >> 16) + 128));
            }
            *frame++ = c8(yy[0]) | uint32_t(u >> 1) << 8 | c8(yy[1]) << 16 | uint32_t(v >> 1) << 24;
        }
}

void Host::setClock(int64_t t)
{
    m_clock = t;
    if (!m_nds) return;
    time_t tt = time_t(t);
    struct tm d;
    gmtime_r(&tt, &d);
    m_nds->RTC.SetDateTime(std::clamp(d.tm_year + 1900, 2000, 2099), d.tm_mon + 1, d.tm_mday, d.tm_hour, d.tm_min, d.tm_sec);
}

bool Host::saveDirty()
{
    if (!m_nds || m_frame - m_wrote < 30) return false;   // in the middle of saving
    if (m_dsi && (m_title || !m_romSize)) return m_nand.writes() != m_nandSaved;
    return m_cartDirty;
}

bool Host::getSave(std::vector<uint8_t>& out)
{
    out.clear();
    if (!m_nds) return false;
    if (m_dsi && !m_romSize) {
        put32(out, MENU_MAGIC);
        put64(out, m_nand.baseId());
        m_nand.saveChanges(out);
        m_nandSaved = m_nand.writes();
        return true;
    }
    if (m_title) {
        put32(out, SAVE_MAGIC);
        put32(out, 0);
        uint32_t files = 0;
        DSi_NAND::NANDMount mount(*m_dsi->SDMMC.GetNAND());
        if (!mount) return false;
        for (const char* name : { "public.sav", "private.sav", "banner.sav" }) {
            char path[96];
            snprintf(path, sizeof path, "0:/title/%08x/%08x/data/%s", m_titleHigh, m_titleLow, name);
            FF_FIL f;
            if (f_open(&f, path, FA_OPEN_EXISTING | FA_READ) != FR_OK) continue;
            uint32_t len = uint32_t(f_size(&f));
            size_t at = out.size();
            out.resize(at + 20 + len);
            std::memset(&out[at], 0, 16);
            std::memcpy(&out[at], name, std::strlen(name));
            for (int i = 0; i < 4; i++) out[at + 16 + size_t(i)] = uint8_t(len >> (8 * i));
            u32 got = 0;
            bool ok = f_read(&f, &out[at + 20], len, &got) == FR_OK && got == len;
            f_close(&f);
            if (!ok) return false;
            files++;
        }
        out[4] = uint8_t(files);
        m_nandSaved = m_nand.writes();
        return files > 0;
    }
    m_cartDirty = false;
    const u8* p = m_nds->GetNDSSave();
    u32 n = m_nds->GetNDSSaveLength();
    if (!p || !n) return false;
    out.assign(p, p + n);
    return true;
}

bool Host::setSave(const std::vector<uint8_t>& in)
{
    m_save = in;
    std::string e;
    return build(e);
}

bool Host::saveState(std::vector<uint8_t>& out)
{
    if (!m_nds) return false;
    Savestate st;
    if (st.Error) return false;
    m_nds->DoSavestate(&st);
    if (st.Error) return false;
    st.Finish();

    std::vector<uint8_t> raw;
    put32(raw, st.Length());
    raw.insert(raw.end(), static_cast<const uint8_t*>(st.Buffer()), static_cast<const uint8_t*>(st.Buffer()) + st.Length());
    if (m_dsi) m_nand.saveChanges(raw);

    out.clear();
    put32(out, STATE_MAGIC);
    put64(out, m_dsi ? m_nand.baseId() : 0);
    put32(out, uint32_t(raw.size()));
    uLongf n = compressBound(uLong(raw.size()));
    out.resize(16 + n);
    if (compress2(&out[16], &n, raw.data(), uLong(raw.size()), 1) != Z_OK) return false;
    out.resize(16 + n);
    return true;
}

bool Host::loadState(const std::vector<uint8_t>& in)
{
    if (!m_nds || in.size() < 16 || get32(in.data()) != STATE_MAGIC) return false;
    uint64_t id = get32(&in[4]) | uint64_t(get32(&in[8])) << 32;
    if (id != (m_dsi ? m_nand.baseId() : 0)) return false;   // another console's NAND
    uint32_t size = get32(&in[12]);
    if (size < 4 || size > 0x20000000) return false;
    std::vector<uint8_t> raw(size);
    uLongf n = size;
    if (uncompress(raw.data(), &n, &in[16], uLong(in.size() - 16)) != Z_OK || n != size) return false;
    uint32_t len = get32(raw.data());
    if (len > size - 4 || (size - 4 - len) % 516) return false;

    Savestate before;               // to go back to if the state turns out not to fit
    m_nds->DoSavestate(&before);
    before.Finish();
    Savestate st(&raw[4], len, false);
    bool ok = !st.Error && m_nds->DoSavestate(&st) && !st.Error;
    if (!ok) {
        Savestate back(before.Buffer(), before.Length(), false);
        m_nds->DoSavestate(&back);
        return false;
    }
    if (m_dsi && !m_nand.loadChanges(&raw[4 + len], size - 4 - len)) return false;
    m_cartDirty = true;             // the save memory is now the state's
    m_nds->Start();
    m_poweredOff = false;
    return true;
}

}

extern "C" ppds::Console* melonds_create() { return new ppds::Host; }
