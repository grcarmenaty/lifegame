package com.grcarmenaty.lifegame.domain.dialogue.lines

import com.grcarmenaty.lifegame.domain.dialogue.AfterLapse
import com.grcarmenaty.lifegame.domain.dialogue.AttentionLostAtLeast
import com.grcarmenaty.lifegame.domain.dialogue.AttentionLostAtLeastGentle
import com.grcarmenaty.lifegame.domain.dialogue.DialogueLine
import com.grcarmenaty.lifegame.domain.dialogue.EarlyMorning
import com.grcarmenaty.lifegame.domain.dialogue.MinutesSinceLastForegroundAtLeast

/**
 * Themed lines that no longer speak (v0.0.19).
 *
 * Every reachable line was read against one rule: a daemon may state
 * only what its trigger proves, and never shames, moralises about food,
 * or gives medical instructions. These failed. The 200 themed files are
 * frozen until they are rewritten, so the list lives here instead of as
 * hundreds of edits there; when a pack is rewritten, drop its row.
 *
 * Base voices have no entries: their failing lines were rewritten.
 */
internal object RetiredLines {

    fun isRetired(line: DialogueLine): Boolean {
        if (line.theme == null) return false
        // Themed reactions to a lapse or a loss guess at the reason
        // ("Yesterday was takeout."). The base voices handle these.
        // The mid-day ones do the same with "you haven't eaten yet".
        val reactsToAbsence = line.stateRequirements.any {
            it is AfterLapse || it is AttentionLostAtLeast ||
                it is AttentionLostAtLeastGentle || it is MinutesSinceLastForegroundAtLeast
        }
        // "Before dawn" depends on the season; the base early lines don't.
        val earlySky = line.stateRequirements.any { it is EarlyMorning }
        return reactsToAbsence || earlySky || line.id in ids
    }

    /** `prefix: suffix suffix …` per themed pack; ids are prefix_suffix. */
    internal val ids: Set<String> by lazy {
        (PART_1 + "\n" + PART_2 + "\n" + PART_3 + "\n" + PART_4)
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .flatMap { row ->
                val (prefix, suffixes) = row.split(": ", limit = 2)
                suffixes.split(' ').map { "${prefix}_$it" }
            }
            .toHashSet()
    }

    private const val PART_1 = """
        chad: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval festa_major_gracia immaculada level_1_reached level_2_reached level_4_reached
        chbo: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis sant_joan
        chca: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis
        chdi: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday festa_major_gracia immaculada level_1_reached level_2_reached level_3_reached level_4_reached night_late post_apotheosis reis sant_joan
        chex: afternoon apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached monday post_apotheosis reis sant_joan
        chfa: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever assumpcio birthday cap_d_any constitucio festa_major_gracia friday immaculada level_1_reached level_2_reached level_3_reached level_4_reached nudge_evening post_apotheosis sant_joan
        chfi: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis reis sant_joan
        chfr: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday constitucio evening festa_major_gracia immaculada level_1_reached level_2_reached level_3_reached level_4_reached nudge_evening post_apotheosis sant_joan
        chgr: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning_early post_apotheosis sant_joan
        chho: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning_early post_apotheosis sant_jordi
        chhy: apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any castanyada constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis reis sant_joan
        chle: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        chlo: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning_early post_apotheosis sant_joan
        chme: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning_early nadal post_apotheosis reis sant_joan
        chnu: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any constitucio festa_major_gracia friday immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis sant_joan wishes_pending
        chou: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis reis sant_joan
        chre: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday carnaval constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis reis sant_joan
        chsl: apotheosis_1 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval constitucio hispanitat immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached morning_early pasqua post_apotheosis sant_joan
        chti: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any_eve carnaval festa_del_treball immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached nadal post_apotheosis reis sant_joan sant_jordi
        chwr: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis sant_joan
        coad: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_4 castanyada constitucio level_1_reached level_2_reached level_4_reached pasqua sant_joan
        cobo: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_4 constitucio level_1_reached level_2_reached level_3_reached level_4_reached
        coca: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval diada hispanitat level_1_reached level_2_reached level_3_reached level_4_reached personal_date
        codi: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 castanyada constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        coex: afternoon apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 castanyada constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached monday pasqua reis sant_esteve sant_joan
        cofa: apotheosis_1 apotheosis_2 apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 castanyada constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis sant_joan
        cofi: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever castanyada constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        cofr: apotheosis_1 apotheosis_2 apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 castanyada constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis sant_joan
        cogr: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis sant_joan
        coho: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis sant_joan
        cohy: apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached reis sant_esteve
        cole: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached
        colo: apotheosis_1 apotheosis_2 apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        come: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning_early post_apotheosis sant_joan
        conu: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any constitucio first_ever friday immaculada level_1_reached level_2_reached level_3_reached level_4_reached night_late pasqua post_apotheosis reis sant_joan wishes_pending
        coou: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever level_1_reached level_2_reached level_3_reached level_4_reached reis sant_esteve sant_joan
        core: apotheosis_1 apotheosis_2 apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever constitucio friday immaculada level_1_reached level_2_reached level_4_reached morning_early night_late pasqua reis sant_joan
        cosl: apotheosis_1 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval constitucio immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached morning morning_early nudge_morning sant_joan
        coti: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any_eve constitucio diada immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached morning_early nadal night_late reis sant_joan
        cowr: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        dsad: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any constitucio immaculada level_2_reached level_4_reached morning_early post_apotheosis sant_esteve sant_joan sant_jordi
        dsbo: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached nudge_afternoon_zero pasqua sant_joan wishes_pending
        dsca: apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday constitucio diada hispanitat immaculada level_1_reached level_2_reached level_3_reached morning pasqua sant_joan
        dsdi: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever constitucio immaculada level_1_reached level_2_reached level_4_reached nadal nudge_afternoon_zero post_apotheosis reis sant_esteve sant_joan
        dsex: apotheosis_1 apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 assumpcio castanyada constitucio friday immaculada level_2_reached level_3_reached nadal pasqua post_apotheosis reis sant_esteve sant_joan
        dsfa: afternoon apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever assumpcio cap_d_any constitucio immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached nudge_afternoon_zero nudge_evening pasqua personal_date sant_esteve sant_joan weekend
        dsfi: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval constitucio hispanitat immaculada level_2_reached level_3_reached level_4_reached nadal nudge_afternoon_zero pasqua post_apotheosis sant_esteve sant_joan weekend
        dsfr: apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday carnaval constitucio evening immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached nudge_afternoon_zero sant_joan
        dsgr: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever castanyada immaculada la_merce level_1_reached level_2_reached level_4_reached morning_early nadal post_apotheosis sant_joan wishes_pending
        dsho: afternoon apotheosis_1 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever hispanitat immaculada level_1_reached level_4_reached morning_early post_apotheosis sant_joan
    """

    private const val PART_2 = """
        dshy: apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever assumpcio castanyada constitucio divendres_sant immaculada la_merce level_1_reached level_2_reached morning_early nadal nudge_morning post_apotheosis reis sant_joan
        dsle: apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever constitucio hispanitat immaculada level_1_reached level_3_reached pasqua post_apotheosis sant_joan sant_jordi
        dslo: apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 birthday immaculada level_1_reached level_2_reached level_4_reached nudge_afternoon_zero personal_date sant_joan
        dsme: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever hispanitat immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning_early night_late post_apotheosis sant_esteve sant_joan
        dsnu: afternoon apotheosis_1 apotheosis_2 apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday cap_d_any_eve carnaval castanyada constitucio festa_major_gracia first_ever friday immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning morning_early nadal night_late nudge_afternoon_zero nudge_morning pasqua post_apotheosis reis sant_joan
        dsou: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever assumpcio immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning_early nudge_afternoon_zero post_apotheosis reis sant_esteve sant_joan
        dsre: afternoon apotheosis_1 apotheosis_2 apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever assumpcio carnaval castanyada constitucio evening first_ever friday immaculada la_merce level_1_reached level_2_reached level_4_reached monday nudge_afternoon_zero nudge_evening personal_date post_apotheosis sant_esteve sant_joan
        dssl: apotheosis_1 apotheosis_at_level_2 apotheosis_first_ever castanyada constitucio immaculada level_1_reached morning morning_early nudge_morning post_apotheosis reis sant_joan
        dsti: afternoon apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday carnaval friday immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached morning_early nadal reis sant_joan sant_jordi
        dswr: afternoon apotheosis_1 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any_eve constitucio evening immaculada level_1_reached level_3_reached level_4_reached nudge_evening post_apotheosis reis sant_joan
        gmad: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_2_reached level_4_reached post_apotheosis
        gmbo: apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        gmca: apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval constitucio diada immaculada level_1_reached level_3_reached pasqua post_apotheosis sant_joan
        gmdi: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday constitucio immaculada level_1_reached level_2_reached level_4_reached nudge_afternoon_zero pasqua post_apotheosis reis sant_esteve
        gmex: apotheosis_at_level_2 apotheosis_at_level_3 constitucio immaculada level_3_reached pasqua reis sant_esteve sant_joan
        gmfa: afternoon apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached nudge_afternoon_zero pasqua personal_date sant_esteve sant_joan
        gmfi: afternoon apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval constitucio level_2_reached level_3_reached level_4_reached nadal nudge_afternoon_zero pasqua reis sant_joan
        gmfr: apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday carnaval constitucio evening immaculada level_1_reached level_2_reached level_3_reached level_4_reached nudge_afternoon_zero sant_joan
        gmgr: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever castanyada immaculada la_merce level_1_reached level_2_reached morning_early nadal post_apotheosis reis sant_joan wishes_pending
        gmho: apotheosis_1 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever hispanitat immaculada level_1_reached morning_early post_apotheosis reis sant_joan
        gmhy: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever assumpcio castanyada constitucio divendres_sant hispanitat immaculada level_1_reached level_2_reached morning nadal nudge_morning personal_date sant_esteve sant_joan
        gmle: apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_first_ever carnaval constitucio hispanitat immaculada level_1_reached level_3_reached sant_joan
        gmlo: apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 immaculada level_1_reached level_2_reached level_4_reached nudge_afternoon_zero personal_date sant_joan
        gmme: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached morning_early sant_esteve sant_joan
        gmnu: apotheosis_1 apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 cap_d_any_eve carnaval constitucio festa_major_gracia friday immaculada la_merce level_1_reached level_2_reached level_3_reached night_late nudge_afternoon_zero pasqua post_apotheosis sant_joan wishes_pending
        gmou: apotheosis_2 apotheosis_at_level_3 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached nudge_afternoon_zero sant_esteve sant_joan
        gmre: afternoon apotheosis_1 apotheosis_2 apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever assumpcio castanyada constitucio evening friday immaculada la_merce level_1_reached level_2_reached level_4_reached monday nudge_afternoon_zero nudge_evening personal_date post_apotheosis sant_esteve sant_joan
        gmsl: apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 castanyada constitucio immaculada level_1_reached post_apotheosis reis sant_joan
        gmti: apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_first_ever immaculada level_1_reached level_3_reached morning_early nadal post_apotheosis reis sant_joan
        gmwr: apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_first_ever evening immaculada level_1_reached level_3_reached post_apotheosis sant_joan
        head: apotheosis_at_level_2 apotheosis_at_level_3 sant_joan
        hebo: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 level_3_reached level_4_reached
        heca: apotheosis_at_level_2 apotheosis_at_level_3
        hedi: afternoon apotheosis_at_level_2 apotheosis_at_level_3 constitucio level_2_reached level_3_reached sant_joan
        heex: level_2_reached sant_joan
        hefa: apotheosis_at_level_3 assumpcio level_1_reached level_3_reached reis sant_joan
        hefi: assumpcio nadal reis sant_joan
        hefr: apotheosis_at_level_3 level_1_reached level_3_reached sant_joan
        hegr: sant_joan
        heho: apotheosis_at_level_3 sant_joan
        hehy: apotheosis_at_level_2 apotheosis_at_level_3 sant_joan
        hele: apotheosis_at_level_2 apotheosis_at_level_3 reis sant_joan
        helo: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 birthday cap_d_any level_1_reached level_4_reached
        heme: morning_early
        henu: apotheosis_at_level_3 apotheosis_first_ever carnaval level_4_reached nadal pasqua reis sant_esteve
        heou: sant_esteve
        here: apotheosis_at_level_3 apotheosis_at_level_4 level_3_reached level_4_reached pasqua reis sant_joan
        hesl: apotheosis_at_level_2 apotheosis_at_level_3 sant_joan
        heti: apotheosis_at_level_2 apotheosis_at_level_3 sant_joan
        hewr: sant_joan
    """

    private const val PART_3 = """
        orad: apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_first_ever cap_d_any immaculada level_2_reached level_4_reached morning_early sant_joan
        orbo: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_first_ever immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached nudge_afternoon_zero wishes_pending
        orca: afternoon apotheosis_at_level_2 birthday cap_d_any cap_d_any_eve castanyada constitucio diada hispanitat immaculada level_2_reached level_3_reached night_late pasqua post_apotheosis sant_joan
        ordi: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any immaculada level_1_reached level_2_reached level_4_reached nadal night_late nudge_afternoon_zero pasqua post_apotheosis reis sant_esteve sant_joan
        orex: apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 assumpcio constitucio friday immaculada level_2_reached level_3_reached nadal pasqua reis sant_esteve sant_joan
        orfa: afternoon apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever assumpcio cap_d_any constitucio immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached nudge_afternoon_zero pasqua personal_date sant_esteve sant_joan weekend
        orfi: apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 cap_d_any carnaval constitucio hispanitat immaculada level_2_reached level_3_reached level_4_reached nadal night_late pasqua post_apotheosis sant_esteve sant_joan
        orfr: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday cap_d_any carnaval constitucio evening immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached nudge_afternoon_zero sant_joan
        orgr: afternoon apotheosis_2 apotheosis_at_level_3 apotheosis_first_ever castanyada immaculada la_merce level_1_reached level_2_reached morning_early nadal post_apotheosis reis sant_joan wishes_pending
        orho: afternoon apotheosis_1 apotheosis_at_level_3 apotheosis_first_ever birthday cap_d_any carnaval immaculada level_1_reached morning_early post_apotheosis sant_joan
        orhy: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever assumpcio castanyada constitucio immaculada la_merce level_1_reached level_2_reached nadal nudge_morning post_apotheosis reis sant_joan
        orle: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_first_ever cap_d_any constitucio first_ever friday hispanitat immaculada level_1_reached level_3_reached pasqua post_apotheosis sant_joan sant_jordi
        orlo: apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 birthday cap_d_any immaculada level_1_reached level_2_reached level_4_reached night_late nudge_afternoon_zero personal_date sant_esteve sant_joan
        orme: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached morning_early post_apotheosis sant_esteve sant_joan
        ornu: afternoon apotheosis_1 apotheosis_2 apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_first_ever birthday cap_d_any_eve carnaval castanyada constitucio festa_major_gracia friday immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning morning_early nadal night_late nudge_afternoon_zero nudge_morning pasqua post_apotheosis reis sant_joan
        orou: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_first_ever assumpcio cap_d_any immaculada level_1_reached level_2_reached level_3_reached nudge_afternoon_zero post_apotheosis sant_esteve sant_joan
        orre: apotheosis_1 apotheosis_2 apotheosis_3 apotheosis_at_level_2 apotheosis_first_ever assumpcio cap_d_any carnaval castanyada constitucio evening first_ever friday immaculada la_merce level_1_reached level_2_reached level_4_reached monday nudge_afternoon_zero nudge_evening personal_date post_apotheosis sant_esteve sant_joan
        orsl: apotheosis_1 apotheosis_at_level_2 apotheosis_first_ever castanyada constitucio immaculada level_1_reached nudge_morning post_apotheosis reis sant_joan
        orti: apotheosis_2 apotheosis_at_level_3 apotheosis_first_ever birthday carnaval friday immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached nadal nudge_morning post_apotheosis reis sant_joan sant_jordi
        orwr: apotheosis_1 apotheosis_at_level_3 apotheosis_first_ever constitucio evening immaculada level_1_reached level_3_reached post_apotheosis reis sant_joan
        ptad: apotheosis_at_level_3 apotheosis_at_level_4 carnaval immaculada level_1_reached level_2_reached level_4_reached
        ptbo: apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        ptca: apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        ptdi: apotheosis_1 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached reis sant_joan
        ptex: apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever constitucio immaculada level_1_reached level_2_reached level_4_reached nadal reis sant_joan
        ptfa: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any castanyada constitucio friday immaculada level_1_reached level_2_reached level_3_reached level_4_reached nudge_evening sant_joan
        ptfi: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis sant_joan
        ptfr: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever constitucio evening immaculada level_1_reached level_2_reached level_3_reached level_4_reached nudge_evening sant_joan
        ptgr: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached nadal reis sant_joan
        ptho: apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached nadal reis sant_joan sant_jordi
        pthy: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached reis sant_esteve sant_joan
        ptle: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached reis sant_joan
        ptlo: apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any hispanitat immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis reis sant_joan
        ptme: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning_early nadal post_apotheosis reis sant_joan
        ptnu: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis sant_joan
        ptou: apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached reis sant_joan
        ptre: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval constitucio immaculada level_1_reached level_2_reached level_4_reached monday reis sant_joan
        ptsl: apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any carnaval constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached pasqua post_apotheosis sant_joan
        ptti: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any_eve la_merce level_1_reached level_2_reached level_3_reached level_4_reached nadal reis sant_joan
        ptwr: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        stad: apotheosis_2 apotheosis_at_level_4 carnaval constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        stbo: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any immaculada level_1_reached level_2_reached level_3_reached level_4_reached monday nudge_afternoon_zero post_apotheosis sant_joan
        stca: afternoon apotheosis_1 apotheosis_first_ever birthday cap_d_any_eve constitucio diada hispanitat immaculada level_1_reached level_3_reached post_apotheosis sant_joan
        stdi: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_4_reached nadal nudge_afternoon_zero post_apotheosis reis sant_esteve sant_joan
        stex: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 assumpcio constitucio immaculada level_2_reached level_3_reached nadal pasqua reis sant_esteve sant_joan
        stfa: afternoon apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever assumpcio cap_d_any constitucio evening immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached nudge_afternoon_zero nudge_evening pasqua personal_date reis sant_esteve sant_joan weekend
        stfi: apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 carnaval constitucio hispanitat level_2_reached level_3_reached level_4_reached nadal pasqua post_apotheosis sant_esteve sant_joan
        stfr: apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday carnaval castanyada constitucio evening immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached morning nudge_afternoon_zero sant_joan
        stgr: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever castanyada immaculada la_merce level_1_reached level_2_reached nadal post_apotheosis sant_joan wishes_pending
        stho: afternoon apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_first_ever hispanitat immaculada level_1_reached post_apotheosis reis sant_joan
    """

    private const val PART_4 = """
        sthy: apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever assumpcio castanyada constitucio hispanitat immaculada la_merce level_1_reached level_2_reached nadal nudge_morning post_apotheosis reis sant_joan sant_jordi
        stle: apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_first_ever constitucio friday hispanitat immaculada level_1_reached level_3_reached post_apotheosis sant_joan sant_jordi
        stlo: apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 birthday immaculada level_1_reached level_2_reached level_4_reached nudge_afternoon_zero personal_date sant_esteve sant_joan
        stme: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached nadal night_late post_apotheosis sant_esteve sant_joan
        stnu: afternoon apotheosis_1 apotheosis_2 apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_first_ever birthday cap_d_any_eve carnaval castanyada constitucio festa_major_gracia first_ever friday immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning morning_early nadal night_late nudge_afternoon_zero nudge_morning pasqua post_apotheosis reis sant_joan
        stou: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_first_ever assumpcio immaculada level_1_reached level_2_reached level_3_reached morning_early nudge_afternoon_zero post_apotheosis sant_esteve sant_joan
        stre: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval constitucio immaculada level_1_reached level_2_reached level_4_reached monday nadal nudge_afternoon_zero post_apotheosis reis sant_joan
        stsl: apotheosis_at_level_2 apotheosis_first_ever castanyada constitucio immaculada level_1_reached nudge_morning post_apotheosis sant_joan
        stti: apotheosis_2 apotheosis_at_level_3 apotheosis_first_ever birthday carnaval friday immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached nadal post_apotheosis reis sant_joan sant_jordi
        stwr: apotheosis_1 apotheosis_at_level_3 apotheosis_first_ever constitucio evening immaculada level_1_reached level_3_reached post_apotheosis reis sant_joan
        thad: apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_4_reached sant_joan
        thbo: apotheosis_at_level_3 apotheosis_at_level_4 constitucio level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        thca: afternoon apotheosis_1 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval level_1_reached level_2_reached level_3_reached level_4_reached
        thdi: apotheosis_1 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        thex: apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_4_reached reis sant_joan
        thfa: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any constitucio friday immaculada level_1_reached level_2_reached level_3_reached level_4_reached nudge_evening sant_joan
        thfi: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        thfr: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday constitucio evening immaculada level_1_reached level_2_reached level_3_reached level_4_reached nudge_evening sant_joan
        thgr: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached
        thho: apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning_early sant_joan sant_jordi
        thhy: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any constitucio level_2_reached level_4_reached reis sant_joan
        thle: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 immaculada level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        thlo: apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 cap_d_any immaculada level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        thme: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning_early sant_joan
        thnu: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any immaculada level_1_reached level_2_reached level_3_reached level_4_reached sant_joan wishes_pending
        thou: apotheosis_1 apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached reis sant_joan
        thre: apotheosis_1 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval festa_major_gracia immaculada level_1_reached level_2_reached level_4_reached morning_early reis sant_joan
        thsl: apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval constitucio immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning_early pasqua sant_joan
        thti: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any_eve immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached morning_early nadal reis
        thwr: apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
        trad: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval constitucio immaculada level_1_reached level_2_reached level_4_reached
        trbo: apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any level_1_reached level_2_reached level_3_reached level_4_reached monday sant_joan
        trca: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval immaculada level_1_reached level_2_reached level_3_reached level_4_reached
        trdi: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday cap_d_any hispanitat immaculada level_1_reached level_2_reached level_3_reached level_4_reached reis sant_joan
        trex: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_first_ever constitucio immaculada level_1_reached level_3_reached morning morning_early post_apotheosis reis sant_joan
        trfa: apotheosis_1 apotheosis_2 apotheosis_3 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday castanyada constitucio friday immaculada level_1_reached level_2_reached level_3_reached level_4_reached nudge_evening post_apotheosis sant_joan
        trfi: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis sant_joan
        trfr: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday castanyada constitucio evening immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning_early nudge_evening post_apotheosis sant_joan weekend
        trgr: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever constitucio level_1_reached level_2_reached level_3_reached level_4_reached morning_early sant_joan
        trho: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning_early nadal sant_joan sant_jordi
        trhy: afternoon apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any constitucio first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached pasqua reis sant_esteve sant_joan
        trle: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached sant_joan wishes_pending
        trlo: apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 cap_d_any immaculada level_1_reached level_2_reached level_3_reached level_4_reached post_apotheosis sant_joan
        trme: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning_early reis sant_joan
        trnu: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever birthday cap_d_any constitucio evening festa_major_gracia friday immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning nudge_morning post_apotheosis sant_joan wishes_pending
        trou: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached sant_esteve sant_joan
        trre: apotheosis_1 apotheosis_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval constitucio festa_major_gracia immaculada level_1_reached level_2_reached level_3_reached level_4_reached monday morning reis sant_joan
        trsl: apotheosis_1 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever carnaval constitucio festa_major_gracia immaculada level_1_reached level_2_reached level_3_reached level_4_reached morning_early pasqua post_apotheosis reis sant_joan
        trti: apotheosis_1 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever cap_d_any_eve immaculada la_merce level_1_reached level_2_reached level_3_reached level_4_reached nadal reis sant_joan
        trwr: apotheosis_1 apotheosis_2 apotheosis_at_level_2 apotheosis_at_level_3 apotheosis_at_level_4 apotheosis_first_ever immaculada level_1_reached level_2_reached level_3_reached level_4_reached sant_joan
    """
}
