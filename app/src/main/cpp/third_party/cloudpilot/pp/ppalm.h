// PocketPlug's door into CloudpilotEmu: one Palm at a time, plain C
// SPDX-License-Identifier: GPL-3.0-or-later
#pragma once
#include <cstddef>
#include <cstdint>

extern "C" {
#pragma GCC visibility push(default)
// device: "PalmM515", "PalmVx" ...; the ROM is copied. 0 = started, else why not
const char* ppalm_open(const uint8_t* rom, size_t size, const char* device);
void ppalm_close();
// runs this long and writes the sound of it (44100 Hz mono), returns how many samples; false in *ok = it crashed
size_t ppalm_run(double seconds, int16_t* out, size_t max, bool* ok);
void ppalm_size(int* w, int* h);
// 0xAARRGGBB, w x h; false = the screen is off (nothing written)
bool ppalm_frame(uint32_t* out, bool colour);
void ppalm_pen(int x, int y, bool down);
void ppalm_button(int id, bool down);     // 0-3 application keys, 4 up, 5 down, 6 power
void ppalm_key(int c);                    // a typed character (Latin-1)
void ppalm_reset(int kind);               // 0 soft, 1 without extensions, 2 hard (everything is wiped)
bool ppalm_ready();                       // Palm OS runs programs
bool ppalm_setup_done();                  // ... and the first-time setup is over
int ppalm_install(const uint8_t* file, size_t size);   // 1 done, 2 wants a reset, below 0 failed
bool ppalm_launch(const char* name);      // a database name
void ppalm_autooff(unsigned seconds);     // 0 = it never turns itself off
void ppalm_clock();                       // its clock and date are the phone's again
// a state: its size (0 = it can't now), then the state itself
size_t ppalm_save_size();
bool ppalm_save(uint8_t* out, size_t n);
bool ppalm_load(const uint8_t* p, size_t n);
#pragma GCC visibility pop
}
