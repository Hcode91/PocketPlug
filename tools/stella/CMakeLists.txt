# Desktop build of stella for tools/headless
cmake_minimum_required(VERSION 3.16)
project(stella_desktop C CXX)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/stella/CMakeLists.txt)
target_link_options(stella PRIVATE -Wl,-z,defs)
