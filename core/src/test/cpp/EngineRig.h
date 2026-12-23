#pragma once

#include "ToneDecoder.h"
#include "engine/AudioEngine.h"

#include <chrono>
#include <thread>
#include <vector>

namespace vwtest {

constexpr uint32_t kRate = 48000;

// An engine wired to ToneDecoder, plus helpers that play the part of the audio device.
class EngineRig {
 public:
  EngineRig() {
    engine.setDecoderOpener(ToneOpener());
    engine.init(kRate);
  }

  // Loads a tone of `milliseconds` and waits until the decoder thread has opened it and buffered some.
  void load(int64_t milliseconds, double startSec = 0.0, bool autoplay = true) {
    engine.load(ToneTrack(milliseconds), 0.0, startSec, autoplay);
    waitUntil([this] { return !engine.loading(); });
    std::this_thread::sleep_for(std::chrono::milliseconds(60));
  }

  // Gives the decoder thread time to apply a seek, load or clear, which it does asynchronously.
  static void settle() { std::this_thread::sleep_for(std::chrono::milliseconds(100)); }

  // Pulls `frames` of audio the way the device would, giving the decoder thread time to keep up.
  // Returns the last block (interleaved stereo) so tests can look at the samples.
  std::vector<float> pump(uint32_t frames) {
    std::vector<float> block;
    uint32_t done = 0;
    while (done < frames) {
      uint32_t const n = std::min<uint32_t>(frames - done, 4800);
      block.assign(static_cast<size_t>(n) * 2, 0.0f);
      engine.render(block.data(), n);
      done += n;
      std::this_thread::sleep_for(std::chrono::milliseconds(4));
    }
    return block;
  }

  template <typename Condition>
  bool waitUntil(Condition condition, int timeoutMs = 3000) {
    auto const end = std::chrono::steady_clock::now() + std::chrono::milliseconds(timeoutMs);
    while (!condition()) {
      if (std::chrono::steady_clock::now() > end) return false;
      std::this_thread::sleep_for(std::chrono::milliseconds(1));
    }
    return true;
  }

  vw::AudioEngine engine;
};

}  // namespace vwtest
