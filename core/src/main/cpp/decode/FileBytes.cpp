#include "decode/FileBytes.h"

#include "decode/FdIo.h"

#include <algorithm>
#include <cstdlib>

#ifndef _WIN32
#include <sys/mman.h>
#endif

namespace vw {

std::unique_ptr<FileBytes> FileBytes::Map(int fd, int64_t offset, int64_t length) {
  int64_t const fileSize = FdSize(fd);
  offset = std::max<int64_t>(0, offset);
  if (fileSize <= offset) return nullptr;
  int64_t const available = fileSize - offset;
  int64_t const size = (length > 0 && length < available) ? length : available;
  std::unique_ptr<FileBytes> bytes(new FileBytes());
#ifdef _WIN32
  auto* copy = static_cast<uint8_t*>(std::malloc(static_cast<size_t>(size)));
  if (copy == nullptr) return nullptr;
  int64_t done = 0;
  while (done < size) {
    int64_t const n = FdReadAt(fd, copy + done, static_cast<size_t>(size - done), offset + done);
    if (n <= 0) break;
    done += n;
  }
  bytes->m_mapping = copy;
  bytes->m_data = copy;
  bytes->m_size = static_cast<size_t>(done);
#else
  // mmap wants a page-aligned file offset; map from the page before and point past the slack.
  auto const page = static_cast<int64_t>(sysconf(_SC_PAGESIZE));
  int64_t const alignedOffset = offset - (offset % page);
  auto const slack = static_cast<size_t>(offset - alignedOffset);
  size_t const mappingSize = static_cast<size_t>(size) + slack;
  void* base = mmap(nullptr, mappingSize, PROT_READ, MAP_PRIVATE, fd, static_cast<off_t>(alignedOffset));
  if (base == MAP_FAILED) return nullptr;
  bytes->m_mapping = base;
  bytes->m_mappingSize = mappingSize;
  bytes->m_data = static_cast<const uint8_t*>(base) + slack;
  bytes->m_size = static_cast<size_t>(size);
#endif
  return bytes;
}

FileBytes::~FileBytes() {
  if (m_mapping == nullptr) return;
#ifdef _WIN32
  std::free(m_mapping);
#else
  munmap(m_mapping, m_mappingSize);
#endif
}

}  // namespace vw
