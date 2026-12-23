#include "TestHarness.h"
#include "WavFile.h"
#include "decode/DecoderFactory.h"

#include <algorithm>
#include <cmath>
#include <vector>

namespace {

size_t ReadAll(vw::IDecoder& decoder, std::vector<float>& samples) {
  std::vector<float> block(2048 * 2);
  size_t total = 0;
  while (true) {
    size_t const got = decoder.read(block.data(), 2048);
    if (got == 0) break;
    samples.insert(samples.end(), block.begin(), block.begin() + static_cast<ptrdiff_t>(got * 2));
    total += got;
  }
  return total;
}

float Peak(const std::vector<float>& samples) {
  float peak = 0;
  for (float s : samples) peak = std::max(peak, std::fabs(s));
  return peak;
}

}  // namespace

TEST(WavAtTheOutputRateKeepsItsLengthAndLevel) {
  vw::TrackSource source = vwtest::SourceFromBytes(vwtest::SineWavBytes(48000, 48000, 440, 0.5), "same_rate.wav");
  auto decoder = vw::OpenDecoder(source, 48000);
  CHECK(decoder != nullptr);
  if (!decoder) return;
  CHECK(!source.fd.valid());  // the decoder took the descriptor
  CHECK(decoder->totalFrames() == 48000);
  std::vector<float> samples;
  CHECK(ReadAll(*decoder, samples) == 48000);
  CHECK_NEAR(Peak(samples), 0.5, 0.01);
}

TEST(WavAtAnotherRateIsConvertedToTheOutputRate) {
  vw::TrackSource source = vwtest::SourceFromBytes(vwtest::SineWavBytes(44100, 44100, 440, 0.5), "other_rate.wav");
  auto decoder = vw::OpenDecoder(source, 48000);
  CHECK(decoder != nullptr);
  if (!decoder) return;
  CHECK_NEAR(static_cast<double>(decoder->totalFrames()), 48000.0, 2.0);
  std::vector<float> samples;
  size_t const frames = ReadAll(*decoder, samples);
  CHECK_NEAR(static_cast<double>(frames), 48000.0, 64.0);
  CHECK_NEAR(Peak(samples), 0.5, 0.02);
}

TEST(WavSeekLandsAtTheRequestedFrame) {
  vw::TrackSource source = vwtest::SourceFromBytes(vwtest::SineWavBytes(48000, 48000, 440, 0.5), "seek.wav");
  auto decoder = vw::OpenDecoder(source, 48000);
  CHECK(decoder != nullptr);
  if (!decoder) return;
  CHECK(decoder->seek(24000));
  std::vector<float> samples;
  CHECK(ReadAll(*decoder, samples) == 24000);
  // Frame 24000 of a 440 Hz sine at 48 kHz: 440 * 0.5 s = 220 whole cycles, so it starts at phase 0.
  CHECK_NEAR(samples[0], 0.0, 0.01);
  CHECK(decoder->seek(0));
  samples.clear();
  CHECK(ReadAll(*decoder, samples) == 48000);
}

TEST(GarbageIsRejectedAndKeepsItsDescriptor) {
  std::vector<uint8_t> junk(4096, 0x5A);
  vw::TrackSource source = vwtest::SourceFromBytes(junk, "junk.bin");
  CHECK(vw::OpenDecoder(source, 48000) == nullptr);
  CHECK(source.fd.valid());
}

TEST(AnInvalidDescriptorIsRejected) {
  vw::TrackSource source;
  CHECK(vw::OpenDecoder(source, 48000) == nullptr);
}
