package com.cedrickgd.morgenbriefing.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cedrickgd.morgenbriefing.data.model.AccentId
import com.cedrickgd.morgenbriefing.data.model.AppSettings
import com.cedrickgd.morgenbriefing.data.model.EffectsMode
import com.cedrickgd.morgenbriefing.data.model.SourceStatus
import com.cedrickgd.morgenbriefing.data.model.ThemeMode
import com.cedrickgd.morgenbriefing.data.model.Topics
import com.cedrickgd.morgenbriefing.data.model.WeatherCard
import com.cedrickgd.morgenbriefing.data.model.WeatherSnapshot
import com.cedrickgd.morgenbriefing.i18n.AppLanguage
import com.cedrickgd.morgenbriefing.i18n.LocalAppLanguage
import com.cedrickgd.morgenbriefing.i18n.commonStrings
import com.cedrickgd.morgenbriefing.i18n.listenStrings
import com.cedrickgd.morgenbriefing.i18n.settingsStrings
import com.cedrickgd.morgenbriefing.notify.MorningWorker
import com.cedrickgd.morgenbriefing.perf.TierAssessment
import com.cedrickgd.morgenbriefing.ui.discover.PushedBarHeight
import com.cedrickgd.morgenbriefing.ui.discover.PushedTopBar
import com.cedrickgd.morgenbriefing.ui.glass.glassContent
import com.cedrickgd.morgenbriefing.ui.history.rememberSolidBar
import com.cedrickgd.morgenbriefing.ui.shell.reportChromeScroll
import com.cedrickgd.morgenbriefing.ui.theme.rememberReduceMotion
import com.cedrickgd.morgenbriefing.util.SystemIntents
import com.cedrickgd.morgenbriefing.util.SystemStatus
import com.cedrickgd.morgenbriefing.util.horizontalSafeDrawing
import com.cedrickgd.morgenbriefing.util.pageSideInset
import com.cedrickgd.morgenbriefing.util.rememberLinkActions
import com.cedrickgd.morgenbriefing.util.rememberNotificationPermissionRequester
import com.cedrickgd.morgenbriefing.util.statusBarTop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

/** Dialogs and sheets of a category page; saveable so they survive rotation. */
private enum class SettingsDialog { TIME, HOME_PLACE, DAY_PLACE, LOCAL_PLACE, NEWS_REGION, NEWS_LANGUAGE, ADD_FEED, NEW_TOPIC, EDIT_TOPIC, DELETE_TOPIC, REGION }

/**
 * The page of one settings category (docs/DESIGN.md §7 "Einstellungen"), pushed over the pager
 * like "Themen entdecken": glass over the sky, a round back button, the category's name in serif
 * and under it only this category's cards ([SettingsCategory.blocks]). Every change is saved
 * immediately; every text follows the interface language. The dialogs and sheets of the cards
 * live here, so they survive rotation with the page.
 *
 * @param focus where a link into the page starts it: the home place picker, the weather switches.
 * @param contentPadding bottom room for the navigation bar and the mini player.
 * @param onOpenDiscover opens the "Themen entdecken" screen (categories, sub-topics, places).
 * @param viewModel the settings' view model; the caller passes the one of the settings page, so
 *   the list and its pages share one state (and a running update survives leaving its page).
 */
@Composable
internal fun SettingsCategoryScreen(
    category: SettingsCategory,
    focus: SettingsFocus?,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDiscover: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
    updateViewModel: UpdateViewModel = viewModel(factory = UpdateViewModel.Factory),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val placeSearch by viewModel.placeSearch.collectAsStateWithLifecycle()
    val location by viewModel.location.collectAsStateWithLifecycle()
    val addFeed by viewModel.addFeed.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val weatherLoading by viewModel.weatherLoading.collectAsStateWithLifecycle()
    val sourceStatus by viewModel.sourceStatus.collectAsStateWithLifecycle()
    val blocked by viewModel.blockedDomains.collectAsStateWithLifecycle()
    val deviceTier by viewModel.deviceTier.collectAsStateWithLifecycle()
    val update by updateViewModel.state.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()

    val strings = settingsStrings()
    val language = LocalAppLanguage.current
    val latestLanguage by rememberUpdatedState(language)
    val context = LocalContext.current
    val links = rememberLinkActions()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val reduceMotion = rememberReduceMotion()
    val stagger = rememberStagger(enabled = !reduceMotion)
    val now = rememberMinuteClock()
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    // The topic a dialog is about (its id), saveable like the dialog itself.
    var dialogTopicId by rememberSaveable { mutableStateOf<String?>(null) }
    var expandedSources by rememberSaveable { mutableStateOf(emptySet<String>()) }

    val topBar = statusBarTop() + PushedBarHeight
    val topBarPx = with(LocalDensity.current) { topBar.toPx() }
    val title = CategoryText.title(category, listenStrings().settingsTitle, language)

    // The user fixes permissions in the system settings and comes back: re-check on resume.
    var status by remember { mutableStateOf(SystemStatus.read(context)) }
    LifecycleResumeEffect(context, updateViewModel, viewModel) {
        status = SystemStatus.read(context)
        updateViewModel.onResume()
        // Fresh weather for the place cards, where they are shown.
        if (category == SettingsCategory.WEATHER) viewModel.onResume()
        onPauseOrDispose { updateViewModel.onPause() }
    }
    val requestNotifications = rememberNotificationPermissionRequester {
        status = SystemStatus.read(context)
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbar.showSnackbar(it.text(latestLanguage)) }
    }

    val current = settings
    val keys = listOf(SettingsBlocks.TITLE) + if (current == null) listOf(SettingsBlocks.LOADING) else category.blocks

    fun scrollTo(key: String) {
        val index = keys.indexOf(key)
        if (index < 0) return
        scope.launch {
            val offset = -topBarPx.toInt()
            if (reduceMotion) listState.scrollToItem(index, offset) else listState.animateScrollToItem(index, offset)
        }
    }

    fun openPlacePicker(target: PlaceTarget) {
        viewModel.resetPlaceSearch()
        dialog = when (target) {
            PlaceTarget.HOME -> SettingsDialog.HOME_PLACE
            PlaceTarget.DAY -> SettingsDialog.DAY_PLACE
            PlaceTarget.LOCAL -> SettingsDialog.LOCAL_PLACE
        }
    }

    fun openAddFeed(topicId: String) {
        viewModel.resetAddFeed()
        dialogTopicId = topicId
        dialog = SettingsDialog.ADD_FEED
    }

    // A link led here: start where it points, once (not again after a rotation).
    var focusHandled by rememberSaveable { mutableStateOf(false) }
    val ready = current != null
    LaunchedEffect(ready, focus) {
        if (!ready || focusHandled) return@LaunchedEffect
        focusHandled = true
        when (focus) {
            SettingsFocus.HOME_PLACE -> openPlacePicker(PlaceTarget.HOME)
            SettingsFocus.WEATHER_BLOCKS -> {
                // Let the page rise before it scrolls.
                delay(LINK_SETTLE_MS)
                scrollTo(SettingsBlocks.WEATHER_CARDS)
            }
            null -> Unit
        }
    }

    val onTestNotification: () -> Unit = {
        if (!status.canNotify) {
            scope.launch {
                val result = snackbar.showSnackbar(
                    message = strings.testNeedsPermission,
                    actionLabel = strings.allow,
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) requestNotifications()
            }
        } else {
            val queued = try {
                MorningWorker.enqueue(context.applicationContext, force = true)
                true
            } catch (e: IllegalStateException) {
                false
            }
            scope.launch { snackbar.showSnackbar(if (queued) strings.testQueued else strings.testFailed) }
        }
    }

    val onPill: (StatusItem) -> Unit = { item ->
        when (item.level) {
            StatusLevel.ATTENTION -> fixStatus(item, context, requestNotifications)
            StatusLevel.NEUTRAL, StatusLevel.OK -> scrollTo(SettingsBlocks.BRIEFING)
        }
    }

    val updateActions = UpdateCardActions(
        onCheck = updateViewModel::check,
        onDownload = updateViewModel::downloadAndInstall,
        onCancel = updateViewModel::cancel,
        onInstall = { ready -> updateViewModel.install(ready.release, ready.apk) },
        onAllowInstall = {
            if (!updateViewModel.openInstallPermission()) {
                scope.launch { snackbar.showSnackbar(strings.settingOpenFailed) }
            }
        },
        onDismissError = updateViewModel::dismissError,
    )

    val sourcesActions = SourcesActions(
        onSourceEnabled = viewModel::setSourceEnabled,
        onEnableAll = viewModel::enableAllSources,
        onAddFeed = { topic -> openAddFeed(topic.id) },
        onRemoveFeed = viewModel::removeCustomFeed,
        onEditTopic = { topic ->
            dialogTopicId = topic.id
            dialog = SettingsDialog.EDIT_TOPIC
        },
        onDeleteTopic = { topic ->
            dialogTopicId = topic.id
            dialog = SettingsDialog.DELETE_TOPIC
        },
        onInternationalSources = viewModel::setInternationalSources,
        onEnglishSources = viewModel::setEnglishSources,
    )

    val topicsActions = TopicsActions(
        onOpenDiscover = onOpenDiscover,
        onUnfollow = viewModel::unfollow,
        onFollow = viewModel::follow,
        onReorder = viewModel::reorderFollowed,
        onAddTopic = {
            dialogTopicId = null
            dialog = SettingsDialog.NEW_TOPIC
        },
        onEditTopic = { topic ->
            dialogTopicId = topic.id
            dialog = SettingsDialog.EDIT_TOPIC
        },
    )

    val feedActions = FeedCardActions(
        onSectionSize = viewModel::setSectionSize,
        onNewsAge = viewModel::setNewsAge,
        onShowImages = viewModel::setShowImages,
        onReadInApp = viewModel::setReadInApp,
        onReadableOnly = viewModel::setReadableOnly,
        onPrefetch = viewModel::setPrefetch,
        onHideRead = viewModel::setHideRead,
        onHideLong = viewModel::setHideLong,
        onOpenHistory = onOpenHistory,
    )

    val listenActions = ListenCardActions(
        onEngine = viewModel::setListenEngine,
        onLanguage = viewModel::setListenLanguage,
        onPreference = viewModel::setVoicePreference,
        onVoice = viewModel::setVoice,
        onRate = viewModel::setListenRate,
        onPitch = viewModel::setListenPitch,
        onOfflineOnly = viewModel::setListenOfflineOnly,
    )

    // After process death the saved position points into the real cards, and measuring the
    // loading item first would clamp it: until the settings are known, the list runs on a state
    // of its own and the saved one is attached with the real cards.
    val loadingListState = remember { LazyListState() }
    val side = SettingsGutter + pageSideInset()
    val bottom = contentPadding.calculateBottomPadding()

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = if (current == null) loadingListState else listState,
            modifier = Modifier
                .fillMaxSize()
                // Edge-to-edge, the window no longer shrinks for the keyboard: the list does.
                .imePadding()
                .reportChromeScroll()
                // The floating glass above (bar, player) blurs this content.
                .glassContent()
                .horizontalSafeDrawing(),
            contentPadding = PaddingValues(start = side, end = side, top = topBar, bottom = bottom + 32.dp),
            verticalArrangement = Arrangement.spacedBy(SettingsCardGap),
        ) {
            items(keys, key = { it }, contentType = { it }) { key ->
                val enter = Modifier
                    .fillMaxWidth()
                    .staggerIn(stagger, key, keys.indexOf(key))
                when {
                    key == SettingsBlocks.TITLE -> SettingsHeading(title, enter)
                    current == null -> HeroPlaceholder(enter)
                    else -> SettingsBlock(
                        key = key,
                        settings = current,
                        modifier = enter,
                        content = BlockContent(
                            status = status,
                            now = now,
                            weather = weather,
                            weatherLoading = weatherLoading,
                            update = update,
                            reduceMotion = reduceMotion,
                            expandedSources = expandedSources,
                            sourceStatus = sourceStatus,
                            blocked = blocked,
                            deviceTier = deviceTier,
                            readCount = history.readCount,
                            hiddenCount = history.hiddenCount,
                        ),
                        callbacks = BlockCallbacks(
                            onPill = onPill,
                            onOpenAppDetails = { SystemIntents.openAppDetails(context) },
                            onLanguage = viewModel::setUiLanguage,
                            onOpenNewsRegion = { dialog = SettingsDialog.NEWS_REGION },
                            onOpenNewsLanguage = { dialog = SettingsDialog.NEWS_LANGUAGE },
                            onPickRegion = { dialog = SettingsDialog.REGION },
                            onAddLocalPlace = { openPlacePicker(PlaceTarget.LOCAL) },
                            onRemoveLocalPlace = viewModel::removeLocalPlace,
                            onNotificationsToggle = { enabled ->
                                viewModel.setNotificationsEnabled(enabled)
                                if (enabled && !status.canNotify) requestNotifications()
                            },
                            onEditTime = { dialog = SettingsDialog.TIME },
                            onTestNotification = onTestNotification,
                            onThemeMode = viewModel::setThemeMode,
                            onAccent = viewModel::setAccent,
                            onEffects = viewModel::setEffects,
                            topics = topicsActions,
                            sources = sourcesActions,
                            onToggleSourcesExpanded = { id -> expandedSources = if (id in expandedSources) expandedSources - id else expandedSources + id },
                            feed = feedActions,
                            listen = listenActions,
                            onWeatherCard = viewModel::setWeatherCard,
                            onEditPlace = ::openPlacePicker,
                            onDayWindow = viewModel::setDayWindow,
                            update = updateActions,
                            onOpenLink = links::open,
                        ),
                        listState = listState,
                        topObstruction = topBarPx,
                    )
                }
            }
        }
        PushedTopBar(
            title = title,
            solid = rememberSolidBar(if (current == null) loadingListState else listState),
            backLabel = commonStrings().back,
            onBack = onBack,
        )
        GlassSnackbarHost(
            state = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .horizontalSafeDrawing()
                .imePadding()
                .padding(bottom = bottom + 12.dp),
        )
    }

    current ?: return
    val dialogTopic = dialogTopicId?.let { Topics.resolve(it, current) }
    when (dialog) {
        SettingsDialog.TIME -> NotifyTimeDialog(
            hour = current.notifyHour,
            minute = current.notifyMinute,
            onDismiss = { dialog = null },
            onConfirm = { hour, minute ->
                dialog = null
                viewModel.setNotifyTime(hour, minute)
            },
        )

        SettingsDialog.HOME_PLACE, SettingsDialog.DAY_PLACE, SettingsDialog.LOCAL_PLACE -> {
            val target = when (dialog) {
                SettingsDialog.HOME_PLACE -> PlaceTarget.HOME
                SettingsDialog.DAY_PLACE -> PlaceTarget.DAY
                else -> PlaceTarget.LOCAL
            }
            PlacePickerSheet(
                target = target,
                current = when (target) {
                    PlaceTarget.HOME -> current.home
                    PlaceTarget.DAY -> current.day
                    PlaceTarget.LOCAL -> null
                },
                germanEdition = EditionChange.showsRegionPresets(current.edition),
                search = placeSearch,
                location = location,
                onQueryChange = viewModel::onPlaceQueryChange,
                onUseLocation = {
                    viewModel.useCurrentLocation(needsTown = target == PlaceTarget.LOCAL) { place ->
                        dialog = null
                        viewModel.setPlace(target, place)
                    }
                },
                onPick = { place ->
                    dialog = null
                    viewModel.setPlace(target, place)
                },
                onDismiss = {
                    dialog = null
                    // Also stops a running "Mein Standort" lookup, so the place cannot change later.
                    viewModel.resetPlaceSearch()
                },
            )
        }

        SettingsDialog.NEWS_REGION -> NewsRegionPickerSheet(
            current = current.edition,
            onPick = { country ->
                dialog = null
                viewModel.setNewsRegion(country)
            },
            onDismiss = { dialog = null },
        )

        SettingsDialog.NEWS_LANGUAGE -> NewsLanguagePickerSheet(
            current = current.edition,
            onPick = { language ->
                dialog = null
                viewModel.setNewsLanguage(language)
            },
            onDismiss = { dialog = null },
        )

        SettingsDialog.ADD_FEED -> dialogTopic?.let { topic ->
            AddFeedDialog(
                topic = topic,
                state = addFeed,
                onLookUp = viewModel::lookUpFeed,
                onSave = { name -> viewModel.saveFoundFeed(topic.id, name) },
                onDismiss = {
                    dialog = null
                    viewModel.resetAddFeed()
                },
            )
        }

        SettingsDialog.NEW_TOPIC -> CustomTopicDialog(
            topic = null,
            onConfirm = { draft ->
                dialog = null
                viewModel.addCustomTopic(draft) { id ->
                    // A feed topic is empty until it has a feed: ask for the first one right away.
                    if (draft.content == TopicContent.FEEDS) openAddFeed(id)
                }
            },
            onDismiss = { dialog = null },
        )

        SettingsDialog.EDIT_TOPIC -> dialogTopic?.let { topic ->
            CustomTopicDialog(
                topic = topic,
                onConfirm = { draft ->
                    dialog = null
                    viewModel.updateCustomTopic(topic.id, draft)
                },
                onDismiss = { dialog = null },
            )
        }

        SettingsDialog.DELETE_TOPIC -> dialogTopic?.let { topic ->
            DeleteTopicDialog(
                topic = topic,
                onConfirm = {
                    dialog = null
                    expandedSources = expandedSources - topic.id
                    viewModel.deleteCustomTopic(topic.id)
                },
                onDismiss = { dialog = null },
            )
        }

        SettingsDialog.REGION -> RegionPickerDialog(
            current = current.region,
            onPick = { region ->
                dialog = null
                viewModel.setRegion(region.key)
            },
            onDismiss = { dialog = null },
        )

        null -> Unit
    }
}

/** Values every block may need, bundled to keep [SettingsBlock]'s signature readable. */
private class BlockContent(
    val status: SystemStatus,
    val now: ZonedDateTime,
    val weather: WeatherSnapshot?,
    val weatherLoading: Boolean,
    val update: UpdatePanelState,
    val reduceMotion: Boolean,
    val expandedSources: Set<String>,
    val sourceStatus: Map<String, SourceStatus>,
    val blocked: Set<String>,
    val deviceTier: TierAssessment?,
    /** Stories in "Gelesen & ausgeblendet". */
    val readCount: Int = 0,
    val hiddenCount: Int = 0,
)

/** Callbacks of the blocks. */
private class BlockCallbacks(
    val onPill: (StatusItem) -> Unit,
    val onOpenAppDetails: () -> Unit,
    val onLanguage: (AppLanguage?) -> Unit,
    val onOpenNewsRegion: () -> Unit,
    val onOpenNewsLanguage: () -> Unit,
    val onPickRegion: () -> Unit,
    val onAddLocalPlace: () -> Unit,
    val onRemoveLocalPlace: (String) -> Unit,
    val onNotificationsToggle: (Boolean) -> Unit,
    val onEditTime: () -> Unit,
    val onTestNotification: () -> Unit,
    val onThemeMode: (ThemeMode) -> Unit,
    val onAccent: (AccentId) -> Unit,
    val onEffects: (EffectsMode) -> Unit,
    val topics: TopicsActions,
    val sources: SourcesActions,
    val onToggleSourcesExpanded: (String) -> Unit,
    val feed: FeedCardActions,
    val listen: ListenCardActions,
    val onWeatherCard: (WeatherCard, Boolean) -> Unit,
    val onEditPlace: (PlaceTarget) -> Unit,
    val onDayWindow: (Int, Int) -> Unit,
    val update: UpdateCardActions,
    val onOpenLink: (String) -> Unit,
)

/** One card of a category page. */
@Composable
private fun SettingsBlock(
    key: String,
    settings: AppSettings,
    modifier: Modifier,
    content: BlockContent,
    callbacks: BlockCallbacks,
    listState: LazyListState,
    topObstruction: Float,
) {
    val lang = LocalAppLanguage.current
    when (key) {
        SettingsBlocks.HERO -> {
            val items = remember(content.status, lang) { statusItems(content.status, lang) }
            StatusHero(
                hero = briefingStatus(settings, items, content.now, lang),
                enabled = settings.notificationsEnabled,
                items = items,
                reduceMotion = content.reduceMotion,
                onPill = callbacks.onPill,
                onOpenAppDetails = callbacks.onOpenAppDetails,
                modifier = modifier,
            )
        }
        SettingsBlocks.LANGUAGE -> LanguageEditionCard(
            settings = settings,
            onLanguage = callbacks.onLanguage,
            onOpenNewsRegion = callbacks.onOpenNewsRegion,
            onOpenNewsLanguage = callbacks.onOpenNewsLanguage,
            onPickRegion = callbacks.onPickRegion,
            modifier = modifier,
        )
        SettingsBlocks.LOCAL -> LocalNewsCard(
            settings = settings,
            onAddPlace = callbacks.onAddLocalPlace,
            onRemovePlace = callbacks.onRemoveLocalPlace,
            onFollowPlace = callbacks.topics.onFollow,
            reduceMotion = content.reduceMotion,
            modifier = modifier,
        )
        SettingsBlocks.BRIEFING -> BriefingCard(
            settings = settings,
            now = content.now,
            reduceMotion = content.reduceMotion,
            onToggle = callbacks.onNotificationsToggle,
            onEditTime = callbacks.onEditTime,
            onTest = callbacks.onTestNotification,
            modifier = modifier,
        )
        SettingsBlocks.TOPICS -> FollowedTopicsPanel(
            settings = settings,
            reduceMotion = content.reduceMotion,
            listState = listState,
            listItemKey = SettingsBlocks.TOPICS,
            topObstruction = topObstruction,
            actions = callbacks.topics,
            modifier = modifier,
        )
        SettingsBlocks.SOURCES -> SourcesSection(
            settings = settings,
            blocked = content.blocked,
            status = content.sourceStatus,
            expanded = content.expandedSources,
            onToggleExpanded = callbacks.onToggleSourcesExpanded,
            actions = callbacks.sources,
            modifier = modifier,
        )
        SettingsBlocks.FEED -> FeedCard(
            settings = settings,
            actions = callbacks.feed,
            modifier = modifier,
            readCount = content.readCount,
            hiddenCount = content.hiddenCount,
        )
        SettingsBlocks.LISTEN -> ListenCard(settings = settings, actions = callbacks.listen, modifier = modifier)
        SettingsBlocks.LOOK -> AppearanceCard(
            themeMode = settings.themeMode,
            accent = settings.accent,
            effects = settings.effects,
            deviceTier = content.deviceTier,
            onThemeMode = callbacks.onThemeMode,
            onAccent = callbacks.onAccent,
            onEffects = callbacks.onEffects,
            modifier = modifier,
        )
        SettingsBlocks.PLACES -> {
            val (home, day) = remember(content.weather, settings.home, settings.day, content.now, lang) {
                placeWeather(content.weather, settings.home, settings.day, content.now, lang)
            }
            PlacesSection(
                settings = settings,
                homeWeather = home,
                dayWeather = day,
                weatherLoading = content.weatherLoading,
                onEditPlace = callbacks.onEditPlace,
                onDayWindow = callbacks.onDayWindow,
                modifier = modifier,
            )
        }
        SettingsBlocks.WEATHER_CARDS -> WeatherCardsCard(settings = settings, onToggle = callbacks.onWeatherCard, modifier = modifier)
        SettingsBlocks.APP -> AppHeaderCard(installedVersion = content.update.installedVersion, modifier = modifier)
        SettingsBlocks.UPDATE -> UpdateCard(
            state = content.update,
            reduceMotion = content.reduceMotion,
            actions = callbacks.update,
            modifier = modifier,
        )
        SettingsBlocks.LINKS -> LinksCard(onOpen = callbacks.onOpenLink, modifier = modifier)
    }
}

/** Lets the page rise over the pager before a link scrolls it. */
private const val LINK_SETTLE_MS = 380L
