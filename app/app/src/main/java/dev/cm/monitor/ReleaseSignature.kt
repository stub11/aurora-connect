package dev.cm.monitor

import java.security.MessageDigest

/**
 * Проверка подписи обновления по закреплённому отпечатку релизного ключа.
 *
 * Раньше приложение сравнивало подпись скачанного APK только с подписью уже
 * установленного — это доверие «первому запуску»: подмена канала обновления и
 * подписанный чужим ключом APK прошли бы, если бы совпали между собой.
 *
 * Теперь ожидаемый сертификат известен заранее: отпечаток SHA-256 вшит в сборку
 * (`BuildConfig.RELEASE_CERT_SHA256`). Если отпечаток не задан, обновление по
 * сети запрещено полностью — лучше не обновляться, чем поставить что угодно.
 */
internal object ReleaseSignature {
    /** SHA-256 сертификата в верхнем регистре без разделителей, как у keytool. */
    fun fingerprint(certificateDer: ByteArray?): String? {
        if (certificateDer == null || certificateDer.isEmpty()) return null
        val digest = MessageDigest.getInstance("SHA-256").digest(certificateDer)
        return digest.joinToString("") { "%02X".format(it) }
    }

    /** Терпимо к формату keytool: «AA:BB:…», пробелы и нижний регистр. */
    fun normalizePinned(pinned: String): String =
        pinned.replace(":", "").replace(" ", "").trim().uppercase()

    fun matches(certificateDer: ByteArray?, pinned: String): Boolean {
        val expected = normalizePinned(pinned)
        if (expected.isEmpty()) return false
        return fingerprint(certificateDer) == expected
    }

    /**
     * Причина отказа или null, если подпись совпала с релизным ключом.
     * Текст сразу пригоден для показа пользователю.
     */
    fun problem(certificateDer: ByteArray?, pinned: String): String? = when {
        normalizePinned(pinned).isEmpty() ->
            "В сборке не задан отпечаток релизного ключа — обновление по сети запрещено."
        certificateDer == null || certificateDer.isEmpty() ->
            "В скачанном APK нет подписи — установка отменена."
        !matches(certificateDer, pinned) ->
            "Скачанный APK подписан не релизным ключом — установка отменена."
        else -> null
    }
}
