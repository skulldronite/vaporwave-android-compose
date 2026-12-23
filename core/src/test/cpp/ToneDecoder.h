#pragma once

#include "decode/Decoder.h"

#include <algorithm>
#include <cmath>
#include <memory>
#include <numbers>

namespace vwtest {

constexpr double kToneHz = 440.0;
constexpr float kToneAmplitude = 0.5f;

// The sample a ToneDecoder produces at `frame`; a pure function of the frame number, so a test can tell
// exactly which part of the track an output sample came from.
inline float ToneAt(uint64_t frame, uint32_t rate) {
  double const phase = 2.0 * std::numbers::pi * kToneHz * static_cast<double>(frame) / rate;
  return kToneAmplitude * static_cast<float>(std::sin(phase));
}

// A decoder that "plays" a sine tone of a fixed length.
class ToneDecoder : public vw::IDecoder {
 public:
  ToneDecoder(uint64_t totalFrames, uint32_t rate) : m_total(totalFrames), m_rate(rate) {}

  size_t read(float* dst, size_t frames) override {
    auto const n = static_cast<size_t>(std::min<uint64_t>(frames, m_total - m_pos));
    for (size_t i = 0; i < n; ++i) {
      float const v = ToneAt(m_pos + i, m_rate);
      dst[i * 2] = v;
      dst[i * 2 + 1] = v;
    }
    m_pos += n;
    return n;
  }
  bool seek(uint64_t frame) override {
    if (frame > m_total) return false;
    m_pos = frame;
    return true;
  }
  [[nodiscard]] uint64_t totalFrames() const override { return m_total; }

 private:
  uint64_t m_total, m_pos = 0;
  uint32_t m_rate;
};

// Test tracks are described by TrackSource::length, read as milliseconds; zero is a file that cannot be
// opened.
inline vw::DecoderOpener ToneOpener() {
  return [](vw::TrackSource& source, uint32_t rate) -> std::unique_ptr<vw::IDecoder> {
    if (source.length <= 0) return nullptr;
    return std::make_unique<ToneDecoder>(static_cast<uint64_t>(source.length) * rate / 1000, rate);
  };
}

inline vw::TrackSource ToneTrack(int64_t milliseconds) {
  vw::TrackSource source;
  source.length = milliseconds;
  source.name = "tone";
  return source;
}

}  // namespace vwtest
