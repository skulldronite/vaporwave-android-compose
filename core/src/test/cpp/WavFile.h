#pragma once

// Test helper: writes a 16-bit stereo sine WAV into the temp folder and reopens it as a file descriptor.

#include "decode/Decoder.h"

#include <cmath>
#include <cstdint>
#include <cstdio>
#include <filesystem>
#include <fstream>
#include <string>
#include <vector>

#ifdef _WIN32
#include <fcntl.h>
#include <io.h>
#else
#include <fcntl.h>
#endif

namespace vwtest {

constexpr double kPi = 3.14159265358979323846;

inline void PutU32(std::vector<uint8_t>& out, uint32_t v) {
  for (int i = 0; i < 4; ++i) out.push_back(static_cast<uint8_t>(v >> (8 * i)));
}

inline void PutU16(std::vector<uint8_t>& out, uint16_t v) {
  out.push_back(static_cast<uint8_t>(v));
  out.push_back(static_cast<uint8_t>(v >> 8));
}

inline std::vector<uint8_t> SineWavBytes(uint32_t rate, uint32_t frames, double hz, double amplitude) {
  std::vector<uint8_t> out = {'R', 'I', 'F', 'F'};
  uint32_t const dataBytes = frames * 4;
  PutU32(out, 36 + dataBytes);
  for (char c : std::string("WAVEfmt ")) out.push_back(static_cast<uint8_t>(c));
  PutU32(out, 16);
  PutU16(out, 1);  // PCM
  PutU16(out, 2);
  PutU32(out, rate);
  PutU32(out, rate * 4);
  PutU16(out, 4);
  PutU16(out, 16);
  for (char c : std::string("data")) out.push_back(static_cast<uint8_t>(c));
  PutU32(out, dataBytes);
  for (uint32_t i = 0; i < frames; ++i) {
    auto const s = static_cast<int16_t>(std::sin(2.0 * kPi * hz * i / rate) * amplitude * 32767.0);
    PutU16(out, static_cast<uint16_t>(s));
    PutU16(out, static_cast<uint16_t>(s));
  }
  return out;
}

// Writes `bytes` to a fresh temp file and returns a read-only descriptor for it (the file is deleted on
// POSIX right away; on Windows it is left in the temp folder).
inline vw::TrackSource SourceFromBytes(const std::vector<uint8_t>& bytes, const std::string& name) {
  auto const path = std::filesystem::temp_directory_path() / ("vw_test_" + name);
  {
    std::ofstream file(path, std::ios::binary | std::ios::trunc);
    file.write(reinterpret_cast<const char*>(bytes.data()), static_cast<std::streamsize>(bytes.size()));
  }
  vw::TrackSource source;
#ifdef _WIN32
  source.fd = vw::FdHandle(_open(path.string().c_str(), _O_RDONLY | _O_BINARY));
#else
  source.fd = vw::FdHandle(open(path.c_str(), O_RDONLY));
  std::filesystem::remove(path);
#endif
  source.name = name;
  return source;
}

}  // namespace vwtest
