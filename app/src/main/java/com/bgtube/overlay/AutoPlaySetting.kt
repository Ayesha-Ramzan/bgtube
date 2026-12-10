package com.bgtube.overlay

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The persisted "Auto background play" switch, off by default. Main thread only. */
object AutoPlaySetting {
    private const val FILE = "overlay"
    private const val KEY = "auto_background_play"

    private var state: MutableStateFlow<Boolean>? = null

    fun enabled(context: Context): StateFlow<Boolean> = flow(context)

    fun set(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY, enabled).apply()
        flow(context).value = enabled
    }

    private fun flow(context: Context): MutableStateFlow<Boolean> =
        state ?: MutableStateFlow(preferences(context).getBoolean(KEY, false)).also { state = it }

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}

/** "Usage access", which tells us when the user leaves or returns to YouTube. */
object UsageAccess {
    fun isGranted(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun settingsIntent(): Intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
}
