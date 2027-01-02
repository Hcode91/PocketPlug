cmake_minimum_required(VERSION 3.22.1)
project(pocketplug C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
if (NOT CMAKE_BUILD_TYPE STREQUAL "Debug")
    set(CMAKE_CXX_FLAGS_RELEASE "-O3")
endif()
# Emulation is CPU-bound: optimise even in debug APKs
set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -O3 -fno-exceptions -fno-rtti")

file(GLOB_RECURSE CORE_SOURCES CONFIGURE_DEPENDS
    ${CMAKE_CURRENT_SOURCE_DIR}/common/*.cpp
    ${CMAKE_CURRENT_SOURCE_DIR}/cores/*.cpp)

# UNIX PC (3B1): FreeBee (GPL-3) and Musashi (MIT) are C
set(UNIXPC ${CMAKE_CURRENT_SOURCE_DIR}/cores/unixpc/freebee)
file(GLOB UNIXPC_C_SOURCES CONFIGURE_DEPENDS ${UNIXPC}/*.c)
list(APPEND UNIXPC_C_SOURCES
    ${UNIXPC}/musashi/m68kcpu.c
    ${UNIXPC}/musashi/m68kops.c
    ${UNIXPC}/musashi/m68kdasm.c
    ${UNIXPC}/musashi/softfloat/softfloat.c)
set_source_files_properties(${UNIXPC_C_SOURCES} PROPERTIES
    COMPILE_FLAGS "-std=gnu99 -O2 -w")

# Atari 1200XL / 130XE: Atari800 (GPL-2+) as libatari800, in C
set(A800 ${CMAKE_CURRENT_SOURCE_DIR}/cores/atari800/a800)
file(GLOB A800_C_SOURCES CONFIGURE_DEPENDS ${A800}/*.c ${A800}/libatari800/*.c ${A800}/roms/*.c)
set_source_files_properties(${A800_C_SOURCES} PROPERTIES
    COMPILE_FLAGS "-std=gnu99 -O2 -w -I${A800}")

# Acorn A7000 / A7000+: RPCEmu (GPL-2+), interpreter build, in C
set(ACORN ${CMAKE_CURRENT_SOURCE_DIR}/cores/acorn)
file(GLOB ACORN_C_SOURCES CONFIGURE_DEPENDS ${ACORN}/*.c ${ACORN}/rpcemu/*.c
    ${ACORN}/rpcemu/filesystem/*.c ${ACORN}/rpcemu/platform/*.c)
set_source_files_properties(${ACORN_C_SOURCES} PROPERTIES
    COMPILE_FLAGS "-std=gnu99 -O2 -w -DRPCEMU_PLATFORM_LINUX -I${ACORN}/rpcemu -I${ACORN}/rpcemu/filesystem -I${ACORN}/rpcemu/platform")

# Acorn Archimedes family: Arculator (GPL-2+), in C; names that clash with
# RPCEmu and the other C cores are renamed by arc_rename.h
set(ARCHI ${CMAKE_CURRENT_SOURCE_DIR}/cores/archi)
file(GLOB ARCHI_C_SOURCES CONFIGURE_DEPENDS ${ARCHI}/*.c ${ARCHI}/arculator/*.c)
set_source_files_properties(${ARCHI_C_SOURCES} PROPERTIES
    COMPILE_FLAGS "-std=gnu99 -O2 -w -include ${ARCHI}/arc_rename.h -I${ARCHI}/arculator")

# BBC Micro family: B-em (GPL-2+), in C, without Allegro (shim/); its global
# names are prefixed by bem_rename.h so they can't clash with the other C cores
set(BBC ${CMAKE_CURRENT_SOURCE_DIR}/cores/bbc)
file(GLOB BBC_C_SOURCES CONFIGURE_DEPENDS ${BBC}/*.c ${BBC}/bem/*.c ${BBC}/shim/*.c)
set_source_files_properties(${BBC_C_SOURCES} PROPERTIES
    COMPILE_FLAGS "-std=gnu99 -O2 -w -include errno.h -include time.h -Wno-error=implicit-function-declaration -Wno-error=int-conversion -Wno-error=incompatible-function-pointer-types -include ${BBC}/bem_rename.h -I${BBC}/shim -I${BBC}/bem")

# VTech V.Smile family: V.Dream's vdcore (GPL-3+) with its rcheevos copy (MIT), in C; every global
# name is prefixed vd_ by vd_rename.h so they can't clash with the other C cores
set(VDREAM ${CMAKE_CURRENT_SOURCE_DIR}/cores/vdream)
file(GLOB_RECURSE VDREAM_C_SOURCES CONFIGURE_DEPENDS ${VDREAM}/vd/*.c ${VDREAM}/rcheevos/src/*.c)
set_source_files_properties(${VDREAM_C_SOURCES} PROPERTIES
    COMPILE_FLAGS "-std=gnu11 -O2 -w -include ${VDREAM}/vd_rename.h -DRC_STATIC -DRC_DISABLE_LUA -I${VDREAM}/vd -I${VDREAM}/rcheevos/include")

# CHD images: the LZMA SDK (public domain) and libFLAC's decoder (BSD-3), in C
set(CHD ${CMAKE_CURRENT_SOURCE_DIR}/common/chd)
file(GLOB CHD_FLAC_SOURCES CONFIGURE_DEPENDS ${CHD}/flac/*.c)
set_source_files_properties(${CHD_FLAC_SOURCES} PROPERTIES
    COMPILE_FLAGS "-std=gnu99 -O2 -w -DHAVE_CONFIG_H -I${CHD}/flac/include -I${CHD}/flac/src/include")
set_source_files_properties(${CHD}/lzma/LzmaDec.c PROPERTIES COMPILE_FLAGS "-O2 -w")

# Game Wave: the GameWaveFans Lua 5.0.2 fork (MIT, integer numbers) and libmpeg2 (GPL-2+), in C
set(GWAVE ${CMAKE_CURRENT_SOURCE_DIR}/cores/gamewave)
file(GLOB GWAVE_LUA_SOURCES CONFIGURE_DEPENDS ${GWAVE}/lua/*.c)
file(GLOB GWAVE_MPEG2_SOURCES CONFIGURE_DEPENDS ${GWAVE}/mpeg2/*.c)
set_source_files_properties(${GWAVE_LUA_SOURCES} PROPERTIES COMPILE_FLAGS "-std=gnu99 -O2 -w")
set_source_files_properties(${GWAVE_MPEG2_SOURCES} PROPERTIES
    COMPILE_FLAGS "-std=gnu99 -O2 -w -I${GWAVE}/mpeg2 -include ${GWAVE}/mpeg2/config.h")

# GeneralPlus GPL32600: DidjDroid's ARM926 interpreter reports memory aborts with C++ exceptions
set_source_files_properties(${CMAKE_CURRENT_SOURCE_DIR}/cores/gpl32/arm926.cpp PROPERTIES COMPILE_FLAGS "-fexceptions -frtti")
set_source_files_properties(${CMAKE_CURRENT_SOURCE_DIR}/cores/heath/lsi11.cpp PROPERTIES COMPILE_FLAGS "-fexceptions -frtti")

# RetroAchievements: rcheevos (MIT), C, softcore only (no RAIntegration, no disc / encrypted hashing)
set(RCHEEVOS ${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos)
file(GLOB RCHEEVOS_SOURCES CONFIGURE_DEPENDS ${RCHEEVOS}/src/*/*.c)
set_source_files_properties(${RCHEEVOS_SOURCES} PROPERTIES
    COMPILE_FLAGS "-std=gnu99 -O2 -w -DRC_CLIENT_SUPPORTS_HASH -DRC_HASH_NO_DISC -DRC_HASH_NO_ENCRYPTED -I${RCHEEVOS}/include")

# Apple II family: AppleWin (GPL-2+) as a static library, driven through its libretro frontend
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/applewin/CMakeLists.txt)

# NEC PC-9801 / PC-9821: NP2kai (MIT, with GPL parts) as a static library, driven through its libretro frontend
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/np2kai/CMakeLists.txt)

# Commodore 64 DTV: VICE's libretro edition (GPL-2.0-or-later) as a static library, built as x64dtv
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/vice_dtv/CMakeLists.txt)

# Commodore 64: the same VICE sources built as x64sc, in a directory of its own so the shared files can take other flags
add_subdirectory(${CMAKE_CURRENT_SOURCE_DIR}/third_party/vice_c64 vice_c64)
# Commodore 128: the same again, built as x128
add_subdirectory(${CMAKE_CURRENT_SOURCE_DIR}/third_party/vice_c128 vice_c128)
# Commodore 16 and Plus/4 (xplus4) and the Commodore PET (xpet): and twice more
add_subdirectory(${CMAKE_CURRENT_SOURCE_DIR}/third_party/vice_plus4 vice_plus4)
add_subdirectory(${CMAKE_CURRENT_SOURCE_DIR}/third_party/vice_pet vice_pet)

# Fujitsu FM TOWNS: Tsugaru (BSD-3) as a shared library of its own, for 64-bit processors
if (CMAKE_SIZEOF_VOID_P EQUAL 8)
    include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/tsugaru/CMakeLists.txt)
endif()

# BeOS's PC: 86Box (GPL-2.0-or-later) as a shared library of its own, for 64-bit processors
if (CMAKE_SIZEOF_VOID_P EQUAL 8)
    include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/pcbox/CMakeLists.txt)
endif()
set_source_files_properties(${CMAKE_CURRENT_SOURCE_DIR}/cores/beos/seabios.cpp PROPERTIES
    COMPILE_DEFINITIONS "PP_SEABIOS_FILE=\"${CMAKE_CURRENT_SOURCE_DIR}/third_party/pcbox/rom/seabios.z\""
    OBJECT_DEPENDS ${CMAKE_CURRENT_SOURCE_DIR}/third_party/pcbox/rom/seabios.z)

# PLATO's mainframe: DtCyber (GPL-3) as a shared library of its own, for 64-bit processors
if (CMAKE_SIZEOF_VOID_P EQUAL 8)
    include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/dtcyber/CMakeLists.txt)
endif()

# Nintendo DS / DSi: melonDS (GPL-3+) as a shared library of its own
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/melonds/CMakeLists.txt)

# Palm OS handhelds: CloudpilotEmu (GPL-3+) as a shared library of its own
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/cloudpilot/CMakeLists.txt)

# Genesis: BlastEm (GPL-3+); NES: Nestopia UE (GPL-2+); MSX: blueMSX (GPL-2+). Each a shared library of its own, reached
# through the table of third_party/libretro_api/pp_retro.h
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/blastem/CMakeLists.txt)
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/nestopia/CMakeLists.txt)
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/bluemsx/CMakeLists.txt)
# Amstrad CPC: Caprice32 (GPL-2+), likewise
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/cap32/CMakeLists.txt)
# Amiga: PUAE (GPL-2+), likewise
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/uae/CMakeLists.txt)
# Apple IIGS: KEGS (GPL-3)
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/kegs/CMakeLists.txt)
# Atari 2600: Stella (GPL-2+); Atari 7800: ProSystem (GPL-2+); Atari ST: Hatari (GPL-2+)
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/stella/CMakeLists.txt)
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/prosystem/CMakeLists.txt)
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/hatari/CMakeLists.txt)
# Atari Jaguar: Virtual Jaguar (GPL-3+)
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/vjaguar/CMakeLists.txt)
# Atari Lynx: Handy (zlib licence)
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/handy/CMakeLists.txt)
# Game Boy, Game Boy Color, Game Boy Advance: mGBA (MPL-2.0)
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/mgba/CMakeLists.txt)
# Interactive fiction: Glulxe (MIT) and the Hugo Engine (BSD-2), each with RemGlk (MIT) as a library of its own
include(${CMAKE_CURRENT_SOURCE_DIR}/third_party/glk/CMakeLists.txt)

add_library(pocketplug SHARED
    jni_bridge.cpp
    core_registry.cpp
    ${CORE_SOURCES}
    ${RCHEEVOS_SOURCES}
    ${UNIXPC_C_SOURCES}
    ${A800_C_SOURCES}
    ${ACORN_C_SOURCES}
    ${ARCHI_C_SOURCES}
    ${BBC_C_SOURCES}
    ${VDREAM_C_SOURCES}
    ${CHD_FLAC_SOURCES}
    ${GWAVE_LUA_SOURCES}
    ${GWAVE_MPEG2_SOURCES}
    ${CHD}/lzma/LzmaDec.c)

target_include_directories(pocketplug PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})
# Arduboy: Ardens (MIT), all of it included by one file
set_source_files_properties(${CMAKE_CURRENT_SOURCE_DIR}/cores/arduboy/ardens.cpp PROPERTIES INCLUDE_DIRECTORIES
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/ardens;${CMAKE_CURRENT_SOURCE_DIR}/third_party/ardens/miniz;${CMAKE_CURRENT_SOURCE_DIR}/third_party/ardens/bitsery")
target_compile_definitions(pocketplug PRIVATE POCKETPLUG "MUSASHI_CNF=\"../m68kconf.h\"")
target_link_libraries(pocketplug applewin np2kai vice_dtv vice_c64 vice_c128 vice_plus4 vice_pet melonds cloudpilot blastem nestopia bluemsx cap32 uae kegs stella prosystem hatari vjaguar handy mgba glulxe hugo log z)
if (TARGET tsugaru)
    target_link_libraries(pocketplug tsugaru)
endif()
if (TARGET pcbox)
    target_link_libraries(pocketplug pcbox)
endif()
