#pragma once

#include "decode/Decoder.h"
#include "engine/ParameterRamp.h"
#include "engine/RingBuffer.h"

#include <atomic>
#include <condition_variable>
#include <cstdint>
#include <memory>
#include <mutex>
#include <thread>

namespace vw {

// Real-time playback engine. A port of the Windows engine, minus its own EQ, volume and spectrum
// (the phone's system equalizer and volume do those jobs).
//
//   decoder thread:  file -> IDecoder -> RingBuffer          (does all disk/codec work, may block)
//   audio callback:  RingBuffer -> time-stretch -> fade -> soft clip -> device
//                    (never locks, never allocates, never calls back into Kotlin: it only sets flags)
//   app thread:      calls load/play/seek/set* and polls position()/consumeTrackEnded()
class AudioEngine {
 public:
  static constexpr float kMinSpeed = 0.25f, kMaxSpeed = 2.5f;
  static constexpr float kMinPitch = 0.5f, kMaxPitch = 2.0f;

  AudioEngine();
  ~AudioEngine();
  AudioEngine(const AudioEngine&) = delete;
  AudioEngine& operator=(const AudioEngine&) = delete;
  AudioEngine(AudioEngine&&) = delete;
  AudioEngine& operator=(AudioEngine&&) = delete;

  // Must be called before init(): how tracks are turned into decoders.
  void setDecoderOpener(DecoderOpener opener);
  // The output rate comes from the audio device (or the test); the caller pulls audio with render().
  bool init(uint32_t sampleRate);
  void shutdown();

  // transport (app thread)
  void load(TrackSource source, double hintSec, double startSec, bool autoplay);
  void clear();  // discard the current decoder and buffered audio without reporting a load failure
  void play();
  void pause();
  void seek(double sec);
  bool playing() const { return m_playing.load(); }
  bool hasTrack() const { return m_hasTrack.load(); }
  bool loading() const { return m_loading.load(); }
  // While a seek is on its way to the audio thread this is the seek target, so the app never sees the
  // old position again between the request and the jump.
  double position() const {
    bool const seeking = m_hasTrack.load() && m_seekIssued.load(std::memory_order_acquire) >
                                                  m_seekApplied.load(std::memory_order_acquire);
    return seeking ? m_seekTarget.load() : m_posSec.load();
  }
  double duration() const { return m_durationSec.load(); }
  // True once per finished track / failed load (polled by the app, which then advances the queue).
  bool consumeTrackEnded() { return m_trackEnded.exchange(false); }
  bool consumeLoadFailed() { return m_loadFailed.exchange(false); }

  // sound shaping
  void setSpeed(float s);  // tempo, 0.25..2.5 (pitch unchanged)
  void setPitch(float p);  // pitch multiplier, 0.5..2.0 (tempo unchanged)
  float speed() const { return m_speed.load(); }
  float pitch() const { return m_pitch.load(); }

  // diagnostics
  uint32_t sampleRate() const { return m_rate; }
  uint64_t underruns() const { return m_underruns.load(); }
  // Delivered music duration since init, excluding pauses, loading and underrun silence.
  double renderedSeconds() const { return static_cast<double>(m_outputFrames.load()) / m_rate; }

  // Audio callback body; public so tests and the output stream can pull audio.
  void render(float* out, uint32_t frames);

 private:
  struct Impl;
  struct Pending {
    bool hasLoad = false, hasSeek = false;
    TrackSource source;
    double hint = 0, seekSec = 0;
    uint64_t serial = 0;
    uint64_t seekId = 0;  // which seek() call asked for seekSec (0 = a load's resume position)
  };

  void decoderLoop();
  void renderBlock(float* out, uint32_t n);
  void startEpoch(double baseSec, uint64_t seekId = 0);
  void markSeekApplied(uint64_t id);
  void failLoad();  // decoder thread, command lock held: publishes "this load failed"

  std::unique_ptr<Impl> m;
  RingBuffer m_ring;
  DecoderOpener m_opener;
  uint32_t m_rate = 48000;
  std::atomic<bool> m_initialised{false};

  // producer -> consumer hand-off for discontinuities (load / seek)
  std::atomic<uint32_t> m_epoch{0};
  std::atomic<uint64_t> m_epochStart{0};
  std::atomic<uint64_t> m_epochSeekId{0};  // the seek that started the epoch, if one did
  std::atomic<double> m_epochBase{0};
  std::atomic<uint64_t> m_eofIdx{~0ull};

  // consumer-only state (audio thread)
  uint32_t m_localEpoch = 0;
  uint64_t m_consumed = 0;
  double m_base = 0, m_carry = 0;
  int64_t m_tail = -1;
  bool m_localEnded = false;
  bool m_tempoActive = false;
  bool m_primeStretch = false;  // the stretcher was just switched on / jumped: pre-roll it so the
                                // sound continues without a gap
  ParameterRamp m_speedRamp, m_pitchRamp;
  float m_pauseGain = 0;

  // shared state
  std::atomic<bool> m_playing{false}, m_hasTrack{false}, m_loading{false}, m_trackEnded{false},
      m_loadFailed{false};
  std::atomic<double> m_posSec{0}, m_durationSec{0};
  // seek() calls made / seen by the audio callback, and where the latest one points
  std::atomic<uint64_t> m_seekIssued{0}, m_seekApplied{0};
  std::atomic<double> m_seekTarget{0};
  std::atomic<float> m_speed{1.0f}, m_pitch{1.0f};
  std::atomic<uint64_t> m_serial{0}, m_underruns{0};
  std::atomic<uint64_t> m_outputFrames{0};

  // decoder thread plumbing
  std::thread m_thread;
  std::mutex m_cmdMutex;
  std::condition_variable m_cv;
  Pending m_pending;
  std::atomic<bool> m_quit{false};
};

}  // namespace vw
