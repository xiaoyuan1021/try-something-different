package com.trysomethingdifferent.app.update

import java.io.IOException
import java.io.ByteArrayOutputStream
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
import org.junit.Assert.assertNull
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
            "$PUBLIC_RELEASE_MIRROR/${SIGNED_RELEASE_MANIFEST.replace("update.signed.json", "update.json")}",
            "$PUBLIC_RELEASE_MIRROR/${exampleUpdate().downloadUrl.toString().replace(".apk", "-rename.apk")}",
            "$PUBLIC_RELEASE_MIRROR/${SIGNED_RELEASE_MANIFEST.replace("/latest/", "/../latest/")}",
            "$PUBLIC_RELEASE_MIRROR/${SIGNED_RELEASE_MANIFEST.replace("/latest/", "/%2e%2e/latest/")}",
            "$PUBLIC_RELEASE_MIRROR/${SIGNED_RELEASE_MANIFEST.replace("xiaoyuan1021", "another-project")}",
        )) assertFalse(unexpected, isMirrorReleaseEndpoint(URI(unexpected)))
        assertThrows(UpdateFailure::class.java) {
            mirrorAssetUrl(update.copy(downloadUrl = URI("https://github.com/another/project/anything.apk")))
        }
    }

    @Test
    fun mirrorCanFollowTheProjectsSignedReleaseAssetHop() {
        val query = "sp=r&sv=2018-11-09&sr=b&spr=https&se=2026-12-01T12%3A12%3A00Z" +
            "&rscd=attachment%3B+filename%3Dupdate.signed.json&rsct=application%2Foctet-stream" +
            "&skoid=ecd484ba-8fa2-41f2-a0f0-c74c7a86b19d&sktid=29a10932-3798-4599-9e92-467887081d62" +
            "&skt=2026-12-01T11%3A12%3A00Z&ske=2026-12-01T12%3A12%3A00Z&sks=b&skv=2018-11-09" +
            "&sig=abc%2Bdef%2Fghi%3D&jwt=abc.def.ghi&response-content-disposition=attachment%3B%20filename%3Dupdate.signed.json" +
            "&response-content-type=application%2Foctet-stream"
        val manifest = mirrorManifestUrl()
        val target = URI("$mirrorReleaseAsset?$query")
        assertTrue(isMirrorReleaseRedirect(manifest, target))
        assertTrue(isMirrorReleaseRedirect(manifest, URI("$mirrorReleaseAsset?rotating-key=new&sig=Another%3D")))
        assertTrue(isMirrorReleaseRedirect(mirrorAssetUrl(exampleUpdate()), URI("$mirrorReleaseAsset?sig=Another%3D")))
        assertFalse(isMirrorReleaseEndpoint(target))
        assertFalse(isMirrorReleaseRedirect(target, target))
        assertFalse(isMirrorReleaseRedirect(URI(SIGNED_RELEASE_MANIFEST), target))
    }

    @Test
    fun mirrorRejectsForeignOrNoncanonicalAssetRedirects() {
        val valid = "$mirrorReleaseAsset?sig=abc%2Bdef%3D"
        val manifest = mirrorManifestUrl()
        for (bad in listOf(
            valid.replace("1478008868", "1478008869"),
            valid.replace("1478008868", "%31478008868"),
            valid.replace("120df771-2c74-4101-9181-0249cd479a27", "not-a-uuid"),
            valid.replace("/120df771", "/./120df771"),
            valid.replace("/120df771", "/%2e/120df771"),
            valid.replace("/120df771", "/other/../120df771"),
            valid.replace("?sig", "/?sig"),
            valid.replace("gh-proxy.org", "gh-proxy.org.attacker.example"),
            valid.replace("gh-proxy.org", "attacker@gh-proxy.org"),
            valid.replace("gh-proxy.org", "gh-proxy.org:444"),
            valid.replace("release-assets.githubusercontent.com", "release-assets.githubusercontent.com.attacker.example"),
            valid.replace("release-assets.githubusercontent.com", "objects.githubusercontent.com"),
            valid.replace("/https://release-assets", "/http://release-assets"),
            valid.replaceFirst("https:", "http:"),
            valid.removePrefix("https:"),
            valid.removePrefix("$PUBLIC_RELEASE_MIRROR/"),
            "$valid#fragment",
        )) assertFalse(bad, isMirrorReleaseRedirect(manifest, URI(bad)))
    }

    @Test
    fun mirrorRejectsMissingMalformedOrSmuggledReleaseQueries() {
        for (suffix in listOf("", "?", "?sig", "?sig=", "?sig=%20", "?=abc", "?sig=x&", "?sig=x&sig=y",
            "?%73ig=abc", "?sig=abc%0d%0a", "?sig=a%26forward%3Dy", "?sig=x%3Fabc", "?sig=%250a",
            "?sig=x&url=https%3A%2F%2Fattacker.example", "?sig=${"a".repeat(8193)}",
        )) assertFalse(isMirrorReleaseRedirect(mirrorManifestUrl(), URI(mirrorReleaseAsset + suffix)))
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

    @Test
    fun rangeUsesAnExactSuffixButFallsBackToAWholeResponseWithoutAppending() {
        assertEquals(ApkDownloadWindow(60, 100), apkDownloadWindow(206, 60, 100, "bytes 60-99/100", 40, "identity"))
        assertEquals(ApkDownloadWindow(0, 100), apkDownloadWindow(200, 60, 100, null, 100, null))
        assertEquals(ApkDownloadWindow(0, 100), apkDownloadWindow(200, 0, 100, null, -1, null))
        for (range in listOf(null, "bytes 59-99/100", "bytes 60-98/100", "bytes 60-99/101", "bytes 60-99/*")) {
            assertThrows(UnexpectedDownloadRange::class.java) { apkDownloadWindow(206, 60, 100, range, -1, null) }
        }
        assertThrows(UnexpectedDownloadRange::class.java) { apkDownloadWindow(206, 60, 100, "bytes 60-99/100", 39, null) }
        assertThrows(UnexpectedDownloadRange::class.java) { apkDownloadWindow(200, 60, 100, null, 40, null) }
        assertThrows(UnexpectedDownloadRange::class.java) { apkDownloadWindow(206, 0, 100, "bytes 0-99/100", 100, null) }
        assertThrows(UnexpectedDownloadRange::class.java) { apkDownloadWindow(200, 0, 100, null, 100, "gzip") }
    }

    @Test
    fun invalidResumeRetriesExactlyOnceAsAWholeResponse() {
        val bytes = ByteArray(100) { it.toByte() }
        for (firstStatus in listOf(206, 416)) {
            val requests = mutableListOf<Long>()
            val disk = ByteArrayOutputStream().apply { write(bytes.copyOf(60)) }
            retryInvalidApkRange(60) { offset ->
                requests.add(offset)
                val window = if (offset > 0) {
                    apkDownloadWindow(firstStatus, offset, 100, "bytes 59-99/100", -1, null)
                } else {
                    apkDownloadWindow(200, 0, 100, null, 100, null)
                }
                if (window.offset == 0L) disk.reset()
                writeApkSegment(bytes.inputStream(), disk, window, {}, {})
            }
            assertEquals(listOf(60L, 0L), requests)
            assertArrayEquals(bytes, disk.toByteArray())
        }
    }

    @Test
    fun malformedWholeResponseAndCancellationDoNotRepeatTheRequest() {
        val requests = mutableListOf<Long>()
        assertThrows(UnexpectedDownloadRange::class.java) {
            retryInvalidApkRange(60) { offset ->
                requests.add(offset)
                throw UnexpectedDownloadRange()
            }
        }
        assertEquals(listOf(60L, 0L), requests)
        requests.clear()
        assertThrows(UnexpectedDownloadRange::class.java) {
            retryInvalidApkRange(0) { offset ->
                requests.add(offset)
                writeApkSegment(ByteArray(101).inputStream(), ByteArrayOutputStream(), ApkDownloadWindow(0, 100), {}, {})
            }
        }
        assertEquals(listOf(0L), requests)
        requests.clear()
        assertThrows(CancellationException::class.java) {
            retryInvalidApkRange(60) { offset ->
                requests.add(offset)
                throw CancellationException()
            }
        }
        assertEquals(listOf(60L), requests)
    }

    @Test
    fun interruptedBytesCanResumeAndTheDigestChecksTheEntireApk() {
        val bytes = ByteArray(100) { it.toByte() }
        val expected = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val disk = ByteArrayOutputStream()
        assertThrows(IncompleteUpdateDownload::class.java) {
            writeApkSegment(bytes.copyOf(61).inputStream(), disk, ApkDownloadWindow(0, 100), {}, {})
        }
        assertEquals(61, disk.size())
        val resumedAt = disk.size()
        val progress = mutableListOf<Long>()
        writeApkSegment(bytes.copyOfRange(resumedAt, bytes.size).inputStream(), disk,
            ApkDownloadWindow(resumedAt.toLong(), 100), progress::add) {}
        assertEquals(listOf(100L), progress)
        verifyBytes(disk.toByteArray().inputStream(), null, 100, expected)

        val alienPrefix = disk.toByteArray().apply { this[0] = 9 }
        assertThrows(UpdateFailure::class.java) { verifyBytes(alienPrefix.inputStream(), null, 100, expected) }
    }

    @Test
    fun automaticDownloadRestartsAnOfficialRangeWithAnInvalidMirrorPrefix() {
        val bytes = ByteArray(100) { it.toByte() }
        val expected = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val disk = ByteArrayOutputStream()
        val requests = mutableListOf<Pair<DownloadSource, Long>>()

        runBlocking {
            transferFromReleaseSources(UpdateLine.AUTOMATIC, DownloadSource.MIRROR, { error("No network retry needed") }) { source, _ ->
                if (source == DownloadSource.MIRROR) {
                    requests += source to 0L
                    val brokenPrefix = bytes.copyOf(61).apply { this[0] = -1 }
                    writeApkSegment(brokenPrefix.inputStream(), disk, ApkDownloadWindow(0, 100), {}, {})
                } else {
                    retryAfterResumedDigestMismatch(disk.size().toLong(), receive = { from ->
                        requests += source to from
                        val window = if (from > 0L) {
                            apkDownloadWindow(206, from, 100, "bytes 61-99/100", 39, "identity")
                        } else {
                            assertEquals(0, disk.size())
                            apkDownloadWindow(200, from, 100, null, 100, "identity")
                        }
                        writeApkSegment(bytes.copyOfRange(window.offset.toInt(), bytes.size).inputStream(), disk, window, {}, {})
                        window.offset > 0L
                    }, verify = {
                        try {
                            verifyBytes(disk.toByteArray().inputStream(), null, 100, expected)
                        } catch (failure: UpdateFailure) {
                            disk.reset()
                            throw failure
                        }
                    })
                }
            }
        }

        assertEquals(listOf(DownloadSource.MIRROR to 0L, DownloadSource.GITHUB to 61L, DownloadSource.GITHUB to 0L), requests)
        assertArrayEquals(bytes, disk.toByteArray())
    }

    @Test
    fun invalidCompletePartialFileRestartsWithoutFirstMakingARequest() {
        val bytes = byteArrayOf(1, 2, 3)
        val expected = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        var disk = byteArrayOf(9, 2, 3)
        val requests = mutableListOf<Long>()

        retryAfterResumedDigestMismatch(disk.size.toLong(), receive = { from ->
            if (from == bytes.size.toLong()) {
                true
            } else {
                requests += from
                assertEquals(0, disk.size)
                disk = bytes.copyOf()
                false
            }
        }, verify = {
            try {
                verifyBytes(disk.inputStream(), null, bytes.size.toLong(), expected)
            } catch (failure: UpdateFailure) {
                disk = byteArrayOf()
                throw failure
            }
        })

        assertEquals(listOf(0L), requests)
        assertArrayEquals(bytes, disk)
    }

    @Test
    fun aFreshResponseAndOtherVerificationFailuresDoNotRestartTheSameSource() {
        val requests = mutableListOf<Long>()
        assertThrows(ApkDigestMismatch::class.java) {
            retryAfterResumedDigestMismatch(61, receive = { from ->
                requests += from
                apkDownloadWindow(200, from, 100, null, 100, "identity").offset > 0L
            }, verify = { throw ApkDigestMismatch() })
        }
        assertEquals(listOf(61L), requests)

        for (failure in listOf(UpdateFailure("Wrong APK signer"), DownloadStorageFailure(), CancellationException())) {
            requests.clear()
            val result = runCatching {
                retryAfterResumedDigestMismatch(61, receive = { from ->
                    requests += from
                    true
                }, verify = { throw failure })
            }
            assertEquals(failure, result.exceptionOrNull())
            assertEquals(listOf(61L), requests)
        }

        requests.clear()
        assertThrows(ApkDigestMismatch::class.java) {
            retryAfterResumedDigestMismatch(61, receive = { from ->
                requests += from
                from > 0L
            }, verify = { throw ApkDigestMismatch() })
        }
        assertEquals(listOf(61L, 0L), requests)
    }

    @Test
    fun cancellationDuringAReadDoesNotWriteMoreBytes() {
        val disk = ByteArrayOutputStream()
        var checks = 0
        assertThrows(CancellationException::class.java) {
            writeApkSegment(ByteArray(100).inputStream(), disk, ApkDownloadWindow(0, 100), {}) {
                if (++checks == 2) throw CancellationException()
            }
        }
        assertEquals(0, disk.size())
    }

    @Test
    fun taskRecordsRestoreTheirTrustedReleaseAndCorrectLifecycleState() {
        val update = exampleUpdate().copy(notes = "修复更新\n继续下载 = 可用")
        val task = UpdateDownloadTask("a2f503a4-a43a-4319-b4ff-bc7558454220",
            ReleaseCheck(update, DownloadSource.MIRROR), UpdateLine.AUTOMATIC, UpdateDownloadState.DOWNLOADING)
        val restored = requireNotNull(restoreDownload(task.encode(), "0.7.0"))
        assertEquals(task, restored)
        assertEquals(UpdateDownloadState.QUEUED, restored.reconcileAfterRestore(0).phase)
        assertTrue(restored.acceptsTransfer(null))
        assertTrue(restored.acceptsTransfer(task.id))
        assertFalse(restored.acceptsTransfer("interrupted-older-attempt"))
        for (phase in listOf(UpdateDownloadState.PAUSED, UpdateDownloadState.FAILED)) {
            val waiting = task.copy(phase = phase, message = "连接中断")
            assertEquals(waiting, restoreDownload(waiting.encode(), "0.7.0")?.reconcileAfterRestore(0))
            assertFalse(waiting.acceptsTransfer(null))
        }
        val ready = task.copy(phase = UpdateDownloadState.READY)
        val restoredReady = requireNotNull(restoreDownload(ready.encode(), "0.7.0"))
        assertEquals(ready, restoredReady.reconcileAfterRestore(update.size))
        assertEquals(UpdateDownloadState.FAILED, restoredReady.reconcileAfterRestore(0).phase)
        assertNull(restoreDownload(task.encode(), "0.8.0"))
        assertNull(restoreDownload(task.copy(line = UpdateLine.GITHUB).encode(), "0.7.0"))
        assertNull(restoreDownload(task.encode().replace("github.com", "unexpected.test"), "0.7.0"))
        assertNull(restoreDownload(task.encode().replace(update.digest, "too-short"), "0.7.0"))
    }

    private val mirrorReleaseAsset = "$PUBLIC_RELEASE_MIRROR/https://release-assets.githubusercontent.com/" +
        "github-production-release-asset/1478008868/120df771-2c74-4101-9181-0249cd479a27"

    private fun exampleUpdate() = AppUpdate(
        tag = "v0.8.0",
        version = Version(0, 8, 0),
        notes = "",
        downloadUrl = URI("https://github.com/xiaoyuan1021/try-something-different/releases/download/v0.8.0/TrySomethingDifferent-v0.8.0.apk"),
        digest = "a".repeat(64),
        size = 1024,
    )
}
