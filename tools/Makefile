# Desktop build of the cores + headless runner (used by CI as a compile check,
# and for testing against real ROMs on a PC):
#   make -C tools && ./tools/headless 110dance 110songdancemat.bin 500 out/
CXX ?= g++
CC ?= gcc
CXXFLAGS ?= -O2 -std=c++17 -Wall
CFLAGS ?= -O2 -std=gnu99 -w
DEFS = -DPOCKETPLUG -DXAVIX_DEBUG '-DMUSASHI_CNF="../m68kconf.h"'
CPP = ../app/src/main/cpp
SRC = headless.cpp $(CPP)/core_registry.cpp \
      $(wildcard $(CPP)/common/*.cpp) $(CPP)/common/chd/chd.cpp $(CPP)/common/z80/z80.cpp $(wildcard $(CPP)/common/ymfm/*.cpp) $(wildcard $(CPP)/common/tms5110/*.cpp) \
      $(wildcard $(CPP)/cores/*/*.cpp) $(wildcard $(CPP)/cores/trkfld/g65816/*.cpp) $(wildcard $(CPP)/cores/jr200/vjr/*.cpp) $(shell find $(CPP)/cores/loopy/mse -name "*.cpp")
# the UNIX PC core (FreeBee + Musashi) is C
FB = $(CPP)/cores/unixpc/freebee
CSRC = $(wildcard $(FB)/*.c) $(FB)/musashi/m68kcpu.c $(FB)/musashi/m68kops.c \
       $(FB)/musashi/m68kdasm.c $(FB)/musashi/softfloat/softfloat.c
# the Atari 8-bit core (Atari800 as libatari800) is C too
A8 = $(CPP)/cores/atari800/a800
A8SRC = $(wildcard $(A8)/*.c) $(wildcard $(A8)/libatari800/*.c) $(wildcard $(A8)/roms/*.c)
COBJ = $(patsubst $(CPP)/%.c,obj/%.o,$(CSRC))
A8OBJ = $(patsubst $(CPP)/%.c,obj/%.o,$(A8SRC))
# the Acorn core (RPCEmu) is C as well
AC = $(CPP)/cores/acorn
ACSRC = $(wildcard $(AC)/*.c) $(wildcard $(AC)/rpcemu/*.c) $(wildcard $(AC)/rpcemu/filesystem/*.c) $(wildcard $(AC)/rpcemu/platform/*.c)
ACOBJ = $(patsubst $(CPP)/%.c,obj/%.o,$(ACSRC))

# the Archimedes core (Arculator) is C too
AR = $(CPP)/cores/archi
ARSRC = $(wildcard $(AR)/*.c) $(wildcard $(AR)/arculator/*.c)
AROBJ = $(patsubst $(CPP)/%.c,obj/%.o,$(ARSRC))

# the BBC Micro core (B-em) is C as well; its globals are renamed by bem_rename.h
BB = $(CPP)/cores/bbc
BBSRC = $(wildcard $(BB)/*.c) $(wildcard $(BB)/bem/*.c) $(wildcard $(BB)/shim/*.c)
BBOBJ = $(patsubst $(CPP)/%.c,obj/%.o,$(BBSRC))
GW = $(CPP)/cores/gamewave
GWSRC = $(wildcard $(GW)/lua/*.c) $(wildcard $(GW)/mpeg2/*.c)
GWOBJ = $(patsubst $(CPP)/%.c,obj/%.o,$(GWSRC))

# V.Smile family: V.Dream's vdcore and its rcheevos copy, in C; globals prefixed by vd_rename.h
VD = $(CPP)/cores/vdream
VDSRC = $(shell find $(VD)/vd $(VD)/rcheevos/src -name "*.c")
VDOBJ = $(patsubst $(CPP)/%.c,obj/%.o,$(VDSRC))

# CHD reading: the LZMA SDK and libFLAC's decoder, in C
CHD = $(CPP)/common/chd
CHDSRC = $(CHD)/lzma/LzmaDec.c $(wildcard $(CHD)/flac/*.c)
CHDOBJ = $(patsubst $(CPP)/%.c,obj/%.o,$(CHDSRC))

# rcheevos (RetroAchievements), C
RC = $(CPP)/third_party/rcheevos
RCSRC = $(wildcard $(RC)/src/*/*.c)
RCOBJ = $(patsubst $(CPP)/%.c,obj/%.o,$(RCSRC))
RCDEFS = -DRC_CLIENT_SUPPORTS_HASH -DRC_HASH_NO_DISC -DRC_HASH_NO_ENCRYPTED

# AppleWin (the Apple II core) is a static library built with its own CMake file
AWLIB = obj/applewin/libapplewin.a
AWSRC = $(shell find $(CPP)/third_party/applewin -name '*.cpp' -o -name '*.c' -o -name '*.h')

# NP2kai (the PC-98 core) likewise
NPLIB = obj/np2kai/libnp2kai.a
# VICE (the C64 DTV core) likewise
VCLIB = obj/vice_dtv/libvice_dtv.a
VCSRC = $(shell find $(CPP)/third_party/vice_dtv -name '*.c' -o -name '*.cc' -o -name '*.cpp' -o -name '*.h')
# the C64 core: the same VICE sources, built as x64sc
V6LIB = obj/vice_c64/vice_c64/libvice_c64.a
# the C128 core: built as x128
V8LIB = obj/vice_c128/vice_c128/libvice_c128.a
# the C16 / Plus/4 and the PET: built as xplus4 and xpet
V4LIB = obj/vice_plus4/vice_plus4/libvice_plus4.a
VPLIB = obj/vice_pet/vice_pet/libvice_pet.a
NPSRC = $(shell find $(CPP)/third_party/np2kai -name '*.cpp' -o -name '*.c' -o -name '*.h')
# Tsugaru (the FM TOWNS core) likewise, as a shared library
TSLIB = obj/tsugaru/libtsugaru.so
TSSRC = $(shell find $(CPP)/third_party/tsugaru -type f)
# 86Box (BeOS's PC) likewise
PBLIB = obj/pcbox/libpcbox.so
PBSRC = $(shell find $(CPP)/third_party/pcbox -type f)
# melonDS (the DS / DSi core) likewise
MDLIB = obj/melonds/libmelonds.so
MDSRC = $(shell find $(CPP)/third_party/melonds -type f)
# CloudpilotEmu (the Palms) likewise
PALIB = obj/cloudpilot/libcloudpilot.so
BELIB = obj/blastem/libblastem.so
BESRC = $(shell find $(CPP)/third_party/blastem $(CPP)/third_party/libretro_api -type f)
NSLIB = obj/nestopia/libnestopia.so
NSSRC = $(shell find $(CPP)/third_party/nestopia $(CPP)/third_party/libretro_api -type f)
BMLIB = obj/bluemsx/libbluemsx.so
BMSRC = $(shell find $(CPP)/third_party/bluemsx $(CPP)/third_party/libretro_api -type f)
C3LIB = obj/cap32/libcap32.so
C3SRC = $(shell find $(CPP)/third_party/cap32 $(CPP)/third_party/libretro_api -type f)
UELIB = obj/uae/libuae.so
KGLIB = obj/kegs/libkegs.so
KGSRC = $(shell find $(CPP)/third_party/kegs $(CPP)/third_party/libretro_api -type f)
SLLIB = obj/stella/libstella.so
SLSRC = $(shell find $(CPP)/third_party/stella $(CPP)/third_party/libretro_api -type f)
VJLIB = obj/vjaguar/libvjaguar.so
VJSRC = $(shell find $(CPP)/third_party/vjaguar $(CPP)/third_party/libretro_api -type f)
HDLIB = obj/handy/libhandy.so
HDSRC = $(shell find $(CPP)/third_party/handy $(CPP)/third_party/vjaguar/libretro-common $(CPP)/third_party/libretro_api -type f)
PYLIB = obj/prosystem/libprosystem.so
PYSRC = $(shell find $(CPP)/third_party/prosystem $(CPP)/third_party/libretro_api -type f)
HALIB = obj/hatari/libhatari.so
MGLIB = obj/mgba/libmgba.so
GXLIB = obj/glk/libglulxe.so
GXSRC = $(shell find $(CPP)/third_party/glk -type f)
MGSRC = $(shell find $(CPP)/third_party/mgba $(CPP)/third_party/libretro_api -type f)
HASRC = $(shell find $(CPP)/third_party/hatari $(CPP)/third_party/libretro_api -type f)
UESRC = $(shell find $(CPP)/third_party/uae $(CPP)/third_party/libretro_api -type f)
PASRC = $(shell find $(CPP)/third_party/cloudpilot -type f)

# our own C++, a file at a time (so that ccache can skip the ones that haven't changed)
CXXOBJ = obj/headless.cpp.o $(patsubst $(CPP)/%.cpp,obj/%.cpp.o,$(sort $(filter-out headless.cpp,$(SRC))))

headless: $(CXXOBJ) $(COBJ) $(A8OBJ) $(ACOBJ) $(AROBJ) $(BBOBJ) $(VDOBJ) $(GWOBJ) $(CHDOBJ) $(RCOBJ) $(AWLIB) $(NPLIB) $(VCLIB) $(V6LIB) $(V8LIB) $(V4LIB) $(VPLIB) $(TSLIB) $(PBLIB) $(MDLIB) $(PALIB) $(BELIB) $(NSLIB) $(BMLIB) $(C3LIB) $(UELIB) $(KGLIB) $(SLLIB) $(PYLIB) $(VJLIB) $(HDLIB) $(HALIB) $(MGLIB)
	$(CXX) $(CXXFLAGS) $(DEFS) -o $@ $(CXXOBJ) $(COBJ) $(A8OBJ) $(ACOBJ) $(AROBJ) $(BBOBJ) $(VDOBJ) $(GWOBJ) $(CHDOBJ) $(RCOBJ) $(AWLIB) $(NPLIB) $(VCLIB) $(V6LIB) $(V8LIB) $(V4LIB) $(VPLIB) $(TSLIB) $(PBLIB) $(MDLIB) $(PALIB) $(BELIB) $(NSLIB) $(BMLIB) $(C3LIB) $(UELIB) $(KGLIB) $(SLLIB) $(PYLIB) $(VJLIB) $(HDLIB) $(HALIB) $(MGLIB) -Wl,-rpath,'$$ORIGIN/obj/tsugaru:$$ORIGIN/obj/pcbox:$$ORIGIN/obj/melonds:$$ORIGIN/obj/cloudpilot:$$ORIGIN/obj/blastem:$$ORIGIN/obj/nestopia:$$ORIGIN/obj/bluemsx:$$ORIGIN/obj/cap32:$$ORIGIN/obj/uae:$$ORIGIN/obj/kegs:$$ORIGIN/obj/stella:$$ORIGIN/obj/prosystem:$$ORIGIN/obj/vjaguar:$$ORIGIN/obj/handy:$$ORIGIN/obj/hatari:$$ORIGIN/obj/mgba' -lpthread -lz -lm

obj/headless.cpp.o: headless.cpp
	@mkdir -p $(dir $@)
	$(CXX) $(CXXFLAGS) $(DEFS) -MMD -MP -c $< -o $@

obj/cores/arduboy/ardens.cpp.o: DEFS += -I$(CPP)/third_party/ardens -I$(CPP)/third_party/ardens/miniz -I$(CPP)/third_party/ardens/bitsery

obj/%.cpp.o: $(CPP)/%.cpp
	@mkdir -p $(dir $@)
	$(CXX) $(CXXFLAGS) $(DEFS) -MMD -MP -c $< -o $@

-include $(CXXOBJ:.o=.d)

$(VCLIB): $(VCSRC) vice_dtv/CMakeLists.txt
	cmake -S vice_dtv -B obj/vice_dtv -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/vice_dtv -j8

$(V6LIB): $(VCSRC) vice_c64/CMakeLists.txt $(CPP)/third_party/vice_c64/CMakeLists.txt $(CPP)/third_party/vice_c64/pp/vc64_rename.h
	cmake -S vice_c64 -B obj/vice_c64 -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/vice_c64 -j8

$(V8LIB): $(VCSRC) vice_c128/CMakeLists.txt $(CPP)/third_party/vice_c128/CMakeLists.txt $(CPP)/third_party/vice_c128/pp/v128_rename.h
	cmake -S vice_c128 -B obj/vice_c128 -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/vice_c128 -j8

$(V4LIB): $(VCSRC) vice_plus4/CMakeLists.txt $(CPP)/third_party/vice_plus4/CMakeLists.txt $(CPP)/third_party/vice_plus4/pp/vpl4_rename.h
	cmake -S vice_plus4 -B obj/vice_plus4 -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/vice_plus4 -j8

$(VPLIB): $(VCSRC) vice_pet/CMakeLists.txt $(CPP)/third_party/vice_pet/CMakeLists.txt $(CPP)/third_party/vice_pet/pp/vpet_rename.h
	cmake -S vice_pet -B obj/vice_pet -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/vice_pet -j8

$(TSLIB): $(TSSRC) tsugaru/CMakeLists.txt
	cmake -S tsugaru -B obj/tsugaru -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/tsugaru -j8

$(PBLIB): $(PBSRC) pcbox/CMakeLists.txt
	cmake -S pcbox -B obj/pcbox -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/pcbox -j8

$(BELIB): $(BESRC) blastem/CMakeLists.txt
	cmake -S blastem -B obj/blastem -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/blastem -j8

$(NSLIB): $(NSSRC) nestopia/CMakeLists.txt
	cmake -S nestopia -B obj/nestopia -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/nestopia -j8

$(GXLIB): $(GXSRC) glk/CMakeLists.txt
	cmake -S glk -B obj/glk -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/glk -j8

$(MGLIB): $(MGSRC) mgba/CMakeLists.txt
	cmake -S mgba -B obj/mgba -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/mgba -j8

$(BMLIB): $(BMSRC) bluemsx/CMakeLists.txt
	cmake -S bluemsx -B obj/bluemsx -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/bluemsx -j8

$(C3LIB): $(C3SRC) cap32/CMakeLists.txt
	cmake -S cap32 -B obj/cap32 -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/cap32 -j8

$(KGLIB): $(KGSRC) kegs/CMakeLists.txt
	cmake -S kegs -B obj/kegs -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/kegs -j8

$(SLLIB): $(SLSRC) stella/CMakeLists.txt
	cmake -S stella -B obj/stella -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/stella -j8

$(VJLIB): $(VJSRC) vjaguar/CMakeLists.txt
	cmake -S vjaguar -B obj/vjaguar -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/vjaguar -j8
$(HDLIB): $(HDSRC) handy/CMakeLists.txt
	cmake -S handy -B obj/handy -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/handy -j8

$(PYLIB): $(PYSRC) prosystem/CMakeLists.txt
	cmake -S prosystem -B obj/prosystem -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/prosystem -j8

$(HALIB): $(HASRC) hatari/CMakeLists.txt
	cmake -S hatari -B obj/hatari -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/hatari -j8

$(UELIB): $(UESRC) uae/CMakeLists.txt
	cmake -S uae -B obj/uae -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/uae -j8

$(PALIB): $(PASRC) cloudpilot/CMakeLists.txt
	cmake -S cloudpilot -B obj/cloudpilot -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/cloudpilot -j8

$(MDLIB): $(MDSRC) melonds/CMakeLists.txt
	cmake -S melonds -B obj/melonds -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/melonds -j8

$(NPLIB): $(NPSRC) np2kai/CMakeLists.txt
	cmake -S np2kai -B obj/np2kai -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/np2kai -j8

$(AWLIB): $(AWSRC) applewin/CMakeLists.txt
	cmake -S applewin -B obj/applewin -DCMAKE_BUILD_TYPE=Release > /dev/null
	cmake --build obj/applewin -j8

obj/third_party/rcheevos/%.o: $(RC)/%.c
	@mkdir -p $(dir $@)
	$(CC) -O2 -std=gnu99 -w $(RCDEFS) -I$(RC)/include -c $< -o $@

obj/cores/vdream/%.o: $(VD)/%.c
	@mkdir -p $(dir $@)
	$(CC) -O2 -w -std=gnu11 -include $(VD)/vd_rename.h -DRC_STATIC -DRC_DISABLE_LUA -I$(VD)/vd -I$(VD)/rcheevos/include -c $< -o $@

obj/cores/archi/%.o: $(AR)/%.c
	@mkdir -p $(dir $@)
	$(CC) -O2 -w -std=gnu99 -include $(AR)/arc_rename.h -I$(AR)/arculator -c $< -o $@

obj/common/chd/flac/%.o: $(CHD)/flac/%.c
	@mkdir -p $(dir $@)
	$(CC) -O2 -w -std=gnu99 -DHAVE_CONFIG_H -I$(CHD)/flac/include -I$(CHD)/flac/src/include -c $< -o $@

obj/cores/gamewave/lua/%.o: $(GW)/lua/%.c
	@mkdir -p $(dir $@)
	$(CC) -O2 -w -std=gnu99 -c $< -o $@

obj/cores/gamewave/mpeg2/%.o: $(GW)/mpeg2/%.c
	@mkdir -p $(dir $@)
	$(CC) -O2 -w -std=gnu99 -I$(GW)/mpeg2 -include $(GW)/mpeg2/config.h -c $< -o $@

obj/cores/bbc/%.o: $(BB)/%.c
	@mkdir -p $(dir $@)
	$(CC) -O2 -w -std=gnu99 -DPOCKETPLUG -include errno.h -include time.h -Wno-error=implicit-function-declaration -Wno-error=int-conversion -Wno-error=incompatible-pointer-types -include $(BB)/bem_rename.h -I$(BB)/shim -I$(BB)/bem -c $< -o $@

obj/cores/acorn/%.o: $(AC)/%.c
	@mkdir -p $(dir $@)
	$(CC) -O2 -w -std=gnu99 -DRPCEMU_PLATFORM_LINUX -I$(AC)/rpcemu -I$(AC)/rpcemu/filesystem -I$(AC)/rpcemu/platform -c $< -o $@

obj/cores/atari800/a800/%.o: $(A8)/%.c
	@mkdir -p $(dir $@)
	$(CC) $(CFLAGS) -I$(A8) -c $< -o $@

obj/%.o: $(CPP)/%.c
	@mkdir -p $(dir $@)
	$(CC) $(CFLAGS) $(DEFS) -c $< -o $@

clean:
	rm -rf headless obj

# PC-98 script driver (installs that take many steps, across save states)
pc98drive: pc98drive.cpp $(CPP)/cores/pc98/pc98.cpp $(NPLIB)
	$(CXX) -O2 -std=c++17 -o $@ pc98drive.cpp $(CPP)/cores/pc98/pc98.cpp $(NPLIB) -lpthread -lm
