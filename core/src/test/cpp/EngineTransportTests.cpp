#include "EngineRig.h"
#include "TestHarness.h"

using vwtest::EngineRig;
using vwtest::kRate;

namespace {

// Checks that an interleaved stereo block is the tone starting at `firstFrame`, sample for sample.
bool IsToneFrom(std::vector<float> const& block, uint64_t firstFrame) {
  for (size_t i = 0; i < block.size() / 2; ++i) {
    float const expected = vwtest::ToneAt(firstFrame + i, kRate);
    if (block[i * 2] != expected || block[i * 2 + 1] != expected) return false;
  }
  return true;
}

uint64_t FramesPlayed(EngineRig const& rig) {
  return static_cast<uint64_t>(std::llround(rig.engine.position() * kRate));
}

}  // namespace

TEST(EngineIsSilentBeforeAnythingIsLoaded) {
  EngineRig rig;
  auto const block = rig.pump(4800);
  bool silent = true;
  for (float v : block) silent = silent && v == 0.0f;
  CHECK(silent);
  CHECK(!rig.engine.hasTrack());
  CHECK(!rig.engine.playing());
}

TEST(EngineReportsTheTrackLengthOnceLoaded) {
  EngineRig rig;
  rig.load(2000);
  CHECK(rig.engine.hasTrack());
  CHECK(rig.engine.playing());
  CHECK_NEAR(rig.engine.duration(), 2.0, 0.001);
}

TEST(EnginePlaysTheTrackSampleForSampleAtNormalSpeed) {
  EngineRig rig;
  rig.load(2000);
  rig.pump(9600);
  auto const block = rig.pump(2400);
  uint64_t const end = FramesPlayed(rig);
  CHECK(end >= 12000);
  CHECK(IsToneFrom(block, end - 2400));
}

TEST(EnginePositionAdvancesAtTheSpeedOfTheClock) {
  EngineRig rig;
  rig.load(5000);
  rig.pump(kRate);  // one second of output
  CHECK_NEAR(rig.engine.position(), 1.0, 0.05);
}

TEST(EngineStaysSilentAndKeepsItsPositionWhilePaused) {
  EngineRig rig;
  rig.load(5000);
  rig.pump(9600);
  rig.engine.pause();
  rig.pump(4800);  // long enough for the fade-out to finish
  double const frozen = rig.engine.position();
  auto const block = rig.pump(4800);
  bool silent = true;
  for (float v : block) silent = silent && v == 0.0f;
  CHECK(silent);
  CHECK_NEAR(rig.engine.position(), frozen, 1e-9);
  CHECK(!rig.engine.playing());
}

TEST(EngineResumesFromWhereItPaused) {
  EngineRig rig;
  rig.load(5000);
  rig.pump(9600);
  rig.engine.pause();
  rig.pump(4800);
  double const frozen = rig.engine.position();
  rig.engine.play();
  rig.pump(9600);
  CHECK(rig.engine.position() > frozen + 0.15);
}

TEST(EngineSeekLandsOnTheRequestedFrame) {
  EngineRig rig;
  rig.load(5000);
  rig.pump(4800);
  rig.engine.seek(2.0);
  CHECK_NEAR(rig.engine.position(), 2.0, 1e-9);  // reports the target at once
  EngineRig::settle();
  rig.pump(9600);
  auto const block = rig.pump(2400);
  uint64_t const end = FramesPlayed(rig);
  CHECK(end >= 2 * kRate + 2400);
  CHECK(IsToneFrom(block, end - 2400));
}

TEST(EngineStartsAtTheResumePositionOfALoad) {
  EngineRig rig;
  rig.load(5000, 3.0);
  rig.pump(9600);
  auto const block = rig.pump(2400);
  uint64_t const end = FramesPlayed(rig);
  CHECK(end >= 3 * kRate + 2400);
  CHECK(IsToneFrom(block, end - 2400));
}

TEST(EngineSignalsTheEndOfATrackOnce) {
  EngineRig rig;
  rig.load(250);
  bool ended = false;
  for (int i = 0; i < 20 && !ended; ++i) {
    rig.pump(4800);
    ended = rig.engine.consumeTrackEnded();
  }
  CHECK(ended);
  CHECK(!rig.engine.consumeTrackEnded());
  CHECK(!rig.engine.playing());
  CHECK_NEAR(rig.engine.position(), 0.25, 0.01);
}

TEST(EngineReportsAFileThatCannotBeOpened) {
  EngineRig rig;
  rig.engine.load(vwtest::ToneTrack(0), 0.0, 0.0, true);
  CHECK(rig.waitUntil([&] { return !rig.engine.loading(); }));
  CHECK(rig.engine.consumeLoadFailed());
  CHECK(!rig.engine.consumeLoadFailed());
  CHECK(!rig.engine.hasTrack());
  CHECK(!rig.engine.playing());
}

TEST(EngineKeepsOnlyTheNewestOfTwoQuickLoads) {
  EngineRig rig;
  rig.engine.load(vwtest::ToneTrack(100), 0.0, 0.0, true);
  rig.engine.load(vwtest::ToneTrack(3000), 0.0, 0.0, true);
  CHECK(rig.waitUntil([&] { return !rig.engine.loading(); }));
  rig.pump(4800);
  CHECK_NEAR(rig.engine.duration(), 3.0, 0.001);
  CHECK(!rig.engine.consumeLoadFailed());
}

TEST(EngineClearEmptiesThePlayer) {
  EngineRig rig;
  rig.load(3000);
  rig.pump(4800);
  rig.engine.clear();
  CHECK(!rig.engine.hasTrack());
  CHECK(!rig.engine.playing());
  EngineRig::settle();
  rig.pump(4800);
  CHECK_NEAR(rig.engine.position(), 0.0, 1e-9);
  CHECK(!rig.engine.consumeLoadFailed());
}

TEST(EngineIgnoresNonsenseParameters) {
  EngineRig rig;
  rig.engine.setSpeed(100.0f);
  CHECK_NEAR(rig.engine.speed(), 2.5, 1e-6);
  rig.engine.setSpeed(0.0f);
  CHECK_NEAR(rig.engine.speed(), 0.25, 1e-6);
  rig.engine.setPitch(9.0f);
  CHECK_NEAR(rig.engine.pitch(), 2.0, 1e-6);
  rig.engine.setPitch(0.1f);
  CHECK_NEAR(rig.engine.pitch(), 0.5, 1e-6);
  rig.engine.setSpeed(std::nanf(""));
  CHECK_NEAR(rig.engine.speed(), 0.25, 1e-6);  // unchanged
}
