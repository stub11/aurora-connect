package dev.aurora.connect

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DevUpdaterTest {
    @Test
    fun selectsHighestNewerPublishedDevVersion() {
        val releases = JSONArray().put(release(34, "dev")).put(release(36, "dev")).put(release(35, "dev"))
        assertEquals(36L, newestDevRelease(releases, 33)?.versionCode)
        assertNull(newestDevRelease(releases, 36))
    }

    @Test
    fun selectsReleaseChannelWithoutCrossChannelFallback() {
        val releases = JSONArray()
            .put(release(41, "dev"))
            .put(release(43, "release"))
        assertEquals("release", newestChannelRelease(releases, 40, "release")?.channel)
        assertNull(newestChannelRelease(releases, 43, "release"))
    }

    @Test
    fun rejectsOversizedAsset() {
        val oversized = release(40, "dev").getJSONArray("assets").getJSONObject(0)
            .put("size", 100L * 1024 * 1024 + 1)
        val releases = JSONArray().put(release(40, "dev").put("assets", JSONArray().put(oversized)))
        assertNull(newestDevRelease(releases, 39))
    }

    @Test
    fun rejectsStableDraftAndUntrustedAssets() {
        val releases = JSONArray()
            .put(release(39, "dev").put("prerelease", false))
            .put(release(38, "dev").put("draft", true))
            .put(release(37, "dev", url = "https://github.com/other/aurora-connect/download"))
            .put(release(36, "dev", digest = "sha256:invalid"))
        assertNull(newestDevRelease(releases, 35))
    }

    private fun release(
        code: Long,
        channel: String,
        name: String = "aurora-connect-0.1.0-0123abcd.apk",
        url: String = "https://github.com/stub11/aurora-connect/releases/download/$channel-$code/$name",
        digest: String = "sha256:" + "a".repeat(64),
    ): JSONObject = JSONObject()
        .put("tag_name", "$channel-$code")
        .put("prerelease", true)
        .put("draft", false)
        .put("assets", JSONArray().put(JSONObject()
            .put("name", name)
            .put("browser_download_url", url)
            .put("digest", digest)
            .put("size", 1024)
            .put("state", "uploaded")))
}
