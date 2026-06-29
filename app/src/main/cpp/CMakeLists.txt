cmake_minimum_required(VERSION 3.18)
project(AniMateNative LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(animatenative SHARED
    jni/native_bridge.cpp
    BrushEngine.cpp
)

target_include_directories(animatenative PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
)

find_library(log-lib log)
target_link_libraries(animatenative
    android
    jnigraphics
    ${log-lib}
)

target_compile_options(animatenative PRIVATE
    -Wall -Wextra -Wno-unused-parameter -O2
)
