# Desktop build of PUAE for tools/headless
cmake_minimum_required(VERSION 3.16)
project(uae_desktop C CXX)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/uae/CMakeLists.txt)
target_link_options(uae PRIVATE -Wl,-z,defs)
