#pragma once

#include <cstdint>

namespace vw {

// Eases a value (playback speed or pitch) to a new target over 250 ms so a slider move never jumps.
// Owned exclusively by the audio callback.
struct ParameterRamp {
  float current = 1, target = 1, start = 1;
  uint32_t elapsed = 0, duration = 0;

  void reset(float value);
  // Advances by `frames` towards `value` and returns the block's mean parameter.
  float advance(float value, uint32_t frames, uint32_t rate);
  [[nodiscard]] bool moving() const { return elapsed < duration; }
};

}  // namespace vw
