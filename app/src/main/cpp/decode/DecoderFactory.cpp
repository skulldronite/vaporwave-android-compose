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

size_t ReadHead(const TrackSource& source, int64_t skip, uint8_t (&head)[kSniffBytes]) {
  int64_t const start = std::max<int64_t>(0, source.offset) + skip;
  int64_t const got = FdReadAt(source.fd.get(), head, sizeof(head), start);
  return got > 0 ? static_cast<size_t>(got) : 0;
}

Container Sniff(const TrackSource& source) {
  uint8_t head[kSniffBytes] = {};
  size_t const got = ReadHead(source, 0, head);
  Container const container = SniffContainer(head, got);
  size_t const tag = Id3TagBytes(head, got);
  if (tag == 0) return container;
  // Some taggers put an ID3 tag in front of a FLAC stream, which must not be decoded as MP3.
  size_t const after = ReadHead(source, static_cast<int64_t>(tag), head);
  return SniffContainer(head, after) == Container::Flac ? Container::Flac : container;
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
