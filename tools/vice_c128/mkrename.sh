#!/bin/sh
# Writes app/src/main/cpp/third_party/vice_c128/pp/v128_rename.h from a host build of the library made
# without it: every global name VICE (C128) defines gets a v128_ prefix, so it can't clash with the
# other cores (AppleWin's libretro frontend and libretro-common, the C cores), and pp/v128_api.h with
# just the entry points the C128 core calls. Run from tools/ after changing the VICE (C128) sources.
set -e
OUT=../app/src/main/cpp/third_party/vice_c128/pp/v128_rename.h
LIB=obj/vice_c128-norename/vice_c128/libvice_c128.a
mv -f $OUT $OUT.off 2>/dev/null || true
cmake -S vice_c128 -B obj/vice_c128-norename -DCMAKE_BUILD_TYPE=Release > /dev/null
cmake --build obj/vice_c128-norename -j4 > /dev/null
{
  echo "// VICE (C128)'s global names get a v128_ prefix (made by tools/vice_c128/mkrename.sh from a host build)"
  echo "#pragma once"
  # (names VICE tests with #if / #ifdef / #ifndef, like zlib's, stay as they are)
  : > obj/v128macros.txt
  grep -rhoE '^[[:space:]]*#[[:space:]]*if(n?def)?[[:space:]]+[A-Za-z_][A-Za-z0-9_]*' ../app/src/main/cpp/third_party/vice_dtv \
    --include='*.h' --include='*.c' --include='*.cpp' --include='*.cc' --exclude=v128_rename.h --exclude=v128_api.h | awk '{print $NF}' >> obj/v128macros.txt
  sort -u -o obj/v128macros.txt obj/v128macros.txt
  nm -g --defined-only $LIB | awk 'NF==3 && $2 ~ /[TDBRCVWS]/ {print $3}' | grep -v '^_Z' | grep -v '^_' | sort -u | grep -vxF -f obj/v128macros.txt | awk '{print "#define " $1 " v128_" $1}'
  # the few of VICE's own that start with an underscore
  for n in _mem_read_tab_ptr _mem_write_tab_ptr _mem_read_tab_ptr_dummy _mem_write_tab_ptr_dummy _mouse_enabled _z80mem_read_tab_ptr _z80mem_write_tab_ptr _z80mem_read_base_tab_ptr; do echo "#define $n v128_$n"; done
} > $OUT.new
rm -f $OUT.off
mv $OUT.new $OUT
API=../app/src/main/cpp/third_party/vice_c128/pp/v128_api.h
{
  echo "// The VICE (C128) entry points PocketPlug calls, under their v128_ names (made with v128_rename.h)"
  echo "#pragma once"
  awk '$2 ~ /^(retro_|v128pp_)/' $OUT
} > $API
rm -rf obj/vice_c128-norename
