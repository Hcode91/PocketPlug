#!/bin/sh
# Writes app/src/main/cpp/third_party/vice_pet/pp/vpet_rename.h from a host build of the library made
# without it: every global name VICE (PET) defines gets a vpet_ prefix, so it can't clash with the
# other cores (AppleWin's libretro frontend and libretro-common, the C cores), and pp/vpet_api.h with
# just the entry points the core calls. Run from tools/ after changing the VICE (PET) sources.
set -e
OUT=../app/src/main/cpp/third_party/vice_pet/pp/vpet_rename.h
LIB=obj/vice_pet-norename/vice_pet/libvice_pet.a
mv -f $OUT $OUT.off 2>/dev/null || true
cmake -S vice_pet -B obj/vice_pet-norename -DCMAKE_BUILD_TYPE=Release > /dev/null
cmake --build obj/vice_pet-norename -j4 > /dev/null
{
  echo "// VICE (PET)'s global names get a vpet_ prefix (made by tools/vice_pet/mkrename.sh from a host build)"
  echo "#pragma once"
  # (names VICE tests with #if / #ifdef / #ifndef, like zlib's, stay as they are)
  : > obj/vpetmacros.txt
  grep -rhoE '^[[:space:]]*#[[:space:]]*if(n?def)?[[:space:]]+[A-Za-z_][A-Za-z0-9_]*' ../app/src/main/cpp/third_party/vice_dtv \
    --include='*.h' --include='*.c' --include='*.cpp' --include='*.cc' --exclude=vpet_rename.h --exclude=vpet_api.h | awk '{print $NF}' >> obj/vpetmacros.txt
  sort -u -o obj/vpetmacros.txt obj/vpetmacros.txt
  nm -g --defined-only $LIB | awk 'NF==3 && $2 ~ /[TDBRCVWS]/ {print $3}' | grep -v '^_Z' | grep -v '^_' | sort -u | grep -vxF -f obj/vpetmacros.txt | awk '{print "#define " $1 " vpet_" $1}'
  # the few of VICE's own that start with an underscore
  for n in _mem_read_tab_ptr _mem_write_tab_ptr _mem_read_tab_ptr_dummy _mem_write_tab_ptr_dummy _mouse_enabled; do echo "#define $n vpet_$n"; done
} > $OUT.new
rm -f $OUT.off
mv $OUT.new $OUT
API=../app/src/main/cpp/third_party/vice_pet/pp/vpet_api.h
{
  echo "// The VICE (PET) entry points PocketPlug calls, under their vpet_ names (made with vpet_rename.h)"
  echo "#pragma once"
  awk '$2 ~ /^(retro_|vpetpp_)/' $OUT
} > $API
rm -rf obj/vice_pet-norename
