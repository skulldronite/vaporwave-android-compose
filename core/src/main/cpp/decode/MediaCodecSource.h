#pragma once

#include "decode/Decoder.h"
#include "decode/SourcePcm.h"

#include <media/NdkMediaCodec.h>
#include <media/NdkMediaExtractor.h>

#include <cstdint>
#include <memory>
#include <vector>

namespace vw {

// Anything the phone's own decoders handle (AAC/M4A, Opus, ALAC, ...), through AMediaExtractor and
// AMediaCodec. Android only.
class MediaCodecSource final : public ISourcePcm {
 public:
  // Takes over source.fd only when it succeeds.
  static std::unique_ptr<MediaCodecSource> Open(TrackSource& source);

  ~MediaCodecSource() override;
  [[nodiscard]] uint32_t sampleRate() const override { return m_rate; }
  [[nodiscard]] uint64_t totalFrames() const override { return m_total; }
  size_t read(float* dst, size_t frames) override;
  bool seek(uint64_t frame) override;

 private:
  MediaCodecSource() = default;

  bool start(TrackSource& source);
  // Feeds the codec and handles at most one output event. False once the stream is over or broken.
  bool pump();
  void feedInput();
  bool drainOutput();
  void takeOutput(ssize_t index, const AMediaCodecBufferInfo& info);
  void readOutputFormat();

  AMediaExtractor* m_extractor = nullptr;
  AMediaCodec* m_codec = nullptr;
  uint32_t m_rate = 0;
  int m_channels = 2;
  int m_encoding = 2;
  uint64_t m_total = 0;
  int64_t m_durationUs = 0;
  bool m_formatKnown = false;
  bool m_inputDone = false;
  bool m_outputDone = false;
  bool m_awaitingSeekPts = false;
  uint64_t m_targetFrame = 0;
  uint64_t m_skipFrames = 0;
  std::vector<float> m_pending;  // decoded stereo float not yet handed out
  size_t m_pendingStart = 0;     // frame index into m_pending
};

}  // namespace vw
