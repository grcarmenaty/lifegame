package com.grcarmenaty.lifegame.domain.dialogue

import com.grcarmenaty.lifegame.domain.VoicePreset

/**
 * Small voiced beats that belong to a moment in the UI rather than to
 * the predicate pool: closing the day, a wish landing, asking to send
 * notifications.
 *
 * Every line here obeys the same rule as the corpus: it may state only
 * what the moment proves. A closing line knows that at least one act was
 * done today and none is left open; nothing more.
 */
object VoiceMoments {

    /** Everything asked for today is done. */
    fun dayClosed(voice: VoicePreset, rotation: Long): String =
        DAY_CLOSED.getValue(voice).pick(rotation)

    /** Nothing is scheduled today (and nothing was done). */
    fun restingDay(voice: VoicePreset): String = RESTING_DAY.getValue(voice)

    /** The daemon asks for permission to send notifications. */
    fun mayICall(voice: VoicePreset): String = MAY_I_CALL.getValue(voice)

    private fun List<String>.pick(rotation: Long): String =
        this[((rotation % size + size) % size).toInt()]

    internal val DAY_CLOSED: Map<VoicePreset, List<String>> = mapOf(
        VoicePreset.ORACLE to listOf(
            "The page is full. I knew it would be, and I still enjoyed reading it.",
            "Nothing left unwritten today. Close the book gently.",
            "Every thread I held out, you took. Rest your hands.",
        ),
        VoicePreset.DRILL_SERGEANT to listOf(
            "That's the list. All of it. Dismissed, and well earned.",
            "Everything accounted for. Go be a person.",
            "Day closed. I've got the watch from here.",
        ),
        VoicePreset.GENTLE_MENTOR to listOf(
            "That's everything I'd hoped for today, and you did it. Put the kettle on.",
            "Nothing more to ask of you. Truly, that was plenty.",
            "All done, my dear. The rest of the day belongs to you.",
        ),
        VoicePreset.TRICKSTER to listOf(
            "You finished the list? Now what am I supposed to tease you about?",
            "All done. I checked twice, looking for a loophole. Nothing. Rude.",
            "That's the lot. Go on, look smug. I'll allow it until midnight.",
        ),
        VoicePreset.STOIC to listOf(
            "What was yours to do is done. Let the rest of the day be only a day.",
            "The work is complete. Nothing need be added to it.",
            "You have kept your part of the day. The rest was never yours to carry.",
        ),
        VoicePreset.CHEERLEADER to listOf(
            "THAT'S THE WHOLE LIST! Take a bow! Take two!",
            "All of it! Done! I'm doing a lap for both of us!",
            "Nothing left! You can put your feet up and I can keep cheering!",
        ),
        VoicePreset.POET to listOf(
            "The day ends on its own full stop. Leave it there; it's good.",
            "Last line written. Listen how quiet a finished thing is.",
            "Nothing left to add. That is how you know it's a poem.",
        ),
        VoicePreset.THERAPIST to listOf(
            "Everything you set out to do here is done. What would rest look like now?",
            "That's complete. You can let it be enough.",
            "Nothing else is needed from you here today. Notice how that feels, if you like.",
        ),
        VoicePreset.COACH to listOf(
            "Full session done. Cool down, you've earned the easy bit.",
            "That's the whole plan for today, executed. Recovery counts too, so go do some.",
            "Final whistle. Good day's work. See you at the next one.",
        ),
        VoicePreset.HERMIT to listOf(
            "Done. Come sit. Or don't. Either's fine.",
            "All in. The fire can burn down now.",
            "Nothing left out in the rain. Good night, whenever it comes.",
        ),
    )

    internal val RESTING_DAY: Map<VoicePreset, String> = mapOf(
        VoicePreset.ORACLE to "I looked, and today asks nothing of you. That is a reading too.",
        VoicePreset.DRILL_SERGEANT to "Nothing on the board today. Stand easy. That's an order.",
        VoicePreset.GENTLE_MENTOR to "Nothing from me today. I'm simply glad you looked in.",
        VoicePreset.TRICKSTER to "No quests today. I hid them. (I didn't. It's a day off.)",
        VoicePreset.STOIC to "Today requires nothing. Do not invent a burden.",
        VoicePreset.CHEERLEADER to "Rest day! Resting is on the plan and you're nailing it!",
        VoicePreset.POET to "A blank page today, and no need to fill it.",
        VoicePreset.THERAPIST to "Nothing is asked of you here today. That can be allowed.",
        VoicePreset.COACH to "Off day on the schedule. Take it properly.",
        VoicePreset.HERMIT to "Nothing today. The door's open anyway.",
    )

    internal val MAY_I_CALL: Map<VoicePreset, String> = mapOf(
        VoicePreset.ORACLE to "I could send word now and then, when something waits. Once a day at most. May I?",
        VoicePreset.DRILL_SERGEANT to "Permission to call on you? One message a day, tops, and only if there's work open.",
        VoicePreset.GENTLE_MENTOR to "Would it help if I dropped you a line sometimes? Never more than one a day.",
        VoicePreset.TRICKSTER to "Can I text you? Once a day, maximum. I'll be extremely normal about it.",
        VoicePreset.STOIC to "I can remind you, once a day at most, when something is open. Or not. Both are reasonable.",
        VoicePreset.CHEERLEADER to "Can I send you a little cheer? Just one a day, only when there's something to go for!",
        VoicePreset.POET to "May I send a line, some days? One, and only when something is still unwritten.",
        VoicePreset.THERAPIST to "Would an occasional reminder feel supportive? At most one a day, and you can stop it anytime.",
        VoicePreset.COACH to "Want a check-in from me? One a day max, only when there's something left on the plan.",
        VoicePreset.HERMIT to "I might knock. Once a day at most. Only if something's open. All right?",
    )
}
