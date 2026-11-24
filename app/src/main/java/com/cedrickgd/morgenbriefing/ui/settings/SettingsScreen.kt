package com.cedrickgd.morgenbriefing.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Interests
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cedrickgd.morgenbriefing.i18n.LocalAppLanguage
import com.cedrickgd.morgenbriefing.i18n.listenStrings
import com.cedrickgd.morgenbriefing.i18n.settingsStrings
import com.cedrickgd.morgenbriefing.ui.glass.GlassCard
import com.cedrickgd.morgenbriefing.ui.glass.PageTitle
import com.cedrickgd.morgenbriefing.ui.glass.SkyTextInset
import com.cedrickgd.morgenbriefing.ui.glass.TopGlassBar
import com.cedrickgd.morgenbriefing.ui.glass.glassContent
import com.cedrickgd.morgenbriefing.ui.shell.reportChromeScroll
import com.cedrickgd.morgenbriefing.ui.theme.rememberReduceMotion
import com.cedrickgd.morgenbriefing.util.KeepListEndAboveChrome
import com.cedrickgd.morgenbriefing.util.SystemIntents
import com.cedrickgd.morgenbriefing.util.SystemStatus
import com.cedrickgd.morgenbriefing.util.bottomContentInset
import com.cedrickgd.morgenbriefing.util.horizontalSafeDrawing
import com.cedrickgd.morgenbriefing.util.pageSideInset
import com.cedrickgd.morgenbriefing.util.rememberNotificationPermissionRequester
import kotlinx.coroutines.launch

/**
 * Page "Einstellungen" (docs/DESIGN.md §4, §7): transparent over the sky, the page title under
 * the status bar and a frosted top bar once it scrolled away. The page is a short list, like the
 * settings of the phone: one row per category (icon tile, name, one line with the current
 * values, chevron), grouped in a few glass cards ([SettingsGroups]). A row opens the category's
 * own page ([SettingsCategoryScreen]). The status card stands above the list only while the
 * morning notification needs something from the user; otherwise its sentence is the line under
 * "Morgenbriefing".
 *
 * @param onOpenCategory opens the page of a category over the pager.
 */
@Composable
internal fun SettingsScreen(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onOpenCategory: (SettingsCategory) -> Unit = {},
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
    updateViewModel: UpdateViewModel = viewModel(factory = UpdateViewModel.Factory),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val blocked by viewModel.blockedDomains.collectAsStateWithLifecycle()
    val sourceStatus by viewModel.sourceStatus.collectAsStateWithLifecycle()
    val update by updateViewModel.state.collectAsStateWithLifecycle()

    val strings = settingsStrings()
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val reduceMotion = rememberReduceMotion()
    val stagger = rememberStagger(enabled = !reduceMotion)
    val now = rememberMinuteClock()

    val titleThresholdPx = with(LocalDensity.current) { TITLE_SCROLL_THRESHOLD.toPx() }
    val showTopBar by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > titleThresholdPx }
    }

    // The user fixes permissions in the system settings and comes back: re-check on resume.
    var status by remember { mutableStateOf(SystemStatus.read(context)) }
    LifecycleResumeEffect(context, updateViewModel) {
        status = SystemStatus.read(context)
        updateViewModel.onResume()
        onPauseOrDispose { updateViewModel.onPause() }
    }
    val requestNotifications = rememberNotificationPermissionRequester {
        status = SystemStatus.read(context)
    }

    KeepListEndAboveChrome(listState, bottomContentInset(contentPadding))

    val current = settings
    val listenTitle = listenStrings().settingsTitle

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .reportChromeScroll()
                // The floating glass above (bar, indicator, player) blurs this content.
                .glassContent()
                .horizontalSafeDrawing(),
            // Landscape and tablets: the cards stay a centred column.
            contentPadding = PaddingValues(
                start = SettingsGutter + pageSideInset(),
                end = SettingsGutter + pageSideInset(),
                bottom = bottomContentInset(contentPadding) + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(SettingsCardGap),
        ) {
            item(key = "title", contentType = "title") {
                PageTitle(
                    overline = strings.pageOverline,
                    title = strings.pageTitle,
                    modifier = Modifier
                        .staggerIn(stagger, "title", 0)
                        .padding(horizontal = SkyTextInset),
                )
            }
            if (current == null) {
                item(key = "loading", contentType = "loading") { HeroPlaceholder(Modifier.staggerIn(stagger, "loading", 1)) }
                return@LazyColumn
            }
            val items = statusItems(status, lang)
            val hero = briefingStatus(current, items, now, lang)
            val sources = SourcesLogic.overview(SourcesLogic.groups(current, blocked, lang), current.disabledFeeds, sourceStatus)
            val facts = SummaryFacts(
                briefing = hero.title,
                activeSources = sources.active,
                installedVersion = update.installedVersion,
                updateVersion = (update.phase as? UpdatePhase.Available)?.release?.version,
            )
            // Switched off is the user's choice and all set needs no card: only open problems do.
            if (current.notificationsEnabled && !hero.ready) {
                item(key = "hero", contentType = "hero") {
                    StatusHero(
                        hero = hero,
                        enabled = true,
                        items = items,
                        reduceMotion = reduceMotion,
                        onPill = { item ->
                            when (item.level) {
                                StatusLevel.ATTENTION -> fixStatus(item, context, requestNotifications)
                                StatusLevel.NEUTRAL, StatusLevel.OK -> onOpenCategory(SettingsCategory.BRIEFING)
                            }
                        },
                        onOpenAppDetails = { SystemIntents.openAppDetails(context) },
                        modifier = Modifier.staggerIn(stagger, "hero", 1),
                    )
                }
            }
            SettingsGroups.ALL.forEachIndexed { index, group ->
                item(key = "group-$index", contentType = "group") {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggerIn(stagger, "group-$index", index + 2),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        group.forEachIndexed { row, category ->
                            key(category) {
                                if (row > 0) RowDivider(Modifier.padding(end = 16.dp), inset = CategoryTextInset)
                                val (icon, tint) = categoryIcon(category)
                                CategoryRow(
                                    icon = icon,
                                    tint = tint,
                                    title = CategoryText.title(category, listenTitle, lang),
                                    attention = category == SettingsCategory.SOURCES && sources.failing > 0,
                                    summary = CategoryText.summary(category, current, facts, lang),
                                    onClick = { onOpenCategory(category) },
                                )
                            }
                        }
                    }
                }
            }
            item(key = "footer", contentType = "footer") { SettingsFooter() }
        }
        TopGlassBar(
            title = strings.pageTitle,
            visible = showTopBar,
            onTap = { scope.launch { if (reduceMotion) listState.scrollToItem(0) else listState.animateScrollToItem(0) } },
        )
    }
}

/**
 * The symbol of a category and the colour of its tile: the accent family of the theme, and the
 * warm sun of the day window for the weather.
 */
@Composable
private fun categoryIcon(category: SettingsCategory): Pair<ImageVector, Color> {
    val colors = MaterialTheme.colorScheme
    return when (category) {
        SettingsCategory.BRIEFING -> Icons.Rounded.AlarmOn to colors.primary
        SettingsCategory.WEATHER -> Icons.Rounded.WbSunny to SunTint
        SettingsCategory.TOPICS -> Icons.Rounded.Interests to colors.tertiary
        SettingsCategory.SOURCES -> Icons.Rounded.RssFeed to colors.secondary
        SettingsCategory.FEED -> Icons.AutoMirrored.Rounded.Article to colors.primary
        SettingsCategory.LISTEN -> Icons.Rounded.RecordVoiceOver to colors.tertiary
        SettingsCategory.LANGUAGE -> Icons.Rounded.Translate to colors.secondary
        SettingsCategory.LOOK -> Icons.Rounded.Palette to colors.primary
        SettingsCategory.APP -> Icons.Rounded.Info to colors.secondary
    }
}

private val TITLE_SCROLL_THRESHOLD = 72.dp
private val SunTint = Color(0xFFE8744A)
