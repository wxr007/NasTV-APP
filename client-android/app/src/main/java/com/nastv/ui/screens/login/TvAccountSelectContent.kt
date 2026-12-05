package com.nastv.ui.screens.login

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
import androidx.compose.material.icons.filled.Person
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
import com.nastv.data.model.Account
import com.nastv.ui.components.TvConfirmDialog
import com.nastv.ui.components.TvDialogButton
import com.nastv.ui.components.TvFormDialog
import com.nastv.ui.components.TvFormField
import com.nastv.ui.theme.NasTVBackground
import com.nastv.ui.theme.NasTVPrimaryGold
import com.nastv.ui.theme.NasTVSurface
import com.nastv.ui.theme.NasTVTextSecondary

private val IDLE_BORDER = Color(0xFF3A3A3A)

/**
 * TV 端用户（账号）列表：遥控器友好，列表项 / 按钮 / 键盘均带金黄色聚焦框。
 */
@Composable
fun TvAccountSelectContent(
    viewModel: LoginViewModel,
    serverId: String,
    onLoginSuccess: () -> Unit,
    onBack: () -> Unit
) {
    val loginState by viewModel.loginState.collectAsState()
    val server by viewModel.server.collectAsState()
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val requireLoginOnStart by viewModel.requireLoginOnStart.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Account?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pendingPasswordAccount by remember { mutableStateOf<Account?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    val loadingState = loginState is LoginState.Loading
    // 密码校验时由弹窗自己显示「处理中」，不再叠一层全屏遮罩
    val busy = loadingState && pendingPasswordAccount == null
    val firstFocusRequester = remember { FocusRequester() }
    var focusRequested by remember { mutableStateOf(false) }

    BackHandler { if (!busy) onBack() }

    LaunchedEffect(serverId) { viewModel.loadServer(serverId) }

    LaunchedEffect(loginState) {
        when (val s = loginState) {
            is LoginState.Success -> onLoginSuccess()
            is LoginState.Error -> {
                if (pendingPasswordAccount != null) {
                    passwordError = s.message
                } else {
                    errorMessage = s.message
                }
            }

            else -> {}
        }
    }

    LaunchedEffect(accounts.size, busy) {
        if (!focusRequested && !busy) {
            runCatching { firstFocusRequester.requestFocus() }
            focusRequested = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NasTVBackground)
            .padding(horizontal = 40.dp, vertical = 28.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = NasTVPrimaryGold,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = server?.name ?: "选择用户",
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = server?.url ?: "按返回键更换服务器",
                        color = NasTVTextSecondary,
                        fontSize = 13.sp
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                TvDialogButton(
                    label = "＋ 添加用户",
                    primary = true,
                    modifier = Modifier.then(
                        if (accounts.isEmpty()) Modifier.focusRequester(firstFocusRequester)
                        else Modifier
                    ),
                    onClick = { showAddDialog = true }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (accounts.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = NasTVTextSecondary,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "还没有用户，先添加一个账号",
                            color = NasTVTextSecondary,
                            fontSize = 16.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(accounts, key = { it.id }) { account ->
                        TvAccountRow(
                            account = account,
                            onSelect = {
                                if (requireLoginOnStart) {
                                    pendingPasswordAccount = account
                                    passwordError = null
                                } else {
                                    viewModel.loginWithAccount(account)
                                }
                            },
                            onDelete = { pendingDelete = account },
                            modifier = if (accounts.firstOrNull()?.id == account.id) {
                                Modifier.focusRequester(firstFocusRequester)
                            } else {
                                Modifier
                            }
                        )
                    }
                }
            }
        }

        if (busy) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = NasTVPrimaryGold)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("登录中…", color = Color.White, fontSize = 15.sp)
                }
            }
        }
    }

    if (showAddDialog) {
        TvFormDialog(
            title = "添加用户",
            fields = listOf(
                TvFormField(
                    label = "用户名",
                    placeholder = "登录用户名",
                    extraKeys = listOf("_", ".", "-"),
                    // NAS 用户名通常小写，默认进小写模式；键盘上的「小写」键可切回大写
                    startUppercase = false
                ),
                TvFormField(
                    label = "密码",
                    placeholder = "登录密码",
                    isPassword = true,
                    extraKeys = listOf("_", "-", ".", "!", "@", "#")
                )
            ),
            confirmText = "添加",
            onDismiss = { showAddDialog = false },
            onConfirm = { values ->
                val username = values.getOrNull(0)?.trim().orEmpty()
                val password = values.getOrNull(1).orEmpty()
                if (username.isNotBlank() && password.isNotBlank()) {
                    viewModel.addAccount(username, password) { success ->
                        if (success) showAddDialog = false
                    }
                }
            }
        )
    }

    pendingDelete?.let { account ->
        TvConfirmDialog(
            title = "删除用户",
            message = "确定删除账号「${account.username}」吗？",
            confirmText = "删除",
            onConfirm = {
                viewModel.removeAccount(account.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    pendingPasswordAccount?.let { account ->
        TvFormDialog(
            title = "输入密码",
            fields = listOf(
                TvFormField(
                    label = "用户 ${account.username}",
                    placeholder = "请输入登录密码",
                    isPassword = true,
                    extraKeys = listOf("_", "-", ".", "!", "@", "#")
                )
            ),
            confirmText = "登录",
            statusText = passwordError,
            busy = loadingState,
            onDismiss = {
                if (!loadingState) {
                    pendingPasswordAccount = null
                    passwordError = null
                }
            },
            onConfirm = { values ->
                val password = values.getOrNull(0).orEmpty()
                if (password.isNotBlank()) {
                    passwordError = null
                    viewModel.loginWithPassword(account, password)
                }
            }
        )
    }

    errorMessage?.let { message ->
        TvConfirmDialog(
            title = "登录失败",
            message = message,
            confirmText = "知道了",
            onConfirm = { errorMessage = null },
            onDismiss = { errorMessage = null }
        )
    }
}

@Composable
private fun TvAccountRow(
    account: Account,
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
            Icons.Default.Person,
            contentDescription = null,
            tint = if (focused) NasTVPrimaryGold else NasTVTextSecondary,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = account.username,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "按 OK 直接登录",
                color = NasTVTextSecondary,
                fontSize = 13.sp
            )
        }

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
