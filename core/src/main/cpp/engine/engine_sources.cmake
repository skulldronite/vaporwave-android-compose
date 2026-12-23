# The platform-neutral engine core, shared by the Android build and the host-side tests.
# ENGINE_DIR must point at the folder that holds this file.
set(VW_ENGINE_SOURCES
    ${ENGINE_DIR}/AudioEngine.cpp
    ${ENGINE_DIR}/EngineDecode.cpp
    ${ENGINE_DIR}/EngineRender.cpp
    ${ENGINE_DIR}/EngineTransport.cpp
    ${ENGINE_DIR}/ParameterRamp.cpp)
