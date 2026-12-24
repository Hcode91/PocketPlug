# Tsugaru (BSD-3-Clause), the FM TOWNS emulator by Soji Yamakawa (CaptainYS), as a shared library of its own:
# its many global classes stay hidden inside and only the towns_* functions of pp/tsugaru_api.h are visible.
# Changes from the original: only the parts PocketPlug needs, no window / sound device / real-time thread, and
# discimg.cpp reads disc data through pp/disc_stream.h (marked there). Needs a 64-bit processor, like the original.
file(GLOB_RECURSE TSUGARU_SOURCES CONFIGURE_DEPENDS ${CMAKE_CURRENT_LIST_DIR}/src/*.cpp ${CMAKE_CURRENT_LIST_DIR}/pp/*.cpp)
file(GLOB_RECURSE TSUGARU_HEADERS CONFIGURE_DEPENDS ${CMAKE_CURRENT_LIST_DIR}/src/*.h)
set(TSUGARU_INC ${CMAKE_CURRENT_LIST_DIR}/pp)
foreach(H ${TSUGARU_HEADERS})
    get_filename_component(HD ${H} DIRECTORY)
    list(APPEND TSUGARU_INC ${HD})
endforeach()
list(REMOVE_DUPLICATES TSUGARU_INC)
add_library(tsugaru SHARED ${TSUGARU_SOURCES})
target_include_directories(tsugaru PRIVATE ${TSUGARU_INC})
target_compile_definitions(tsugaru PRIVATE YS_LITTLE_ENDIAN YS_TWOS_COMPLEMENT
    "TOWNS_FREE_ROMS=\"${CMAKE_CURRENT_LIST_DIR}/rom/free_roms.z\"")
set_source_files_properties(${CMAKE_CURRENT_LIST_DIR}/pp/free_roms.cpp PROPERTIES OBJECT_DEPENDS ${CMAKE_CURRENT_LIST_DIR}/rom/free_roms.z)
target_compile_options(tsugaru PRIVATE -w -O3 -fexceptions -frtti -fvisibility=hidden -fvisibility-inlines-hidden)
target_link_options(tsugaru PRIVATE -Wl,--gc-sections)
