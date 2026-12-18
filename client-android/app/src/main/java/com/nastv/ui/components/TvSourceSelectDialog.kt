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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nastv.data.model.VideoSource
import com.nastv.ui.theme.NasTVPrimaryGold
import com.nastv.ui.theme.NasTVSurface
import com.nastv.ui.theme.NasTVTextSecondary

/**
 * 选择搜索站源的弹窗。
 *
 * 不用默认 AlertDialog：它在 960dp 宽屏上只能拿到约 280dp，塞 4 列复选框会把站名挤成竖排。
 * 这里改为自定义 Dialog，宽度按屏宽占比并限制最大宽度，复选框自绘以压缩占位。
 */
@Composable
fun TvSourceSelectDialog(
    sources: List<VideoSource>,
    selectedIds: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit
) {
    val checkedState = remember(sources, selectedIds) {
        val map = mutableStateMapOf<String, Boolean>()
        sources.forEach { map[it.id] = selectedIds.contains(it.id) }
        map
    }

    val columns = if (sources.size <= 3) 2 else if (sources.size <= 6) 3 else 4

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .widthIn(max = 820.dp),
            shape = RoundedCornerShape(16.dp),
            color = NasTVSurface,
            tonalElevation = 8.dp
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    "选择搜索站源",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    var selectAllFocused by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .onFocusChanged { selectAllFocused = it.isFocused }
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { sources.forEach { checkedState[it.id] = true } }
                            .border(2.dp, if (selectAllFocused) NasTVPrimaryGold else Color.Transparent, RoundedCornerShape(6.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("全选", color = NasTVPrimaryGold, fontSize = 15.sp)
                    }
                    var cancelAllFocused by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .onFocusChanged { cancelAllFocused = it.isFocused }
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { sources.forEach { checkedState[it.id] = false } }
                            .border(2.dp, if (cancelAllFocused) NasTVPrimaryGold else Color.Transparent, RoundedCornerShape(6.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("取消全选", color = NasTVPrimaryGold, fontSize = 15.sp)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(sources, key = { it.id }) { source ->
                        val isChecked = checkedState[source.id] ?: false
                        var isFocused by remember { mutableStateOf(false) }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isFocused = it.isFocused }
                                .border(2.dp, if (isFocused) NasTVPrimaryGold else Color.Transparent, RoundedCornerShape(8.dp))
                                .then(
                                    if (isChecked)
                                        Modifier.background(
                                            NasTVPrimaryGold.copy(alpha = 0.1f),
                                            RoundedCornerShape(8.dp)
                                        )
                                    else Modifier
                                )
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { checkedState[source.id] = !isChecked }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            CheckSquare(checked = isChecked)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = source.name,
                                color = Color.White,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val checkedCount = checkedState.values.count { it }
                Text(
                    text = "已选择 $checkedCount / ${sources.size} 个站源",
                    color = NasTVTextSecondary,
                    fontSize = 13.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    var cancelFocused by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .onFocusChanged { cancelFocused = it.isFocused }
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onDismiss() }
                            .border(2.dp, if (cancelFocused) NasTVPrimaryGold else Color.Transparent, RoundedCornerShape(6.dp))
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text("取消", color = NasTVTextSecondary, fontSize = 16.sp)
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    var confirmFocused by remember { mutableStateOf(false) }
                    val hasSelection = checkedState.values.any { it }
                    Box(
                        modifier = Modifier
                            .onFocusChanged { confirmFocused = it.isFocused }
                            .then(
                                if (hasSelection) Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                                    val selected = checkedState.filter { it.value }.keys
                                    if (selected.isNotEmpty()) onConfirm(selected)
                                } else Modifier
                            )
                            .border(2.dp, if (confirmFocused) NasTVPrimaryGold else Color.Transparent, RoundedCornerShape(6.dp))
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            "确定",
                            color = if (hasSelection) NasTVPrimaryGold else NasTVTextSecondary,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        }
        }
    }
}

/** 自绘复选框：固定 22dp，不受 Material Checkbox 48dp 最小触控区的挤压 */
@Composable
private fun CheckSquare(checked: Boolean) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (checked) NasTVPrimaryGold else Color.Transparent)
            .border(
                2.dp,
                if (checked) NasTVPrimaryGold else NasTVTextSecondary,
                RoundedCornerShape(4.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
