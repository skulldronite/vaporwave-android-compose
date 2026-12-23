cmake_minimum_required(VERSION 3.22.1)
project(vaporwave_engine LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Oboe comes from the Gradle dependency (Prefab package).
find_package(oboe REQUIRED CONFIG)

set(ENGINE_DIR ${CMAKE_CURRENT_SOURCE_DIR}/engine)
include(${ENGINE_DIR}/engine_sources.cmake)

set(DECODE_DIR ${CMAKE_CURRENT_SOURCE_DIR}/decode)
include(${DECODE_DIR}/decode_sources.cmake)

add_subdirectory(${CMAKE_CURRENT_SOURCE_DIR}/../../../../third_party third_party)

add_library(
  vaporwave_engine SHARED
  jni/EngineJni.cpp
  jni/TransportJni.cpp
  output/OboeOutput.cpp
  ${VW_ENGINE_SOURCES}
  ${VW_DECODE_SOURCES}
  ${DECODE_DIR}/MediaCodecSource.cpp)

target_include_directories(vaporwave_engine PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})
target_compile_options(vaporwave_engine PRIVATE -Werror)
target_link_libraries(vaporwave_engine PRIVATE vaporwave_vendor oboe::oboe android log mediandk)

# Android 15+ devices may use 16 KB memory pages; keep the alignment explicit.
target_link_options(vaporwave_engine PRIVATE -Wl,-z,max-page-size=16384)
