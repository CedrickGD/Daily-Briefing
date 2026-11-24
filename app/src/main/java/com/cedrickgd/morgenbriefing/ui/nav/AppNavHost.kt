package com.cedrickgd.morgenbriefing.ui.nav

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.toRoute
import com.cedrickgd.morgenbriefing.ui.article.ArticleScreen
import com.cedrickgd.morgenbriefing.ui.discover.DiscoverScreen
import com.cedrickgd.morgenbriefing.ui.favorites.FavoritesScreen
import com.cedrickgd.morgenbriefing.ui.history.HistoryScreen
import com.cedrickgd.morgenbriefing.ui.search.SearchScreen
import com.cedrickgd.morgenbriefing.ui.settings.SettingsCategory
import com.cedrickgd.morgenbriefing.ui.settings.SettingsCategoryScreen
import com.cedrickgd.morgenbriefing.ui.settings.SettingsFocus
import com.cedrickgd.morgenbriefing.ui.settings.SettingsLinks
import com.cedrickgd.morgenbriefing.ui.settings.SettingsViewModel
import com.cedrickgd.morgenbriefing.ui.settings.UpdateViewModel
import com.cedrickgd.morgenbriefing.ui.shell.LocalSettingsLink
import com.cedrickgd.morgenbriefing.ui.shell.MainPager
import com.cedrickgd.morgenbriefing.ui.shell.ShellNavigator
import com.cedrickgd.morgenbriefing.ui.today.TodayViewModel
import kotlinx.coroutines.flow.filterNotNull

/**
 * The navigation graph: [MainRoute] (the page pager) is the start destination. Pushed over it:
 * the article reader ([ArticleRoute], covers the shared sky with its own opaque page),
 * "Themen entdecken" ([DiscoverRoute]), the search ([SearchRoute]), "Gelesen & ausgeblendet"
 * ([HistoryRoute]) and "Favoriten" ([FavoritesRoute]) – glass over the sky, so the sky keeps living behind them. Every pushed
 * screen follows the predictive back gesture (its pop transition is seeked by the gesture).
 * Their back arrows close only their own
 * entry ([ShellNavigator.back]); articles open through [ShellNavigator.openArticle], which also
 * honours "Artikel in der App lesen".
 *
 * @param pagePadding bottom room for the floating chrome, for the pager pages.
 * @param pushedPadding bottom room for pushed screens (navigation bar, mini player).
 * @param openTodaySignal increments whenever "Heute" should scroll back to the top.
 */
@Composable
internal fun AppNavHost(
    navController: NavHostController,
    navigator: ShellNavigator,
    pagePadding: PaddingValues,
    pushedPadding: PaddingValues,
    openTodaySignal: Int,
    todayViewModel: TodayViewModel,
    modifier: Modifier = Modifier,
) {
    val settingsLink = LocalSettingsLink.current
    // A link into the settings (the weather card's "Blöcke ein- und ausblenden", a notice's
    // "Quellen"): the page of its category rises over whatever is on screen, and back returns there.
    LaunchedEffect(settingsLink, navigator) {
        snapshotFlow { settingsLink.pending }.filterNotNull().collect { target ->
            settingsLink.consume(target)
            val (category, focus) = SettingsLinks.destination(target)
            navigator.openSettings(category.name, focus?.name)
        }
    }
    NavHost(
        navController = navController,
        startDestination = MainRoute,
        modifier = modifier,
    ) {
        composable<MainRoute> { entry ->
            val top by navController.currentBackStackEntryAsState()
            MainPager(
                navigator = navigator,
                entry = entry,
                onTop = top?.isMain() ?: true,
                contentPadding = pagePadding,
                openTodaySignal = openTodaySignal,
                todayViewModel = todayViewModel,
            )
        }
        composable<ArticleRoute>(
            enterTransition = { slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeIn() },
            exitTransition = { fadeOut() },
            popEnterTransition = { fadeIn() },
            popExitTransition = { slideOutHorizontally(spring(stiffness = Spring.StiffnessMedium)) { it / 3 } + fadeOut() },
        ) { entry ->
            val route = entry.toRoute<ArticleRoute>()
            ArticleScreen(route = route, onBack = { navigator.back(entry) })
        }
        composable<DiscoverRoute>(
            enterTransition = { pushedEnter() },
            exitTransition = { fadeOut(spring(stiffness = Spring.StiffnessMedium)) },
            popEnterTransition = { fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) },
            popExitTransition = { pushedPopExit() },
        ) { entry ->
            DiscoverScreen(
                route = entry.toRoute<DiscoverRoute>(),
                contentPadding = pushedPadding,
                onBack = { navigator.back(entry) },
                onOpenArticle = { item -> navigator.openArticle(entry, item) },
                onOpenSearch = { query -> navigator.openSearch(query) },
                onCreateCustomTopic = { navigator.openSettings(SettingsCategory.TOPICS.name) },
            )
        }
        composable<SearchRoute>(
            enterTransition = { pushedEnter() },
            exitTransition = { fadeOut(spring(stiffness = Spring.StiffnessMedium)) },
            popEnterTransition = { fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) },
            popExitTransition = { pushedPopExit() },
        ) { entry ->
            SearchScreen(
                route = entry.toRoute<SearchRoute>(),
                contentPadding = pushedPadding,
                onBack = { navigator.back(entry) },
                onOpenArticle = { item -> navigator.openArticle(entry, item) },
                onOpenDiscover = { navigator.openDiscover() },
            )
        }
        composable<HistoryRoute>(
            enterTransition = { pushedEnter() },
            exitTransition = { fadeOut(spring(stiffness = Spring.StiffnessMedium)) },
            popEnterTransition = { fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) },
            popExitTransition = { pushedPopExit() },
        ) { entry ->
            HistoryScreen(
                contentPadding = pushedPadding,
                onBack = { navigator.back(entry) },
                onOpenArticle = { item -> navigator.openArticle(entry, item) },
            )
        }
        composable<FavoritesRoute>(
            enterTransition = { pushedEnter() },
            exitTransition = { fadeOut(spring(stiffness = Spring.StiffnessMedium)) },
            popEnterTransition = { fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) },
            popExitTransition = { pushedPopExit() },
        ) { entry ->
            FavoritesScreen(
                contentPadding = pushedPadding,
                onBack = { navigator.back(entry) },
                onOpenArticle = { item -> navigator.openArticle(entry, item) },
            )
        }
        composable<SettingsRoute>(
            enterTransition = { pushedEnter() },
            exitTransition = { fadeOut(spring(stiffness = Spring.StiffnessMedium)) },
            popEnterTransition = { fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) },
            popExitTransition = { pushedPopExit() },
        ) { entry ->
            val route = entry.toRoute<SettingsRoute>()
            // The view models of the settings page under it: one state for the list and its pages.
            val main = remember(entry) { navController.getBackStackEntry<MainRoute>() }
            SettingsCategoryScreen(
                category = SettingsCategory.of(route.category) ?: SettingsCategory.APP,
                focus = SettingsFocus.of(route.focus),
                contentPadding = pushedPadding,
                onBack = { navigator.back(entry) },
                onOpenDiscover = { navigator.openDiscover() },
                onOpenHistory = { navigator.openHistory() },
                viewModel = viewModel(viewModelStoreOwner = main, factory = SettingsViewModel.Factory),
                updateViewModel = viewModel(viewModelStoreOwner = main, factory = UpdateViewModel.Factory),
            )
        }
    }
}

/** Glass screens rise softly out of the page (a little scale, a fade) – the sky stays put. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.pushedEnter(): EnterTransition =
    scaleIn(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.94f) +
        fadeIn(spring(stiffness = Spring.StiffnessMediumLow))

/** …and sink back into it; with predictive back this follows the finger. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.pushedPopExit(): ExitTransition =
    scaleOut(spring(stiffness = Spring.StiffnessMedium), targetScale = 0.92f) +
        fadeOut(spring(stiffness = Spring.StiffnessMedium))

internal fun NavBackStackEntry.isMain(): Boolean = destination.hasRoute<MainRoute>()

/** The screen on top hides the sky (its own opaque surface): the article reader. */
internal fun NavBackStackEntry.coversSky(): Boolean = destination.hasRoute<ArticleRoute>()
