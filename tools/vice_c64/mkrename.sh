#!/bin/sh
# Writes app/src/main/cpp/third_party/vice_c64/pp/vc64_rename.h from a host build of the library made
# without it: every global name VICE (C64) defines gets a vc64_ prefix, so it can't clash with the
# other cores (AppleWin's libretro frontend and libretro-common, the C cores), and pp/vc64_api.h with
# just the entry points the C64 core calls. Run from tools/ after changing the VICE (C64) sources.
set -e
OUT=../app/src/main/cpp/third_party/vice_c64/pp/vc64_rename.h
LIB=obj/vice_c64-norename/vice_c64/libvice_c64.a
mv -f $OUT $OUT.off 2>/dev/null || true
cmake -S vice_c64 -B obj/vice_c64-norename -DCMAKE_BUILD_TYPE=Release > /dev/null
cmake --build obj/vice_c64-norename -j4 > /dev/null
{
  echo "// VICE (C64)'s global names get a vc64_ prefix (made by tools/vice_c64/mkrename.sh from a host build)"
  echo "#pragma once"
  # (names VICE tests with #if / #ifdef / #ifndef, like zlib's, stay as they are)
  : > obj/vc64macros.txt
  grep -rhoE '^[[:space:]]*#[[:space:]]*if(n?def)?[[:space:]]+[A-Za-z_][A-Za-z0-9_]*' ../app/src/main/cpp/third_party/vice_dtv \
    --include='*.h' --include='*.c' --include='*.cpp' --include='*.cc' --exclude=vc64_rename.h --exclude=vc64_api.h | awk '{print $NF}' >> obj/vc64macros.txt
  sort -u -o obj/vc64macros.txt obj/vc64macros.txt
  nm -g --defined-only $LIB | awk 'NF==3 && $2 ~ /[TDBRCVWS]/ {print $3}' | grep -v '^_Z' | grep -v '^_' | sort -u | grep -vxF -f obj/vc64macros.txt | awk '{print "#define " $1 " vc64_" $1}'
  # the few of VICE's own that start with an underscore
  for n in _mem_read_tab_ptr _mem_write_tab_ptr _mem_read_tab_ptr_dummy _mem_write_tab_ptr_dummy _mouse_enabled; do echo "#define $n vc64_$n"; done
} > $OUT.new
rm -f $OUT.off
mv $OUT.new $OUT
API=../app/src/main/cpp/third_party/vice_c64/pp/vc64_api.h
{
  echo "// The VICE (C64) entry points PocketPlug calls, under their vc64_ names (made with vc64_rename.h)"
  echo "#pragma once"
  awk '$2 ~ /^(retro_|vc64pp_)/' $OUT
} > $API
rm -rf obj/vice_c64-norename
