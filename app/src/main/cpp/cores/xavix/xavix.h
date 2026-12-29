// PocketPlug - SSD XaviX (SSD 98 PA7351) plug-and-play TV games
// SPDX-License-Identifier: BSD-3-Clause
//
// Port of MAME's tvgames/xavix*.cpp (David Haywood, ramacat) and the XaviX CPU
// (cpu/m6502/xavix.cpp, oxavix.lst, David Haywood), BSD-3-Clause.
//
// The XaviX is a 6502 with a 24-bit bus: a code bank (zero page $FE) picks the
// 64 KB bank opcodes come from, a data bank ($FF) the one data at $8000-$FFFF
// is read from; $0000-$7FFF is always the "low bus" (16 KB RAM and the
// on-chip registers). CALLF / RETF / interrupts save the code bank on a
// private stack. Video is two tilemaps and 256 sprites ("fragments") drawn
// from ROM in 1-8 bpp with a hue / saturation / lightness palette; sound is
// 16 wavetable voices with envelopes.
//
// Inputs: bits 0-7 = IN0 (Keroro's four pads are bits 0-3), bits 8-15 = IN1.
#pragma once
#include "../../core_api.h"
#include <vector>
#include <cstring>
#include "xavix_sound.h"
#include "xavix_piano.h"
#include "xavix_mascot.h"
#include <memory>

class XavixCore : public Core {
public:
    struct Config {
        std::string romName;
        uint32_t romSize = 0x400000;
        int cpu = 0;              // 0 = XaviX (SSD 97/98), 1 = SSD 2000 / 2002 (extra opcodes, bank on the main stack)
        int i2cSize = 0;          // 24Cxx EEPROM on IO1 (SDA bit 3, SCL bit 4): 0x100 / 0x200 / 0x400, 0 = none
        int i2cPage = 16;
        int sdaBit = 3, sclBit = 4;   // IO1 pins of the EEPROM
        bool lotrIo = false;      // IN1 bits 1-2 read random (MAME xavix_i2c_lotr_state)
        bool drumSerial = false;   // drum unit: hits arrive as serial bytes on IN1 bit 0 (IO event 0 + timer sampling)
        bool foodSensor = false;   // Bistro Kids' chopping board: input bits 16-19 pick the food (1-9), read as a pulse train on IN1 bit 1
        int camBlobs = 2;
        bool camBall = false;     // a ball rolled past the camera (Excite Bowling): a flick rolls on after the finger lifts
        bool camPointer = false;  // the finger's place on the picture is where the game puts its cursor (Dragon Quest)
        bool camBar = false;       // two hands: one shape (a bar) when held together, two spots apart          // reflective stickers in view: two gloves / hands, or one sword
        bool camera = false;      // Bandai "Taikan" camera: 32x31 infrared image on ADC channel 0, clocked on IN1 bits 1-2;
                                  // IO1 bit 5 lights the LEDs, so reflective stickers show up in the difference

        bool cardScanner = false;  // Duel Station: a 32x32 sensor over a card slot, set up over IO0, running on its own clock
        bool camOnEx = false;     // camera clock on EX1 bit 2 and LED on EX out 1 bit 5 (PreCure) instead of IN1 / IO1
        bool superXavix = false;  // SSD 2002: twice the clock, extended I/O ports, extra video registers
        uint8_t in1Default = 0;   // IN1 bits held high (MAME DIP defaults)
        bool ekara = false;       // e-kara microphone: a cartridge slot below $600000, the microphone on ADC channel 0,
                                  // and buttons and a two-digit display on one matrix over IO0 / IO1 (inputs 0-9 = MAME's EXTRA0 / EXTRA1)
        bool bow = false;         // evio violin: two bows on IN1 bits 0-3 (setAnalog 0 / 1 or inputs 16-19 draw them left and right), vibrato buttons
                                  // (inputs 20 / 21) on ADC channels 0 and 1, a cartridge slot like the e-kara's, one digit on the IO0 pins
        bool slowTimer = false;   // the timer at its measured rate (2^(n+2) clocks a count) with a flag that writing 1 clears; the older entries were tuned without
        bool irMotion = false;    // two infra-red motion controllers (hammer and wristband): inputs 16 / 17 swing or punch, 18 / 19 guard;
                                  // reports of eight bits arrive on IN1 bit 0 after I/O event 0
        int irKind = 0;           // 0 the hammer and wristband; 1 boxing gloves: 16 / 17 left and right punch, 18 / 19 guards;
                                  // 2 rackets: 16 / 17 hard swings of players 1 and 2, 18 / 19 their buttons, 20 / 21 soft swings;
                                  // 5 Tennis x Fitness: 16 / 17 the first racket's buttons, 18-20 its swing, gentle to hard; 21-25 the second's
                                  // 4 a bare flash for every swing of the bat (16)
                                  // 3 ball and bat: 16-19 the ball's four keys, 20-22 a soft, medium and hard throw, 23 swing, 24 bunt
        int irBit = 0xe5 * 32 * 2;   // clocks a bit
        bool reel = false;        // a fishing rod: input 16 winds the reel, 17 winds it slowly (IN0 bit 2 turns over), 18 / 19 a gentle and a hard swing (ADC channel 0)
        bool cardSwipe = false;   // Excite Stage: two pads on a matrix over IO1 bits 0-1, and a slot whose stripes arrive as I/O event 2 (option 1 = card + 1)
        bool cardCode = false;    // Hello Kitty's card reader: a code of eight bits as I/O event 3 (option 1 = the card's number, 1-172)
        int keyboard = 0;         // 1 Mail Cot: nine rows on the bus at $600000, 2 Hello Kitty's sheet of keys between the lines of IO0 and IO1;
                                  // the key held down is the number in input bits 24-30 (row * 8 + bit + 1), and bit 16 shift
        int dial = -1;            // a turning control counted at this one of the four counters; inputs 16 / 17 (or the analog stick's x) turn it
        int dialStep = 4;         // counts for a click
        bool dialSpins = false;   // a crank that keeps turning while held (18 fast) instead of a dial with clicks
        bool camMirror = false; bool camSwing = false;    // a golf club swung over the camera: inputs 16-18 a gentle, middling and hard swing
        std::string romName2;     // a second chip and its place
        uint32_t romAt2 = 0;
        bool lightGuns = false;   // one or two light guns: places at $6FFC and $7B18, an I/O event each per field
        bool voices = false;      // microphones on ADC channels 0 and 1; inputs 16 / 17 stand in for a shout
        int backupRam = 0;        // battery-backed bytes at the end of the work RAM
        bool padAdc = false;      // Quiz Kettieban: inputs 16-19 are the fourth player's pads, on ADC channels 0, 6, 1 and 4
        int balls = 0;            // trackballs on the four counters: 1 = two of them (setAnalog 0 / 1 or inputs 16-23), 2 = a mouse on counters 2 and 3
        bool camTimed = false;    // the camera runs on its own clock, started by commands over IO0, and reports each picture's end as I/O event 1
        bool exPad = false;       // the unit's keys (inputs 0-7) on EX2
        bool piano = false;       // Piano PC: typing keys, two hand controls, a clock and a piano on EX0 / EX1, a 24C64 on EX2, a mouse;
                                  // inputs 0-23 are the piano from F3 up, bits 24-30 a key (1-64), a hand control's switch (65-74) or the mouse's (75), bit 31 shift
        bool secondMat = false;                     // option 0 plugs a second dance mat in (IN1 bit 1)
        uint8_t exDefault[3] = { 0, 0, 0 };   // SSD 2002 extended inputs EX0-EX2
    };
    explicit XavixCore(const Config& c) : m_cfg(c) { if (c.piano) { m_piano = std::make_unique<XavixPiano>(); std::memset(static_cast<void*>(m_piano.get()), 0, sizeof(XavixPiano)); std::memset(m_piano->mem, 0xff, sizeof(m_piano->mem)); } if (c.keyboard == 1) { m_mascot = std::make_unique<XavixMascot>(); m_mascot->scl = 0; m_mascot->sda = 1; m_mascot->plug(0); } if (c.balls) m_ax[0] = m_ay[0] = m_ax[1] = m_ay[1] = 0; }

    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_out; }
    int frameWidth() const override { return m_cfg.superXavix ? 512 : 256; }
    int frameHeight() const override { return 224; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 48000; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_inputs = pressed; }
    void setOption(int id, int value) override { if (id == 0 && m_cfg.secondMat) m_mat2 = value != 0; if (id == 1 && m_cfg.cardScanner) m_card = value; if (id == 1 && m_cfg.cardSwipe) swipe(value - 1); if (id == 1 && m_cfg.cardCode) swipe(value); if (id == 2) m_mascotNext = value; }   // the Family Mat's second mat, plugged in
    // the memory chip as a file
    bool mediaInsert(int slot, const std::string& path, std::string& error) override;
    bool mediaSave(int slot, const std::string& path) override;
    void mediaEject(int slot) override { if (slot == 1 && m_mascot) m_mascot->plug(0); }
    void micInput(const int16_t* mono, size_t n, int rate) override;
    // e-kara: the two digits on the microphone, segments A-G (left in bits 0-6, right in bits 8-14)
    int mediaActivity() override { return m_cfg.bow ? m_bow.digit : m_ek.digits[0] | m_ek.digits[1] << 8; }
    void setAnalog(int stick, float x, float y) override { if (stick >= 0 && stick < 2) { m_ax[stick] = x; m_ay[stick] = y; m_analogSet = true; } }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }

    // ---- CPU ----
    struct Cpu {
        uint16_t pc;
        uint8_t a, x, y, s, p;
        uint8_t codebank, databank;
        uint8_t sstack[256];
        uint8_t sstackpos;
        uint8_t irqLine, nmiLine, nmiPending;
        uint8_t j, k, l, m;      // SSD 2000 extra registers
        uint32_t pa, pb;         // SSD 2000 24-bit pointers
    };
    // 24Cxx serial EEPROM (MAME i2cmem)
    struct I2c {
        uint8_t data[0x800];
        uint8_t page[16];
        uint8_t scl, sdaw, sdar, state, bits, shift, devsel, addresshigh;
        int byteaddr, pageOffset, pageWritten;
    };

private:
    int cpuStep();
    void cpuInterrupt(bool nmi, bool brk);
    uint8_t fetch(uint16_t pc);
    uint8_t rdZ(uint8_t a);
    void wrZ(uint8_t a, uint8_t d);
    uint8_t rdD(uint16_t a);
    void wrD(uint16_t a, uint8_t d);
    uint8_t readFull(uint8_t bank, uint16_t a);
    void writeFull(uint8_t bank, uint16_t a, uint8_t d);
    void adc(uint8_t v);
    void sbc(uint8_t v);
    void cmp(uint8_t r, uint8_t v);
    void setNZ(uint8_t v) { m_cpu.p = (m_cpu.p & ~0x82) | (v & 0x80) | (v ? 0 : 0x02); }
    void push(uint8_t v) { lowWrite(0x100 | m_cpu.s, v); m_cpu.s--; }
    uint8_t pop() { m_cpu.s++; return lowRead(0x100 | m_cpu.s); }
    void pushBank(uint8_t b) { if (m_cfg.cpu) push(b); else m_cpu.sstack[m_cpu.sstackpos--] = b; }
    uint8_t popBank() { return m_cfg.cpu ? pop() : m_cpu.sstack[++m_cpu.sstackpos]; }
    bool step2000(uint8_t op, int& cyc);
    void i2cSda(int st);
    void i2cScl(int st);
    void io1Lines();

    // ---- low bus ($0000-$7FFF) ----
    uint8_t lowRead(uint16_t a);
    void lowWrite(uint16_t a, uint8_t d);
    uint8_t rom(uint32_t a) const { return m_cartLen && (a & 0x7fffff) < 0x600000 ? m_cartData[a & (m_cartLen - 1)] : m_rom[a & (m_romLen - 1)]; }
    uint8_t lowBypass(uint16_t a);
    uint8_t readBypass(uint32_t a);
    uint8_t txarray(uint16_t o) const;

    void updateIrqs();
    void romDma(uint8_t data);
    void spriteDma(uint8_t data);
    void spriteramWrite(uint16_t o, uint8_t d);
    void spriteramHighX(uint16_t o, uint8_t d);
    void videoCtrlWrite(uint8_t data);
    void timerControlWrite(uint8_t data);
    void timerStart();
    void timerDone();
    void soundIrqStatusWrite(uint8_t data);
    void advance(int cycles);
    void refreshSoundIrq();
    void reprogramSoundTimer(int i);
    void soundTimerDone(int i);
    void posIrq();
    uint8_t ioRead(int port);
    void mathDo(bool mulShf);

    // ---- video ----
    void updatePen(int pen);
    void renderUpTo(int line);
    void renderLine(int line);
    void drawTilemapLine(int which, int line);
    void drawSpritesLine(int line);
    void drawTileLine(int tile, int bpp, int xpos, int ypos, int drawheight, int drawwidth, int flipx, int flipy, int pal, int zval, int line, int half);
    int pixelLayout(int& flipx, int& flipy) const;
    void drawBitmapLine(int line);
    void sxPalWrite(int reg, uint8_t d);
    uint8_t sxPalRead(int reg);
    uint32_t extSegment(int i) const { const uint8_t* e = &m_s.sxRam[0x40 + i * 4]; return e[0] | (e[1] << 8) | (e[2] << 16) | (uint32_t(e[3]) << 24); }
    void decodeInlineHeader(int& flipx, int& flipy, int& test, int& pal);
    uint8_t nextBit();
    uint8_t nextByte();

    // ---- sound ----
    void soundSync();
    static uint8_t sndRegs(void* c, uint32_t a);
    static void sndRegsW(void* c, uint32_t a, uint8_t d);
    static uint8_t sndSamples(void* c, uint32_t a);

    Config m_cfg;
    std::vector<uint8_t> m_romData;
    const uint8_t* m_rom = nullptr;
    uint32_t m_romLen = 1;
    std::vector<uint8_t> m_cartData;
    uint32_t m_cartLen = 0;
    struct Ekara { uint8_t select, pending, digits[2]; } m_ek = {};
    struct Bow { int64_t at; int32_t left[2]; uint8_t phase[2], digit, pad[5]; } m_bow = {};
    void bowTo(int64_t t);
    void bowFrame();
    struct Ir { int32_t left; uint8_t phase, level, bits, report; uint32_t shift, code[2]; } m_ir = {};   // phase 0 idle, 1 waiting, 2 sending, 3 between reports
    void irFrame();
    void irTick();
    struct Rod { uint8_t phase, wait, swing; uint8_t pad; } m_rod = {};
    struct Swipe { int32_t left; uint32_t pattern; uint8_t count, index, pad[2]; } m_swipe = {};
    struct Eye { int32_t left; uint8_t bus, control, status, pixel, row, column, running, led; } m_eye = {};
    void eyeSetup();
    void eyeControl();
    void eyeTick();
    uint8_t m_ball[4] = {};
    void rollBalls();
    std::unique_ptr<XavixPiano> m_piano;
    std::unique_ptr<XavixMascot> m_mascot;     // the mail computer's, always there; "who" says whether one is plugged in
    int m_mascotNext = 0;
    void pianoLines();
    uint32_t m_swung = 0;
    struct Dial { uint8_t count, held, wait; int8_t swing; } m_dial = {};
    void dialFrame();
    void swingClub();
    uint16_t keySheet() const;
    uint8_t busKeys() const;
    bool keysAt(uint32_t a) const { return m_cfg.keyboard == 1 && (a & 0x7fffff) >= 0x600000; }
    void swipeTick();
    void swipe(int card);
    void ioEvent(int n);
    void ekaraIo0();
    void ekaraIo1();
    uint8_t micSample() const;
    std::vector<int16_t> m_mic;    // the phone's sound still to be heard, at m_micRate
    int m_micRate = 44100;
    double m_micPos = 0;           // where this frame starts in it
    int64_t m_micCycle = 0;        // and the CPU cycle it started on
    uint32_t m_inputs = 0;
    bool m_mat2 = false;
    uint32_t m_out[512 * 224];
    uint32_t m_pens[512];
    uint16_t m_z[512];
    int m_rendered = -1;     // last screen line drawn this frame
    int m_vpos = 0;
    uint32_t m_tmpAddr = 0;
    int m_tmpBit = 0;
    uint8_t m_bit = 0;
    std::vector<int16_t> m_audio;

    Cpu m_cpu;
    XavixSound m_snd;
    bool m_eepromInit = false;
    float m_ax[2] = { -0.45f, 0.45f }, m_ay[2] = { 0.1f, 0.1f };
    float m_bx[2] = { -0.45f, 0.45f }, m_by[2] = { 0.1f, 0.1f };   // where the stickers are now, chasing m_ax / m_ay
    void swordCuts();
    float m_ballVx = 0, m_ballVy = 0;    // how fast the ball was going when the finger let go
    int m_ballT = 0;
    void rollBall();
    int m_cutT = -1; uint32_t m_cutKeys = 0, m_cutWas = 0;         // the cut a button started
    float m_reach[2] = { 0, 0 };   // how far each glove has travelled into a punch, 0..1
    bool m_analogSet = false;
    uint8_t cameraPixel(int row, int col, bool led);
    uint8_t cameraClock();
    void drumFrame();
    void drumKick();
    uint8_t foodSense();
    // Duel Station's card scanner (MAME tvgames/xavix_io_duelmast_scanner.cpp and xavix_io_image_sensor.cpp,
    // MagikalUnicorn): option 1 is the card in the slot (0 = none, the white cover with its four marks); its
    // picture is made from the ROM's own recognition data
    struct Scan {
        uint8_t image[32 * 32];
        uint8_t setupBus, control, regSel, regData, status, pixel, row, column, running;
        uint8_t pad[7];
        int64_t next;            // CPU cycle of the next step
        uint8_t ram[0x8000];     // at 40:8000
    } m_scan = {};
    int m_card = 0;
    void scanSetup();
    void scanControl();
    void scanTo(int64_t cycle);
    void scanCapture();
    size_t scanSize() const { return m_cfg.bow ? sizeof(m_bow) : m_cfg.cardScanner ? sizeof(m_scan) : m_cfg.ekara ? sizeof(m_ek) : m_cfg.irMotion ? sizeof(m_ir) : m_cfg.reel ? sizeof(m_rod) : m_cfg.cardSwipe || m_cfg.cardCode ? sizeof(m_swipe) : m_cfg.dial >= 0 || m_cfg.camSwing ? sizeof(m_dial) + (m_cfg.camTimed ? sizeof(m_eye) : 0) : m_cfg.balls ? sizeof(m_ball) + (m_piano ? sizeof(XavixPiano) : 0) : m_mascot ? sizeof(XavixMascot) : 0; }
    bool m_foodExcite = false;      // the board's drive line (IO1 bit 0) and when it was last let go; a read lasts well under a frame
    int64_t m_foodStart = -1;
    int64_t m_cycle = 0;       // CPU cycles run (for sound sync)

    struct State {
        uint8_t ram[0x4000];
        uint8_t sprite[0x800];
        uint8_t palSh[0x100], palL[0x100];
        uint8_t segment[0x20];
        uint8_t soundRam[0x180];
        uint8_t tmap1[8], tmap2[8];
        uint8_t spritereg;
        uint8_t sfDma1[2], sfDma2[2];
        uint8_t arenaStart, arenaEnd, arenaControl;
        uint8_t colmixSh, colmixL, colmixCtrl;
        uint8_t videoCtrl, posirqX, posirqY;
        uint8_t txarray[3];
        uint8_t dmaSrc[3], dmaDst[2], dmaLen[2];
        uint8_t extbus[3];
        uint8_t io0Data, io1Data, io0Dir, io1Dir;
        uint8_t ioeventEnable, ioeventActive;
        uint8_t serByte, serLine, serQueue[4], serQLen; int8_t serIdx;   // drum unit serial transmitter
        uint8_t timerControl, timerBase, timerFreq, timerCur;
        int64_t timerLeft;          // cycles until the next count (-1 = stopped)
        uint8_t mpr, mpd, mad, sgnMpd, sgnMpr, mult[2];
        uint8_t adcControl, adcLatch;
        uint8_t vectorEnable, nmiLo, nmiHi, irqLo, irqHi;
        uint8_t irqSource;
        // sound
        uint8_t soundStartStop[2];
        uint8_t soundRegbase, cyclerate, tp[4], soundIrqStatus;
        int64_t soundTimerLeft[4], soundTimerPeriod[4];   // in 1/2^16 CPU cycles (period 0 = off)
        int64_t sndCycles;          // CPU cycles not yet turned into sound samples
        int32_t outAccL, outAccN;   // box filter down to the output rate
        int64_t outPhase;
        uint8_t posArmed;
        I2c i2c;
        uint32_t camClock, camCount;
        uint8_t camLed;
        uint8_t sxDir[3], sxOut[3];
        uint8_t sxRam[0x600];         // SSD 2002 registers at $6A00-$6FFF that are plain storage for now
        uint8_t punch[2];
        uint32_t rng;
    } m_s;
};
