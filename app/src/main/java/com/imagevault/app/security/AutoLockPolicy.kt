package com.imagevault.app.security

/** The one-minute background auto-lock rule, kept pure so it can be unit tested. */
object AutoLockPolicy {
    const val TIMEOUT_MS = 60_000L

    /**
     * @param backgroundedAtMs monotonic timestamp when the app went to the background, or null if it did not.
     * @param nowMs monotonic timestamp now (same clock as [backgroundedAtMs]).
     */
    fun shouldLock(
        backgroundedAtMs: Long?,
        nowMs: Long,
        timeoutMs: Long = TIMEOUT_MS
    ): Boolean = backgroundedAtMs != null && nowMs - backgroundedAtMs >= timeoutMs
}
