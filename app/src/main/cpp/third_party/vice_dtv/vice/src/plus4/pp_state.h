/* PocketPlug: what VICE's own snapshots leave out of the Plus/4 (the TED's timers, sound and fetch state, its
   ports and the 1551's interface), added in a module of its own. Each file hands its statics to f.
   SPDX-License-Identifier: GPL-2.0-or-later */
#ifndef PP_STATE_H
#define PP_STATE_H
#include <stddef.h>

typedef int (*pp_state_fn)(void *p, size_t n);

int pp_timer_state(pp_state_fn f);
void pp_timer_loaded(void);
int pp_sound_state(pp_state_fn f);
int pp_tcbm_state(pp_state_fn f);
int pp_ports_state(pp_state_fn f);
int pp_pio1_state(pp_state_fn f);
int pp_glue1551_state(pp_state_fn f);
void pp_glue1551_loaded(void);
#endif
