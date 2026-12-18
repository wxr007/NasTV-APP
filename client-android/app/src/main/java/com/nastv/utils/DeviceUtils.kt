package com.nastv.utils

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build

object DeviceUtils {

    /**
     * Check if the current device has a touchscreen.
     * Returns true for phones/tablets, false for TV devices.
     */
    fun hasTouchscreen(context: Context): Boolean {
        val packageManager = context.packageManager
        return packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    }

    /**
     * Check if the device is a TV / set-top box.
     *
     * 仅凭 FEATURE_LEANBACK 判断会漏掉大量国产/运营商盒子（固件未声明 android.software.leanback），
     * 因此按「明确信号 → 无触屏无通话兜底 → 系统特征/型号关键字」多级判断。
     */
    fun isTvDevice(context: Context): Boolean {
        val packageManager = context.packageManager

        // 1. 明确信号
        if (packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)) return true
        if (packageManager.hasSystemFeature(PackageManager.FEATURE_TELEVISION)) return true
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        if (uiMode == Configuration.UI_MODE_TYPE_TELEVISION) return true

        // 2. 无触屏 + 无通话能力 → 典型机顶盒/电视盒子（手机/平板必然有触屏）
        val hasTouch = packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) ||
                packageManager.hasSystemFeature(PackageManager.FEATURE_FAKETOUCH)
        val hasTelephony = packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        if (!hasTouch && !hasTelephony) return true

        // 3. 系统特征 / 型号关键字兜底
        val characteristics = runCatching {
            val sp = Class.forName("android.os.SystemProperties")
            sp.getMethod("get", String::class.java).invoke(null, "ro.build.characteristics") as? String
        }.getOrNull().orEmpty().lowercase()
        if ("tv" in characteristics || "box" in characteristics) return true

        val model = (Build.MODEL + " " + Build.MANUFACTURER).lowercase()
        return TV_MODEL_KEYWORDS.any { it in model }
    }

    private val TV_MODEL_KEYWORDS = listOf("tvbox", "tv box", "box", "stb", "机顶盒", "魔百", "悦盒")

    /**
     * Check if the device supports picture-in-picture mode.
     */
    fun supportsPip(): Boolean {
        return android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O
    }
}
