package com.trysomethingdifferent.app.update

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadSizeTest {
    @Test fun earlyProgressDoesNotRoundToZeroMegabytes() {
        assertEquals("0 B", downloadSize(0))
        assertEquals("999 B", downloadSize(999))
        assertEquals("1.0 KB", downloadSize(1_000))
        assertEquals("65.5 KB", downloadSize(65_536))
    }

    @Test fun updateOfferAndProgressUseTheSamePrecision() {
        assertEquals("1.0 MB", downloadSize(1_000_000))
        assertEquals("35.9 MB", downloadSize(35_926_805))
    }
}
