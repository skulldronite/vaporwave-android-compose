#pragma once

#include "decode/Decoder.h"

#include <memory>

namespace vw {

// Picks a decoder from the file's first bytes: miniaudio for WAV/FLAC/MP3, stb_vorbis for Ogg Vorbis, and
// the platform decoder (Android only) for everything else or when the first choice cannot open the file.
// Returns null when no decoder can play it. Takes over source.fd only on success.
std::unique_ptr<IDecoder> OpenDecoder(TrackSource& source, uint32_t outRate);

}  // namespace vw
