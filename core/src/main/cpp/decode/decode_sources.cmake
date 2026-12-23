# Decoder sources shared by the Android library and the host tests. Needs DECODE_DIR set by the includer.
set(VW_DECODE_SOURCES
    ${DECODE_DIR}/DecoderFactory.cpp
    ${DECODE_DIR}/FileBytes.cpp
    ${DECODE_DIR}/FormatSniffer.cpp
    ${DECODE_DIR}/MiniaudioDecoder.cpp
    ${DECODE_DIR}/PcmConvert.cpp
    ${DECODE_DIR}/ResampledDecoder.cpp
    ${DECODE_DIR}/VorbisSource.cpp)
