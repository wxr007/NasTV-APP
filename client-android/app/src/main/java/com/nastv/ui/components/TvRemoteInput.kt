package com.nastv.ui.components

import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint

/**
 * 遥控器/实体键盘的数字键 → 对应数字字符。
 * 主键盘 0–9 与小键盘 0–9 的 utf16CodePoint 都是 '0'..'9'，一处覆盖两种键位。
 * 非数字键或非按下事件返回 null。
 */
fun KeyEvent.remoteDigitOrNull(): String? {
    if (type != KeyEventType.KeyDown) return null
    val codePoint = utf16CodePoint
    return if (codePoint in '0'.code..'9'.code) codePoint.toChar().toString() else null
}
