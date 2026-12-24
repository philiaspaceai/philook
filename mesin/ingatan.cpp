// Pengganti hoshidicts/src/memory/memory.cpp. Selain berkas biasa, map_rd juga mengenali berkas yang sudah
// didaftarkan sebagai potongan dari berkas lain (aset yang tidak dikompres di dalam APK).
#include "ingatan.hpp"

#include <fcntl.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>

#include <map>
#include <mutex>

#include "memory/memory.hpp"

namespace {
struct Potongan {
  int fd;
  off_t mulai;
  size_t ukuran;
};
std::mutex kunci;
std::map<std::string, Potongan> potongan;
}

void daftarkan_potongan(const std::string& path, int fd, long long mulai, long long ukuran) {
  std::lock_guard g(kunci);
  if (auto it = potongan.find(path); it != potongan.end()) close(it->second.fd);
  potongan[path] = {fd, static_cast<off_t>(mulai), static_cast<size_t>(ukuran)};
}

namespace memory {
// mmap harus mulai di kelipatan halaman, jadi awalan yang ikut terpetakan dicatat supaya unmap tetap tepat.
static std::map<const uint8_t*, std::pair<void*, size_t>> geser;

mapped_file map_rd(const std::string& path) {
  std::lock_guard g(kunci);
  if (auto it = potongan.find(path); it != potongan.end()) {
    const auto& p = it->second;
    const off_t hal = sysconf(_SC_PAGESIZE), sisa = p.mulai % hal;
    void* a = mmap(nullptr, p.ukuran + sisa, PROT_READ, MAP_SHARED, p.fd, p.mulai - sisa);
    if (a == MAP_FAILED) return {};
    auto* data = static_cast<uint8_t*>(a) + sisa;
    geser[data] = {a, p.ukuran + sisa};
    return {.data = data, .size = p.ukuran};
  }
  int fd = open(path.c_str(), O_RDONLY);
  if (fd < 0) return {};
  struct stat st {};
  if (fstat(fd, &st) != 0 || st.st_size == 0) {
    close(fd);
    return {};
  }
  void* a = mmap(nullptr, st.st_size, PROT_READ, MAP_SHARED, fd, 0);
  close(fd);
  if (a == MAP_FAILED) return {};
  return {.data = static_cast<uint8_t*>(a), .size = static_cast<size_t>(st.st_size)};
}

mapped_file map_rw(const std::string& path, size_t file_size) {
  if (file_size == 0) return {};
  int fd = open(path.c_str(), O_RDWR | O_CREAT | O_TRUNC, 0644);
  if (fd < 0) return {};
  if (ftruncate(fd, static_cast<off_t>(file_size)) < 0) {
    close(fd);
    return {};
  }
  void* a = mmap(nullptr, file_size, PROT_READ | PROT_WRITE, MAP_SHARED, fd, 0);
  close(fd);
  if (a == MAP_FAILED) return {};
  return {.data = static_cast<uint8_t*>(a), .size = file_size};
}

void unmap(mapped_file m) {
  if (!m.data) return;
  std::lock_guard g(kunci);
  if (auto it = geser.find(m.data); it != geser.end()) {
    munmap(it->second.first, it->second.second);
    geser.erase(it);
    return;
  }
  munmap(m.data, m.size);
}
}
