package com.trysomethingdifferent.app.update

import java.io.IOException
import java.io.OutputStream
import java.net.SocketTimeoutException
import java.net.URI
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateSourcesTest {
    @Test
    fun mirrorRequestsUseTheFixedProjectEndpoints() {
        val update = exampleUpdate()
        assertEquals("$PUBLIC_RELEASE_MIRROR/$SIGNED_RELEASE_MANIFEST", mirrorManifestUrl().toString())
        assertEquals("$PUBLIC_RELEASE_MIRROR/${update.downloadUrl}", mirrorAssetUrl(update).toString())
        assertTrue(isMirrorReleaseEndpoint(mirrorManifestUrl()))
        assertTrue(isMirrorReleaseEndpoint(mirrorAssetUrl(update)))
        assertTrue(isProjectReleaseRedirect(update.downloadUrl))
        assertTrue(isProjectReleaseRedirect(URI("https://release-assets.githubusercontent.com/file?signature=test")))
        assertFalse(isProjectReleaseRedirect(URI("https://github.com/another/project/releases/latest")))
        for (unexpected in listOf(
            "https://another.example/$SIGNED_RELEASE_MANIFEST",
            "$PUBLIC_RELEASE_MIRROR/$SIGNED_RELEASE_MANIFEST?wrong=true",
            "$PUBLIC_RELEASE_MIRROR/$SIGNED_RELEASE_MANIFEST#fragment",
            "$PUBLIC_RELEASE_MIRROR/${SIGNED_RELEASE_MANIFEST.replace("/latest/", "/../latest/")}",
            "$PUBLIC_RELEASE_MIRROR/${SIGNED_RELEASE_MANIFEST.replace("/latest/", "/%2e%2e/latest/")}",
            "$PUBLIC_RELEASE_MIRROR/${SIGNED_RELEASE_MANIFEST.replace("xiaoyuan1021", "another-project")}",
        )) assertFalse(unexpected, isMirrorReleaseEndpoint(URI(unexpected)))
        assertThrows(UpdateFailure::class.java) {
            mirrorAssetUrl(update.copy(downloadUrl = URI("https://github.com/another/project/anything.apk")))
        }
    }

    @Test
    fun signedMirrorsMustProveTheExactPayloadWithTheInstalledKey() {
        val generator = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val installed = generator.generateKeyPair()
        val other = generator.generateKeyPair()
        val payload = "{\r\n  \"body\": \"周末发布\"\r\n}\n".toByteArray(Charsets.UTF_8)
        val encoder = Base64.getEncoder()
        val proof = Signature.getInstance("SHA256withRSA").run {
            initSign(installed.private)
            update(payload)
            encoder.encodeToString(sign())
        }
        val encoded = encoder.encodeToString(payload)
        assertArrayEquals(payload, verifySignedReleasePayload(encoded, proof, installed.public))
        assertThrows(UpdateFailure::class.java) {
            verifySignedReleasePayload(encoder.encodeToString(payload.copyOf(payload.size - 1)), proof, installed.public)
        }
        assertThrows(UpdateFailure::class.java) { verifySignedReleasePayload(encoded, proof, other.public) }
        assertThrows(UpdateFailure::class.java) { verifySignedReleasePayload(encoded, "%%%%", installed.public) }
        assertThrows(UpdateFailure::class.java) { verifySignedReleasePayload(encoded, "", installed.public) }
    }

    @Test
    fun automaticChecksFallBackAndManualChecksUseOnlyTheirSelectedSource() {
        val update = exampleUpdate()
        assertEquals(ReleaseCheck(update, DownloadSource.MIRROR), checkReleaseSources(
            UpdateLine.AUTOMATIC, { update }, { error("No GitHub request needed") },
        ))
        assertEquals(ReleaseCheck(update, DownloadSource.GITHUB), checkReleaseSources(
            UpdateLine.AUTOMATIC, { throw UpdateFailure("Invalid signature") }, { update },
        ))
        assertEquals(ReleaseCheck(update, DownloadSource.GITHUB), checkReleaseSources(
            UpdateLine.AUTOMATIC, { null }, { update },
        ))
        assertEquals(ReleaseCheck(null, DownloadSource.MIRROR), checkReleaseSources(
            UpdateLine.AUTOMATIC, { null }, { throw IOException("GitHub unavailable") },
        ))
        assertEquals(ReleaseCheck(update, DownloadSource.GITHUB), checkReleaseSources(
            UpdateLine.GITHUB, { error("Must skip the mirror") }, { update },
        ))
        assertThrows(UpdateFailure::class.java) {
            checkReleaseSources(UpdateLine.MIRROR, { throw UpdateFailure("Bad signature") }, { error("Must skip GitHub") })
        }
    }

    @Test
    fun automaticTransfersFallBackThenRetryGitHubOnceOnTimeout() {
        val calls = mutableListOf<Pair<DownloadSource, Int>>()
        var backoffs = 0
        val result = runBlocking {
            transferFromReleaseSources(UpdateLine.AUTOMATIC, DownloadSource.MIRROR, { backoffs++ }) { source, attempt ->
                calls += source to attempt
                if (source == DownloadSource.MIRROR) throw UpdateFailure("Mirror digest failed")
                if (attempt == 1) throw SocketTimeoutException()
                "APK"
            }
        }
        assertEquals("APK", result)
        assertEquals(1, backoffs)
        assertEquals(listOf(DownloadSource.MIRROR to 1, DownloadSource.GITHUB to 1, DownloadSource.GITHUB to 2), calls)
    }

    @Test
    fun manualMirrorRetriesTransientFailuresWithoutContactingGitHub() {
        val calls = mutableListOf<Pair<DownloadSource, Int>>()
        val result = runBlocking {
            transferFromReleaseSources(UpdateLine.MIRROR, DownloadSource.MIRROR, {}) { source, attempt ->
                calls += source to attempt
                if (attempt == 1) throw releaseDownloadFailure("APK", 503)
                source
            }
        }
        assertEquals(DownloadSource.MIRROR, result)
        assertEquals(listOf(DownloadSource.MIRROR to 1, DownloadSource.MIRROR to 2), calls)
    }

    @Test
    fun neverSendsAnUnsignedReleaseToTheMirrorOrRetriesGitHubIntegrityErrors() {
        val calls = mutableListOf<Pair<DownloadSource, Int>>()
        assertThrows(UpdateFailure::class.java) {
            runBlocking {
                transferFromReleaseSources<Unit>(UpdateLine.AUTOMATIC, DownloadSource.GITHUB, { error("No retry") }) { source, attempt ->
                    calls += source to attempt
                    throw UpdateFailure("Wrong digest")
                }
            }
        }
        assertEquals(listOf(DownloadSource.GITHUB to 1), calls)
    }

    @Test
    fun cancellationAndStorageErrorsDoNotTriggerNetworkFallback() {
        assertThrows(CancellationException::class.java) {
            runBlocking {
                transferFromReleaseSources<Unit>(UpdateLine.AUTOMATIC, DownloadSource.MIRROR, { error("No retry") }) { source, _ ->
                    assertEquals(DownloadSource.MIRROR, source)
                    throw CancellationException()
                }
            }
        }
        assertThrows(DownloadStorageFailure::class.java) {
            runBlocking {
                transferFromReleaseSources<Unit>(UpdateLine.AUTOMATIC, DownloadSource.MIRROR, { error("No retry") }) { source, _ ->
                    assertEquals(DownloadSource.MIRROR, source)
                    throw DownloadStorageFailure()
                }
            }
        }
    }

    @Test
    fun progressReportsAtMostEveryTwoHundredMillisecondsPlusCompletion() {
        var time = 0L
        val reports = mutableListOf<DownloadProgress>()
        val reporter = DownloadProgressReporter(DownloadSource.MIRROR, 1000, 1, { time }, reports::add)
        reporter.reportBytes(100)
        time = 199
        reporter.reportBytes(200)
        assertTrue(reports.isEmpty())
        time = 200
        reporter.reportBytes(250)
        assertEquals(25, reports.single().percent)
        assertEquals(0.25f, reports.single().fraction, 0.0001f)
        time = 399
        reporter.reportBytes(800)
        reporter.reportBytes(1000)
        reporter.reportBytes(1000)
        assertEquals(listOf(250L, 1000L), reports.map { it.bytes })
        assertEquals(100, reports.last().percent)
        assertTrue(reports.all { it.total == 1000L && it.stage == DownloadStage.DOWNLOADING })
    }

    @Test
    fun streamingReportsOnlyExactlyWrittenBytesAndSurfacesStorageFailure() {
        val payload = ByteArray(150_000) { (it % 7).toByte() }
        val digest = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }
        val written = mutableListOf<Long>()
        verifyBytes(payload.inputStream(), null, payload.size.toLong(), digest, onBytes = written::add)
        assertEquals(listOf(65_536L, 131_072L, 150_000L), written)

        val fullDisk = object : OutputStream() {
            override fun write(b: Int) = throw IOException("No space")
        }
        assertThrows(DownloadStorageFailure::class.java) {
            verifyBytes(payload.inputStream(), fullDisk, payload.size.toLong(), digest, onBytes = { error("No data written") })
        }
    }

    private fun exampleUpdate() = AppUpdate(
        tag = "v0.8.0",
        version = Version(0, 8, 0),
        notes = "",
        downloadUrl = URI("https://github.com/xiaoyuan1021/try-something-different/releases/download/v0.8.0/TrySomethingDifferent-v0.8.0.apk"),
        digest = "a".repeat(64),
        size = 1024,
    )
}
