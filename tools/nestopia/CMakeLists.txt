# Desktop build of Nestopia for tools/headless
cmake_minimum_required(VERSION 3.16)
project(nestopia_desktop C CXX)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/nestopia/CMakeLists.txt)
target_link_options(nestopia PRIVATE -Wl,-z,defs)
