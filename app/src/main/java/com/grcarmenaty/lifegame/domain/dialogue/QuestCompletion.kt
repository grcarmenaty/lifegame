package com.grcarmenaty.lifegame.domain.dialogue

import com.grcarmenaty.lifegame.domain.VoicePreset

/**
 * Composes a quest's completion line in the daemon's voice.
 *
 * Per the v0.0.14 council decision, per-archetype variety is realized by
 * **composition** rather than ~28k hand-written lines: each catalog
 * quest carries a quest-specific `fragment` (e.g. "the run is logged"),
 * and each archetype owns a small bank of voiced *frames* with a `{0}`
 * slot. The line shown on completion is `frame(fragment)`, and
 * repeatable minors rotate through the frames on successive completions
 * so the same act doesn't read identically every day.
 *
 * Custom (user-authored) quests have no fragment; they fall back to the
 * archetype's generic completion line so every completion still speaks
 * in voice.
 */
object QuestCompletion {

    /**
     * [isDaily] gates frames that promise "tomorrow"; [isTender] marks
     * quests about care, grief, rest or other people, where teasing or
     * drill-hall frames land badly.
     */
    fun minorLine(
        voice: VoicePreset,
        fragment: String?,
        rotation: Long,
        isDaily: Boolean = false,
        isTender: Boolean = false,
    ): String {
        if (fragment.isNullOrBlank()) {
            val plain = TENDER_PLAIN[voice].takeIf { isTender } ?: return voice.completion(rotation)
            return plain[floorMod(rotation, plain.size)]
        }
        val frames = minorFrames(voice, isDaily, isTender)
        return fill(frames[floorMod(rotation, frames.size)], fragment)
    }

    fun majorLine(
        voice: VoicePreset,
        fragment: String?,
        rotation: Long,
        isTender: Boolean = false,
    ): String? {
        if (fragment.isNullOrBlank()) return null
        val frames = TENDER_MAJOR_FRAMES[voice].takeIf { isTender } ?: MAJOR_FRAMES.getValue(voice)
        return fill(frames[floorMod(rotation, frames.size)], fragment)
    }

    internal fun minorFrames(voice: VoicePreset, isDaily: Boolean, isTender: Boolean): List<String> {
        val base = if (isTender) TENDER_FRAMES[voice] ?: MINOR_FRAMES.getValue(voice)
                   else MINOR_FRAMES.getValue(voice)
        return if (isDaily) base else base.filterNot { "tomorrow" in it.lowercase() }
    }

    /**
     * Catalog ids are `theme.major.r|o.minor`, so the id says what a
     * quest is about. A hand-written one takes after its daemon.
     */
    fun isTender(templateId: String?, daemonTheme: String? = null): Boolean =
        if (templateId != null) templateId.substringBefore('.') in TENDER_THEMES || templateId in TENDER_IDS
        else daemonTheme?.lowercase() in TENDER_THEMES

    /** Asking for help, filed under practical themes. */
    private val TENDER_IDS = setOf(
        "admin.appointments.o.therapy", "hydration.vitamins.o.deficiency", "finances.debt.o.advice",
    )

    private val TENDER_THEMES =
        setOf("recovery", "love", "family", "friendship", "boundaries", "gratitude", "meditation", "sleep", "nutrition")

    /**
     * Substitute the fragment into the frame's `{0}` slot, capitalizing
     * its first letter when the slot opens a sentence. Fragments are
     * authored lowercase ("the run is logged") so mid-sentence slots
     * read naturally; without this, sentence-start slots produced
     * lowercase sentence openers in every other snackbar.
     */
    internal fun fill(frame: String, fragment: String): String {
        val idx = frame.indexOf(SLOT)
        if (idx < 0) return frame
        val before = frame.substring(0, idx).trimEnd()
        val atSentenceStart = before.isEmpty() || before.last() in SENTENCE_ENDERS
        val piece =
            if (atSentenceStart) fragment.replaceFirstChar { it.uppercaseChar() }
            else fragment
        return frame.replaceFirst(SLOT, piece)
    }

    private const val SLOT = "{0}"
    private val SENTENCE_ENDERS = setOf('.', '!', '?', '…')

    private fun floorMod(x: Long, m: Int): Int = ((x % m + m) % m).toInt()

    internal val MINOR_FRAMES: Map<VoicePreset, List<String>> = mapOf(
        VoicePreset.ORACLE to listOf(
            "It is done. {0}, as I foresaw.",
            "{0}. The pattern holds.",
            "I saw this thread. {0}.",
            "{0} — one more step on the path I showed you.",
            "The vision narrows. {0}.",
            "{0}. You move as the omens said you would.",
        ),
        VoicePreset.DRILL_SERGEANT to listOf(
            "Done. {0}. Next.",
            "{0}. Logged. Move.",
            "Good. {0}. Don't stop.",
            "{0}. That's the standard. Again tomorrow.",
            "Acceptable. {0}.",
            "{0}. No excuses today. Noted.",
        ),
        VoicePreset.GENTLE_MENTOR to listOf(
            "Well done. {0}.",
            "{0} — that counts, you know.",
            "Lovely. {0}.",
            "{0}. Small steps, and you took one.",
            "There it is. {0}.",
            "{0}. Be a little proud of that.",
        ),
        VoicePreset.TRICKSTER to listOf(
            "Oh? {0}. Didn't think you had it in you.",
            "{0}. Bold.",
            "Well, well. {0}.",
            "{0}. Suspiciously competent of you.",
            "Look at that. {0}.",
            "{0}. I'll allow it.",
        ),
        VoicePreset.STOIC to listOf(
            "{0}. That is enough.",
            "It is handled. {0}.",
            "{0}. Nothing more was required.",
            "{0}. The deed, not the applause.",
            "Complete. {0}.",
            "{0}. As it should be.",
        ),
        VoicePreset.CHEERLEADER to listOf(
            "YES! {0}! Incredible!",
            "{0}! Look at you GO!",
            "Amazing — {0}!",
            "{0}! That's what I'm talking about!",
            "Woo! {0}!",
            "{0}! You're on FIRE!",
        ),
        VoicePreset.POET to listOf(
            "And so, {0} — the day softens.",
            "{0}, like a line finally scanning.",
            "Quietly, {0}.",
            "{0}. A small bell, rung.",
            "{0} — and the page turns.",
            "There: {0}, and the light shifts.",
        ),
        VoicePreset.THERAPIST to listOf(
            "Notice that: {0}.",
            "{0}. How does that sit with you?",
            "You followed through — {0}.",
            "{0}. That's worth pausing on.",
            "{0}. You showed up for yourself.",
            "{0}. Small, and real.",
        ),
        VoicePreset.COACH to listOf(
            "Rep logged. {0}.",
            "{0}. On schedule.",
            "Good work — {0}.",
            "{0}. Stack another tomorrow.",
            "{0}. That's the game plan.",
            "{0}. Clean execution.",
        ),
        VoicePreset.HERMIT to listOf(
            "{0}. Good.",
            "{0}.",
            "Noted. {0}.",
            "{0}. The work is small and good.",
            "{0}. Enough.",
            "{0}. I saw.",
        ),
    )

    /** Only the voices whose usual frames tease, push or shout. */
    internal val TENDER_FRAMES: Map<VoicePreset, List<String>> = mapOf(
        VoicePreset.DRILL_SERGEANT to listOf(
            "{0}. Good. At ease.",
            "Noted. {0}. That took some doing.",
            "{0}. I'm glad. Don't tell the others.",
            "{0}. That counts here. Always has.",
        ),
        VoicePreset.TRICKSTER to listOf(
            "{0}. No joke for this one. Just: good.",
            "Well. {0}. I'm a little moved. It'll pass.",
            "{0}. I saw that, and I liked it.",
            "{0}. I had a joke ready. I'm keeping it.",
        ),
        VoicePreset.COACH to listOf(
            "{0}. That matters as much as anything on the plan.",
            "Good. {0}. No clock on that one.",
            "{0}. That's the kind of play nobody sees and everybody needs.",
            "{0}. Quiet work. It counts.",
        ),
        VoicePreset.CHEERLEADER to listOf(
            "{0}. Quiet cheer from me. A big one, though.",
            "Oh, I love this. {0}.",
            "{0}! Softest confetti I've got.",
            "{0}. I'm so glad for you.",
        ),
    )

    /** For hand-written tender acts, which carry no fragment. */
    internal val TENDER_PLAIN: Map<VoicePreset, List<String>> = mapOf(
        VoicePreset.DRILL_SERGEANT to listOf("Good. At ease.", "That counts here. Always has.", "Noted, and I'm glad."),
        VoicePreset.TRICKSTER to listOf("No joke for this one. Just: good.", "I saw that, and I liked it.", "Well. I'm a little moved. It'll pass."),
        VoicePreset.COACH to listOf("Good. No clock on that one.", "Quiet work. It counts.", "That matters as much as anything on the plan."),
        VoicePreset.CHEERLEADER to listOf("Softest confetti I've got.", "Oh, I love this.", "Quiet cheer from me. A big one, though."),
    )

    internal val TENDER_MAJOR_FRAMES: Map<VoicePreset, List<String>> = mapOf(
        VoicePreset.DRILL_SERGEANT to listOf(
            "{0}. I've seen medals given for less.",
            "{0}. Stand easy. I mean that kindly.",
            "That one mattered. {0}.",
        ),
        VoicePreset.TRICKSTER to listOf(
            "{0}. I've got nothing clever. I'm just glad.",
            "No trick here. {0}. Well done, you.",
            "{0}. I'm hanging up the mask for one minute. There.",
        ),
        VoicePreset.COACH to listOf(
            "{0}. No scoreboard for that one, and it's the one I'll remember.",
            "{0}. Take your time walking off the pitch.",
            "That's the real work. {0}.",
        ),
        VoicePreset.CHEERLEADER to listOf(
            "{0}. I'm so proud I went quiet.",
            "Oh, look what you did. {0}.",
            "{0}! Come here. Biggest, gentlest hug.",
        ),
    )

    internal val MAJOR_FRAMES: Map<VoicePreset, List<String>> = mapOf(
        VoicePreset.ORACLE to listOf(
            "The prophecy closes. {0}, and a door opens.",
            "{0}. What was foretold is now behind you.",
            "I named this end before you began. {0}.",
            "{0} — the path bends upward from here.",
        ),
        VoicePreset.DRILL_SERGEANT to listOf(
            "Mission complete. {0}. Outstanding.",
            "{0}. You held the line. Dismissed.",
            "That's how it's done. {0}.",
            "{0}. Earned, not given.",
        ),
        VoicePreset.GENTLE_MENTOR to listOf(
            "Look how far you came. {0}.",
            "{0}. I'm so glad you stayed with it.",
            "You did the whole thing. {0}.",
            "{0} — that was never small.",
        ),
        VoicePreset.TRICKSTER to listOf(
            "Ha! {0}. You actually finished. Shocking.",
            "{0}. Fine, fine — I'm impressed.",
            "You pulled it off. {0}. Sneaky.",
            "{0}. Colour me surprised.",
        ),
        VoicePreset.STOIC to listOf(
            "{0}. The work was the reward.",
            "It is finished. {0}.",
            "{0}. You acted; the rest is noise.",
            "{0}. Carry it lightly.",
        ),
        VoicePreset.CHEERLEADER to listOf(
            "HUGE! {0}! I'm so proud!",
            "{0}! You absolute legend!",
            "You DID it — {0}!",
            "{0}! Confetti, immediately!",
        ),
        VoicePreset.POET to listOf(
            "{0}. The whole stanza, complete.",
            "And it closes — {0} — like dusk.",
            "{0}. You wrote yourself an ending.",
            "{0}, and the book leans shut.",
        ),
        VoicePreset.THERAPIST to listOf(
            "{0}. Take a moment with that.",
            "You completed it — {0}. What changed?",
            "{0}. That took something. Honour it.",
            "{0}. You kept a promise to yourself.",
        ),
        VoicePreset.COACH to listOf(
            "Game won. {0}. Great campaign.",
            "{0}. You ran the whole play.",
            "That's the win — {0}.",
            "{0}. Championship habits.",
        ),
        VoicePreset.HERMIT to listOf(
            "{0}. A long thing, finished.",
            "{0}. Quietly done.",
            "{0}. That was worth the silence.",
            "{0}. Rest now.",
        ),
    )
}
