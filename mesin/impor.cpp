#include <cstdio>

#include "hoshidicts/importer.hpp"

int main(int n, char** a) {
  if (n < 3) return std::fprintf(stderr, "pakai: impor <kamus.zip> <folder hasil>\n"), 2;
  const auto r = dictionary_importer::import(a[1], a[2]);
  for (const auto& e : r.errors) std::fprintf(stderr, "%s\n", e.c_str());
  std::printf("%s: %zu istilah\n", r.title.c_str(), r.term_count);
  return r.success ? 0 : 1;
}
