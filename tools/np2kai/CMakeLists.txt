# Desktop build of the NP2kai library for the headless runner (the app builds it from its own CMakeLists)
cmake_minimum_required(VERSION 3.16)
project(np2kai_host C CXX)
include(${CMAKE_CURRENT_LIST_DIR}/../../app/src/main/cpp/third_party/np2kai/CMakeLists.txt)
