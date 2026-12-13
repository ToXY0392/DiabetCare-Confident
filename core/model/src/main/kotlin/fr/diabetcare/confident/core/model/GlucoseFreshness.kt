package fr.diabetcare.confident.core.model

/** Single staleness rule shared by Dexcom fetch, watch cache, tile, complication and watch app. */
object GlucoseFreshness {
    /** Readings arrive every 5 min: stale once about two readings are missing. */
    const val STALE_AFTER_MS = 15 * 60_000L

    /** Clock drift tolerated between sensor, phone and watch before a reading counts as dated in the future. */
    const val MAX_FUTURE_SKEW_MS = 2 * 60_000L

    /** Too old, missing, or dated in the future: never shown as current. */
    fun isStale(timestampEpochMs: Long, nowEpochMs: Long): Boolean =
        timestampEpochMs <= 0L ||
            nowEpochMs - timestampEpochMs > STALE_AFTER_MS ||
            isInFuture(timestampEpochMs, nowEpochMs)

    fun isInFuture(timestampEpochMs: Long, nowEpochMs: Long): Boolean =
        timestampEpochMs - nowEpochMs > MAX_FUTURE_SKEW_MS

    /**
     * True when [candidateEpochMs] is older than the reading already kept, so it must not replace it.
     * A kept reading dated in the future (clock set back since) never blocks the next ones.
     */
    fun isOutdated(candidateEpochMs: Long, previousEpochMs: Long, nowEpochMs: Long): Boolean =
        previousEpochMs > 0L &&
            candidateEpochMs < previousEpochMs &&
            !isInFuture(previousEpochMs, nowEpochMs)
}
