package com.koma.client.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import coil3.imageLoader
import com.koma.client.ui.reader.common.FitMode
import com.koma.client.ui.reader.common.PageLayout
import com.koma.client.ui.reader.common.ReaderPreferences
import com.koma.client.ui.reader.common.ReadingDirection
import com.koma.client.work.ApkInstaller
import com.koma.client.work.UpdateCheckWorker
import com.koma.client.work.UpdateChecker
import com.koma.client.work.UpdateInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.koma.client.ui.theme.OverlineStyle

val Context.appPrefsDataStore by preferencesDataStore(name = "app_prefs")

object AppPrefsKeys {
    val THEME = stringPreferencesKey("theme_mode")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val AUTO_UPDATE_CHECK = booleanPreferencesKey("auto_update_check")
    val INCLUDE_PREVIEWS = booleanPreferencesKey("include_previews")
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class SettingsUiState(
    val fitMode: FitMode = FitMode.WIDTH,
    val readingDirection: ReadingDirection = ReadingDirection.LTR,
    val pageLayout: PageLayout = PageLayout.SINGLE,
    val keepScreenOn: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val autoUpdateCheck: Boolean = false,
    val includePreviews: Boolean = false,
)

private data class AppPrefsSnapshot(
    val theme: ThemeMode,
    val dynamicColor: Boolean,
    val autoUpdate: Boolean,
    val includePreviews: Boolean,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val readerPrefs: ReaderPreferences,
    @ApplicationContext private val context: Context,
    private val updateChecker: UpdateChecker,
    private val apkInstaller: ApkInstaller,
    private val appearancePrefs: AppearancePreferences,
) : ViewModel() {

    val appearance: StateFlow<AppearanceState> =
        appearancePrefs.state.stateIn(viewModelScope, SharingStarted.Eagerly, AppearanceState())

    fun setAmoled(on: Boolean) { viewModelScope.launch { appearancePrefs.setAmoled(on) } }
    fun setDockStyle(style: DockStyle) { viewModelScope.launch { appearancePrefs.setDockStyle(style) } }
    fun setShowContinueBar(on: Boolean) { viewModelScope.launch { appearancePrefs.setShowContinueBar(on) } }
    fun setCoverSize(size: CoverSize) { viewModelScope.launch { appearancePrefs.setCoverSize(size) } }
    fun setBlurUnreadCovers(on: Boolean) { viewModelScope.launch { appearancePrefs.setBlurUnreadCovers(on) } }

    fun moveHomeSection(index: Int, delta: Int) {
        val list = appearance.value.homeSections.toMutableList()
        val target = index + delta
        if (index !in list.indices || target !in list.indices) return
        list.add(target, list.removeAt(index))
        viewModelScope.launch { appearancePrefs.setHomeSections(list) }
    }

    fun setHomeSectionVisible(index: Int, visible: Boolean) {
        val list = appearance.value.homeSections.toMutableList()
        if (index !in list.indices) return
        list[index] = list[index].copy(visible = visible)
        viewModelScope.launch { appearancePrefs.setHomeSections(list) }
    }

    fun resetHomeSections() {
        viewModelScope.launch {
            appearancePrefs.setHomeSections(HomeSection.DEFAULT_ORDER.map { HomeSectionConfig(it, true) })
        }
    }

    val appContext: Context = context

    private val _updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val updateInfo: StateFlow<UpdateInfo?> = _updateInfo.asStateFlow()

    private val _checkingUpdate = MutableStateFlow(false)
    val checkingUpdate: StateFlow<Boolean> = _checkingUpdate.asStateFlow()

    val downloadProgress: StateFlow<Float> = apkInstaller.progress
    val isDownloading: StateFlow<Boolean> = apkInstaller.downloading

    val state: StateFlow<SettingsUiState> = combine(
        readerPrefs.fitMode,
        readerPrefs.readingDirection,
        readerPrefs.pageLayout,
        readerPrefs.keepScreenOn,
        context.appPrefsDataStore.data.map { prefs ->
            val theme = prefs[AppPrefsKeys.THEME]?.let { ThemeMode.valueOf(it) } ?: ThemeMode.SYSTEM
            val dynamic = prefs[AppPrefsKeys.DYNAMIC_COLOR] ?: false
            val autoUpdate = prefs[AppPrefsKeys.AUTO_UPDATE_CHECK] ?: false
            val includePreviews = prefs[AppPrefsKeys.INCLUDE_PREVIEWS] ?: false
            AppPrefsSnapshot(theme, dynamic, autoUpdate, includePreviews)
        },
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val fitMode = values[0] as FitMode
        @Suppress("UNCHECKED_CAST")
        val direction = values[1] as ReadingDirection
        @Suppress("UNCHECKED_CAST")
        val layout = values[2] as PageLayout
        @Suppress("UNCHECKED_CAST")
        val screenOn = values[3] as Boolean
        val appPrefs = values[4] as AppPrefsSnapshot
        SettingsUiState(
            fitMode = fitMode,
            readingDirection = direction,
            pageLayout = layout,
            keepScreenOn = screenOn,
            themeMode = appPrefs.theme,
            dynamicColor = appPrefs.dynamicColor,
            autoUpdateCheck = appPrefs.autoUpdate,
            includePreviews = appPrefs.includePreviews,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setFitMode(mode: FitMode) {
        viewModelScope.launch { readerPrefs.setFitMode(mode) }
    }

    fun setReadingDirection(dir: ReadingDirection) {
        viewModelScope.launch { readerPrefs.setReadingDirection(dir) }
    }

    fun setPageLayout(layout: PageLayout) {
        viewModelScope.launch { readerPrefs.setPageLayout(layout) }
    }

    fun setKeepScreenOn(on: Boolean) {
        viewModelScope.launch { readerPrefs.setKeepScreenOn(on) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            context.appPrefsDataStore.edit { it[AppPrefsKeys.THEME] = mode.name }
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            context.appPrefsDataStore.edit { it[AppPrefsKeys.DYNAMIC_COLOR] = enabled }
        }
    }

    fun clearImageCache() {
        context.imageLoader.memoryCache?.clear()
        context.imageLoader.diskCache?.clear()
    }

    fun checkForUpdates() {
        viewModelScope.launch {
            _checkingUpdate.value = true
            val info = updateChecker.checkForUpdate()
            _updateInfo.value = info
            _checkingUpdate.value = false
        }
    }

    fun downloadAndInstallUpdate() {
        val info = _updateInfo.value ?: return
        viewModelScope.launch {
            val apkUrl = info.apkDownloadUrl
            if (apkUrl != null) {
                apkInstaller.downloadAndInstall(apkUrl)
            } else {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(info.releaseUrl)).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
            }
        }
    }

    fun setAutoUpdateCheck(enabled: Boolean) {
        viewModelScope.launch {
            context.appPrefsDataStore.edit { it[AppPrefsKeys.AUTO_UPDATE_CHECK] = enabled }
            val workManager = WorkManager.getInstance(context)
            if (enabled) {
                val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(1, TimeUnit.DAYS)
                    .addTag("auto_update_check")
                    .build()
                workManager.enqueueUniquePeriodicWork(
                    "auto_update_check",
                    ExistingPeriodicWorkPolicy.KEEP,
                    request,
                )
            } else {
                workManager.cancelUniqueWork("auto_update_check")
            }
        }
    }

    fun setIncludePreviews(enabled: Boolean) {
        viewModelScope.launch {
            context.appPrefsDataStore.edit { it[AppPrefsKeys.INCLUDE_PREVIEWS] = enabled }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val updateInfo by viewModel.updateInfo.collectAsStateWithLifecycle()
    val checkingUpdate by viewModel.checkingUpdate.collectAsStateWithLifecycle()
    val downloadProgress by viewModel.downloadProgress.collectAsStateWithLifecycle()
    val isDownloading by viewModel.isDownloading.collectAsStateWithLifecycle()
    var showClearCacheDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "Settings",
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 4.dp),
        )

        // ---------------- Appearance ----------------
        SettingsCard("Appearance", Icons.Rounded.Palette) {
            Label("Theme")
            Segmented(
                options = ThemeMode.entries,
                selected = state.themeMode,
                label = { it.name.lowercase().replaceFirstChar(Char::uppercase) },
                onSelect = viewModel::setThemeMode,
            )
            SwitchRow(
                "Pure black",
                "AMOLED background in dark mode",
                appearance.amoled,
                enabled = state.themeMode != ThemeMode.LIGHT,
                onChange = viewModel::setAmoled,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SwitchRow(
                    "Material You",
                    "Use your wallpaper colours instead of Koma's palette",
                    state.dynamicColor,
                    onChange = viewModel::setDynamicColor,
                )
            }
            Divider()
            Label("Navigation dock")
            Segmented(
                options = DockStyle.entries,
                selected = appearance.dockStyle,
                label = { it.label },
                onSelect = viewModel::setDockStyle,
            )
            SwitchRow(
                "Continue-reading bar",
                "Mini bar above the dock to jump back into your book",
                appearance.showContinueBar,
                onChange = viewModel::setShowContinueBar,
            )
            Divider()
            Label("Cover size")
            Segmented(
                options = CoverSize.entries,
                selected = appearance.coverSize,
                label = { it.label },
                onSelect = viewModel::setCoverSize,
            )
            SwitchRow(
                "Blur unread covers",
                "Avoid spoilers on covers you haven't opened",
                appearance.blurUnreadCovers,
                onChange = viewModel::setBlurUnreadCovers,
            )
        }

        // ---------------- Home screen ----------------
        SettingsCard("Home screen", Icons.Rounded.Dashboard) {
            Text(
                "Choose and order the rows on Home.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            appearance.homeSections.forEachIndexed { index, cfg ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (cfg.visible) 1f else 0.4f))
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            cfg.section.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (cfg.visible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            cfg.section.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = { viewModel.moveHomeSection(index, -1) }, enabled = index > 0) {
                        Icon(Icons.Rounded.KeyboardArrowUp, "Move up")
                    }
                    IconButton(onClick = { viewModel.moveHomeSection(index, 1) }, enabled = index < appearance.homeSections.lastIndex) {
                        Icon(Icons.Rounded.KeyboardArrowDown, "Move down")
                    }
                    Switch(checked = cfg.visible, onCheckedChange = { viewModel.setHomeSectionVisible(index, it) })
                }
            }
            TextButton(onClick = viewModel::resetHomeSections) { Text("Reset to default") }
        }

        // ---------------- Reader defaults ----------------
        SettingsCard("Reader defaults", Icons.AutoMirrored.Rounded.MenuBook) {
            Label("Reading mode")
            Segmented(
                options = ReadingDirection.entries,
                selected = state.readingDirection,
                label = {
                    when (it) {
                        ReadingDirection.LTR -> "L → R"
                        ReadingDirection.RTL -> "Manga"
                        ReadingDirection.VERTICAL -> "Vertical"
                        ReadingDirection.WEBTOON -> "Webtoon"
                    }
                },
                onSelect = viewModel::setReadingDirection,
            )
            Label("Page layout")
            Segmented(
                options = PageLayout.entries,
                selected = state.pageLayout,
                label = { it.label },
                onSelect = viewModel::setPageLayout,
            )
            Label("Scale")
            Segmented(
                options = listOf(FitMode.SCREEN, FitMode.WIDTH, FitMode.HEIGHT, FitMode.ORIGINAL),
                selected = state.fitMode,
                label = {
                    when (it) {
                        FitMode.SCREEN -> "Fit"
                        FitMode.WIDTH -> "Width"
                        FitMode.HEIGHT -> "Height"
                        FitMode.ORIGINAL -> "1:1"
                    }
                },
                onSelect = viewModel::setFitMode,
            )
            SwitchRow("Keep screen on", null, state.keepScreenOn, onChange = viewModel::setKeepScreenOn)
            Text(
                "Tap zones, zoom, crop borders, background and more live in the reader's ⚙ menu. Series tagged with a reading direction on the server open in that mode automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // ---------------- Storage ----------------
        SettingsCard("Storage", Icons.Rounded.Storage) {
            ClickRow("Clear image cache", "Covers and pages will download again when needed") {
                showClearCacheDialog = true
            }
        }

        // ---------------- Updates ----------------
        SettingsCard("Updates", Icons.Rounded.SystemUpdate) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .clickable(enabled = !checkingUpdate && !isDownloading) { viewModel.checkForUpdates() }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Check for updates", style = MaterialTheme.typography.bodyLarge)
                    when {
                        checkingUpdate -> Text("Checking…", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                        updateInfo?.available == true -> Text(
                            "New version: v${updateInfo!!.latestVersion}" + if (updateInfo!!.prerelease) " (preview)" else "",
                            color = MaterialTheme.colorScheme.tertiary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        updateInfo != null -> Text(
                            "You're up to date (v${updateInfo!!.currentVersion})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        else -> Text("Tap to check GitHub releases", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (checkingUpdate) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            }
            if (updateInfo?.available == true) {
                if (isDownloading) {
                    LinearProgressIndicator(progress = { downloadProgress }, modifier = Modifier.fillMaxWidth())
                    Text("Downloading… ${(downloadProgress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                } else {
                    Button(onClick = viewModel::downloadAndInstallUpdate) { Text("Download & install") }
                }
            }
            SwitchRow("Auto-check daily", null, state.autoUpdateCheck, onChange = viewModel::setAutoUpdateCheck)
            SwitchRow(
                "Include preview builds",
                "Get early beta versions before they're released. May be less stable.",
                state.includePreviews,
                onChange = viewModel::setIncludePreviews,
            )
        }

        // ---------------- About ----------------
        val versionName = remember {
            try {
                val ctx = viewModel.appContext
                ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"
            } catch (_: Exception) {
                "?"
            }
        }
        Text(
            "Koma $versionName · Komga · Kavita · Calibre-Web",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
    }

    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            title = { Text("Clear image cache?") },
            text = { Text("All cached covers and pages are removed. They'll be downloaded again when needed.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearImageCache()
                    showClearCacheDialog = false
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsCard(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text.uppercase(), style = OverlineStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Divider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, opt ->
            SegmentedButton(
                selected = opt == selected,
                onClick = { onSelect(opt) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                icon = {},
                label = { Text(label(opt), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium) },
            )
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(enabled = enabled) { onChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            )
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun ClickRow(title: String, subtitle: String?, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
