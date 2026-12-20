package com.xxxx.emby_tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xxxx.emby_tv.R
import com.xxxx.emby_tv.data.remote.ClientLogUploader
import com.xxxx.emby_tv.data.remote.ClientLogUploadResult
import com.xxxx.emby_tv.data.local.PreferencesManager
import com.xxxx.emby_tv.data.local.SubtitleStyle
import com.xxxx.emby_tv.data.repository.EmbyRepository
import com.xxxx.emby_tv.ui.player.SubtitleInk
import com.xxxx.emby_tv.ui.home.HomeText
import com.xxxx.emby_tv.ui.update.UpdateLookup
import kotlinx.coroutines.delay

/** Categories that already exist in this app. No danmaku and no new engines. */
object SettingsCatalog {
    val categories = listOf("播放", "字幕", "服务器", "代理", "检查更新")

    fun allows(name: String): Boolean = name in categories
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    currentVersion: String,
    onCheckUpdate: (onResult: (UpdateLookup) -> Unit) -> Unit,
    onInstallUpdate: () -> Unit,
    onEditServer: () -> Unit,
    onSwitchAccount: () -> Unit,
    onLogout: () -> Unit,
    onOpenProxy: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager(context) }
    val repository = remember { EmbyRepository.getInstance(context) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var restoreLine by rememberSaveable { mutableStateOf<String?>(null) }
    var externalMode by remember { mutableIntStateOf(prefs.externalPlayerMode) }
    var sourcePref by remember { mutableIntStateOf(prefs.sourcePreference) }
    var decoderPreference by remember { mutableIntStateOf(prefs.decoderPreference) }
    var hdrToSdr by remember { mutableStateOf(prefs.hdrToSdr) }
    var decodeToStereo by remember { mutableStateOf(prefs.decodeToStereo) }
    var passthroughSyncMs by remember {
        mutableIntStateOf(
            com.xxxx.emby_tv.ui.player.PassthroughSync.normalize(prefs.passthroughSyncCompensationMs),
        )
    }
    var aacAc3Mode by remember { mutableIntStateOf(prefs.aacAc3Mode) }
    var autoSkipIntro by remember { mutableStateOf(prefs.autoSkipIntro) }
    var subtitleScale by remember { mutableStateOf(prefs.subtitleScale) }
    var subtitlePad by remember { mutableStateOf(prefs.subtitleBottomPadding) }
    var subtitleInk by remember { mutableIntStateOf(prefs.subtitleInk) }
    var proxyOn by remember { mutableStateOf(prefs.proxyEnabled) }
    var updateStatus by remember { mutableStateOf("") }
    var checkingUpdate by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }
    var uploadingLog by remember { mutableStateOf(false) }
    var uploadStatus by remember { mutableStateOf("") }
    var logoutEpoch by remember { mutableIntStateOf(0) }
    val server = repository.serverUrl.orEmpty().ifBlank { repository.savedServerUrl.orEmpty() }
    val accountName = repository.savedUsername
    val categoryFocus = remember(SettingsCatalog.categories.size) {
        List(SettingsCatalog.categories.size) { FocusRequester() }
    }
    val panelEntry = remember { FocusRequester() }
    val lineFocus = remember {
        mapOf(
            LINE_EDIT_SERVER to panelEntry,
            LINE_SWITCH_ACCOUNT to FocusRequester(),
            LINE_LOGOUT to FocusRequester(),
            LINE_PROXY to FocusRequester(),
        )
    }
    val hdrOff = stringResource(R.string.hdr_sdr_off)
    val hdrOn = stringResource(R.string.hdr_sdr_on)
    val decoderAuto = stringResource(R.string.decoder_auto)
    val decoderFfmpeg = stringResource(R.string.decoder_ffmpeg)
    val skipIntroLabel = if (autoSkipIntro) {
        stringResource(R.string.auto_skip_intro)
    } else {
        stringResource(R.string.manual_skip_intro)
    }
    val selectedIndex = selected.coerceIn(0, SettingsCatalog.categories.lastIndex)
    fun leaveFor(category: String, line: String, go: () -> Unit) {
        val index = SettingsCatalog.categories.indexOf(category)
        if (index >= 0) selected = index
        restoreLine = line
        go()
    }
    BackHandler(enabled = !confirmLogout, onBack = onBack)
    Box(Modifier.fillMaxSize().background(Color(0xFF16181D))) {
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxHeight().fillMaxWidth(0.36f).padding(28.dp)) {
            HomeText("设置", 28.sp, Color.White, fontWeight = FontWeight.SemiBold)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                SettingsCatalog.categories.forEachIndexed { index, name ->
                    CategoryRow(
                        name,
                        categoryFocus[index],
                        panelEntry,
                        index == selectedIndex,
                    ) { selected = index }
                }
            }
        }
        CompositionLocalProvider(LocalSettingsRail provides categoryFocus[selectedIndex]) {
        Column(Modifier.fillMaxSize().padding(28.dp).verticalScroll(rememberScrollState())) {
            val title = SettingsCatalog.categories[selectedIndex]
            HomeText(title, 28.sp, Color.White, fontWeight = FontWeight.SemiBold)
            when (title) {
                "播放" -> {
                    val modes = listOf("始终内置播放器", "总是外部播放器", "仅杜比视界用外部播放器")
                    SettingLine("外部播放器", modes[externalMode.coerceIn(0, modes.lastIndex)], panelEntry) {
                        externalMode = (externalMode + 1) % modes.size
                        prefs.externalPlayerMode = externalMode
                    }
                    val sources = listOf("杜比视界优先", "HDR优先", "流畅优先", "默认排序")
                    SettingLine("多版本优先", sources[sourcePref.coerceIn(0, sources.lastIndex)]) {
                        sourcePref = (sourcePref + 1) % sources.size
                        prefs.sourcePreference = sourcePref
                    }
                    SettingLine(stringResource(R.string.skip_intro), skipIntroLabel) {
                        autoSkipIntro = !autoSkipIntro
                        prefs.autoSkipIntro = autoSkipIntro
                    }
                    SettingLine(stringResource(R.string.hdr_sdr), if (hdrToSdr) hdrOn else hdrOff) {
                        hdrToSdr = !hdrToSdr
                        prefs.hdrToSdr = hdrToSdr
                    }
                    SettingLine(stringResource(R.string.decoder_preference), if (decoderPreference == 1) decoderFfmpeg else decoderAuto) {
                        decoderPreference = if (decoderPreference == 1) 0 else 1
                        prefs.decoderPreference = decoderPreference
                    }
                    SettingHint(stringResource(R.string.audio_compat_hint))
                    SettingLine(
                        "音频直通",
                        (if (decodeToStereo) "关闭" else "自动") + if (decoderPreference == 1) " · 不生效" else "",
                    ) {
                        if (decoderPreference == 1) return@SettingLine
                        decodeToStereo = !decodeToStereo
                        prefs.decodeToStereo = decodeToStereo
                    }
                    SettingHint(stringResource(R.string.audio_passthrough_hint))
                    SettingLine(
                        "AAC多声道转杜比",
                        when (aacAc3Mode) {
                            1 -> "开"
                            2 -> "关"
                            else -> "自动"
                        } + if (decoderPreference == 1) " · 不生效" else "",
                    ) {
                        if (decoderPreference == 1) return@SettingLine
                        aacAc3Mode = when (aacAc3Mode) {
                            0 -> 1
                            1 -> 2
                            else -> 0
                        }
                        prefs.aacAc3Mode = aacAc3Mode
                    }
                    SettingHint(stringResource(R.string.aac_ac3_hint))
                    SettingLine(
                        stringResource(R.string.passthrough_sync_compensation),
                        stringResource(R.string.passthrough_sync_value, passthroughSyncMs),
                    ) {
                        passthroughSyncMs = com.xxxx.emby_tv.ui.player.PassthroughSync.stepUp(passthroughSyncMs)
                        prefs.passthroughSyncCompensationMs = passthroughSyncMs
                    }
                    SettingHint(stringResource(R.string.passthrough_sync_hint))
                }
                "字幕" -> {
                    SettingLine("字号", SubtitleStyle.scaleLabel(subtitleScale), panelEntry) {
                        subtitleScale = SubtitleStyle.nextScale(subtitleScale)
                        prefs.subtitleScale = subtitleScale
                    }
                    SettingLine("位置", SubtitleStyle.positionLabel(subtitlePad)) {
                        subtitlePad = SubtitleStyle.nextPosition(subtitlePad)
                        prefs.subtitleBottomPadding = subtitlePad
                    }
                    SettingLine("颜色", SubtitleInk.label(subtitleInk)) {
                        subtitleInk = SubtitleInk.next(subtitleInk)
                        prefs.subtitleInk = subtitleInk
                    }
                }
                "服务器" -> {
                    HomeText(
                        if (server.isBlank()) "未登录" else server,
                        16.sp,
                        Color.White,
                        modifier = Modifier.padding(top = 18.dp),
                    )
                    if (accountName.isNotBlank()) {
                        HomeText(
                            accountName,
                            14.sp,
                            Color(0xFFB5B5B5),
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    SettingLine("修改", "", lineFocus[LINE_EDIT_SERVER]) {
                        leaveFor("服务器", LINE_EDIT_SERVER) { onEditServer() }
                    }
                    SettingLine("切换账号", "", lineFocus[LINE_SWITCH_ACCOUNT]) {
                        leaveFor("服务器", LINE_SWITCH_ACCOUNT) { onSwitchAccount() }
                    }
                    SettingLine("退出登录", "", lineFocus[LINE_LOGOUT]) {
                        restoreLine = LINE_LOGOUT
                        confirmLogout = true
                    }
                    SettingLine("上传播放日志", if (uploadingLog) "正在上传" else "") {
                        if (uploadingLog) return@SettingLine
                        uploadingLog = true
                        uploadStatus = ""
                        ClientLogUploader.uploadCurrentAsync(context) { result ->
                            uploadingLog = false
                            uploadStatus = when (result) {
                                ClientLogUploadResult.UPLOADED -> "已上传"
                                ClientLogUploadResult.NEED_LOGIN -> "请先登录"
                                ClientLogUploadResult.NO_LOG -> "暂无播放日志"
                                ClientLogUploadResult.FAILED -> "上传失败，请检查网络或登录状态"
                            }
                        }
                    }
                    if (uploadStatus.isNotBlank()) {
                        HomeText(
                            uploadStatus,
                            16.sp,
                            Color.White,
                            modifier = Modifier.padding(top = 8.dp, start = 12.dp),
                        )
                    }
                }
                "代理" -> {
                    SettingLine("使用代理", if (proxyOn) "开" else "关", panelEntry) {
                        proxyOn = !proxyOn
                        prefs.proxyEnabled = proxyOn
                    }
                    SettingLine("代理配置", "", lineFocus[LINE_PROXY]) {
                        leaveFor("代理", LINE_PROXY) { onOpenProxy() }
                    }
                }
                "检查更新" -> {
                    HomeText(
                        stringResource(R.string.current_version, currentVersion.ifBlank { "—" }),
                        16.sp,
                        Color.White,
                        modifier = Modifier.padding(top = 18.dp),
                    )
                    SettingLine("检查更新", if (checkingUpdate) "正在检查" else "", panelEntry) {
                        if (checkingUpdate) return@SettingLine
                        checkingUpdate = true
                        updateStatus = "正在检查"
                        onCheckUpdate { result ->
                            checkingUpdate = false
                            when (result) {
                                is UpdateLookup.UpToDate -> updateStatus = "已是最新版本"
                                is UpdateLookup.Newer -> {
                                    updateStatus = "发现新版本 ${result.version}"
                                    onInstallUpdate()
                                }
                                is UpdateLookup.Failed -> updateStatus = result.message
                            }
                        }
                    }
                    if (updateStatus.isNotBlank()) {
                        HomeText(
                            updateStatus,
                            16.sp,
                            Color.White,
                            modifier = Modifier.padding(top = 16.dp),
                        )
                    }
                }
            }
        }
        }
    }
        if (confirmLogout) {
            LogoutConfirm(
                onCancel = {
                    confirmLogout = false
                    logoutEpoch++
                },
                onConfirm = onLogout,
            )
        }
    }
    LaunchedEffect(Unit) {
        delay(80)
        val line = restoreLine?.let { lineFocus[it] }
        val category = categoryFocus.getOrNull(selectedIndex)
        try {
            if (line != null) line.requestFocus() else category?.requestFocus()
        } catch (_: IllegalStateException) {
            try {
                category?.requestFocus()
            } catch (_: IllegalStateException) {
            }
        }
    }
    LaunchedEffect(logoutEpoch) {
        if (logoutEpoch == 0) return@LaunchedEffect
        delay(80)
        try {
            lineFocus[LINE_LOGOUT]?.requestFocus()
        } catch (_: IllegalStateException) {
        }
    }
}

private val LocalSettingsRail = compositionLocalOf<FocusRequester?> { null }

private const val LINE_EDIT_SERVER = "修改"
private const val LINE_SWITCH_ACCOUNT = "切换账号"
private const val LINE_LOGOUT = "退出登录"
private const val LINE_PROXY = "代理配置"

@Composable
private fun CategoryRow(
    name: String,
    focus: FocusRequester,
    panelEntry: FocusRequester,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    HomeText(
        name,
        18.sp,
        if (focused) Color(0xFF161616) else Color.White,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) Color(0xFFE6E6E6) else if (selected) Color(0xFF2A2A2A) else Color.Transparent)
            .focusRequester(focus)
            .focusProperties { right = panelEntry }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onSelect()
            }
            .clickable(onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
private fun SettingHint(text: String) {
    HomeText(
        text,
        13.sp,
        Color(0xFFB5B5B5),
        modifier = Modifier.padding(start = 12.dp, top = 4.dp, end = 12.dp),
    )
}

@Composable
private fun SettingLine(
    title: String,
    value: String,
    focus: FocusRequester? = null,
    rail: FocusRequester? = null,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val back = rail ?: LocalSettingsRail.current
    Row(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) Color(0xFFE6E6E6) else Color.Transparent)
            .then(if (focus != null) Modifier.focusRequester(focus) else Modifier)
            .then(if (back != null) Modifier.focusProperties { left = back } else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        HomeText(title, 16.sp, if (focused) Color(0xFF161616) else Color.White, modifier = Modifier.weight(1f))
        if (value.isNotBlank()) {
            HomeText(value, 14.sp, if (focused) Color(0xFF4A4A4A) else Color(0xFFB5B5B5))
        }
    }
}

@Composable
private fun LogoutConfirm(onCancel: () -> Unit, onConfirm: () -> Unit) {
    val cancelFocus = remember { FocusRequester() }
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .width(420.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF1C1C1C))
                    .padding(horizontal = 28.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HomeText("退出登录", 22.sp, Color.White, fontWeight = FontWeight.Medium)
                HomeText(
                    "退出后需要重新登录",
                    15.sp,
                    Color(0xFFB5B5B5),
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                )
                SettingLine("取消", "", focus = cancelFocus, onClick = onCancel)
                SettingLine("退出登录", "", onClick = onConfirm)
            }
        }
    }
    LaunchedEffect(Unit) {
        delay(100)
        try {
            cancelFocus.requestFocus()
        } catch (_: IllegalStateException) {
        }
    }
}
