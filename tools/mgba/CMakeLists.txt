# Desktop build of mGBA for tools/headless
cmake_minimum_required(VERSION 3.16)
project(mgba_desktop C CXX)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/mgba/CMakeLists.txt)
target_link_options(mgba PRIVATE -Wl,-z,defs)
