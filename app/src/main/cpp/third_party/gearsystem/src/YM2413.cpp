/*
 * PocketPlug: Gearsystem's YM2413 (the Japanese Master System's FM sound) on ymfm's OPLL instead of emu2413's, which has
 * a non-commercial licence. In a Game Gear, which has no such chip, it only keeps time with the rest for the mixer.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

#include "YM2413.h"

YM2413::YM2413() : m_bPresent(false), m_Chip(m_Interface)
{
    m_pBuffer = NULL;
    m_iCycleCounter = m_iSampleCounter = m_iBufferIndex = m_ElapsedCycles = m_iClockRate = m_iSampleRateFactor = 0;
    m_RegisterF2 = 0; m_CurrentSample = 0; m_bEnabled = false;
}

YM2413::~YM2413() { SafeDeleteArray(m_pBuffer); }

void YM2413::Init(int clockRate)
{
    m_pBuffer = new s16[GS_AUDIO_BUFFER_SIZE];
    Reset(clockRate);
}

void YM2413::Reset(int clockRate)
{
    m_iClockRate = clockRate;
    m_iSampleRateFactor = (int)(((s64)GS_AUDIO_SAMPLE_RATE * (1 << kYM2413SampleAccuracy) + (m_iClockRate / 2)) / m_iClockRate);
    m_ElapsedCycles = m_iCycleCounter = m_iSampleCounter = m_iBufferIndex = 0;
    m_RegisterF2 = 0; m_CurrentSample = 0; m_bEnabled = false;
    memset(m_pBuffer, 0, sizeof(s16) * GS_AUDIO_BUFFER_SIZE);
    m_Chip.reset();
}

void YM2413::Write(u8 port, u8 value)
{
    if (!m_bPresent) return;
    if (port == 0xF2) { m_RegisterF2 = value; return; }
    if (port & 1) { Sync(); m_Chip.write_data(value); } else { m_Chip.write_address(value); }
}

// a game finds the chip by reading back the two bits it wrote to F2
u8 YM2413::Read() { return m_bPresent ? (m_RegisterF2 & 0x03) : 0xFF; }
u8 YM2413::GetSelectedRegister() const { return 0; }
void YM2413::Tick(unsigned int clockCycles) { m_ElapsedCycles += clockCycles; }

int YM2413::EndFrame(s16* pSampleBuffer)
{
    Sync();
    int ret = 0;
    if (IsValidPointer(pSampleBuffer))
    {
        ret = m_iBufferIndex;
        memcpy(pSampleBuffer, m_pBuffer, sizeof(s16) * m_iBufferIndex);
   }
    m_iBufferIndex = 0;
    return ret;
}

void YM2413::Enable(bool bEnabled) { Sync(); m_bEnabled = bEnabled; }

void YM2413::Sync()
{
    if (!m_bEnabled || !m_bPresent)
    {
        s64 total = (s64)m_iSampleCounter + ((s64)m_ElapsedCycles * m_iSampleRateFactor);
        m_iSampleCounter = (int)(total & ((1 << kYM2413SampleAccuracy) - 1));
        for (int i = (int)(total >> kYM2413SampleAccuracy); i > 0; i--) WriteSample(0);
        m_ElapsedCycles = 0;
        return;
    }
    // the chip makes a sample every 72 clocks; each sound card sample is what its share of them came to
    for (; m_ElapsedCycles > 0; m_ElapsedCycles--)
    {
        if (++m_iCycleCounter >= 72)
        {
            m_iCycleCounter = 0;
            ymfm::ym2413::output_data out;
            m_Chip.generate(&out);
            int mix = (out.data[0] + out.data[1]) * 2;
            m_CurrentSample = (s16)(mix > 32767 ? 32767 : mix < -32768 ? -32768 : mix);
        }
        if ((m_iSampleCounter += m_iSampleRateFactor) >= (1 << kYM2413SampleAccuracy))
        {
            m_iSampleCounter -= 1 << kYM2413SampleAccuracy;
            WriteSample(m_CurrentSample);
        }
    }
}

INLINE void YM2413::WriteSample(s16 sample)
{
    m_pBuffer[m_iBufferIndex] = m_pBuffer[m_iBufferIndex + 1] = sample;
    if ((m_iBufferIndex += 2) >= GS_AUDIO_BUFFER_SIZE)
        m_iBufferIndex = 0;
}

void YM2413::SaveState(std::ostream& stream)
{
    stream.write(reinterpret_cast<const char*>(&m_iSampleCounter), sizeof(int));
    stream.write(reinterpret_cast<const char*>(&m_bEnabled), sizeof(bool));
    if (!m_bPresent) return;
    std::vector<uint8_t> chip;
    ymfm::ymfm_saved_state state(chip, true);
    m_Chip.save_restore(state);
    u32 size = (u32)chip.size();
    stream.write(reinterpret_cast<const char*>(&m_iCycleCounter), sizeof(int));
    stream.write(reinterpret_cast<const char*>(&m_RegisterF2), sizeof(u8));
    stream.write(reinterpret_cast<const char*>(&m_CurrentSample), sizeof(s16));
    stream.write(reinterpret_cast<const char*>(&size), sizeof(size));
    stream.write(reinterpret_cast<const char*>(chip.data()), size);
}

void YM2413::ValidateState()
{
    if ((m_iSampleCounter < 0) || (m_iSampleCounter >= (1 << kYM2413SampleAccuracy)))
        m_iSampleCounter = 0;
    if ((m_iCycleCounter < 0) || (m_iCycleCounter >= 72))
        m_iCycleCounter = 0;
    m_iBufferIndex = m_ElapsedCycles = 0;
}

void YM2413::LoadState(std::istream& stream, int)
{
    stream.read(reinterpret_cast<char*>(&m_iSampleCounter), sizeof(int));
    stream.read(reinterpret_cast<char*>(&m_bEnabled), sizeof(bool));
    if (m_bPresent)
    {
        u32 size = 0;
        stream.read(reinterpret_cast<char*>(&m_iCycleCounter), sizeof(int));
        stream.read(reinterpret_cast<char*>(&m_RegisterF2), sizeof(u8));
        stream.read(reinterpret_cast<char*>(&m_CurrentSample), sizeof(s16));
        stream.read(reinterpret_cast<char*>(&size), sizeof(size));
        if (stream && size > 0 && size < 0x10000)
        {
            std::vector<uint8_t> chip(size);
            stream.read(reinterpret_cast<char*>(chip.data()), size);
            ymfm::ymfm_saved_state state(chip, false);
            m_Chip.save_restore(state);
        }
    }
    ValidateState();
}

void YM2413::LoadStateV1(std::istream&) { ValidateState(); }
