package com.shizi.cirrusmusic.ui.components

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

enum class AppIconStyle(val label: String, val subtitle: String, val aliasClass: String) {
    Mono("单色曲奇", "适配单色主题", "com.shizi.cirrusmusic.LauncherMono"),
    Color("炫彩曲奇", "深靛渐变曲奇", "com.shizi.cirrusmusic.LauncherColor"),
}

/**
 * Switches between launcher icons cleanly via Android `<activity-alias>`.
 */
object AppIconSwitcher {
    fun currentStyle(context: Context): AppIconStyle {
        val pm = context.applicationContext.packageManager
        val pkg = context.applicationContext.packageName
        val colorState = pm.getComponentEnabledSetting(ComponentName(pkg, AppIconStyle.Color.aliasClass))
        return if (colorState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
            AppIconStyle.Color
        } else {
            AppIconStyle.Mono
        }
    }

    fun switchTo(context: Context, target: AppIconStyle) {
        val pm = context.applicationContext.packageManager
        val pkg = context.applicationContext.packageName
        for (style in AppIconStyle.entries) {
            val state = if (style == target) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            pm.setComponentEnabledSetting(
                ComponentName(pkg, style.aliasClass),
                state,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
