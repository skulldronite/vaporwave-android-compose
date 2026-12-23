#include "decode/DecoderFactory.h"

#include "decode/FdIo.h"
#include "decode/FormatSniffer.h"
#include "decode/MiniaudioDecoder.h"
#include "decode/ResampledDecoder.h"
#include "decode/VorbisSource.h"

#ifdef __ANDROID__
#include "decode/MediaCodecSource.h"
#endif

#include <algorithm>

namespace vw {

namespace {

constexpr size_t kSniffBytes = 128;

Container Sniff(const TrackSource& source) {
  uint8_t head[kSniffBytes] = {};
  int64_t const got = FdReadAt(source.fd.get(), head, sizeof(head), std::max<int64_t>(0, source.offset));
  return got > 0 ? SniffContainer(head, static_cast<size_t>(got)) : Container::Other;
}

std::unique_ptr<IDecoder> OpenVorbis(TrackSource& source, uint32_t outRate) {
  auto pcm = VorbisSource::Open(source);
  return pcm ? ResampledDecoder::Create(std::move(pcm), outRate) : nullptr;
}

std::unique_ptr<IDecoder> OpenPlatform([[maybe_unused]] TrackSource& source, [[maybe_unused]] uint32_t outRate) {
#ifdef __ANDROID__
  auto pcm = MediaCodecSource::Open(source);
  return pcm ? ResampledDecoder::Create(std::move(pcm), outRate) : nullptr;
#else
  return nullptr;
#endif
}

}  // namespace

std::unique_ptr<IDecoder> OpenDecoder(TrackSource& source, uint32_t outRate) {
  if (!source.fd.valid() || outRate == 0) return nullptr;
  std::unique_ptr<IDecoder> decoder;
  switch (Sniff(source)) {
    case Container::Wav:
    case Container::Flac:
      decoder = MiniaudioDecoder::Open(source, outRate, true);
      break;
    case Container::Mp3:
      decoder = MiniaudioDecoder::Open(source, outRate, false);  // counting MP3 frames scans the whole file
      break;
    case Container::OggVorbis:
      decoder = OpenVorbis(source, outRate);
      break;
    case Container::Other:
      break;
  }
  return decoder ? std::move(decoder) : OpenPlatform(source, outRate);
}

}  // namespace vw
