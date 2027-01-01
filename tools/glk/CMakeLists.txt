# Desktop build of the interactive fiction interpreters for tools/headless
cmake_minimum_required(VERSION 3.16)
project(glk_desktop C)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/glk/CMakeLists.txt)
target_link_options(glulxe PRIVATE -Wl,-z,defs)
target_link_options(hugo PRIVATE -Wl,-z,defs)
