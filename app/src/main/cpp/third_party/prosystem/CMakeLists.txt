# ProSystem (GPL-2.0-or-later; Greg Stanton; its sound chip Pokey.c is Ron Fries' under the LGPL-2, BupChip Osman Celimli's under
# the zlib licence), libretro edition, as a shared library of its own seen through pp/prosystem_api.c only.
set(PSY ${CMAKE_CURRENT_LIST_DIR})
set(PSY_COMMON ${PSY}/../nestopia/libretro/libretro-common)
file(GLOB PSY_SOURCES CONFIGURE_DEPENDS ${PSY}/core/*.c ${PSY}/bupboop/coretone/*.c)
list(REMOVE_ITEM PSY_SOURCES ${PSY}/core/libretro.c)
file(GLOB_RECURSE PSY_C CONFIGURE_DEPENDS ${PSY_COMMON}/*.c)
add_library(prosystem SHARED ${PSY_SOURCES} ${PSY_C} ${PSY}/pp/file_stream_transforms.c ${PSY}/pp/prosystem_api.c)
target_include_directories(prosystem PRIVATE ${PSY}/pp ${PSY}/core ${PSY}/bupboop ${PSY} ${PSY_COMMON}/include ${PSY}/../libretro_api)
target_compile_definitions(prosystem PRIVATE __LIBRETRO__ HAVE_NO_LANGEXTRA NDEBUG)
target_compile_options(prosystem PRIVATE -O2 -w -fsigned-char -fvisibility=hidden)
target_link_libraries(prosystem PRIVATE m)
target_link_options(prosystem PRIVATE -Wl,-Bsymbolic -Wl,--gc-sections -Wl,--version-script=${PSY}/../libretro_api/only_api.map)
