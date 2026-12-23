#pragma once

#include <cstddef>
#include <cstdint>

namespace vw {

// What the first bytes of a file say it is, which decides which decoder is tried first.
enum class Container { Wav, Flac, Mp3, OggVorbis, Other };

Container SniffContainer(const uint8_t* head, size_t size);
// Length of the ID3v2 tag the file starts with, header and footer included, or 0 when there is none.
size_t Id3TagBytes(const uint8_t* head, size_t size);

}  // namespace vw
