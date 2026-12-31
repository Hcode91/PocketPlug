# Desktop build of Caprice32 for tools/headless
cmake_minimum_required(VERSION 3.16)
project(cap32_desktop C CXX)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/cap32/CMakeLists.txt)
target_link_options(cap32 PRIVATE -Wl,-z,defs)
