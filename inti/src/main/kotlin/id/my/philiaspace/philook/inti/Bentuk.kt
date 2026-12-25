package id.my.philiaspace.philook.inti

/** Nama bentuk konjugasi dalam bahasa Indonesia. Kuncinya nama kelompok aturan di hoshidicts, ditambah rangkaian buatan Yomiwake. */
object Bentuk {
    private val NAMA = mapOf(
        "-ば" to "pengandaian", "-ゃ" to "singkatan ～ば", "-ちゃ" to "singkatan ～ては", "-ちゃう" to "terlanjur, santai", "-ちまう" to "terlanjur, santai", "-しまう" to "terlanjur atau tuntas",
        "-なさい" to "perintah halus", "-そう" to "kelihatannya", "-すぎる" to "terlalu", "-過ぎる" to "terlalu", "-たい" to "ingin", "-たら" to "kalau atau setelah", "-たり" to "antara lain",
        "-て" to "bentuk て", "-ず" to "tanpa", "-ぬ" to "negatif, ragam tulis", "-ん" to "negatif, singkat", "-んばかり" to "seolah hampir", "-んとする" to "hendak", "-む" to "niat, kuno",
        "-ざる" to "negatif, ragam tulis", "-ねば" to "kalau tidak", "-く" to "kata keterangan", "causative" to "menyuruh atau membiarkan", "short causative" to "menyuruh, singkat",
        "imperative" to "perintah", "continuative" to "bentuk sambung", "negative" to "negatif", "-さ" to "kata benda", "passive" to "pasif", "-た" to "lampau", "-ます" to "sopan",
        "potential" to "bisa", "potential or passive" to "bisa atau pasif", "volitional" to "ajakan atau niat", "volitional slang" to "ajakan, slang", "-まい" to "tidak akan", "harus" to "harus", "-ないで" to "jangan atau tanpa", "-おる" to "kasar", "hormat" to "hormat", "mizenkei" to "pangkal negatif",
        "-おく" to "sebagai persiapan", "-いる" to "sedang atau keadaan", "-き" to "kuno", "-げ" to "tampak", "-がる" to "menunjukkan perasaan", "-え" to "slang", "n-slang" to "slang",
        "imperative negative slang" to "larangan, slang", "kansai-ben negative" to "negatif, dialek Kansai", "kansai-ben -て" to "bentuk て, dialek Kansai", "kansai-ben -た" to "lampau, dialek Kansai",
        "kansai-ben -たら" to "kalau, dialek Kansai", "kansai-ben -たり" to "antara lain, dialek Kansai", "kansai-ben -く" to "kata keterangan, dialek Kansai",
        "kansai-ben adjective -て" to "bentuk て, dialek Kansai", "kansai-ben adjective negative" to "negatif, dialek Kansai",
    )
    fun nama(k: String) = NAMA[k] ?: k
}
