# Desktop build of the VICE Plus/4 library for the headless runner (the app builds it from its own CMakeLists)
cmake_minimum_required(VERSION 3.16)
project(vice_plus4_host C CXX)
add_subdirectory(${CMAKE_CURRENT_LIST_DIR}/../../app/src/main/cpp/third_party/vice_plus4 vice_plus4)
