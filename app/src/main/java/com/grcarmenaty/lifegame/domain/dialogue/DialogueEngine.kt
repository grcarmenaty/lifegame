package com.grcarmenaty.lifegame.domain.dialogue

/**
 * The selector. Reads `DialogueState` (one batched read upstream) plus
 * `ConversationContext` and picks one eligible line.
 *
 * Order (v0.0.19):
 *   1. Life events and today-only essentials: something is happening
 *      *now* (a holiday, a new level, a return), so say that.
 *   2. Everything else rotates: least played, then least recent.
 *
 * The old order ranked recency, theme and priority above play count, so
 * a handful of lines won every tie forever and the rest never spoke.
 * CONTEXTUAL and FILLER compete together for the same reason.
 *
 * Pure CPU over an in-memory list — safe on the caller's dispatcher.
 */
class DialogueEngine(private val corpus: List<DialogueLine>) {

    private val byPool: Map<Pair<String, LineCategory>, List<DialogueLine>> by lazy {
        corpus.groupBy { it.archetype to it.category }
    }

    /** Line id → once-key, for the few lines that carry one. */
    private val onceKeys: Map<String, String> by lazy {
        corpus.mapNotNull { line -> line.onceKey?.let { line.id to it } }.toMap()
    }

    fun pickFor(
        category: LineCategory,
        surface: Surface,
        ctx: ConversationContext,
        state: DialogueState,
    ): DialogueLine? {
        val played = state.played
        val cooldowns = state.cooldownsFor(surface)

        val spentOnceKeys = played.mapNotNullTo(HashSet()) { onceKeys[it] }
        // A level skipped on the way up isn't "reached" on the way down.
        val topLevel = (4 downTo 1).firstOrNull { "level_$it" in spentOnceKeys } ?: 0
        for (level in 1..topLevel) spentOnceKeys += "level_$level"

        val pool = byPool[ctx.archetypeKey to category].orEmpty() +
            byPool["ANY" to category].orEmpty()
        return pool.asSequence()
            .filter { !it.deprecated }
            // Theme-tagged lines only fire for daemons with a matching
            // theme; untagged lines are the base corpus.
            .filter { it.theme == null || it.theme == ctx.theme }
            .filter { surfaceMatches(it.preferredSurface, surface) }
            .filter { it.requires.all(played::contains) }
            .filter { it.forbids.none(played::contains) }
            .filter { satisfiedAndPermitted(it, ctx) }
            .filter { line ->
                val once = onceKeys[line.id]
                if (once != null) once !in spentOnceKeys
                else line.rest.let { it == null || it.first !in cooldowns }
            }
            .minWithOrNull(
                compareBy<DialogueLine> { urgency(it) }
                    // For a moment, prefer the version about this
                    // daemon's own theme. Ordinary lines just rotate.
                    .thenBy { if (it.lifeEvent && it.theme == null) 1 else 0 }
                    .thenBy { state.playCounts[it.id] ?: 0 }
                    .thenBy { state.lastPlayedAt[it.id] ?: 0L }
                    .thenByDescending { it.priority }
                    // Stable shuffle, different for each daemon, so
                    // unplayed lines don't surface in file order.
                    .thenBy { (it.id.hashCode() * 31 + ctx.daemonId.hashCode()) * MIX }
            )
    }

    private fun urgency(line: DialogueLine): Int = when {
        line.lifeEvent -> 0
        line.tier == LineTier.ESSENTIAL -> 1
        else -> 2
    }

    private val byId: Map<String, DialogueLine> by lazy { corpus.associateBy { it.id } }

    fun lineById(id: String): DialogueLine? = byId[id]

    private fun surfaceMatches(pref: PreferredSurface, asking: Surface): Boolean = when (pref) {
        PreferredSurface.EITHER -> true
        PreferredSurface.INLINE -> asking == Surface.INLINE
        PreferredSurface.SCREEN -> asking == Surface.SCREEN
    }

    private fun satisfiedAndPermitted(line: DialogueLine, ctx: ConversationContext): Boolean {
        for (p in line.stateRequirements) {
            val whitelist = p.archetypeWhitelist
            if (whitelist != null && ctx.archetypeKey !in whitelist) return false
            if (!p.isSatisfied(ctx)) return false
        }
        return true
    }

    private companion object {
        /** Knuth's multiplicative hash: scatters near-identical ids. */
        const val MIX = -1640531535
    }
}
