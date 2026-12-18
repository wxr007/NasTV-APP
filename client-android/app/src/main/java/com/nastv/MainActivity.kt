package com.nastv

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.navigation.compose.rememberNavController
import com.nastv.data.local.PreferencesRepository
import com.nastv.ui.navigation.NavGraph
import com.nastv.ui.theme.LocalIsTv
import com.nastv.ui.theme.NasTVTheme
import com.nastv.utils.DeviceUtils
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    // 全局菜单键回调
    var onMenuKeyPressed: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val context = LocalContext.current
            val configuration = LocalConfiguration.current
            val forceTvMode by preferencesRepository.forceTvModeFlow.collectAsState(initial = false)
            val themeMode by preferencesRepository.themeModeFlow.collectAsState(initial = "system")
            
            val isTv = remember(forceTvMode) {
                if (forceTvMode) true else DeviceUtils.isTvDevice(context)
            }

            // 统一逻辑宽度为 960dp：各机顶盒上报的 densityDpi 不一致（720p@320dpi 只有 640dp 宽，
            // 4K@320dpi 有 1920dp 宽），写死的 dp/sp 会随盒子变得过挤或过小。
            // 这里按实际输出像素宽重算 density，让所有盒子都得到同样的 960×540dp 画布。
            val tvDensity = remember(
                configuration.screenWidthDp,
                configuration.screenHeightDp,
                configuration.densityDpi
            ) {
                val widthPx = context.resources.displayMetrics.widthPixels
                if (widthPx > 0) widthPx / 960f else 1f
            }
            val densityOverride = remember(tvDensity) {
                // 统一 fontScale = 1f，避免不同盒子系统字号设置导致文字缩放不一致
                Density(density = tvDensity, fontScale = 1f)
            }
            
            val systemDark = isSystemInDarkTheme()
            val darkTheme = remember(themeMode, systemDark) {
                when (themeMode) {
                    "dark" -> true
                    "light" -> false
                    else -> systemDark
                }
            }

            CompositionLocalProvider(LocalDensity provides densityOverride) {
                NasTVTheme(darkTheme = darkTheme, isTv = isTv) {
                    CompositionLocalProvider(LocalIsTv provides isTv) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            val navController = rememberNavController()
                            NavGraph(navController = navController)
                        }
                    }
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // 监听菜单键
        if (event.keyCode == KeyEvent.KEYCODE_MENU && event.action == KeyEvent.ACTION_DOWN) {
            onMenuKeyPressed?.invoke()
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}

/**
 * Detect if the current device has a touchscreen.
 * Returns true for phones/tablets, false for TV devices.
 */
@Composable
fun isTouchDevice(): Boolean {
    val configuration = LocalConfiguration.current
    return configuration.touchscreen != 0
}
