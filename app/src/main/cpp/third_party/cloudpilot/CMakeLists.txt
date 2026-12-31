# CloudpilotEmu's Dragonball half (GPL-3.0-or-later; from POSE and UAE, GPL-2.0-or-later) as a shared library of its own, seen through
# pp/ppalm.h only. The Palm OS 5 half (uARM), the web parts, the skins and the ZIP export are not in here.
set(CPLT ${CMAKE_CURRENT_LIST_DIR})
set(CPE ${CPLT}/src/cloudpilot/emulator)
file(GLOB CPLT_SOURCES CONFIGURE_DEPENDS ${CPLT}/pp/*.cpp ${CPLT}/src/common/*.cpp ${CPLT}/src/common/savestate/*.cpp ${CPLT}/src/cloudpilot/nanopb/*.c
    ${CPLT}/src/cloudpilot/proto/*.c ${CPE}/uae/cpudefs.c ${CPE}/uae/cpuemu.c ${CPE}/uae/cpustbl.c)
file(GLOB_RECURSE CPLT_EMU CONFIGURE_DEPENDS ${CPE}/*.cpp ${CPE}/palm/*.c)
add_library(cloudpilot SHARED ${CPLT_SOURCES} ${CPLT_EMU})
target_include_directories(cloudpilot PRIVATE ${CPLT}/pp ${CPLT}/src/common ${CPLT}/src/cloudpilot/nanopb ${CPLT}/src/cloudpilot/proto
    ${CPE} ${CPE}/hardware ${CPE}/hardware/clie ${CPE}/hardware/handera ${CPE}/hardware/acer ${CPE}/uae ${CPE}/patch ${CPE}/patch/clie ${CPE}/suspend ${CPE}/savestate
    ${CPE}/palm/Device ${CPE}/palm/Platform ${CPE}/palm/Platform/Core/Hardware/IncsPrv ${CPE}/palm/Platform/Core/System/IncsPrv ${CPE}/palm/Platform/Incs
    ${CPE}/palm/Platform/Incs/Core ${CPE}/palm/Platform/Incs/Core/Hardware ${CPE}/palm/Platform/Incs/Core/System ${CPE}/palm/Platform/Incs/Core/UI
    ${CPE}/palm/Platform/Incs/Libraries)
target_compile_definitions(cloudpilot PRIVATE EMULATION_LEVEL=EMULATION_UNIX)
# (a failed assertion comes back through the C parts as an exception)
target_compile_options(cloudpilot PRIVATE -O2 -w -fsigned-char -UNDEBUG -fexceptions -fno-strict-aliasing -fvisibility=hidden $<$<COMPILE_LANGUAGE:CXX>:-fvisibility-inlines-hidden> $<$<COMPILE_LANGUAGE:CXX>:-std=c++20 -frtti> $<$<COMPILE_LANGUAGE:C>:-std=gnu11>)
target_link_libraries(cloudpilot PRIVATE z)
