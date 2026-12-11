package com.example.medclock.support

import org.junit.Assert.*
import org.junit.Test

class GuideLinkTest {
    @Test fun invalidLinkNeverAttemptsNetworkOrLaunch() {
        assertEquals(GuideLink.Result.NOT_CONFIGURED,
            GuideLink.open("javascript:alert(1)", { error("Unexpected network check") }, { error("Unexpected launch") }))
    }

    @Test fun offlineDoesNotAttemptLaunch() {
        assertEquals(GuideLink.Result.OFFLINE,
            GuideLink.open("https://example.com/guide", { false }, { error("Unexpected launch") }))
    }

    @Test fun launchIsTrimmedAndReportedAccurately() {
        var opened = ""
        assertEquals(GuideLink.Result.OPENED,
            GuideLink.open(" https://example.com/guide ", { true }, { opened = it; true }))
        assertEquals("https://example.com/guide", opened)
        assertEquals(GuideLink.Result.CANNOT_OPEN,
            GuideLink.open(opened, { true }, { false }))
    }

    @Test fun rejectedLaunchAndNetworkPermissionShowFailureInsteadOfCrashing() {
        assertEquals(GuideLink.Result.CANNOT_OPEN,
            GuideLink.open("https://example.com/guide", { true }, { throw IllegalStateException("No handler") }))
        assertEquals(GuideLink.Result.CANNOT_OPEN,
            GuideLink.open("https://example.com/guide", { throw SecurityException("Denied") }, { true }))
    }
}
