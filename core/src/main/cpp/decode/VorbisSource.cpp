#include "decode/VorbisSource.h"

#include <algorithm>
#include <climits>
#include <utility>

// stb_vorbis is compiled as C in its own object (StbVorbisImpl.c); only the declarations are needed here.
#define STB_VORBIS_HEADER_ONLY
#define STB_VORBIS_NO_STDIO
extern "C" {
#include "stb/stb_vorbis.c"
}

namespace vw {

std::unique_ptr<VorbisSource> VorbisSource::Open(TrackSource& source) {
  if (!source.fd.valid()) return nullptr;
  std::unique_ptr<VorbisSource> self(new VorbisSource());
  self->m_bytes = FileBytes::Map(source.fd.get(), source.offset, source.length);
  if (!self->m_bytes || self->m_bytes->size() > static_cast<size_t>(INT_MAX)) return nullptr;
  int error = 0;
  stb_vorbis* vorbis =
      stb_vorbis_open_memory(self->m_bytes->data(), static_cast<int>(self->m_bytes->size()), &error, nullptr);
  if (vorbis == nullptr) return nullptr;
  stb_vorbis_info const info = stb_vorbis_get_info(vorbis);
  if (info.sample_rate == 0) {
    stb_vorbis_close(vorbis);
    return nullptr;
  }
  self->m_vorbis = vorbis;
  self->m_rate = info.sample_rate;
  self->m_channels = info.channels;
  self->m_total = stb_vorbis_stream_length_in_samples(vorbis);
  source.fd.reset();  // the mapping outlives the descriptor
  return self;
}

VorbisSource::~VorbisSource() {
  if (m_vorbis != nullptr) stb_vorbis_close(static_cast<stb_vorbis*>(m_vorbis));
}

size_t VorbisSource::read(float* dst, size_t frames) {
  auto* vorbis = static_cast<stb_vorbis*>(m_vorbis);
  auto const requested = static_cast<int>(std::min(frames, static_cast<size_t>(INT_MAX / 2)));
  if (m_channels != 1) {
    int const n = stb_vorbis_get_samples_float_interleaved(vorbis, 2, dst, requested * 2);
    return static_cast<size_t>(std::max(0, n));
  }
  // Asked for two channels of a mono file, stb would leave the right one silent.
  int const n = stb_vorbis_get_samples_float_interleaved(vorbis, 1, dst, requested);
  auto const got = static_cast<size_t>(std::max(0, n));
  for (size_t i = got; i-- > 0;) {  // backwards, so no sample is overwritten before it is copied
    float const sample = dst[i];
    dst[i * 2] = sample;
    dst[i * 2 + 1] = sample;
  }
  return got;
}

bool VorbisSource::seek(uint64_t frame) {
  if (frame > UINT_MAX) return false;
  return stb_vorbis_seek(static_cast<stb_vorbis*>(m_vorbis), static_cast<unsigned int>(frame)) != 0;
}

}  // namespace vw
