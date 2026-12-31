# Desktop build of blueMSX for tools/headless
cmake_minimum_required(VERSION 3.16)
project(bluemsx_desktop C CXX)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/bluemsx/CMakeLists.txt)
target_link_options(bluemsx PRIVATE -Wl,-z,defs)
