/* PocketPlug: stand-in for budboot, the free start program Virtual Jaguar can use instead of the console's. It isn't here.
 * SPDX-License-Identifier: GPL-3.0-or-later */
#pragma once
#include <stdint.h>
#include <boolean.h>
#define BUDBOOT_PARK_PC 0x00E002C8UL
static inline void BudbootStage(uint8_t* window) { (void)window; }
static inline bool BudbootIsStaged(const uint8_t* window) { (void)window; return false; }
