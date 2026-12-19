#!/bin/sh
# Writes app/src/main/cpp/third_party/np2kai/pp/np2_rename.h from a host build of the library made
# without it: every global name NP2kai defines gets an np2k_ prefix, so it can't clash with the
# other cores (AppleWin's libretro frontend and libretro-common, the C cores), and pp/np2_api.h with
# just the entry points the PC-98 core calls. Run from tools/ after changing the NP2kai sources.
set -e
OUT=../app/src/main/cpp/third_party/np2kai/pp/np2_rename.h
LIB=obj/np2kai-norename/libnp2kai.a
mv -f $OUT $OUT.off 2>/dev/null || true
cmake -S np2kai -B obj/np2kai-norename -DCMAKE_BUILD_TYPE=Release > /dev/null
cmake --build obj/np2kai-norename -j4 > /dev/null
{
  echo "// NP2kai's global names get an np2k_ prefix (made by tools/np2kai/mkrename.sh from a host build)"
  echo "#pragma once"
  # (names NP2kai also #defines itself, like SoftFloat's inline guards, stay as they are)
  grep -rhoE '^[[:space:]]*#[[:space:]]*define[[:space:]]+[A-Za-z_][A-Za-z0-9_]*' ../app/src/main/cpp/third_party/np2kai \
    --include='*.h' --include='*.c' --include='*.cpp' --include='*.inc' --exclude=np2_rename.h --exclude=np2_api.h | awk '{print $NF}' | sed 's/^define//' > obj/np2macros.txt
  grep -rhoE '^[[:space:]]*#[[:space:]]*if(n?def)?[[:space:]]+[A-Za-z_][A-Za-z0-9_]*' ../app/src/main/cpp/third_party/np2kai \
    --include='*.h' --include='*.c' --include='*.cpp' --exclude=np2_rename.h --exclude=np2_api.h | awk '{print $NF}' >> obj/np2macros.txt
  sort -u -o obj/np2macros.txt obj/np2macros.txt
  nm -g --defined-only $LIB | awk 'NF==3 && $2 ~ /[TDBRCVWS]/ {print $3}' | grep -v '^_Z' | grep -v '^_' | sort -u | grep -vxF -f obj/np2macros.txt | awk '{print "#define " $1 " np2k_" $1}'
} > $OUT.new
rm -f $OUT.off
mv $OUT.new $OUT
API=../app/src/main/cpp/third_party/np2kai/pp/np2_api.h
{
  echo "// The NP2kai entry points PocketPlug calls, under their np2k_ names (made with np2_rename.h)"
  echo "#pragma once"
  awk '$2 ~ /^(retro_|np2pp_)/' $OUT
} > $API
rm -rf obj/np2kai-norename
