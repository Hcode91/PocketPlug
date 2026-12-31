# Caprice32 (GPL-2.0-or-later), as a shared library of its own seen through pp/cap32_api.c only.
# None of the CPC's ROMs are here: upstream has them built in, PocketPlug hands over the user's own.
set(C32 ${CMAKE_CURRENT_LIST_DIR})
file(GLOB_RECURSE C32_SOURCES CONFIGURE_DEPENDS ${C32}/cap32/*.c ${C32}/libretro-common/*.c)
add_library(cap32 SHARED ${C32_SOURCES} ${C32}/pp/cap32_api.c)
target_include_directories(cap32 PRIVATE ${C32} ${C32}/cap32 ${C32}/pp ${C32}/libretro-common/include ${C32}/../libretro_api)
target_compile_definitions(cap32 PRIVATE __LIBRETRO__ NDEBUG)
target_compile_options(cap32 PRIVATE -O2 -w -fsigned-char $<$<C_COMPILER_ID:Clang>:-Wno-error=incompatible-function-pointer-types> -Wno-error=incompatible-pointer-types -Wno-error=int-conversion -Wno-error=implicit-function-declaration -fvisibility=hidden -fno-strict-aliasing -std=gnu99)
target_link_libraries(cap32 PRIVATE m $<$<BOOL:${ANDROID}>:log>)
target_link_options(cap32 PRIVATE -Wl,-Bsymbolic -Wl,--gc-sections -Wl,--version-script=${C32}/../libretro_api/only_api.map)
