package dev.aurora.connect

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DevUpdaterContractTest {
    private fun release(
        tag: String,
        name: String,
        digest: String,
        size: Int = 1234,
        state: String = "uploaded",
    ): JSONObject = JSONObject()
        .put("tag_name", tag)
        .put("prerelease", true)
        .put("draft", false)
        .put(
            "assets",
            JSONArray().put(
                JSONObject()
                    .put("name", name)
                    .put("size", size)
                    .put("state", state)
                    .put("digest", "sha256:$digest")
                    .put(
                        "browser_download_url",
                        "https://github.com/stub11/aurora-connect/releases/download/$tag/$name",
                    ),
            ),
        )

    @Test
    fun selectsOnlyTheRequestedChannelAndMonotonicVersion() {
        val releases = JSONArray()
            .put(release("dev-10", "aurora-connect-0.1.0-aaaaaaaa.apk", "a".repeat(64)))
            .put(release("release-11", "aurora-connect-0.1.0-bbbbbbbb.apk", "b".repeat(64)))
            .put(release("dev-12", "aurora-connect-0.1.0-cccccccc.apk", "c".repeat(64)))

        val result = newestChannelRelease(releases, installedCode = 10, channel = "dev")

        assertEquals(12L, result?.versionCode)
        assertEquals("0.1.0-cccccccc", result?.versionName)
        assertEquals("dev", result?.channel)
    }

    @Test
    fun rejectsMalformedOrOversizedAssets() {
        val malformed = release("dev-12", "aurora-connect-0.1.0-cccccccc.apk", "not-a-sha")
        val oversized = release("dev-13", "aurora-connect-0.1.0-dddddddd.apk", "d".repeat(64), size = 100 * 1024 * 1024 + 1)

        val releases = JSONArray().put(malformed).put(oversized)

        assertNull(newestChannelRelease(releases, installedCode = 10, channel = "dev"))
    }

    @Test
    fun rejectsUnuploadedAssets() {
        val releases = JSONArray().put(
            release(
                "dev-12",
                "aurora-connect-0.1.0-cccccccc.apk",
                "c".repeat(64),
                state = "new",
            ),
        )

        assertNull(newestChannelRelease(releases, installedCode = 10, channel = "dev"))
    }
}
