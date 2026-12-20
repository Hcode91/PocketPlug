#!/bin/sh
# Writes app/src/main/cpp/third_party/vice_dtv/pp/vdtv_rename.h from a host build of the library made
# without it: every global name VICE (C64 DTV) defines gets a vdtv_ prefix, so it can't clash with the
# other cores (AppleWin's libretro frontend and libretro-common, the C cores), and pp/vdtv_api.h with
# just the entry points the C64 DTV core calls. Run from tools/ after changing the VICE (C64 DTV) sources.
set -e
OUT=../app/src/main/cpp/third_party/vice_dtv/pp/vdtv_rename.h
LIB=obj/vice_dtv-norename/libvice_dtv.a
mv -f $OUT $OUT.off 2>/dev/null || true
cmake -S vice_dtv -B obj/vice_dtv-norename -DCMAKE_BUILD_TYPE=Release > /dev/null
cmake --build obj/vice_dtv-norename -j4 > /dev/null
{
  echo "// VICE (C64 DTV)'s global names get a vdtv_ prefix (made by tools/vice_dtv/mkrename.sh from a host build)"
  echo "#pragma once"
  # (names VICE tests with #if / #ifdef / #ifndef, like zlib's, stay as they are)
  : > obj/vdtvmacros.txt
  grep -rhoE '^[[:space:]]*#[[:space:]]*if(n?def)?[[:space:]]+[A-Za-z_][A-Za-z0-9_]*' ../app/src/main/cpp/third_party/vice_dtv \
    --include='*.h' --include='*.c' --include='*.cpp' --include='*.cc' --exclude=vdtv_rename.h --exclude=vdtv_api.h | awk '{print $NF}' >> obj/vdtvmacros.txt
  sort -u -o obj/vdtvmacros.txt obj/vdtvmacros.txt
  nm -g --defined-only $LIB | awk 'NF==3 && $2 ~ /[TDBRCVWS]/ {print $3}' | grep -v '^_Z' | grep -v '^_' | sort -u | grep -vxF -f obj/vdtvmacros.txt | awk '{print "#define " $1 " vdtv_" $1}'
} > $OUT.new
rm -f $OUT.off
mv $OUT.new $OUT
API=../app/src/main/cpp/third_party/vice_dtv/pp/vdtv_api.h
{
  echo "// The VICE (C64 DTV) entry points PocketPlug calls, under their vdtv_ names (made with vdtv_rename.h)"
  echo "#pragma once"
  awk '$2 ~ /^(retro_|vdtvpp_)/' $OUT
} > $API
rm -rf obj/vice_dtv-norename
