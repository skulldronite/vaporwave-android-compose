#pragma once

#include <cstdarg>
#include <cstdio>

#ifdef __ANDROID__
#include <android/log.h>
#endif

namespace vw {

// printf-style logging: logcat on Android, stderr everywhere else (host tests).
inline void Log(const char* format, ...) {
  va_list args;
  va_start(args, format);
#ifdef __ANDROID__
  __android_log_vprint(ANDROID_LOG_INFO, "VaporwaveEngine", format, args);
#else
  std::vfprintf(stderr, format, args);
  std::fputc('\n', stderr);
#endif
  va_end(args);
}

}  // namespace vw
