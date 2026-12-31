# Desktop build of BlastEm for tools/headless
cmake_minimum_required(VERSION 3.16)
project(blastem_desktop C)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/blastem/CMakeLists.txt)
target_link_options(blastem PRIVATE -Wl,-z,defs)
