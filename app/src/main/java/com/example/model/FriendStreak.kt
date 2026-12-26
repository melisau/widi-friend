package com.example.model

/**
 * How many days in a row two friends have met. A day counts as soon as one of them visited the other.
 * The day that is running can still be won, so yesterday's streak lives on until midnight.
 */
data class FriendStreak(val days: Int, val metToday: Boolean) {
    /** It ends tonight if nobody comes by; one day is not much to lose. */
    val isAtRisk: Boolean get() = days >= 2 && !metToday

    companion object {
        /** By uid of the friend; [today] and [dayOf] as in [dayNumber]. */
        fun of(
            visits: List<PetInteraction>,
            ownUid: String,
            today: Long,
            dayOf: (PetInteraction) -> Long
        ): Map<String, FriendStreak> = visits
            .groupBy({ if (it.senderUid == ownUid) it.recipientUid else it.senderUid }, dayOf)
            .mapNotNull { (uid, met) -> current(met.toSet(), today)?.let { uid to it } }
            .toMap()

        private fun current(met: Set<Long>, today: Long): FriendStreak? {
            val metToday = today in met
            val last = if (metToday) today else today - 1
            val days = generateSequence(last) { it - 1 }.takeWhile { it in met }.count()
            return if (days == 0) null else FriendStreak(days, metToday)
        }
    }
}
