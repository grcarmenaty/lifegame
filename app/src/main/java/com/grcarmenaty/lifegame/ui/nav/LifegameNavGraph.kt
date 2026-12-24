package com.grcarmenaty.lifegame.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.ui.audience.AudienceScreen
import com.grcarmenaty.lifegame.ui.council.CouncilScreen
import com.grcarmenaty.lifegame.ui.daemon.DaemonEditScreen
import com.grcarmenaty.lifegame.ui.daemon.DaemonScreen
import com.grcarmenaty.lifegame.ui.daemon.NewPactScreen
import com.grcarmenaty.lifegame.ui.daily.DailyScreen
import com.grcarmenaty.lifegame.ui.settings.SettingsScreen
import com.grcarmenaty.lifegame.ui.summoning.ArrivalScreen
import com.grcarmenaty.lifegame.ui.summoning.SummoningScreen

private object Routes {
    const val LOADING = "loading"
    const val SUMMONING = "summoning"
    const val DAILY = "daily"
    const val DAEMON = "daemon/{id}"
    const val EDIT = "daemon/{id}/edit"
    const val NEW_PACT = "daemon/{id}/pact"
    const val AUDIENCE = "audience/{id}"
    const val ARRIVAL = "arrival/{id}"
    const val COUNCIL = "council/{id}"
    const val SETTINGS = "settings"

    fun daemon(id: Long) = "daemon/$id"
    fun edit(id: Long) = "daemon/$id/edit"
    fun newPact(id: Long) = "daemon/$id/pact"
    fun audience(majorId: Long) = "audience/$majorId"
    fun arrival(id: Long) = "arrival/$id"
    fun council(sunday: Long) = "council/$sunday"

    /** Leaving these throws away something half-made. */
    val UNFINISHED = setOf(SUMMONING, NEW_PACT, AUDIENCE, ARRIVAL, COUNCIL)
}

@Composable
fun LifegameNavGraph(
    repository: PantheonRepository,
    pendingDaemonId: MutableState<Long?> = remember { mutableStateOf(null) },
) {
    val nav = rememberNavController()
    // A tapped notification leads to that daemon's acts on Today. Only
    // once the start destination is settled: the two navigations used to
    // race on a cold start and the notification usually lost.
    var started by rememberSaveable { mutableStateOf(false) }
    val here by nav.currentBackStackEntryAsState()
    LaunchedEffect(pendingDaemonId.value, started) {
        val id = pendingDaemonId.value ?: return@LaunchedEffect
        if (!started) return@LaunchedEffect
        if (repository.getDaemon(id) == null) {
            pendingDaemonId.value = null // it vanished after calling
            return@LaunchedEffect
        }
        // Never throw away something half-made: the request waits, and
        // Today honours it when the user gets there.
        if (here?.destination?.route !in Routes.UNFINISHED) nav.popBackStack(Routes.DAILY, inclusive = false)
    }
    NavHost(navController = nav, startDestination = Routes.LOADING) {
        composable(Routes.LOADING) {
            var decided by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                if (!decided) {
                    val target = if (repository.daemonCount() == 0) Routes.SUMMONING else Routes.DAILY
                    nav.navigate(target) {
                        popUpTo(Routes.LOADING) { inclusive = true }
                    }
                    decided = true
                    started = true
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
        }
        composable(Routes.SUMMONING) {
            SummoningScreen(
                repository = repository,
                onSummoned = { id ->
                    // Today goes underneath, whether or not it was there,
                    // so leaving the arrival by any route ends there.
                    nav.navigate(Routes.DAILY) {
                        popUpTo(Routes.SUMMONING) { inclusive = true }
                        launchSingleTop = true
                    }
                    nav.navigate(Routes.arrival(id))
                },
                // On first run there is nothing behind the ritual to go back to.
                onCancel = if (nav.previousBackStackEntry == null) null
                           else ({ nav.popBackStack(Routes.DAILY, inclusive = false) }),
            )
        }
        composable(Routes.DAILY) {
            DailyScreen(
                repository = repository,
                onAddDaemon = { nav.navigate(Routes.SUMMONING) },
                onOpenDetail = { id -> nav.navigate(Routes.daemon(id)) { launchSingleTop = true } },
                onNewPact = { id -> nav.navigate(Routes.newPact(id)) { launchSingleTop = true } },
                onAudience = { id -> nav.navigate(Routes.audience(id)) { launchSingleTop = true } },
                onCouncil = { nav.navigate(Routes.council(it)) { launchSingleTop = true } },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                focusDaemonId = pendingDaemonId.value,
                onFocused = { pendingDaemonId.value = null },
            )
        }
        withId(Routes.DAEMON) { id ->
            DaemonScreen(
                repository = repository,
                daemonId = id,
                onBack = { nav.popBackStack(Routes.DAILY, inclusive = false) },
                onEdit = { nav.navigate(Routes.edit(id)) { launchSingleTop = true } },
                onNewPact = { nav.navigate(Routes.newPact(id)) { launchSingleTop = true } },
                onAudience = { nav.navigate(Routes.audience(it)) { launchSingleTop = true } },
            )
        }
        withId(Routes.EDIT) { id ->
            DaemonEditScreen(
                repository = repository,
                daemonId = id,
                onBack = { nav.popBackStack(Routes.EDIT, inclusive = true) },
                onVanished = { nav.popBackStack(Routes.DAILY, inclusive = false) },
                onNewPact = { nav.navigate(Routes.newPact(id)) { launchSingleTop = true } },
                onAudience = { nav.navigate(Routes.audience(it)) { launchSingleTop = true } },
            )
        }
        withId(Routes.NEW_PACT) { id ->
            NewPactScreen(repository, id, onDone = { nav.popBackStack(Routes.NEW_PACT, inclusive = true) })
        }
        withId(Routes.COUNCIL) { sunday ->
            CouncilScreen(repository, sunday, onDone = { nav.popBackStack(Routes.DAILY, inclusive = false) })
        }
        withId(Routes.ARRIVAL) { id ->
            ArrivalScreen(repository, id, onDone = { nav.popBackStack(Routes.DAILY, inclusive = false) })
        }
        withId(Routes.AUDIENCE) { id ->
            AudienceScreen(repository, id, onDone = { nav.popBackStack(Routes.DAILY, inclusive = false) })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                repository = repository,
                onBack = { nav.popBackStack(Routes.DAILY, inclusive = false) },
            )
        }
    }
}

/** A route whose only argument is a row id. */
private fun NavGraphBuilder.withId(route: String, content: @Composable (Long) -> Unit) =
    composable(route, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
        entry.arguments?.getLong("id")?.let { content(it) }
    }
