package com.grcarmenaty.lifegame.domain.dialogue

/**
 * Atomic content unit. Inspired by Supergiant's Hades approach: a flat
 * predicate-gated pool, three-tier priority, implicit sequencing via
 * `requires`/`forbids` on lineIds, named cooldown groups. See the design
 * doc at `docs/design/dialogue-v0.0.6.md` for council history.
 *
 * Authoring rules enforced by `DialogueLintTest`:
 * - `id` is stable across releases (rename via deprecate-and-replace only).
 * - ESSENTIAL + lifeEvent must declare an explicit `preferredSurface`.
 * - INLINE-only lines may not carry `choices`.
 * - Any line with `AfterLapse(_)` in predicates must carry the
 *   `LAPSE_REACTIVE_COOLDOWN` group with `crossSurfaceCooldown = true`.
 */
data class DialogueLine(
    val id: String,
    val archetype: String,
    val text: String,
    val tier: LineTier,
    val category: LineCategory,
    val preferredSurface: PreferredSurface = PreferredSurface.EITHER,
    val priority: Int = 0,
    val lifeEvent: Boolean = false,
    val recencyKey: RecencyKey = RecencyKey.EVER,
    val requires: List<String> = emptyList(),
    val forbids: List<String> = emptyList(),
    val stateRequirements: List<Predicate> = emptyList(),
    val cooldownGroup: String? = null,
    /**
     * How long [cooldownGroup] rests, counted in days (~one pick a day
     * per category). Turned into a wall-clock expiry when played.
     */
    val cooldownPicks: Int? = null,
    val crossSurfaceCooldown: Boolean = false,
    val tellHint: TellStyle = TellStyle.NONE,
    val choices: List<DialogueChoice> = emptyList(),
    val deprecated: Boolean = false,
    val replacedBy: String? = null,
    /**
     * v0.0.12 themed dialogue: when non-null, this line only matches
     * daemons whose `theme` equals this value (see
     * [com.grcarmenaty.lifegame.domain.LifeTheme]). When null the
     * line is theme-agnostic and matches any daemon — used for the
     * baseline per-archetype corpus.
     */
    val theme: String? = null,
)

enum class LineTier { FILLER, CONTEXTUAL, ESSENTIAL }
enum class LineCategory { OPENER, COMPLETION, APOTHEOSIS, RESPONSE, NUDGE }
enum class PreferredSurface { EITHER, INLINE, SCREEN }
enum class TellStyle { NONE, ELLIPSIS, SNAP, FADE, PACE }

/**
 * Locked enum order. Ally round 4 caught that silent reorder would
 * invert the sort. [DialogueLineSortTest] asserts TODAY.ordinal <
 * EVER.ordinal etc.
 */
enum class RecencyKey { TODAY, THIS_WEEK, THIS_MONTH, EVER }

data class DialogueChoice(
    val text: String,
    val nextLineId: String?,
    val gates: List<Predicate> = emptyList(),
)

/**
 * Lines marking a moment that happens once per relationship: the first
 * meeting, reaching a level, the first closed major. All variants of the
 * same moment (base and themed) share a key, and the engine never picks
 * a second line for a key that has played. This is what makes them
 * unrepeatable, so they ignore [DialogueLine.cooldownGroup].
 */
val DialogueLine.onceKey: String?
    get() {
        if (!lifeEvent) return null
        for (p in stateRequirements) {
            when (p) {
                is FirstConversation -> return "first_conversation"
                is AtLevelExactly -> return "level_${p.n}"
                is MajorsClosedExactly -> return "first_closure"
                else -> Unit
            }
        }
        return null
    }

/**
 * What must rest after this line plays, and for how many days. Two kinds
 * of line get a rest whatever their file says, because each is
 * ESSENTIAL and would otherwise win every pick while its gate holds:
 * remarks on a lapse (once a week, so a hard stretch isn't met with the
 * same sentence every morning) and on a closed major (once per closing).
 */
internal val DialogueLine.rest: Pair<String, Int>?
    get() = when {
        stateRequirements.any { it is AfterLapse } -> LAPSE_REACTIVE_COOLDOWN to 7
        stateRequirements.any { it is AfterApotheosisWithin } -> "post_apotheosis" to 2
        else -> cooldownGroup?.let { it to (cooldownPicks ?: 8) }
    }

/** Shared cooldown group name — referenced by lint and engine. */
const val LAPSE_REACTIVE_COOLDOWN = "lapse_reactive_24h"
