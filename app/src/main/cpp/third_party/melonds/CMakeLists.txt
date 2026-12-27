# melonDS (GPL-3.0-or-later), the Nintendo DS / DSi emulator by Arisotura and the melonDS team, as a shared library of
# its own: only melonds_create() of pp/melonds_api.h is visible, so its helpers can't clash with those of other cores.
# Changes from the original: only the emulated machines (no window, network, OpenGL or debugger parts), pp/ is
# PocketPlug's own system layer, and fatfs/ffsystem.c stamps files with a fixed date (marked there).
set(MDS ${CMAKE_CURRENT_LIST_DIR}/src)
file(GLOB MELONDS_SOURCES CONFIGURE_DEPENDS
    ${CMAKE_CURRENT_LIST_DIR}/pp/*.cpp
    ${MDS}/*.cpp ${MDS}/DSP_HLE/*.cpp ${MDS}/NDSCart/*.cpp ${MDS}/teakra/src/*.cpp
    ${MDS}/fatfs/*.c ${MDS}/sha1/*.c ${MDS}/tiny-AES-c/*.c ${MDS}/xxhash/*.c ${MDS}/blip-buf/*.c)
list(FILTER MELONDS_SOURCES EXCLUDE REGEX "/ARMJIT[A-Za-z_]*\\.cpp$|/ARM_InstrInfo\\.cpp$")
set(MELONDS_DEFS "")
# translated code on 64-bit processors; the interpreter elsewhere
if (CMAKE_SYSTEM_PROCESSOR MATCHES "aarch64|x86_64")
    enable_language(ASM)
    list(APPEND MELONDS_SOURCES ${MDS}/ARM_InstrInfo.cpp ${MDS}/ARMJIT.cpp ${MDS}/ARMJIT_Memory.cpp ${MDS}/ARMJIT_Global.cpp
        ${MDS}/dolphin/CommonFuncs.cpp)
    if (CMAKE_SYSTEM_PROCESSOR MATCHES "aarch64")
        file(GLOB MJ CONFIGURE_DEPENDS ${MDS}/ARMJIT_A64/*.cpp ${MDS}/ARMJIT_A64/*.S)
        list(APPEND MELONDS_SOURCES ${MJ} ${MDS}/dolphin/Arm64Emitter.cpp ${MDS}/dolphin/MathUtil.cpp)
    else()
        file(GLOB MJ CONFIGURE_DEPENDS ${MDS}/ARMJIT_x64/*.cpp ${MDS}/ARMJIT_x64/*.S)
        list(APPEND MELONDS_SOURCES ${MJ} ${MDS}/dolphin/x64ABI.cpp ${MDS}/dolphin/x64CPUDetect.cpp ${MDS}/dolphin/x64Emitter.cpp)
    endif()
    set(MELONDS_DEFS JIT_ENABLED)
endif()
add_library(melonds SHARED ${MELONDS_SOURCES})
set_target_properties(melonds PROPERTIES CXX_STANDARD 17 CXX_STANDARD_REQUIRED ON)
target_include_directories(melonds PRIVATE ${CMAKE_CURRENT_LIST_DIR}/pp ${MDS} ${MDS}/teakra/include ${MDS}/teakra/src)
target_compile_definitions(melonds PRIVATE ${MELONDS_DEFS})
target_compile_options(melonds PRIVATE -w -O3 -fwrapv -fvisibility=hidden $<$<COMPILE_LANGUAGE:CXX>:-fexceptions -frtti -fvisibility-inlines-hidden>)
target_link_libraries(melonds PRIVATE z ${CMAKE_DL_LIBS})
if (ANDROID)
    target_link_libraries(melonds PRIVATE log)
endif()
target_link_options(melonds PRIVATE -Wl,--gc-sections)
