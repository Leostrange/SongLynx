cmake_minimum_required(VERSION 3.22.1)
project(songpress_engine)

# Stage 2: acestep.cpp core linked into the JNI library.
# Engine tree: ~/workspace/songpress-android/engine (acestep.cpp + ggml).
# Only acestep-core is built: CLI tools, HTTP server and tests are off
# (ACESTEP_BUILD_TOOLS=OFF, patched into engine/CMakeLists.txt).
set(ENGINE_DIR ${CMAKE_CURRENT_SOURCE_DIR}/../../../../../engine)

option(SONGPRESS_VULKAN "Build ggml-vulkan backend (optional, CPU fallback)" OFF)

# CRITICAL (0.2.3): AGP debug variant passes CMAKE_BUILD_TYPE=Debug, which
# left every native TU (ggml + engine) with NO -O flag at all (clang -O0).
# On device that made generation take hours (screenshot 2026-12-20: 134:44
# total, still on VAE tile 1/4) vs minutes for the Release host build.
# Force Release optimization for the native engine in every variant.
set(CMAKE_BUILD_TYPE Release CACHE STRING "" FORCE)
add_compile_options(-O3 -DNDEBUG)

# Static everything: backends register statically, no dlopen of backend .so
# (Android app native lib dir is not a ggml backend search path).
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(GGML_BACKEND_DL OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_CPU ON CACHE BOOL "" FORCE)
set(GGML_BLAS OFF CACHE BOOL "" FORCE)
set(GGML_CUDA OFF CACHE BOOL "" FORCE)
set(GGML_METAL OFF CACHE BOOL "" FORCE)
set(GGML_OPENCL OFF CACHE BOOL "" FORCE)
set(GGML_RPC OFF CACHE BOOL "" FORCE)
if(SONGPRESS_VULKAN)
    set(GGML_VULKAN ON CACHE BOOL "" FORCE)
else()
    set(GGML_VULKAN OFF CACHE BOOL "" FORCE)
endif()
set(ACESTEP_BUILD_TOOLS OFF CACHE BOOL "" FORCE)

# Target CPU: Cortex-A78 (Dimensity 7400 Ultra): NEON + dotprod + fp16.
# CRITICAL (0.2.4): A78 has NO i8mm (Armv8.6) and NO BF16. 0.2.3 was built
# with +i8mm and -O3; objdump of its libsongpress_engine.so shows 260 smmla
# (i8mm) instructions, so generation died with SIGILL immediately on device.
# At -O0 (<=0.2.2) the compiler emitted none, which hid the bug. Never add
# i8mm/bf16/sve to this march; verify with objdump after every native change.
add_compile_options(-march=armv8.2-a+dotprod+fp16)

if(SONGPRESS_VULKAN)
    # NDK sysroot ships the Vulkan C headers only; ggml-vulkan needs
    # Vulkan-Hpp (vulkan.hpp). Headers matching NDK VK_HEADER_VERSION 275
    # live in ~/toolchain/vulkan-hpp/include (KhronosGroup/Vulkan-Hpp v1.3.275).
    if(NOT EXISTS "${SONGPRESS_VULKAN_HPP_INCLUDE}/vulkan/vulkan.hpp")
        message(FATAL_ERROR "Vulkan-Hpp include directory not configured")
    endif()
    include_directories("${SONGPRESS_VULKAN_HPP_INCLUDE}")
endif()

add_subdirectory(${ENGINE_DIR} engine-build)

add_library(songpress_engine SHARED engine_jni.cpp)
target_compile_features(songpress_engine PRIVATE cxx_std_17)
target_include_directories(songpress_engine PRIVATE
    ${ENGINE_DIR}/src
    ${ENGINE_DIR}
    ${ENGINE_DIR}/ggml/include
)
find_library(log-lib log)
target_link_libraries(songpress_engine acestep-core ${log-lib} android)

# Segmind Vega cover art (0.3.7): libsonglynx_vega.so собирается отдельным
# CMake-проектом ../../engine-vega-jni (ggml sd.cpp конфликтует именами
# таргетов с ggml acestep.cpp здесь, как llama.cpp) и кладётся готовой в
# jniLibs (../engine-magenta/arm64-v8a). Здесь цели vega нет.

# Small standalone MIT-licensed MP3 encoder (same source tree as ACE-Step).
add_library(songlynx_mp3 SHARED mp3_jni.cpp)
target_compile_features(songlynx_mp3 PRIVATE cxx_std_17)
target_include_directories(songlynx_mp3 PRIVATE ${ENGINE_DIR})
