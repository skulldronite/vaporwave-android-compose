#include "decode/ResampledDecoder.h"

#include "miniaudio/miniaudio.h"

#include <algorithm>
#include <cstring>
#include <utility>

namespace vw {

namespace {
constexpr ma_uint64 kMaxInputFrames = 16384;  // largest single read from the source
}  // namespace

struct ResampledDecoder::Converter {
  ma_data_converter converter{};
  bool ready = false;
  ~Converter() {
    if (ready) ma_data_converter_uninit(&converter, nullptr);
  }
};

ResampledDecoder::ResampledDecoder(std::unique_ptr<ISourcePcm> source, uint32_t outRate)
    : m_source(std::move(source)), m_outRate(outRate) {}

ResampledDecoder::~ResampledDecoder() = default;

std::unique_ptr<ResampledDecoder> ResampledDecoder::Create(std::unique_ptr<ISourcePcm> source, uint32_t outRate) {
  if (!source || outRate == 0 || source->sampleRate() == 0) return nullptr;
  std::unique_ptr<ResampledDecoder> decoder(new ResampledDecoder(std::move(source), outRate));
  uint32_t const srcRate = decoder->m_source->sampleRate();
  double const sourceFrames = static_cast<double>(decoder->m_source->totalFrames());
  decoder->m_total = static_cast<uint64_t>(sourceFrames * outRate / srcRate);
  if (srcRate != outRate && !decoder->startConverter()) return nullptr;
  return decoder;
}

bool ResampledDecoder::startConverter() {
  m_converter = std::make_unique<Converter>();
  ma_data_converter_config const config =
      ma_data_converter_config_init(ma_format_f32, ma_format_f32, 2, 2, m_source->sampleRate(), m_outRate);
  if (ma_data_converter_init(&config, nullptr, &m_converter->converter) != MA_SUCCESS) {
    m_converter.reset();
    return false;
  }
  m_converter->ready = true;
  return true;
}

size_t ResampledDecoder::read(float* dst, size_t frames) {
  if (!m_converter) return m_source->read(dst, frames);
  return readConverted(dst, frames);
}

size_t ResampledDecoder::readConverted(float* dst, size_t frames) {
  size_t produced = 0;
  while (produced < frames) {
    auto const want = static_cast<ma_uint64>(frames - produced);
    ma_uint64 needed = 0;
    if (ma_data_converter_get_required_input_frame_count(&m_converter->converter, want, &needed) != MA_SUCCESS) break;
    needed = std::min(needed, kMaxInputFrames);
    if (m_input.size() < needed * 2) m_input.resize(static_cast<size_t>(needed) * 2);
    if (!m_sourceDone && m_inputFrames < needed) {
      size_t const got = m_source->read(
          m_input.data() + m_inputFrames * 2, static_cast<size_t>(needed) - m_inputFrames);
      if (got == 0) m_sourceDone = true;
      m_inputFrames += got;
    }
    ma_uint64 inCount = m_inputFrames;
    ma_uint64 outCount = want;
    if (ma_data_converter_process_pcm_frames(&m_converter->converter, m_input.data(), &inCount, dst + produced * 2,
                                             &outCount) != MA_SUCCESS)
      break;
    // Keep whatever the converter did not use for the next call.
    size_t const leftover = m_inputFrames - static_cast<size_t>(inCount);
    if (leftover > 0 && inCount > 0)
      std::memmove(m_input.data(), m_input.data() + inCount * 2, leftover * 2 * sizeof(float));
    m_inputFrames = leftover;
    produced += static_cast<size_t>(outCount);
    if (outCount == 0 && (m_sourceDone || inCount == 0)) break;
  }
  return produced;
}

bool ResampledDecoder::seek(uint64_t frame) {
  uint32_t const srcRate = m_source->sampleRate();
  auto const sourceFrame = static_cast<uint64_t>(static_cast<double>(frame) * srcRate / m_outRate);
  if (!m_source->seek(sourceFrame)) return false;
  m_inputFrames = 0;
  m_sourceDone = false;
  if (m_converter) ma_data_converter_reset(&m_converter->converter);
  return true;
}

}  // namespace vw
