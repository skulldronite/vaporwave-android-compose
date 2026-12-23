#pragma once

#include "decode/FdHandle.h"

#include <cstddef>
#include <cstdint>
#include <functional>
#include <memory>
#include <string>

namespace vw {

// Where a track's bytes come from: an open file descriptor (a content:// URI opened by the app) and the
// slice of it that holds the audio. The decoder that opens it takes over the descriptor.
struct TrackSource {
  FdHandle fd;
  int64_t offset = 0;
  int64_t length = 0;  // 0 = to the end of the file
  std::string mime;    // what the system reported, may be empty
  std::string name;    // file name or title, for logs and as a format hint
};

// A source of 32-bit float, interleaved stereo PCM at a fixed output rate. Used only from the engine's
// decoder thread (never from the audio callback).
class IDecoder {
 public:
  IDecoder() = default;
  IDecoder(const IDecoder&) = delete;
  IDecoder& operator=(const IDecoder&) = delete;
  IDecoder(IDecoder&&) = delete;
  IDecoder& operator=(IDecoder&&) = delete;
  virtual ~IDecoder() = default;

  // Reads up to `frames` frames. Returns 0 at the end of the stream (or on a fatal read error).
  virtual size_t read(float* dst, size_t frames) = 0;
  // Seeks to a frame index counted at the output rate.
  virtual bool seek(uint64_t frame) = 0;
  // Length in frames at the output rate, or 0 when it cannot be determined cheaply.
  [[nodiscard]] virtual uint64_t totalFrames() const = 0;
};

// Opens a decoder for `source` producing audio at `outRate`, or returns null if it cannot be decoded.
using DecoderOpener = std::function<std::unique_ptr<IDecoder>(TrackSource& source, uint32_t outRate)>;

}  // namespace vw
