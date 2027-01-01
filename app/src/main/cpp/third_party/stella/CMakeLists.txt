# Stella (GPL-2.0-or-later; Bradford W. Mott, Stephen Anthony and the Stella team), libretro's 2014 edition, as a
# shared library of its own seen through pp/stella_api.cpp only.
set(STL ${CMAKE_CURRENT_LIST_DIR})
set(STL_COMMON ${STL}/../nestopia/libretro/libretro-common)
file(GLOB STL_SOURCES CONFIGURE_DEPENDS ${STL}/src/emucore/*.cxx ${STL}/src/emucore/*.c)
file(GLOB_RECURSE STL_C CONFIGURE_DEPENDS ${STL_COMMON}/*.c)
add_library(stella SHARED ${STL_SOURCES} ${STL}/src/common/Base.cxx ${STL}/src/common/Sound.cxx ${STL_C} ${STL}/pp/file_stream_transforms.c ${STL}/pp/stella_api.cpp)
target_include_directories(stella PRIVATE ${STL}/pp ${STL} ${STL}/src ${STL}/stubs ${STL}/src/emucore ${STL}/src/common ${STL}/src/gui ${STL_COMMON}/include ${STL}/../libretro_api)
target_compile_definitions(stella PRIVATE __LIBRETRO__ HAVE_NO_LANGEXTRA THUMB_SUPPORT NDEBUG)
target_compile_options(stella PRIVATE -O2 -w -fsigned-char -fvisibility=hidden $<$<COMPILE_LANGUAGE:CXX>:-std=gnu++11 -fno-rtti -fexceptions -fvisibility-inlines-hidden>)
target_link_options(stella PRIVATE -Wl,-Bsymbolic -Wl,--gc-sections -Wl,--version-script=${STL}/../libretro_api/only_api.map)
