#pragma once

#include <cstddef>
#include <cstdint>
#include <memory>

namespace vw {

// A read-only view of a byte range of a file: memory-mapped on Android (nothing is copied), read into
// memory on Windows, where only the host tests use it.
class FileBytes {
 public:
  // length <= 0 means "to the end of the file". Null if the range cannot be mapped.
  static std::unique_ptr<FileBytes> Map(int fd, int64_t offset, int64_t length);

  FileBytes(const FileBytes&) = delete;
  FileBytes& operator=(const FileBytes&) = delete;
  ~FileBytes();

  [[nodiscard]] const uint8_t* data() const { return m_data; }
  [[nodiscard]] size_t size() const { return m_size; }

 private:
  FileBytes() = default;

  const uint8_t* m_data = nullptr;
  size_t m_size = 0;
  void* m_mapping = nullptr;  // what to unmap (POSIX) or free (Windows)
  size_t m_mappingSize = 0;
};

}  // namespace vw
