# Desktop build of the VICE C128 library for the headless runner (the app builds it from its own CMakeLists)
cmake_minimum_required(VERSION 3.16)
project(vice_c128_host C CXX)
add_subdirectory(${CMAKE_CURRENT_LIST_DIR}/../../app/src/main/cpp/third_party/vice_c128 vice_c128)
