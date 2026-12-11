package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseSignatureTest {
    private val release = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
    private val other = byteArrayOf(9, 9, 9, 9)

    private val releaseFingerprint: String = ReleaseSignature.fingerprint(release)!!

    @Test fun fingerprintIsUppercaseHexSha256() {
        assertEquals(64, releaseFingerprint.length)
        assertEquals(releaseFingerprint.uppercase(), releaseFingerprint)
        assertTrue(releaseFingerprint.all { it in "0123456789ABCDEF" })
        assertNull(ReleaseSignature.fingerprint(null))
        assertNull(ReleaseSignature.fingerprint(ByteArray(0)))
    }

    @Test fun pinnedAcceptsKeytoolFormatting() {
        val colonized = releaseFingerprint.chunked(2).joinToString(":")
        assertTrue(ReleaseSignature.matches(release, releaseFingerprint))
        assertTrue(ReleaseSignature.matches(release, colonized))
        assertTrue(ReleaseSignature.matches(release, releaseFingerprint.lowercase()))
        assertTrue(ReleaseSignature.matches(release, "  $colonized  "))
    }

    @Test fun otherKeyNeverMatches() {
        assertFalse(ReleaseSignature.matches(other, releaseFingerprint))
        assertFalse(ReleaseSignature.matches(null, releaseFingerprint))
        assertFalse(ReleaseSignature.matches(release, ""))
    }

    @Test fun problemExplainsEveryRefusal() {
        assertNull(ReleaseSignature.problem(release, releaseFingerprint))
        assertTrue(ReleaseSignature.problem(other, releaseFingerprint)!!.contains("не релизным"))
        assertTrue(ReleaseSignature.problem(null, releaseFingerprint)!!.contains("нет подписи"))
        assertTrue(ReleaseSignature.problem(release, "")!!.contains("не задан отпечаток"))
    }
}
