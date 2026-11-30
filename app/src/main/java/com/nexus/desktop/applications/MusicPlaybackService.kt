package com.nexus.desktop.applications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.nexus.desktop.common.MusicTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.sin

data class MusicPlaybackState(
    val queue: List<MusicTrack> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 0.85f
) {
    val currentTrack: MusicTrack? get() = queue.getOrNull(currentIndex)
}

object MusicPlayerCoordinator {
    private val _state = MutableStateFlow(MusicPlaybackState())
    val state: StateFlow<MusicPlaybackState> = _state.asStateFlow()

    internal fun update(transform: (MusicPlaybackState) -> MusicPlaybackState) {
        _state.value = transform(_state.value)
    }

    fun ensureDefaultTrack(context: Context) {
        if (_state.value.queue.isNotEmpty()) return
        val synthFile = File(context.cacheDir, "nexus_ambient_pulse.wav")
        if (!synthFile.exists()) {
            writeAmbientWav(synthFile)
        }
        val track = MusicTrack(
            id = "builtin_synth",
            title = "NEXUS Ambient Pulse",
            artist = "Built-in Synth (432Hz Pad)",
            uriString = "file://${synthFile.absolutePath}",
            durationMs = 12000L,
            isBuiltInSynth = true
        )
        _state.value = _state.value.copy(queue = listOf(track), currentIndex = 0, durationMs = 12000L)
    }

    fun addTrackFromUri(context: Context, uri: Uri) {
        val mmr = MediaMetadataRetriever()
        var title = uri.lastPathSegment?.substringAfterLast("/") ?: "Audio Track"
        var artist = "Local Audio"
        var duration = 0L
        runCatching {
            mmr.setDataSource(context, uri)
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { duration = it }
        }
        runCatching { mmr.release() }

        val track = MusicTrack(
            id = UUID.randomUUID().toString(),
            title = title,
            artist = artist,
            uriString = uri.toString(),
            durationMs = duration
        )
        val newQueue = _state.value.queue + track
        _state.value = _state.value.copy(queue = newQueue)
    }

    fun sendCommand(context: Context, action: String, index: Int? = null, volume: Float? = null, seekMs: Long? = null) {
        val intent = Intent(context, MusicPlaybackService::class.java).apply {
            this.action = action
            if (index != null) putExtra(MusicPlaybackService.EXTRA_INDEX, index)
            if (volume != null) putExtra(MusicPlaybackService.EXTRA_VOLUME, volume)
            if (seekMs != null) putExtra(MusicPlaybackService.EXTRA_SEEK_MS, seekMs)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && action == MusicPlaybackService.ACTION_PLAY) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    private fun writeAmbientWav(outFile: File) {
        val sampleRate = 22050
        val seconds = 12
        val totalSamples = sampleRate * seconds
        val pcmBytes = ByteArray(totalSamples * 2)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val env = kotlin.math.sin(Math.PI * t / seconds)
            val s = (0.35 * sin(2.0 * Math.PI * 220.0 * t) +
                0.25 * sin(2.0 * Math.PI * 277.18 * t) +
                0.20 * sin(2.0 * Math.PI * 329.63 * t)) * env
            val sample = (s * 18000).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            pcmBytes[i * 2] = (sample.toInt() and 0xFF).toByte()
            pcmBytes[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
        }
        FileOutputStream(outFile).use { fos ->
            val dataSize = pcmBytes.size
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray())
            header.putInt(36 + dataSize)
            header.put("WAVE".toByteArray())
            header.put("fmt ".toByteArray())
            header.putInt(16)
            header.putShort(1)
            header.putShort(1)
            header.putInt(sampleRate)
            header.putInt(sampleRate * 2)
            header.putShort(2)
            header.putShort(16)
            header.put("data".toByteArray())
            header.putInt(dataSize)
            fos.write(header.array())
            fos.write(pcmBytes)
        }
    }
}

class MusicPlaybackService : Service() {

    companion object {
        const val CHANNEL_ID = "nexus_music_playback"
        const val NOTIF_ID = 4102
        const val ACTION_PLAY = "com.nexus.desktop.MUSIC_PLAY"
        const val ACTION_PAUSE = "com.nexus.desktop.MUSIC_PAUSE"
        const val ACTION_TOGGLE = "com.nexus.desktop.MUSIC_TOGGLE"
        const val ACTION_NEXT = "com.nexus.desktop.MUSIC_NEXT"
        const val ACTION_PREV = "com.nexus.desktop.MUSIC_PREV"
        const val ACTION_VOLUME = "com.nexus.desktop.MUSIC_VOLUME"
        const val ACTION_SEEK = "com.nexus.desktop.MUSIC_SEEK"
        const val ACTION_STOP = "com.nexus.desktop.MUSIC_STOP"
        const val EXTRA_INDEX = "extra_index"
        const val EXTRA_VOLUME = "extra_volume"
        const val EXTRA_SEEK_MS = "extra_seek_ms"
    }

    private var mediaPlayer: MediaPlayer? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var progressJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        MusicPlayerCoordinator.ensureDefaultTrack(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        MusicPlayerCoordinator.ensureDefaultTrack(this)
        when (intent?.action) {
            ACTION_PLAY -> {
                val idx = intent.getIntExtra(EXTRA_INDEX, MusicPlayerCoordinator.state.value.currentIndex)
                playIndex(idx)
            }
            ACTION_PAUSE -> pausePlayback()
            ACTION_TOGGLE -> {
                if (MusicPlayerCoordinator.state.value.isPlaying) pausePlayback()
                else resumeOrStart()
            }
            ACTION_NEXT -> {
                val q = MusicPlayerCoordinator.state.value.queue
                if (q.isNotEmpty()) playIndex((MusicPlayerCoordinator.state.value.currentIndex + 1) % q.size)
            }
            ACTION_PREV -> {
                val q = MusicPlayerCoordinator.state.value.queue
                if (q.isNotEmpty()) {
                    val prev = (MusicPlayerCoordinator.state.value.currentIndex - 1 + q.size) % q.size
                    playIndex(prev)
                }
            }
            ACTION_VOLUME -> {
                val v = intent.getFloatExtra(EXTRA_VOLUME, 0.85f).coerceIn(0f, 1f)
                mediaPlayer?.setVolume(v, v)
                MusicPlayerCoordinator.update { it.copy(volume = v) }
            }
            ACTION_SEEK -> {
                val pos = intent.getLongExtra(EXTRA_SEEK_MS, 0L).toInt()
                runCatching { mediaPlayer?.seekTo(pos) }
                MusicPlayerCoordinator.update { it.copy(positionMs = pos.toLong()) }
            }
            ACTION_STOP -> {
                stopPlayback()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun resumeOrStart() {
        val mp = mediaPlayer
        if (mp != null) {
            mp.start()
            MusicPlayerCoordinator.update { it.copy(isPlaying = true) }
            startForeground(NOTIF_ID, buildNotification())
            startProgressTicker()
        } else {
            playIndex(MusicPlayerCoordinator.state.value.currentIndex)
        }
    }

    private fun playIndex(index: Int) {
        val st = MusicPlayerCoordinator.state.value
        val track = st.queue.getOrNull(index) ?: return
        releasePlayer()
        val mp = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            setVolume(st.volume, st.volume)
            setOnCompletionListener {
                val q = MusicPlayerCoordinator.state.value.queue
                if (q.size > 1) playIndex((index + 1) % q.size)
                else {
                    MusicPlayerCoordinator.update { it.copy(isPlaying = false, positionMs = 0L) }
                    updateNotification()
                }
            }
        }
        runCatching {
            mp.setDataSource(this, Uri.parse(track.uriString))
            mp.prepare()
            mp.start()
            mediaPlayer = mp
            MusicPlayerCoordinator.update {
                it.copy(
                    currentIndex = index,
                    isPlaying = true,
                    durationMs = mp.duration.toLong().coerceAtLeast(track.durationMs),
                    positionMs = 0L
                )
            }
            startForeground(NOTIF_ID, buildNotification())
            startProgressTicker()
        }.onFailure {
            mp.release()
            MusicPlayerCoordinator.update { it.copy(isPlaying = false) }
        }
    }

    private fun pausePlayback() {
        runCatching {
            if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause()
        }
        MusicPlayerCoordinator.update { it.copy(isPlaying = false) }
        progressJob?.cancel()
        updateNotification()
    }

    private fun stopPlayback() {
        progressJob?.cancel()
        releasePlayer()
        MusicPlayerCoordinator.update { it.copy(isPlaying = false, positionMs = 0L) }
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = serviceScope.launch {
            while (MusicPlayerCoordinator.state.value.isPlaying) {
                val pos = runCatching { mediaPlayer?.currentPosition?.toLong() ?: 0L }.getOrDefault(0L)
                MusicPlayerCoordinator.update { it.copy(positionMs = pos) }
                delay(450)
            }
        }
    }

    private fun releasePlayer() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.music_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            nm?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIF_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val st = MusicPlayerCoordinator.state.value
        val track = st.currentTrack
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val prevPi = PendingIntent.getService(
            this, 1, Intent(this, MusicPlaybackService::class.java).setAction(ACTION_PREV), PendingIntent.FLAG_IMMUTABLE
        )
        val togglePi = PendingIntent.getService(
            this, 2, Intent(this, MusicPlaybackService::class.java).setAction(ACTION_TOGGLE), PendingIntent.FLAG_IMMUTABLE
        )
        val nextPi = PendingIntent.getService(
            this, 3, Intent(this, MusicPlaybackService::class.java).setAction(ACTION_NEXT), PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(track?.title ?: "NEXUS Music Player")
            .setContentText(track?.artist ?: "Ready")
            .setContentIntent(openIntent)
            .setOngoing(st.isPlaying)
            .addAction(android.R.drawable.ic_media_previous, "Prev", prevPi)
            .addAction(
                if (st.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (st.isPlaying) "Pause" else "Play",
                togglePi
            )
            .addAction(android.R.drawable.ic_media_next, "Next", nextPi)
            .build()
    }

    override fun onDestroy() {
        progressJob?.cancel()
        releasePlayer()
        serviceScope.cancel()
        super.onDestroy()
    }
}
