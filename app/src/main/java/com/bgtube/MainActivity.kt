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
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bgtube.overlay.OverlayPermissionChecker
import com.bgtube.overlay.OverlayPermissions
import com.bgtube.overlay.RequiredPermission
import com.bgtube.player.BgTubePlayerLauncher
import com.bgtube.player.Playback
import com.bgtube.ui.PlayerScreen

private val Red = Color(0xFFF00000)

// Every slot the screen uses is set, so no default purple shows through.
private val LightColors = lightColorScheme(
    primary = Red,
    onPrimary = Color.White,
    secondaryContainer = Color(0xFFFFDAD6),
    onSecondaryContainer = Color(0xFF410002),
    background = Color.White,
    surface = Color.White,
    surfaceContainer = Color(0xFFF2F2F2),
    surfaceContainerHighest = Color(0xFFF2F2F2),
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF4E45),
    onPrimary = Color.White,
    secondaryContainer = Color(0xFF7A0000),
    onSecondaryContainer = Color.White,
    background = Color(0xFF0F0F0F),
    surface = Color(0xFF0F0F0F),
    surfaceContainer = Color(0xFF212121),
    surfaceContainerHighest = Color(0xFF212121),
)

class MainActivity : ComponentActivity() {
    private lateinit var playback: Playback
    private var permissions by mutableStateOf(OverlayPermissions(false, false))

    // Refusing only hides the notification; playback works either way, so the result is unused.
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playback = Playback.get(this)
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) DarkColors else LightColors) {
                PlayerScreen(playback.controller, playback.player, permissions, ::openSettings)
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
        permissions = OverlayPermissionChecker.check(this)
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

    private fun openSettings(permission: RequiredPermission) {
        try {
            startActivity(OverlayPermissionChecker.settingsIntent(this, permission))
        } catch (e: ActivityNotFoundException) {
            // Some vendor builds drop a settings page; the main settings screen still leads there.
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}
