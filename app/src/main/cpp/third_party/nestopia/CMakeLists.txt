# Nestopia UE (GPL-2.0-or-later; Martin Freij and the Nestopia UE team), libretro edition, as a shared library of its own seen
# through pp/nestopia_api.cpp only. Its database of cartridges is built in as the XML file it is.
set(NST ${CMAKE_CURRENT_LIST_DIR})
file(GLOB_RECURSE NST_SOURCES CONFIGURE_DEPENDS ${NST}/source/core/*.cpp ${NST}/libretro/libretro-common/*.c)
add_library(nestopia SHARED ${NST_SOURCES} ${NST}/pp/nestopia_api.cpp)
target_include_directories(nestopia PRIVATE ${NST}/pp ${NST}/libretro ${NST} ${NST}/libretro/libretro-common/include ${NST}/../libretro_api)
target_compile_definitions(nestopia PRIVATE __LIBRETRO__ NST_NO_ZLIB NDEBUG HAVE_NO_LANGEXTRA)
target_compile_options(nestopia PRIVATE -O2 -w -fsigned-char -fvisibility=hidden $<$<COMPILE_LANGUAGE:CXX>:-std=c++11 -Wno-c++11-narrowing -fno-rtti -fexceptions -fvisibility-inlines-hidden>)
set_source_files_properties(${NST}/pp/nestopia_api.cpp PROPERTIES COMPILE_DEFINITIONS "NST_XML=\"${NST}/libretro/NstDatabase.xml\"" OBJECT_DEPENDS ${NST}/libretro/NstDatabase.xml)
target_link_options(nestopia PRIVATE -Wl,-Bsymbolic -Wl,--gc-sections -Wl,--version-script=${NST}/../libretro_api/only_api.map)
