#pragma once

#include "decode/Decoder.h"
#include "decode/FileBytes.h"
#include "decode/SourcePcm.h"

#include <memory>

namespace vw {

// Ogg Vorbis through stb_vorbis, reading straight from the memory-mapped file.
class VorbisSource final : public ISourcePcm {
 public:
  // Takes over source.fd only when it succeeds.
  static std::unique_ptr<VorbisSource> Open(TrackSource& source);

  ~VorbisSource() override;
  [[nodiscard]] uint32_t sampleRate() const override { return m_rate; }
  [[nodiscard]] uint64_t totalFrames() const override { return m_total; }
  size_t read(float* dst, size_t frames) override;
  bool seek(uint64_t frame) override;

 private:
  VorbisSource() = default;

  std::unique_ptr<FileBytes> m_bytes;
  void* m_vorbis = nullptr;  // stb_vorbis*, kept opaque so this header stays light
  uint32_t m_rate = 0;
  int m_channels = 2;
  uint64_t m_total = 0;
};

}  // namespace vw
