cmake_minimum_required(VERSION 3.22)
project(katari_ncnn C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

set(NCNN_BUILD_TOOLS OFF CACHE BOOL "" FORCE)
set(NCNN_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(NCNN_BUILD_BENCHMARK OFF CACHE BOOL "" FORCE)
set(NCNN_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(NCNN_INSTALL_SDK OFF CACHE BOOL "" FORCE)
set(NCNN_SHARED_LIB OFF CACHE BOOL "" FORCE)
if(ANDROID)
    set(NCNN_VULKAN OFF CACHE BOOL "" FORCE)
else()
    set(NCNN_VULKAN ON CACHE BOOL "" FORCE)
    # Without it the library needs the system's libgomp.
    set(NCNN_SIMPLEOMP ON CACHE BOOL "" FORCE)
endif()

add_subdirectory(${NCNN_SOURCE_DIR} ncnn EXCLUDE_FROM_ALL)

add_library(katari_ncnn SHARED
    bindings/java_exceptions.cpp
    bindings/net_bindings.cpp
    bindings/extractor_bindings.cpp
    bindings/tensor_bindings.cpp
    bindings/mat_shapes.cpp
    bindings/cache_allocator_bindings.cpp
    layers/custom_layers.cpp
    layers/top_k_gather.cpp
    layers/multi_scale_deformable_attention.cpp
)
target_include_directories(katari_ncnn PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})
if(NOT ANDROID)
    target_include_directories(katari_ncnn PRIVATE ${JNI_INCLUDE_DIR} ${JNI_INCLUDE_DIR}/linux)
endif()
target_compile_options(katari_ncnn PRIVATE -Wall -Wextra -Werror -fopenmp -fvisibility=hidden -ffunction-sections)
target_link_libraries(katari_ncnn PRIVATE ncnn)
# Keeps ncnn's and the C++ runtime's symbols from clashing with other copies loaded in the process.
target_link_options(katari_ncnn PRIVATE
    -Wl,--version-script=${CMAKE_CURRENT_SOURCE_DIR}/exports.map
    -Wl,--gc-sections
    -Wl,--no-undefined
    -Wl,--strip-all
)
