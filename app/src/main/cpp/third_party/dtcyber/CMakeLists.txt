# CDC Cyber mainframe for PLATO: DtCyber (GPL-3.0) as a shared library of its own, run by PlatoHostService in its own process
set(DTC ${CMAKE_CURRENT_LIST_DIR})
file(GLOB DTC_SOURCES CONFIGURE_DEPENDS ${DTC}/src/*.c)
add_library(dtcyber SHARED ${DTC_SOURCES} ${DTC}/host/host.c ${DTC}/host/jni.c)
target_include_directories(dtcyber PRIVATE ${DTC}/src)
target_compile_definitions(dtcyber PRIVATE _GNU_SOURCE _BSD_SOURCE)
target_compile_options(dtcyber PRIVATE -std=gnu11 -O2 -w -fvisibility=hidden -fno-strict-aliasing "SHELL:-include netinet/in.h" "SHELL:-include sys/select.h")
target_link_libraries(dtcyber z m)
target_link_options(dtcyber PRIVATE -Wl,--no-undefined)
