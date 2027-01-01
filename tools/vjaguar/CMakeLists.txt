# Desktop build of vjaguar for tools/headless
cmake_minimum_required(VERSION 3.16)
project(vjaguar_desktop C CXX)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/vjaguar/CMakeLists.txt)
target_link_options(vjaguar PRIVATE -Wl,-z,defs)
