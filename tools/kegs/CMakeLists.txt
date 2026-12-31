# Desktop build of KEGS for tools/headless
cmake_minimum_required(VERSION 3.16)
project(kegs_desktop C CXX)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/kegs/CMakeLists.txt)
target_link_options(kegs PRIVATE -Wl,-z,defs)
