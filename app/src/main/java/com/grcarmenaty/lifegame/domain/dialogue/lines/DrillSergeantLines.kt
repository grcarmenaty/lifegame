package com.grcarmenaty.lifegame.domain.dialogue.lines

import com.grcarmenaty.lifegame.domain.dialogue.*

/**
 * Drill Sergeant — harsh stance.
 *
 * Voice: terse, militant, no soft edges. Capable of reactive lapse
 * lines and attention-loss callouts (archetypeWhitelist permits).
 * Lapse-reactive lines all share the LAPSE_REACTIVE_COOLDOWN per
 * round-3 Skeptic guardrail.
 *
 * v0.0.11 expansion: ~45 lines covering per-level transitions,
 * attention-loss callouts, per-completion-count escalation, day-of-week
 * markers, holidays (Sant Jordi, La Mercè, Sant Joan, Diada, Nadal,
 * Cap d'Any), birthday, personal-date interpolation, and an
 * early-morning / late-night pair sized to the WFH schedule.
 */
internal object DrillSergeantLines {

    private const val A = "DRILL_SERGEANT"

    val all: List<DialogueLine> = listOf(

        // -------- OPENER · time of day --------

        DialogueLine(
            id = "ds_first_ever",
            archetype = A,
            text = "Fall in. I don't do speeches twice, so here it is: you show up, I make it count. That's the deal.",
            tier = LineTier.ESSENTIAL,
            category = LineCategory.OPENER,
            lifeEvent = true,
            stateRequirements = listOf(FirstConversation),
        ),
        DialogueLine(
            id = "ds_morning",
            archetype = A,
            text = "Coffee's not a plan, soldier. Boots on.",
            tier = LineTier.CONTEXTUAL,
            category = LineCategory.OPENER,
            stateRequirements = listOf(TimeOfDay_Morning),
            cooldownGroup = "ds_greet", cooldownPicks = 3,
        ),
        DialogueLine(
            id = "ds_morning_early",
            archetype = A,
            text = "Early. That buys you nothing yet, but I noticed.",
            tier = LineTier.CONTEXTUAL, category = LineCategory.OPENER,
            stateRequirements = listOf(EarlyMorning, IsWeekday),
            cooldownGroup = "ds_greet", cooldownPicks = 3,
        ),
        DialogueLine(
            id = "ds_afternoon",
            archetype = A,
            text = "Afternoon shift. Plenty of light left, and one thing at a time. Which one's first?",
            tier = LineTier.CONTEXTUAL, category = LineCategory.OPENER,
            stateRequirements = listOf(TimeOfDay_Afternoon),
            cooldownGroup = "ds_greet", cooldownPicks = 3,
        ),
        DialogueLine(
            id = "ds_evening",
            archetype = A,
            text = "Day's almost filed. Anything still open, I take personally.",
            tier = LineTier.CONTEXTUAL, category = LineCategory.OPENER,
            stateRequirements = listOf(TimeOfDay_Evening),
            cooldownGroup = "ds_greet", cooldownPicks = 3,
        ),
        DialogueLine(
            id = "ds_night_late",
            archetype = A,
            text = "Past lights-out. Finish it clean or rack out clean — nothing in between is worth your sleep.",
            tier = LineTier.CONTEXTUAL, category = LineCategory.OPENER,
            stateRequirements = listOf(TimeOfDay_Night),
            cooldownGroup = "ds_greet", cooldownPicks = 3,
        ),
        DialogueLine(
            id = "ds_post_apotheosis",
            archetype = A,
            text = "That was a big one, and it's in the book. Congratulations stand. So do you.",
            tier = LineTier.ESSENTIAL, category = LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY,
            stateRequirements = listOf(AfterApotheosis_24h),
        ),

        // -------- OPENER · day of week (WFH rhythm) --------

        DialogueLine(
            id = "ds_monday",
            archetype = A,
            text = "Nobody's coming to set the tone for this week. That was always going to be you. Start.",
            tier = LineTier.CONTEXTUAL, category = LineCategory.OPENER,
            stateRequirements = listOf(IsMonday, TimeOfDay_Morning),
            cooldownGroup = "ds_weekmarker", cooldownPicks = 1,
            recencyKey = RecencyKey.THIS_WEEK,
        ),
        DialogueLine(
            id = "ds_friday",
            archetype = A,
            text = "Whatever you leave open today follows you into the weekend. Cut it loose now.",
            tier = LineTier.CONTEXTUAL, category = LineCategory.OPENER,
            stateRequirements = listOf(IsFriday),
            cooldownGroup = "ds_weekmarker", cooldownPicks = 1,
            recencyKey = RecencyKey.THIS_WEEK,
        ),
        DialogueLine(
            id = "ds_weekend",
            archetype = A,
            text = "No alarm doesn't mean no standards. Lighter load today — same soldier.",
            tier = LineTier.CONTEXTUAL, category = LineCategory.OPENER,
            stateRequirements = listOf(IsWeekend),
            cooldownGroup = "ds_weekmarker", cooldownPicks = 1,
            recencyKey = RecencyKey.TODAY,
        ),

        // -------- OPENER · per-level transitions (lifeEvent) --------


        // -------- OPENER · attention loss --------


        // -------- OPENER · lapse (existing, kept) --------

        DialogueLine(
            id = "ds_wishes_pending",
            archetype = A,
            text = "There's pay sitting in your account. Earned pay. Collect it — that's an order.",
            tier = LineTier.CONTEXTUAL, category = LineCategory.OPENER,
            stateRequirements = listOf(WishesAvailable_1),
            cooldownGroup = "ds_wish_nudge", cooldownPicks = 4,
        ),

        // -------- OPENER · holidays (loaded six, per-archetype voice) --------

        DialogueLine(
            id = "ds_sant_jordi",
            archetype = A,
            text = "Roses on every corner, books in every hand. Buy one, gift one — after your first rep.",
            tier = LineTier.ESSENTIAL, category = LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnSantJordi),
            cooldownGroup = "ds_holiday", cooldownPicks = 1,
        ),
        DialogueLine(
            id = "ds_la_merce",
            archetype = A,
            text = "Fireworks tonight, giants in the streets. Fine. Earn your place in the crowd first — one rep.",
            tier = LineTier.ESSENTIAL, category = LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnLaMerce),
            cooldownGroup = "ds_holiday", cooldownPicks = 1,
        ),
        DialogueLine(
            id = "ds_sant_joan",
            archetype = A,
            text = "Sant Joan. The coast is ash and quiet. Day's yours. Hydrate the plants, stand easy.",
            tier = LineTier.ESSENTIAL, category = LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnSantJoan),
            cooldownGroup = "ds_holiday", cooldownPicks = 1,
        ),
        DialogueLine(
            id = "ds_diada",
            archetype = A,
            text = "Flags on the balconies today. People held a line for that. You can hold yours.",
            tier = LineTier.ESSENTIAL, category = LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnDiada),
            cooldownGroup = "ds_holiday", cooldownPicks = 1,
        ),
        DialogueLine(
            id = "ds_nadal",
            archetype = A,
            text = "Go be with your people — that's a real posting too. One light rep, then dismissed. Just don't slip out without telling me.",
            tier = LineTier.ESSENTIAL, category = LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnNadal),
            cooldownGroup = "ds_holiday", cooldownPicks = 1,
        ),
        DialogueLine(
            id = "ds_cap_d_any",
            archetype = A,
            text = "Everyone's making promises today. Skip the speech. First rep of the year, done before noon — that's a resolution.",
            tier = LineTier.ESSENTIAL, category = LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnCapDAny),
            cooldownGroup = "ds_holiday", cooldownPicks = 1,
        ),

        // -------- OPENER · cultural calendar (per-archetype) --------

        DialogueLine("ds_reis", A, "The kids got their presents at dawn. Yours is the list, same as ever. Hand out yours, then report back.",
            LineTier.ESSENTIAL, LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnReis),
            cooldownGroup = "ds_holiday", cooldownPicks = 1),
        DialogueLine("ds_carnaval", A, "Half the city's in costume. Under the mask you're still my soldier. One rep, then go play.",
            LineTier.ESSENTIAL, LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnCarnaval),
            cooldownGroup = "ds_holiday", cooldownPicks = 1),
        DialogueLine("ds_divendres_sant", A, "The whole city's gone quiet. Quiet is good cover for getting something done.",
            LineTier.ESSENTIAL, LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnDivendresSant),
            cooldownGroup = "ds_holiday", cooldownPicks = 1),
        DialogueLine("ds_pasqua", A, "Everybody's still digesting the long weekend. Soft session today. Tomorrow we bite down again.",
            LineTier.ESSENTIAL, LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnPasqua),
            cooldownGroup = "ds_holiday", cooldownPicks = 1),
        DialogueLine("ds_festa_del_treball", A, "The one day the calendar salutes workers. Salute back with one rep, then rest like you mean it.",
            LineTier.ESSENTIAL, LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnFestaDelTreball),
            cooldownGroup = "ds_holiday", cooldownPicks = 1),
        DialogueLine("ds_festa_major_gracia", A, "Gràcia spent months building those streets of paper and light. Go see it. Effort respects effort — do yours first.",
            LineTier.ESSENTIAL, LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnFestaMajorGracia),
            cooldownGroup = "ds_holiday", cooldownPicks = 1),
        DialogueLine("ds_assumpcio", A, "August heat, whole city at the beach. Move before ten or don't bother. Then rest — that's the program.",
            LineTier.ESSENTIAL, LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnAssumpcio),
            cooldownGroup = "ds_holiday", cooldownPicks = 1),
        DialogueLine("ds_hispanitat", A, "Half the country's arguing about today. Arguments never closed a list. Yours is waiting.",
            LineTier.ESSENTIAL, LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnHispanitat),
            cooldownGroup = "ds_holiday", cooldownPicks = 1),
        DialogueLine("ds_castanyada", A, "Chestnut smoke in the streets. Take the holiday. That's not a suggestion.",
            LineTier.ESSENTIAL, LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnCastanyada),
            cooldownGroup = "ds_holiday", cooldownPicks = 1),
        DialogueLine("ds_constitucio", A, "National holiday. Reduced guard. If something small gets done, good. If not, the post holds.",
            LineTier.ESSENTIAL, LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnConstitucio),
            cooldownGroup = "ds_holiday", cooldownPicks = 1),
        DialogueLine("ds_immaculada", A, "Holiday on the calendar. Pick one thing worth doing, then stand down with a clear head.",
            LineTier.ESSENTIAL, LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnImmaculada),
            cooldownGroup = "ds_holiday", cooldownPicks = 1),
        DialogueLine("ds_sant_esteve", A, "Everyone's still full of yesterday's canelons. Slow march today — but march.",
            LineTier.ESSENTIAL, LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnSantEsteve),
            cooldownGroup = "ds_holiday", cooldownPicks = 1),
        DialogueLine("ds_cap_d_any_eve", A, "Twelve grapes at midnight. Zero open loops by then. Close the year out like you mean the next one.",
            LineTier.ESSENTIAL, LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(OnCapDAnyEve),
            cooldownGroup = "ds_holiday", cooldownPicks = 1),

        // -------- OPENER · birthday + personal date --------

        DialogueLine(
            id = "ds_birthday",
            archetype = A,
            text = "Another year on you. Older is automatic — stronger isn't. Light duty today. You've earned that much.",
            tier = LineTier.ESSENTIAL, category = LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(IsBirthday),
            cooldownGroup = "ds_birthday", cooldownPicks = 1,
        ),
        DialogueLine(
            id = "ds_personal_date",
            archetype = A,
            text = "You flagged today: {label}. Logged. The work stands — but so do I, a little closer than usual.",
            tier = LineTier.ESSENTIAL, category = LineCategory.OPENER,
            recencyKey = RecencyKey.TODAY, lifeEvent = true,
            stateRequirements = listOf(IsPersonalDate),
            cooldownGroup = "ds_personal", cooldownPicks = 1,
        ),

        // -------- COMPLETION · escalating count --------

        DialogueLine(id = "ds_complete_1", archetype = A,
            text = "Good. Next.",
            tier = LineTier.FILLER, category = LineCategory.COMPLETION),
        DialogueLine(id = "ds_complete_2", archetype = A,
            text = "One in the bag. Momentum's a muscle — use it.",
            tier = LineTier.FILLER, category = LineCategory.COMPLETION),
        DialogueLine(id = "ds_complete_3", archetype = A,
            text = "Logged. Don't sit down yet.",
            tier = LineTier.FILLER, category = LineCategory.COMPLETION),
        DialogueLine(id = "ds_complete_first_today", archetype = A,
            text = "Starting's the hard part and you just did it. The rest is mop-up.",
            tier = LineTier.CONTEXTUAL, category = LineCategory.COMPLETION,
            stateRequirements = listOf(MinorsToday_1),
            cooldownGroup = "ds_first_today", cooldownPicks = 6),
        DialogueLine(id = "ds_complete_second_today", archetype = A,
            text = "Two down. That's a rhythm, not a fluke. Ride it.",
            tier = LineTier.CONTEXTUAL, category = LineCategory.COMPLETION,
            stateRequirements = listOf(MinorsToday_2),
            cooldownGroup = "ds_2_today", cooldownPicks = 6),
        DialogueLine(id = "ds_complete_third_today", archetype = A,
            text = "Three. Most people quit at two and call it a day. You're not most people today.",
            tier = LineTier.CONTEXTUAL, category = LineCategory.COMPLETION,
            stateRequirements = listOf(MinorsToday_3),
            cooldownGroup = "ds_3_today", cooldownPicks = 6),
        DialogueLine(id = "ds_complete_fourth_today", archetype = A,
            text = "Four. The easy ones are gone — which makes the next one the one that counts.",
            tier = LineTier.CONTEXTUAL, category = LineCategory.COMPLETION,
            stateRequirements = listOf(MinorsToday_4),
            cooldownGroup = "ds_4_today", cooldownPicks = 6),
        DialogueLine(id = "ds_complete_fifth_today", archetype = A,
            text = "Five before lights-out. Some days you're the soldier I brag about. This is one.",
            tier = LineTier.ESSENTIAL, category = LineCategory.COMPLETION,
            recencyKey = RecencyKey.TODAY,
            stateRequirements = listOf(MinorsToday_5),
            cooldownGroup = "ds_5_today", cooldownPicks = 1),

        // -------- APOTHEOSIS · per-level --------

        DialogueLine(id = "ds_apotheosis_1", archetype = A,
            text = "Outstanding. Enjoy it for a full minute. Then we raise the bar.",
            tier = LineTier.CONTEXTUAL, category = LineCategory.APOTHEOSIS),
        DialogueLine(id = "ds_apotheosis_2", archetype = A,
            text = "That's how it's done. Chalk it up, frame it, whatever — then pick the next hill.",
            tier = LineTier.CONTEXTUAL, category = LineCategory.APOTHEOSIS),
        DialogueLine(id = "ds_apotheosis_3", archetype = A,
            text = "Closed, signed, filed. Tell me tomorrow's plan while the engine's still hot.",
            tier = LineTier.CONTEXTUAL, category = LineCategory.APOTHEOSIS),
        DialogueLine(id = "ds_apotheosis_first_ever", archetype = A,
            text = "Your first major, closed. Remember exactly what it cost — that's the price list from here on.",
            tier = LineTier.ESSENTIAL, category = LineCategory.APOTHEOSIS,
            lifeEvent = true,
            stateRequirements = listOf(MajorsClosed_1),
            forbids = listOf("ds_apotheosis_1", "ds_apotheosis_2", "ds_apotheosis_3")),
        DialogueLine(id = "ds_apotheosis_at_level_2", archetype = A,
            text = "That's closed, and I didn't have to raise my voice once. Notice that. I did.",
            tier = LineTier.ESSENTIAL, category = LineCategory.APOTHEOSIS,
            stateRequirements = listOf(Level_2),
            cooldownGroup = "ds_apotheosis_levelband", cooldownPicks = 3),
        DialogueLine(id = "ds_apotheosis_at_level_3", archetype = A,
            text = "You're senior now. Nobody drills you on the basics anymore — you drill yourself. Act like it.",
            tier = LineTier.ESSENTIAL, category = LineCategory.APOTHEOSIS,
            stateRequirements = listOf(Level_3),
            cooldownGroup = "ds_apotheosis_levelband", cooldownPicks = 3),
        DialogueLine(id = "ds_apotheosis_at_level_4", archetype = A,
            text = "Closed. I'd salute, but I've got something in my eye. Dust. The good jacket's full of it.",
            tier = LineTier.ESSENTIAL, category = LineCategory.APOTHEOSIS,
            stateRequirements = listOf(Level_4),
            cooldownGroup = "ds_apotheosis_levelband", cooldownPicks = 3),

        // -------- NUDGE (notifications) --------

        DialogueLine("ds_nudge_morning", A,
            "Your list reported for duty. It's waiting on you.",
            LineTier.CONTEXTUAL, LineCategory.NUDGE,
            stateRequirements = listOf(TimeOfDay_Morning, HasOpenMajors),
            cooldownGroup = "ds_nudge", cooldownPicks = 1, crossSurfaceCooldown = true),
        DialogueLine("ds_nudge_afternoon_zero", A,
            "Lunch came and went. Scoreboard still says zero. One rep changes that.",
            LineTier.CONTEXTUAL, LineCategory.NUDGE,
            stateRequirements = listOf(TimeOfDay_Afternoon, MinorsCompletedTodayIsZero, HasOpenMajors),
            cooldownGroup = "ds_nudge", cooldownPicks = 1, crossSurfaceCooldown = true),
        DialogueLine("ds_nudge_evening", A,
            "Light's fading. Something's still open. If you've got ten minutes in you, I'll hold the lamp.",
            LineTier.CONTEXTUAL, LineCategory.NUDGE,
            stateRequirements = listOf(TimeOfDay_Evening, HasOpenMajors),
            cooldownGroup = "ds_nudge", cooldownPicks = 1, crossSurfaceCooldown = true),

        // -------- Quest-title interpolation ({quest}) --------

        DialogueLine("ds_quest_focus", A,
            "Nothing logged yet, and “{quest}” is sitting right there staring at you. Handle it.",
            LineTier.CONTEXTUAL, LineCategory.OPENER,
            stateRequirements = listOf(HasOpenQuest, MinorsCompletedTodayIsZero),
            cooldownGroup = "ds_quest_focus", cooldownPicks = 3),
        DialogueLine("ds_quest_nudge_1", A,
            "“{quest}” is still on the board. Boards don't clear themselves.",
            LineTier.CONTEXTUAL, LineCategory.NUDGE,
            stateRequirements = listOf(HasOpenQuest),
            cooldownGroup = "ds_quest_nudge", cooldownPicks = 3),
        DialogueLine("ds_quest_nudge_2", A,
            "Status check: “{quest}” — open. You know what closes it. You do.",
            LineTier.CONTEXTUAL, LineCategory.NUDGE,
            stateRequirements = listOf(HasOpenQuest),
            cooldownGroup = "ds_quest_nudge", cooldownPicks = 3),
    )
}
