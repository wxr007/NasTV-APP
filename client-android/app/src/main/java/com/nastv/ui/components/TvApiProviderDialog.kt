package com.nastv.ui.components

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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nastv.ui.screens.search.ApiProvider
import com.nastv.ui.theme.NasTVPrimaryGold
import com.nastv.ui.theme.NasTVSurface
import com.nastv.ui.theme.NasTVTextSecondary

@Composable
fun TvApiProviderDialog(
    currentProvider: ApiProvider,
    onDismiss: () -> Unit,
    onConfirm: (ApiProvider) -> Unit
) {
    var selected by remember { mutableStateOf(currentProvider) }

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
                .fillMaxWidth(0.6f)
                .widthIn(max = 720.dp),
            shape = RoundedCornerShape(16.dp),
            color = NasTVSurface,
            tonalElevation = 8.dp
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    "选择热词/联想词来源",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(modifier = Modifier.selectableGroup()) {
                    ProviderOption(
                        label = "腾讯",
                        description = "热词：360kan | 联想：腾讯 smartbox",
                        isSelected = selected == ApiProvider.TENCENT,
                        onClick = { selected = ApiProvider.TENCENT }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    ProviderOption(
                        label = "爱奇艺 + 360kan",
                        description = "热词：360kan | 联想：爱奇艺 suggest",
                        isSelected = selected == ApiProvider.IQIYI_360,
                        onClick = { selected = ApiProvider.IQIYI_360 }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    ProviderOption(
                        label = "豆瓣",
                        description = "热词：360kan | 联想：豆瓣 suggest",
                        isSelected = selected == ApiProvider.DOUBAN,
                        onClick = { selected = ApiProvider.DOUBAN }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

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
                    Box(
                        modifier = Modifier
                            .onFocusChanged { confirmFocused = it.isFocused }
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onConfirm(selected) }
                            .border(2.dp, if (confirmFocused) NasTVPrimaryGold else Color.Transparent, RoundedCornerShape(6.dp))
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text("确定", color = NasTVPrimaryGold, fontSize = 16.sp)
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ProviderOption(
    label: String,
    description: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused }
            .border(2.dp, if (isFocused) NasTVPrimaryGold else Color.Transparent, RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
            .selectable(
                selected = isSelected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .padding(vertical = 6.dp, horizontal = 6.dp)
    ) {
        RadioButton(
            selected = isSelected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = NasTVPrimaryGold,
                unselectedColor = NasTVTextSecondary
            )
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = label,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            )
            Text(
                text = description,
                color = NasTVTextSecondary,
                fontSize = 12.sp
            )
        }
    }
}
