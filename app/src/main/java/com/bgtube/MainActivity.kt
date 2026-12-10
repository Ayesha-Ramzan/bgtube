package com.bgtube

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bgtube.overlay.AutoPlaySetting
import com.bgtube.overlay.OverlayPermissionChecker
import com.bgtube.overlay.RequiredPermission
import com.bgtube.overlay.UsageAccess
import com.bgtube.player.BgTubePlayerLauncher
import com.bgtube.player.Playback
import com.bgtube.ui.PlayerScreen

class MainActivity : ComponentActivity() {
    private lateinit var playback: Playback
    private var missingPermissions by mutableStateOf(emptyList<RequiredPermission>())

    private var usageAccess by mutableStateOf(false)

    // Refusing only hides the notification; playback works either way, so the result is unused.
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playback = Playback.get(this)
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                val autoPlay by AutoPlaySetting.enabled(this).collectAsState()
                PlayerScreen(
                    playback.controller,
                    playback.player,
                    missingPermissions,
                    ::openSettings,
                    autoPlay,
                    { AutoPlaySetting.set(this, it) },
                    usageAccess,
                    { openSettingsScreen(UsageAccess.settingsIntent()) },
                )
            }
        }
        // Not on recreation: rotating the phone must not restart the video.
        if (savedInstanceState == null) {
            openFrom(intent)
            requestNotificationPermission()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFrom(intent)
    }

    override fun onStart() {
        super.onStart()
        playback.controller.onScreenShown()
    }

    override fun onResume() {
        super.onResume()
        // Re-read here: the user comes back from the settings screens through onResume.
        missingPermissions = OverlayPermissionChecker.check(this).missing
        usageAccess = UsageAccess.isGranted(this)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) playback.controller.onScreenHidden()
    }

    private fun openFrom(intent: Intent) {
        // Reopening from Recents replays the old intent; that must not restart the video.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        intent.getStringExtra(BgTubePlayerLauncher.EXTRA_URL)?.let(playback.controller::open)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun openSettings(permission: RequiredPermission) =
        openSettingsScreen(OverlayPermissionChecker.settingsIntent(this, permission))

    private fun openSettingsScreen(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // Some vendor builds drop a settings page; the main settings screen still leads there.
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}
