package io.libreware.plainfastingtimer.data

data class Fast(
    val id: String,
    val start: Long,
    val end: Long? = null,
    val goalMinutes: Int = Plans.DEFAULT_GOAL_MINUTES,
) {
    val isActive: Boolean get() = end == null
    val goalMillis: Long get() = goalMinutes * MINUTE
    val goalAt: Long get() = start + goalMillis

    fun duration(now: Long): Long = ((end ?: now) - start).coerceAtLeast(0)
    fun reachedGoal(now: Long): Boolean = duration(now) >= goalMillis
    fun progress(now: Long): Float = if (goalMillis <= 0) 1f else duration(now).toFloat() / goalMillis

    companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val DAY = 24 * HOUR
    }
}

enum class FastError { EndBeforeStart, InFuture, Overlaps, TooLong }

object FastRules {
    const val MAX_DURATION = 7 * Fast.DAY

    fun validate(candidate: Fast, others: List<Fast>, now: Long): FastError? {
        val end = candidate.end
        if (candidate.start > now || (end != null && end > now)) return FastError.InFuture
        if (end != null && end <= candidate.start) return FastError.EndBeforeStart
        if (candidate.duration(now) > MAX_DURATION) return FastError.TooLong
        val candidateEnd = end ?: Long.MAX_VALUE
        val overlaps = others.any { other ->
            other.id != candidate.id && other.start < candidateEnd && candidate.start < (other.end ?: Long.MAX_VALUE)
        }
        return if (overlaps) FastError.Overlaps else null
    }
}

data class FastStats(
    val completed: Int,
    val averageRecent: Long?,
    val longest: Long?,
    val goalsMet: Int,
)

object FastHistory {
    const val RECENT = 7

    fun completed(fasts: List<Fast>): List<Fast> = fasts.filter { !it.isActive }.sortedByDescending { it.start }

    fun active(fasts: List<Fast>): Fast? = fasts.firstOrNull { it.isActive }

    fun recent(fasts: List<Fast>, count: Int = RECENT): List<Fast> = completed(fasts).take(count).reversed()

    fun stats(fasts: List<Fast>): FastStats {
        val done = completed(fasts)
        val recent = done.take(RECENT)
        return FastStats(
            completed = done.size,
            averageRecent = if (recent.isEmpty()) null else recent.sumOf { it.duration(0) } / recent.size,
            longest = done.maxOfOrNull { it.duration(0) },
            goalsMet = done.count { it.reachedGoal(0) },
        )
    }

    fun lastEnd(fasts: List<Fast>): Long? = completed(fasts).firstOrNull()?.end
}
