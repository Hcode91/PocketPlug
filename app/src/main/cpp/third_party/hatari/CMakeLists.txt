# Hatari (GPL-2.0-or-later; Thomas Huth, Nicolas Pomarede, Eero Tamminen and others), its libretro edition, as a shared library of its
# own seen through pp/hatari_api.c only. The processor is WinUAE's; of the variants gencpu makes only the exact 68000 is here (cpu/cpustbl.c).
# No TOS is here: PocketPlug hands over the user's own.
set(HAT ${CMAKE_CURRENT_LIST_DIR})
file(GLOB HAT_SOURCES CONFIGURE_DEPENDS ${HAT}/*.c ${HAT}/cpu/*.c ${HAT}/cpu/softfloat/*.c ${HAT}/cpu/machdep/*.c ${HAT}/floppies/*.c ${HAT}/debug/*.c ${HAT}/falcon/*.c ${HAT}/retro/*.c)
# (included by others)
list(FILTER HAT_SOURCES EXCLUDE REGEX "(cartData|faketosData|symbols-common)\\.c$")
add_library(hatari SHARED ${HAT_SOURCES} ${HAT}/pp/hatari_api.c)
target_include_directories(hatari PRIVATE ${HAT}/pp ${HAT}/includes ${HAT}/debug ${HAT}/falcon ${HAT}/cpu ${HAT}/cpu/softfloat ${HAT} ${HAT}/../nestopia/libretro/libretro-common/include ${HAT}/../libretro_api)
target_compile_definitions(hatari PRIVATE LIBRETRO _GNU_SOURCE NDEBUG)
target_compile_options(hatari PRIVATE -O2 -w -fwrapv -fsigned-char -fvisibility=hidden -std=gnu99 -fno-strict-aliasing)
target_link_libraries(hatari PRIVATE m z)
target_link_options(hatari PRIVATE -Wl,-Bsymbolic -Wl,--gc-sections -Wl,--version-script=${HAT}/../libretro_api/only_api.map)
