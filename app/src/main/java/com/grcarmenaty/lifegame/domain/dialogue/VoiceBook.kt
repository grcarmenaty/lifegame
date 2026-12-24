package com.grcarmenaty.lifegame.domain.dialogue

import com.grcarmenaty.lifegame.domain.VoicePreset
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * What each voice says at the moments the app itself creates: answers in
 * a negotiation, audiences, boons, councils. One JSON file per voice
 * under `resources/voices/en/`, so writing can be edited or translated
 * without touching code.
 *
 * `VoiceBookTest` checks that every voice fills every slot and uses only
 * the placeholders that slot provides.
 */
object VoiceBook {

    /** [placeholders] are what the caller supplies and lines may use. */
    enum class Slot(val key: String, vararg val placeholders: String) {
        SMALLER("smaller", "act"), NOT_TODAY("notToday", "act"),
        STILL_BELONGS("stillBelongs", "act"), ALL_LET_GO("allLetGo"),
        PACT_READY("pactReady", "pact"), AUDIENCE_QUESTION("audienceQuestion"),
        RENEW("renew"), DEEPEN("deepen"), BEGIN("begin"), REST("rest"),
        WISH_EARNED("wishEarned", "boon"), CLAIM("claim", "boon"),
        BOON_ASK("boonAsk", "boon"), BOON_GOOD("boonGood"),
        BOON_NOT_YET("boonNotYet"), BOON_MEH("boonMeh"),
        STAGE_ACQUAINTANCE("stageAcquaintance"), STAGE_CONFIDANT("stageConfidant"),
        STAGE_COMPANION("stageCompanion"), STAGE_KIN("stageKin"),
        ADMIT_CONFIDANT("admitConfidant"), ADMIT_COMPANION("admitCompanion"), SECRET("secret"),
        RECALL_ACT("recallAct", "act", "when"), RECALL_FIRST("recallFirst", "act"),
        RECALL_PACT("recallPact", "pact"), RECALL_BOON("recallBoon", "boon"),
        RECALL_DAYS("recallDays", "days"), GOSSIP("gossip", "other"),
        RETURN_QUIET("returnQuiet", "days"), RETURN_DISTANT("returnDistant", "days"),
        RETURN_PICK_UP("returnPickUp"), RETURN_SMALLER("returnSmaller"),
        RETURN_REST("returnRest"), RESUME("resume"),
        COUNCIL_SELF("councilSelf", "act"), COUNCIL_QUIET("councilQuiet"),
        COUNCIL_OTHER("councilOther", "other", "act"), COUNCIL_LEAD("councilLead"),
        COUNCIL_YIELD("councilYield", "other"),
        LETTER("letter"), FAREWELL("farewell"), CALL_BACK("callBack"), NUDGE("nudge"),
    }

    private val books = java.util.concurrent.ConcurrentHashMap<VoicePreset, Map<String, List<String>>>()

    fun lines(voice: VoicePreset, slot: Slot): List<String> =
        books.getOrPut(voice) { load(voice) }.getValue(slot.key)

    /**
     * One line for the moment. [seed] picks which, so the same moment
     * redrawn says the same thing; vary it between moments.
     */
    fun say(voice: VoicePreset, slot: Slot, seed: Long, vararg values: Pair<String, String>): String {
        val options = lines(voice, slot)
        val line = options[Math.floorMod(seed, options.size.toLong()).toInt()]
        return values.fold(line) { text, (key, value) -> text.replace("{$key}", value.trim()) }
    }

    private fun load(voice: VoicePreset): Map<String, List<String>> {
        val path = "/voices/en/${voice.name.lowercase()}.json"
        val text = checkNotNull(VoiceBook::class.java.getResourceAsStream(path)) { "missing $path" }
            .bufferedReader().use { it.readText() }
        return Json.parseToJsonElement(text).jsonObject.getValue("moments").jsonObject
            .mapValues { (_, lines) -> lines.jsonArray.map { it.jsonPrimitive.content } }
    }
}
