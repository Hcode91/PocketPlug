# Desktop build of Tsugaru for tools/headless
cmake_minimum_required(VERSION 3.16)
project(tsugaru_desktop CXX)
set(CMAKE_CXX_STANDARD 17)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/tsugaru/CMakeLists.txt)
target_link_libraries(tsugaru pthread)
