#include "EngineRig.h"
#include "TestHarness.h"

#include <cmath>

using vwtest::EngineRig;
using vwtest::kRate;

namespace {

// How many seconds of track one second of output uses up, measured after the speed ramp has settled.
double MeasuredTrackSecondsPerSecond(EngineRig& rig) {
  rig.pump(kRate / 2);  // the 250 ms ramp finishes in here
  double const before = rig.engine.position();
  rig.pump(kRate);
  return rig.engine.position() - before;
}

bool AllSane(std::vector<float> const& block) {
  for (float v : block)
    if (!std::isfinite(v) || std::fabs(v) > 1.0f) return false;
  return true;
}

double Energy(std::vector<float> const& block) {
  double sum = 0;
  for (float v : block) sum += static_cast<double>(v) * v;
  return sum;
}

}  // namespace

TEST(DoubleSpeedUsesTwoSecondsOfTrackPerSecond) {
  EngineRig rig;
  rig.engine.setSpeed(2.0f);
  rig.load(12000);
  CHECK_NEAR(MeasuredTrackSecondsPerSecond(rig), 2.0, 0.1);
}

TEST(HalfSpeedUsesHalfASecondOfTrackPerSecond) {
  EngineRig rig;
  rig.engine.setSpeed(0.5f);
  rig.load(12000);
  CHECK_NEAR(MeasuredTrackSecondsPerSecond(rig), 0.5, 0.05);
}

TEST(ChangingPitchAloneDoesNotChangeTheTempo) {
  EngineRig rig;
  rig.engine.setPitch(1.5f);
  rig.load(12000);
  CHECK_NEAR(MeasuredTrackSecondsPerSecond(rig), 1.0, 0.05);
}

TEST(StretchedAudioIsAudibleAndWithinRange) {
  EngineRig rig;
  rig.engine.setSpeed(0.85f);
  rig.engine.setPitch(0.85f);  // the vaporwave "slowed" preset
  rig.load(8000);
  rig.pump(kRate);
  auto const block = rig.pump(4800);
  CHECK(AllSane(block));
  CHECK(Energy(block) > 1.0);
}

TEST(ExtremeSettingsNeverProduceBadSamples) {
  float const speeds[] = {0.25f, 2.5f};
  float const pitches[] = {0.5f, 2.0f};
  for (float speed : speeds) {
    for (float pitch : pitches) {
      EngineRig rig;
      rig.engine.setSpeed(speed);
      rig.engine.setPitch(pitch);
      rig.load(20000);
      rig.pump(kRate);
      CHECK(AllSane(rig.pump(9600)));
    }
  }
}

TEST(ChangingSpeedWhilePlayingKeepsTheSoundContinuous) {
  EngineRig rig;
  rig.load(20000);
  rig.pump(kRate / 2);
  rig.engine.setSpeed(1.5f);
  bool sane = true;
  for (int i = 0; i < 10; ++i) sane = sane && AllSane(rig.pump(4800));
  CHECK(sane);
  rig.engine.setSpeed(1.0f);
  for (int i = 0; i < 10; ++i) sane = sane && AllSane(rig.pump(4800));
  CHECK(sane);
  CHECK(rig.engine.position() > 1.5);
}

TEST(TrackStillEndsWhenItIsPlayingStretched) {
  EngineRig rig;
  rig.engine.setSpeed(1.5f);
  rig.load(1500);
  bool ended = false;
  for (int i = 0; i < 40 && !ended; ++i) {
    rig.pump(4800);
    ended = rig.engine.consumeTrackEnded();
  }
  CHECK(ended);
  CHECK(!rig.engine.playing());
}

TEST(SeekingWhileStretchedLandsOnTheRightPlace) {
  EngineRig rig;
  rig.engine.setSpeed(1.25f);
  rig.load(20000);
  rig.pump(kRate);
  rig.engine.seek(10.0);
  rig.pump(kRate / 2);
  double const position = rig.engine.position();
  CHECK(position >= 10.0 && position < 11.5);
  CHECK(AllSane(rig.pump(4800)));
}
