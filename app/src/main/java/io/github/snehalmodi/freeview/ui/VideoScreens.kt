package io.github.snehalmodi.freeview.ui

import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import io.github.snehalmodi.freeview.Graph
import io.github.snehalmodi.freeview.R
import io.github.snehalmodi.freeview.data.FreeFilm

/** Landscape, no system bars and no screen timeout while a video screen is open. */
@Composable
private fun FullScreen() {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity) {
        val window = activity.window
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            bars.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

/** Plays a trailer in YouTube's own embedded player. */
@SuppressLint("SetJavaScriptEnabled") // YouTube's player needs JavaScript. Any other page opens outside the app.
@Composable
fun TrailerScreen(youtubeId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    FullScreen()

    val webView = remember {
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    if (!request.isForMainFrame) return false
                    context.openLink(request.url.toString())
                    return true
                }
            }
            // YouTube wants to know which app is embedding it, and refuses to play without this address.
            val app = "https://${context.packageName}"
            val page = """
                <html><body style="margin:0;background:#000">
                <iframe width="100%" height="100%" style="position:fixed;border:0" allow="autoplay; encrypted-media"
                  referrerpolicy="strict-origin-when-cross-origin"
                  src="https://www.youtube-nocookie.com/embed/$youtubeId?autoplay=1&playsinline=1&fs=0&rel=0&origin=$app"></iframe>
                </body></html>
            """.trimIndent()
            loadDataWithBaseURL(app, page, "text/html", "utf-8", null)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { webView.onResume() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { webView.onPause() }

    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAction(R.drawable.ic_back, "Back", onBack)
            Spacer(Modifier.weight(1f))
            TextButton({ context.openLink("https://www.youtube.com/watch?v=$youtubeId") }) { Text("Open in YouTube") }
        }
        AndroidView({ webView }, Modifier.weight(1f).fillMaxWidth(), onRelease = { it.destroy() })
    }
}

@OptIn(UnstableApi::class)
@Composable
fun FilmPlayerScreen(film: FreeFilm, onBack: () -> Unit) {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    FullScreen()

    val player = remember {
        ExoPlayer.Builder(context).setHandleAudioBecomingNoisy(true).build().apply {
            setMediaItem(MediaItem.fromUri(film.videoUrl), Graph.playback.position(film.tmdbId))
            playWhenReady = true
            prepare()
        }
    }
    fun savePosition() {
        val finished = player.playbackState == Player.STATE_ENDED
        Graph.playback.save(film.tmdbId, if (finished) 0 else player.currentPosition)
    }
    DisposableEffect(player) {
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }
        })
        onDispose {
            savePosition()
            player.release()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        player.pause()
        savePosition()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (failed) {
            Message("Could not play ${film.title}. Check your internet and try again.") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ failed = false; player.prepare() }) { Text("Try again") }
                    OutlinedButton({ context.openLink(film.pageUrl) }) { Text("Open on Internet Archive") }
                }
            }
        } else {
            AndroidView(
                {
                    PlayerView(it).apply {
                        this.player = player
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    }
                },
                Modifier.fillMaxSize(),
                onRelease = { it.player = null },
            )
        }
        IconAction(R.drawable.ic_back, "Back", onBack, Modifier.safeDrawingPadding().padding(4.dp))
    }
}
