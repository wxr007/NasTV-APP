package com.nastv.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nastv.ui.components.TvConfirmDialog
import com.nastv.ui.theme.NasTVBackground
import com.nastv.ui.theme.NasTVPrimaryGold
import com.nastv.ui.theme.NasTVSurface
import com.nastv.ui.theme.NasTVTextSecondary

/** 左侧分类：只列 TV 端现有的设置项，不额外加功能 */
private enum class TvSettingsSection(val navLabel: String, val title: String) {
    ACCOUNT("账户", "账户"),
    PLAYBACK("播放", "播放设置"),
    ADBLOCK("广告", "广告屏蔽"),
    IMAGE("图片", "图片设置"),
    DEV("开发", "开发设置"),
    ABOUT("关于", "关于")
}

private val CARD_BG = NasTVSurface
private val ROW_FOCUS_BG = Color(0xFF2C2C2C)
private val DIVIDER_COLOR = Color(0xFF2E2E2E)

/**
 * TV 端设置页：左侧分类导航 + 右侧分组行，遥控器友好。
 * 参考「左导航 + 右侧分组卡片 + 行内开关/箭头」的样式，功能沿用原有设置项。
 */
@Composable
fun TvSettingsContent(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "-"
    }

    val seekDuration by viewModel.seekDuration.collectAsState()
    val bufferMaxDuration by viewModel.bufferMaxDuration.collectAsState()
    val bufferMinDuration by viewModel.bufferMinDuration.collectAsState()
    val adBlockEnabled by viewModel.adBlockEnabled.collectAsState()
    val useImageProxy by viewModel.useImageProxy.collectAsState()
    val forceTvMode by viewModel.forceTvMode.collectAsState()
    val requireLoginOnStart by viewModel.requireLoginOnStart.collectAsState()
    val username by viewModel.username.collectAsState()
    val userRole by viewModel.userRole.collectAsState()
    val serverName by viewModel.serverName.collectAsState()

    var section by remember { mutableStateOf(TvSettingsSection.ACCOUNT) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    val firstNavRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstNavRequester.requestFocus() } }

    BackHandler { onNavigateBack() }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(NasTVBackground)
            .padding(horizontal = 40.dp, vertical = 28.dp)
    ) {
        // 左侧分类导航
        Column(modifier = Modifier.width(220.dp).fillMaxHeight()) {
            Text(
                text = "设置",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(20.dp))

            TvSettingsSection.entries.forEachIndexed { index, item ->
                TvNavItem(
                    label = item.navLabel,
                    selected = item == section,
                    onClick = { section = item },
                    focusRequester = if (index == 0) firstNavRequester else null
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        Spacer(modifier = Modifier.width(28.dp))

        // 右侧分组内容
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = section.title,
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(18.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = CARD_BG
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    when (section) {
                        TvSettingsSection.ACCOUNT -> AccountSection(
                            username = username,
                            userRole = userRole,
                            serverName = serverName,
                            requireLoginOnStart = requireLoginOnStart,
                            onToggleRequireLogin = { viewModel.setRequireLoginOnStart(it) },
                            onLogout = { showLogoutConfirm = true }
                        )

                        TvSettingsSection.PLAYBACK -> PlaybackSection(
                            seekDuration = seekDuration,
                            bufferMaxDuration = bufferMaxDuration,
                            bufferMinDuration = bufferMinDuration,
                            onSeekChange = { viewModel.setSeekDuration(it) },
                            onBufferChange = { min, max -> viewModel.updateBufferSettings(min, max) }
                        )

                        TvSettingsSection.ADBLOCK -> AdBlockSection(
                            enabled = adBlockEnabled,
                            onToggle = { viewModel.setAdBlockEnabled(it) }
                        )

                        TvSettingsSection.IMAGE -> ImageSection(
                            useProxy = useImageProxy,
                            onToggleProxy = { viewModel.setUseImageProxy(it) },
                            onClearCache = { viewModel.clearImageCache() }
                        )

                        TvSettingsSection.DEV -> DevSection(
                            forceTvMode = forceTvMode,
                            onToggle = { viewModel.setForceTvMode(it) }
                        )

                        TvSettingsSection.ABOUT -> AboutSection(
                            versionName = versionName,
                            serverName = serverName,
                            username = username,
                            userRole = userRole
                        )
                    }
                }
            }
        }
    }

    if (showLogoutConfirm) {
        TvConfirmDialog(
            title = "退出登录",
            message = "退出后会回到服务器列表，需要重新登录才能继续使用。",
            confirmText = "退出",
            onConfirm = {
                showLogoutConfirm = false
                viewModel.logout()
                onLogout()
            },
            onDismiss = { showLogoutConfirm = false }
        )
    }
}

// ---------------- 各分类内容 ----------------

@Composable
private fun AccountSection(
    username: String?,
    userRole: String?,
    serverName: String?,
    requireLoginOnStart: Boolean,
    onToggleRequireLogin: (Boolean) -> Unit,
    onLogout: () -> Unit
) {
    TvInfoRow(title = "当前用户", value = username ?: "未登录")
    TvRowDivider()
    TvInfoRow(title = "账号角色", value = roleLabel(userRole))
    TvRowDivider()
    TvInfoRow(title = "登录服务器", value = serverName ?: "-")
    TvRowDivider()
    TvActionRow(
        title = "启动时需要登录",
        subtitle = "每次打开应用先选择用户并输入密码",
        trailing = { TvSwitchIndicator(requireLoginOnStart) },
        onActivate = { onToggleRequireLogin(!requireLoginOnStart) }
    )
    TvRowDivider()
    TvActionRow(
        title = "退出登录",
        subtitle = "清除本地登录状态，返回服务器列表",
        trailing = { TvChevron() },
        onActivate = onLogout
    )
}

@Composable
private fun PlaybackSection(
    seekDuration: Int,
    bufferMaxDuration: Int,
    bufferMinDuration: Int,
    onSeekChange: (Int) -> Unit,
    onBufferChange: (Int, Int) -> Unit
) {
    TvStepperRow(
        title = "快进 / 快退时长",
        subtitle = "范围 5–30 秒，步进 1 秒",
        valueText = "${seekDuration} 秒",
        onDecrease = { onSeekChange((seekDuration - 1).coerceAtLeast(5)) },
        onIncrease = { onSeekChange((seekDuration + 1).coerceAtMost(30)) }
    )
    TvRowDivider()
    TvStepperRow(
        title = "最大缓冲",
        subtitle = "越大越流畅，占用内存也越多（50–300 秒）",
        valueText = "${bufferMaxDuration} 秒",
        onDecrease = {
            onBufferChange(bufferMinDuration, (bufferMaxDuration - 10).coerceAtLeast(50))
        },
        onIncrease = {
            onBufferChange(bufferMinDuration, (bufferMaxDuration + 10).coerceAtMost(300))
        }
    )
    TvRowDivider()
    TvStepperRow(
        title = "最小缓冲",
        subtitle = "保证播放前有足够缓存（20–150 秒）",
        valueText = "${bufferMinDuration} 秒",
        onDecrease = {
            onBufferChange((bufferMinDuration - 10).coerceAtLeast(20), bufferMaxDuration)
        },
        onIncrease = {
            onBufferChange((bufferMinDuration + 10).coerceAtMost(150), bufferMaxDuration)
        }
    )
}

@Composable
private fun AdBlockSection(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    TvActionRow(
        title = "广告屏蔽",
        subtitle = if (enabled) "播放时过滤 m3u8 中的广告片段" else "关闭",
        trailing = { TvSwitchIndicator(enabled) },
        onActivate = { onToggle(!enabled) }
    )
}

@Composable
private fun ImageSection(
    useProxy: Boolean,
    onToggleProxy: (Boolean) -> Unit,
    onClearCache: () -> Unit
) {
    TvActionRow(
        title = "图片代理",
        subtitle = if (useProxy) "通过后端代理加载图片" else "直接从CDN加载图片",
        trailing = { TvSwitchIndicator(useProxy) },
        onActivate = { onToggleProxy(!useProxy) }
    )
    TvRowDivider()
    TvActionRow(
        title = "清空图片缓存",
        subtitle = "清除本地缓存的图片数据",
        trailing = { TvChevron() },
        onActivate = onClearCache
    )
}

@Composable
private fun DevSection(
    forceTvMode: Boolean,
    onToggle: (Boolean) -> Unit
) {
    TvActionRow(
        title = "强制TV模式",
        subtitle = if (forceTvMode) "强制使用TV布局（重启应用生效）" else "使用设备默认布局",
        trailing = { TvSwitchIndicator(forceTvMode) },
        onActivate = { onToggle(!forceTvMode) }
    )
}

@Composable
private fun AboutSection(
    versionName: String,
    serverName: String?,
    username: String?,
    userRole: String?
) {
    TvInfoRow(title = "版本", value = "NasTV v$versionName")
    TvRowDivider()
    TvInfoRow(title = "服务器", value = serverName ?: "-")
    TvRowDivider()
    TvInfoRow(title = "登录用户", value = username?.let { "$it（${roleLabel(userRole)}）" } ?: "未登录")
}

private fun roleLabel(role: String?): String = when (role) {
    "admin" -> "管理员"
    "user" -> "普通用户"
    null, "" -> "-"
    else -> role
}

// ---------------- 基础控件 ----------------

@Composable
private fun TvNavItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    var focused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .background(
                when {
                    selected -> NasTVPrimaryGold.copy(alpha = 0.18f)
                    focused -> ROW_FOCUS_BG
                    else -> Color.Transparent
                },
                RoundedCornerShape(24.dp)
            )
            .border(
                2.dp,
                if (focused) NasTVPrimaryGold else Color.Transparent,
                RoundedCornerShape(24.dp)
            )
            .padding(horizontal = 22.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            color = when {
                focused || selected -> NasTVPrimaryGold
                else -> NasTVTextSecondary
            },
            fontSize = 18.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
        )
    }
}

/**
 * 可操作的行：OK 触发 [onActivate]，左右键触发 [onLeft] / [onRight]（用于数值、开关）。
 */
@Composable
private fun TvActionRow(
    title: String,
    subtitle: String? = null,
    focusRequester: FocusRequester? = null,
    onActivate: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {}
) {
    var focused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(10.dp))
            .clickable { onActivate?.invoke() }
            .background(
                if (focused) ROW_FOCUS_BG else Color.Transparent,
                RoundedCornerShape(10.dp)
            )
            .border(
                2.dp,
                if (focused) NasTVPrimaryGold else Color.Transparent,
                RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingRowContent(title = title, subtitle = subtitle, trailing = trailing)
    }
}

/**
 * 数值调整行：按 OK 进入「调整中」状态，此时左右键才改值；
 * 未进入调整状态或按 OK 退出后，左右键交给焦点系统（可以回到左侧分类）。
 */
@Composable
private fun TvStepperRow(
    title: String,
    subtitle: String,
    valueText: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }

    // 焦点离开（含用左右键回到分类栏）自动退出调整状态
    LaunchedEffect(focused) { if (!focused) editing = false }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable { editing = !editing }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                if (!editing) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        onDecrease()
                        true
                    }

                    Key.DirectionRight -> {
                        onIncrease()
                        true
                    }

                    else -> false
                }
            }
            .background(
                when {
                    editing -> NasTVPrimaryGold.copy(alpha = 0.12f)
                    focused -> ROW_FOCUS_BG
                    else -> Color.Transparent
                },
                RoundedCornerShape(10.dp)
            )
            .border(
                2.dp,
                when {
                    editing -> NasTVPrimaryGold
                    focused -> NasTVPrimaryGold.copy(alpha = 0.6f)
                    else -> Color.Transparent
                },
                RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingRowContent(
            title = title,
            subtitle = if (editing) "左右键调整，按 OK 完成" else "$subtitle · 按 OK 调整",
            trailing = {
                if (editing) {
                    TvStepIndicator(valueText)
                } else {
                    Text(text = valueText, color = Color.White, fontSize = 16.sp)
                }
            }
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.SettingRowContent(
    title: String,
    subtitle: String?,
    trailing: @Composable () -> Unit
) {
    Column(modifier = Modifier.weight(1f)) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                color = NasTVTextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
    Spacer(modifier = Modifier.width(16.dp))
    trailing()
}

/** 只读行（版本、服务器等），不参与焦点 */
@Composable
private fun TvInfoRow(
    title: String,
    value: String,
    subtitle: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusable(false)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(text = subtitle, color = NasTVTextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = value, color = NasTVTextSecondary, fontSize = 16.sp)
    }
}

@Composable
private fun TvRowDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(1.dp)
            .background(DIVIDER_COLOR)
    )
}

@Composable
private fun TvSwitchIndicator(checked: Boolean) {
    Box(
        modifier = Modifier
            .size(width = 52.dp, height = 30.dp)
            .background(
                if (checked) NasTVPrimaryGold else Color(0xFF4A4A4A),
                RoundedCornerShape(15.dp)
            )
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(Color.White, CircleShape)
        )
    }
}

@Composable
private fun TvStepIndicator(value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(text = "‹", color = NasTVPrimaryGold, fontSize = 22.sp)
        Text(
            text = value,
            color = NasTVPrimaryGold,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium
        )
        Text(text = "›", color = NasTVPrimaryGold, fontSize = 22.sp)
    }
}

@Composable
private fun TvChevron() {
    Text(text = "›", color = NasTVTextSecondary, fontSize = 22.sp)
}
