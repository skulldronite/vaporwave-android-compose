# Vendored libraries, kept apart from the app's code and built without its warning rules.
# The library folders are unmodified upstream files: update them by replacing them, never by editing.
# Only impl/ is ours; it holds the translation units that compile the single-file libraries.

add_library(vaporwave_vendor STATIC impl/MiniaudioImpl.cpp impl/StbVorbisImpl.c)

# Only the decoding half of miniaudio is used; the Oboe output replaces its device layer.
target_compile_definitions(
  vaporwave_vendor PUBLIC MA_NO_DEVICE_IO MA_NO_ENCODING MA_NO_GENERATION MA_NO_ENGINE MA_NO_NODE_GRAPH
                          MA_NO_RESOURCE_MANAGER)

# SYSTEM keeps warnings from these headers out of the app's own translation units.
target_include_directories(vaporwave_vendor SYSTEM PUBLIC ${CMAKE_CURRENT_SOURCE_DIR}
                                                          ${CMAKE_CURRENT_SOURCE_DIR}/signalsmith-stretch)

target_compile_options(vaporwave_vendor PRIVATE -w)
set_target_properties(vaporwave_vendor PROPERTIES POSITION_INDEPENDENT_CODE ON)
