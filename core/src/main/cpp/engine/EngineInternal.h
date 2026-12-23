#pragma once

#include "engine/AudioEngine.h"
#include "signalsmith-stretch.h"

#include <vector>

namespace vw {

// Everything the audio callback owns that would drag a heavy header into AudioEngine.h.
struct AudioEngine::Impl {
  signalsmith::stretch::SignalsmithStretch<float> stretch;
  std::vector<float> inL, inR, outL, outR, tmp, seekL, seekR;
};

}  // namespace vw
