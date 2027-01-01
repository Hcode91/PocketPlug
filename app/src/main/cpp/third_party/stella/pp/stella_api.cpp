// PocketPlug's door into Stella. SPDX-License-Identifier: GPL-2.0-or-later
#include "libretro.cxx"
#include "pp_retro.h"
extern "C" {
PP_RETRO_API(pp_stella_api)
// what the cartridge database plugs in on the left (bits 0-1) and right (2-3): 0 a joystick, 1 paddles, 2 a keypad
__attribute__((visibility("default"))) int pp_stella_controllers_api(void)
{
    if (!console) return 0;
    auto kind = [](Controller::Type t) { return t == Controller::Paddles ? 1 : t == Controller::Keyboard ? 2 : 0; };
    return kind(left_controller_type) | kind(right_controller_type) << 2;
}
}
