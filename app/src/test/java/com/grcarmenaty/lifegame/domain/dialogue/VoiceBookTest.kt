package com.grcarmenaty.lifegame.domain.dialogue

import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook.Slot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceBookTest {

    private fun each(check: (VoicePreset, Slot, String) -> Unit) {
        for (voice in VoicePreset.entries) for (slot in Slot.entries) {
            VoiceBook.lines(voice, slot).forEach { check(voice, slot, it) }
        }
    }

    @Test fun every_voice_fills_every_slot() {
        for (voice in VoicePreset.entries) for (slot in Slot.entries) {
            assertTrue("$voice $slot", VoiceBook.lines(voice, slot).isNotEmpty())
        }
    }

    @Test fun lines_use_only_what_the_moment_provides() = each { voice, slot, line ->
        val used = Regex("\\{(\\w+)\\}").findAll(line).map { it.groupValues[1] }.toSet()
        assertTrue("$voice $slot uses $used: $line", used.all { it in slot.placeholders })
        for (title in listOf("act", "pact", "boon")) {
            if (title in used) assertTrue("unquoted title: $line", "“{$title}”" in line)
        }
    }

    /** A question without its subject, or a memory of nothing, would confuse. */
    @Test fun lines_name_what_they_are_about() = each { voice, slot, line ->
        val needed = when (slot) {
            Slot.STILL_BELONGS, Slot.RECALL_FIRST, Slot.COUNCIL_SELF -> listOf("act")
            Slot.RECALL_ACT -> listOf("act", "when")
            Slot.PACT_READY, Slot.RECALL_PACT -> listOf("pact")
            Slot.WISH_EARNED, Slot.CLAIM, Slot.BOON_ASK, Slot.RECALL_BOON -> listOf("boon")
            Slot.RECALL_DAYS, Slot.RETURN_DISTANT -> listOf("days")
            Slot.COUNCIL_OTHER -> listOf("other", "act")
            Slot.GOSSIP, Slot.COUNCIL_YIELD -> listOf("other")
            else -> emptyList()
        }
        needed.forEach { assertTrue("$voice $slot lacks {$it}: $line", "{$it}" in line) }
    }

    /** Stage lines are true for every rhythm, so they count nothing. */
    @Test fun stage_lines_claim_no_numbers() = each { voice, slot, line ->
        if (slot.name.startsWith("STAGE_")) assertTrue(
            "$voice: $line",
            Regex("\\b(three|twelve|thirty|sixty|four|month|weeks?|\\d+) (days?|pacts|months?)?", RegexOption.IGNORE_CASE)
                .findAll(line).none { it.groupValues[2].isNotEmpty() },
        )
    }

    @Test fun nothing_shames() = each { voice, slot, line ->
        val banned = Regex("\\b(excuses?|lazy|you failed|failure|guilty|streak|points|disappointed|be honest)\\b", RegexOption.IGNORE_CASE)
        assertTrue("$voice $slot: $line", !banned.containsMatchIn(line))
    }

    @Test fun placeholders_are_filled_and_choice_is_stable() {
        val line = VoiceBook.say(VoicePreset.HERMIT, Slot.STILL_BELONGS, -7, "act" to " Call mum ")
        assertTrue("“Call mum”" in line)
        assertEquals(line, VoiceBook.say(VoicePreset.HERMIT, Slot.STILL_BELONGS, -7, "act" to "Call mum"))
    }
}
