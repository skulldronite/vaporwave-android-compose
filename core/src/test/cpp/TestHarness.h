#pragma once

// A tiny test runner, so the native tests need no download. TEST(name) registers a case;
// CHECK(cond) records a failure and keeps going.

#include <cmath>
#include <cstdio>
#include <functional>
#include <utility>
#include <vector>

namespace vwtest {

struct Case {
  const char* name;
  std::function<void()> body;
};

inline std::vector<Case>& Registry() {
  static std::vector<Case> cases;
  return cases;
}

inline int& Failures() {
  static int failures = 0;
  return failures;
}

struct Registrar {
  Registrar(const char* name, std::function<void()> body) { Registry().push_back({name, std::move(body)}); }
};

}  // namespace vwtest

#define TEST(name)                                         \
  static void name();                                      \
  static vwtest::Registrar registrar_##name(#name, name);  \
  static void name()

#define CHECK(cond)                                                                     \
  do {                                                                                  \
    if (!(cond)) {                                                                      \
      std::fprintf(stderr, "  CHECK failed %s:%d: %s\n", __FILE__, __LINE__, #cond);    \
      ++vwtest::Failures();                                                             \
    }                                                                                   \
  } while (0)

#define CHECK_NEAR(actual, expected, tolerance)                                                      \
  do {                                                                                               \
    double const a_ = static_cast<double>(actual);                                                   \
    double const e_ = static_cast<double>(expected);                                                 \
    if (!(std::fabs(a_ - e_) <= static_cast<double>(tolerance))) {                                   \
      std::fprintf(stderr, "  CHECK_NEAR failed %s:%d: %s = %g, expected %g +- %g\n", __FILE__,      \
                   __LINE__, #actual, a_, e_, static_cast<double>(tolerance));                       \
      ++vwtest::Failures();                                                                          \
    }                                                                                                \
  } while (0)
