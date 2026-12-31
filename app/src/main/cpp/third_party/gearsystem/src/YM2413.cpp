/*
 * PocketPlug: a silent stand-in for Gearsystem's YM2413 (the Japanese Master System's FM sound), whose OPLL
 * emulation has a non-commercial licence. It keeps time with the rest, so that the mixer gets as many samples.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

#include "YM2413.h"

YM2413::YM2413()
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
}

void YM2413::Write(u8, u8) {}
u8 YM2413::Read() { return 0xFF; }
u8 YM2413::GetSelectedRegister() const { return 0; }
void YM2413::Tick(unsigned int clockCycles) { m_ElapsedCycles += clockCycles; }

int YM2413::EndFrame(s16* pSampleBuffer)
{
    Sync();
    int ret = 0;
    if (IsValidPointer(pSampleBuffer))
    {
        ret = m_iBufferIndex;
        memset(pSampleBuffer, 0, sizeof(s16) * m_iBufferIndex);
    }
    m_iBufferIndex = 0;
    return ret;
}

void YM2413::Enable(bool bEnabled) { Sync(); m_bEnabled = bEnabled; }

void YM2413::Sync()
{
    s64 total = (s64)m_iSampleCounter + ((s64)m_ElapsedCycles * m_iSampleRateFactor);
    m_iSampleCounter = (int)(total & ((1 << kYM2413SampleAccuracy) - 1));
    for (int i = (int)(total >> kYM2413SampleAccuracy); i > 0; i--)
        if ((m_iBufferIndex += 2) >= GS_AUDIO_BUFFER_SIZE)
            m_iBufferIndex = 0;
    m_ElapsedCycles = 0;
}

void YM2413::SaveState(std::ostream& stream)
{
    stream.write(reinterpret_cast<const char*>(&m_iSampleCounter), sizeof(int));
    stream.write(reinterpret_cast<const char*>(&m_bEnabled), sizeof(bool));
}

void YM2413::ValidateState()
{
    if ((m_iSampleCounter < 0) || (m_iSampleCounter >= (1 << kYM2413SampleAccuracy)))
        m_iSampleCounter = 0;
    m_iBufferIndex = m_ElapsedCycles = 0;
}

void YM2413::LoadState(std::istream& stream, int)
{
    stream.read(reinterpret_cast<char*>(&m_iSampleCounter), sizeof(int));
    stream.read(reinterpret_cast<char*>(&m_bEnabled), sizeof(bool));
    ValidateState();
}

void YM2413::LoadStateV1(std::istream&) { ValidateState(); }
