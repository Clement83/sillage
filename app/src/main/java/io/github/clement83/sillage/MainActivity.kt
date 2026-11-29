package io.github.clement83.sillage

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import io.github.clement83.sillage.singletrack.SingletrackLink
import io.github.clement83.sillage.ui.LaunchCover
import io.github.clement83.sillage.ui.SillageNavHost
import io.github.clement83.sillage.ui.theme.SillageTheme

/** AppCompatActivity (not ComponentActivity) so the per-app language works below Android 13. */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // The manifest's launch theme covered the wait for the first frame (#1805): back to the normal one.
        setTheme(R.style.Theme_Sillage)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as SillageApp).container
        // Only when the app is opened from its icon, once per process: a link or a file opens straight away.
        val cover = savedInstanceState == null && !container.launchCoverShown && intent?.action == Intent.ACTION_MAIN
        container.launchCoverShown = true
        setContent {
            SillageTheme {
                Box(Modifier.fillMaxSize()) {
                    SillageNavHost()
                    var showCover by rememberSaveable { mutableStateOf(cover) }
                    if (showCover) {
                        val mapDrawn by container.mapDrawn.collectAsStateWithLifecycle()
                        LaunchCover(ready = mapDrawn, onDone = { showCover = false })
                    }
                }
            }
        }
        // Over the lock screen only while a recording is open: otherwise the lock screen is normal.
        lifecycleScope.launch {
            combine(
                container.recorder.state.map { it.isActive }.distinctUntilChanged(),
                container.settings.lockScreenMap,
            ) { recording, enabled -> recording && enabled }
                .distinctUntilChanged()
                .collect(::showOverLockScreen)
        }
        if (savedInstanceState == null) importFrom(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        importFrom(intent)
    }

    /** A GPX / KML / KMZ opened with Sillage or shared to it: import it; the UI then opens it. */
    private fun importFrom(intent: Intent?) {
        val container = (application as SillageApp).container
        // A singletrack link (ride, invitation, pairing) rather than a file.
        val data = intent?.data
        if (intent?.action == Intent.ACTION_VIEW && data?.scheme in setOf("http", "https", "singletrack")) {
            SingletrackLink.parse(data.toString())?.let { container.incomingLink.value = it }
            return
        }
        // A link shared as text (browser, messaging app): "Share › Sillage" on a singletrack page.
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let(SingletrackLink::find)?.let { container.incomingLink.value = it }
            return
        }
        val uri: Uri = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        } ?: return
        container.appScope.launch { container.tracks.import(uri) }
    }

    private fun showOverLockScreen(show: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(show)
        } else {
            @Suppress("DEPRECATION")
            if (show) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
            }
        }
    }
}
