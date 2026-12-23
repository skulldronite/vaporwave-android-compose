#include "engine/AudioEngine.h"

#include "engine/EngineInternal.h"
#include "engine/EngineLog.h"

#include <algorithm>
#include <bit>
#include <cstdint>
#include <exception>
#include <utility>
#include <vector>

namespace vw {

namespace {
constexpr uint32_t kBlock = 1024;                 // frames processed per inner block
constexpr size_t kRingFrames = size_t{1} << 17u;  // ~2.7 s at 48 kHz

// Cheap repeatable noise for warming the stretcher up.
void FillNoise(std::vector<float>& v, uint32_t& seed) {
  for (auto& s : v) {
    seed = seed * 1664525u + 1013904223u;
    s = (static_cast<float>(std::bit_cast<int32_t>(seed)) / 2147483648.0f) * 0.2f;
  }
}

// Runs the stretcher on noise so any lazy allocation happens now, not on the audio thread.
void WarmUp(signalsmith::stretch::SignalsmithStretch<float>& stretch) {
  std::vector<float> a(4096), b(4096);
  uint32_t seed = 12345;
  FillNoise(a, seed);
  float* ip[2] = {a.data(), a.data()};
  float* op[2] = {b.data(), b.data()};
  stretch.setTransposeFactor(1.1f);
  for (int i = 0; i < 4; ++i)
    stretch.process(ip, 3000, op, 2400);
  // and the pre-roll path (it allocates on first use)
  std::vector<float> c(32768, 0.0f);
  FillNoise(c, seed);
  int const length = stretch.outputSeekLength(1.1f);
  if (length > 0 && std::cmp_less_equal(length, c.size())) {
    float* sp[2] = {c.data(), c.data()};
    stretch.outputSeek(sp, length);
  }
  stretch.reset();
}
}  // namespace

AudioEngine::AudioEngine() : m(std::make_unique<Impl>()) {}

AudioEngine::~AudioEngine() {
  shutdown();
}

void AudioEngine::setDecoderOpener(DecoderOpener opener) {
  m_opener = std::move(opener);
}

bool AudioEngine::init(uint32_t sampleRate) {
  if (m_initialised) return true;
  if (sampleRate < 8000 || sampleRate > 384000) return false;
  m_rate = sampleRate;
  m_ring.init(kRingFrames);
  m_pending = Pending{};
  m_epoch = 0;
  m_epochStart = 0;
  m_epochBase = 0;
  m_eofIdx = ~0ull;
  m_localEpoch = 0;
  m_consumed = 0;
  m_base = m_carry = 0;
  m_tail = -1;
  m_localEnded = m_tempoActive = m_primeStretch = false;
  m_speedRamp.reset(m_speed.load());
  m_pitchRamp.reset(m_pitch.load());
  m_pauseGain = 0;
  m_hasTrack = false;
  m_playing = false;
  m_loading = false;
  m_trackEnded = false;
  m_loadFailed = false;
  m_posSec = 0;
  m_durationSec = 0;
  m_underruns = 0;
  m_outputFrames = 0;

  m->inL.assign(8192, 0);
  m->inR.assign(8192, 0);
  m->outL.assign(kBlock, 0);
  m->outR.assign(kBlock, 0);
  m->tmp.assign(size_t{32768} * 2, 0);
  m->seekL.assign(32768, 0);
  m->seekR.assign(32768, 0);

  m->stretch.presetDefault(2, static_cast<float>(m_rate), true);
  WarmUp(m->stretch);

  m_initialised = true;
  m_quit = false;
  try {
    m_thread = std::thread([this] {
      while (!m_quit.load()) {
        try {
          decoderLoop();
        } catch (std::exception const& error) {
          // The track is given up on, but the thread goes back to work so the next one can still load.
          Log("audio decoder failed: %s", error.what());
          std::scoped_lock const lock(m_cmdMutex);
          failLoad();
        }
      }
    });
  } catch (...) {
    shutdown();
    throw;
  }
  Log("audio engine ready: %u Hz", m_rate);
  return true;
}

void AudioEngine::shutdown() {
  if (!m_initialised) return;
  m_initialised = false;
  {
    std::scoped_lock const lock(m_cmdMutex);  // or the decoder thread could miss this and sleep for good
    m_quit = true;
  }
  m_cv.notify_all();
  if (m_thread.joinable()) m_thread.join();
}

}  // namespace vw
