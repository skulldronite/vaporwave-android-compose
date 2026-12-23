#pragma once

#include "engine/AudioEngine.h"

#include <oboe/Oboe.h>

#include <atomic>
#include <memory>
#include <mutex>

namespace vw {

// Plays an AudioEngine through an Oboe stream. The stream is a normal (non low-latency) one so the system
// equalizer can attach to its audio session. It follows the output device: when the route changes the
// stream is reopened, and after a few idle seconds it stops so the audio hardware can sleep.
class OboeOutput {
 public:
  explicit OboeOutput(AudioEngine& engine);
  ~OboeOutput();
  OboeOutput(const OboeOutput&) = delete;
  OboeOutput& operator=(const OboeOutput&) = delete;

  // Makes sure a stream is open and running; cheap when it already is. False if the device is unavailable.
  bool ensureRunning();
  void close();
  void setDucked(bool ducked) { m_ducked.store(ducked, std::memory_order_relaxed); }
  // The audio session id of the current stream, or 0 when none is open.
  [[nodiscard]] int sessionId() const { return m_sessionId.load(); }

 private:
  class Bridge;
  oboe::DataCallbackResult onAudioReady(void* data, int32_t frames);
  void onStreamLost(oboe::AudioStream* stream);
  bool openLocked();

  AudioEngine& m_engine;
  std::shared_ptr<Bridge> m_bridge;
  std::shared_ptr<oboe::AudioStream> m_stream;
  std::mutex m_mutex;
  bool m_closed = false;
  std::atomic<int> m_sessionId{0};
  std::atomic<bool> m_idleStopped{false};
  std::atomic<uint64_t> m_idleFrames{0};
  std::atomic<bool> m_ducked{false};
  float m_focusGain = 1.0f;  // audio callback only; never changes the system music volume
};

}  // namespace vw
