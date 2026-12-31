/* PocketPlug: there are no menus in here, only the drive's light, which nobody asks for. SPDX-License-Identifier: GPL-2.0-or-later */
#pragma once
#include <stdbool.h>
static inline void retro_ui_set_led(bool on) { (void)on; }
static inline void retro_show_statusbar(void) {}
