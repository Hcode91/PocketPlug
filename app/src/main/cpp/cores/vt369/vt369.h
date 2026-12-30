// PocketPlug - VT369 "NES-on-a-chip" (phone-case and handheld multi-carts)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Port of MAME's VT02/VT03/VT3xx SoC (nes_vt_soc.cpp, nes_vt369_vtunknown_soc.cpp,
// David Haywood, BSD-3-Clause), its PPU (ppu2c0x.cpp - Ernesto Corvi, Brad Oliver,
// Fabio Priuli; ppu2c0x_vt.cpp - David Haywood; BSD-3-Clause) and the NES APU
// (nes_apu.cpp - Matthew Conte, GPL-2.0+). MAME's device/timer framework is
// replaced by a plain scanline loop with the same event order and timings.

#pragma once
#include "../../core_api.h"
#include "../../common/m6502.h"
#include "../../common/chd/chd.h"
#include <memory>
#include <vector>
#include <functional>

struct Vt369Config {
    bool extProt = false;          // SH6578: TV Games Baseball's security chip on the EXT port (0x4026)
    std::string romName;
    uint32_t romSize = 0x400000;
    int crypt = -1;            // opcode bitswap (MAME which_crypt), -1 = none
    bool bank41e6 = false;     // 41e6 bits 0-1 select a 32 MB ROM bank (red5mam style)
    std::string internalRomName;   // VT3XX_INTERNAL_* (4 KB, 0x1000 main / 0x4000 sound)
    std::string protRomName;       // vt_menu_protection serial ROM (4152/4153)
    int protStartByte = 0;
    bool case36 = false;           // enable_36pcase_gpio + 36pcase late protection protocol
    // which SoC: 0 = VT369 (vt3xx_soc), 1 = VT "4FFx" (vt4ffx_soc, VT3xx PPU, no sound CPU),
    // 2 = VT02 / VT03 (nes_vt02_vt03_soc, the original NES-on-a-chip),
    // 3 = SH6578 (UMC; its own tile format, 4 KB ROM banks, scanline timer IRQ)
    int soc = 0;
    bool vt09 = false;             // soc 2: the VT09, with 4 KB of RAM at 0000-0fff
    int palMode = 1;               // extended palette: 0 = VT03 (YUV), 1 = PAL_MODE_NEW_RGB
    bool ntscDmaBug = false;       // VT02/03: OAM / palette DMA shifted by one byte (not force_bad_dma)
    std::string sdName;            // SD card image in the set (4310-4328 controller), empty = none
    bool i2cSecurity = false;      // A6Plus security chip on 414b (I2C address E0)
    bool spiFlashWrites = false;   // 4350 SPI controller can erase / program the flash (in memory only)
    // VT02/03 PAL (Dendy-style timing as MAME's PPU_VT03PAL): 312 lines, vblank
    // from line 291, CPU at 26.6017 MHz / 15 (still 3 PPU dots a cycle), 50 Hz
    bool pal = false;
    // VT02/03: how the MMC3-style $8001 writes reach the six CHR bank registers
    // (MAME set_8000_scramble), and the order of $2012-$2017 (Waixing SoCs swap them)
    uint8_t scramble8000[6] = { 4, 5, 0, 1, 2, 3 };
    uint8_t order2012[6] = { 0, 1, 2, 3, 4, 5 };
    bool twoPads = false;          // a second pad on $4017 (input bits 8-15)
    // board extras: 1 = ABL Pinball (plunger on $4016 bit 0, $4016 bit 2 echoed
    // on $4017 bit 3), 2 = ABL Ping Pong (speech chip on the $410f extended IO
    // port), 3 = ABL Wikid Joystick (SH6578, $4016 bit 1 picks the 1 MB half),
    // 4 = Atari Flashback mini (plain NES clone, nes_clone.cpp's afbm7800 mapper:
    // MMC3 with outer banks at $6000-$6003, 32 KB of CHR RAM)
    // 5 = City Patrolman (SH6578): the gun's receiver on $4026 bit 4 / $4016
    // 6 = Venom TV Dance Mat (SH6578): the eight arrows (input bits 0-7) on $4026, active low, and three more
    // buttons (bits 8-10) on $4017 bits 2-4
    // 8 = a plain famiclone with 32 KB PRG banks written at $8000-$ffff and 8 KB of CHR RAM (dnce2000)
    int board = 0;
    bool plainNes() const { return board == 4 || board == 8; }
    // VT42xx boards with two 16 MB halves: a $412c bit (MAME bittboy_412c_w: 0x04) picks the half
    // 0xff: Family Pocket's four quarters (bits 0 and 1), and a switch read back on bit 3 (option 0)
    // 0xfe: FC Pocket's two halves of 32 MB (bit 0), with the switch on $412d
    uint8_t bank412c = 0;
    bool streams = false;          // vt32: the two sample players of $4031-$4039 (Finger Dancing's songs)
    bool vt32 = false;             // soc 2 + vt09: the VT32 (keyed opcodes, 8 KB of RAM, MMC1/UNROM/CNROM modes, packed 256-colour menu mode)
    bool padBoth = false;          // soc 2: the one handset answers on both pad ports (DGUN-2500: its sports games only read the second)
    bool bank4152 = false;         // soc 0: $4152 bit 0 picks the 32 MB half
    // boards with swapped address / data lines (MAME's init_ functions): run on the ROM after loading
    std::function<void(std::vector<uint8_t>&)> descramble;
};

class Vt369Core : public Core {
public:
    explicit Vt369Core(const Vt369Config& c);
    ~Vt369Core() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_out; }
    int frameWidth() const override { return 256; }
    int frameHeight() const override { return 240; }
    double refreshRate() const override { return m_cfg.pal ? 50.0070 : 60.0988; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    // bits: A, B, Select, Start, Up, Down, Left, Right (as MAME's vt369 IO0)
    void setInputs(uint32_t pressed) override
    {
        // board 5: the program only looks at the trigger every five or six frames, so a quick tap is held for eight
        if ((pressed & 3) && !(m_inputs & 3)) { m_gunHold = 8; m_gunHeld = pressed & 3; }
        m_inputs = pressed;
    }
    void setOption(int id, int value) override {
        if (id != 0) return;
        const bool was = m_cartSwitch;
        m_cartSwitch = value != 0;
        if (m_cfg.bank412c >= 0xfe && was != m_cartSwitch) reset();      // the Family Pocket and FC Pocket read their switch when they start
    }
    // board 5: stick 2 = where the gun points on the picture (0-1)
    void setAnalog(int stick, float x, float y) override { if (stick == 2) { m_gunX = x; m_gunY = y; } }
    // achievements: the SH6578's RAM (0000-1fff, then 5000-7fff)
    void memory(std::vector<MemRegion>& out) override { if (m_cfg.soc == 3) { out.push_back({ "ram", m_sh.ram, sizeof(m_sh.ram) }); out.push_back({ "ram5", m_sh.ram5, sizeof(m_sh.ram5) }); out.push_back({ "bank", m_sh.bank, sizeof(m_sh.bank) }); }
        // "bank": 4100-410f, which a multi-cart's menu sets for each game (which game is running, for achievements)
        else { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); out.push_back({ "bank", m_s.r410x, sizeof(m_s.r410x) }); out.push_back({ "wram", m_s.ram6000, sizeof(m_s.ram6000) }); } }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    // ---------- bus (public for the CPU callbacks) ----------
    uint8_t cpuRead(uint16_t a);
    void cpuWrite(uint16_t a, uint8_t d);

private:
    Vt369Config m_cfg;
    bool m_cartSwitch = false;
    int m_lines = 262, m_vblankFirst = 241;
    std::vector<uint8_t> m_rom;     // 4 MB SPI flash image
    M6502 m_cpu;
    M6502 m_spu;                    // sound CPU (runs at the 21.47 MHz master clock)
    std::vector<uint8_t> m_internal;    // internal ROM (empty = not present)
    std::vector<uint8_t> m_protRom;     // serial protection ROM
    uint8_t gpioBusLatch() const { return (m_s.gpio414x[0x0f] & 0x1f) | ((m_s.gpio41ex[0x07] & 0x1c) << 3); }
    uint8_t gpioBusR() const { return m_s.gpioResponsePos < m_s.gpioResponseLen ? m_s.gpioResponse[m_s.gpioResponsePos] : gpioBusLatch(); }
    void gpioBusW();
    void protWriteClock(int state);
    void protWriteEnable(int state);
    void flushOamDma();
    uint8_t m_cryptTable[256];

    // SH6578 (nes_sh6578.cpp / ppu2c0x_sh6578.cpp): kept apart so the VT states don't change
    struct Sh {
        uint8_t ram[0x2000], ram5[0x3000];          // 0000-1fff, 5000-7fff
        uint8_t vram[0x2800];                       // PPU 0000-27ff
        uint8_t nvram[0x8000];                      // PPU 8000-ffff (battery RAM)
        uint8_t pal[0x40];
        uint8_t colsel;                             // 2008: colour select / name table start
        uint8_t bank[8];
        uint8_t dmaControl, dmaBank, dmaSrc[2], dmaDst[2], dmaLen[2];
        uint8_t irqMask, timerVal, prevIo, ioLatch[2], extPlane[2], r4027;
        uint8_t cartBank;                           // ABL Wikid: which 1 MB half is mapped
        int32_t timerLines;                         // scanlines until the timer IRQ, -1 = off
        uint8_t extOut, protIn, protEdge, protReply, protBit, protPhase;
        int32_t timerCycles, timerCnt;              // free-running CPU-cycle timer (period, countdown), 0 = off
        uint32_t rng;
    } m_sh;
    // VT32 (nes_vt32_soc.cpp / ppu_vt32_device), kept apart so that the other machines' save states stay as they are
    struct V32 {
        uint8_t ram1[0x1000];                       // 1000-1fff
        uint8_t palette[0x200];                     // PPU 3e00-3fff as written, for the 256-colour mode
        uint8_t chrScramble, r4132, r4134, mmc1Shift, mmc1Control, mmc1Prg, key, keyNext;
    } m_v32;
    void v32DrawBackground(uint8_t* lp);
    void v32DrawSprites(const uint8_t* lp);
    void v32Mapper(uint16_t offset, uint8_t data);
    float m_gunX = 0.5f, m_gunY = 0.5f;
    int m_gunHold = 0; uint32_t m_gunHeld = 0;
    // SD card controller (4310-4328; worked out from the A6Plus menu code)
    struct Sd {
        uint8_t arg[4], flags, cmd;        // 4310-4313 argument (LE), 4314 flags, 4315 command
        uint8_t resp[16];                  // 4318- response, least significant byte first
        uint8_t done, err;                 // 4326 bit 0, 4327 bit 7
        uint8_t ctl[0x20];                 // other registers, as written
        bool app;                          // last command was CMD55
        uint16_t rca;
        uint32_t blockLen;
        uint8_t buf[512];
        uint32_t bufPos, bufLen;
        uint32_t nextBlock;                // multi-block read: next block number
        bool multi;
        uint8_t dma[0x10], dmaDone;        // 4340-434f
    } m_sd;
    struct Spi {
        uint8_t reg[0x10] = {};
        uint8_t cmd[300] = {};
        int len = 0;
        uint32_t readPos = 0;
        bool wel = false;
    } m_spi;
    uint8_t spiRead(uint16_t a);
    void spiWrite(uint16_t a, uint8_t d);
    void spiEnd();
    static const size_t FLASH_BLOCKS = 0x2000000 >> 16;     // 64 KB blocks of a flash up to 32 MB
    uint8_t m_flashDirty[FLASH_BLOCKS / 8] = {};
    void flashDirty(uint32_t at) { if ((at >> 16) < FLASH_BLOCKS) m_flashDirty[at >> 19] |= uint8_t(1 << ((at >> 16) & 7)); }
    struct I2c {
        bool scl = true, sda = true, sdaOut = true, readMode = false, nack = false;
        int state = 0, bits = 0;
        uint8_t shift = 0, reg = 0, cur = 0;
        uint32_t pos = 0;
    } m_i2c;
    void i2cLines();
    uint8_t i2cByte();
    FILE* m_sdFile = nullptr;
    std::unique_ptr<ChdFile> m_sdChd;
    bool sdPresent() const { return m_sdFile || m_sdChd; }
    uint64_t m_sdSize = 0;
    uint8_t sdRead(uint16_t a);
    void sdWrite(uint16_t a, uint8_t d);
    void sdCommand();
    void sdDma();
    bool sdReadBlock(uint64_t byteAddr);
    uint8_t shCpuRead(uint16_t a);
    void shCpuWrite(uint16_t a, uint8_t d);
    uint8_t shPpuRead(uint32_t a);
    void shPpuWrite(uint32_t a, uint8_t d);
    void shDma();
    void shDrawBackground(uint8_t* lp);
    uint8_t shRand() { uint32_t x = m_sh.rng ? m_sh.rng : 1; x ^= x << 13; x ^= x >> 17; x ^= x << 5; m_sh.rng = x; return uint8_t(x); }
    uint32_t m_inputs = 0;
    uint32_t m_out[256 * 240];

    // ---------------- emulation state (POD, saved as one block) ----------------
    struct State {
        // memory
        uint8_t ram[0x1000];
        uint8_t ram6000[0x2000];
        uint8_t soundram[0x800];
        uint8_t ntram[0x2000];
        uint8_t chrram[0x2000];
        // board 4 (Atari Flashback mini mapper)
        uint8_t afbVram[0x8000];
        uint8_t afbBanksel, afbBankregs[8], afbExtra[4], afbNtMirror, afbRamprot, afbIrqLatch, afbIrqEnable;
        int16_t afbIrqCounter;
        // SoC (nes_vt02_vt03)
        uint8_t r410x[0x10];
        uint8_t r411c, r411d, r4242;
        uint8_t relative[2];
        uint8_t addrLatch8000;
        int32_t timerIrqEnabled, timerRunning, timerVal;
        uint8_t vdmaCtrl, newdma4024;
        int32_t bankaddr[4];
        uint8_t initialE000;
        // SoC (vt3xx)
        uint8_t bank6000, bank6000Enable, r411f;
        uint8_t alu[8];
        uint8_t dir415x, data4152, data4153, dir414x, data414a, data414b;
        uint8_t gpio414x[0x10], gpio415x[0x10], gpio41ex[0x10];
        // controller
        uint8_t latch0, latch1, prevPort0;
        uint8_t plungerOff, plungerCount, pinIn0, plungerHold;   // ABL Pinball
        // ABL Ping Pong: the speech chip on the extended IO port, fed a nibble at a time
        uint8_t ppStrobe, ppNibble, ppHi, ppMode, ppLast, ppRefuse, ppSample, ppFifo[256];
        uint16_t ppHead, ppCount;
        uint32_t ppAcc;
        // CPU timing
        int32_t clockMul;          // 1, or 3 when 411c bit 7 is set
        // ---- PPU ----
        int32_t scanline;
        uint8_t spriteram[0x200];
        uint8_t paletteRam[0x100];
        uint8_t regs[8];
        uint32_t tilePage, spritePage;
        uint8_t backColor;
        int32_t refreshData, refreshLatch;
        uint8_t xFine;
        uint8_t toggle;
        int32_t tilecount;
        uint8_t renderAtHblank;
        int32_t add;
        uint32_t videomemAddr;
        uint8_t dataLatch, bufferedData;
        uint8_t planebuf[16];
        uint8_t videobank0[6], videobank0Extra, videobank1;
        uint8_t extModes, extModes2;
        int32_t readBg4Bg3, whichpixel;
        uint8_t newvid1b, newvid1c, newvid1d, newvid1e;
        uint8_t tilebases[4];
        uint8_t vt3xxPalette[0x400];
        uint16_t dmaVramTarget;
        uint8_t extraSpriteBits;
        uint8_t screenregs204x[0xa], spritehigh2008, ext201f, lightgun2024, lcdc2050;
        int32_t visMinX, visMaxX, visMinY, visMaxY;
        // ---- APU (nes_defs.h apu_t) ----
        struct Square { uint8_t regs[4]; int32_t vbl_length, freq; float phaseacc, env_phase, sweep_phase; uint8_t adder, env_vol, enabled, output; } squ[2];
        struct Triangle { uint8_t regs[4]; int32_t linear_length; uint8_t linear_reload; int32_t vbl_length, write_latency; float phaseacc; uint8_t adder, counter_started, enabled, output; } tri;
        struct Noise { uint8_t regs[4]; uint16_t lfsr; int32_t vbl_length; float phaseacc, env_phase; uint8_t env_vol, enabled, output; } noi;
        struct Dpcm { uint8_t regs[4]; uint32_t address, length; int32_t bits_left; float phaseacc; uint8_t cur_byte, enabled, irq_occurred; int16_t vol; uint8_t output; } dpcm;
        uint8_t stepMode, frameIrqEnabled, frameIrqOccurred;
        int64_t frameTimerAt;      // next APU frame-timer tick (dots), -1 = stopped
        int64_t lineStart;         // dot at which the current scanline began
        int32_t evPhase;           // 0 = hblank pending, 1 = end of line pending
        int64_t nmiAt;             // pending NMI (dots), -1 = none
        // timing
        int64_t dot;               // master time in PPU dots since power-on
        int64_t apuDot;            // APU synced up to here (12 dots per APU sample)
        double resampleAcc;
        double resampleSum;
        int32_t resampleN;
        double dcPrevIn, dcPrevOut;
        // external banking / opcode scrambling
        uint32_t ahigh;
        uint8_t encrypted;
        // ---- sound CPU (VT3xx SPU) ----
        uint8_t spuRam[0x1800];
        uint8_t spuRunning;
        uint16_t spuTimerPeriod;
        uint8_t spuTimerCtrl;
        double spuTimerNext;       // next timer IRQ (sound-CPU cycles), <0 = off
        int64_t spuCycle;          // sound CPU time (4 cycles per dot)
        uint8_t adderAddr[2], adderResult[2], adpcmAddr[2], adpcmResult[2], dac[4];
        int16_t dacOut[2];
        struct SpuRegs { uint16_t pc; uint8_t a, x, y, s, p, databank, irq; } spuRegs;
        // 36pcase GPIO handshake, LCDC NMI and deferred OAM DMA (vt3xx_soc_base_device)
        uint8_t gpioWriteHistory[2], gpioResponse[2], gpioResponsePos, gpioResponseLen;
        uint16_t oamDmaSrc[4], oamDmaDst[4];
        uint8_t oamDmaLen[4], oamDmaCount;
        uint16_t oamDmaNext;
        int64_t lcdcNmiAt, oamDmaAt;
        // vt_menu_protection_device
        uint8_t protCommand, protCommandBits, protState, protLatch, protLateResponse, protLateResponsePos;
        uint16_t protReadPos;
        uint8_t protInData, protInEnable, protInClock;
    } m_s;

    // VT02+: a second sound generator at $4020-$4035, with 8-bit samples played by DMA (nesdev wiki, "VT02+ Sound"; not in MAME)
    struct Apu2 {
        State::Square squ[2];
        State::Triangle tri;
        State::Noise noi;
        uint8_t ctrl;           // $4030: sample address bits 14-15 (inverted), outputs on/off, raw samples
        uint8_t pcm;            // $4031
    } m_apu2;
    bool apu2() const { return m_cfg.soc == 2; }
    void apuChannel(State::Square* squ, State::Triangle& tri, State::Noise& noi, int offset, uint8_t value);

    // ---------------- helpers ----------------
    uint32_t m_bitmapBuf[240 * (256 + 64)];
    uint32_t* pix(int y, int x) { return &m_bitmapBuf[y * (256 + 64) + 32 + x]; }
    uint32_t m_pens[0x200 + 0x1000 * 8];       // NES palette + VT03 HSV palette
    uint32_t m_rgb555[0x8000 * 8];
    uint32_t m_rgb444[0x1000 * 8];
    float m_squareLut[31];
    float m_tndLut[16][16][128];
    uint32_t m_sampsPerSync, m_vblTimes[0x20], m_syncTimes1[0x20], m_syncTimes2[0x80];
    std::vector<int16_t> m_audio;
    int64_t m_cpuDot = 0;          // CPU's position (dots) within the frame loop

    uint8_t progRead(uint32_t addr) const { addr = (addr & (m_cfg.bank412c && m_cfg.bank412c != 0xfe ? 0xffffffu : 0x1ffffffu)) | m_s.ahigh; return m_rom[addr & (m_rom.size() - 1)]; }
    int relative() const { return (m_s.relative[0] + ((m_s.relative[1] & 0x0f) << 8)) * 0x2000; }

    // SoC
    void socReset();
    uint32_t getBanks(uint8_t bnk) const;
    void updateBanks();
    uint16_t decodeNtAddr(uint16_t addr, bool singlePage);
    void w410x(int offset, uint8_t data);
    void scrambled8000w(uint16_t offset, uint8_t data);
    int va17va10(int addr);
    int realVideoAddress(int addr, int readtype);
    uint8_t chrR(int offset);
    uint8_t sprR(int offset);
    void chrW(int offset, uint8_t data);
    uint8_t ntR(int offset) { return m_cfg.plainNes() ? m_s.ntram[afbNt(offset)] : m_s.ntram[decodeNtAddr(offset, true)]; }
    void ntW(int offset, uint8_t data) { m_s.ntram[m_cfg.plainNes() ? afbNt(offset) : decodeNtAddr(offset, false)] = data; }
    // Atari Flashback mini mapper (board 4)
    uint16_t afbNt(int offset) const {
        int t = (offset >> 10) & 3;
        int page = (m_s.afbNtMirror & 1) ? (t >> 1) : (t & 1);
        return uint16_t(page << 10 | (offset & 0x3ff));
    }
    int afbPrgBank(int i) const;
    uint32_t afbChrAddr(int offset) const;
    void afbWrite(uint16_t a, uint8_t d);
    void videoIrq(bool hblank, int scanline, bool vblank, bool blanked);
    void vtDmaW(uint8_t data);
    void vtDmaWInner(uint8_t data);
    void doDma(uint8_t data, bool ntscBug);
    void w4034(uint8_t data);
    void aluW(int offset, uint8_t data);

    // PPU
    void ppuReset();
    void initPalettes();
    uint8_t ppuReadbyte(uint32_t address);
    void ppuWritebyte(uint32_t address, uint8_t data);
    uint8_t vt3xxPaletteR(int offset);
    void vt3xxPaletteW(int offset, uint8_t data);
    uint8_t paletteRead(int offset);
    void paletteWrite(int offset, uint8_t data);
    uint8_t ppuRead(int offset);
    void ppuWrite(int offset, uint8_t data);
    void ppuWriteBase(int offset, uint8_t data);
    void writeSpriteramWithIncrement(uint8_t data);
    void hblankTick();
    void scanlineTick();
    void updateScanline();
    void renderScanline();
    void scanlineIncrementFineY();
    void drawBackground(uint8_t* lp);
    void drawBackgroundBase(uint8_t* lp);
    void drawBackgroundPen();
    void drawBackPen(uint32_t* dst, int backPen);
    void readTilePlaneData(int address, int color);
    void readTilePlaneDataVt03(int address, int color);
    void shiftTilePlaneData(uint8_t& pix);
    void shiftTilePlaneDataVt03(uint8_t& pix);
    void drawTilePixel(uint8_t pix, int color, uint32_t backPen, uint32_t* dest);
    void drawTilePixelInner(uint8_t pen, uint32_t* dest);
    void drawTile(uint8_t* lp, int colorByte, int colorBits, int address, int startX, uint32_t backPen, uint32_t*& dest);
    void drawSprites(uint8_t* lp);
    void drawSpritesBase(uint8_t* lp);
    void drawSpritesStandardRes(uint8_t* lp);
    void drawSpritesHighRes(uint8_t* lp);
    void readSpritePlaneData(int address);
    void makeSpritePixelData(uint8_t& pixelData, bool flipx);
    void drawSpritePixel(int xpos, int color, int pixel, uint8_t pixelData);
    void drawSpritePixelLow(int pixelData, int pixel, int xpos, int color, int spriteIndex, uint8_t* lp);
    void drawSpritePixelHigh(int pixelData, int pixel, int xpos, int color, int spriteIndex, uint8_t* lp);
    uint32_t getPenValue(int pixelData, int bpp, int pal);
    uint32_t apply_grayscale_and_emphasis(uint8_t color);
    uint32_t recalc8x8x4(int address, int va34);
    uint32_t recalc8x8x8(int address, int va34);
    uint32_t recalc16x16x8(int address, int va34);
    void lcdcRegsW(int offset, uint8_t data);
    uint8_t onespaceRel(uint32_t offset) { return progRead(relative() + offset); }

    // sound CPU
public:
    uint8_t spuRead(uint16_t a);
    void spuWrite(uint16_t a, uint8_t d);
    uint8_t spuExtRead(uint32_t a) { return progRead(relative() + a); }
private:
    void spuControl(uint8_t data);
    void spuRun();
    void spuTimerUpdate();
    void setEncryption(bool on) { m_s.encrypted = on; m_cpu.setOpcodeTable(on ? m_cryptTable : nullptr); }

    // APU
    void apuInit();
    void apuReset();
    void apuWrite(int offset, uint8_t value);
    uint8_t apuStatus();
    void apuSync();
    void streamWrite(uint16_t a, uint8_t d);
    float streamMix();
    struct Stream { uint32_t at, acc; int32_t pred, low, high, before; uint32_t count, quiet; uint8_t index, volume, on, nibble; };
    Stream m_str[2] {};
    uint8_t m_strAddr[3] {}, m_strRate = 12;
    void ppByte(uint8_t b);
    static constexpr int PP_FIFO_FULL = 64;
    static constexpr uint32_t PP_RATE = 12000;
    void apuSyncTo(int64_t now);
    void apuSample();
    void apuSquare(State::Square* chan);
    void apuTriangle(State::Triangle* chan);
    void apuNoise(State::Noise* chan);
    void apuDpcm(State::Dpcm* chan);
    void dpcmReset(State::Dpcm* chan);

    // timing: the CPU runs instruction by instruction; scanline events fire at
    // their exact dot, also in the middle of an instruction when a bus access
    // happens later than the event (as MAME's cycle-resumable 6502 does)
    int64_t m_instStart = 0;
    int m_access = 0;
    bool m_inInst = false;
    bool m_frameDone = false;
    int64_t nextEventDot() const;
    void fireEvent();
    void catchUp() {
        if (!m_inInst) return;
        int64_t t = m_instStart + (int64_t)m_access * (3 / m_s.clockMul);
        m_access++;
        while (nextEventDot() <= t) fireEvent();
    }
};
