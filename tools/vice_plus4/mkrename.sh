#!/bin/sh
# Writes app/src/main/cpp/third_party/vice_plus4/pp/vpl4_rename.h from a host build of the library made
# without it: every global name VICE (Plus/4) defines gets a vpl4_ prefix, so it can't clash with the
# other cores (AppleWin's libretro frontend and libretro-common, the C cores), and pp/vpl4_api.h with
# just the entry points the core calls. Run from tools/ after changing the VICE (Plus/4) sources.
set -e
OUT=../app/src/main/cpp/third_party/vice_plus4/pp/vpl4_rename.h
LIB=obj/vice_plus4-norename/vice_plus4/libvice_plus4.a
mv -f $OUT $OUT.off 2>/dev/null || true
cmake -S vice_plus4 -B obj/vice_plus4-norename -DCMAKE_BUILD_TYPE=Release > /dev/null
cmake --build obj/vice_plus4-norename -j4 > /dev/null
{
  echo "// VICE (Plus/4)'s global names get a vpl4_ prefix (made by tools/vice_plus4/mkrename.sh from a host build)"
  echo "#pragma once"
  # (names VICE tests with #if / #ifdef / #ifndef, like zlib's, stay as they are)
  : > obj/vpl4macros.txt
  grep -rhoE '^[[:space:]]*#[[:space:]]*if(n?def)?[[:space:]]+[A-Za-z_][A-Za-z0-9_]*' ../app/src/main/cpp/third_party/vice_dtv \
    --include='*.h' --include='*.c' --include='*.cpp' --include='*.cc' --exclude=vpl4_rename.h --exclude=vpl4_api.h | awk '{print $NF}' >> obj/vpl4macros.txt
  sort -u -o obj/vpl4macros.txt obj/vpl4macros.txt
  nm -g --defined-only $LIB | awk 'NF==3 && $2 ~ /[TDBRCVWS]/ {print $3}' | grep -v '^_Z' | grep -v '^_' | sort -u | grep -vxF -f obj/vpl4macros.txt | awk '{print "#define " $1 " vpl4_" $1}'
  # the few of VICE's own that start with an underscore
  for n in _mem_read_tab_ptr _mem_write_tab_ptr _mem_read_tab_ptr_dummy _mem_write_tab_ptr_dummy _mouse_enabled; do echo "#define $n vpl4_$n"; done
} > $OUT.new
rm -f $OUT.off
mv $OUT.new $OUT
API=../app/src/main/cpp/third_party/vice_plus4/pp/vpl4_api.h
{
  echo "// The VICE (Plus/4) entry points PocketPlug calls, under their vpl4_ names (made with vpl4_rename.h)"
  echo "#pragma once"
  awk '$2 ~ /^(retro_|vpl4pp_)/' $OUT
} > $API
rm -rf obj/vice_plus4-norename
