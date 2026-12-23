#include "engine/AudioEngine.h"

#include <algorithm>
#include <cmath>
#include <utility>

namespace vw {

// Transport
void AudioEngine::load(TrackSource source, double hintSec, double startSec, bool autoplay) {
  if (source.name.empty() && !source.fd.valid()) {
    clear();
    return;
  }
  hintSec = std::isfinite(hintSec) ? std::max(0.0, hintSec) : 0.0;
  startSec = std::isfinite(startSec) ? std::max(0.0, startSec) : 0.0;
  if (hintSec > 0) startSec = std::min(startSec, hintSec);
  startSec = std::min(startSec, std::nextafter(0x1p64, 0.0) / m_rate);
  {
    std::scoped_lock const lk(m_cmdMutex);
    m_pending.hasLoad = true;
    m_pending.source = std::move(source);  // a load still waiting is replaced; its descriptor closes here
    m_pending.hint = hintSec;
    m_pending.hasSeek = startSec > 0.01;
    m_pending.seekSec = startSec;
    m_posSec = startSec;
    m_durationSec = hintSec;
    m_hasTrack = true;
    m_loading = true;
    m_trackEnded = false;
    m_loadFailed = false;
    m_playing = autoplay;
    m_pending.serial = ++m_serial;
    m_seekApplied = m_seekIssued.load();  // a load replaces any seek still on its way
  }
  m_cv.notify_one();
}

void AudioEngine::clear() {
  {
    std::scoped_lock const lock(m_cmdMutex);
    m_pending = Pending{};
    m_pending.hasLoad = true;
    m_playing = false;
    m_hasTrack = false;
    m_loading = false;
    m_trackEnded = false;
    m_loadFailed = false;
    m_posSec = 0;
    m_durationSec = 0;
    m_pending.serial = ++m_serial;
    m_seekApplied = m_seekIssued.load();
  }
  m_cv.notify_one();
}

void AudioEngine::play() {
  if (m_hasTrack.load()) m_playing = true;
}

void AudioEngine::pause() {
  m_playing = false;
}

void AudioEngine::seek(double sec) {
  if (!std::isfinite(sec) || !m_hasTrack) return;
  double const dur = m_durationSec.load();
  sec = std::max<double>(sec, 0);
  if (dur > 0 && sec > dur) sec = dur;
  sec = std::min(sec, std::nextafter(0x1p64, 0.0) / m_rate);
  {
    std::scoped_lock const lk(m_cmdMutex);
    m_pending.hasSeek = true;
    m_pending.seekSec = sec;
    m_seekTarget = sec;
    m_pending.seekId = ++m_seekIssued;
  }
  m_trackEnded = false;
  m_cv.notify_one();
}

void AudioEngine::markSeekApplied(uint64_t id) {
  uint64_t current = m_seekApplied.load();
  while (current < id && !m_seekApplied.compare_exchange_weak(current, id)) {
  }
}

// Parameters
void AudioEngine::setSpeed(float s) {
  if (!std::isfinite(s)) return;
  m_speed = std::clamp(s, kMinSpeed, kMaxSpeed);
}

void AudioEngine::setPitch(float p) {
  if (!std::isfinite(p)) return;
  m_pitch = std::clamp(p, kMinPitch, kMaxPitch);
}

}  // namespace vw
