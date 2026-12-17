package com.atom13.usbnetshare

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.provider.Settings

private const val SETTINGS_PACKAGE = "com.android.settings"
private const val TETHER = "android.settings.TETHER_SETTINGS"

internal fun Context.settingsTargets(): Sequence<Intent> = sequenceOf(
    Intent(TETHER).setPackage(SETTINGS_PACKAGE), // One UI maps this to SecTetherSettingsActivity.
    Intent().setClassName(SETTINGS_PACKAGE, "$SETTINGS_PACKAGE.TetherSettings"),
    Intent(TETHER),
    Intent(Settings.ACTION_WIRELESS_SETTINGS),
    Intent(Settings.ACTION_SETTINGS)
).mapNotNull { intent ->
    val info = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
        ?: return@mapNotNull null
    if (!info.exported || info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM == 0 ||
        (info.permission != null && checkSelfPermission(info.permission) != PackageManager.PERMISSION_GRANTED)
    ) return@mapNotNull null
    intent.setComponent(ComponentName(info.packageName, info.name))
}.distinctBy { it.component }

internal fun isUsbNetwork(name: String): Boolean =
    name.startsWith("rndis") || name.startsWith("usb") || name.startsWith("ncm")
