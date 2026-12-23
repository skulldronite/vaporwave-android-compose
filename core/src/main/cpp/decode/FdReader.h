#pragma once

#include "decode/FdIo.h"

#include <algorithm>
#include <cstddef>
#include <cstdint>

namespace vw {

// Reads a byte range [offset, offset + length) of a file descriptor like a small file of its own.
// It only borrows the descriptor.
class FdReader {
 public:
  // length <= 0 means "to the end of the file".
  FdReader(int fd, int64_t offset, int64_t length) : m_fd(fd), m_offset(std::max<int64_t>(0, offset)) {
    int64_t const fileSize = FdSize(fd);
    int64_t const available = fileSize > m_offset ? fileSize - m_offset : 0;
    m_size = (length > 0 && length < available) ? length : available;
  }

  // Reads up to `bytes`; fewer only at the end of the range or on a read error.
  size_t read(void* dst, size_t bytes) {
    auto* out = static_cast<uint8_t*>(dst);
    auto remaining = static_cast<size_t>(std::min<int64_t>(static_cast<int64_t>(bytes), m_size - m_pos));
    size_t done = 0;
    while (done < remaining) {
      int64_t const n = FdReadAt(m_fd, out + done, remaining - done, m_offset + m_pos);
      if (n <= 0) break;
      done += static_cast<size_t>(n);
      m_pos += n;
    }
    return done;
  }

  bool seekTo(int64_t position) {
    if (position < 0 || position > m_size) return false;
    m_pos = position;
    return true;
  }

  [[nodiscard]] int64_t position() const { return m_pos; }
  [[nodiscard]] int64_t size() const { return m_size; }

 private:
  int m_fd;
  int64_t m_offset;
  int64_t m_size = 0;
  int64_t m_pos = 0;
};

}  // namespace vw
