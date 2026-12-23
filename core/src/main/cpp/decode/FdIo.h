#pragma once

#include <cstddef>
#include <cstdint>
#include <sys/stat.h>

#ifdef _WIN32
#include <io.h>
#else
#include <unistd.h>
#endif

namespace vw {

// Size of the file behind `fd`, or -1.
inline int64_t FdSize(int fd) {
#ifdef _WIN32
  int64_t const here = _lseeki64(fd, 0, SEEK_CUR);
  int64_t const end = _lseeki64(fd, 0, SEEK_END);
  _lseeki64(fd, here, SEEK_SET);
  return end;
#else
  struct stat info {};
  return fstat(fd, &info) == 0 ? static_cast<int64_t>(info.st_size) : -1;
#endif
}

// Reads up to `bytes` at absolute position `pos` without relying on the descriptor's own position.
// Returns the byte count, 0 at the end of the file, or -1 on error.
inline int64_t FdReadAt(int fd, void* dst, size_t bytes, int64_t pos) {
#ifdef _WIN32
  if (_lseeki64(fd, pos, SEEK_SET) < 0) return -1;
  return _read(fd, dst, static_cast<unsigned>(bytes));
#else
  return pread(fd, dst, bytes, static_cast<off_t>(pos));
#endif
}

}  // namespace vw
