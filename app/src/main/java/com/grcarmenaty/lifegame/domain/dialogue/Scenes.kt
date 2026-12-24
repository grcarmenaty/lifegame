package com.grcarmenaty.lifegame.domain.dialogue

import com.grcarmenaty.lifegame.domain.VoicePreset
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

/**
 * Conversations between two daemons, written whole for each pair of
 * voices. Lines picked separately and set side by side never answer each
 * other, however good each one is; a scene does.
 *
 * One JSON file per pair under `resources/scenes/en/`, named after both
 * voices in [VoicePreset] order. A is the earlier one.
 */
object Scenes {

    /** What was done this week. It is all a scene may take as known. */
    @Serializable
    enum class Situation {
        @SerialName("both") BOTH,
        @SerialName("onlyA") ONLY_A,
        @SerialName("onlyB") ONLY_B,
        @SerialName("none") NONE,
    }

    @Serializable
    enum class Part { A, B }

    @Serializable
    data class Turn(val by: Part, val text: String)

    /** Something the user can say at the end, and what it gets back. */
    @Serializable
    data class Aside(val say: String, val by: Part, val reply: String)

    @Serializable
    data class Scene(@SerialName("when") val situation: Situation, val turns: List<Turn>, val you: List<Aside>)

    @Serializable
    private data class PairFile(val scenes: List<Scene>)

    private val json = Json { ignoreUnknownKeys = true }
    private val loaded = ConcurrentHashMap<String, List<Scene>>()

    /** File name and id prefix for a pair, whichever way round it is given. */
    fun key(one: VoicePreset, other: VoicePreset): String =
        listOf(one, other).sorted().joinToString("+") { it.name.lowercase() }

    fun between(one: VoicePreset, other: VoicePreset): List<Scene> = loaded.getOrPut(key(one, other)) {
        val path = "/scenes/en/${key(one, other)}.json"
        val text = checkNotNull(Scenes::class.java.getResourceAsStream(path)) { "missing $path" }
            .bufferedReader().use { it.readText() }
        json.decodeFromString<PairFile>(text).scenes
    }
}
