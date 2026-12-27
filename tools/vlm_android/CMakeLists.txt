cmake_minimum_required(VERSION 3.22)
project(qiwam_vlm LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(LLAMA_DIR "" CACHE PATH "llama.cpp source directory (tag b13435)")
if(NOT LLAMA_DIR)
    message(FATAL_ERROR "Pass -DLLAMA_DIR=/path/to/llama.cpp-b13435")
endif()

set(LLAMA_BUILD_COMMON ON CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TOOLS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_APP OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_MTMD ON CACHE BOOL "" FORCE)
set(LLAMA_OPENSSL OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(MTMD_VIDEO OFF CACHE BOOL "" FORCE)
set(LLAMA_ALL_WARNINGS OFF CACHE BOOL "" FORCE)
set(LLAMA_ALL_WARNINGS_3RD_PARTY OFF CACHE BOOL "" FORCE)

add_subdirectory(${LLAMA_DIR} llama_build EXCLUDE_FROM_ALL)

add_library(qiwam_vlm SHARED qiwam_vlm.cpp)
set(QIWAM_OUTPUT_NAME "qiwam_vlm" CACHE STRING "Output base name for the JNI library")
set_target_properties(qiwam_vlm PROPERTIES OUTPUT_NAME "${QIWAM_OUTPUT_NAME}")
target_include_directories(qiwam_vlm PRIVATE
    ${LLAMA_DIR}/include
    ${LLAMA_DIR}/common
    ${LLAMA_DIR}/tools/mtmd
    ${LLAMA_DIR}/ggml/include)
target_link_libraries(qiwam_vlm PRIVATE mtmd llama-common llama ggml android log)
target_compile_options(qiwam_vlm PRIVATE -O2 -fvisibility=hidden -ffunction-sections -fdata-sections)
target_link_options(qiwam_vlm PRIVATE -Wl,--gc-sections -Wl,--exclude-libs,ALL -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384)
