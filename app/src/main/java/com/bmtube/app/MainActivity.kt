package com.bmtube.app

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import com.bmtube.app.data.LocalStore
import com.bmtube.app.ui.BMTubeApp
import com.bmtube.app.ui.theme.BMTubeTheme

class MainActivity : ComponentActivity() {

    private var activeController: MediaController? = null
    private var bgPlayEnabled: Boolean = true
    private var audioOnlyMode: Boolean = false
    private val inPipModeState = mutableStateOf(false)
    private val incomingSharedUrl = mutableStateOf<String?>(null)

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        handleShareIntent(intent)

        val store = LocalStore(this)
        val amoledState = mutableStateOf(store.isAmoledMode())
        val accentState = mutableStateOf(store.getAccentKey())

        setContent {
            BMTubeTheme(amoled = amoledState.value, accentKey = accentState.value) {
                BMTubeApp(
                    inPipMode = inPipModeState.value,
                    amoledMode = amoledState.value,
                    accentKey = accentState.value,
                    sharedUrl = incomingSharedUrl.value,
                    onSharedUrlConsumed = { incomingSharedUrl.value = null },
                    onThemeChanged = { amoled, accent ->
                        amoledState.value = amoled
                        accentState.value = accent
                    },
                    onControllerReady = { activeController = it },
                    onBgPlayChanged = { bgPlayEnabled = it },
                    onAudioOnlyChanged = { audioOnlyMode = it },
                    onEnterPip = { enterVideoPip() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent == null) return
        val raw = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        } ?: return
        val urlRegex = Regex("""https?://(www\.|m\.|music\.)?(youtube\.com|youtu\.be)/\S+""")
        val matched = urlRegex.find(raw)?.value ?: return
        incomingSharedUrl.value = matched
    }

    private fun enterVideoPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !audioOnlyMode) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!audioOnlyMode && activeController?.isPlaying == true) {
            enterVideoPip()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipModeState.value = isInPictureInPictureMode
    }

    override fun onStop() {
        super.onStop()
        val inPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) isInPictureInPictureMode else false
        if (!bgPlayEnabled && !inPip) {
            activeController?.pause()
        }
    }
}
