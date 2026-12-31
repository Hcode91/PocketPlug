# blueMSX (GPL-2.0-or-later as a whole; see license.txt), libretro edition, as a shared library of its own seen through
# pp/bluemsx_api.c only. None of its system files are here (no BIOS, not the free ones either): only its list of cartridges,
# which says what board each has.
set(BMX ${CMAKE_CURRENT_LIST_DIR})
file(GLOB_RECURSE BMX_SOURCES CONFIGURE_DEPENDS ${BMX}/Src/*.c ${BMX}/Src/*.cpp ${BMX}/Src/*.cc ${BMX}/libretro-common/*.c)
list(FILTER BMX_SOURCES EXCLUDE REGEX "/ziphelper\\.c$")
add_library(bluemsx SHARED ${BMX_SOURCES} ${BMX}/libretro.c ${BMX}/pp/bluemsx_api.c)
target_include_directories(bluemsx PRIVATE ${BMX} ${BMX}/pp ${BMX}/libretro-common/include ${BMX}/../libretro_api)
foreach(d Arch Bios Board BuildInfo Common Debugger Emulator IoDevice Language Media Memory Resources SoundChips Unzip Utils VideoChips VideoRender Z80 Input Libretro)
    target_include_directories(bluemsx PRIVATE ${BMX}/Src/${d})
endforeach()
target_compile_definitions(bluemsx PRIVATE __LIBRETRO__ SINGLE_THREADED VIDEO_COLOR_TYPE_RGB565 Z80_CUSTOM_CONFIGURATION NDEBUG HAVE_NO_LANGEXTRA)
target_compile_options(bluemsx PRIVATE -O2 -w -fsigned-char $<$<AND:$<C_COMPILER_ID:Clang>,$<COMPILE_LANGUAGE:C>>:-Wno-error=incompatible-function-pointer-types> $<$<COMPILE_LANGUAGE:C>:-Wno-error=incompatible-pointer-types> $<$<COMPILE_LANGUAGE:C>:-Wno-error=int-conversion> -fvisibility=hidden -fno-strict-aliasing $<$<COMPILE_LANGUAGE:C>:-std=gnu99>)
set_source_files_properties(${BMX}/pp/bluemsx_api.c PROPERTIES COMPILE_DEFINITIONS "BMX_XML=\"${BMX}/db/msxromdb.xml\"" OBJECT_DEPENDS ${BMX}/db/msxromdb.xml)
target_link_libraries(bluemsx PRIVATE z m)
target_link_options(bluemsx PRIVATE -Wl,-Bsymbolic -Wl,--gc-sections -Wl,--version-script=${BMX}/../libretro_api/only_api.map)
