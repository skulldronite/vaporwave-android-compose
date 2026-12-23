#include "decode/MediaCodecSource.h"

#include "decode/FdIo.h"
#include "decode/PcmConvert.h"

#include <media/NdkMediaFormat.h>

#include <algorithm>
#include <cstring>

namespace vw {

namespace {

constexpr int64_t kInputTimeoutUs = 0;
constexpr int64_t kOutputTimeoutUs = 5000;
constexpr int kMaxIdlePumps = 2000;  // ~10 s without any output means the codec is stuck
constexpr int kMaxPrimePumps = 400;

bool StartsWith(const char* text, const char* prefix) { return std::strncmp(text, prefix, std::strlen(prefix)) == 0; }

}  // namespace

MediaCodecSource::~MediaCodecSource() {
  if (m_codec != nullptr) {
    AMediaCodec_stop(m_codec);
    AMediaCodec_delete(m_codec);
  }
  if (m_extractor != nullptr) AMediaExtractor_delete(m_extractor);
}

bool MediaCodecSource::start(TrackSource& source) {
  m_extractor = AMediaExtractor_new();
  if (m_extractor == nullptr) return false;
  int64_t length = source.length;
  if (length <= 0) length = std::max<int64_t>(0, FdSize(source.fd.get()) - source.offset);
  if (AMediaExtractor_setDataSourceFd(m_extractor, source.fd.get(), source.offset, length) != AMEDIA_OK) return false;

  AMediaFormat* format = nullptr;
  const char* mime = nullptr;
  for (size_t i = 0; i < AMediaExtractor_getTrackCount(m_extractor); ++i) {
    AMediaFormat* candidate = AMediaExtractor_getTrackFormat(m_extractor, i);
    if (candidate != nullptr && AMediaFormat_getString(candidate, AMEDIAFORMAT_KEY_MIME, &mime) && mime != nullptr &&
        StartsWith(mime, "audio/")) {
      AMediaExtractor_selectTrack(m_extractor, i);
      format = candidate;
      break;
    }
    if (candidate != nullptr) AMediaFormat_delete(candidate);
  }
  if (format == nullptr) return false;

  int32_t rate = 0;
  int32_t channels = 0;
  AMediaFormat_getInt32(format, AMEDIAFORMAT_KEY_SAMPLE_RATE, &rate);
  AMediaFormat_getInt32(format, AMEDIAFORMAT_KEY_CHANNEL_COUNT, &channels);
  AMediaFormat_getInt64(format, AMEDIAFORMAT_KEY_DURATION, &m_durationUs);
  AMediaFormat_setInt32(format, AMEDIAFORMAT_KEY_PCM_ENCODING, kPcmFloat);  // codecs that cannot just say 16-bit
  m_rate = static_cast<uint32_t>(std::max(rate, 0));
  m_channels = std::max(channels, 1);

  m_codec = AMediaCodec_createDecoderByType(mime);
  bool const ok = m_codec != nullptr && AMediaCodec_configure(m_codec, format, nullptr, nullptr, 0) == AMEDIA_OK &&
                  AMediaCodec_start(m_codec) == AMEDIA_OK;
  AMediaFormat_delete(format);
  return ok;
}

std::unique_ptr<MediaCodecSource> MediaCodecSource::Open(TrackSource& source) {
  if (!source.fd.valid()) return nullptr;
  std::unique_ptr<MediaCodecSource> self(new MediaCodecSource());
  if (!self->start(source)) return nullptr;
  // Decode until the first buffer so the real rate and channel count (they can differ from the track's
  // header, as with HE-AAC) are known before anyone asks for them.
  for (int i = 0; i < kMaxPrimePumps && self->m_pending.empty() && self->pump(); ++i) {
  }
  if (!self->m_formatKnown || self->m_rate == 0) return nullptr;
  self->m_total = static_cast<uint64_t>(static_cast<double>(self->m_durationUs) * self->m_rate / 1e6);
  source.fd.reset();  // AMediaExtractor duplicated the descriptor
  return self;
}

void MediaCodecSource::readOutputFormat() {
  AMediaFormat* format = AMediaCodec_getOutputFormat(m_codec);
  if (format == nullptr) return;
  int32_t value = 0;
  if (AMediaFormat_getInt32(format, AMEDIAFORMAT_KEY_SAMPLE_RATE, &value) && value > 0 && !m_formatKnown)
    m_rate = static_cast<uint32_t>(value);
  if (AMediaFormat_getInt32(format, AMEDIAFORMAT_KEY_CHANNEL_COUNT, &value) && value > 0) m_channels = value;
  m_encoding = AMediaFormat_getInt32(format, AMEDIAFORMAT_KEY_PCM_ENCODING, &value) ? value : kPcm16Bit;
  m_formatKnown = true;
  AMediaFormat_delete(format);
}

void MediaCodecSource::feedInput() {
  while (!m_inputDone) {
    ssize_t const index = AMediaCodec_dequeueInputBuffer(m_codec, kInputTimeoutUs);
    if (index < 0) return;
    size_t capacity = 0;
    uint8_t* buffer = AMediaCodec_getInputBuffer(m_codec, static_cast<size_t>(index), &capacity);
    ssize_t const size = buffer != nullptr ? AMediaExtractor_readSampleData(m_extractor, buffer, capacity) : -1;
    if (size < 0) {
      AMediaCodec_queueInputBuffer(m_codec, static_cast<size_t>(index), 0, 0, 0, AMEDIACODEC_BUFFER_FLAG_END_OF_STREAM);
      m_inputDone = true;
      return;
    }
    int64_t const time = AMediaExtractor_getSampleTime(m_extractor);
    AMediaCodec_queueInputBuffer(m_codec, static_cast<size_t>(index), 0, static_cast<size_t>(size),
                                 static_cast<uint64_t>(std::max<int64_t>(time, 0)), 0);
    AMediaExtractor_advance(m_extractor);
  }
}

void MediaCodecSource::takeOutput(ssize_t index, const AMediaCodecBufferInfo& info) {
  if (!m_formatKnown) readOutputFormat();
  size_t capacity = 0;
  uint8_t* buffer = AMediaCodec_getOutputBuffer(m_codec, static_cast<size_t>(index), &capacity);
  if (buffer != nullptr && info.size > 0 && static_cast<size_t>(info.offset) + info.size <= capacity) {
    if (m_awaitingSeekPts) {
      m_awaitingSeekPts = false;
      auto const startFrame = static_cast<uint64_t>(std::max<int64_t>(info.presentationTimeUs, 0) * m_rate / 1000000);
      m_skipFrames = m_targetFrame > startFrame ? m_targetFrame - startFrame : 0;
    }
    auto const before = static_cast<ptrdiff_t>(m_pending.size());
    size_t const frames =
        AppendStereoFloat(buffer + info.offset, static_cast<size_t>(info.size), m_channels, m_encoding, m_pending);
    // After a seek, drop what was decoded ahead of the frame that was asked for.
    auto const skip = static_cast<size_t>(std::min<uint64_t>(m_skipFrames, frames));
    m_skipFrames -= skip;
    m_pending.erase(m_pending.begin() + before, m_pending.begin() + before + static_cast<ptrdiff_t>(skip * 2));
  }
  if ((info.flags & AMEDIACODEC_BUFFER_FLAG_END_OF_STREAM) != 0) m_outputDone = true;
  AMediaCodec_releaseOutputBuffer(m_codec, static_cast<size_t>(index), false);
}

bool MediaCodecSource::drainOutput() {
  AMediaCodecBufferInfo info{};
  ssize_t const index = AMediaCodec_dequeueOutputBuffer(m_codec, &info, kOutputTimeoutUs);
  if (index >= 0) {
    takeOutput(index, info);
    return true;
  }
  if (index == AMEDIACODEC_INFO_OUTPUT_FORMAT_CHANGED) readOutputFormat();
  return index == AMEDIACODEC_INFO_OUTPUT_FORMAT_CHANGED || index == AMEDIACODEC_INFO_OUTPUT_BUFFERS_CHANGED ||
         index == AMEDIACODEC_INFO_TRY_AGAIN_LATER;
}

bool MediaCodecSource::pump() {
  if (m_outputDone) return false;
  feedInput();
  return drainOutput();
}

size_t MediaCodecSource::read(float* dst, size_t frames) {
  size_t produced = 0;
  int idle = 0;
  while (produced < frames) {
    size_t const available = m_pending.size() / 2 - m_pendingStart;
    if (available > 0) {
      size_t const n = std::min(available, frames - produced);
      std::memcpy(dst + produced * 2, m_pending.data() + m_pendingStart * 2, n * 2 * sizeof(float));
      m_pendingStart += n;
      produced += n;
      idle = 0;
      continue;
    }
    m_pending.clear();
    m_pendingStart = 0;
    if (!pump() || ++idle > kMaxIdlePumps) {
      m_outputDone = true;
      if (m_pending.empty()) break;
    }
  }
  return produced;
}

bool MediaCodecSource::seek(uint64_t frame) {
  if (m_codec == nullptr || m_rate == 0) return false;
  auto const timeUs = static_cast<int64_t>(static_cast<double>(frame) * 1e6 / m_rate);
  if (AMediaExtractor_seekTo(m_extractor, timeUs, AMEDIAEXTRACTOR_SEEK_PREVIOUS_SYNC) != AMEDIA_OK) return false;
  if (AMediaCodec_flush(m_codec) != AMEDIA_OK) return false;
  m_pending.clear();
  m_pendingStart = 0;
  m_inputDone = false;
  m_outputDone = false;
  m_awaitingSeekPts = true;
  m_targetFrame = frame;
  m_skipFrames = 0;
  return true;
}

}  // namespace vw
