#pragma once

#include <cstddef>
#include <cstdint>

namespace vw {

// Decoded audio at whatever rate the file has, as interleaved stereo float. ResampledDecoder turns
// one of these into the engine's IDecoder at the output rate.
class ISourcePcm {
 public:
  ISourcePcm() = default;
  ISourcePcm(const ISourcePcm&) = delete;
  ISourcePcm& operator=(const ISourcePcm&) = delete;
  ISourcePcm(ISourcePcm&&) = delete;
  ISourcePcm& operator=(ISourcePcm&&) = delete;
  virtual ~ISourcePcm() = default;

  [[nodiscard]] virtual uint32_t sampleRate() const = 0;
  // Length in frames at sampleRate(), or 0 when unknown.
  [[nodiscard]] virtual uint64_t totalFrames() const = 0;
  // Returns 0 at the end of the stream (or on a fatal error).
  virtual size_t read(float* dst, size_t frames) = 0;
  virtual bool seek(uint64_t frame) = 0;
};

}  // namespace vw
