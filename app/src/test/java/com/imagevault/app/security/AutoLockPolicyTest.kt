package com.imagevault.app.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoLockPolicyTest {

    @Test
    fun neverLocksIfAppWasNotBackgrounded() {
        assertFalse(AutoLockPolicy.shouldLock(backgroundedAtMs = null, nowMs = 1_000_000L))
    }

    @Test
    fun doesNotLockBeforeSixtySeconds() {
        assertFalse(AutoLockPolicy.shouldLock(backgroundedAtMs = 1_000L, nowMs = 1_000L))
        assertFalse(AutoLockPolicy.shouldLock(backgroundedAtMs = 1_000L, nowMs = 60_999L))
    }

    @Test
    fun locksAtExactlySixtySeconds() {
        assertTrue(AutoLockPolicy.shouldLock(backgroundedAtMs = 1_000L, nowMs = 61_000L))
    }

    @Test
    fun locksAfterSixtySeconds() {
        assertTrue(AutoLockPolicy.shouldLock(backgroundedAtMs = 1_000L, nowMs = 600_000L))
    }
}
