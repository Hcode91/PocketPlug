# Interactive fiction: each interpreter with RemGlk (MIT; Andrew Plotkin) as a shared library of its own, seen through pp_<name>_api only
set(GLK ${CMAKE_CURRENT_LIST_DIR})
file(GLOB REMGLK_SOURCES CONFIGURE_DEPENDS ${GLK}/remglk/*.c)
list(REMOVE_ITEM REMGLK_SOURCES ${GLK}/remglk/cgunigen.c) # included by cgunicod.c
function(pp_story name)
    add_library(${name} SHARED ${ARGN} ${REMGLK_SOURCES} ${GLK}/pp/pp_story.c)
    target_include_directories(${name} PRIVATE ${GLK}/remglk)
    target_compile_definitions(${name} PRIVATE PP_STORY_NAME=${name} NDEBUG _GNU_SOURCE)
    target_compile_options(${name} PRIVATE -O2 -w -fwrapv -fvisibility=hidden -include ${GLK}/pp/pp_story.h)
    target_link_options(${name} PRIVATE -Wl,-Bsymbolic -Wl,--gc-sections -Wl,--version-script=${GLK}/../libretro_api/only_api.map)
    target_link_libraries(${name} PRIVATE m)
endfunction()

# Glulx: Glulxe (MIT; Andrew Plotkin)
file(GLOB GLULXE_SOURCES CONFIGURE_DEPENDS ${GLK}/glulxe/*.c)
pp_story(glulxe ${GLULXE_SOURCES})
if(ANDROID)
    target_compile_definitions(glulxe PRIVATE OS_UNIX UNIX_RAND_ARC4)
else()
    target_compile_definitions(glulxe PRIVATE OS_UNIX UNIX_RAND_GETRANDOM)
endif()

# Hugo: the Hugo Engine (BSD-2-Clause; Kent Tessman). heglk.c takes hemedia.c in
pp_story(hugo ${GLK}/hugo/he.c ${GLK}/hugo/hemisc.c ${GLK}/hugo/heparse.c ${GLK}/hugo/herun.c ${GLK}/hugo/heexpr.c ${GLK}/hugo/heobject.c
    ${GLK}/hugo/heres.c ${GLK}/hugo/heset.c ${GLK}/hugo/stringfn.c ${GLK}/hugo/heglk.c ${GLK}/hugo/heglkunix.c)
target_compile_definitions(hugo PRIVATE GLK HUGO_GLKUNIX COMPILE_V25 NO_KEYPRESS_CURSOR "HUGO_INLINE=static inline")
