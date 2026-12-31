# Desktop build of the VICE C64 library for the headless runner (the app builds it from its own CMakeLists)
cmake_minimum_required(VERSION 3.16)
project(vice_c64_host C CXX)
add_subdirectory(${CMAKE_CURRENT_LIST_DIR}/../../app/src/main/cpp/third_party/vice_c64 vice_c64)
