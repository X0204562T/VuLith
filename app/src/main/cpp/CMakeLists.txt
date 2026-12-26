cmake_minimum_required(VERSION 3.22)
project(vulith_probe CXX C)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
add_link_options("-Wl,-z,max-page-size=16384")

set(NATIVE ${CMAKE_CURRENT_SOURCE_DIR}/../../../../native)
# Fetched by scripts/fetch_deps.sh
add_subdirectory(${NATIVE}/third_party/libadrenotools adrenotools)

add_library(vulith_probe SHARED probe_jni.cpp ${NATIVE}/common/vk_verify.cpp)
target_include_directories(vulith_probe PRIVATE ${NATIVE}/common)
target_link_libraries(vulith_probe adrenotools log dl)
