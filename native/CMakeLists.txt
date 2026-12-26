cmake_minimum_required(VERSION 3.22)
project(vulith_native CXX C)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
add_link_options("-Wl,-z,max-page-size=16384")

# Fetched by scripts/fetch_deps.sh
add_subdirectory(third_party/libadrenotools adrenotools)

add_library(vulith_loader SHARED loader/vulith_loader.cpp loader/got_hook.cpp common/vk_verify.cpp)
target_include_directories(vulith_loader PRIVATE common loader)
target_link_libraries(vulith_loader adrenotools log dl)

add_library(vulith_zygisk SHARED zygisk/module.cpp)
target_include_directories(vulith_zygisk PRIVATE third_party/zygisk)
target_compile_options(vulith_zygisk PRIVATE -fno-exceptions -fno-rtti -fvisibility=hidden)
target_link_libraries(vulith_zygisk log dl)
