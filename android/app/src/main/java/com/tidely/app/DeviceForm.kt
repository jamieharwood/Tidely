package com.tidely.app

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration

fun isTelevisionDevice(context: Context): Boolean {
    val configurationMode = context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
    if (configurationMode == Configuration.UI_MODE_TYPE_TELEVISION) {
        return true
    }
    val uiMode = context.getSystemService(UiModeManager::class.java)?.currentModeType
    if (uiMode == Configuration.UI_MODE_TYPE_TELEVISION) {
        return true
    }
    return context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
}
