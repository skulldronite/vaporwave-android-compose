# Host-side tests for the native engine core. Not part of the Gradle build; run with
#   cmake -S core/src/test/cpp -B <build dir> -G Ninja && cmake --build <build dir> && <build dir>/engine_tests
cmake_minimum_required(VERSION 3.22)
project(vaporwave_engine_tests LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(MAIN_CPP ${CMAKE_CURRENT_SOURCE_DIR}/../../main/cpp)
set(ENGINE_DIR ${MAIN_CPP}/engine)
include(${ENGINE_DIR}/engine_sources.cmake)
set(DECODE_DIR ${MAIN_CPP}/decode)
include(${DECODE_DIR}/decode_sources.cmake)
add_subdirectory(${CMAKE_CURRENT_SOURCE_DIR}/../../../../third_party third_party)

find_package(Threads REQUIRED)

add_executable(
  engine_tests
  main.cpp
  RingBufferTests.cpp
  ParameterRampTests.cpp
  EngineTransportTests.cpp
  EngineSoundTests.cpp
  DecodeSnifferTests.cpp
  DecodeWavTests.cpp
  DecodeResampleTests.cpp
  ${VW_ENGINE_SOURCES}
  ${VW_DECODE_SOURCES})
target_include_directories(engine_tests PRIVATE ${MAIN_CPP} ${CMAKE_CURRENT_SOURCE_DIR})
target_link_libraries(engine_tests PRIVATE vaporwave_vendor Threads::Threads)
