# KEGS (GPL-3.0), as a shared library of its own seen through pp/pp_kegs.c only, which takes in all of its files.
# Neither the Apple IIGS's ROM nor its letters are here: PocketPlug hands over the user's own.
set(KEGS ${CMAKE_CURRENT_LIST_DIR})
file(GLOB KEGS_PARTS CONFIGURE_DEPENDS ${KEGS}/src/*.c ${KEGS}/src/*.h ${KEGS}/pp/*.h)
set_source_files_properties(${KEGS}/pp/pp_kegs.c PROPERTIES OBJECT_DEPENDS "${KEGS_PARTS}")
add_library(kegs SHARED ${KEGS}/pp/pp_kegs.c)
target_include_directories(kegs PRIVATE ${KEGS}/src ${KEGS}/pp)
target_compile_definitions(kegs PRIVATE NDEBUG)
target_compile_options(kegs PRIVATE -O2 -w -std=gnu11 -fsigned-char -fvisibility=hidden -fno-strict-aliasing)
target_link_libraries(kegs PRIVATE m)
target_link_options(kegs PRIVATE -Wl,-Bsymbolic -Wl,--gc-sections -Wl,--version-script=${KEGS}/../libretro_api/only_api.map)
