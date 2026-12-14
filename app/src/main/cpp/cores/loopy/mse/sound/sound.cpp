/*
Casio Loopy sound implementation by kasami, 2023-2024.
Features a reverse-engineered uPD937 synth engine, MIDI retiming, EQ filtering and resampling.

This implementation is INCOMPLETE, but mostly sufficient for Loopy emulation running original game
software. It is missing playback of the internal demo tune (used by some games) and rhythm presets
(not used) as the formats are currently unknown, and the synth core also lacks some small details.

The code is messy and will probably stay that way until a more complete implementation (standalone
uPD937 library?) replaces it in the future. It was ported from a Java prototype, and may have some
inefficiencies and things that aren't structured well for C++.

Game support notes:
- PC Collection title screen goes a bit fast and some sounds get stuck (timing issue?)
- Wanwan has no PCM sample support, and seems to crackle on dialog sfx (same timing issue?)
*/

// PocketPlug: SDL's audio device replaced by Sound::render, which the core calls after each frame.
// Changed from LoopyMSE (GPL-3.0), src/sound/sound.cpp.
#include "../common/wordops.h"
#include "../core/timing.h"
#include "../log/log.h"
#include "loopysound.h"
#include "sound.h"

#include <algorithm>
#include <cstring>
#include <memory>
#include <vector>

namespace Sound
{

static Timing::FuncHandle timeref_func;
static Timing::EventHandle timeref_ev;

static std::unique_ptr<LoopySound::LoopySound> sound_engine;

static int sample_rate = TARGET_SAMPLE_RATE;
static int buffer_size = 800;

static bool mute = false;
static float volume_level;	// Automatically managed by mute

static void timeref(uint64_t param, int cycles_late);

void initialize(std::vector<uint8_t>& sound_rom)
{
	volume_level = 0;
	mute = false;
	if (!sound_rom.empty())
	{
		sound_engine = std::make_unique<LoopySound::LoopySound>(sound_rom, (float)sample_rate, buffer_size);

		if (TIMEREF_ENABLE)
		{
			timeref_func = Timing::register_func("Sound::timeref", timeref);
			timeref(0, 0);
		}
	}
}

void shutdown()
{
	sound_engine = nullptr;
}

uint8_t ctrl_read8(uint32_t addr) { (void)addr; return 0; }
uint16_t ctrl_read16(uint32_t addr) { (void)addr; return 0; }
uint32_t ctrl_read32(uint32_t addr) { (void)addr; return 0; }
void ctrl_write8(uint32_t addr, uint8_t value) { (void)addr; (void)value; }

void ctrl_write16(uint32_t addr, uint16_t value)
{
	value &= 0xFFF;
	if (sound_engine)
	{
		sound_engine->set_control_register(value);
	}
}

void ctrl_write32(uint32_t addr, uint32_t value)
{
	WRITE_DOUBLEWORD(ctrl, addr, value);
}

void midi_byte_in(uint8_t value)
{
	if (sound_engine)
	{
		sound_engine->midi_in((char)value);
	}
}

void set_mute(bool mute_in)
{
	mute = mute_in;
}

static void timeref(uint64_t param, int cycles_late)
{
	(void)param;
	constexpr static int cycles_per_timeref = Timing::F_CPU / TIMEREF_FREQUENCY;
	Timing::UnitCycle timeref_cycles = Timing::convert_cpu(cycles_per_timeref - cycles_late);
	timeref_ev = Timing::add_event(timeref_func, timeref_cycles, 0, Timing::CPU_TIMER);

	constexpr static float timeref_period = 1.f / TIMEREF_FREQUENCY;
	sound_engine->time_reference(timeref_period);
}

static void update_volume_level()
{
	float delta = 1000.f / (sample_rate * MUTE_FADE_MS);
	if (mute) delta = -delta;
	volume_level = std::clamp(volume_level + delta, 0.f, 1.f);
}

void render(int16_t* out, int count)
{
	float tmp[2];
	for (int i = 0; i < count; i++)
	{
		float v = 0;
		if (sound_engine)
		{
			update_volume_level();
			sound_engine->gen_sample(tmp);
			v = (tmp[0] + tmp[1]) * 0.5f * volume_level;
		}
		int s = int(v * 32767.f);
		out[i] = int16_t(s < -32768 ? -32768 : s > 32767 ? 32767 : s);
	}
}

// The MSM665x speech samples aren't loaded (see msm665x.cpp)
void wav_queue(std::string path, float volume) { (void)path; (void)volume; }
void wav_stop() {}

}  // namespace Sound
