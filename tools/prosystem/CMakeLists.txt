# Desktop build of prosystem for tools/headless
cmake_minimum_required(VERSION 3.16)
project(prosystem_desktop C CXX)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/prosystem/CMakeLists.txt)
target_link_options(prosystem PRIVATE -Wl,-z,defs)
