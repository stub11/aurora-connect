package dev.aurora.connect

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DevUpdaterIntegrityContractTest {
    private fun release(
        tag: String,
        name: String,
        digest: String,
        size: Int = 1024,
        state: String = "uploaded",
        url: String = "https://github.com/stub11/aurora-connect/releases/download/",
    ): JSONObject {
        val expectedUrl = "$url$tag/$name"
        return JSONObject()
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
                        .put("browser_download_url", expectedUrl),
                ),
            )
    }

    @Test
    fun rejectsAssetWithWrongRepositoryDownloadUrl() {
        val release = release(
            tag = "dev-51",
            name = "aurora-connect-0.1.0-abcdef12.apk",
            digest = "a".repeat(64),
            url = "https://github.com/other/repo/releases/download/",
        )
        assertNull(newestChannelRelease(JSONArray().put(release), 50, "dev"))
    }

    @Test
    fun rejectsAssetWithWrongFilenameShaOrSize() {
        val wrongName = release(
            "dev-51",
            "aurora-connect-0.1.0-ABCDEF12.apk",
            "a".repeat(64),
        )
        val wrongSha = release(
            "dev-52",
            "aurora-connect-0.1.0-abcdef12.apk",
            "not-hex",
        )
        val wrongSize = release(
            "dev-53",
            "aurora-connect-0.1.0-abcdef12.apk",
            "a".repeat(64),
            size = 0,
        )
        val releases = JSONArray().put(wrongName).put(wrongSha).put(wrongSize)
        assertNull(newestChannelRelease(releases, 50, "dev"))
    }

    @Test
    fun rejectsReleaseChannelWhenDevChannelIsRequested() {
        val releases = JSONArray()
            .put(release("release-51", "aurora-connect-0.1.0-aaaaaaaa.apk", "a".repeat(64)))
        assertNull(newestChannelRelease(releases, 50, "dev"))
    }

    @Test
    fun acceptsOnlyTheNewestStrictlyNewerReleaseAndDerivesShortShaVersionName() {
        val releases = JSONArray()
            .put(release("dev-51", "aurora-connect-0.1.0-aaaaaaaa.apk", "a".repeat(64)))
            .put(release("dev-52", "aurora-connect-0.1.0-bbbbbbbb.apk", "b".repeat(64)))
            .put(release("dev-53", "aurora-connect-0.1.0-cccccccc.apk", "c".repeat(64)))
        val result = newestChannelRelease(releases, 51, "dev")
        assertEquals(53L, result?.versionCode)
        assertEquals("0.1.0-cccccccc", result?.versionName)
        assertEquals("dev", result?.channel)
    }

    @Test
    fun rejectsDraftReleaseAndAssetWithoutSha256Digest() {
        val draft = release(
            tag = "dev-54",
            name = "aurora-connect-0.1.0-dddddddd.apk",
            digest = "d".repeat(64),
        ).put("draft", true)
        val missingDigest = JSONObject()
            .put("name", "aurora-connect-0.1.0-eeeeeeee.apk")
            .put("size", 1024)
            .put("state", "uploaded")
            .put(
                "browser_download_url",
                "https://github.com/stub11/aurora-connect/releases/download/dev-55/aurora-connect-0.1.0-eeeeeeee.apk",
            )
        val releases = JSONArray()
            .put(draft)
            .put(
                JSONObject()
                    .put("tag_name", "dev-55")
                    .put("prerelease", true)
                    .put("draft", false)
                    .put("assets", JSONArray().put(missingDigest)),
            )
        assertNull(newestChannelRelease(releases, 50, "dev"))
    }

    @Test
    fun rejectsAssetMarkedNotUploaded() {
        val asset = release(
            tag = "dev-56",
            name = "aurora-connect-0.1.0-ffffffff.apk",
            digest = "f".repeat(64),
            state = "starter",
        )
        assertNull(newestChannelRelease(JSONArray().put(asset), 50, "dev"))
    }

}
