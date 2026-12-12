package com.example.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.util.Log
import com.example.R
import com.example.data.local.SyncedWordEntity
import com.example.util.UiText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

data class PlaybackSnapshot(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val activeWordIndex: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val syncOffsetMs: Long = 0L,
    val hasAudio: Boolean = false,
    val isSpeechMode: Boolean = false,
    val errorMessage: UiText? = null
) {
    val hasActiveVoiceOrAudio: Boolean get() = hasAudio || isSpeechMode
}

class AudioSyncEngine(
    private val scope: CoroutineScope,
    private val onBookFinished: () -> Unit = {}
) {
    private val _state = MutableStateFlow(PlaybackSnapshot())
    val state: StateFlow<PlaybackSnapshot> = _state.asStateFlow()

    private var words: List<SyncedWordEntity> = emptyList()
    private var mediaPlayer: MediaPlayer? = null
    private var mediaTickJob: Job? = null
    private var syncOffsetMs: Long = 0L

    companion object {
        private const val TAG = "AudioSyncEngine"
        const val MIN_SYNC_OFFSET_MS = -10_000L
        const val MAX_SYNC_OFFSET_MS = 10_000L

        internal fun clampSyncOffsetMs(offsetMs: Long): Long =
            offsetMs.coerceIn(MIN_SYNC_OFFSET_MS, MAX_SYNC_OFFSET_MS)

        internal fun findWordIndexForPosition(
            words: List<SyncedWordEntity>,
            positionMs: Long,
            syncOffsetMs: Long = 0L
        ): Int {
            if (words.isEmpty()) return 0
            val effectivePositionMs = (positionMs + syncOffsetMs).coerceAtLeast(0L)
            var low = 0
            var high = words.lastIndex
            var best = 0
            while (low <= high) {
                val mid = (low + high) ushr 1
                val w = words[mid]
                if (effectivePositionMs < w.startMs) {
                    high = mid - 1
                } else {
                    best = mid
                    low = mid + 1
                }
            }
            return best
        }
    }

    fun load(
        words: List<SyncedWordEntity>,
        audioFilePath: String?,
        durationMs: Long,
        initialWordIndex: Int,
        initialPositionMs: Long,
        playbackSpeed: Float,
        initialSyncOffsetMs: Long = 0L
    ) {
        releaseEngines()
        this.words = words
        this.syncOffsetMs = clampSyncOffsetMs(initialSyncOffsetMs)

        val hasRealAudio = !audioFilePath.isNullOrBlank() && File(audioFilePath).exists()
        val safeWordIdx = initialWordIndex.coerceIn(0, (words.size - 1).coerceAtLeast(0))
        val safePos = if (initialPositionMs > 0L) initialPositionMs
        else words.getOrNull(safeWordIdx)?.startMs ?: 0L
        val safeDuration = maxOf(durationMs, words.lastOrNull()?.endMs ?: 0L)
        val effectiveWordIdx = if (hasRealAudio && words.isNotEmpty() && initialPositionMs > 0L) {
            findWordIndexForPosition(words, safePos, this.syncOffsetMs)
        } else {
            safeWordIdx
        }

        _state.value = PlaybackSnapshot(
            isPlaying = false,
            currentPositionMs = if (hasRealAudio) safePos.coerceIn(0L, safeDuration.coerceAtLeast(1L)) else 0L,
            durationMs = if (hasRealAudio) safeDuration else 0L,
            activeWordIndex = effectiveWordIdx,
            playbackSpeed = playbackSpeed.coerceIn(0.5f, 2.0f),
            syncOffsetMs = this.syncOffsetMs,
            hasAudio = hasRealAudio,
            errorMessage = null
        )

        if (hasRealAudio && audioFilePath != null) {
            prepareMediaPlayer(audioFilePath, safePos, playbackSpeed)
        }
    }

    private fun prepareMediaPlayer(path: String, startPosMs: Long, speed: Float) {
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(path)
                prepare()
                val realDuration = duration.toLong().coerceAtLeast(_state.value.durationMs)
                val targetPos = startPosMs.coerceIn(0L, realDuration.coerceAtLeast(1L))
                seekExact(this, targetPos)
                setOnCompletionListener {
                    mediaTickJob?.cancel()
                    val lastIdx = (words.size - 1).coerceAtLeast(0)
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        currentPositionMs = realDuration,
                        activeWordIndex = lastIdx
                    )
                    onBookFinished()
                }
                _state.value = _state.value.copy(durationMs = realDuration)
            }
            mediaPlayer = mp
            applyMediaPlayerSpeed(mp, speed)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prepare MediaPlayer for $path", e)
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() }?.let { UiText.Plain(it) }
                ?: UiText.Res(R.string.error_audio_unsupported_format)
            _state.value = _state.value.copy(
                errorMessage = UiText.Res(R.string.error_audio_play_failed, listOf(detail))
            )
        }
    }

    private fun applyMediaPlayerSpeed(mp: MediaPlayer, speed: Float) {
        try {
            val wasPlaying = mp.isPlaying
            val params = PlaybackParams().setSpeed(speed.coerceIn(0.5f, 2.0f)).setPitch(1.0f)
            mp.playbackParams = params
            if (!wasPlaying && mp.isPlaying) {
                mp.pause()
            }
        } catch (e: Exception) {
            Log.w(TAG, "PlaybackParams speed update failed", e)
        }
    }

    fun togglePlayPause() {
        if (!_state.value.hasAudio) return
        if (_state.value.isPlaying) pause() else play()
    }

    fun play() {
        val current = _state.value
        if (!current.hasAudio || words.isEmpty()) return
        val mp = mediaPlayer ?: return

        if (current.currentPositionMs >= current.durationMs - 150L && current.durationMs > 0L) {
            seekExact(mp, 0L)
            _state.value = current.copy(currentPositionMs = 0L, activeWordIndex = 0)
        }
        applyMediaPlayerSpeed(mp, current.playbackSpeed)
        mp.start()
        _state.value = _state.value.copy(isPlaying = true)
        startMediaTickLoop()
    }

    fun pause() {
        mediaTickJob?.cancel()
        runCatching {
            mediaPlayer?.let { if (it.isPlaying) it.pause() }
        }
        _state.value = _state.value.copy(isPlaying = false)
    }

    fun seekToWord(wordIndex: Int) {
        if (!_state.value.hasAudio || words.isEmpty()) return
        val safeIdx = wordIndex.coerceIn(0, words.lastIndex)
        val maxDur = _state.value.durationMs.coerceAtLeast(1L)
        val targetMs = (words[safeIdx].startMs - syncOffsetMs).coerceIn(0L, maxDur)
        val wasPlaying = _state.value.isPlaying

        mediaPlayer?.let { seekExact(it, targetMs) }
        _state.value = _state.value.copy(
            activeWordIndex = safeIdx,
            currentPositionMs = targetMs
        )
        if (wasPlaying) {
            startMediaTickLoop()
        }
    }

    fun seekToPositionMs(positionMs: Long) {
        if (!_state.value.hasAudio || words.isEmpty()) return
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        val targetWordIdx = findWordIndexForPosition(clamped)
        val wasPlaying = _state.value.isPlaying

        mediaPlayer?.let { seekExact(it, clamped) }
        _state.value = _state.value.copy(
            currentPositionMs = clamped,
            activeWordIndex = targetWordIdx
        )
        if (wasPlaying) {
            startMediaTickLoop()
        }
    }

    fun skipBySeconds(deltaSeconds: Int) {
        if (!_state.value.hasAudio) return
        val targetMs = (_state.value.currentPositionMs + deltaSeconds * 1000L)
            .coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        seekToPositionMs(targetMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        val wasPlaying = _state.value.isPlaying
        _state.value = _state.value.copy(playbackSpeed = clamped)

        if (_state.value.hasAudio) {
            mediaPlayer?.let { mp ->
                applyMediaPlayerSpeed(mp, clamped)
                if (wasPlaying && !mp.isPlaying) {
                    mp.start()
                }
            }
        }
    }

    fun setSyncOffsetMs(offsetMs: Long): Long {
        val clamped = clampSyncOffsetMs(offsetMs)
        this.syncOffsetMs = clamped
        val current = _state.value
        val refreshedWordIdx = if (current.hasAudio && words.isNotEmpty()) {
            findWordIndexForPosition(current.currentPositionMs)
        } else {
            current.activeWordIndex
        }
        _state.value = current.copy(
            syncOffsetMs = clamped,
            activeWordIndex = refreshedWordIdx
        )
        return clamped
    }

    fun updateWordsPreservingPlayback(newWords: List<SyncedWordEntity>) {
        this.words = newWords
        if (newWords.isEmpty()) return
        val currentPos = _state.value.currentPositionMs
        val refreshedWordIdx = findWordIndexForPosition(currentPos)
        _state.value = _state.value.copy(activeWordIndex = refreshedWordIdx)
    }

    private fun seekExact(mp: MediaPlayer, positionMs: Long) {
        val safePos = positionMs.coerceAtLeast(0L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            mp.seekTo(safePos, MediaPlayer.SEEK_CLOSEST)
        } else {
            mp.seekTo(safePos.toInt())
        }
    }

    private fun startMediaTickLoop() {
        mediaTickJob?.cancel()
        mediaTickJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer ?: break
                val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                if (!playing) break
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                val wordIdx = findWordIndexForPosition(pos)
                val prev = _state.value
                if (wordIdx != prev.activeWordIndex || abs(pos - prev.currentPositionMs) >= 16L) {
                    _state.value = prev.copy(
                        currentPositionMs = pos,
                        activeWordIndex = wordIdx
                    )
                }
                delay(12L)
            }
        }
    }

    private fun findWordIndexForPosition(positionMs: Long): Int =
        findWordIndexForPosition(words = words, positionMs = positionMs, syncOffsetMs = syncOffsetMs)

    fun release() {
        releaseEngines()
    }

    private fun releaseEngines() {
        mediaTickJob?.cancel()
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }
}
