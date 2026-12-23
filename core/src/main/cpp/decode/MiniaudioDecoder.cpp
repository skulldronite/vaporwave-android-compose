#include "decode/MiniaudioDecoder.h"

#include "decode/FdReader.h"
#include "miniaudio/miniaudio.h"

#include <utility>

namespace vw {

struct MiniaudioDecoder::State {
  FdHandle fd;  // owned only once the decoder opened successfully
  std::unique_ptr<FdReader> reader;
  ma_decoder decoder{};
  bool open = false;
  ~State() {
    if (open) ma_decoder_uninit(&decoder);
  }
};

namespace {

ma_result OnRead(ma_decoder* decoder, void* buffer, size_t bytesToRead, size_t* bytesRead) {
  auto* reader = static_cast<FdReader*>(decoder->pUserData);
  *bytesRead = reader->read(buffer, bytesToRead);
  return (*bytesRead == 0 && bytesToRead > 0) ? MA_AT_END : MA_SUCCESS;
}

ma_result OnSeek(ma_decoder* decoder, ma_int64 byteOffset, ma_seek_origin origin) {
  auto* reader = static_cast<FdReader*>(decoder->pUserData);
  int64_t target = byteOffset;
  if (origin == ma_seek_origin_current) target += reader->position();
  if (origin == ma_seek_origin_end) target += reader->size();
  return reader->seekTo(target) ? MA_SUCCESS : MA_ERROR;
}

}  // namespace

MiniaudioDecoder::MiniaudioDecoder() : m_state(std::make_unique<State>()) {}

MiniaudioDecoder::~MiniaudioDecoder() = default;

std::unique_ptr<MiniaudioDecoder> MiniaudioDecoder::Open(TrackSource& source, uint32_t outRate, bool countFrames) {
  if (outRate == 0 || !source.fd.valid()) return nullptr;
  std::unique_ptr<MiniaudioDecoder> self(new MiniaudioDecoder());
  State& state = *self->m_state;
  state.reader = std::make_unique<FdReader>(source.fd.get(), source.offset, source.length);
  ma_decoder_config const config = ma_decoder_config_init(ma_format_f32, 2, outRate);
  if (ma_decoder_init(OnRead, OnSeek, state.reader.get(), &config, &state.decoder) != MA_SUCCESS) return nullptr;
  state.open = true;
  state.fd = std::move(source.fd);
  if (countFrames) {
    ma_uint64 frames = 0;
    if (ma_decoder_get_length_in_pcm_frames(&state.decoder, &frames) == MA_SUCCESS) self->m_total = frames;
  }
  return self;
}

size_t MiniaudioDecoder::read(float* dst, size_t frames) {
  ma_uint64 got = 0;
  ma_decoder_read_pcm_frames(&m_state->decoder, dst, frames, &got);
  return static_cast<size_t>(got);
}

bool MiniaudioDecoder::seek(uint64_t frame) {
  return ma_decoder_seek_to_pcm_frame(&m_state->decoder, frame) == MA_SUCCESS;
}

}  // namespace vw
