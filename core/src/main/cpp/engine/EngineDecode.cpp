#include "engine/AudioEngine.h"
#include "engine/EngineLog.h"

#include <algorithm>
#include <chrono>
#include <cstring>
#include <memory>
#include <utility>
#include <vector>

namespace vw {

namespace {
constexpr size_t kChunk = 4096;
// How often a full ring is checked for room. Nothing needs topping up quickly while paused.
constexpr std::chrono::milliseconds kRefillPlaying{5};
constexpr std::chrono::milliseconds kRefillPaused{100};}  // namespace

// Decoder thread
void AudioEngine::startEpoch(double baseSec, uint64_t seekId) {
  m_eofIdx.store(~0ull, std::memory_order_release);
  m_epochSeekId.store(seekId, std::memory_order_relaxed);
  m_epochStart.store(m_ring.writePos(), std::memory_order_relaxed);
  m_epochBase.store(baseSec, std::memory_order_relaxed);
  m_epoch.fetch_add(1, std::memory_order_release);
}

// Publishes "this load failed". Decoder thread, command lock held.
void AudioEngine::failLoad() {
  m_hasTrack = false;
  m_playing = false;
  m_loadFailed = true;
  m_posSec = 0;
  m_durationSec = 0;
  startEpoch(0);
  m_loading = false;
}

void AudioEngine::decoderLoop() {
  std::unique_ptr<IDecoder> dec;
  bool eof = false;
  uint64_t decoded = 0, total = 0;
  double epochBase = 0;
  std::vector<float> chunk(kChunk * 2);

  while (!m_quit.load()) {
    Pending p;
    bool have = false;
    {
      std::unique_lock<std::mutex> lk(m_cmdMutex);
      auto const commanded = [this] { return m_quit.load() || m_pending.hasLoad || m_pending.hasSeek; };
      if (!dec || eof) {
        m_cv.wait(lk, commanded);  // nothing to decode until told otherwise
      } else if (m_ring.writable() < kChunk) {
        m_cv.wait_for(lk, m_playing.load() ? kRefillPlaying : kRefillPaused, commanded);
      }
      if (m_pending.hasLoad || m_pending.hasSeek) {
        p = std::move(m_pending);
        m_pending = Pending{};
        have = true;
      }
    }
    if (m_quit.load()) break;

    if (have && p.hasLoad) {
      dec.reset();
      eof = false;
      total = 0;
      if (p.source.name.empty() && !p.source.fd.valid()) {
        std::scoped_lock const commandLock(m_cmdMutex);
        if (p.serial != m_serial.load()) continue;
        m_hasTrack = false;
        startEpoch(0);
        m_loading = false;
        continue;
      }
      auto const t0 = std::chrono::steady_clock::now();
      std::unique_ptr<IDecoder> d = m_opener ? m_opener(p.source, m_rate) : nullptr;
      std::scoped_lock const commandLock(m_cmdMutex);
      if (p.serial != m_serial.load()) continue;  // a newer load/clear owns all published transport state
      if (d) {
        dec = std::move(d);
        total = dec->totalFrames();
        m_durationSec = (total != 0u) ? static_cast<double>(total) / m_rate : p.hint;
        double start = p.hasSeek ? p.seekSec : 0.0;
        if (start > 0) {
          auto frame = static_cast<uint64_t>(start * m_rate);
          if ((total != 0u) && frame >= total) frame = 0, start = 0;
          if (frame != 0u && !dec->seek(frame)) {
            Log("audio: resume seek rejected; starting at the beginning");
            start = 0;
            if (!dec->seek(0)) {
              dec.reset();
              failLoad();
              continue;
            }
          }
        }
        m_posSec = start;
        decoded = 0;
        epochBase = start;
        startEpoch(start, p.seekId);
        m_loading = false;
        auto const ms = std::chrono::duration_cast<std::chrono::milliseconds>(
                            std::chrono::steady_clock::now() - t0)
                            .count();
        Log("loaded %s (%lld ms to open)", p.source.name.c_str(), static_cast<long long>(ms));
      } else {
        Log("could not open %s", p.source.name.c_str());
        failLoad();
      }
    } else if (have && p.hasSeek && dec) {
      double const sec = std::max(0.0, p.seekSec);
      auto const frame = static_cast<uint64_t>(sec * m_rate);
      if ((total != 0u) && frame >= total) {
        // Seeking to the very end: the track simply finishes.
        eof = true;
        epochBase = static_cast<double>(total) / m_rate;
        decoded = 0;
        startEpoch(epochBase, p.seekId);
        m_eofIdx.store(m_ring.writePos(), std::memory_order_release);
      } else {
        if (!dec->seek(frame)) {
          Log("audio: seek rejected by decoder");
          markSeekApplied(p.seekId);
          continue;
        }
        eof = false;
        decoded = 0;
        epochBase = sec;
        startEpoch(sec, p.seekId);
      }
    } else if (have && p.hasSeek) {
      markSeekApplied(p.seekId);  // nothing to seek in: do not leave the position pinned
    }

    if (dec && !eof) {
      for (int it = 0; it < 8 && !m_quit.load() && m_ring.writable() >= kChunk; ++it) {
        size_t const got = dec->read(chunk.data(), kChunk);
        if (got == 0) {
          eof = true;
          std::scoped_lock const lk(m_cmdMutex);
          if (m_pending.hasLoad) break;  // the new track has already published its own length
          if (total == 0u) m_durationSec = epochBase + static_cast<double>(decoded) / m_rate;
          m_eofIdx.store(m_ring.writePos(), std::memory_order_release);
          break;
        }
        m_ring.write(chunk.data(), got);
        decoded += got;
        std::scoped_lock const lk(m_cmdMutex);
        if (m_pending.hasLoad || m_pending.hasSeek) break;
      }
    }
  }
}

}  // namespace vw
