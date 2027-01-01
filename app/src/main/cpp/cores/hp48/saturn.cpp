// PocketPlug - Saturn CPU: see saturn.h
// SPDX-License-Identifier: BSD-3-Clause
#include "saturn.h"

enum { R0, R1, R2, R3, R4, A, B, C, D, I };      // (I: an invalid one)

#define XM 1 // external Modules missing
#define SB 2 // Sticky bit
#define SR 4 // Service Request
#define MP 8 // Module Pulled

#define ASSERT_LINE 1
#define logerror(...) do { } while (false)
#define LOG(...) do { } while (false)

#if defined(__GNUC__)
#pragma GCC diagnostic ignored "-Wunused-variable"
#pragma GCC diagnostic ignored "-Wunused-parameter"
#pragma GCC diagnostic ignored "-Wunused-const-variable"
#endif

#include "satops.ipp"
#include "sattable.ipp"

void saturn_device::saturn_take_irq()
{
	m_in_irq = 1;       /* reset by software, using RTI */
	m_pending_irq = 0;
	m_icount -= 7;
	saturn_push(m_pc);
	m_pc = IRQ_ADDRESS;
}

void saturn_device::pulse(int line)
{
	if (line == SATURN_NMI_LINE) m_pending_irq = 1;
	else if (line == SATURN_IRQ_LINE) { if (m_irq_enable) m_pending_irq = 1; }
	else m_sleeping = 0;
}

void saturn_device::run(int cycles)
{
	m_icount += cycles;
	while (m_icount > 0)
	{
		if (m_sleeping) { m_icount = 0; return; }
		m_oldpc = m_pc;
		if (m_pending_irq && !m_in_irq) saturn_take_irq();
		saturn_instruction();
	}
}
