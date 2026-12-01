package com.trysomethingdifferent.app.update

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.URI
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePolicyTest {
    @Test
    fun selectsOnlyNewerStableRelease() {
        assertNotNull(selectUpdate(release("v0.10.0"), "0.6.0"))
        assertNull(selectUpdate(release("v0.6.0"), "0.6.0"))
        assertNull(selectUpdate(release("v0.5.0"), "0.6.0"))
        assertNull(selectUpdate(release("v0.7.0").copy(prerelease = true), "0.6.0"))
        assertNull(selectUpdate(release("v0.7.0").copy(draft = true), "0.6.0"))
        assertThrows(UpdateFailure::class.java) { selectUpdate(release("v0.7.0-rc.1"), "0.6.0") }
    }

    @Test
    fun acceptsOnlyTheProjectsUploadedAssetWithSha256() {
        val release = release("v0.7.0")
        val asset = release.assets.single()
        val update = selectUpdate(release, "0.6.0")!!
        assertEquals("v0.7.0", update.tag)
        assertEquals("Added locations", update.notes)
        assertEquals("a".repeat(64), update.digest)
        assertEquals(asset.url, update.downloadUrl.toString())

        for (invalid in listOf(
            asset.copy(name = "external.apk"),
            asset.copy(digest = ""),
            asset.copy(digest = "sha512:" + "a".repeat(64)),
            asset.copy(size = MAX_APK_BYTES + 1),
            asset.copy(state = "new"),
            asset.copy(url = asset.url.replace("github.com", "github.com.example.org")),
            asset.copy(url = asset.url.replace("xiaoyuan1021", "another-owner")),
        )) {
            assertThrows(UpdateFailure::class.java) {
                selectUpdate(release.copy(assets = listOf(invalid)), "0.6.0")
            }
        }
    }

    @Test
    fun onlyAllowsHttpsReleaseAssetRedirects() {
        assertTrue(isReleaseDownload(URI("https://release-assets.githubusercontent.com/file?signature=token")))
        assertTrue(isReleaseDownload(URI("https://objects.githubusercontent.com/github-production-release-asset/path")))
        assertFalse(isReleaseDownload(URI("https://raw.githubusercontent.com/someone/artifact.apk")))
        assertFalse(isReleaseDownload(URI("http://github.com/file")))
        assertFalse(isReleaseDownload(URI("https://user@github.com/file")))
        assertFalse(isReleaseDownload(URI("https://github.com:444/file")))
    }

    @Test
    fun sendsCredentialOnlyToInitialExactRepositoryApiRequests() {
        val credential = "github_pat_fixture"
        val latest = URI(RELEASES_API)
        val asset = privateAssetUri(42)
        assertEquals("https://api.github.com/repos/xiaoyuan1021/try-something-different/releases/assets/42", asset.toString())
        assertEquals("Bearer $credential", updateAuthorization(latest, credential, initialRequest = true))
        assertEquals("Bearer $credential", updateAuthorization(asset, credential, initialRequest = true))
        assertNull(updateAuthorization(asset, credential, initialRequest = false))
        assertNull(updateAuthorization(asset, null, initialRequest = true))
        for (uri in listOf(
            URI(FALLBACK_RELEASE_MANIFEST),
            URI("https://release-assets.githubusercontent.com/file"),
            URI("https://objects.githubusercontent.com/asset"),
            URI(RELEASES_API.replace("xiaoyuan1021", "another-owner")),
            URI(RELEASES_API.replace("api.github.com", "api.github.com.example.org")),
            URI(RELEASES_API.replace("api.github.com", "name@api.github.com")),
            URI(RELEASES_API.replace("api.github.com", "api.github.com:444")),
            URI(RELEASES_API.replace("https://", "http://")),
            URI("$RELEASES_API?x=value"),
            URI("${asset}/extra"),
        )) {
            assertNull(updateAuthorization(uri, credential, initialRequest = true))
        }
    }

    @Test
    fun restoresPrivateAssetIdentityWithoutPersistingCredentials() {
        val metadata = release("v0.7.0")
        val row = metadata.assets.single()
        assertThrows(UpdateFailure::class.java) {
            selectUpdate(metadata, "0.6.0", authenticated = true)
        }
        val withAssetId = metadata.copy(assets = listOf(row.copy(id = 42)))
        val restored = selectUpdate(withAssetId, "0.6.0", authenticated = true)!!
        assertEquals(42L, restored.privateAssetId)
        assertThrows(UpdateFailure::class.java) { updateDownloadUri(restored, hasCredential = false) }
        assertEquals(privateAssetUri(42), updateDownloadUri(restored, hasCredential = true))

        val public = selectUpdate(withAssetId, "0.6.0")!!
        assertNull(public.privateAssetId)
        assertEquals(URI(row.url), updateDownloadUri(public, hasCredential = false))
    }

    @Test
    fun sessionCredentialCanBeReplacedOrClearedAndRejectsHeaderInjection() {
        val session = UpdateCredentialSession()
        assertTrue(session.set(" github_pat_fixture "))
        assertEquals("github_pat_fixture", session.credential)
        assertFalse(session.set("token\r\nHeader"))
        assertEquals("github_pat_fixture", session.credential)
        assertNull(UpdateCredentialSession().credential)
        assertTrue(session.set("new_fixture"))
        assertEquals("new_fixture", session.credential)
        session.clear()
        assertNull(session.credential)
    }

    @Test
    fun privateAuthorizationFailureExplainsRequiredAccess() {
        for (status in listOf(401, 403, 404)) {
            val failure = privateReleaseFailure(status)
            assertTrue(failure.message.orEmpty().contains("Contents"))
            assertThrows(UpdateFailure::class.java) {
                releaseMetadataWithFallback({ throw failure }) { error("Unexpected fallback") }
            }
        }
    }

    @Test
    fun usesTheFixedReleaseManifestDuringRateLimitsAndNetworkFailures() {
        val endpoint = URI(FALLBACK_RELEASE_MANIFEST)
        assertEquals("github.com", endpoint.host)
        assertEquals("/xiaoyuan1021/try-something-different/releases/latest/download/update.json", endpoint.path)
        assertTrue(isReleaseDownload(endpoint))

        val manifest = release("v0.7.0")
        for (problem in listOf(
            releaseApiFailure(403), releaseApiFailure(429), releaseApiFailure(503),
            UnknownHostException(), SocketTimeoutException(),
        )) {
            var fetched = false
            val metadata = releaseMetadataWithFallback(primary = { throw problem }, fallback = {
                fetched = true
                manifest
            })
            assertTrue(fetched)
            assertEquals("v0.7.0", selectUpdate(metadata, "0.6.0")!!.tag)
            assertNull(selectUpdate(metadata, "0.7.0"))
        }
    }

    @Test
    fun onlyFallsBackOnAvailabilityErrorsAndPropagatesFallbackFailures() {
        val metadata = release("v0.6.0")
        assertEquals(metadata, releaseMetadataWithFallback({ metadata }) { error("Fallback was called") })
        for (problem in listOf(releaseApiFailure(404), UpdateFailure("Invalid primary metadata"))) {
            assertThrows(UpdateFailure::class.java) {
                releaseMetadataWithFallback({ throw problem }) { error("Fallback was called") }
            }
        }
        val unavailable = assertThrows(IOException::class.java) {
            releaseMetadataWithFallback({ throw releaseApiFailure(403) }) {
                throw IOException("Both sources unavailable")
            }
        }
        assertEquals("Both sources unavailable", unavailable.message)
    }

    @Test
    fun streamsDownloadsAndRejectsIncompleteOrChangedBytes() {
        val apk = "example APK payload".toByteArray()
        val digest = hash(apk)
        val copy = ByteArrayOutputStream()
        verifyBytes(apk.inputStream(), copy, apk.size.toLong(), digest)
        assertArrayEquals(apk, copy.toByteArray())

        assertThrows(UpdateFailure::class.java) {
            verifyBytes(apk.copyOf(apk.size - 1).inputStream(), null, apk.size.toLong(), digest)
        }
        assertThrows(UpdateFailure::class.java) {
            verifyBytes(apk.inputStream(), null, apk.size.toLong() - 1, digest)
        }
        assertThrows(UpdateFailure::class.java) {
            verifyBytes(apk.inputStream(), null, apk.size.toLong(), "b".repeat(64))
        }
    }

    @Test
    fun verifiesTheBundledV05FixtureDigestUsingTheSameStreamingPath() {
        val fixtureFile = sequenceOf(
            File("dist/TrySomethingDifferent-v0.5.0-debug.apk"),
            File("../dist/TrySomethingDifferent-v0.5.0-debug.apk"),
        ).firstOrNull(File::isFile)
        org.junit.Assume.assumeNotNull(fixtureFile)
        val fixture = requireNotNull(fixtureFile)
        fixture.inputStream().use {
            verifyBytes(it, null, fixture.length(), "a6f47027e510e7d4a2cd9ea303e910a221b7220f5dfc8eddf6c5756cf9e93e89")
        }
    }

    @Test
    fun verifiesPackageHigherCodeAndIdenticalSigners() {
        val installed = ApkIdentity("com.trysomethingdifferent.app", 6, setOf("trusted-certificate"))
        val candidate = installed.copy(versionCode = 7)
        verifyApkIdentity(installed, candidate)
        for (invalid in listOf(
            candidate.copy(versionCode = 6),
            candidate.copy(versionCode = 5),
            candidate.copy(packageName = "another.app"),
            candidate.copy(signers = emptySet()),
            candidate.copy(signers = setOf("other-certificate")),
        )) {
            assertThrows(UpdateFailure::class.java) { verifyApkIdentity(installed, invalid) }
        }
    }

    private fun release(tag: String): ReleaseMetadata {
        val name = "TrySomethingDifferent-$tag-debug.apk"
        val url = "https://github.com/xiaoyuan1021/try-something-different/releases/download/$tag/$name"
        return ReleaseMetadata(
            tag, " Added locations ", draft = false, prerelease = false,
            assets = listOf(ReleaseAsset(name, url, "sha256:" + "A".repeat(64), 1024, "uploaded")),
        )
    }

    private fun hash(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
