// PocketPlug - GeneralPlus GPL32600 (ARM926) TV / handheld games: Millennium Arcade Genius
// SPDX-License-Identifier: GPL-3.0-or-later
//
// The NAND's own boot loader copies the application ("APP" area after the second GPNandTag2
// header) to SDRAM 0 and jumps there; this core does that copy itself and runs the
// application on DidjDroid's ARM926 interpreter. The SoC is undocumented; everything here was
// worked out from what the application does with it:
//   0xc0000000 GPIO ports (n*0x20: input, output, direction)   0xc0020000 timers (375 kHz)
//   0xc0030000 time bases                                       0xc0040000 RTC (periodic tick)
//   0xc00a0000 SD controller (no card)                          0xc00c0000 SAR ADC (battery)
//   0xd0100000 interrupt controller (vector n = mask bit 32-n)   0xd0300000 4-channel DMA
//   0xd0500000 PPU (gpl32_ppu.cpp)                              0xd0900000 NAND controller
//   0xd0400000 SPU (gpl32_spu.cpp)
// Not done yet: the camera, the motion sensor and saving to NAND. (This model has no touch
// screen: the touch driver in the firmware is never called.)

#pragma once
#include "../../core_api.h"
#include "arm926.h"
#include "gpl32_spu.h"
#include <map>
#include <unordered_map>
#include <vector>

class GplCore : public Core, public didj::Bus {
public:
    GplCore();
    ~GplCore() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_fb.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_keys = pressed; }
    // the Fairilu camera's touch panel (stick 2: the finger's place on the picture, 0-1, while input bit 9 is on): nine pads, two at once between them
    float m_touchX = 0.5f, m_touchY = 0.5f;
    uint32_t touchPads() const {
        if (!(m_keys & 0x200)) return 0;
        static const uint8_t PADS[5] = { 4, 6, 2, 3, 1 };       // from the left or the top, as columns 2 to 0
        auto five = [](float v) { return v < 0 ? 0 : v >= 1 ? 4 : int(v * 5); };
        const int c = PADS[five(m_touchX)], r = PADS[five(m_touchY)];
        uint32_t p = 0;
        for (int i = 0; i < 3; i++) if (c >> i & 1) p |= uint32_t(r) << (i * 3);
        return p;
    }
    void setAnalog(int stick, float x, float y) override {
        // GP327902 camera: the phone's own tilt (accelerometer, in g) for the toy's tilt sensor, X / Y on
        // stick 7 and Z on stick 6
        if (m_gpnv && stick == 2) { m_touchX = x; m_touchY = y; return; }
        if (m_gpnv) { if (stick == 7) { m_tiltX = x; m_tiltY = y; } else if (stick == 6) m_tiltZ = x; return; }
        if (stick == 0) { m_mouseVx = x; m_mouseVy = y; }
        else if (stick == 9) {
            if (m_quad) { m_mouseAccX += x * 1.0f; m_mouseAccY += y * 1.0f; }   // quadrature counts
            else { m_mouseAccX -= x * 3.0f; m_mouseAccY += y * 4.5f; }
        }   // relative moves in screen pixels (the sensor's X runs right to left)
    }
    // the SPI laptops' keyboard matrix: code = row * 32 + column (row 0-7, column = port 1 bit)
    void keyEvent(int code, bool down) override {
        if (code < 0 || code >= 256) return;
        uint32_t b = 1u << (code & 31);
        m_kbd[code >> 5] = down ? (m_kbd[code >> 5] | b) : (m_kbd[code >> 5] & ~b);
    }
    // "ram": main memory (the first 2 MB on the GP327902 cameras, 8 MB otherwise), for achievements
    void memory(std::vector<MemRegion>& out) override { out.push_back({"ram", m_ram.data(), m_gpnv ? 0x200000u : 0x800000u}); }
    bool saveState(std::vector<uint8_t>&) override { return false; }
    bool loadState(const std::vector<uint8_t>&) override { return false; }

    // didj::Bus
    uint8_t* page_ptr(uint32_t pa) override;
    uint32_t read32(uint32_t pa) override;
    uint16_t read16(uint32_t pa) override { return uint16_t(read32(pa & ~3u) >> ((pa & 2) * 8)); }
    uint8_t read8(uint32_t pa) override { return uint8_t(read32(pa & ~3u) >> ((pa & 3) * 8)); }
    void write32(uint32_t pa, uint32_t v) override;
    void write16(uint32_t pa, uint16_t v) override;
    void write8(uint32_t pa, uint8_t v) override;

    int W = 320, H = 240;                // the LCD: 320 x 240 (Arcade Genius), 480 x 272 (the SPI laptops)
    static constexpr uint32_t RAM_SIZE = 0x4000000;

    // debugging (headless)
    std::map<uint32_t, uint32_t> ioReads, ioWrites;

private:
    void debugDump();
    uint32_t ioRead(uint32_t pa);
    void ioWrite(uint32_t pa, uint32_t v, uint32_t mask);

    void nandCommand(uint8_t cmd);
    // interrupts: m_irqRaw uses the controller's mask-bit numbering (vector n = bit 32-n)
    void setIrq(int vector, bool on);
    void updateIrq();
    void updateTimerIrqs();
    void syncPeripherals();
    bool inWaitLoop(uint32_t pc);
    std::unordered_map<uint32_t, std::pair<uint32_t, bool>> m_waitLoops;
    uint64_t m_lastSync = 0;
    uint32_t pendingVector();
    void tickPeripherals(uint64_t cycles);
    uint32_t m_irqRaw = 0;
    bool m_irqOut = false;
    uint64_t m_tbAcc = 0, m_tmAcc = 0, m_rtcAcc = 0, m_tmAccFast = 0;
    void nandDma();
    void dmaRun(int ch);
    void ppuIrq();
    uint32_t gpioRead(int port);
    GplSpu m_spu;
    std::vector<uint32_t> m_ppuRam = std::vector<uint32_t>(0x4000);   // 0xd0500000-0xd050ffff, one 32-bit slot per entry
    uint32_t m_lastWatch = 0xdeadbeef;
    uint32_t m_adc[8] = { 0x200, 0x200, 0x200, 0x3ff, 0x200, 0x200, 0x200, 0x200 };   // channel 3: battery
    // Pins pulled low from outside: 0x52 (no USB power). The keypad lines are added from the
    // pressed buttons in gpioRead.
    uint32_t m_gpioLow[8] = { 0, 0, 0, 0, 0, 1u << 2, 0, 0 };
    // External pull-ups: MENU (0x75), VOL+ (0x42) and VOL- (0x43) buttons pull their pin low.
    uint32_t m_gpioPull[8] = { 0, 0, 0, 0, 0xcu, 0, 0, 1u << 5 };
    uint32_t keypadLines(int port) const;
    void ppuRender();
    void ppuDrawLayer(int layer);
    void ppuDrawSprites(int depth);
    void ppuIndexed(uint32_t& dst, uint32_t index);
    const uint8_t* ramPtr(uint32_t addr, uint32_t len) const;
    std::vector<uint8_t> m_nand;
    bool m_gpnv = false;           // GP327902 camera toys: "GPNV" SPI flash, boot loader at 0x800 -> 0x1f8000
    std::vector<uint8_t> m_spi;          // GPL32612 SPI-boot units: the serial flash ("GPspispi" header)
    // SPI master at 0xc0080000 (+8 TX, +0x10 RX, +0xc status: RX count in bits 0-2) talking to the
    // flash, whose chip select is GPIO port 5 bit 1 (low = selected)
    std::vector<uint8_t> m_spiCmd;
    std::vector<uint8_t> m_spiRx;
    uint32_t m_spiAddr = 0;
    bool m_spiCs = false;
    int m_spiRxDma = -1;
    // the SPI laptops' audio: two DAC channels at 0xc00d0000 / 0xc00d0020 fed sample by sample from a FIFO
    // (+0 control: bit 15 half-empty flag, write 1 to clear; bit 14 its interrupt (vectors 31 / 30);
    //  +4 sample in; +8 bit 15 FIFO full)
    std::vector<int16_t> m_dacFifo[2];
    int16_t m_dacCur[2] = {};
    uint64_t m_dacAcc[2] = {}, m_dacOutAcc = 0;
    std::vector<int16_t> m_dacOut;
    // GP327902: a DMA channel feeding a DAC FIFO moves one sample whenever the FIFO has room
    struct DacDma { int ch = -1; uint32_t src = 0, left = 0; int unit = 2; bool srcFixed = false, next = false; } m_dacDma[2];
    void dacDmaFill(int k);
    void dacTick(int ch);
    void dacIrq();
    // the laptops' optical mouse sensor (PixArt PAN3101-style): SCLK on pin 0x59, SDIO on pin 0x58
    // (port 5 bits 9 / 8); register 0 is the product id 0x30, 2 motion, 3 / 4 the X / Y deltas
    // later laptops: a quadrature mouse (X on pins 0x55/0x2a, Y on 0x58/0x59) sampled by a timer
    bool m_quad = false;
    int m_quadPhase[2] = { 0, 0 };
    uint64_t m_quadAcc = 0;
    // GP327902 camera: an SC7A20 accelerometer (LIS3DH-style registers) on bit-banged I2C, SDA = GPIO 0x26,
    // SCL = GPIO 0x27 (port 2 bits 6 / 7), device address 0x32
    // ... and the camera's image sensor on a second bit-banged bus: SDA = GPIO 0x68, SCL = 0x67 (port 6
    // bits 8 / 7), device address 0x80, chip ID 0xba in register 0xf0
    struct I2cDev {
        uint8_t addr = 0;                   // 8-bit write address
        uint8_t scl = 1, sda = 1;           // the lines as last seen
        uint8_t state = 0;                  // 0 idle, 1 address, 2 register, 3 write data, 4 read data
        uint8_t shift = 0, nbits = 0, reg = 0, out = 1, ack = 0, rd = 0, sending = 0;
        uint8_t regs[256] = {};
    } m_i2c, m_sccb;
    // gravity on the accelerometer's axes, in g. On the Chiikawa camera the chip's X runs up the toy and
    // its Y across it (+Y = tipped to the left, as the tilt games read it); it rests held upright
    float m_tiltX = 1, m_tiltY = 0, m_tiltZ = 0;
    // GP327902 camera: a Sitronix ST7735S 128x128 panel on the 8080 bus (D050016C byte, D0500140 strobe)
    struct St7735 {
        uint8_t data = 0, cmd = 0, nargs = 0, args[16] = {}, madctl = 0, hi = 0, half = 0;
        uint16_t xs = 0, xe = 127, ys = 0, ye = 127, x = 0, y = 0; uint32_t npx = 0;
        uint16_t ram[162 * 132] = {};
    } m_lcd;
    void lcdByte(uint8_t b, bool data);
    bool m_lcdLog = false;
    bool m_spiWel = false, m_flashDirty = false;
    // GP327902 RTC macro (C0090000: start, +4 busy, +8 (reg << 3) | write, +C write data, +10 read data):
    // 0-2 seconds / minutes / hours, 3-4 a 12-bit day count, 5-7 the alarm, 8 control, 9 interrupt status
    // (write 1 to clear), 10 interrupt enable; vector 3
    uint8_t m_rtc[16] = {};
    uint64_t m_rtcSecAcc = 0;
    // GP327902 camera: the GalaxyCore GC6133 streams frames into SPI0 (slave mode, control bit 8) as
    // FF FF FF 01 +4 (frame start), per line FF FF FF 40 +2 then width x 2 bytes, FF FF FF 00 (frame end);
    // 240 x 320, two bytes a pixel
    static constexpr int CAM_W = 240, CAM_H = 240;
    std::vector<uint16_t> m_camImg;      // the latest picture (RGB565), empty: colour bars
    std::vector<uint8_t> m_camStream;    // the frame being sent
    size_t m_camPos = 0;
    uint32_t m_camFrames = 0;
    int m_camDma = -1;                   // a receive DMA waiting for the sensor's bytes
    int64_t m_camDmaLeft = 0;
    uint32_t m_camDst = 0;        // where the chunk being received goes (latched when it starts)
    void camBuild();
    uint8_t camByte();
    bool m_camOn = false;         // the sensor is sending (page 2 register 01 = 3, pads on in f1)
    void camSensorWrite(uint8_t reg, uint8_t v);
    void camDmaDone();
    void scalerRun();
    static uint32_t camRate() { static uint32_t r = getenv("GPLCAMRATE") ? uint32_t(atoi(getenv("GPLCAMRATE"))) : 2400000u; return r; }
    void cameraFrame(const uint32_t* argb, int w, int h) override;
    int64_t m_pendingWall = 0;
    void rtcMacro();
    void rtcSecond();
    void setWallClock(int64_t localSeconds) override;
    void spiEnd();
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    uint64_t m_cpuHz = 200000000;
    uint32_t m_lcdCtrl = 0;
    void lcdShow();
    void i2cLines();
    void i2cBus(I2cDev& c, uint8_t mSda, uint8_t scl);
    uint8_t i2cRead(I2cDev& c);
    void i2cWrite(I2cDev& c, uint8_t v);
    uint8_t i2cReadReg(uint8_t r);
    struct Mouse { uint8_t sclk = 0, shift = 0, nbits = 0, addr = 0, reply = 0, phase = 0, sdo = 1; } m_mouse;
    int8_t m_dx = 0, m_dy = 0;
    float m_mouseVx = 0, m_mouseVy = 0, m_mouseAccX = 0, m_mouseAccY = 0;
    void mouseGpio(uint32_t out, uint32_t dir);
    uint8_t mouseReg(uint8_t r);
    bool adcAuto() const;
    void adcFifoIrq();                 // a DMA channel waiting to receive from the SPI FIFO
    uint8_t spiXfer(uint8_t tx);
    // NAND controller (0xd0900000)
    std::vector<uint8_t> m_nbuf = std::vector<uint8_t>(2112, 0xff);
    std::vector<uint8_t> m_nid;
    uint32_t m_nptr = 0, m_ncol = 0, m_nrow = 0;
    uint8_t m_ncmd = 0;
    bool m_nstatus = false;
    std::vector<uint8_t> m_app;
    std::vector<uint8_t> m_ram;
    std::vector<uint8_t> m_sram = std::vector<uint8_t>(0x100000);   // internal SRAM at 0xf8000000
    std::vector<uint32_t> m_fb;
    std::map<uint32_t, uint32_t> m_regs;
    didj::ARM926* m_cpu = nullptr;
    uint32_t m_keys = 0;
    uint32_t m_kbd[8] = {};
    uint64_t m_frame = 0;
    size_t m_audioPending = 0;
};
