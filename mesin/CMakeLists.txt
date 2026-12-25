# Mesin kamus PhiLook: hoshidicts (GPLv3, Manhhao) + jembatan JNI.
# Dipakai dua kali: oleh aplikasi Android dan oleh komputer (uji JVM dan pembuatan bahan kamus).
cmake_minimum_required(VERSION 3.22.1)
cmake_policy(SET CMP0077 NEW)
project(philook LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 23)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
if(NOT CMAKE_BUILD_TYPE)
  set(CMAKE_BUILD_TYPE Release)
endif()

set(HD ${CMAKE_CURRENT_SOURCE_DIR}/hoshidicts)
set(ZSTD_BUILD_PROGRAMS OFF CACHE BOOL "")
set(ZSTD_BUILD_TESTS OFF CACHE BOOL "")
set(ZSTD_BUILD_SHARED OFF CACHE BOOL "")
set(ZSTD_BUILD_STATIC ON CACHE BOOL "")
set(LIBDEFLATE_BUILD_SHARED_LIB OFF CACHE BOOL "")
set(LIBDEFLATE_BUILD_GZIP OFF CACHE BOOL "")
add_subdirectory(${HD}/external/glaze EXCLUDE_FROM_ALL)
add_subdirectory(${HD}/external/zstd EXCLUDE_FROM_ALL)
add_subdirectory(${HD}/external/unordered_dense EXCLUDE_FROM_ALL)
add_subdirectory(${HD}/external/libdeflate EXCLUDE_FROM_ALL)

# memory.cpp diganti: berkas kamus boleh dibaca langsung dari dalam APK, tanpa disalin dulu.
# lookup.cpp diganti cari.cpp: bisa mengembalikan semua panjang yang cocok, bukan yang terpanjang saja.
set(SUMBER
  ${HD}/src/hash/hash.cpp ${HD}/src/hash/bloom.cpp ${HD}/src/json/yomitan_parser.cpp
  ${HD}/src/text_processor/text_processor.cpp ${HD}/src/deinflector.cpp ${HD}/src/query.cpp
  cari.cpp ingatan.cpp)
add_library(hoshi STATIC ${SUMBER})
target_include_directories(hoshi PUBLIC ${HD}/include ${HD}/src ${HD}/external/utfcpp/source ${HD}/external/xxHash)
target_link_libraries(hoshi PUBLIC glaze::glaze libzstd_static unordered_dense)

add_library(philook SHARED jembatan.cpp)
target_link_libraries(philook PRIVATE hoshi)

if(NOT ANDROID)
  find_package(JNI REQUIRED)
  target_include_directories(philook PRIVATE ${JNI_INCLUDE_DIRS})
  # Pengubah zip Yomitan menjadi berkas siap pakai. Hanya jalan di komputer, tidak ikut ke aplikasi.
  add_executable(impor impor.cpp ${HD}/src/importer.cpp ${HD}/src/zip/zip.cpp)
  target_link_libraries(impor PRIVATE hoshi libdeflate_static)
endif()
