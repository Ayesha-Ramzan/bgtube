package com.bgtube

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import com.bgtube.overlay.OverlayPermissionChecker
import com.bgtube.overlay.OverlayPermissions
import com.bgtube.overlay.RequiredPermission
import com.bgtube.player.BgTubePlayerLauncher
import com.bgtube.player.Incoming
import com.bgtube.player.Playback
import com.bgtube.player.incomingContent
import com.bgtube.ui.PlayerScreen

private val Red = Color(0xFFFF0000)
private val Ink = Color(0xFF0F0F0F)

/**
 * YouTube-like: neutral everywhere, red only on primary actions. Every slot is set, because
 * Material's defaults are purple and pink. [menu] is the background of dropdown menus.
 */
private fun colors(
    base: ColorScheme,
    page: Color,
    menu: Color,
    neutral: Color,
    text: Color,
    secondaryText: Color,
    error: Color,
) = base.copy(
    primary = Red,
    onPrimary = Color.White,
    primaryContainer = neutral,
    onPrimaryContainer = text,
    inversePrimary = Red,
    secondary = secondaryText,
    onSecondary = page,
    secondaryContainer = neutral,
    onSecondaryContainer = text,
    tertiary = secondaryText,
    onTertiary = page,
    tertiaryContainer = neutral,
    onTertiaryContainer = text,
    background = page,
    onBackground = text,
    surface = page,
    onSurface = text,
    surfaceVariant = neutral,
    onSurfaceVariant = secondaryText,
    // Otherwise raised surfaces are tinted with the primary colour.
    surfaceTint = page,
    inverseSurface = text,
    inverseOnSurface = page,
    error = error,
    onError = Color.White,
    errorContainer = neutral,
    onErrorContainer = text,
    outline = secondaryText,
    outlineVariant = neutral,
    surfaceBright = page,
    surfaceDim = page,
    surfaceContainerLowest = page,
    surfaceContainerLow = menu,
    surfaceContainer = menu,
    surfaceContainerHigh = menu,
    surfaceContainerHighest = neutral,
)

private val LightColors = colors(
    lightColorScheme(),
    page = Color.White,
    menu = Color.White,
    neutral = Color(0xFFF2F2F2),
    text = Ink,
    secondaryText = Color(0xFF606060),
    error = Color(0xFFCC0000),
)
private val DarkColors = colors(
    darkColorScheme(),
    page = Ink,
    menu = Color(0xFF212121),
    neutral = Color(0xFF272727),
    text = Color(0xFFF1F1F1),
    secondaryText = Color(0xFFAAAAAA),
    error = Color(0xFFFF4E45),
)

class MainActivity : ComponentActivity() {
    private lateinit var playback: Playback
    private var permissions by mutableStateOf(OverlayPermissions(false, false))

    // Refusing only hides the notification; playback works either way, so the result is unused.
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        colorSystemBars()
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

    /** Status and navigation bars in the page colour; the XML theme's default is a grey bar. */
    private fun colorSystemBars() {
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        // A theme change recreates the activity, so reading it once is enough.
        val bars = if (night == Configuration.UI_MODE_NIGHT_YES) {
            SystemBarStyle.dark(Ink.toArgb())
        } else {
            SystemBarStyle.light(Color.White.toArgb(), Ink.toArgb())
        }
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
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
        // The activity is exported: every value here may come from any app.
        val incoming = incomingContent(
            action = intent.action,
            type = intent.type,
            data = intent.dataString,
            stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.toString(),
            text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
            overlayUrl = intent.getStringExtra(BgTubePlayerLauncher.EXTRA_URL),
        )
        when (incoming) {
            is Incoming.Link -> playback.controller.open(incoming.url)
            is Incoming.File -> playback.controller.openFile(incoming.uri)
            null -> Unit
        }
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
