#pragma once

#include "decode/Decoder.h"
#include "decode/SourcePcm.h"

#include <memory>
#include <vector>

namespace vw {

// Presents an ISourcePcm as an IDecoder at the engine's output rate, converting the sample rate with
// miniaudio's resampler when the two differ.
class ResampledDecoder final : public IDecoder {
 public:
  // Returns null if the source is unusable or the rate conversion cannot be set up.
  static std::unique_ptr<ResampledDecoder> Create(std::unique_ptr<ISourcePcm> source, uint32_t outRate);

  ~ResampledDecoder() override;
  size_t read(float* dst, size_t frames) override;
  bool seek(uint64_t frame) override;
  [[nodiscard]] uint64_t totalFrames() const override { return m_total; }

 private:
  struct Converter;
  ResampledDecoder(std::unique_ptr<ISourcePcm> source, uint32_t outRate);
  bool startConverter();
  size_t readConverted(float* dst, size_t frames);

  std::unique_ptr<ISourcePcm> m_source;
  std::unique_ptr<Converter> m_converter;  // null when no conversion is needed
  uint32_t m_outRate;
  uint64_t m_total = 0;
  std::vector<float> m_input;  // source frames read but not yet consumed by the converter
  size_t m_inputFrames = 0;
  bool m_sourceDone = false;
};

}  // namespace vw
