#pragma once

#include <utility>

#ifdef _WIN32
#include <io.h>
#else
#include <unistd.h>
#endif

namespace vw {

// Owns a POSIX file descriptor and closes it exactly once. Move-only.
class FdHandle {
 public:
  FdHandle() = default;
  explicit FdHandle(int fd) : m_fd(fd) {}
  FdHandle(FdHandle&& other) noexcept : m_fd(std::exchange(other.m_fd, -1)) {}
  FdHandle& operator=(FdHandle&& other) noexcept {
    if (this != &other) {
      reset();
      m_fd = std::exchange(other.m_fd, -1);
    }
    return *this;
  }
  FdHandle(const FdHandle&) = delete;
  FdHandle& operator=(const FdHandle&) = delete;
  ~FdHandle() { reset(); }

  [[nodiscard]] int get() const { return m_fd; }
  [[nodiscard]] bool valid() const { return m_fd >= 0; }
  // Gives up ownership without closing.
  int release() { return std::exchange(m_fd, -1); }
  void reset() {
    if (m_fd < 0) return;
#ifdef _WIN32
    _close(m_fd);
#else
    ::close(m_fd);
#endif
    m_fd = -1;
  }

 private:
  int m_fd = -1;
};

}  // namespace vw
