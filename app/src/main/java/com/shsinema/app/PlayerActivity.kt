package com.shsinema.app

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

@UnstableApi
class PlayerActivity : ComponentActivity() {

    companion object {
        const val EXTRA_URL = "url"
        const val EXTRA_TITLE = "title"
        const val EXTRA_UA = "ua"
        const val EXTRA_REFERER = "referer"
        private const val KEY_POS = "pos"
        private const val KEY_PLAY = "play"
        private const val SEEK_MS = 10_000L
        private const val DEFAULT_UA =
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"
    }

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var seekLabel: TextView
    private lateinit var titleView: TextView
    private val handler = Handler(Looper.getMainLooper())
    private val hideLabel = Runnable { seekLabel.visibility = View.GONE }

    // Birikmiş (henüz uygulanmamış) sarma: tuşa art arda basınca tek seferde uygulanır
    private var pendingPos: Long? = null
    private var pendingStart: Long? = null
    private val applySeek = Runnable {
        pendingPos?.let { player?.seekTo(it) }
        pendingPos = null
        pendingStart = null
    }

    private var position = 0L
    private var playWhenReady = true

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        savedInstanceState?.let {
            position = it.getLong(KEY_POS, 0L)
            playWhenReady = it.getBoolean(KEY_PLAY, true)
        }

        titleView = TextView(this).apply {
            text = intent.getStringExtra(EXTRA_TITLE).orEmpty()
            setTextColor(Color.WHITE)
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(6f, 0f, 2f, Color.BLACK)
            setPadding(dp(28), dp(20), dp(28), dp(8))
            visibility = View.GONE
        }

        playerView = PlayerView(this).apply {
            setBackgroundColor(Color.BLACK)
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            controllerShowTimeoutMs = 4000
            setShowRewindButton(true)
            setShowFastForwardButton(true)
            // Kanal gibi "sonraki / önceki" geçiş butonları yok
            setShowNextButton(false)
            setShowPreviousButton(false)
            setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { vis ->
                titleView.visibility = if (vis == View.VISIBLE) View.VISIBLE else View.GONE
            })
            requestFocus()
        }

        seekLabel = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(0xB3000000.toInt())
                cornerRadius = dp(24).toFloat()
            }
            setPadding(dp(32), dp(16), dp(32), dp(16))
            visibility = View.GONE
        }

        setContentView(FrameLayout(this).apply {
            addView(playerView, FrameLayout.LayoutParams(-1, -1))
            addView(titleView, FrameLayout.LayoutParams(-1, -2, Gravity.TOP or Gravity.START))
            addView(seekLabel, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        })

        // Dokunmatik: çift dokunma — sol yarı geri, sağ yarı ileri
        val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                seekBy(if (e.x < playerView.width / 2f) -SEEK_MS else SEEK_MS)
                return true
            }
        })
        playerView.setOnTouchListener { _, ev -> detector.onTouchEvent(ev); false }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, playerView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    /* ---------------------------- Sarma ---------------------------- */

    private fun showLabel(text: String, durationMs: Long = 900) {
        seekLabel.text = text
        seekLabel.visibility = View.VISIBLE
        handler.removeCallbacks(hideLabel)
        handler.postDelayed(hideLabel, durationMs)
    }

    private fun fmt(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec)
        else String.format(Locale.ROOT, "%02d:%02d", m, sec)
    }

    /** Kumanda tuşu basılı tutulunca sarma adımı büyür: 10 sn → 30 sn → 60 sn */
    private fun stepFor(repeat: Int) = when {
        repeat < 5 -> 10_000L
        repeat < 15 -> 30_000L
        else -> 60_000L
    }

    private fun seekBy(deltaMs: Long) {
        val p = player ?: return
        if (!p.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)) {
            showLabel("Bu yayında sarma desteklenmiyor", 1500)
            return
        }
        val dur = p.duration
        val start = pendingStart ?: p.currentPosition.also { pendingStart = it }
        val base = pendingPos ?: p.currentPosition
        var target = base + deltaMs
        target = if (dur != C.TIME_UNSET) target.coerceIn(0L, dur) else target.coerceAtLeast(0L)
        pendingPos = target

        val diffSec = (target - start) / 1000
        val sign = if (diffSec >= 0) "+" else "−"
        val arrow = if (deltaMs >= 0) "⏩" else "⏪"
        val total = if (dur != C.TIME_UNSET) " / ${fmt(dur)}" else ""
        showLabel("$arrow  $sign${kotlin.math.abs(diffSec)} sn\n${fmt(target)}$total", 1200)

        if (!playerView.isControllerFullyVisible) playerView.showController()
        handler.removeCallbacks(applySeek)
        handler.postDelayed(applySeek, 400)
    }

    private fun togglePlay() {
        val p = player ?: return
        if (p.playWhenReady) {
            p.pause(); showLabel("⏸  Duraklatıldı", 900)
        } else {
            p.play(); showLabel("▶  Oynatılıyor", 700)
        }
        playerView.showController()
    }

    // Kumanda (TV / TV box): her durumda sol-sağ = sarma, OK = oynat/duraklat
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> {
                if (down) seekBy(-stepFor(event.repeatCount)); return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                if (down) seekBy(stepFor(event.repeatCount)); return true
            }
            // Kanal +/- ve sayfa tuşları kanal değiştirmez; 1 dakika sarar
            KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> {
                if (down) seekBy(-60_000L); return true
            }
            KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_PAGE_UP -> {
                if (down) seekBy(60_000L); return true
            }
            KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_PREVIOUS -> return true
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                if (down && event.repeatCount == 0) togglePlay(); return true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY -> {
                if (down) { player?.play(); showLabel("▶  Oynatılıyor", 700) }; return true
            }
            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                if (down) { player?.pause(); showLabel("⏸  Duraklatıldı", 900) }; return true
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (down && event.repeatCount == 0) {
                    if (playerView.isControllerFullyVisible) playerView.hideController()
                    else playerView.showController()
                }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /* ------------------------ Yaşam döngüsü ------------------------ */

    override fun onStart() {
        super.onStart()
        initPlayer()
    }

    override fun onStop() {
        super.onStop()
        releasePlayer()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        player?.let {
            position = pendingPos ?: it.currentPosition
            playWhenReady = it.playWhenReady
        }
        outState.putLong(KEY_POS, position)
        outState.putBoolean(KEY_PLAY, playWhenReady)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    /* --------------------------- Oynatıcı --------------------------- */

    private data class Sniff(val mime: String?, val isHtml: Boolean)

    private var sniffed = false
    private var sniffedMime: String? = null

    private fun initPlayer() {
        val url = intent.getStringExtra(EXTRA_URL) ?: return finish()
        val ua = intent.getStringExtra(EXTRA_UA)?.takeIf { it.isNotBlank() } ?: DEFAULT_UA
        val referer = intent.getStringExtra(EXTRA_REFERER)?.takeIf { it.isNotBlank() }

        if (sniffed) {
            startPlayback(url, ua, referer)
            return
        }
        // Uzantısız bağlantılar için içerik türünü önce kontrol et (HLS / DASH / MP4 / HTML)
        Thread {
            val r = sniff(url, ua, referer)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                sniffed = true
                sniffedMime = r.mime
                if (r.isHtml) {
                    Toast.makeText(
                        this,
                        "Bağlantı video değil, web sayfası döndürüyor (korumalı/embed bağlantı olabilir).",
                        Toast.LENGTH_LONG,
                    ).show()
                    finish()
                } else if (player == null && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    startPlayback(url, ua, referer)
                }
            }
        }.start()
    }

    private fun sniff(url: String, ua: String, referer: String?): Sniff = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 15_000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", ua)
        c.setRequestProperty("Range", "bytes=0-2047")
        if (referer != null) c.setRequestProperty("Referer", referer)
        val type = (c.contentType ?: "").lowercase()
        val head = c.inputStream.use { s ->
            val buf = ByteArray(2048)
            val n = s.read(buf)
            if (n > 0) String(buf, 0, n, Charsets.ISO_8859_1) else ""
        }
        c.disconnect()
        val h = head.trimStart('\uFEFF', ' ', '\n', '\r', '\t').lowercase()
        when {
            type.contains("mpegurl") || h.startsWith("#extm3u") -> Sniff(MimeTypes.APPLICATION_M3U8, false)
            type.contains("dash+xml") || h.contains("<mpd") -> Sniff(MimeTypes.APPLICATION_MPD, false)
            type.contains("text/html") || h.startsWith("<!doctype html") || h.startsWith("<html") ->
                Sniff(null, true)
            else -> Sniff(null, false)
        }
    } catch (e: Exception) {
        Sniff(null, false)
    }

    private fun startPlayback(url: String, ua: String, referer: String?) {
        if (player != null) return

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(ua)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
            .apply { if (referer != null) setDefaultRequestProperties(mapOf("Referer" to referer)) }

        val exo = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(httpFactory))
            .setSeekBackIncrementMs(SEEK_MS)
            .setSeekForwardIncrementMs(SEEK_MS)
            .build()
        // En yakın anahtar kareye atla: sarma çok daha hızlı ve akıcı olur
        exo.setSeekParameters(SeekParameters.CLOSEST_SYNC)

        val mime = sniffedMime
            ?: if (url.contains(".m3u8", ignoreCase = true)) MimeTypes.APPLICATION_M3U8 else null
        val item = MediaItem.Builder()
            .setUri(url)
            .apply { if (mime != null) setMimeType(mime) }
            .build()

        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Toast.makeText(
                    this@PlayerActivity,
                    "Oynatma hatası: ${error.errorCodeName}",
                    Toast.LENGTH_LONG,
                ).show()
            }
        })

        exo.setMediaItem(item)
        exo.seekTo(position)
        exo.playWhenReady = playWhenReady
        exo.prepare()

        playerView.player = exo
        player = exo
    }

    private fun releasePlayer() {
        handler.removeCallbacks(applySeek)
        player?.let {
            position = pendingPos ?: it.currentPosition
            playWhenReady = it.playWhenReady
            it.release()
        }
        pendingPos = null
        pendingStart = null
        player = null
        playerView.player = null
    }
}
