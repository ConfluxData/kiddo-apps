package com.confluxdata.storyshelf

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AppUpdatesTest {
    private fun fixture() = JSONObject().put("schemaVersion", 1).put("packageName", "com.confluxdata.storyshelf")
        .put("versionCode", 1018).put("versionName", "0.18").put("catalogVersion", "2027.01.1")
        .put("downloadUrl", "https://github.com/ConfluxData/kiddo-apps/releases/tag/bookbunny-v0.18-1018")
        .put("apkSha256", "a".repeat(64))
    @Test fun onlyNewerAppBuildIsOfferedEvenIfCatalogVersionDiffers() {
        assertNotNull(UpdateManifest.parse(fixture().toString(), 17))
        assertNull(UpdateManifest.parse(fixture().toString(), 1018))
        assertNull(UpdateManifest.parse(fixture().toString(), 1019))
        assertEquals("2027.01.1", UpdateManifest.parse(fixture().toString(), 17)?.catalogVersion)
    }
    @Test fun otherPackagesUnsafeLinksAndMalformedMetadataAreRejected() {
        for ((key, value) in listOf("packageName" to "another.app", "versionCode" to 0, "catalogVersion" to "latest",
            "apkSha256" to "wrong", "downloadUrl" to "http://github.com/ConfluxData/kiddo-apps/releases/tag/bookbunny-v0.18-1018",
            "downloadUrl" to "https://github.com.evil.example/ConfluxData/kiddo-apps/releases/tag/bookbunny-v0.18-1018",
            "downloadUrl" to "https://github.com/other/repo/releases/tag/bookbunny-v0.18-1018",
            "downloadUrl" to "https://github.com/ConfluxData/kiddo-apps/releases/tag/bookbunny-v0.18-1018?redirect=elsewhere")) {
            assertThrows(IllegalArgumentException::class.java) { UpdateManifest.parse(fixture().put(key, value).toString(), 17) }
        }
    }
}
