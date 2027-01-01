# mGBA (MPL-2.0; Jeffrey Pfau), libretro edition, as a shared library of its own seen through pp/mgba_api.c only
set(MGB ${CMAKE_CURRENT_LIST_DIR})
file(GLOB_RECURSE MGB_SOURCES CONFIGURE_DEPENDS ${MGB}/src/*.c)
add_library(mgba SHARED ${MGB_SOURCES} ${MGB}/pp/mgba_api.c)
target_include_directories(mgba PRIVATE ${MGB}/pp ${MGB}/src ${MGB}/include ${MGB}/../libretro_api)
target_compile_definitions(mgba PRIVATE COLOR_16_BIT COLOR_5_6_5 DISABLE_THREADING ENABLE_DIRECTORIES ENABLE_VFS ENABLE_VFS_FD HAVE_LOCALE HAVE_LOCALTIME_R
    HAVE_REALPATH HAVE_USELOCALE HAVE_STRDUP HAVE_STRNDUP HAVE_VASPRINTF MGBA_STANDALONE MINIMAL_CORE=2 M_CORE_GB M_CORE_GBA
    M_PI=3.14159265358979323846 _GNU_SOURCE __LIBRETRO__ HAVE_NO_LANGEXTRA NDEBUG)
target_compile_options(mgba PRIVATE -O2 -w -fwrapv -fvisibility=hidden -std=gnu11)
target_link_options(mgba PRIVATE -Wl,-Bsymbolic -Wl,--gc-sections -Wl,--version-script=${MGB}/../libretro_api/only_api.map)
if(ANDROID)
    target_compile_definitions(mgba PRIVATE HAVE_STRLCPY HAVE_STRTOF_L)
endif()
target_link_libraries(mgba PRIVATE m)
