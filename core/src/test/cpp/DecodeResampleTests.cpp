#include "TestHarness.h"
#include "decode/PcmConvert.h"
#include "decode/ResampledDecoder.h"

#include <algorithm>
#include <cstdint>
#include <cstring>
#include <memory>
#include <vector>

namespace {

// A source of constant 0.5 on both channels, `frames` long.
class ConstantSource final : public vw::ISourcePcm {
 public:
  ConstantSource(uint32_t rate, uint64_t frames) : m_rate(rate), m_frames(frames) {}
  uint32_t sampleRate() const override { return m_rate; }
  uint64_t totalFrames() const override { return m_frames; }
  size_t read(float* dst, size_t frames) override {
    size_t const n = static_cast<size_t>(std::min<uint64_t>(frames, m_frames - m_pos));
    std::fill(dst, dst + n * 2, 0.5F);
    m_pos += n;
    return n;
  }
  bool seek(uint64_t frame) override {
    m_pos = std::min(frame, m_frames);
    return true;
  }

 private:
  uint32_t m_rate;
  uint64_t m_frames;
  uint64_t m_pos = 0;
};

size_t Drain(vw::IDecoder& decoder, std::vector<float>& out) {
  std::vector<float> block(1000 * 2);
  size_t total = 0;
  for (size_t got; (got = decoder.read(block.data(), 1000)) > 0;) {
    out.insert(out.end(), block.begin(), block.begin() + static_cast<ptrdiff_t>(got * 2));
    total += got;
  }
  return total;
}

}  // namespace

TEST(SameRateIsPassedThroughUntouched) {
  auto decoder = vw::ResampledDecoder::Create(std::make_unique<ConstantSource>(48000, 5000), 48000);
  CHECK(decoder != nullptr);
  if (!decoder) return;
  std::vector<float> out;
  CHECK(Drain(*decoder, out) == 5000);
  CHECK(decoder->totalFrames() == 5000);
  CHECK(out.front() == 0.5F && out.back() == 0.5F);
}

TEST(UpsamplingDoublesTheLengthAndKeepsTheLevel) {
  auto decoder = vw::ResampledDecoder::Create(std::make_unique<ConstantSource>(24000, 24000), 48000);
  CHECK(decoder != nullptr);
  if (!decoder) return;
  CHECK(decoder->totalFrames() == 48000);
  std::vector<float> out;
  size_t const frames = Drain(*decoder, out);
  CHECK_NEAR(static_cast<double>(frames), 48000.0, 64.0);
  CHECK_NEAR(out[out.size() / 2], 0.5, 0.01);
}

TEST(DownsamplingHalvesTheLength) {
  auto decoder = vw::ResampledDecoder::Create(std::make_unique<ConstantSource>(96000, 96000), 48000);
  CHECK(decoder != nullptr);
  if (!decoder) return;
  std::vector<float> out;
  CHECK_NEAR(static_cast<double>(Drain(*decoder, out)), 48000.0, 64.0);
}

TEST(SeekRestartsTheConversionAtTheMatchingSourceFrame) {
  auto decoder = vw::ResampledDecoder::Create(std::make_unique<ConstantSource>(24000, 24000), 48000);
  CHECK(decoder != nullptr);
  if (!decoder) return;
  std::vector<float> out;
  Drain(*decoder, out);
  CHECK(decoder->seek(36000));  // 0.75 s, so a quarter of the track is left
  out.clear();
  CHECK_NEAR(static_cast<double>(Drain(*decoder, out)), 12000.0, 64.0);
}

TEST(UnusableSourcesAreRejected) {
  CHECK(vw::ResampledDecoder::Create(nullptr, 48000) == nullptr);
  CHECK(vw::ResampledDecoder::Create(std::make_unique<ConstantSource>(0, 10), 48000) == nullptr);
  CHECK(vw::ResampledDecoder::Create(std::make_unique<ConstantSource>(44100, 10), 0) == nullptr);
}

TEST(Pcm16ConvertsToFloatAndMonoIsDuplicated) {
  const int16_t mono[] = {16384, -16384};
  std::vector<float> out;
  CHECK(vw::AppendStereoFloat(mono, sizeof(mono), 1, vw::kPcm16Bit, out) == 2);
  CHECK_NEAR(out[0], 0.5, 1e-6);
  CHECK_NEAR(out[1], 0.5, 1e-6);
  CHECK_NEAR(out[2], -0.5, 1e-6);
  CHECK_NEAR(out[3], -0.5, 1e-6);
}

TEST(FloatPcmWithExtraChannelsKeepsTheFrontPair) {
  const float surround[] = {0.1F, 0.2F, 0.9F, 0.9F, 0.9F, 0.9F};  // one 6-channel frame
  std::vector<float> out;
  CHECK(vw::AppendStereoFloat(surround, sizeof(surround), 6, vw::kPcmFloat, out) == 1);
  CHECK_NEAR(out[0], 0.1, 1e-6);
  CHECK_NEAR(out[1], 0.2, 1e-6);
}

TEST(PartialFramesAndUnknownEncodingsProduceNothing) {
  const int16_t data[] = {1, 2, 3};
  std::vector<float> out;
  CHECK(vw::AppendStereoFloat(data, sizeof(data), 2, vw::kPcm16Bit, out) == 1);  // the odd sample is dropped
  CHECK(vw::AppendStereoFloat(data, sizeof(data), 2, 99, out) == 0);
  CHECK(vw::AppendStereoFloat(nullptr, 4, 2, vw::kPcm16Bit, out) == 0);
  CHECK(vw::AppendStereoFloat(data, sizeof(data), 0, vw::kPcm16Bit, out) == 0);
}
