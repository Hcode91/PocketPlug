// PocketPlug - SunPlus SPG2xx SoC glue and the 265-in-1 handheld board
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Replaces the MAME framework parts of spg2xx.cpp (address map, IRQ routing),
// screen_device (VBLANK/partial updates), the sound stream and the driver code
// of spg2xx_wiwi.cpp (spg2xx_game_marc250_state: ROM banking through port B,
// the port A "security" pulses, the IRQ patches and the doubled CPU clock).

#include "spg2xx.h"
#include <cstdio>
#include <cstring>
#include <cstdlib>
#include <fcntl.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>

static const uint32_t SPG_XTAL = 27000000;

// ---------------------------------------------------------------------------
// framework stand-ins used by the generated device code
// ---------------------------------------------------------------------------
SpgMachine& spg2xx_io_device::machine() { return m_soc->m_machine; }
SpgMachine& spg2xx_audio_device::machine() { return m_soc->audio_machine(); }
uint32_t spg2xx_io_device::clock() { return m_soc->m_cpuClock; }   // derived from the (scaled) CPU clock
uint16_t spg_renderer_device::read_word(uint32_t a) { return m_soc->read_word(a); }

void spg2xx_io_device::m_porta_out(int, uint16_t data, uint16_t) { m_soc->porta_w(data, m_io_regs[3]); }
void spg2xx_io_device::m_portb_out(int, uint16_t data, uint16_t dir) { m_soc->portb_w(data, dir); }
void spg2xx_io_device::m_portc_out(int, uint16_t data, uint16_t mask) { m_soc->portc_w(data, mask); }
uint16_t spg2xx_io_device::m_porta_in(int, uint16_t) { return m_soc->porta_r(); }
uint16_t spg2xx_io_device::m_portb_in(int, uint16_t)
{
    if (m_soc->board() != 0) return m_soc->portb_r();
    // m489 "P2", active low: up 0x04, down 0x08, left 0x10, right 0x20, b1 0x40, b2 0x80
    uint32_t in = m_soc->m_inputs;
    uint16_t v = 0xffff;
    if (in & 0x01) v &= ~0x0004;
    if (in & 0x02) v &= ~0x0008;
    if (in & 0x04) v &= ~0x0010;
    if (in & 0x08) v &= ~0x0020;
    if (in & 0x10) v &= ~0x0040;
    if (in & 0x20) v &= ~0x0080;
    return v;
}
uint16_t spg2xx_io_device::m_portc_in(int, uint16_t)
{
    if (m_soc->board() != 0) return m_soc->portc_r();
    // "P3": start 0x01, active low
    return (m_soc->m_inputs & 0x40) ? 0xfffe : 0xffff;
}
uint16_t spg2xx_io_device::m_pal_read_cb() { return m_soc->isPal() ? 1 : 0; }     // set_pal()
void spg2xx_io_device::m_timer_irq_cb(int s) { m_soc->timerirq_w(s); }
void spg2xx_io_device::m_uart_adc_irq_cb(int s) { m_soc->uartirq_w(s); }
void spg2xx_io_device::m_external_irq_cb(int s) { m_soc->extirq_w(s); }
void spg2xx_io_device::m_ffreq_tmr1_irq_cb(int s) { m_soc->ffreq1_w(s); }
void spg2xx_io_device::m_ffreq_tmr2_irq_cb(int s) { m_soc->ffreq2_w(s); }
void spg2xx_io_device::m_fiq_vector_w(uint8_t data) { m_soc->m_fiq_vector = data; }
void spg2xx_audio_device::m_irq_cb(int s) { m_soc->audio_irq(s); }
void spg2xx_audio_device::m_ch_irq_cb(int s) { m_soc->audio_ch_irq(s); }

#define TIMER(cls, fn) [](void* c, int p) { ((cls*)c)->fn(p); }

void spg2xx_io_device::device_start()
{
    SpgMachine& m = machine();
    m_tmb1 = m.timer_alloc(TIMER(spg2xx_io_device, tmb_timer_tick<0>), this);
    m_tmb2 = m.timer_alloc(TIMER(spg2xx_io_device, tmb_timer_tick<1>), this);
    m_uart_tx_timer = m.timer_alloc(TIMER(spg2xx_io_device, uart_transmit_tick), this);
    m_uart_rx_timer = m.timer_alloc(TIMER(spg2xx_io_device, uart_receive_tick), this);
    m_4khz_timer = m.timer_alloc(TIMER(spg2xx_io_device, system_timer_tick), this);
    m_timer_src_ab = m.timer_alloc(TIMER(spg2xx_io_device, timer_ab_tick), this);
    m_timer_src_c = m.timer_alloc(TIMER(spg2xx_io_device, timer_c_tick), this);
    m_rng_timer = m.timer_alloc(TIMER(spg2xx_io_device, rng_clock_tick), this);
    m_watchdog_timer = m.timer_alloc(TIMER(spg2xx_io_device, watchdog_tick), this);
    m_spi_tx_timer = m.timer_alloc(TIMER(spg2xx_io_device, spi_tx_tick), this);
    m_adc_timer[0] = m.timer_alloc(TIMER(spg2xx_io_device, adc_convert_tick<0>), this);
    m_adc_timer[1] = m.timer_alloc(TIMER(spg2xx_io_device, adc_convert_tick<1>), this);
    m_adc_timer[2] = m.timer_alloc(TIMER(spg2xx_io_device, adc_convert_tick<2>), this);
    m_adc_timer[3] = m.timer_alloc(TIMER(spg2xx_io_device, adc_convert_tick<3>), this);
}

void spg2xx_video_device::device_start()
{
    m_screenpos_timer = m_soc->m_machine.timer_alloc(TIMER(spg2xx_video_device, screenpos_hit), this);
    m_screenpos_timer->adjust(attotime::never());
}

void spg2xx_video_device::screen_update(int min_y, int max_y, uint32_t* bitmap)
{
    const uint32_t page1_addr = m_video_regs[0x20];
    const uint32_t page2_addr = m_video_regs[0x21];
    const uint32_t sprite_addr = 0x40 * m_video_regs[0x22];
    uint16_t *page1_scroll = m_video_regs + 0x10;
    uint16_t *page2_scroll = m_video_regs + 0x16;
    uint16_t *page1_regs = m_video_regs + 0x12;
    uint16_t *page2_regs = m_video_regs + 0x18;

    for (uint32_t scanline = (uint32_t)min_y; scanline <= (uint32_t)max_y; scanline++)
    {
        m_renderer->new_line();
        for (int i = 0; i < 4; i++)
        {
            m_renderer->draw_page(scanline, i, page1_addr, page1_scroll, page1_regs, m_paletteram, m_scrollram, 0);
            m_renderer->draw_page(scanline, i, page2_addr, page2_scroll, page2_regs, m_paletteram, m_scrollram, 1);
            m_renderer->draw_sprites(scanline, i, sprite_addr, m_paletteram, m_spriteram, m_soc->board() == 9 || m_soc->board() == 10 || m_soc->board() == 23 ? 64 : 256);   // the SPG28x draws 64 sprites
        }
        m_renderer->apply_saturation_and_fade(bitmap + scanline * 320);
    }
}

void spg_renderer_device::device_start()
{
    m_rgb555_to_rgb888 = std::make_unique<uint32_t[]>(0x8000);
    m_rgb555_to_rgb888_current = std::make_unique<uint32_t[]>(0x8000);
    for (uint8_t i = 0; i < 32; i++)
        m_rgb5_to_rgb8[i] = (i << 3) | (i >> 2);
    for (uint16_t i = 0; i < 0x8000; i++)
    {
        m_rgb555_to_rgb888[i] = (m_rgb5_to_rgb8[(i >> 10) & 0x1f] << 16) |
                                (m_rgb5_to_rgb8[(i >>  5) & 0x1f] <<  8) |
                                (m_rgb5_to_rgb8[(i >>  0) & 0x1f] <<  0);
        m_rgb555_to_rgb888_current[i] = 0x0000;
    }
}

void spg_renderer_device::new_line()
{
    update_palette_lookup();
    for (int x = 0; x < 320; x++)
        m_linebuf[x] = 0x8000; // transparent
}

void spg_renderer_device::apply_saturation_and_fade(uint32_t* dst)
{
    for (int x = 0; x < 320; x++)
    {
        uint16_t px = (m_linebuf[x] & 0x8000) ? 0x0 : m_linebuf[x];
        dst[x] = 0xff000000u | m_rgb555_to_rgb888_current[px];
    }
}

void spg2xx_audio_device::device_start()
{
    SpgMachine& m = machine();
    m_audio_beat = m.timer_alloc(TIMER(spg2xx_audio_device, audio_beat_tick), this);
    m_audio_beat->adjust(attotime::never());
    for (int i = 0; i < 16; i++)
    {
        memset(m_adpcm36_state + i, 0, sizeof(adpcm36_state));
        m_channel_irq[i] = m.timer_alloc(TIMER(spg2xx_audio_device, irq_tick), this);
        m_channel_irq[i]->adjust(attotime::never());
    }
}

void spg2xx_audio_device::stream_update()
{
    // sound_stream::update(): produce the samples due up to "now"
    const attotime now = machine().time();
    // floor(attoseconds * rate / 1e18) without 128-bit math
    const uint64_t a_hi = (uint64_t)now.attoseconds() / 1000000000ULL, a_lo = (uint64_t)now.attoseconds() % 1000000000ULL;
    const uint64_t target = (uint64_t)now.seconds() * STREAM_RATE
        + (a_hi * STREAM_RATE + (a_lo * STREAM_RATE) / 1000000000ULL) / 1000000000ULL;
    if (target <= m_stream_samples) return;
    int n = (int)std::min<uint64_t>(target - m_stream_samples, 1 << 16);
    m_stream_samples = target;
    int16_t l[512], r[512];
    while (n > 0) {
        int c = std::min(n, 512);
        sound_stream_update(l, r, c);
        for (int i = 0; i < c; i++) { m_out.push_back(l[i]); m_out.push_back(r[i]); }
        n -= c;
    }
}


// ---------------------------------------------------------------------------
// SoC
// ---------------------------------------------------------------------------
Spg2xxCore::Spg2xxCore(const Spg2xxConfig& c) : m_cfg(c)
{
    memset(m_bitmap, 0, sizeof(m_bitmap));
    memset(m_out, 0, sizeof(m_out));
    for (auto& w : m_eeprom.mem) w = 0xffff;
    m_eeprom.reset();
    m_machine.m_icountptr = &m_cpu.m_core->m_icount;
    m_machine.m_cpu_run = [this]() { m_cpu.execute_run(); };
    // set_clock_scale(2.0) in the marc250 driver; the plain boards run at the crystal
    m_cpuClock = c.board == 0 ? SPG_XTAL * 2 : SPG_XTAL;
    m_machine.set_cpu_clock(m_cpuClock);
    m_cpu.set_bus(this);
    m_screen.m_machine = &m_machine;
    m_screen.configure(320, 262, 239, HZ_TO_ATTOSECONDS(c.pal ? 50 : 60));

    m_spg_io.m_soc = this; m_spg_io.m_screen = &m_screen; m_spg_io.m_cpu = &m_cpu;
    m_spg_video.m_soc = this; m_spg_video.m_screen = &m_screen; m_spg_video.m_renderer = &m_renderer;
    m_spg_video.m_scrollram = m_scrollram; m_spg_video.m_hcompram = m_hcompram;
    m_spg_video.m_paletteram = m_paletteram; m_spg_video.m_spriteram = m_spriteram;
    m_renderer.m_soc = this;
    m_spg_sysdma.m_soc = this;
    m_spg_audio.m_soc = this;
    if (c.spg110) { m_v110.reset(new Spg110Video(this)); m_spg_audio.m_spg110 = true; }
}

Spg2xxCore::~Spg2xxCore()
{
    if (m_map) munmap(m_map, m_mapLen);
}

bool Spg2xxCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    const RomFile* r = nullptr;
    for (auto& f : roms) if (f.name == m_cfg.romName) r = &f;
    if (!r && roms.size() == 1) r = &roms[0];
    if (!r) { error = "Missing " + m_cfg.romName; return false; }
    if (m_cfg.board == 20) {
        // Do You Sudoku?: the dump of its 24C16 is what the chip starts with
        memset(m_eep16, 0xff, sizeof(m_eep16));
        for (auto& f : roms) {
            if (&f == r) continue;
            std::vector<uint8_t> b = f.data;
            if (b.empty() && !f.path.empty()) if (FILE* fp = fopen(f.path.c_str(), "rb")) { b.resize(0x800); b.resize(fread(b.data(), 1, 0x800, fp)); fclose(fp); }
            if (b.size() == 0x800) memcpy(m_eep16, b.data(), 0x800);
        }
        m_spg_io.m_i2cMem = m_eep16;
    }
    if (m_cfg.board == 24) {
        // EA Sports Classics: two ROM chips one after the other, and 256 KB of RAM whose lower half a battery keeps
        // ("nvram" is what it starts with: the games hang on an empty one)
        auto bytes = [&](const char* name, size_t want) {
            std::vector<uint8_t> b;
            for (auto& f : roms) if (f.name == name) {
                b = f.data;
                if (b.empty() && !f.path.empty()) if (FILE* fp = fopen(f.path.c_str(), "rb")) { b.resize(want); b.resize(fread(b.data(), 1, want, fp)); fclose(fp); }
            }
            return b;
        };
        std::vector<uint8_t> a = bytes("12_11.u3", 0x400000), b = bytes("12_11.u4", 0x200000), nv = bytes("nvram", 0x20000);
        if (a.size() != 0x400000 || b.size() != 0x200000 || nv.size() != 0x20000) { error = "12_11.u3, 12_11.u4 and nvram are needed"; return false; }
        m_romCopy.assign(0x300000, 0);
        memcpy(m_romCopy.data(), a.data(), a.size());
        memcpy(m_romCopy.data() + 0x200000, b.data(), b.size());
        m_rom = m_romCopy.data();
        m_romWords = m_romCopy.size();
        m_sram.assign(0x20000, 0);
        memcpy(m_sram.data(), nv.data(), nv.size());
        startDevices();
        reset();
        return true;
    }
    if (m_cfg.board == 9) {
        // ClickStart: any other file is the cartridge (16-bit, little-endian like the BIOS)
        for (auto& f : roms) {
            if (&f == r) continue;
            std::vector<uint8_t> bytes = f.data;
            if (bytes.empty() && !f.path.empty()) {
                if (FILE* fp = fopen(f.path.c_str(), "rb")) {
                    fseek(fp, 0, SEEK_END); long n = ftell(fp); fseek(fp, 0, SEEK_SET);
                    if (n > 0 && n <= 0x400000) { bytes.resize(size_t(n)); if (fread(bytes.data(), 1, bytes.size(), fp) != bytes.size()) bytes.clear(); }
                    fclose(fp);
                }
            }
            if (bytes.empty()) { error = "Couldn't read the cartridge " + f.name; return false; }
            m_cart.assign((bytes.size() + 1) / 2, 0);
            memcpy(m_cart.data(), bytes.data(), bytes.size());
        }
    }
    if (!r->path.empty()) {
        // map the (huge) ROM privately: the IRQ patches below are copy-on-write
        int fd = open(r->path.c_str(), O_RDONLY);
        if (fd < 0) { error = "Could not open " + m_cfg.romName; return false; }
        struct stat st;
        fstat(fd, &st);
        m_mapLen = (size_t)st.st_size;
        m_map = mmap(nullptr, m_mapLen, PROT_READ | PROT_WRITE, MAP_PRIVATE, fd, 0);
        close(fd);
        if (m_map == MAP_FAILED) { m_map = nullptr; error = "Could not map " + m_cfg.romName; return false; }
        m_rom = (uint16_t*)m_map;
        m_romWords = m_mapLen / 2;
    } else {
        m_romCopy.assign((r->data.size() + 1) / 2, 0);
        memcpy(m_romCopy.data(), r->data.data(), r->data.size());
        m_rom = m_romCopy.data();
        m_romWords = m_romCopy.size();
    }
    // ROM_LOAD16_WORD_SWAP on a little-endian host: words are stored low byte first
    if (m_cfg.decryptAcFf) {
        // spg2xx_game_state::decrypt_ac_ff
        for (size_t i = 0; i < m_romWords; i++) {
            uint16_t w = m_rom[i], o = 0;
            static const int bits[16] = { 15, 13, 14, 12, 7, 6, 5, 4, 11, 10, 9, 8, 3, 1, 2, 0 };
            for (int b = 0; b < 16; b++) if (w & (1 << bits[b])) o |= uint16_t(1 << (15 - b));
            m_rom[i] = o ^ 0xfafa;
        }
    }
    if (m_cfg.decryptZeus) {
        // spg2xx_lexizeus_game_state::init_zeus, from word 0x4000 on
        static const int bits[16] = { 7, 12, 9, 14, 4, 6, 0, 10, 15, 1, 3, 2, 5, 13, 8, 11 };
        for (size_t i = 0x4000; i < m_romWords; i++) {
            uint16_t w = m_rom[i] ^ 0x8a1d;
            if (w & 0x0020) w ^= 0x0100;
            if (w & 0x0040) w ^= 0x1000;
            if (w & 0x4000) w ^= 0x0001;
            if (w & 0x0080) w ^= 0x0004;
            uint16_t o = 0;
            for (int b = 0; b < 16; b++) if (w & (1 << bits[b])) o |= uint16_t(1 << (15 - b));
            m_rom[i] = o;
        }
    }
    if (m_cfg.descrambleLyoko) {
        // oplayer_100in1_state::init_cdlyoko: word i goes to bitswap<25>(i, 24..21, 19, 8, 18, 17, 20, 16..9, 7..0)
        if (m_romCopy.empty()) {
            m_romCopy.assign(m_rom, m_rom + m_romWords);
            if (m_map) { munmap(m_map, m_mapLen); m_map = nullptr; }
        }
        // MAME's bitswap list, result bit 24 first; results land at buffer[bitswap(i)] = rom[i]
        static const uint8_t from[25] = { 24, 23, 22, 21, 19, 8, 18, 17, 20, 16, 15, 14, 13, 12, 11, 10, 9, 7, 6, 5, 4, 3, 2, 1, 0 };
        uint32_t lo[0x1000], hi[0x2000];
        auto swap = [&](uint32_t v) { uint32_t o = 0; for (int b = 0; b < 25; b++) if (v >> from[24 - b] & 1) o |= 1u << b; return o; };
        for (uint32_t v = 0; v < 0x1000; v++) lo[v] = swap(v);
        for (uint32_t v = 0; v < 0x2000; v++) hi[v] = swap(v << 12);
        std::vector<uint16_t> dst(m_romWords, 0);
        for (size_t i = 0; i < m_romWords; i++) {
            size_t o = lo[i & 0xfff] | hi[(i >> 12) & 0x1fff];
            if (o < m_romWords) dst[o] = m_romCopy[i];
        }
        m_romCopy.swap(dst);
        m_rom = m_romCopy.data();
    }
    for (size_t i = 0; i < m_cfg.romPatches.size(); i++)
        if (m_cfg.romPatches[i] < m_romWords) m_rom[m_cfg.romPatches[i]] = m_cfg.romPatchValues[i];
    startDevices();
    reset();
    return true;
}

void Spg2xxCore::startDevices()
{
    // sound_manager's periodic stream update is the first timer MAME creates
    m_sound_update_timer = m_machine.timer_alloc([](void* c, int) {
        ((Spg2xxCore*)c)->m_spg_audio.stream_update(); }, this);
    m_sound_update_timer->adjust(attotime::from_hz(50), 0, attotime::from_hz(50));

    // screen_device::device_start
    m_vblank_begin_timer = m_machine.timer_alloc([](void* c, int) { ((Spg2xxCore*)c)->vblank_begin(); }, this);
    m_vblank_end_timer = m_machine.timer_alloc([](void* c, int) { ((Spg2xxCore*)c)->vblank_end(); }, this);
    m_scanline0_timer = m_machine.timer_alloc([](void* c, int) { ((Spg2xxCore*)c)->reset_partial_updates(); }, this);
    m_vblank_begin_timer->adjust(m_screen.time_until_vblank_start());
    m_scanline0_timer->adjust(m_screen.time_until_pos(0));
    m_screen.m_vblank_start_time = attotime::zero();
    m_screen.m_vblank_end_time = attotime(0, m_screen.m_vblank_period);

    m_spg_audio.device_start();
    m_spg_io.device_start();
    m_spg_video.device_start();
    m_renderer.device_start();
    if (m_v110) m_v110->start();

    // spg2xx_game_marc101_state / marc250_state::machine_start
    m_pulse_timer = m_machine.timer_alloc([](void* c, int) { auto* s = (Spg2xxCore*)c; s->m_toggle = !s->m_toggle; }, this);
    m_pulse_timer->adjust(attotime::never());
    m_pulse_timer2 = m_machine.timer_alloc([](void* c, int) { auto* s = (Spg2xxCore*)c; s->m_toggle2 = !s->m_toggle2; }, this);
    m_pulse_timer2->adjust(attotime::never());
}

void Spg2xxCore::reset()
{
    if (m_cfg.board == 9) {
        // clickstart_state::machine_reset: the keyboard / mouse link sends a byte every 1/320 s
        if (!m_csTimer) m_csTimer = m_machine.timer_alloc(TIMER(Spg2xxCore, csTick), this);
        m_csTimer->adjust(attotime::from_hz(320), 0, attotime::from_hz(320));
        m_csStart = m_csCount = 0; m_csAccX = m_csAccY = 0; m_csButton = 0;
    }
    // running_machine::soft_reset: device_reset of every device in tree order,
    // then the driver's machine_reset
    memset(m_ram, 0, sizeof(m_ram));
    memset(m_scrollram, 0, sizeof(m_scrollram));
    memset(m_hcompram, 0, sizeof(m_hcompram));
    memset(m_paletteram, 0, sizeof(m_paletteram));
    memset(m_spriteram, 0, sizeof(m_spriteram));
    m_cpu.reset();
    m_fiq_vector = 0xff;
    m_spg_audio.device_reset();
    m_spg_io.device_reset();
    m_spg_sysdma.device_reset();
    m_spg_video.device_reset();
    m_renderer.device_reset();
    if (m_v110) m_v110->reset();

    m_current_bank = -1;
    switch_bank(0);
    m_cpu.reset();
    m_pulse_timer->adjust(attotime::never());
    m_prev_porta = 0;
    m_prev_portb = 0;
    m_eeprom.reset();
    m_toggle = false;
    if (m_cfg.board == 0) { switch_bank(31); m_cpu.reset(); }
    if (m_cfg.board == 17) { m_current_bank = 0x600; m_cpu.reset(); }
    m_pulse_timer2->adjust(attotime::never());
    m_toggle2 = false;
    m_audio.clear();
}

// ---------------------------------------------------------------------------
// address map (spg2xx_device::internal_map + mem_map_4m)
// ---------------------------------------------------------------------------
uint16_t Spg2xxCore::read_word(uint32_t a)
{
    a &= 0x7fffff;
    if (m_v110 && a < 0x4000) {
        // spg110_device::internal_map
        if (a < 0x1000) return m_ram[a];
        if (a >= 0x2000 && a < 0x3000) return m_v110->read(a);
        if (a >= 0x3000 && a < 0x3080) return m_spg_audio.audio_r(a - 0x3000);
        if (a >= 0x3080 && a < 0x3100) return m_ram[a - 0x2000];
        if (a >= 0x3100 && a < 0x3110) return m_spg_audio.audio_ctrl_r(a - 0x3100);
        if (a >= 0x3200 && a < 0x3230) return m_spg_io.io_r(a - 0x3200);
        return 0;
    }
    if (a < 0x4000) {
        if (a < 0x2800) return m_ram[a];
        if (a < 0x2900) return m_spg_video.video_r(a - 0x2800);
        if (a < 0x2a00) return m_scrollram[a - 0x2900];
        if (a < 0x2b00) return m_hcompram[a - 0x2a00];
        if (a < 0x2c00) return m_paletteram[a - 0x2b00];
        if (a < 0x3000) return m_spriteram[a - 0x2c00];
        if (a < 0x3200) return m_spg_audio.audio_r(a - 0x3000);
        if (a < 0x3400) return m_spg_audio.audio_phase_r(a - 0x3200);
        if (a < 0x3800) return m_spg_audio.audio_ctrl_r(a - 0x3400);
        if (a >= 0x3d00 && a < 0x3d30) return m_spg_io.io_r(a - 0x3d00);
        if (a >= 0x3d30 && a < 0x3e00) return m_spg_io.io_extended_r(a - 0x3d30);
        if (a >= 0x3e00 && a < 0x3e04) return m_spg_sysdma.dma_r(a - 0x3e00);
    }
    if (!m_sram.empty() && a >= 0x3e0000 && a < 0x400000) return m_sram[a - 0x3e0000];
    return rom_word(a);
}

void Spg2xxCore::write_word(uint32_t a, uint16_t d)
{
    a &= 0x7fffff;
    if (a >= 0x4000) {
        if (!m_sram.empty() && a >= 0x3e0000 && a < 0x400000) m_sram[a - 0x3e0000] = d;
        return;
    }
    if (m_v110) {
        if (a < 0x1000) m_ram[a] = d;
        else if (a >= 0x2000 && a < 0x3000) m_v110->write(a, d);
        else if (a >= 0x3000 && a < 0x3080) m_spg_audio.audio_w(a - 0x3000, d);
        else if (a >= 0x3080 && a < 0x3100) m_ram[a - 0x2000] = d;
        else if (a >= 0x3100 && a < 0x3110) m_spg_audio.audio_ctrl_w(a - 0x3100, d);
        else if (a >= 0x3200 && a < 0x3230) m_spg_io.io_w(a - 0x3200, d);
        return;
    }
    if (a < 0x2800) { m_ram[a] = d; return; }
    if (a < 0x2900) { m_spg_video.video_w(a - 0x2800, d); return; }
    if (a < 0x2a00) { m_scrollram[a - 0x2900] = d; return; }
    if (a < 0x2b00) { m_hcompram[a - 0x2a00] = d; return; }
    if (a < 0x2c00) { m_paletteram[a - 0x2b00] = d; return; }
    if (a < 0x3000) { m_spriteram[a - 0x2c00] = d; return; }
    if (a < 0x3200) { m_spg_audio.audio_w(a - 0x3000, d); return; }
    if (a < 0x3400) { m_spg_audio.audio_phase_w(a - 0x3200, d); return; }
    if (a < 0x3800) { m_spg_audio.audio_ctrl_w(a - 0x3400, d); return; }
    if (a >= 0x3d00 && a < 0x3d30) { m_spg_io.io_w(a - 0x3d00, d); return; }
    if (a >= 0x3d30 && a < 0x3e00) { m_spg_io.io_extended_w(a - 0x3d30, d); return; }
    if (a >= 0x3e00 && a < 0x3e04) { m_spg_sysdma.dma_w(a - 0x3e00, d); return; }
}

// ---------------------------------------------------------------------------
// spg2xx_game_marc250_state
// ---------------------------------------------------------------------------
// states: 0 in reset, 1 wait for start bit, 2 command, 3 reading, 4 data, 5 completion
void Spg2xxCore::Eeprom93c66::csWrite(int v)
{
    v &= 1;
    if (v == cs) return;
    cs = uint8_t(v);
    if (cs) { if (state == 0) state = 1; }
    else state = 0;
}

void Spg2xxCore::Eeprom93c66::clkWrite(int v)
{
    v &= 1;
    if (v == clk) return;
    clk = uint8_t(v);
    if (!clk) return;
    switch (state) {
    case 1:
        if (di) { accum = bits = 0; state = 2; }
        break;
    case 2:
        accum = uint16_t(accum << 1 | di);
        if (++bits == 10) {
            uint8_t op = uint8_t(accum >> 8);
            addr = uint8_t(accum);
            bits = 0;
            switch (op) {
            case 0:
                switch (addr >> 6) {
                case 0: locked = 1; state = 0; break;
                case 1: cmd = 1; shift = 0; state = 4; break;                     // write all
                case 2: if (!locked) for (auto& w : mem) w = 0xffff; state = locked ? 0 : 5; break;
                case 3: locked = 0; state = 0; break;
                }
                break;
            case 1: cmd = 0; shift = 0; state = 4; break;                         // write
            case 2: shift = 0; state = 3; break;                                  // read (dummy 0 first)
            case 3: if (!locked) mem[addr] = 0xffff; state = locked ? 0 : 5; break;   // erase
            }
        }
        break;
    case 3: {
        int bit = bits++;
        if (bit % 16 == 0 && bit == 0) shift = uint32_t(mem[addr]) << 16;
        else shift = (shift << 1) | 1;
        break;
    }
    case 4:
        shift = (shift << 1) | di;
        if (++bits == 16) {
            if (locked) { state = 0; break; }
            if (cmd == 0) mem[addr] = uint16_t(shift);
            else for (auto& w : mem) w &= uint16_t(shift);
            state = 5;
        }
        break;
    }
}

uint16_t Spg2xxCore::porta_r()
{
    if (m_cfg.board == 11) return 0;
    if (m_cfg.board == 13) return uint16_t((m_inputs & 0x3ff) | (m_toggle ? 0x2000 : 0));
    if (m_cfg.board == 14 || m_cfg.board == 21 || m_cfg.board == 23 || m_cfg.board == 24) return uint16_t(m_inputs);
    if (m_cfg.board == 22) return uint16_t((m_inputs & 0xefff) | (m_prev_porta & 0x1000));      // the bank reads back
    if (m_cfg.board == 18) {
        // Inputs 0-23: the keys, row by row; 24-31: the phone's stick (12-15) and port A bit 7, its handset lifted.
        // Option 0: 0 = on the TV (0060), 1 = on its own without a picture (0030)
        // The globe's joystick is wired as the fifth row (up, left, right, down); its inputs come as the phone's do.
        const bool phone = m_cfg.motionBase;
        uint32_t keys = m_inputs & 0xffffff;
        if (!phone) { const uint32_t j = m_inputs >> 24 & 0xf; keys |= ((j & 1) | (j >> 2 & 1) << 1 | (j >> 3 & 1) << 2 | (j >> 1 & 1) << 3) << 16; }
        uint16_t v = 0x000f;
        for (int row = 0; row < 6; row++) if (!(m_prev_portb >> (row + 1) & 1)) v &= uint16_t(~(keys >> (row * 4)) & 0xf);
        v |= m_saber ? 0x0030 : 0x0060;
        v |= 0xff00 & ~((phone ? m_inputs >> 24 & 0xf : 0) << 12);
        v &= uint16_t(~0x0100);       // the 60 Hz models
        if (m_cfg.motionBase ? (m_inputs >> 28 & 1) : 1) v |= 0x0080;      // the globe has no handset: high
        return v;
    }
    if (m_cfg.board == 19) return uint16_t((m_inputs >> 7 & 1) << 8 | (m_inputs >> 8 & 1) << 12);     // the shoulder buttons
    if (m_cfg.board == 20 || m_cfg.board == 25) return uint16_t(~m_inputs & 0x03ff) | 0xfc00;
    if (m_cfg.board == 15) return uint16_t((~m_inputs & 0xefff) | m_i2c08.read() << 12);      // inputs wired straight to port A, active low
    if (m_cfg.board == 16) {
        // Thunder Action's weapon, active low. Inputs: 0 trigger / start, 1 music, 2 reload (the trigger, pointed away),
        // 5 and 7 a cut to either side. Option 0: 0 = blaster (bit 6 closed), 1 = saber (bit 3: held as a sword)
        uint32_t in = (m_inputs & 0xa3) | (m_saber ? 0x08 : 0x40);
        if (m_inputs & 4) in |= 1;
        return uint16_t((~in & ~4u) | (!(m_inputs & 4) && gunSees() ? 4 : 0));
    }
    if (m_cfg.board == 9) return 0x4000;     // clickstart_state::porta_r
    if (m_cfg.board == 10) return m_prev_porta;   // reads back what was written
    if (m_cfg.board == 8 || m_cfg.board == 17) {
        // oplayer_100in1_state::porta_r: 0x0ff8 and a random bit 0
        m_rng = m_rng * 1103515245u + 12345u;
        return uint16_t(0x0ff8 | (m_rng >> 16 & 1));
    }
    if (m_cfg.board == 6) return 0;     // "P1" unused (active high)
    if (m_cfg.board == 7) {
        // carled99 "P1": steer left 0x08, right 0x10 (active high); the rest DIPs left high
        uint16_t v = 0xffe7;
        if (m_inputs & 0x04) v |= 0x08;
        if (m_inputs & 0x08) v |= 0x10;
        return v;
    }
    if (m_cfg.board == 4) return uint16_t(m_eeprom.doRead() << 3);
    if (m_cfg.board == 5) {
        // "P1", active low: mat buttons 1-4, select (bits 0-4); the rest are DIPs left high
        return uint16_t(0xffff & ~(m_inputs >> 4 & 0x1f));
    }
    if (m_cfg.board == 3 || m_cfg.board == 12) {
        // lexiseal "P1", active low: up 0x100, down 0x200, left 0x400, right 0x800,
        // button 2 0x1000, button 1 0x4000, button 3 (pause / start) 0x8000
        uint32_t in = m_inputs;
        uint16_t v = 0xffff;
        if (in & 0x01) v &= ~0x0100;
        if (in & 0x02) v &= ~0x0200;
        if (in & 0x04) v &= ~0x0400;
        if (in & 0x08) v &= ~0x0800;
        if (in & 0x10) v &= ~0x4000;
        if (in & 0x20) v &= ~0x1000;
        if (in & 0x40) v &= ~0x8000;
        return v;
    }
    if (m_cfg.board != 0) {
        // "P1", active high: up 0x01, down 0x02, left 0x04, right 0x08, button 1 0x10, button 2 0x20.
        // Wireless Tennis leaves the rest low; Kick Boxing's are high (0x40 = no Coleco logo).
        uint16_t v = uint16_t(m_inputs & 0x3f);
        if (m_cfg.board == 2) v |= 0xffc0;
        return v;
    }
    uint16_t ret = 0xffff & ~0x6000;     // "P1" is all unused (active low)
    ret |= m_toggle ? 0x2000 : 0x0000;
    ret |= m_toggle2 ? 0x4000 : 0x0000;
    return ret;
}

// Thunder Action's blaster looks at the screen: after each vertical blank its sensor takes a moment before it raises
// port A bit 2, less when the spot it is aimed at is bright. The game times that wait in a counting loop, first on a
// white and on a dark screen, then with each target drawn white in turn.
bool Spg2xxCore::gunSees()
{
    if (m_gunX < 0 || m_gunY < 0) return false;
    int cx = int(m_gunX * 320), cy = int(m_gunY * 240);
    int sum = 0, n = 0;
    for (int y = cy - 3; y <= cy + 3; y += 2) for (int x = cx - 3; x <= cx + 3; x += 2) {
        if (x < 0 || y < 0 || x >= 320 || y >= 240) continue;
        uint32_t p = m_out[y * 320 + x];
        sum += int(p >> 16 & 255) + int(p >> 8 & 255) + int(p & 255); n += 3;
    }
    double light = n ? sum / (255.0 * n) : 0;
    double t = (m_machine.time() - m_screen.m_vblank_start_time).as_double();
    return t > 0.0078 - 0.0044 * light;
}

uint16_t Spg2xxCore::portb_r()
{
    if (m_cfg.board == 11) {
        // Conny: back, enter, -, right, down, left, up (bits 1-7)
        uint32_t i = m_inputs;
        return uint16_t((i >> 5 & 1) << 1 | (i >> 4 & 1) << 2 | (i >> 3 & 1) << 4 | (i >> 1 & 1) << 5 | (i >> 2 & 1) << 6 | (i & 1) << 7);
    }
    if (m_cfg.board == 9 || m_cfg.board == 14 || m_cfg.board == 23 || m_cfg.board == 24) return 0;
    if (m_cfg.board == 21) return uint16_t(m_eeprom.doRead() << 3);
    if (m_cfg.board == 22) return uint16_t((m_prev_portb & 0xfffe) | m_i2c08.read());
    if (m_cfg.board == 13) return uint16_t(m_inputs >> 16 & 0xff);      // the second mat
    if (m_cfg.board == 10) {
        // spg2xx_game_comil_state::portb_r: port A bits 0-7 low select a row (OR of the selected ones).
        // Inputs: A-D bits 4-7, 50:50, phone a friend, ask the audience, walk away bits 8-11
        uint16_t v = 0xfff0;
        for (int i = 0; i < 8; i++) {
            if (m_prev_porta >> i & 1) continue;
            uint32_t row = i == 0 ? (m_inputs >> 8 & 0xf) : i == 1 ? (m_inputs >> 4 & 0xf) : 0;
            v |= uint16_t(~row & 0xf);
        }
        return v;
    }
    if (m_cfg.board == 3 || m_cfg.board == 5 || m_cfg.board == 12) return 0xffff;
    if (m_cfg.board == 15 || m_cfg.board == 16) return uint16_t(~(m_inputs >> 16));
    if (m_cfg.board == 18) return 0x0080;      // the batteries are fine
    if (m_cfg.board == 19) return uint16_t((m_inputs & 0x07) | (m_inputs >> 3 & 1) << 7 | (m_inputs & 0x70));     // right is bit 7
    if (m_cfg.board == 20) return 0xffff;
    if (m_cfg.board == 25) return uint16_t(m_i2c24.read() << 1 | (m_tetrLatch & 1) << 6);
    if (m_cfg.board == 8 || m_cfg.board == 17) return uint16_t(m_inputs & 0x7f);   // "P2", active high: up, down, left, right, buttons 1-3
    // "P2", active high: up, down, left, right, buttons 1-3; bits 7-15 idle high
    if (m_cfg.board == 6) return uint16_t(0xff80 | (m_inputs & 0x7f));
    if (m_cfg.board == 7) {
        // carled99 "P2", active high: left, down, right, up, menu select, menu back, accelerate, brake.
        // Inputs: up 0x01, down 0x02, left 0x04, right 0x08, accelerate 0x10, brake 0x20,
        // select 0x40, back 0x80
        uint32_t in = m_inputs; uint16_t v = 0xff00;
        if (in & 0x04) v |= 0x01;
        if (in & 0x02) v |= 0x02;
        if (in & 0x08) v |= 0x04;
        if (in & 0x01) v |= 0x08;
        if (in & 0x40) v |= 0x10;
        if (in & 0x80) v |= 0x20;
        if (in & 0x10) v |= 0x40;
        if (in & 0x20) v |= 0x80;
        return v;
    }
    if (m_cfg.board == 4) {
        // "P2", active low: up, down, left, right, A, X, Y, B (input bits 0-3, 4 A, 5 B, 6 X, 7 Y)
        uint32_t in = m_inputs; uint16_t v = 0xffff;
        v &= uint16_t(~(in & 0x0f));
        if (in & 0x10) v &= ~0x0010;
        if (in & 0x20) v &= ~0x0080;
        if (in & 0x40) v &= ~0x0020;
        if (in & 0x80) v &= ~0x0040;
        return v;
    }
    // ABL's wireless sensor receiver (Kick Boxing, Wireless Tennis): bit 5 says a
    // reading is waiting on bits 0-4 (sensor in bits 3-4, reading in bits 0-2).
    // The game acks with bit 6; the line stays up for one more read, then must
    // read low once before the next reading.
    uint16_t idle = m_cfg.board == 1 ? 0xffc0 : 0;   // tennis: the rest of the port idles high
    if (m_rxDrop) { m_rxDrop = false; m_rxStrobe = false; return idle; }
    if (m_rxAcked) { m_rxAcked = false; m_rxDrop = true; return uint16_t(idle | 0x20 | m_rxMsg); }
    if (!m_rxStrobe) rxNext();
    return m_rxStrobe ? uint16_t(idle | 0x20 | m_rxMsg) : idle;
}

void Spg2xxCore::rxSend(int ch, uint8_t sensor, uint8_t reading, uint8_t count)
{
    // Kick Boxing reads the sensor number with its bits swapped
    uint8_t s = m_cfg.board == 2 ? uint8_t(((sensor & 1) << 1) | ((sensor >> 1) & 1)) : sensor;
    m_rxCode[ch] = uint8_t((s << 3) | reading);
    m_rxBurst[ch] = count;
}

void Spg2xxCore::sensorsFrame()
{
    uint32_t now = m_inputs >> 7;
    uint32_t hit = now & ~m_rxPrev;
    m_rxPrev = now;
    if (m_cfg.board == 2) {
        // input bits 7-11: left punch, right punch, left kick, right kick, guard.
        // A swing reaches the game as a burst of readings (1-5) from that limb's
        // sensor; it looks for several in a row. Reading 6 from both gloves is the guard.
        for (int i = 0; i < 4; i++) if (hit & (1u << i)) rxSend(i, uint8_t(i), 3, 16);
        if (now & 0x10) for (int i = 0; i < 2; i++) rxSend(i, uint8_t(i), 6, 2);
    } else {
        // input bit 7: swing, bit 8: the racket's button. A swing sweeps the
        // racket's motion sensor through readings 1-5; the button reads 6.
        if (hit & 1) m_rxSwing = 1;
        if (m_rxSwing) { rxSend(0, 0, uint8_t((m_rxSwing + 1) / 2), 1); if (++m_rxSwing > 10) m_rxSwing = 0; }
        if (now & 2) rxSend(1, 0, 6, 1);
    }
    m_rxReady = true;
}

void Spg2xxCore::rxNext()
{
    if (!m_rxReady) return;     // the receiver passes on one reading a frame
    m_rxReady = false;
    for (int n = 0; n < 8; n++) {
        int i = (m_rxNext + n) & 7;
        if (!m_rxBurst[i]) continue;
        m_rxBurst[i]--;
        m_rxNext = (i + 1) & 7;
        m_rxMsg = m_rxCode[i];
        m_rxStrobe = true;
        return;
    }
}

uint16_t Spg2xxCore::portc_r()
{
    if (m_cfg.board == 11) {
        // the wireless receiver's last byte while port A bit 0 is low, held for a few frames after a swing
        return uint16_t(0xff00 | (m_conyHold && !(m_prev_porta & 1) ? m_conyByte : 0));
    }
    if (m_cfg.board == 9) {
        // clickstart_state::portc_r: bit 10 flips on every read
        uint16_t v = m_portcToggle; m_portcToggle ^= 0x0400; return v;
    }
    // lexiseal "P3", active low: button 4 0x01, button 5 0x02
    if (m_cfg.board == 3 || (m_cfg.board == 12 && !m_cfg.i2cSave)) return uint16_t(0xffff & ~((m_inputs >> 7) & 3));
    if (m_cfg.board == 12) return uint16_t((0xff7f & ~((m_inputs >> 7) & 3)) | m_i2c24.read() << 7);   // cybrtvbb: the 24C02's data line
    if (m_cfg.board == 4) return uint16_t(0xffff & ~((m_inputs >> 8 & 1) << 2));   // pause / menu
    if (m_cfg.board == 5) return uint16_t(0xfeff & ~(m_inputs >> 9 & 0x1f));       // player 2's mat; bit 8 battery ok (low)
    if (m_cfg.board == 6 || m_cfg.board == 13 || m_cfg.board == 14 || m_cfg.board == 19 || (m_cfg.board >= 21 && m_cfg.board <= 24)) return 0;     // 24: two pads
    if (m_cfg.board == 15) return 0xfeff;     // bit 8 low: the batteries are fine
    return 0xffff;     // board 8: "P3" is all DIPs left high
}

void Spg2xxCore::portc_w(uint16_t data, uint16_t mask)
{
    if (m_cfg.i2cSave) {     // cybrtvbb: 24C02, data on bit 7 (floats high), clock on bit 8
        m_i2c24.sda(mask & 0x80 ? data >> 7 & 1 : 1);
        m_i2c24.scl_(mask & 0x100 ? data >> 8 & 1 : 0);
    }
    if (m_cfg.board != 8 && m_cfg.board != 17) return;
    // zon32bit_state::portc_w: bits 0x1000 and 0x0800 pick the upper ROM window (4 MB and 8 MB)
    int b = m_current_bank;
    if (mask & 0x1000) b = (data & 0x1000) ? (b | 1) : (b & ~1);
    if (mask & 0x0800) b = (data & 0x0800) ? (b | 2) : (b & ~2);
    m_current_bank = b;
}

void Spg2xxCore::porta_w(uint16_t data, uint16_t dir)
{
    if (m_cfg.board == 15) {     // Battle Junction's 24C08: clock on bit 11, data on bit 12 (floats high)
        m_i2c08.sda(dir & 0x1000 ? data >> 12 & 1 : 1);
        m_i2c08.scl_(data >> 11 & 1);
        return;
    }
    if (m_cfg.board == 4) {
        m_eeprom.di = data >> 2 & 1;
        m_eeprom.csWrite(data & 1);
        m_eeprom.clkWrite(data >> 1 & 1);
        return;
    }
    if (m_cfg.board == 10 || m_cfg.board == 11) m_prev_porta = data;
    if (m_cfg.board == 22) { m_prev_porta = data; switch_bank(data >> 12 & 1); return; }
    if (m_cfg.board == 17) {      // denver_200in1_state::porta_w
        if (m_cpu.pc() >= 0x10000) return;
        int b = m_current_bank;
        if (dir & 0x0200) b = (data & 0x0200) ? (b | 0x400) : (b & ~0x400);
        if (dir & 0x0400) b = (data & 0x0400) ? (b | 0x100) : (b & ~0x100);
        if (dir & 0x0800) b = (data & 0x0800) ? (b | 0x200) : (b & ~0x200);
        m_current_bank = b;
        return;
    }
    if (m_cfg.board == 13) {      // spg2xx_game_ddmsup_state::porta_w
        if (data & 0x4000) m_pulse_timer->adjust(attotime::from_hz(6), 0, attotime::from_hz(6));
        return;
    }
    if (m_cfg.board != 0) return;
    if ((data & 0x1000) != (m_prev_porta & 0x1000))
    {
        if (!(data & 0x1000))
        {
            m_pulse_timer->adjust(attotime::from_hz(6), 0, attotime::from_hz(6));
            m_pulse_timer2->adjust(attotime::from_hz(12), 0, attotime::from_hz(12));
        }
    }
    m_prev_porta = data;
}

void Spg2xxCore::portb_w(uint16_t data, uint16_t dir)
{
    if (m_cfg.board == 18) { m_prev_portb = data; return; }
    if (m_cfg.board == 21) {
        m_eeprom.di = data >> 2 & 1;
        m_eeprom.csWrite(data & 1);
        m_eeprom.clkWrite(data >> 1 & 1);
        return;
    }
    if (m_cfg.board == 22) {
        if (dir & 2) m_i2c08.scl_(data >> 1 & 1);
        if (dir & 1) m_i2c08.sda(data & 1);
        m_prev_portb = data;
        return;
    }
    if (m_cfg.board == 25) {
        // epo_tetr_game_state::epo_tetr_portb_w: bit 0 clock and bit 1 data of the EEPROM, 4 latches the second pad, 5 shifts it
        if (dir & 1) m_i2c24.scl_(data & 1);
        if (dir & 2) m_i2c24.sda(data >> 1 & 1);
        const uint16_t rise = data & ~m_prev_portb & dir;
        if (rise & 0x10) m_tetrLatch = uint16_t(~(m_inputs >> 16) & 0xff);
        if (rise & 0x20) m_tetrLatch >>= 1;
        m_prev_portb = data;
        return;
    }
    if (m_cfg.board == 12) { switch_bank(data & 7); return; }    // spg2xx_cybrtvfe_game_state::portb_w
    if (m_cfg.board != 0 && (data & 0x40) && m_rxStrobe && !m_rxDrop) m_rxAcked = true;
    if (m_cfg.board != 0) return;
    if ((m_cpu.pc() < 0x2000) && (data != 0x00ff) && (data != 0x0000))
    {
        static const uint8_t banks[32] = {
            // index = ((data >> 11) & 3) << 3 | (data & 7): 0x1000 = bit 12, 0x0800 = bit 11
            0, 1, 2, 3, 16, 17, 18, 19,        // 0x0000..0x0007
            8, 9, 10, 11, 24, 25, 26, 27,      // 0x0800..0x0807
            4, 5, 6, 7, 20, 21, 22, 23,        // 0x1000..0x1007
            12, 13, 14, 15, 28, 29, 30, 31 };  // 0x1800..0x1807
        int idx = (((data >> 11) & 3) << 3) | (data & 7);
        switch_bank(banks[idx]);
    }
}

// ---------------------------------------------------------------------------
// screen
// ---------------------------------------------------------------------------
bool Spg2xxCore::update_partial(int scanline)
{
    if (scanline < m_screen.m_last_partial_scan) return false;
    if (m_screen.m_last_partial_scan == 0 && m_screen.m_last_partial_reset > m_machine.time()) return false;
    int top = std::max(m_screen.m_vis_top, m_screen.m_last_partial_scan);
    int bottom = std::min(m_screen.m_vis_bottom, scanline);
    if (top > bottom) return false;
    if (m_v110) m_v110->render(top, bottom, m_bitmap);
    else m_spg_video.screen_update(top, bottom, m_bitmap);
    m_screen.m_last_partial_scan = scanline + 1;
    return true;
}

void Spg2xxCore::reset_partial_updates()
{
    m_screen.m_last_partial_reset = m_machine.time();
    m_screen.m_last_partial_scan = 0;
    m_scanline0_timer->adjust(m_screen.time_until_pos(0));
}

void Spg2xxCore::vblank_begin()
{
    m_screen.m_vblank_start_time = m_machine.time();
    m_screen.m_vblank_end_time = m_screen.m_vblank_start_time + attotime(0, m_screen.m_vblank_period);
    // video_manager::frame_update -> finish_screen_updates
    update_partial(m_screen.m_vis_bottom);
    memcpy(m_out, m_bitmap, sizeof(m_out));
    m_frameDone = true;
    if (m_v110) m_v110->vblank(1); else m_spg_video.vblank(1);
    m_vblank_begin_timer->adjust(m_screen.time_until_vblank_start());
    m_vblank_end_timer->adjust(m_screen.time_until_vblank_end());
}

void Spg2xxCore::vblank_end()
{
    if (m_v110) m_v110->vblank(0); else m_spg_video.vblank(0);
    m_screen.m_frame_number++;
}

// ---------------------------------------------------------------------------
// frame loop and audio
// ---------------------------------------------------------------------------
// ---------------------------------------------------------------------------
// LeapFrog ClickStart: keyboard and mouse (clickstart_state)
// ---------------------------------------------------------------------------
void Spg2xxCore::csPush(uint8_t b)
{
    if (m_csCount >= sizeof(m_csFifo)) return;
    m_csFifo[(m_csStart + m_csCount) % sizeof(m_csFifo)] = b;
    m_csCount++;
}

void Spg2xxCore::csPacket(const uint8_t* buf)
{
    // six bytes inverted, then the inverted sum
    unsigned sum = 0;
    for (int i = 0; i < 6; i++) { csPush(uint8_t(buf[i] ^ 0xff)); sum += buf[i]; }
    csPush(uint8_t((sum & 0xff) ^ 0xff));
}

void Spg2xxCore::csTick(int)
{
    if (!m_csCount) return;
    m_spg_io.uart_rx(m_csFifo[m_csStart]);
    m_csStart = uint16_t((m_csStart + 1) % sizeof(m_csFifo));
    m_csCount--;
}

void Spg2xxCore::keyEvent(int code, bool down)
{
    if (m_cfg.board != 9) return;
    // key_update: code is the ClickStart key code (letters 0x01-0x1a, digits, space 0x27, ...)
    const uint8_t buf[6] = { 0x00, 0x01, uint8_t(down ? code : 0x3f), 0x2f, 0x01, 0x01 };
    csPacket(buf);
}

void Spg2xxCore::setAnalog(int stick, float x, float y)
{
    if (stick == 2) { m_gunX = x; m_gunY = y; return; }     // the light gun: 0-1 of the picture, negative away from it
    // stick 9: the mouse moved by (x, y) screen pixels; the BIOS moves its pointer about
    // 0.37 pixels per mouse count
    if (stick == 9) { m_csAccX += x * 2.7f; m_csAccY += y * 2.7f; }
}

void Spg2xxCore::csMouseFrame()
{
    // update_mouse_buffer: one packet when the mouse moved or its button changed
    uint8_t button = (m_inputs & 1) ? 0x10 : 0;
    int dx = int(m_csAccX), dy = int(m_csAccY);
    if (!dx && !dy && button == m_csButton) return;
    m_csAccX -= float(dx); m_csAccY -= float(dy);
    dx = std::max(-255, std::min(255, dx));
    dy = std::max(-255, std::min(255, -dy));     // the mouse counts up as it moves away
    m_csButton = button;
    const uint8_t buf[6] = { 0x00, uint8_t(0x01 | button), uint8_t(0x3e | ((dx >> 1) & 0x80)), uint8_t(0x3f | ((dy >> 1) & 0x80)),
                             uint8_t((dx & 0xfe) + 1), uint8_t((dy & 0xfe) + 1) };
    csPacket(buf);
}

void Spg2xxCore::conyFrame()
{
    // Conny's racket and gloves send one byte per swing. Input bits 8-23: the 16 codes of this game's range
    if (m_conyHold) m_conyHold--;
    uint32_t pressed = m_inputs & ~m_conyPrev;
    m_conyPrev = m_inputs;
    for (int c = 0; c < 16; c++)
        if (pressed >> (8 + c) & 1) { m_conyByte = uint8_t(m_cfg.motionBase + c); m_conyHold = 4; }
}

void Spg2xxCore::runFrame()
{
    m_frameDone = false;
    if (m_cfg.board == 9) csMouseFrame();
    if (m_cfg.board == 1 || m_cfg.board == 2) sensorsFrame();
    if (m_cfg.board == 11) conyFrame();
    while (!m_frameDone) {
        m_machine.timeslice(attotime::never());
        m_machine.execute_timers();
    }
    // stereo 70312 Hz -> mono 44.1 kHz (box filter) with a DC blocker
    auto& o = m_spg_audio.m_out;
    for (size_t i = 0; i + 1 < o.size(); i += 2) {
        m_resampleSumL += (o[i] + o[i + 1]) / 2;
        m_resampleN++;
        m_resampleAcc += 44100.0;
        if (m_resampleAcc >= spg2xx_audio_device::STREAM_RATE) {
            m_resampleAcc -= spg2xx_audio_device::STREAM_RATE;
            double v = (double)m_resampleSumL / m_resampleN;
            m_resampleSumL = 0; m_resampleN = 0;
            double y = v - m_dcPrevIn + 0.995 * m_dcPrevOut;
            m_dcPrevIn = v; m_dcPrevOut = y;
            // MAME routes the SoC at 0.5 to each speaker side
            int s = (int)(y * 0.5 * 2.0);
            m_audio.push_back((int16_t)std::max(-32768, std::min(32767, s)));
        }
    }
    o.clear();
    if (m_audio.size() > 44100) m_audio.erase(m_audio.begin(), m_audio.end() - 4096);
}

size_t Spg2xxCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    memcpy(out, m_audio.data(), n * sizeof(int16_t));
    m_audio.erase(m_audio.begin(), m_audio.begin() + n);
    return n;
}

// ---------------------------------------------------------------------------
// save states
// ---------------------------------------------------------------------------
namespace {
struct Writer {
    std::vector<uint8_t>& o;
    template <typename T> void put(const T& v) { const uint8_t* p = (const uint8_t*)&v; o.insert(o.end(), p, p + sizeof(T)); }
    void raw(const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; o.insert(o.end(), b, b + n); }
};
struct Reader {
    const uint8_t* p; const uint8_t* end; bool ok = true;
    template <typename T> void get(T& v) { if (p + sizeof(T) > end) { ok = false; return; } memcpy(&v, p, sizeof(T)); p += sizeof(T); }
    void raw(void* d, size_t n) { if (p + n > end) { ok = false; return; } memcpy(d, p, n); p += n; }
};
}

#define SPG_STATE(X) \
    X(m_ram) X(m_scrollram) X(m_hcompram) X(m_paletteram) X(m_spriteram) X(m_fiq_vector) \
    X(m_current_bank) X(m_rng) X(m_rxPrev) X(m_rxStrobe) X(m_rxAcked) X(m_rxDrop) X(m_rxReady) X(m_rxMsg) X(m_rxNext) X(m_rxCode) X(m_rxBurst) X(m_rxSwing) X(m_prev_porta) X(m_prev_portb) X(m_toggle) X(m_toggle2) X(m_eeprom) \
    X(m_portcToggle) X(m_csFifo) X(m_csStart) X(m_csCount) X(m_csAccX) X(m_csAccY) X(m_csButton) \
    X(m_cpu.m_local_core) \
    X(m_machine.m_basetime) X(m_machine.m_cpu_localtime) X(m_machine.m_seq_counter) \
    X(m_screen.m_vblank_start_time) X(m_screen.m_vblank_end_time) X(m_screen.m_last_partial_scan) X(m_screen.m_last_partial_reset) X(m_screen.m_frame_number) \
    X(m_spg_io.m_io_regs) X(m_spg_io.m_uart_rx_fifo) X(m_spg_io.m_uart_rx_fifo_start) X(m_spg_io.m_uart_rx_fifo_end) X(m_spg_io.m_uart_rx_fifo_count) \
    X(m_spg_io.m_uart_rx_available) X(m_spg_io.m_uart_rx_irq) X(m_spg_io.m_uart_tx_irq) X(m_spg_io.m_spi_tx_fifo) X(m_spg_io.m_spi_tx_fifo_start) \
    X(m_spg_io.m_spi_tx_fifo_end) X(m_spg_io.m_spi_tx_fifo_count) X(m_spg_io.m_spi_tx_buf) X(m_spg_io.m_spi_tx_bit) X(m_spg_io.m_spi_rx_fifo) \
    X(m_spg_io.m_spi_rx_fifo_start) X(m_spg_io.m_spi_rx_fifo_end) X(m_spg_io.m_spi_rx_fifo_count) X(m_spg_io.m_spi_rx_buf) X(m_spg_io.m_spi_rx_bit) \
    X(m_spg_io.m_extint) X(m_spg_io.m_timer_a_preload) X(m_spg_io.m_timer_b_preload) X(m_spg_io.m_timer_b_divisor) X(m_spg_io.m_timer_b_tick_rate) \
    X(m_spg_io.m_2khz_divider) X(m_spg_io.m_1khz_divider) X(m_spg_io.m_4hz_divider) X(m_spg_io.m_uart_baud_rate) X(m_spg_io.m_spi_rate) \
    X(m_spg_io.m_sio_bits_remaining) X(m_spg_io.m_sio_writing) \
    X(m_spg_video.m_video_regs) \
    X(m_renderer.m_video_regs_1c) X(m_renderer.m_video_regs_1d) X(m_renderer.m_video_regs_1e) X(m_renderer.m_video_regs_2a) \
    X(m_renderer.m_video_regs_30) X(m_renderer.m_video_regs_3c) X(m_renderer.m_video_regs_42) X(m_renderer.m_ycmp_table) X(m_renderer.m_linebuf) \
    X(m_spg_sysdma.m_dma_regs) \
    X(m_spg_audio.m_audio_regs) X(m_spg_audio.m_audio_phase_regs) X(m_spg_audio.m_audio_ctrl_regs) X(m_spg_audio.m_sample_shift) \
    X(m_spg_audio.m_sample_count) X(m_spg_audio.m_channel_rate) X(m_spg_audio.m_channel_rate_accum) X(m_spg_audio.m_rampdown_frame) \
    X(m_spg_audio.m_envclk_frame) X(m_spg_audio.m_envelope_addr) X(m_spg_audio.m_audio_curr_beat_base_count) X(m_spg_audio.m_adpcm) \
    X(m_spg_audio.m_adpcm36_state) X(m_spg_audio.m_stream_samples) \
    X(m_bitmap)

// the save memory on its own: kept between sessions
bool Spg2xxCore::mediaInsert(int, const std::string& path, std::string& error)
{
    size_t n;
    uint8_t* d = saveChip(n);
    if (!d) { error = "No save memory"; return false; }
    FILE* f = path.empty() ? nullptr : fopen(path.c_str(), "rb");
    if (!f) return true;
    std::vector<uint8_t> buf(n);
    if (fread(buf.data(), 1, n, f) == n) memcpy(d, buf.data(), n);
    fclose(f);
    return true;
}

bool Spg2xxCore::mediaSave(int, const std::string& path)
{
    size_t n;
    const uint8_t* d = saveChip(n);
    if (!d) return false;
    FILE* f = fopen(path.c_str(), "wb");
    if (!f) return false;
    bool ok = fwrite(d, 1, n, f) == n;
    fclose(f);
    return ok;
}

bool Spg2xxCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    Writer w{out};
    w.put((uint32_t)0x32475053);   // 'SPG2'
#define PUTX(v) w.raw(&v, sizeof(v));
    SPG_STATE(PUTX)
#undef PUTX
    if (m_v110) { w.raw(&m_v110->s, sizeof(m_v110->s)); w.put(m_conyPrev); w.put(m_conyByte); w.put(m_conyHold); }
    if (m_cfg.i2cSave) w.put(m_i2c24);
    if (m_cfg.board == 15 || m_cfg.board == 22) w.put(m_i2c08);
    if (m_cfg.board == 20) w.put(m_eep16);
    if (m_cfg.board == 25) { w.put(m_i2c24); w.put(m_tetrLatch); w.put(m_prev_portb); }
    if (!m_sram.empty()) w.raw(m_sram.data(), m_sram.size() * 2);
    for (auto* t : m_machine.m_timers) {
        w.put(t->m_start); w.put(t->m_expire); w.put(t->m_period); w.put(t->m_param); w.put(t->m_enabled); w.put(t->m_seq);
    }
    return true;
}

bool Spg2xxCore::loadState(const std::vector<uint8_t>& in)
{
    Reader r{in.data(), in.data() + in.size()};
    uint32_t magic = 0; r.get(magic);
    if (magic != 0x32475053) return false;
#define GETX(v) r.raw(&v, sizeof(v));
    SPG_STATE(GETX)
#undef GETX
    if (m_v110) { r.raw(&m_v110->s, sizeof(m_v110->s)); r.get(m_conyPrev); r.get(m_conyByte); r.get(m_conyHold); m_v110->rebuildPalette(); }
    if (m_cfg.i2cSave) r.get(m_i2c24);
    if (m_cfg.board == 15 || m_cfg.board == 22) r.get(m_i2c08);
    if (m_cfg.board == 20) r.get(m_eep16);
    if (m_cfg.board == 25) { r.get(m_i2c24); r.get(m_tetrLatch); r.get(m_prev_portb); }
    if (!m_sram.empty()) r.raw(m_sram.data(), m_sram.size() * 2);
    for (auto* t : m_machine.m_timers) {
        r.get(t->m_start); r.get(t->m_expire); r.get(t->m_period); r.get(t->m_param); r.get(t->m_enabled); r.get(t->m_seq);
    }
    m_machine.m_head_dirty = true;
    m_renderer.m_brightness_or_saturation_dirty = true;
    m_spg_audio.m_out.clear();
    m_audio.clear();
    return r.ok && r.p == r.end;
}
