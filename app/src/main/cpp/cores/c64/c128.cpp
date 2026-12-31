// PocketPlug - Commodore 128, on VICE (see c64.h)
// SPDX-License-Identifier: GPL-2.0-or-later

#define V(name) v128_##name
#define VICE_C128
#include "../../third_party/vice_c128/pp/v128_api.h"
#include "c64.h"
#define VICE_CORE C128Core
#include "vice_core_impl.inc"
