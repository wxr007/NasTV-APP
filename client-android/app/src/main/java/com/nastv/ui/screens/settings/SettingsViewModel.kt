package com.nastv.ui.screens.settings

import android.content.Context
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.Coil
import com.nastv.data.local.PreferencesRepository
import com.nastv.utils.ImageUrlHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _useImageProxy = MutableStateFlow(true)
    val useImageProxy: StateFlow<Boolean> = _useImageProxy.asStateFlow()

    private val _seekDuration = MutableStateFlow(10)
    val seekDuration: StateFlow<Int> = _seekDuration.asStateFlow()

    private val _forceTvMode = MutableStateFlow(false)
    val forceTvMode: StateFlow<Boolean> = _forceTvMode.asStateFlow()

    private val _themeMode = MutableStateFlow("system") // "system", "dark", "light"
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _adBlockEnabled = MutableStateFlow(false)
    val adBlockEnabled: StateFlow<Boolean> = _adBlockEnabled.asStateFlow()

    private val _requireLoginOnStart = MutableStateFlow(false)
    val requireLoginOnStart: StateFlow<Boolean> = _requireLoginOnStart.asStateFlow()

    /** 手机播放页全屏按钮位置："right" / "left" */
    private val _fullscreenButtonSide = MutableStateFlow("right")
    val fullscreenButtonSide: StateFlow<String> = _fullscreenButtonSide.asStateFlow()

    private val _bufferMaxDuration = MutableStateFlow(100)
    val bufferMaxDuration: StateFlow<Int> = _bufferMaxDuration.asStateFlow()

    private val _bufferMinDuration = MutableStateFlow(50)
    val bufferMinDuration: StateFlow<Int> = _bufferMinDuration.asStateFlow()

    private val _username = MutableStateFlow<String?>(null)
    val username: StateFlow<String?> = _username.asStateFlow()

    private val _userRole = MutableStateFlow<String?>(null)
    val userRole: StateFlow<String?> = _userRole.asStateFlow()

    private val _serverName = MutableStateFlow<String?>(null)
    val serverName: StateFlow<String?> = _serverName.asStateFlow()

    init {
        viewModelScope.launch {
            _useImageProxy.value = preferencesRepository.useImageProxyFlow.first()
            _seekDuration.value = preferencesRepository.seekDurationFlow.first()
            _forceTvMode.value = preferencesRepository.forceTvModeFlow.first()
            _themeMode.value = preferencesRepository.themeModeFlow.first()
            _adBlockEnabled.value = preferencesRepository.adBlockEnabledFlow.first()
            _requireLoginOnStart.value = preferencesRepository.requireLoginOnStartFlow.first()
            _fullscreenButtonSide.value = preferencesRepository.fullscreenButtonSideFlow.first()
            _bufferMaxDuration.value = preferencesRepository.bufferMaxDurationFlow.first()
            _bufferMinDuration.value = preferencesRepository.bufferMinDurationFlow.first()
            _username.value = preferencesRepository.usernameFlow.first()
            _userRole.value = preferencesRepository.userRoleFlow.first()
            
            // 获取当前登录的服务器名称
            val lastServerId = preferencesRepository.lastServerIdFlow.first()
            if (lastServerId != null) {
                val servers = preferencesRepository.serversFlow.first()
                _serverName.value = servers.find { it.id == lastServerId }?.name
            }
        }
        // 持续监听广告屏蔽设置变化（播放页等其它地方可能修改）
        viewModelScope.launch {
            preferencesRepository.adBlockEnabledFlow.collect { enabled ->
                _adBlockEnabled.value = enabled
            }
        }
    }

    suspend fun getServerUrl(): String {
        return preferencesRepository.getServerUrl()
    }

    fun saveServerUrl(url: String, onComplete: () -> Unit) {
        viewModelScope.launch {
            preferencesRepository.saveServerUrl(url)
            onComplete()
        }
    }

    fun setUseImageProxy(useProxy: Boolean) {
        _useImageProxy.value = useProxy
        ImageUrlHelper.setUseImageProxy(useProxy)
        viewModelScope.launch {
            preferencesRepository.saveUseImageProxy(useProxy)
        }
    }

    fun setSeekDuration(seconds: Int) {
        _seekDuration.value = seconds
        viewModelScope.launch {
            preferencesRepository.saveSeekDuration(seconds)
        }
    }

    fun setForceTvMode(force: Boolean) {
        _forceTvMode.value = force
        viewModelScope.launch {
            preferencesRepository.saveForceTvMode(force)
        }
    }

    fun setThemeMode(mode: String) {
        _themeMode.value = mode
        viewModelScope.launch {
            preferencesRepository.saveThemeMode(mode)
        }
    }

    fun setRequireLoginOnStart(enabled: Boolean) {
        _requireLoginOnStart.value = enabled
        viewModelScope.launch {
            preferencesRepository.saveRequireLoginOnStart(enabled)
        }
    }

    fun setFullscreenButtonSide(side: String) {
        _fullscreenButtonSide.value = side
        viewModelScope.launch {
            preferencesRepository.saveFullscreenButtonSide(side)
        }
    }

    fun setAdBlockEnabled(enabled: Boolean) {
        _adBlockEnabled.value = enabled
        viewModelScope.launch {
            preferencesRepository.saveAdBlockEnabled(enabled)
        }
    }

    fun updateBufferSettings(minDuration: Int, maxDuration: Int) {
        _bufferMinDuration.value = minDuration
        _bufferMaxDuration.value = maxDuration
        viewModelScope.launch {
            preferencesRepository.saveBufferMinDuration(minDuration)
            preferencesRepository.saveBufferMaxDuration(maxDuration)
        }
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun clearImageCache() {
        viewModelScope.launch {
            try {
                Coil.imageLoader(context).diskCache?.clear()
                Toast.makeText(context, "图片缓存已清空", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "清空缓存失败: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            preferencesRepository.clearAuth()
        }
    }
}
