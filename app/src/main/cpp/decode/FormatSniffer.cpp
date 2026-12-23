#include "decode/FormatSniffer.h"

#include <algorithm>
#include <cstring>

namespace vw {

namespace {

bool StartsWith(const uint8_t* data, size_t size, const char* tag, size_t offset = 0) {
  size_t const length = std::strlen(tag);
  return size >= offset + length && std::memcmp(data + offset, tag, length) == 0;
}

// An MPEG audio frame header: 11 sync bits, then a valid version, layer and bitrate/sample-rate index.
bool IsMpegFrameHeader(const uint8_t* d, size_t size) {
  if (size < 4 || d[0] != 0xFF || (d[1] & 0xE0) != 0xE0) return false;
  int const version = (d[1] >> 3) & 0x03;
  int const layer = (d[1] >> 1) & 0x03;
  int const bitrate = (d[2] >> 4) & 0x0F;
  int const rate = (d[2] >> 2) & 0x03;
  return version != 1 && layer != 0 && bitrate != 0x0F && rate != 3;
}

// An Ogg file whose first packet is a Vorbis identification header ("\x01vorbis"); Opus and others
// in an Ogg container go to the platform decoder instead.
bool IsOggVorbis(const uint8_t* data, size_t size) {
  if (!StartsWith(data, size, "OggS")) return false;
  const uint8_t tag[] = {0x01, 'v', 'o', 'r', 'b', 'i', 's'};
  size_t const limit = std::min<size_t>(size, 96);
  for (size_t i = 27; i + sizeof(tag) <= limit; ++i)
    if (std::memcmp(data + i, tag, sizeof(tag)) == 0) return true;
  return false;
}

}  // namespace

Container SniffContainer(const uint8_t* head, size_t size) {
  if (StartsWith(head, size, "RIFF") && StartsWith(head, size, "WAVE", 8)) return Container::Wav;
  if (StartsWith(head, size, "fLaC")) return Container::Flac;
  if (IsOggVorbis(head, size)) return Container::OggVorbis;
  // An ID3 tag in front of MP3 data. (FLAC and others may carry one too, but they are caught above.)
  if (StartsWith(head, size, "ID3")) return Container::Mp3;
  if (IsMpegFrameHeader(head, size)) return Container::Mp3;
  return Container::Other;
}

}  // namespace vw
