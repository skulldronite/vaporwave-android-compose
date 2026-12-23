#pragma once

#include "decode/Decoder.h"

#include <memory>

namespace vw {

// WAV, FLAC and MP3 through miniaudio, which also converts to the output rate.
class MiniaudioDecoder final : public IDecoder {
 public:
  // Takes over source.fd only when it succeeds. `countFrames` false skips measuring the length: for
  // MP3 that needs a scan of the whole file, and the app already knows the duration from the tags.
  static std::unique_ptr<MiniaudioDecoder> Open(TrackSource& source, uint32_t outRate, bool countFrames);

  ~MiniaudioDecoder() override;
  size_t read(float* dst, size_t frames) override;
  bool seek(uint64_t frame) override;
  [[nodiscard]] uint64_t totalFrames() const override { return m_total; }

 private:
  struct State;
  MiniaudioDecoder();

  std::unique_ptr<State> m_state;
  uint64_t m_total = 0;
};

}  // namespace vw
