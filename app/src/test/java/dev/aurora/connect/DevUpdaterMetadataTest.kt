package dev.aurora.connect

import org.json.JSONArray
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class DevUpdaterMetadataTest {
    @Test
    fun rejectsNonMonotonicAndMalformedReleases() {
        val releases = JSONArray("""[
          {"tag_name":"dev-100","prerelease":true,"draft":false,"assets":[]},
          {"tag_name":"dev-not-a-number","prerelease":true,"draft":false,"assets":[]}
        ]""")
        assertNull(newestChannelRelease(releases, 100, "dev"))
    }

    @Test
    fun requiresExplicitChannel() {
        assertThrows(IllegalArgumentException::class.java) {
            newestChannelRelease(JSONArray("[]"), 0, "staging")
        }
    }
}
