#include "engine/EngineInternal.h"

#include <algorithm>
#include <cmath>
#include <cstring>
#include <utility>

namespace vw {

namespace {
constexpr uint32_t kBlock = 1024;

float SoftClip(float x) {
  const float t = 0.9f;
  float const a = std::fabs(x);
  if (a <= t) return x;
  float const s = x < 0 ? -1.0f : 1.0f;
  return s * (t + (1.0f - t) * std::tanh((a - t) / (1.0f - t)));
}

}  // namespace

// Audio callback
void AudioEngine::render(float* out, uint32_t frames) {
  if (!m_initialised) {
    std::memset(out, 0, static_cast<size_t>(frames) * 2 * sizeof(float));
    return;
  }
  uint32_t done = 0;
  while (done < frames) {
    bool const changing = m_speedRamp.moving() || m_pitchRamp.moving() ||
                          m_speed.load(std::memory_order_relaxed) != m_speedRamp.target ||
                          m_pitch.load(std::memory_order_relaxed) != m_pitchRamp.target;
    uint32_t const n = std::min(frames - done, changing ? uint32_t{128} : kBlock);
    renderBlock(out + static_cast<size_t>(done) * 2, n);
    done += n;
  }
}

void AudioEngine::renderBlock(float* out, uint32_t n) {
  Impl& impl = *m;

  // 1. A seek / new track happened: drop whatever stale audio is queued.
  uint32_t const ep = m_epoch.load(std::memory_order_acquire);
  if (ep != m_localEpoch) {
    m_localEpoch = ep;
    m_ring.setReadPos(m_epochStart.load(std::memory_order_relaxed));
    m_consumed = 0;
    m_base = m_epochBase.load(std::memory_order_relaxed);
    m_carry = 0;
    m_tail = -1;
    m_localEnded = false;
    m_tempoActive = false;
    impl.stretch.reset();
    m_primeStretch = true;
    m_posSec.store(m_base, std::memory_order_relaxed);
    markSeekApplied(m_epochSeekId.load(std::memory_order_relaxed));
  }

  bool const wantPlay = m_playing.load(std::memory_order_relaxed) && !m_loading && m_localEpoch != 0;
  const float rampStep = 1.0f / (0.010f * static_cast<float>(m_rate));

  if (!wantPlay && m_pauseGain <= 0.0f) {
    m_speedRamp.reset(m_speed.load(std::memory_order_relaxed));
    m_pitchRamp.reset(m_pitch.load(std::memory_order_relaxed));
    std::memset(out, 0, static_cast<size_t>(n) * 2 * sizeof(float));
    return;
  }

  // 2. How much source audio does this block consume?
  float const playbackSpeed = m_speedRamp.advance(m_speed.load(std::memory_order_relaxed), n, m_rate);
  float const playbackPitch = m_pitchRamp.advance(m_pitch.load(std::memory_order_relaxed), n, m_rate);
  // Keep the established pipeline through unity to avoid dropping its buffered audio.
  // A new track or seek can safely restore the normal-speed bypass.
  bool const tempo = m_tempoActive || playbackSpeed != 1.0f || playbackPitch != 1.0f;
  if (tempo != m_tempoActive) {
    m_tempoActive = tempo;
    if (tempo) {
      impl.stretch.reset();
      m_primeStretch = true;
    }
  }
  if (tempo) impl.stretch.setTransposeFactor(playbackPitch);
  uint32_t need = n;
  if (tempo) {
    double const d = static_cast<double>(n) * playbackSpeed + m_carry;
    need = static_cast<uint32_t>(d);
    m_carry = d - need;
  } else {
    m_carry = 0;
  }

  uint64_t const eofIdx = m_eofIdx.load(std::memory_order_acquire);
  bool const atEof = eofIdx != ~0ull;
  size_t availableFrames = m_ring.readable();
  if (atEof) {
    uint64_t const remainingFrames = eofIdx > m_ring.readPos() ? eofIdx - m_ring.readPos() : 0;
    availableFrames = static_cast<size_t>(std::min<uint64_t>(availableFrames, remainingFrames));
  }
  if (m_primeStretch && tempo) {
    // switching the stretcher on (or after a seek): feed it the start of the audio as pre-roll so
    // its output begins at once instead of after its latency of silence
    int const length = impl.stretch.outputSeekLength(playbackSpeed);
    bool const usable = length > 0 && std::cmp_less_equal(length, impl.seekL.size());
    bool const decoded = usable && availableFrames >= static_cast<size_t>(length) + need;
    // Right after a seek the decoder has not caught up yet: stay silent until the pre-roll is there.
    if (usable && !decoded && !atEof) {
      std::memset(out, 0, static_cast<size_t>(n) * 2 * sizeof(float));
      return;
    }
    m_primeStretch = false;
    if (decoded) {
      m_ring.read(impl.tmp.data(), static_cast<size_t>(length));
      for (int i = 0; i < length; ++i) {
        impl.seekL[static_cast<size_t>(i)] = impl.tmp[static_cast<size_t>(i) * 2];
        impl.seekR[static_cast<size_t>(i)] = impl.tmp[static_cast<size_t>(i) * 2 + 1];
      }
      float* sp[2] = {impl.seekL.data(), impl.seekR.data()};
      impl.stretch.outputSeek(sp, length);
      m_consumed += static_cast<uint64_t>(length);
      availableFrames -= static_cast<size_t>(length);
    }
  }
  if (!tempo) m_primeStretch = false;
  uint32_t toRead = 0;
  if (wantPlay || m_pauseGain > 0.0f) toRead = static_cast<uint32_t>(std::min<size_t>(need, availableFrames));

  // Pausing fades out over the ramp instead of cutting: keep consuming while the gain is still > 0.
  m_ring.read(impl.tmp.data(), toRead);
  for (uint32_t i = 0; i < toRead; ++i) {
    impl.inL[i] = impl.tmp[static_cast<size_t>(i) * 2];
    impl.inR[i] = impl.tmp[static_cast<size_t>(i) * 2 + 1];
  }
  for (uint32_t i = toRead; i < need; ++i) {
    impl.inL[i] = 0;
    impl.inR[i] = 0;
  }
  if (toRead < need && !atEof && m_consumed > 0 && wantPlay) m_underruns.fetch_add(1, std::memory_order_relaxed);

  m_consumed += toRead;
  m_posSec.store(m_base + static_cast<double>(m_consumed) / m_rate, std::memory_order_relaxed);

  bool const exhausted = atEof && m_ring.readPos() >= eofIdx;

  // 3. Time-stretch / pitch-shift. Untouched normal playback bypasses the stretcher.
  if (tempo) {
    float* ip[2] = {impl.inL.data(), impl.inR.data()};
    float* op[2] = {impl.outL.data(), impl.outR.data()};
    impl.stretch.process(ip, static_cast<int>(need), op, static_cast<int>(n));
  } else {
    std::memcpy(impl.outL.data(), impl.inL.data(), n * sizeof(float));
    std::memcpy(impl.outR.data(), impl.inR.data(), n * sizeof(float));
  }

  // 4. Pause/resume fade and soft limiter. Loudness is the phone's own volume, applied after us.
  float const targetGain = wantPlay ? 1.0f : 0.0f;
  for (uint32_t i = 0; i < n; ++i) {
    if (m_pauseGain < targetGain)
      m_pauseGain = std::min(targetGain, m_pauseGain + rampStep);
    else if (m_pauseGain > targetGain)
      m_pauseGain = std::max(targetGain, m_pauseGain - rampStep);
    out[static_cast<size_t>(i) * 2] = SoftClip(impl.outL[i] * m_pauseGain);
    out[static_cast<size_t>(i) * 2 + 1] = SoftClip(impl.outR[i] * m_pauseGain);
  }
  if (wantPlay) {
    uint64_t const delivered = need == 0 ? n : (uint64_t{toRead} * n) / need;
    m_outputFrames.fetch_add(delivered, std::memory_order_relaxed);
  }

  // 5. End of track: let the stretcher's pipeline flush, then flag it for the app.
  if (exhausted && !m_localEnded) {
    if (tempo) {
      if (m_tail < 0) m_tail = static_cast<int64_t>(impl.stretch.outputLatency()) + impl.stretch.inputLatency();
      m_tail -= n;
    } else {
      m_tail = 0;
    }
    // A load or seek made while this block was rendering wins over the end of the old audio.
    bool const superseded = m_loading.load() || m_seekIssued.load() != m_seekApplied.load();
    if (m_tail <= 0 && !superseded) {      m_localEnded = true;
      m_playing.store(false);
      m_trackEnded.store(true);
      m_posSec.store(m_durationSec.load());
    }
  }
}

}  // namespace vw
