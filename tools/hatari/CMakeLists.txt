# Desktop build of Hatari for tools/headless
cmake_minimum_required(VERSION 3.16)
project(hatari_desktop C CXX)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/hatari/CMakeLists.txt)
target_link_options(hatari PRIVATE -Wl,-z,defs)
