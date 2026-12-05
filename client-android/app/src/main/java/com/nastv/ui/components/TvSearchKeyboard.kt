@file:OptIn(ExperimentalComposeUiApi::class)
package com.nastv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nastv.ui.theme.NasTVPrimaryGold

/** 键盘固定 7 列，每键四周留 [KEY_PADDING] 间距 */
private const val KEY_COLUMNS = 7
private val KEY_PADDING = 3.dp

@Composable
fun TvSearchKeyboard(
    onKeyPress: (String) -> Unit,
    onClear: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    keySize: Dp = 40.dp,
    /** 追加的自定义键，用于地址/密码等场景（如 ".", ":", "/", "-", "_"） */
    extraKeys: List<String> = emptyList(),
    /** 字母键盘初始是否为大写；用户名等区分大小写的场景可传 false 默认小写 */
    startUppercase: Boolean = true
) {
    // 大小写模式：遥控器按「大写/小写」键切换，字母键的显示与输入字符同步变化。
    // 以 startUppercase 为 key，切换输入字段时回到该字段的默认模式。
    var uppercase by remember(startUppercase) { mutableStateOf(startUppercase) }

    val keys = remember(extraKeys) {
        listOf(
            "A", "B", "C", "D", "E", "F", "G",
            "H", "I", "J", "K", "L", "M", "N",
            "O", "P", "Q", "R", "S", "T", "U",
            "V", "W", "X", "Y", "Z", "0", "1",
            "2", "3", "4", "5", "6", "7", "8", "9"
        ) + extraKeys
    }

    // 固定 7 列 + 每键 (keySize + 6dp) 的尺寸：Row 布局里不会再抢走全部宽度，
    // 高度也按行数算死，避免 LazyVerticalGrid 撑满父容器留下大片空白
    val columns = KEY_COLUMNS
    val pitch = keySize + KEY_PADDING * 2
    val keyRows = (keys.size + columns - 1) / columns
    val filler = (columns - keys.size % columns) % columns
    val totalRows = keyRows + 1

    Column(modifier = modifier) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .width(pitch * columns)
                .height(pitch * totalRows),
            userScrollEnabled = false
        ) {
            // 字母/数字（+ 可选符号）键盘；字母按键跟随大小写模式
            items(items = keys) { key ->
                val isLetter = key.length == 1 && key[0] in 'A'..'Z'
                val char = if (isLetter && !uppercase) key.lowercase() else key
                KeyboardKey(
                    text = char,
                    onClick = { onKeyPress(char) },
                    size = keySize
                )
            }

            // 占位：把最后一行补满，让「清空/删除」始终从新的一行开始
            if (filler > 0) {
                item(span = { GridItemSpan(filler) }) {
                    Spacer(modifier = Modifier.height(1.dp))
                }
            }

            // 底部功能键：大小写切换（占1列）
            item(span = { GridItemSpan(1) }) {
                KeyboardKey(
                    text = if (uppercase) "大写" else "小写",
                    onClick = { uppercase = !uppercase },
                    size = keySize,
                    isAction = true,
                    isToggled = !uppercase,
                    // 切换键允许方向键正常离开，避免焦点被锁死
                    blockExit = false
                )
            }
            // 清空（占3列）
            item(span = { GridItemSpan(3) }) {
                KeyboardKey(
                    text = "清空",
                    onClick = onClear,
                    size = keySize,
                    isAction = true
                )
            }
            // 删除（占3列）
            item(span = { GridItemSpan(3) }) {
                KeyboardKey(
                    text = "删除",
                    onClick = onDelete,
                    size = keySize,
                    isAction = true
                )
            }
        }
    }
}

@Composable
private fun KeyboardKey(
    text: String,
    onClick: () -> Unit,
    size: Dp,
    isAction: Boolean = false,
    /** 常亮高亮（如小写模式下的「小写」键） */
    isToggled: Boolean = false,
    /** 是否屏蔽方向键退出；功能键默认屏蔽，切换键可移出 */
    blockExit: Boolean = isAction
) {
    val goldColor = NasTVPrimaryGold
    var isFocused by remember { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(KEY_PADDING)
            .width(size)
            .height(size)
            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .then(
                if (isFocused || isToggled) Modifier.border(2.dp, goldColor, RoundedCornerShape(6.dp))
                else Modifier
            )
            .then(
                if (blockExit) Modifier.focusProperties {
                    exit = { FocusRequester.Cancel }
                } else Modifier
            )
            .then(
                if (isAction) {
                    Modifier.background(
                        Color.White.copy(alpha = 0.08f),
                        RoundedCornerShape(6.dp)
                    )
                } else Modifier
            ),
    ) {
        androidx.compose.material3.Text(
            text = text,
            color = if (isToggled) goldColor else Color.White,
            fontSize = if (isAction) 13.sp else 15.sp,
            fontWeight = if (isAction) FontWeight.Normal else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
