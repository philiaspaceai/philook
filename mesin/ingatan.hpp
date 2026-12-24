#pragma once
#include <string>

/// Daftarkan sebuah path supaya dibaca dari potongan [mulai, mulai+ukuran) milik fd. fd menjadi milik mesin.
void daftarkan_potongan(const std::string& path, int fd, long long mulai, long long ukuran);
