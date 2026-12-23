#include "output/OboeOutput.h"

#include "engine/EngineLog.h"

#include <algorithm>

namespace vw {

namespace {
constexpr uint64_t kIdleSecondsBeforeStop = 3;
}  // namespace

// Closing the stream waits for data callbacks; detachErrors also waits for asynchronous error callbacks.
class OboeOutput::Bridge final : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
 public:
  explicit Bridge(OboeOutput* owner) : m_owner(owner), m_errorOwner(owner) {}

  oboe::DataCallbackResult onAudioReady(oboe::AudioStream* /*stream*/, void* data, int32_t frames) override {
    return m_owner->onAudioReady(data, frames);
  }
  void onErrorAfterClose(oboe::AudioStream* stream, oboe::Result error) override {
    std::scoped_lock const lock(m_errorMutex);
    Log("output stream lost: %s", oboe::convertToText(error));
    if (m_errorOwner) m_errorOwner->onStreamLost(stream);
  }
  void detachErrors() {
    std::scoped_lock const lock(m_errorMutex);
    m_errorOwner = nullptr;
  }

 private:
  OboeOutput* m_owner;
  std::mutex m_errorMutex;
  OboeOutput* m_errorOwner;
};

OboeOutput::OboeOutput(AudioEngine& engine) : m_engine(engine), m_bridge(std::make_shared<Bridge>(this)) {}

OboeOutput::~OboeOutput() { close(); }

oboe::DataCallbackResult OboeOutput::onAudioReady(void* data, int32_t frames) {
  m_engine.render(static_cast<float*>(data), static_cast<uint32_t>(frames));
  float* samples = static_cast<float*>(data);
  float const target = m_ducked.load(std::memory_order_relaxed) ? 0.2f : 1.0f;
  float const step = 1.0f / (0.02f * m_engine.sampleRate());
  for (int32_t frame = 0; frame < frames; ++frame) {
    m_focusGain += std::clamp(target - m_focusGain, -step, step);
    samples[frame * 2] *= m_focusGain;
    samples[frame * 2 + 1] *= m_focusGain;
  }
  if (m_engine.playing()) {
    m_idleFrames.store(0, std::memory_order_relaxed);
    return oboe::DataCallbackResult::Continue;
  }
  uint64_t const idle = m_idleFrames.fetch_add(static_cast<uint64_t>(frames), std::memory_order_relaxed);
  if (idle < kIdleSecondsBeforeStop * m_engine.sampleRate()) return oboe::DataCallbackResult::Continue;
  m_idleStopped.store(true, std::memory_order_release);
  return oboe::DataCallbackResult::Stop;
}

bool OboeOutput::openLocked() {
  oboe::AudioStreamBuilder builder;
  builder.setDirection(oboe::Direction::Output)
      ->setPerformanceMode(oboe::PerformanceMode::None)
      ->setSharingMode(oboe::SharingMode::Shared)
      ->setFormat(oboe::AudioFormat::Float)
      ->setChannelCount(oboe::ChannelCount::Stereo)
      ->setSampleRate(static_cast<int32_t>(m_engine.sampleRate()))
      ->setSampleRateConversionQuality(oboe::SampleRateConversionQuality::Medium)
      ->setUsage(oboe::Usage::Media)
      ->setContentType(oboe::ContentType::Music)
      ->setSessionId(oboe::SessionId::Allocate)
      ->setDataCallback(m_bridge)
      ->setErrorCallback(m_bridge);
  std::shared_ptr<oboe::AudioStream> stream;
  oboe::Result result = builder.openStream(stream);
  if (result != oboe::Result::OK) {
    Log("cannot open output: %s", oboe::convertToText(result));
    return false;
  }
  m_idleFrames.store(0);
  m_idleStopped.store(false);
  result = stream->requestStart();
  if (result != oboe::Result::OK) {
    Log("cannot start output: %s", oboe::convertToText(result));
    stream->close();
    return false;
  }
  m_stream = std::move(stream);
  m_sessionId.store(static_cast<int>(m_stream->getSessionId()));
  Log("output open: %d Hz, session %d", m_stream->getSampleRate(), m_sessionId.load());
  return true;
}

bool OboeOutput::ensureRunning() {
  std::scoped_lock const lock(m_mutex);
  if (m_closed) return false;
  if (m_stream && !m_idleStopped.load(std::memory_order_acquire)) return true;
  if (m_stream) {  // it stopped itself while idle: start the same stream again
    // The callback may still be returning Stop. Finish that transition before requesting Start.
    if (m_stream->getState() == oboe::StreamState::Stopped || m_stream->stop() == oboe::Result::OK) {
      m_idleFrames.store(0);
      m_idleStopped.store(false);
      if (m_stream->requestStart() == oboe::Result::OK) return true;
    }
    m_stream->close();
    m_stream.reset();
    m_sessionId.store(0);
  }
  return openLocked();
}

void OboeOutput::onStreamLost(oboe::AudioStream* stream) {
  std::scoped_lock const lock(m_mutex);
  if (m_closed || m_stream.get() != stream) return;
  m_stream.reset();
  m_sessionId.store(0);
  if (m_engine.playing()) openLocked();  // otherwise the next play() opens a fresh stream
}

void OboeOutput::close() {
  std::shared_ptr<oboe::AudioStream> stream;
  {
    std::scoped_lock const lock(m_mutex);
    m_closed = true;
    stream = std::move(m_stream);
    m_sessionId.store(0);
  }
  m_bridge->detachErrors();
  if (stream) {
    stream->stop();
    stream->close();
  }
}

}  // namespace vw
