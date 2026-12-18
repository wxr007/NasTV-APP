package com.nastv.ui.components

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nastv.ui.theme.NasTVPrimaryGold
import com.nastv.ui.theme.NasTVSurface
import com.nastv.ui.theme.NasTVSurfaceLight
import com.nastv.ui.theme.NasTVTextSecondary

/**
 * TV 表单字段定义。
 */
data class TvFormField(
    val label: String,
    val initialValue: String = "",
    val placeholder: String = "",
    /** 密码字段：输入过程中按 • 显示 */
    val isPassword: Boolean = false,
    /** 追加到屏幕键盘的自定义键，例如地址需要 ".", ":", "/" */
    val extraKeys: List<String> = emptyList(),
    /** 该字段激活时屏幕键盘的初始大小写；用户名这类通常小写的字段可传 false */
    val startUppercase: Boolean = true
)

private val BORDER_IDLE = Color(0xFF3A3A3A)
private val FIELD_BACKGROUND = Color(0xFF2A2A2A)

/**
 * 遥控器友好的表单弹窗：左侧字段 + 右侧屏幕键盘，全部控件带金黄色聚焦框。
 *
 * - 上下键在字段与键盘之间移动，OK 键把焦点所在的字段设为「正在输入」
 * - [secondaryLabel] / [onSecondary] 用于「测试连接」这类附加动作
 * - [statusText] 用于显示附加动作的结果（如连接成功/失败）
 */
@Composable
fun TvFormDialog(
    title: String,
    fields: List<TvFormField>,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit,
    confirmText: String = "确定",
    confirmEnabled: (List<String>) -> Boolean = { values -> values.all { it.isNotBlank() } },
    secondaryLabel: String? = null,
    onSecondary: ((List<String>) -> Unit)? = null,
    statusText: String? = null,
    busy: Boolean = false
) {
    val values = remember { mutableStateListOf<String>().apply { fields.forEach { add(it.initialValue) } } }
    var activeIndex by remember { mutableStateOf(0) }
    val fieldRequesters = remember { List(fields.size) { FocusRequester() } }

    LaunchedEffect(Unit) { runCatching { fieldRequesters.firstOrNull()?.requestFocus() } }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                // 遥控器数字键直接写进当前正在输入的字段（主键盘/小键盘 0-9 均可）
                .onPreviewKeyEvent { event ->
                    val digit = event.remoteDigitOrNull() ?: return@onPreviewKeyEvent false
                    val index = activeIndex
                    if (index in values.indices) {
                        values[index] = values[index] + digit
                        true
                    } else {
                        false
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .widthIn(max = 900.dp),
                shape = RoundedCornerShape(16.dp),
                color = NasTVSurface,
                tonalElevation = 8.dp
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(verticalAlignment = Alignment.Top) {
                        // 左侧：字段 + 状态 + 按钮
                        Column(modifier = Modifier.weight(1f)) {
                            fields.forEachIndexed { index, field ->
                                TvFormFieldRow(
                                    field = field,
                                    value = values.getOrElse(index) { "" },
                                    active = index == activeIndex,
                                    onClick = {
                                        activeIndex = index
                                        fieldRequesters[index].requestFocus()
                                    },
                                    modifier = Modifier.focusRequester(fieldRequesters[index]),
                                    // 焦点移到哪个字段，那个字段就是当前输入目标
                                    onFocused = { activeIndex = index }
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                            }

                            if (!statusText.isNullOrBlank()) {
                                Text(
                                    text = statusText,
                                    color = if (statusText.contains("成功")) Color(0xFF22C55E) else Color(0xFFEF4444),
                                    fontSize = 14.sp
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (secondaryLabel != null && onSecondary != null) {
                                    TvDialogButton(
                                        label = secondaryLabel,
                                        enabled = !busy,
                                        onClick = { onSecondary(values.toList()) }
                                    )
                                }
                                TvDialogButton(
                                    label = "取消",
                                    enabled = !busy,
                                    onClick = onDismiss
                                )
                                TvDialogButton(
                                    label = if (busy) "处理中…" else confirmText,
                                    enabled = !busy && confirmEnabled(values.toList()),
                                    primary = true,
                                    onClick = { onConfirm(values.toList()) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(24.dp))

                        // 右侧：屏幕键盘（符号键跟随当前输入字段）
                        TvSearchKeyboard(
                            onKeyPress = { char ->
                                val index = activeIndex
                                if (index in values.indices) values[index] = values[index] + char
                            },
                            onClear = {
                                val index = activeIndex
                                if (index in values.indices) values[index] = ""
                            },
                            onDelete = {
                                val index = activeIndex
                                if (index in values.indices && values[index].isNotEmpty()) {
                                    values[index] = values[index].dropLast(1)
                                }
                            },
                            extraKeys = fields.getOrNull(activeIndex)?.extraKeys ?: emptyList(),
                            startUppercase = fields.getOrNull(activeIndex)?.startUppercase ?: true
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvFormFieldRow(
    field: TvFormField,
    value: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {}
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor = when {
        focused -> NasTVPrimaryGold
        active -> NasTVPrimaryGold.copy(alpha = 0.55f)
        else -> BORDER_IDLE
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .background(FIELD_BACKGROUND, RoundedCornerShape(8.dp))
            .border(2.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = field.label, color = NasTVTextSecondary, fontSize = 12.sp)
            if (active) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "输入中", color = NasTVPrimaryGold, fontSize = 12.sp)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))

        val display = when {
            field.isPassword -> if (value.isEmpty()) "" else "•".repeat(value.length.coerceAtMost(32))
            else -> value
        }
        Text(
            text = display.ifEmpty { field.placeholder },
            color = if (display.isEmpty()) NasTVTextSecondary.copy(alpha = 0.7f) else Color.White,
            fontSize = 18.sp,
            maxLines = 1
        )
    }
}

/**
 * TV 弹窗按钮：金黄色聚焦边框，禁用态变灰且不可聚焦。
 */
@Composable
fun TvDialogButton(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .background(
                if (primary && enabled) NasTVPrimaryGold.copy(alpha = 0.16f) else NasTVSurfaceLight,
                RoundedCornerShape(8.dp)
            )
            .border(
                2.dp,
                if (focused) NasTVPrimaryGold else BORDER_IDLE,
                RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            color = when {
                !enabled -> NasTVTextSecondary.copy(alpha = 0.45f)
                primary -> NasTVPrimaryGold
                else -> Color.White
            },
            fontSize = 16.sp,
            fontWeight = if (primary) FontWeight.Medium else FontWeight.Normal
        )
    }
}

/**
 * TV 二次确认弹窗（删除等破坏性操作）。
 */
@Composable
fun TvConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "确定",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val cancelRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { cancelRequester.requestFocus() } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.widthIn(min = 420.dp, max = 620.dp),
                shape = RoundedCornerShape(16.dp),
                color = NasTVSurface,
                tonalElevation = 8.dp
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(text = title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = message, color = NasTVTextSecondary, fontSize = 15.sp, lineHeight = 22.sp)
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TvDialogButton(
                            label = "取消",
                            modifier = Modifier.focusRequester(cancelRequester),
                            onClick = onDismiss
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        TvDialogButton(
                            label = confirmText,
                            primary = true,
                            onClick = onConfirm
                        )
                    }
                }
            }
        }
    }
}
