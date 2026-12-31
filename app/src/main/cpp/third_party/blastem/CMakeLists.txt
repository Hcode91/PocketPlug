# BlastEm (GPL-3.0-or-later; Mike Pavone, with the libretro edition's changes) as a shared library of its own, seen through
# pp/blastem_api.c only. The 68000 and Z80 are written in BlastEm's own language and turned into C here, by its Python script
# (with a fixed hash seed: the same file every time, so that ccache knows it). The 32X, the LaserActive and the x86 translators
# aren't in here (pp/left_out.c).
set(BEM ${CMAKE_CURRENT_LIST_DIR}/src)
set(BEG ${CMAKE_CURRENT_BINARY_DIR}/blastem_gen)
file(MAKE_DIRECTORY ${BEG})
find_program(BLASTEM_PYTHON NAMES python3 python PATHS /usr/bin /usr/local/bin NO_CMAKE_FIND_ROOT_PATH REQUIRED)
function(blastem_cpu name dispatch)
    file(COPY ${BEM}/${name}_util.c DESTINATION ${BEG})
    add_custom_command(OUTPUT ${BEG}/${name}.c ${BEG}/${name}.h
        COMMAND ${CMAKE_COMMAND} -E env PYTHONHASHSEED=0 PYTHONDONTWRITEBYTECODE=1 sh -c "cp ${BEM}/${name}.cpu ${name}.cpu && ${BLASTEM_PYTHON} ${BEM}/cpu_dsl.py -d ${dispatch} ${name}.cpu > ${name}.c"
        DEPENDS ${BEM}/${name}.cpu ${BEM}/cpu_dsl.py WORKING_DIRECTORY ${BEG} VERBATIM)
endfunction()
blastem_cpu(m68k call)
set(BEM_68K ${BEG}/m68k_main.c)
foreach(i RANGE 0 11)
    list(APPEND BEM_68K ${BEG}/m68k_${i}.c)
endforeach()
add_custom_command(OUTPUT ${BEM_68K} COMMAND ${BLASTEM_PYTHON} ${CMAKE_CURRENT_LIST_DIR}/pp/split68k.py ${BEG}/m68k.c ${BEG}/m68k 12
    DEPENDS ${BEG}/m68k.c ${CMAKE_CURRENT_LIST_DIR}/pp/split68k.py VERBATIM)
blastem_cpu(z80 call)
# the two text files that are built in: the boards of odd cartridges, and the console models
foreach(t "rom.db;rom_db_data" "systems.cfg;systems_cfg_data")
    list(GET t 0 f)
    list(GET t 1 v)
    add_custom_command(OUTPUT ${BEG}/${f}.c COMMAND ${BLASTEM_PYTHON} ${CMAKE_CURRENT_LIST_DIR}/pp/text2c.py ${BEM}/${f} ${v} ${BEG}/${f}.c
        DEPENDS ${BEM}/${f} ${CMAKE_CURRENT_LIST_DIR}/pp/text2c.py VERBATIM)
endforeach()
file(GLOB BEM_SOURCES CONFIGURE_DEPENDS ${BEM}/*.c ${BEM}/libchdr/*.c ${BEM}/lzma/*.c ${CMAKE_CURRENT_LIST_DIR}/pp/*.c)
list(FILTER BEM_SOURCES EXCLUDE REGEX "/(m68k_util|z80_util|mw_commands)\\.c$")
add_library(blastem SHARED ${BEM_SOURCES} ${BEM_68K} ${BEG}/m68k.h ${BEG}/z80.c ${BEG}/z80.h ${BEG}/rom.db.c ${BEG}/systems.cfg.c)
target_include_directories(blastem PRIVATE ${BEG} ${BEM} ${CMAKE_CURRENT_LIST_DIR}/pp ${BEM}/libchdr/include ${BEM}/libchdr ${BEM}/lzma ${BEM}/libretro-common/include ${CMAKE_CURRENT_LIST_DIR}/../libretro_api)
target_compile_definitions(blastem PRIVATE NEW_CORE NEW_Z80 IS_LIB DISABLE_NUKLEAR HAVE_UNISTD_H)
target_compile_options(blastem PRIVATE -std=gnu99 -O2 -w -fsigned-char -fvisibility=hidden -fno-strict-aliasing)
# (tens of thousands of small functions: smaller and quicker to compile this way)
set_source_files_properties(${BEM_68K} PROPERTIES COMPILE_FLAGS "-O1")
target_link_libraries(blastem PRIVATE z m)
target_link_options(blastem PRIVATE -Wl,-Bsymbolic -Wl,--gc-sections -Wl,--version-script=${CMAKE_CURRENT_LIST_DIR}/../libretro_api/only_api.map)
