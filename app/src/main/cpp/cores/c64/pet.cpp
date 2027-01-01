// PocketPlug - Commodore PET 2001, PET 4032 and CBM 8032, on VICE (see pet.h)
// SPDX-License-Identifier: GPL-2.0-or-later

#define V(name) vpet_##name
#define VICE_PET
#include "../../third_party/vice_pet/pp/vpet_api.h"
#include "pet.h"
#define VICE_CORE PetCore
#include "vice_core_impl.inc"
