# PUAE (GPL-2.0-or-later), the Amiga emulator UAE's libretro edition, as a shared library of its own seen through pp/uae_api.c only.
# No Kickstart is here, nor the free AROS one: PocketPlug hands over the user's own.
set(UAE ${CMAKE_CURRENT_LIST_DIR})
file(GLOB_RECURSE UAE_SOURCES CONFIGURE_DEPENDS ${UAE}/deps/*.c ${UAE}/libretro/*.c ${UAE}/libretro-common/*.c ${UAE}/retrodep/*.c ${UAE}/sources/*.c)
# (included by others)
list(FILTER UAE_SOURCES EXCLUDE REGEX "retrodep/(WHDLoad_files\\.zip|WHDLoad_prefs\\.gz|driveclick_wav|fsdb_host)\\.c$|src/(filesys_bootrom|linetoscr|sinctable)\\.c$")
add_library(uae SHARED ${UAE_SOURCES} ${UAE}/pp/uae_api.c)
target_include_directories(uae PRIVATE ${UAE}/sources/src ${UAE}/sources/src/include ${UAE} ${UAE}/retrodep ${UAE}/deps/7zip ${UAE}/deps/libz ${UAE}/libretro
    ${UAE}/libretro-common/include ${UAE}/deps/libchdr/include ${UAE}/deps/zstd/lib ${UAE}/../libretro_api)
target_compile_definitions(uae PRIVATE HAVE_ZLIB HAVE_7ZIP _7ZIP_ST INLINE=inline __LIBRETRO__ USE_LIBRETRO_VFS WITH_CHD ZSTD_DISABLE_ASM NDEBUG)
target_compile_options(uae PRIVATE -O2 -w -fsigned-char -Wno-error=incompatible-pointer-types -Wno-error=int-conversion -Wno-error=implicit-function-declaration
    $<$<C_COMPILER_ID:Clang>:-Wno-error=incompatible-function-pointer-types> -fvisibility=hidden -fno-strict-aliasing -std=gnu99)
target_link_libraries(uae PRIVATE m $<$<BOOL:${ANDROID}>:log>)
target_link_options(uae PRIVATE -Wl,-Bsymbolic -Wl,--gc-sections -Wl,--version-script=${UAE}/../libretro_api/only_api.map)
