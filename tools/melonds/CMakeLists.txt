# Desktop build of melonDS for tools/headless
cmake_minimum_required(VERSION 3.16)
project(melonds_desktop C CXX ASM)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/melonds/CMakeLists.txt)
target_link_libraries(melonds PRIVATE pthread rt)
