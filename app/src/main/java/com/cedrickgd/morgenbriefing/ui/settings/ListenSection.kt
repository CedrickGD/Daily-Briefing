package com.cedrickgd.morgenbriefing.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cedrickgd.morgenbriefing.container
import com.cedrickgd.morgenbriefing.data.model.AppSettings
import com.cedrickgd.morgenbriefing.data.model.ListenSettings
import com.cedrickgd.morgenbriefing.data.model.VoicePreference
import com.cedrickgd.morgenbriefing.i18n.ListenStrings
import com.cedrickgd.morgenbriefing.i18n.LocalAppLanguage
import com.cedrickgd.morgenbriefing.i18n.commonStrings
import com.cedrickgd.morgenbriefing.i18n.listenStrings
import com.cedrickgd.morgenbriefing.listen
import com.cedrickgd.morgenbriefing.listen.ListenBars
import com.cedrickgd.morgenbriefing.listen.ListenLanguages
import com.cedrickgd.morgenbriefing.listen.ListenVoices
import com.cedrickgd.morgenbriefing.listen.NeuralDownload
import com.cedrickgd.morgenbriefing.listen.NeuralRuntime
import com.cedrickgd.morgenbriefing.listen.NeuralStatus
import com.cedrickgd.morgenbriefing.listen.NeuralVoice
import com.cedrickgd.morgenbriefing.listen.NeuralVoiceCatalog
import com.cedrickgd.morgenbriefing.listen.OnlineVoiceCatalog
import com.cedrickgd.morgenbriefing.listen.PickerVoice
import com.cedrickgd.morgenbriefing.listen.VoiceInfo
import com.cedrickgd.morgenbriefing.listen.VoiceKind
import com.cedrickgd.morgenbriefing.listen.VoiceMeans
import com.cedrickgd.morgenbriefing.listen.VoicePicker
import com.cedrickgd.morgenbriefing.listen.VoicePickerModel
import com.cedrickgd.morgenbriefing.listen.VoiceRoute
import com.cedrickgd.morgenbriefing.perf.DeviceTier
import com.cedrickgd.morgenbriefing.ui.glass.GlassCard
import com.cedrickgd.morgenbriefing.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/** Callbacks of the "Vorlesen" card; every change is stored and applied by the listen controller. */
internal class ListenCardActions(
    val onEngine: (String?) -> Unit,
    val onLanguage: (String?) -> Unit,
    val onPreference: (VoicePreference, language: String) -> Unit,
    val onVoice: (language: String, name: String?) -> Unit,
    val onRate: (Float) -> Unit,
    val onPitch: (Float) -> Unit,
    val onOfflineOnly: (Boolean) -> Unit,
)

/**
 * Settings section "Vorlesen", one card for everything about the voice:
 *
 * 1. One voice picker per reading language. Closed it is a single row naming the voice that reads;
 *    open it lists every kind together, each with a small tag (online, on the device, the phone's
 *    own), a sample button, and for voices to download their size, progress, failure and retry.
 * 2. "Nur offline vorlesen": the one switch that keeps every text on the phone.
 * 3. Speed and pitch.
 * 4. The reading language (automatic or fixed).
 * 5. "Quellen & Lizenzen", closed until asked for.
 *
 * Showing the card loads no speech library: stored voices are listed from the catalog and the
 * files on disk; the library loads when one of them reads or plays its sample.
 */
@Composable
internal fun ListenCard(settings: AppSettings, actions: ListenCardActions, modifier: Modifier = Modifier) {
    if (LocalInspectionMode.current) return
    val context = LocalContext.current
    val controller = remember(context) { context.listen }
    val container = remember(context) { context.container }
    val voices by controller.voices.collectAsStateWithLifecycle()
    val reading by controller.state.collectAsStateWithLifecycle()
    val stored by container.neuralVoices.state.collectAsStateWithLifecycle()
    // Every time the card is on screen (and after installing voices): fresh engines and voices.
    LifecycleResumeEffect(controller) {
        controller.refreshVoices()
        onPauseOrDispose { }
    }
    // The connection decides what "Automatisch" reads with; looked at every few seconds while the card shows.
    val online by produceState(initialValue = container.network.isOnline()) {
        while (true) {
            value = container.network.isOnline()
            delay(CONNECTION_CHECK_MS)
        }
    }
    val metered by produceState(initialValue = false, online) { value = online && !container.network.isUnmetered() }
    val deviceVoices = remember(context) { NeuralRuntime.supported(context) }
    val tier by container.performance.assessment.collectAsStateWithLifecycle()

    val strings = listenStrings()
    val listen = settings.listen
    val languages = remember(settings) { ListenLanguages.voiceLanguages(settings) }
    val means = remember(online, stored.installed, deviceVoices, tier, voices.broken) {
        VoiceMeans(
            online = online,
            installed = stored.installed,
            deviceVoices = deviceVoices,
            slowPhone = container.performance.hardwareTier == DeviceTier.LOW,
            broken = voices.broken,
        )
    }
    val models = remember(languages, listen, means, voices.voices, stored) {
        languages.map { language ->
            VoicePicker.build(language, listen, means, voices.voices, stored, ListenLanguages.preferredCountry(language, settings.edition))
        }
    }

    // 16 dp inside, like the cards of the settings pages: the card is the whole content of "Vorlesen".
    GlassCard(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        models.forEachIndexed { index, model ->
            if (index > 0) Spacer(Modifier.height(4.dp))
            VoicePickerBlock(
                model = model,
                listen = listen,
                voices = voices,
                metered = metered,
                strings = strings,
                onVoice = { key -> actions.onVoice(model.language, key) },
                onPreference = { actions.onPreference(it, model.language) },
                onPreview = { key -> controller.preview(model.language, key, listen.rate, listen.pitch) },
                onDownload = controller::downloadNeural,
                onCancel = controller::cancelNeural,
                onDelete = controller::deleteNeural,
                onEngine = actions.onEngine,
                onRetryVoices = controller::refreshVoices,
                onInstall = { controller.openVoiceInstaller(context, model.language) },
            )
        }

        SectionDivider()
        ToggleRow(
            title = strings.offlineOnlyTitle,
            subtitle = if (listen.offlineOnly) strings.offlineOnlyOn else strings.offlineOnlyOff,
            checked = listen.offlineOnly,
            onCheckedChange = actions.onOfflineOnly,
        )

        SectionDivider()
        // The sample after a change uses the voice the main language reads with.
        val sample = models.first()
        SpeedAndPitch(
            listen = listen,
            strings = strings,
            onRate = { rate ->
                actions.onRate(rate)
                // While an article plays, the article itself is the preview.
                if (!reading.speaking) controller.preview(sample.language, sample.selected.key, rate, listen.pitch)
            },
            onPitch = { pitch ->
                actions.onPitch(pitch)
                if (!reading.speaking) controller.preview(sample.language, sample.selected.key, listen.rate, pitch)
            },
        )

        SectionDivider()
        LanguageChoice(settings = settings, strings = strings, onLanguage = actions.onLanguage)

        SectionDivider()
        Sources(languages = languages, deviceVoices = deviceVoices, offlineOnly = listen.offlineOnly, strings = strings)
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
}

// ---- Voice picker ----

/**
 * The picker of one language: a row that names the voice reading now and opens the list below it.
 * The list is one radio group over all kinds; the phone's own voices sit behind a second toggle,
 * because there are many of them and they are the plainest.
 */
@Composable
private fun VoicePickerBlock(
    model: VoicePickerModel,
    listen: ListenSettings,
    voices: ListenVoices,
    metered: Boolean,
    strings: ListenStrings,
    onVoice: (String?) -> Unit,
    onPreference: (VoicePreference) -> Unit,
    onPreview: (String?) -> Unit,
    onDownload: (NeuralVoice) -> Unit,
    onCancel: (NeuralVoice) -> Unit,
    onDelete: (NeuralVoice) -> Unit,
    onEngine: (String?) -> Unit,
    onRetryVoices: () -> Unit,
    onInstall: () -> Unit,
) {
    var open by rememberSaveable(model.language) { mutableStateOf(false) }
    val selected = model.selected
    val autoName = routeName(model.auto, model.autoPhone, strings)
    // Closed, the row names what reads now: the chosen voice, or "Automatisch" and its pick.
    val summary = when {
        selected == PickerVoice.Auto -> ListenStrings.details(strings.voiceAuto, autoName)
        selected.kind == model.reading.kind -> voiceTitle(selected, strings)
        // The chosen online voice cannot be reached: say who reads instead.
        else -> routeName(model.reading, model.readingPhone, strings)
    }

    DisclosureRow(
        open = open,
        onToggle = { open = !open },
        openLabel = strings.showVoices,
        closeLabel = strings.hideVoices,
    ) {
        Text(
            text = strings.voicesOverline(model.language),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        TagLine(tag = strings.kindName(model.reading.kind), detail = summary)
    }
    if (model.chosenMissing) {
        Note(strings.chosenVoiceMissing, icon = Icons.Rounded.WarningAmber, tint = StatusPalette.attention())
    }

    AnimatedVisibility(visible = open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Column(Modifier.selectableGroup()) {
            VoiceRow(
                title = strings.voiceAuto,
                selected = selected == PickerVoice.Auto,
                onSelect = { onVoice(null) },
                detail = { DetailText(strings.autoReadsWith(autoName)) },
                trailing = { PreviewButton(voices.previewing == ListenVoices.AUTO_VOICE, strings.previewVoice(strings.voiceAuto), strings.previewPlaying) { onPreview(null) } },
            )
            // Only where "Automatisch" has a choice to make, and only the genders some voice has.
            if (selected == PickerVoice.Auto && model.genders.size > 1) {
                PreferencePills(listen.voicePreference, strings, onPreference)
            }
            model.voices.forEach { voice ->
                when (voice) {
                    is PickerVoice.Online -> OnlineRow(voice, model, voices, strings, onVoice, onPreview)
                    is PickerVoice.Device -> DeviceRow(voice, selected == voice, voices, metered, strings, onVoice, onPreview, onDownload, onCancel, onDelete)
                    else -> Unit
                }
            }
            PhoneVoices(model, voices, strings, onVoice, onPreview, onEngine, onRetryVoices, onInstall)
        }
    }
}

/** "Tanja", "Thorsten" or "Stimme 2": the voice of [route] ([phone] = its entry when the phone's engine reads). */
private fun routeName(route: VoiceRoute, phone: PickerVoice.Phone?, strings: ListenStrings): String = when (route) {
    is VoiceRoute.Online -> route.voice.name
    is VoiceRoute.Device -> route.voice.name
    is VoiceRoute.Phone -> phone?.let { strings.voiceLabel(it.entry.number, gender = null, offline = it.entry.voice.offline).substringBefore(" · ") }
        ?: strings.kindName(VoiceKind.PHONE)
}

/** "Tanja · weiblich" or "Stimme 1 · weiblich · offline". */
private fun voiceTitle(voice: PickerVoice, strings: ListenStrings): String = when (voice) {
    PickerVoice.Auto -> strings.voiceAuto
    is PickerVoice.Online -> strings.neuralVoiceTitle(voice.voice.name, voice.voice.gender)
    is PickerVoice.Device -> strings.neuralVoiceTitle(voice.voice.name, voice.voice.gender)
    is PickerVoice.Phone -> strings.voiceLabel(voice.entry.number, voice.entry.gender, voice.entry.voice.offline)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreferencePills(preference: VoicePreference, strings: ListenStrings, onPreference: (VoicePreference) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .padding(start = ROW_INSET, bottom = 8.dp)
            .selectableGroup()
            .semantics { contentDescription = strings.preferenceOverline },
    ) {
        ChoicePill(strings.preferenceAny, selected = preference == VoicePreference.ANY, onClick = { onPreference(VoicePreference.ANY) })
        ChoicePill(strings.preferenceFemale, selected = preference == VoicePreference.FEMALE, onClick = { onPreference(VoicePreference.FEMALE) })
        ChoicePill(strings.preferenceMale, selected = preference == VoicePreference.MALE, onClick = { onPreference(VoicePreference.MALE) })
    }
}

@Composable
private fun OnlineRow(
    voice: PickerVoice.Online,
    model: VoicePickerModel,
    voices: ListenVoices,
    strings: ListenStrings,
    onVoice: (String?) -> Unit,
    onPreview: (String?) -> Unit,
) {
    val title = voiceTitle(voice, strings)
    // English has voices from the US and the UK: say which, where a language has several countries.
    val countries = remember(model.voices) { model.voices.filterIsInstance<PickerVoice.Online>().map { it.voice.country }.distinct() }
    val country = if (countries.size > 1) ListenStrings.countryName(voice.voice.country, LocalAppLanguage.current) else null
    VoiceRow(
        title = title,
        selected = model.selected == voice,
        onSelect = { onVoice(voice.key) },
        detail = {
            TagLine(strings.kindName(VoiceKind.ONLINE), country)
            if (voices.previewFailed == voice.key) DetailText(strings.previewNeedsInternet, StatusPalette.attention())
        },
        trailing = { PreviewButton(voices.previewing == voice.key, strings.previewVoice(title), strings.previewPlaying) { onPreview(voice.key) } },
    )
}

/**
 * A voice stored on the phone or waiting to be: installed it is a choice like any other (with a
 * delete button unless it ships with the app); otherwise the row itself starts the download and
 * shows where it stands, why it failed, and a button to try again.
 */
@Composable
private fun DeviceRow(
    voice: PickerVoice.Device,
    selected: Boolean,
    voices: ListenVoices,
    metered: Boolean,
    strings: ListenStrings,
    onVoice: (String?) -> Unit,
    onPreview: (String?) -> Unit,
    onDownload: (NeuralVoice) -> Unit,
    onCancel: (NeuralVoice) -> Unit,
    onDelete: (NeuralVoice) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val title = voiceTitle(voice, strings)
    val tag = strings.kindName(VoiceKind.DEVICE)
    val megabytes = megabytes(voice.voice.bytes)
    when (val status = voice.status) {
        is NeuralStatus.Installed -> VoiceRow(
            title = title,
            selected = selected,
            onSelect = { onVoice(voice.key) },
            detail = {
                TagLine(tag, if (status.bundled) strings.bundledVoice else null)
                if (voice.voice.id in voices.broken) DetailText(strings.voiceDoesNotLoad, StatusPalette.attention())
            },
            trailing = {
                PreviewButton(voices.previewing == voice.key, strings.previewVoice(title), strings.previewPlaying) { onPreview(voice.key) }
                if (!status.bundled) {
                    IconButton(onClick = { onDelete(voice.voice) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.neuralDelete(voice.voice.name), tint = colors.onSurfaceVariant)
                    }
                }
            },
        )
        is NeuralStatus.Downloading -> VoiceRow(
            title = title,
            selected = false,
            onSelect = null,
            detail = { DownloadProgress(status.download, strings) },
            trailing = {
                IconButton(onClick = { onCancel(voice.voice) }, enabled = !status.download.unpacking) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.neuralCancel(voice.voice.name), tint = colors.onSurfaceVariant)
                }
            },
        )
        is NeuralStatus.Available -> {
            val failure = status.failure
            val download = strings.downloadVoice(voice.voice.name, megabytes)
            VoiceRow(
                title = title,
                selected = false,
                onSelect = { onDownload(voice.voice) },
                selectLabel = download,
                detail = {
                    TagLine(tag, strings.downloadSize(megabytes, metered))
                    if (failure != null) DetailText(strings.downloadFailed(failure), StatusPalette.attention())
                },
                trailing = {
                    if (failure != null) {
                        RoundIconButton(Icons.Rounded.Refresh, "${commonStrings().retry}: $download") { onDownload(voice.voice) }
                    } else {
                        RoundIconButton(Icons.Rounded.Download, download) { onDownload(voice.voice) }
                    }
                },
            )
        }
    }
}

/** "8 von 21 MB" with a bar, or "Wird entpackt …". */
@Composable
private fun DownloadProgress(download: NeuralDownload, strings: ListenStrings) {
    val colors = MaterialTheme.colorScheme
    val status = if (download.unpacking) strings.neuralUnpacking else strings.neuralProgress(megabytes(download.done), megabytes(download.total))
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) { stateDescription = status },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (download.unpacking) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.primary, trackColor = colors.primary.copy(alpha = 0.16f))
        } else {
            LinearProgressIndicator(
                progress = { download.fraction },
                modifier = Modifier.fillMaxWidth(),
                color = colors.primary,
                trackColor = colors.primary.copy(alpha = 0.16f),
            )
        }
        DetailText(status)
    }
}

/**
 * The phone's own voices, closed until asked for (open when one of them is chosen): the engine
 * (when the phone has several), the voices of the edition's country, the others behind one more
 * toggle, and the way to install more.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhoneVoices(
    model: VoicePickerModel,
    voices: ListenVoices,
    strings: ListenStrings,
    onVoice: (String?) -> Unit,
    onPreview: (String?) -> Unit,
    onEngine: (String?) -> Unit,
    onRetry: () -> Unit,
    onInstall: () -> Unit,
) {
    var open by rememberSaveable(model.language) { mutableStateOf(model.selected is PickerVoice.Phone) }
    val manyCountries = (model.phone + model.phoneElsewhere).map { it.entry.voice.country }.distinct().size > 1
    TextButton(onClick = { open = !open }, modifier = Modifier.semantics { stateDescription = if (open) strings.hideVoices else strings.showVoices }) {
        Text(strings.phoneVoices(model.phoneCount))
        Chevron(open)
    }
    AnimatedVisibility(visible = open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Column {
            if (voices.engines.size > 1) {
                val active = voices.engine ?: voices.defaultEngine
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .selectableGroup()
                        .semantics { contentDescription = strings.engineOverline },
                ) {
                    voices.engines.forEach { engine ->
                        ChoicePill(
                            label = engine.shortLabel,
                            selected = engine.name == active,
                            // The phone's default engine is stored as "default", so it follows a change there.
                            onClick = { onEngine(engine.name.takeIf { it != voices.defaultEngine }) },
                        )
                    }
                }
            }
            when {
                !voices.loaded && !voices.failed -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics(mergeDescendants = true) { },
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    DetailText(strings.loadingVoices)
                }
                !voices.loaded -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        strings.voicesFailed,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onRetry) { Text(commonStrings().retry) }
                }
                voices.voices.isEmpty() -> Note(strings.engineListsNoVoices)
                model.phoneCount == 0 -> Note(strings.noVoiceFor(model.language), icon = Icons.Rounded.WarningAmber, tint = StatusPalette.attention())
                else -> {
                    model.phone.forEach { PhoneRow(it, model, manyCountries, voices, strings, onVoice, onPreview) }
                    if (model.phoneElsewhere.isNotEmpty()) {
                        var showAll by rememberSaveable(model.language) { mutableStateOf(model.selected in model.phoneElsewhere) }
                        AnimatedVisibility(visible = showAll, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                            Column { model.phoneElsewhere.forEach { PhoneRow(it, model, manyCountries, voices, strings, onVoice, onPreview) } }
                        }
                        TextButton(onClick = { showAll = !showAll }) {
                            Text(if (showAll) strings.fewerRegions else strings.otherRegions(model.phoneElsewhere.size))
                        }
                    }
                }
            }
            if (voices.loaded) {
                Spacer(Modifier.height(8.dp))
                GlassPillButton(text = strings.installMoreVoices, onClick = onInstall, icon = Icons.Rounded.Download, style = PillStyle.Quiet, maxLines = 2)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun PhoneRow(
    voice: PickerVoice.Phone,
    model: VoicePickerModel,
    manyCountries: Boolean,
    voices: ListenVoices,
    strings: ListenStrings,
    onVoice: (String?) -> Unit,
    onPreview: (String?) -> Unit,
) {
    val info = voice.entry.voice
    val title = voiceTitle(voice, strings)
    VoiceRow(
        title = title,
        selected = model.selected == voice,
        onSelect = { onVoice(voice.key) },
        detail = {
            TagLine(
                tag = strings.kindName(VoiceKind.PHONE),
                detail = strings.voiceDetails(
                    country = info.country.takeIf { manyCountries && it.isNotEmpty() },
                    quality = info.quality,
                    slow = info.latency >= VoiceInfo.LATENCY_HIGH,
                ),
            )
        },
        trailing = { PreviewButton(voices.previewing == voice.key, strings.previewVoice(title), strings.previewPlaying) { onPreview(voice.key) } },
    )
}

// ---- Rows ----

/**
 * One line of the picker: a radio mark, the voice's name, [detail] under it, [trailing] buttons.
 * [onSelect] null = the row cannot be tapped (a download in progress); [selectLabel] says what a
 * tap does when it is not "choose" (a voice that is downloaded first).
 */
@Composable
private fun VoiceRow(
    title: String,
    selected: Boolean,
    onSelect: (() -> Unit)?,
    detail: @Composable () -> Unit,
    trailing: @Composable RowScope.() -> Unit,
    selectLabel: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = rememberToggleHaptics()
    val tap = when {
        onSelect == null -> Modifier
        selectLabel != null -> Modifier.clickable(role = Role.Button, onClickLabel = selectLabel, onClick = onSelect)
        else -> Modifier.selectable(
            selected = selected,
            role = Role.RadioButton,
            onClick = {
                if (!selected) haptic(true)
                onSelect()
            },
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .then(tap)
            .heightIn(min = 56.dp)
            .padding(start = 2.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            // A voice that is not on the phone yet cannot be chosen: its mark steps back.
            tint = when {
                selected -> colors.primary
                selectLabel != null || onSelect == null -> colors.onSurfaceVariant.copy(alpha = 0.4f)
                else -> colors.onSurfaceVariant
            },
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            detail()
        }
        trailing()
    }
}

/** The second line of a voice: its kind as a small tag, then a detail in plain text. Wraps at large type. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagLine(tag: String, detail: String?) {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = tag,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurface,
            modifier = Modifier
                .lamina(RoundedCornerShape(6.dp), strong = true)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        if (!detail.isNullOrBlank()) DetailText(detail)
    }
}

@Composable
private fun DetailText(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color)
}

@Composable
private fun PreviewButton(previewing: Boolean, label: String, playingLabel: String, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val reduceMotion = rememberReduceMotion()
    IconButton(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = if (previewing) playingLabel else label },
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(primary.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (previewing) {
                ListenBars(color = primary, animate = !reduceMotion, modifier = Modifier.size(16.dp))
            } else {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = primary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** A round tinted button in the size of the sample button (download, try again). */
@Composable
private fun RoundIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = label }) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(primary.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = primary, modifier = Modifier.size(20.dp))
        }
    }
}

/** A row that opens and closes what follows it; the chevron turns, screen readers hear the state. */
@Composable
private fun DisclosureRow(
    open: Boolean,
    onToggle: () -> Unit,
    openLabel: String,
    closeLabel: String,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClickLabel = if (open) closeLabel else openLabel, onClick = onToggle)
            .heightIn(min = 56.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
        Chevron(open)
    }
}

@Composable
private fun Chevron(open: Boolean) {
    val reduceMotion = rememberReduceMotion()
    val turn by animateFloatAsState(targetValue = if (open) 180f else 0f, label = "listenChevron")
    Icon(
        Icons.Rounded.ExpandMore,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(start = 8.dp)
            .size(24.dp)
            .rotate(if (reduceMotion) (if (open) 180f else 0f) else turn),
    )
}

// ---- Speed, pitch, language, sources ----

/** Speed and pitch: the value next to its name, a calm slider, a sample when let go. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeedAndPitch(listen: ListenSettings, strings: ListenStrings, onRate: (Float) -> Unit, onPitch: (Float) -> Unit) {
    val rates = ListenSettings.RATES
    val pitches = ListenSettings.PITCHES
    // Local while dragging; follows the stored value whenever it changes (also from the mini player).
    var rateIndex by remember(listen.rate) { mutableIntStateOf(closest(rates, listen.rate)) }
    var pitchIndex by remember(listen.pitch) { mutableIntStateOf(closest(pitches, listen.pitch)) }
    StepSlider(
        label = strings.speedOverline,
        value = strings.rateLabel(rates[rateIndex]),
        description = strings.speedDescription,
        index = rateIndex,
        count = rates.size,
        onIndex = { rateIndex = it },
        onDone = { onRate(rates[rateIndex]) },
    )
    Spacer(Modifier.height(8.dp))
    StepSlider(
        label = strings.pitchOverline,
        value = strings.pitchLabel(pitches[pitchIndex]),
        description = strings.pitchDescription,
        index = pitchIndex,
        count = pitches.size,
        onIndex = { pitchIndex = it },
        onDone = { onPitch(pitches[pitchIndex]) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StepSlider(label: String, value: String, description: String, index: Int, count: Int, onIndex: (Int) -> Unit, onDone: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Overline(label, modifier = Modifier.weight(1f))
        AnimatedContent(targetState = value, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "listenStep") { shown ->
            Text(shown, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
    Slider(
        value = index.toFloat(),
        onValueChange = {
            val next = it.roundToInt().coerceIn(0, count - 1)
            if (next != index) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            onIndex(next)
        },
        onValueChangeFinished = onDone,
        valueRange = 0f..(count - 1).toFloat(),
        steps = count - 2,
        thumb = { CalmSliderThumb() },
        track = { state -> CalmSliderTrack(state) },
        modifier = Modifier.semantics {
            contentDescription = description
            stateDescription = value
        },
    )
}

private fun closest(options: List<Float>, value: Float): Int =
    options.indices.minBy { abs(options[it] - value) }

/** "Automatisch" (each article in its language) or always one language. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageChoice(settings: AppSettings, strings: ListenStrings, onLanguage: (String?) -> Unit) {
    val fixed = settings.listen.language
    Overline(strings.languageOverline)
    Spacer(Modifier.height(8.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.selectableGroup(),
    ) {
        ChoicePill(label = strings.languageAuto, selected = fixed == null, onClick = { onLanguage(null) }, icon = Icons.Rounded.AutoMode)
        ListenLanguages.fixedChoices(settings.edition, fixed).forEach { code ->
            ChoicePill(label = languageLabel(strings, code), selected = fixed == code, onClick = { onLanguage(code) })
        }
    }
    AnimatedContent(targetState = fixed, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "listenLanguageHint") { language ->
        DetailTextPadded(if (language == null) strings.languageAutoHint else strings.languageFixedHint(language))
    }
}

@Composable
private fun DetailTextPadded(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
}

/** "Englisch" for a pill (French, Spanish and Italian names start lowercase in running text). */
@Composable
private fun languageLabel(strings: ListenStrings, code: String): String {
    val locale = LocalAppLanguage.current.locale
    return strings.languageName(code).replaceFirstChar { it.titlecase(locale) }
}

/** "Quellen & Lizenzen": where each kind of voice comes from, closed until asked for. */
@Composable
private fun Sources(languages: List<String>, deviceVoices: Boolean, offlineOnly: Boolean, strings: ListenStrings) {
    var open by rememberSaveable { mutableStateOf(false) }
    val stored = remember(languages, deviceVoices) { if (deviceVoices) languages.flatMap(NeuralVoiceCatalog::forLanguage) else emptyList() }
    val online = remember(languages) { languages.any { OnlineVoiceCatalog.forLanguage(it).isNotEmpty() } }
    DisclosureRow(open = open, onToggle = { open = !open }, openLabel = strings.showSources, closeLabel = strings.hideSources) {
        Text(strings.sourcesTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    }
    AnimatedVisibility(visible = open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 4.dp)) {
            if (online && !offlineOnly) DetailText(strings.sourcesOnline)
            if (stored.isNotEmpty()) {
                DetailText(strings.sourcesDevice)
                stored.forEach { voice -> DetailText(ListenStrings.details(voice.name, strings.neuralVoiceDetails(voice.dataset, voice.licence))) }
            }
            DetailText(strings.sourcesPhone)
        }
    }
}

/** Bytes as whole megabytes (10^6, as file managers show them), at least 1. */
private fun megabytes(bytes: Long): Int = ((bytes + 500_000) / 1_000_000).toInt().coerceAtLeast(if (bytes > 0) 1 else 0)

/** A quiet hint on a lamina, with a small icon. */
@Composable
private fun Note(text: String, icon: ImageVector = Icons.Rounded.Info, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .lamina(RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Left edge of a row's text (radio mark + gap), for what belongs under a row. */
private val ROW_INSET = 36.dp

private const val CONNECTION_CHECK_MS = 3_000L
