// PocketPlug - Commodore 16 and Commodore Plus/4, on VICE (see pet.h)
// SPDX-License-Identifier: GPL-2.0-or-later

#define V(name) vpl4_##name
#define VICE_PLUS4
#include "../../third_party/vice_plus4/pp/vpl4_api.h"
#include "pet.h"
#define VICE_CORE Plus4Core
#include "vice_core_impl.inc"
