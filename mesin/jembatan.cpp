// Jembatan JNI. Teks dikirim sebagai UTF-8 (byte[]) supaya huruf di luar BMP tidak rusak oleh "modified UTF-8" milik JNI.
#include <jni.h>

#include <memory>
#include <string>

#include "hoshidicts/lookup.hpp"
#include "ingatan.hpp"

namespace {
struct Sesi {
  DictionaryQuery kueri;
  Deinflector lipat;
  Lookup cari{kueri, lipat};
};

std::string teks(JNIEnv* e, jbyteArray a) {
  const jsize n = e->GetArrayLength(a);
  std::string s(static_cast<size_t>(n), '\0');
  e->GetByteArrayRegion(a, 0, n, reinterpret_cast<jbyte*>(s.data()));
  return s;
}

jbyteArray bita(JNIEnv* e, const std::string& s) {
  jbyteArray a = e->NewByteArray(static_cast<jsize>(s.size()));
  if (a) e->SetByteArrayRegion(a, 0, static_cast<jsize>(s.size()), reinterpret_cast<const jbyte*>(s.data()));
  return a;
}

void gabung(std::string& o, const TermResult& t) {
  o += t.expression + '\t' + t.reading + '\t' + t.rules + '\t';
  for (size_t i = 0; i < t.glossaries.size(); i++) o += (i ? "," : "") + t.glossaries[i].glossary;
}

/// Tiap baris: cocok, bentuk dasar, langkah olah, jejak (dipisah |), tulisan, baca, aturan, nomor halaman (dipisah koma).
std::string baris(const std::vector<LookupResult>& hasil) {
  std::string o;
  for (const auto& r : hasil) {
    o += r.matched + '\t' + r.deinflected + '\t' + std::to_string(r.preprocessor_steps) + '\t';
    for (size_t i = 0; i < r.trace.size(); i++) o += (i ? "|" : "") + r.trace[i].name;
    o += '\t';
    gabung(o, r.term);
    o += '\n';
  }
  return o;
}
}

extern "C" {
JNIEXPORT void JNICALL Java_id_my_philiaspace_philook_inti_Hoshi_daftar(JNIEnv* e, jobject, jbyteArray path, jint fd, jlong mulai,
                                                                    jlong ukuran) {
  daftarkan_potongan(teks(e, path), fd, mulai, ukuran);
}

JNIEXPORT jlong JNICALL Java_id_my_philiaspace_philook_inti_Hoshi_buka(JNIEnv* e, jobject, jbyteArray folder) {
  try {
    auto s = std::make_unique<Sesi>();
    s->kueri.add_term_dict(teks(e, folder));
    return reinterpret_cast<jlong>(s.release());
  } catch (const std::exception&) {
    return 0;
  }
}

JNIEXPORT void JNICALL Java_id_my_philiaspace_philook_inti_Hoshi_tutup(JNIEnv*, jobject, jlong s) {
  delete reinterpret_cast<Sesi*>(s);
}

JNIEXPORT jbyteArray JNICALL Java_id_my_philiaspace_philook_inti_Hoshi_cari(JNIEnv* e, jobject, jlong s, jbyteArray t, jint maks,
                                                                        jint pindai) {
  std::string o;
  try {
    o = baris(reinterpret_cast<Sesi*>(s)->cari.lookup(teks(e, t), maks, static_cast<size_t>(pindai)));
  } catch (const std::exception&) {
  }
  return bita(e, o);
}

/// Seperti cari, tetapi untuk tiap panjang yang cocok.
JNIEXPORT jbyteArray JNICALL Java_id_my_philiaspace_philook_inti_Hoshi_semua(JNIEnv* e, jobject, jlong s, jbyteArray t, jint pindai) {
  std::string o;
  try {
    o = baris(reinterpret_cast<Sesi*>(s)->cari.lookup(teks(e, t), -1, static_cast<size_t>(pindai)));
  } catch (const std::exception&) {
  }
  return bita(e, o);
}

/// Tulisan atau bacaan yang sama persis. Tiap baris: tulisan, baca, aturan, nomor halaman.
JNIEXPORT jbyteArray JNICALL Java_id_my_philiaspace_philook_inti_Hoshi_tepat(JNIEnv* e, jobject, jlong s, jbyteArray t) {
  std::string o;
  try {
    for (const auto& r : reinterpret_cast<Sesi*>(s)->kueri.query(teks(e, t))) {
      gabung(o, r);
      o += '\n';
    }
  } catch (const std::exception&) {
    o.clear();
  }
  return bita(e, o);
}
}
