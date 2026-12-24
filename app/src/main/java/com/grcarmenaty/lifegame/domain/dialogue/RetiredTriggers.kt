package com.grcarmenaty.lifegame.domain.dialogue

/**
 * A trigger the app no longer has. Streaks, lapses, lost points and
 * reaching a numbered level are gone: closeness never drops, and coming
 * back after a while has its own scene. The names stay only because the
 * frozen themed files refer to them; `RetiredLines` drops those lines.
 */
object RetiredTrigger : Predicate {
    override fun isSatisfied(ctx: ConversationContext) = false
}

val Streak_3 = RetiredTrigger
val Streak_7 = RetiredTrigger
val Streak_14 = RetiredTrigger
val ForegroundFloor_3h = RetiredTrigger
val AfterLapse_1 = RetiredTrigger
val AfterLapse_3 = RetiredTrigger
val LevelExactly_0 = RetiredTrigger
val LevelExactly_1 = RetiredTrigger
val LevelExactly_2 = RetiredTrigger
val LevelExactly_3 = RetiredTrigger
val LevelExactly_4 = RetiredTrigger
val AttentionLost_3 = RetiredTrigger
val AttentionLost_10 = RetiredTrigger
val AttentionLostGentle_3 = RetiredTrigger
val AttentionLostGentle_10 = RetiredTrigger
