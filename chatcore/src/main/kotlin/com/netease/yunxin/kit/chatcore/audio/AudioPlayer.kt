/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.SystemClock
import com.netease.yunxin.kit.chatcore.log.NIMLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Voice player.
 *
 * ## Why should we make it a singleton "currently playing" instead of holding a player for each bubble?
 *
 * There should only be **one** voice ringing in the chat at the same time.If each bubble holds a `MediaPlayer`,
 * If the user clicks three in a row, the three sounds will be stacked together, and it is difficult to stop them all.
 *
 * Therefore, only one player is maintained globally. When switching playback, stop the previous one first.
 *
 * ## Status exposure method
 *
 * [playingId] is `StateFlow<String?>`: the value is the message key being played,
 * null means it is not playing.Bubble directly subscribes to it to decide "show the play button or the stop button",
 * There is no need for each bubble to listen to playback events individually.
 *
 * ## Length
 *
 * `MediaPlayer` reads the duration in the AMR file header, which may be different from the time of recording.
 * `elapsedRealtime` The maximum calculated difference within 1 second.**Shows the duration of storage using SDK**
 * ([AudioClip.durationMs]), the player is only responsible for producing sound - when the two sides are inconsistent
 * Take "the number you see when sending it out" as the standard, otherwise "7 seconds for the bubble to be written and 8 seconds for the bubble to be released" will appear.
 */
class AudioPlayer {

    private var player: MediaPlayer? = null
    private var progressThread: Thread? = null
    /** Monotonic clock when playback starts, used to not display 0 when MediaPlayer.currentPosition is not yet advanced. */
    private var startedAtMs: Long = 0L

    private val _playingId = MutableStateFlow<String?>(null)

    /** The message key being played; null means idle */
    val playingId: StateFlow<String?> = _playingId.asStateFlow()

    private val _playbackProgressMs = MutableStateFlow(0L)
    /** Current playback progress (milliseconds); 0 when not playing or stopped */
    val playbackProgressMs: StateFlow<Long> = _playbackProgressMs.asStateFlow()

    /**
     * Play an audio clip.
     *
     * @param id message key, used to make the corresponding bubble display "Playing"
     * @param pathOrUrl local path or remote address
     */
    @Suppress("TooGenericExceptionCaught") // The file is damaged/the format is not supported/it will be swallowed if the IO fails.
    fun play(id: String, pathOrUrl: String) {
        if (pathOrUrl.isBlank()) return

        // Repeatedly click on the same item: Treat as stop (the user expects "click again to stop")
        if (_playingId.value == id) {
            stop()
            return
        }
        stop()

        val mp = MediaPlayer()
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            mp.setDataSource(pathOrUrl)
            mp.setOnCompletionListener { stop() }
            mp.setOnErrorListener { _, what, extra ->
                NIMLog.e(TAG, "playback error what=$what extra=$extra")
                stop()
                true
            }
            mp.prepare()
            mp.start()
            player = mp
            startedAtMs = SystemClock.elapsedRealtime()
            _playingId.value = id
            _playbackProgressMs.value = 0L
            startProgressUpdates()
        } catch (e: Exception) {
            NIMLog.e(TAG, "play failed: ${e.message}")
            runCatching { mp.release() }
            _playingId.value = null
            _playbackProgressMs.value = 0L
        }
    }

    /** Stop playback (and release resources) */
    fun stop() {
        progressThread?.interrupt()
        progressThread = null
        startedAtMs = 0L
        _playbackProgressMs.value = 0L
        val mp = player ?: run {
            _playingId.value = null
            return
        }
        player = null
        _playingId.value = null
        runCatching { mp.stop() }
        runCatching { mp.release() }
    }

    private fun startProgressUpdates() {
        progressThread?.interrupt()
        progressThread = Thread {
            try {
                while (!Thread.currentThread().isInterrupted) {
                    val mp = player ?: break
                    val rawPosition = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                    val elapsed = (SystemClock.elapsedRealtime() - startedAtMs).coerceAtLeast(0L)
                    // For some audio, currentPosition still returns 0 for the first few hundred milliseconds after prepare;
                    // Use a monotonous clock to ensure that time starts running immediately after clicking.
                    val position = maxOf(rawPosition, elapsed).coerceAtLeast(0L)
                    _playbackProgressMs.value = position
                    Thread.sleep(100L)
                }
            } catch (_: InterruptedException) {
                // stop/Exit the timing thread when switching playback
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    companion object {
        private const val TAG = "AudioPlayer"
        private const val LIB_TAG = "chatcore"

        /** The voice player is unified within the application, and the chat page and tag page share the playback status to avoid playing two voices at the same time. */
        val shared: AudioPlayer by lazy { AudioPlayer() }
    }
}
