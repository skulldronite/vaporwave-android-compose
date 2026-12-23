#include "TestHarness.h"
#include "engine/RingBuffer.h"

#include <stdexcept>
#include <vector>

namespace {

std::vector<float> Frames(int first, int count) {
  std::vector<float> v;
  for (int i = 0; i < count; ++i) {
    v.push_back(static_cast<float>(first + i));  // left
    v.push_back(static_cast<float>(-(first + i)));  // right
  }
  return v;
}

}  // namespace

TEST(RingBufferRejectsCapacityThatIsNotAPowerOfTwo) {
  vw::RingBuffer ring;
  bool threw = false;
  try {
    ring.init(1000);
  } catch (std::invalid_argument const&) {
    threw = true;
  }
  CHECK(threw);
}

TEST(RingBufferStartsEmptyAndTracksFill) {
  vw::RingBuffer ring;
  ring.init(8);
  CHECK(ring.readable() == 0);
  CHECK(ring.writable() == 8);
  auto const in = Frames(0, 5);
  ring.write(in.data(), 5);
  CHECK(ring.readable() == 5);
  CHECK(ring.writable() == 3);
}

TEST(RingBufferKeepsDataIntactAcrossTheWrapPoint) {
  vw::RingBuffer ring;
  ring.init(8);
  std::vector<float> sink(12);
  auto const first = Frames(0, 6);
  ring.write(first.data(), 6);
  ring.read(sink.data(), 6);  // read position is now 6: the next write wraps
  auto const second = Frames(100, 5);
  ring.write(second.data(), 5);
  std::vector<float> out(10);
  ring.read(out.data(), 5);
  CHECK(out == second);
  CHECK(ring.readable() == 0);
}

TEST(RingBufferSetReadPosDropsStaleFrames) {
  vw::RingBuffer ring;
  ring.init(8);
  auto const in = Frames(0, 6);
  ring.write(in.data(), 6);
  ring.setReadPos(ring.writePos());
  CHECK(ring.readable() == 0);
  CHECK(ring.writable() == 8);
}
