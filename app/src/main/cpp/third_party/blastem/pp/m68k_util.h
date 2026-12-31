/* PocketPlug - what the 68000's instructions use of m68k_util.c, for the files split68k.py makes */
#pragma GCC visibility push(hidden)
void m68k_read_8(m68k_context *context);
void m68k_read_16(m68k_context *context);
void m68k_write_8(m68k_context *context);
void m68k_rmw_writeback(m68k_context *context);
void m68k_write_16(m68k_context *context);
void m68k_sync_cycle(m68k_context *context, uint32_t target_cycle);
void m68k_divu_(m68k_context *context, uint32_t dividend_reg, uint32_t divisor);
void m68k_divs_(m68k_context *context, uint32_t dividend_reg, uint32_t divisor);
#pragma GCC visibility pop
#define divu m68k_divu_
#define divs m68k_divs_
