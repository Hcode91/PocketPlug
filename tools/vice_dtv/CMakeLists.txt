# Desktop build of the VICE C64 DTV library for the headless runner (the app builds it from its own CMakeLists)
cmake_minimum_required(VERSION 3.16)
project(vice_dtv_host C CXX)
include(${CMAKE_CURRENT_LIST_DIR}/../../app/src/main/cpp/third_party/vice_dtv/CMakeLists.txt)
