#include "TestHarness.h"

#include <cstdio>

int main() {
  for (auto const& test : vwtest::Registry()) {
    int const before = vwtest::Failures();
    test.body();
    std::printf("%s %s\n", vwtest::Failures() == before ? "PASS" : "FAIL", test.name);
  }
  std::printf("%d failed check(s) in %zu test(s)\n", vwtest::Failures(), vwtest::Registry().size());
  return vwtest::Failures() == 0 ? 0 : 1;
}
