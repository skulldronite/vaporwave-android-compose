#include "TestHarness.h"
#include "engine/ParameterRamp.h"

TEST(RampHoldsItsValueWhileNothingChanges) {
  vw::ParameterRamp ramp;
  ramp.reset(1.0f);
  CHECK_NEAR(ramp.advance(1.0f, 480, 48000), 1.0, 1e-6);
  CHECK(!ramp.moving());
}

TEST(RampReachesItsTargetAfterAQuarterSecond) {
  vw::ParameterRamp ramp;
  ramp.reset(1.0f);
  float const firstBlock = ramp.advance(2.0f, 6000, 48000);
  CHECK(firstBlock > 1.0f && firstBlock < 2.0f);
  CHECK(ramp.moving());
  ramp.advance(2.0f, 6000, 48000);
  ramp.advance(2.0f, 6000, 48000);
  ramp.advance(2.0f, 6000, 48000);  // 24000 frames = 500 ms, more than the 250 ms ramp
  CHECK(!ramp.moving());
  CHECK_NEAR(ramp.advance(2.0f, 128, 48000), 2.0, 1e-6);
}

TEST(RampMovesInOneDirectionWithoutOvershoot) {
  vw::ParameterRamp ramp;
  ramp.reset(1.0f);
  float previous = 1.0f;
  for (int i = 0; i < 200; ++i) {
    float const value = ramp.advance(0.5f, 128, 48000);
    CHECK(value <= previous + 1e-6f);
    CHECK(value >= 0.5f - 1e-6f);
    previous = value;
  }
}

TEST(RampRetargetsFromWhereItIs) {
  vw::ParameterRamp ramp;
  ramp.reset(1.0f);
  ramp.advance(2.0f, 3000, 48000);
  float const midway = ramp.current;
  ramp.advance(1.0f, 128, 48000);  // change of mind: it must start from `midway`, not jump
  CHECK(ramp.start == midway);
  CHECK(ramp.current <= midway + 1e-6f);
}
