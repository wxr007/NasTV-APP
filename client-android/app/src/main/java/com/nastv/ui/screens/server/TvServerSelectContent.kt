package com.nastv.ui.screens.server

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nastv.data.model.Server
import com.nastv.ui.components.TvConfirmDialog
import com.nastv.ui.components.TvDialogButton
import com.nastv.ui.components.TvFormDialog
import com.nastv.ui.components.TvFormField
import com.nastv.ui.theme.NasTVBackground
import com.nastv.ui.theme.NasTVPrimaryGold
import com.nastv.ui.theme.NasTVSurface
import com.nastv.ui.theme.NasTVTextSecondary

private val IDLE_BORDER = Color(0xFF3A3A3A)

/** 服务器地址需要的额外按键 */
private val URL_EXTRA_KEYS = listOf(".", ":", "/", "-", "_", "?")

/**
 * TV 端服务器列表：全遥控器友好，列表项 / 按钮 / 键盘全部带金黄色聚焦框。
 */
@Composable
fun TvServerSelectContent(
    viewModel: ServerSelectViewModel,
    onServerSelected: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    val servers by viewModel.servers.collectAsState(initial = emptyList())

    var showAddDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Server?>(null) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }

    val loading = state is ServerSelectState.Loading || testing
    val firstFocusRequester = remember { FocusRequester() }
    var focusRequested by remember { mutableStateOf(false) }

    LaunchedEffect(state) {
        when (val s = state) {
            is ServerSelectState.ServerSelected -> onServerSelected(s.serverId)
            else -> {}
        }
    }

    // 首次进入把焦点落到第一个可操作元素上，避免遥控器方向键无处可去
    LaunchedEffect(servers.size, loading) {
        if (!focusRequested && !loading) {
            runCatching { firstFocusRequester.requestFocus() }
            focusRequested = true
        }
    }

    BackHandler(enabled = showAddDialog || pendingDelete != null) {
        showAddDialog = false
        pendingDelete = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NasTVBackground)
            .padding(horizontal = 40.dp, vertical = 28.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部标题 + 添加按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Storage,
                    contentDescription = null,
                    tint = NasTVPrimaryGold,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "选择服务器",
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "共 ${servers.size} 个服务器，按 OK 进入，方向键选择「删除」可移除",
                        color = NasTVTextSecondary,
                        fontSize = 13.sp
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                TvDialogButton(
                    label = "＋ 添加服务器",
                    primary = true,
                    modifier = Modifier
                        .then(
                            if (servers.isEmpty()) Modifier.focusRequester(firstFocusRequester)
                            else Modifier
                        ),
                    onClick = { showAddDialog = true }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (servers.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Storage,
                            contentDescription = null,
                            tint = NasTVTextSecondary,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text("还没有服务器，先添加一个", color = NasTVTextSecondary, fontSize = 16.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(servers, key = { it.id }) { server ->
                        TvServerRow(
                            server = server,
                            onSelect = { viewModel.selectServer(server.id) },
                            onDelete = { pendingDelete = server },
                            modifier = if (servers.firstOrNull()?.id == server.id) {
                                Modifier.focusRequester(firstFocusRequester)
                            } else {
                                Modifier
                            }
                        )
                    }
                }
            }
        }

        if (loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = NasTVPrimaryGold)
            }
        }

        if (state is ServerSelectState.Error) {
            val message = (state as ServerSelectState.Error).message
            TvConfirmDialog(
                title = "出错了",
                message = message,
                confirmText = "知道了",
                onConfirm = { viewModel.clearError() },
                onDismiss = { viewModel.clearError() }
            )
        }
    }

    if (showAddDialog) {
        TvFormDialog(
            title = "添加服务器",
            fields = listOf(
                TvFormField(
                    label = "名称（可选）",
                    placeholder = "我的服务器"
                ),
                TvFormField(
                    label = "服务器地址",
                    initialValue = "http://",
                    placeholder = "http://192.168.0.12:3600",
                    extraKeys = URL_EXTRA_KEYS
                )
            ),
            confirmText = "添加",
            confirmEnabled = { values -> values.getOrNull(1)?.isNotBlank() == true },
            secondaryLabel = "测试连接",
            onSecondary = { values ->
                val url = values.getOrNull(1)?.trim().orEmpty()
                if (url.isNotBlank()) {
                    testing = true
                    statusText = "正在连接…"
                    viewModel.checkServerHealth(url) { ok ->
                        testing = false
                        statusText = if (ok) "连接成功" else "连接失败，请检查地址和网络"
                    }
                }
            },
            statusText = statusText,
            busy = testing,
            onDismiss = { showAddDialog = false },
            onConfirm = { values ->
                val name = values.getOrNull(0)?.trim().orEmpty()
                val url = values.getOrNull(1)?.trim().orEmpty()
                viewModel.addServer(name, url) { server ->
                    showAddDialog = false
                    statusText = null
                    if (server != null) viewModel.selectServer(server.id)
                }
            }
        )
    }

    pendingDelete?.let { server ->
        TvConfirmDialog(
            title = "删除服务器",
            message = "确定删除「${server.name}」吗？删除后需要重新添加才能连接。",
            confirmText = "删除",
            onConfirm = {
                viewModel.removeServer(server.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun TvServerRow(
    server: Server,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    var deleteFocused by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onSelect)
            .background(
                if (focused) Color(0xFF2A2A2A) else NasTVSurface,
                RoundedCornerShape(10.dp)
            )
            .border(
                2.dp,
                if (focused) NasTVPrimaryGold else IDLE_BORDER,
                RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Storage,
            contentDescription = null,
            tint = if (focused) NasTVPrimaryGold else NasTVTextSecondary,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = server.name.ifBlank { server.url },
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = server.url,
                color = NasTVTextSecondary,
                fontSize = 13.sp,
                maxLines = 1
            )
        }

        // 删除：独立焦点，方向键右移到它上面
        Row(
            modifier = Modifier
                .onFocusChanged { deleteFocused = it.isFocused }
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onDelete)
                .border(
                    2.dp,
                    if (deleteFocused) NasTVPrimaryGold else Color.Transparent,
                    RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Delete,
                contentDescription = "删除",
                tint = if (deleteFocused) NasTVPrimaryGold else Color(0xFFEF4444),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "删除",
                color = if (deleteFocused) NasTVPrimaryGold else NasTVTextSecondary,
                fontSize = 14.sp
            )
        }
    }
}
