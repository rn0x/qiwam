cmake_minimum_required(VERSION 3.22)
project(qiwam_whisper LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(WHISPER_DIR "" CACHE PATH "whisper.cpp source directory (tag v1.9.6)")
if(NOT WHISPER_DIR)
    message(FATAL_ERROR "Pass -DWHISPER_DIR=/path/to/whisper.cpp-1.9.6")
endif()

set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_IS_DEV OFF CACHE BOOL "" FORCE)
set(WHISPER_ALL_WARNINGS OFF CACHE BOOL "" FORCE)
set(WHISPER_ALL_WARNINGS_3RD_PARTY OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(GGML_CCACHE OFF CACHE BOOL "" FORCE)

add_subdirectory(${WHISPER_DIR} whisper_build EXCLUDE_FROM_ALL)

add_library(qiwam_whisper SHARED qiwam_whisper.cpp)
set(QIWAM_OUTPUT_NAME "qiwam_whisper" CACHE STRING "Output base name for the JNI library")
set_target_properties(qiwam_whisper PROPERTIES OUTPUT_NAME "${QIWAM_OUTPUT_NAME}")
target_include_directories(qiwam_whisper PRIVATE
    ${WHISPER_DIR}/include
    ${WHISPER_DIR}/ggml/include)
target_link_libraries(qiwam_whisper PRIVATE whisper ggml android log)
target_compile_options(qiwam_whisper PRIVATE -O2 -fvisibility=hidden -ffunction-sections -fdata-sections)
target_link_options(qiwam_whisper PRIVATE -Wl,--gc-sections -Wl,--exclude-libs,ALL -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384)
