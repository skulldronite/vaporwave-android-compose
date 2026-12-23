#include "decode/PcmConvert.h"

#include <cstdint>
#include <cstring>

namespace vw {

namespace {

constexpr float kInt16Scale = 1.0F / 32768.0F;

template <typename Read>
size_t Convert(size_t frames, int channels, Read read, std::vector<float>& out) {
  size_t const base = out.size();
  out.resize(base + frames * 2);
  float* dst = out.data() + base;
  for (size_t i = 0; i < frames; ++i) {
    float const left = read(i * static_cast<size_t>(channels));
    dst[i * 2] = left;
    dst[i * 2 + 1] = channels > 1 ? read(i * static_cast<size_t>(channels) + 1) : left;
  }
  return frames;
}

}  // namespace

size_t AppendStereoFloat(const void* data, size_t bytes, int channels, int encoding, std::vector<float>& out) {
  if (data == nullptr || channels < 1) return 0;
  auto const* raw = static_cast<const uint8_t*>(data);
  if (encoding == kPcm16Bit) {
    size_t const frames = bytes / (sizeof(int16_t) * static_cast<size_t>(channels));
    return Convert(
        frames, channels,
        [raw](size_t index) {
          int16_t value = 0;
          std::memcpy(&value, raw + index * sizeof(value), sizeof(value));
          return static_cast<float>(value) * kInt16Scale;
        },
        out);
  }
  if (encoding == kPcmFloat) {
    size_t const frames = bytes / (sizeof(float) * static_cast<size_t>(channels));
    return Convert(
        frames, channels,
        [raw](size_t index) {
          float value = 0;
          std::memcpy(&value, raw + index * sizeof(value), sizeof(value));
          return value;
        },
        out);
  }
  return 0;
}

}  // namespace vw
