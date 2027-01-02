# Desktop build of handy for tools/headless
cmake_minimum_required(VERSION 3.16)
project(handy_desktop C CXX)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/handy/CMakeLists.txt)
target_link_options(handy PRIVATE -Wl,-z,defs)
