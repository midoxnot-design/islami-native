package com.islami.app.data

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class QuranAudioUiState(
    val currentKey: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Native Media3 ExoPlayer manager for full-Surah Quran recitation with:
 * - Automatic offline local file playback when downloaded
 * - Streaming fallback when online
 * - Automatic AudioFocus & WakeLock handling via Media3
 * - Offline download-to-device cache manager (filesDir/quran_audio/{reciterId}/{001..114}.mp3)
 */
object QuranAudioManager {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var exoPlayer: ExoPlayer? = null

    private val _audioState = MutableStateFlow(QuranAudioUiState())
    val audioState: StateFlow<QuranAudioUiState> = _audioState.asStateFlow()

    val currentKey: String? get() = _audioState.value.currentKey
    val isPlaying: Boolean get() = _audioState.value.isPlaying

    fun localFile(context: Context, reciterId: String, surahNumber: Int): File {
        val cleanReciter = reciterId.lowercase().replace(Regex("[^a-z0-9._-]"), "_")
        val dir = File(context.filesDir, "quran_audio/$cleanReciter")
        val name = "${surahNumber.toString().padStart(3, '0')}.mp3"
        return File(dir, name)
    }

    fun isDownloaded(context: Context, reciterId: String, surahNumber: Int): Boolean {
        val f = localFile(context, reciterId, surahNumber)
        return f.exists() && f.length() > 8_192L
    }

    fun totalCacheBytes(context: Context): Long {
        val root = File(context.filesDir, "quran_audio")
        if (!root.exists()) return 0L
        return root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun downloadedCount(context: Context): Int {
        val root = File(context.filesDir, "quran_audio")
        if (!root.exists()) return 0
        return root.walkTopDown().count { it.isFile && it.name.endsWith(".mp3") && it.length() > 8_192L }
    }

    fun clearAllDownloads(context: Context) {
        stop()
        val root = File(context.filesDir, "quran_audio")
        if (root.exists()) root.deleteRecursively()
    }

    fun downloadSurah(
        context: Context,
        reciter: ReciterInfo,
        surahNumber: Int,
        onComplete: (Boolean, String?) -> Unit
    ) {
        Thread({
            var conn: HttpURLConnection? = null
            try {
                val target = localFile(context, reciter.id, surahNumber)
                target.parentFile?.mkdirs()
                val tmp = File(target.parentFile, "${target.name}.tmp")
                conn = (URL(reciter.surahUrl(surahNumber)).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 45_000
                    instanceFollowRedirects = true
                }
                if (conn.responseCode !in 200..299) {
                    mainHandler.post { onComplete(false, "HTTP ${conn.responseCode}") }
                    return@Thread
                }
                conn.inputStream.use { input ->
                    FileOutputStream(tmp).use { output ->
                        input.copyTo(output, 16_384)
                    }
                }
                if (tmp.length() > 8_192L) {
                    if (target.exists()) target.delete()
                    tmp.renameTo(target)
                    mainHandler.post { onComplete(true, null) }
                } else {
                    tmp.delete()
                    mainHandler.post { onComplete(false, "File too small") }
                }
            } catch (e: Exception) {
                mainHandler.post { onComplete(false, e.message) }
            } finally {
                conn?.disconnect()
            }
        }, "islami-quran-dl").start()
    }

    fun playSurah(
        context: Context,
        reciter: ReciterInfo,
        surahNumber: Int,
        onStateChange: ((playing: Boolean, key: String?, error: String?) -> Unit)? = null
    ) {
        val appCtx = context.applicationContext
        val key = "${reciter.id}:$surahNumber"
        val cached = localFile(appCtx, reciter.id, surahNumber)
        val uri = if (cached.exists() && cached.length() > 8_192L) {
            Uri.fromFile(cached)
        } else {
            Uri.parse(reciter.surahUrl(surahNumber))
        }

        mainHandler.post {
            releasePlayerInternal()
            _audioState.value = QuranAudioUiState(currentKey = key, isPlaying = false, isBuffering = true)
            try {
                val player = ExoPlayer.Builder(appCtx).build().apply {
                    val attrs = AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                        .build()
                    setAudioAttributes(attrs, true)
                    setWakeMode(C.WAKE_MODE_NETWORK)
                    addListener(object : Player.Listener {
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            when (playbackState) {
                                Player.STATE_BUFFERING -> {
                                    _audioState.value = QuranAudioUiState(currentKey = key, isPlaying = isPlaying, isBuffering = true)
                                }
                                Player.STATE_READY -> {
                                    _audioState.value = QuranAudioUiState(currentKey = key, isPlaying = isPlaying, isBuffering = false)
                                    onStateChange?.invoke(isPlaying, key, null)
                                }
                                Player.STATE_ENDED -> {
                                    releasePlayerInternal()
                                    _audioState.value = QuranAudioUiState()
                                    onStateChange?.invoke(false, null, null)
                                }
                                Player.STATE_IDLE -> Unit
                            }
                        }

                        override fun onIsPlayingChanged(playing: Boolean) {
                            if (_audioState.value.currentKey == key) {
                                _audioState.value = _audioState.value.copy(isPlaying = playing)
                                onStateChange?.invoke(playing, key, null)
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            val msg = error.localizedMessage ?: "Audio error"
                            releasePlayerInternal()
                            _audioState.value = QuranAudioUiState(errorMessage = msg)
                            onStateChange?.invoke(false, null, msg)
                        }
                    })
                    setMediaItem(MediaItem.fromUri(uri))
                    prepare()
                    playWhenReady = true
                }
                exoPlayer = player
            } catch (e: Exception) {
                releasePlayerInternal()
                _audioState.value = QuranAudioUiState(errorMessage = e.message)
                onStateChange?.invoke(false, null, e.message)
            }
        }
    }

    fun stop() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            releasePlayerInternal()
            _audioState.value = QuranAudioUiState()
        } else {
            mainHandler.post {
                releasePlayerInternal()
                _audioState.value = QuranAudioUiState()
            }
        }
    }

    private fun releasePlayerInternal() {
        exoPlayer?.let { player ->
            try { player.stop() } catch (_: Exception) {}
            try { player.release() } catch (_: Exception) {}
        }
        exoPlayer = null
    }
}
