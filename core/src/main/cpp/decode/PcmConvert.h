#pragma once

#include <cstddef>
#include <vector>

namespace vw {

// Sample layouts a platform decoder can hand back (the values match android.media.AudioFormat).
constexpr int kPcm16Bit = 2;
constexpr int kPcmFloat = 4;

// Appends `bytes` of interleaved PCM to `out` as stereo float. Mono is duplicated; with more than two
// channels the first two (front left and right) are used. Returns the number of frames appended, 0 for
// an unsupported layout.
size_t AppendStereoFloat(const void* data, size_t bytes, int channels, int encoding, std::vector<float>& out);

}  // namespace vw
