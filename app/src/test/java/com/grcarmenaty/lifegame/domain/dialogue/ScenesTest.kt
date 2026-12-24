package com.grcarmenaty.lifegame.domain.dialogue

import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.domain.dialogue.Scenes.Part
import com.grcarmenaty.lifegame.domain.dialogue.Scenes.Scene
import com.grcarmenaty.lifegame.domain.dialogue.Scenes.Situation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenesTest {

    private fun each(check: (String, Scene) -> Unit) {
        val voices = VoicePreset.entries
        for (i in voices.indices) for (j in i until voices.size) {
            Scenes.between(voices[i], voices[j]).forEachIndexed { n, scene -> check("${voices[i]}+${voices[j]}#$n", scene) }
        }
    }

    private fun Scene.lines(): List<String> = turns.map { it.text } + you.flatMap { listOf(it.say, it.reply) }

    @Test fun every_pair_can_talk_about_any_week() {
        val voices = VoicePreset.entries
        for (i in voices.indices) for (j in i until voices.size) {
            val covered = Scenes.between(voices[i], voices[j]).map { it.situation }.toSet()
            // Alike, the one with company is always A.
            val needed = if (i == j) Situation.entries - Situation.ONLY_B else Situation.entries
            assertTrue("${voices[i]}+${voices[j]} lacks ${needed - covered}", covered.containsAll(needed))
        }
    }

    @Test fun both_take_part_and_the_user_gets_a_word_in() = each { where, scene ->
        assertTrue(where, scene.turns.size >= 5)
        for (part in Part.entries) assertTrue("$where: $part barely speaks", scene.turns.count { it.by == part } >= 2)
        assertEquals(where, 2, scene.you.size)
    }

    @Test fun titles_appear_only_where_something_was_done() = each { where, scene ->
        for (line in scene.lines()) {
            val used = Regex("\\{(\\w+)\\}").findAll(line).map { it.groupValues[1] }.toSet()
            val known = setOf("a", "b") +
                (if (scene.situation in listOf(Situation.BOTH, Situation.ONLY_A)) setOf("actA") else emptySet()) +
                (if (scene.situation in listOf(Situation.BOTH, Situation.ONLY_B)) setOf("actB") else emptySet())
            assertTrue("$where uses $used: $line", known.containsAll(used))
            for (act in listOf("actA", "actB")) if (act in used) assertTrue("$where unquoted: $line", Regex("“[^”]*\\{$act\\}[^”]*”").containsMatchIn(line))
        }
        assertTrue("$where drops titles all over", scene.lines().sumOf { Regex("\\{act").findAll(it).count() } <= 1)
    }

    @Test fun nothing_shames() = each { where, scene ->
        val banned = Regex("\\b(lazy|you failed|guilty|streaks?|disappointed|be honest with (me|us|yourself))\\b", RegexOption.IGNORE_CASE)
        scene.lines().forEach { assertTrue("$where: $it", !banned.containsMatchIn(it)) }
    }
}
