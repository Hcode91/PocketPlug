# Desktop build of the PC engine (86Box) for tools/headless
cmake_minimum_required(VERSION 3.16)
project(pcbox_desktop C CXX)
set(CMAKE_CXX_STANDARD 17)
include(${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp/third_party/pcbox/CMakeLists.txt)
target_link_libraries(pcbox pthread)
