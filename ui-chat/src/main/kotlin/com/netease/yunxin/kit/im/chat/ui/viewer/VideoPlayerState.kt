/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.chat.ui.viewer

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import com.netease.yunxin.kit.chatcore.log.NIMLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import android.view.SurfaceHolder
import androidx.compose.runtime.mutableStateOf

/**
 * Video playback status holder.
 *
 * ## Why separate it into a class instead of writing it in Composable?
 *
 * The life cycle of `MediaPlayer` is much longer than the recomposition of Composable:
 * A rotation and a keyboard pop-up will be reorganized dozens of times, but the player can only be created once.
 * So the state is placed in `remember { VideoPlayerState() }`,
 * Business logic (prepare/start/seek) are all in this class,
 * Composable is only responsible for "drawing the state + converting clicks into method calls".
 *
 * ## Why use `MediaPlayer` instead of ExoPlayer
 *
 * The project does not include media3/exoplayer dependency. It is not cost-effective to add a 2MB dependency for a play page.
 * The old project `SimpleVideoPlayer` also uses `MediaPlayer`——
 * The business behavior of the two is consistent. Choosing it can also guarantee "the same performance as the old version".
 *
 * ## Use Compose's mutableState instead of Flow
 *
 * The playback progress changes every 200ms. Using Flow requires an extra layer of `collectAsState`.
 * Moreover, Flow’s backpressure strategy is meaningless in the scenario where “progress only needs the latest value”.
 * Direct `mutableLongStateOf` is the most direct.
 */
class VideoPlayerState {

    private var player: MediaPlayer? = null
    private var progressJob: Job? = null

    /** Whether it is playing*/
    var isPlaying by mutableStateOf(false)
        private set

    /** Whether the preparation has been completed (can seek / play)*/
    var isPrepared by mutableStateOf(false)
        private set

    /** Whether it is buffering (playing may also be buffered again due to the network after preparation is completed)*/
    var isBuffering by mutableStateOf(false)
        private set

    /** Whether it has finished playing (display replay button)*/
    var isCompleted by mutableStateOf(false)
        private set

    /** Loading failed (error message displayed, no crash)*/
    var hasError by mutableStateOf(false)
        private set

    /** Current position (milliseconds)*/
    var positionMs by mutableLongStateOf(0L)
        private set

    /** Total duration (milliseconds). The duration recorded with the SDK is given priority, and the player is used to parse the duration if it cannot be read.*/
    var durationMs by mutableLongStateOf(0L)
        private set

    /** Buffer percentage 0..1, used for buffer indication below the progress bar*/
    var bufferedPercent by mutableFloatStateOf(0f)
        private set

    /** SurfaceView holder. Hang up when the page is created, and use it to display the screen after the player prepare is completed.*/
    private var surfaceHolder: SurfaceHolder? = null

    /**
     * Give the SurfaceView's holder to the player.
     *
     * ## Why is "holder first, prepare later" allowed?
     *
     * `AndroidView.factory` will be executed the first time it is assembled, while `prepareAsync`
     * is another timeline. It is uncertain which of the two comes first, so both are preserved.
     * Whoever arrives later connects the two (see [tryAttachDisplay]).
     */
    fun attachSurface(holder: SurfaceHolder) {
        surfaceHolder = holder
        tryAttachDisplay()
    }

    /** */
    private fun tryAttachDisplay() {
        val mp = player ?: return
        val holder = surfaceHolder ?: return
        runCatching { mp.setDisplay(holder) }
            .onFailure { NIMLog.w(TAG, "setDisplay failed: ${it.message}") }
    }

    /**
     * Prepare and play.
     *
     * @param source local path or remote URL
     * @param fallbackDurationMs SDK recording duration (milliseconds). Use it to find out when the player fails to parse.
     * @param scope is used to drive progress polling; the caller passes `rememberCoroutineScope()`
     */
    @Suppress("TooGenericExceptionCaught") // The file is damaged / the encoding is not supported / the network fails and everything will be swallowed
    fun prepareAndPlay(source: String, fallbackDurationMs: Long, scope: CoroutineScope) {
        // Released instances can only be used again after being reset by retry.
        if (disposed) return
        if (source.isBlank()) {
            hasError = true
            isPlaying = false
            isPrepared = false
            isBuffering = false
            return
        }
        release()
        hasError = false
        isCompleted = false
        isBuffering = false
        bufferedPercent = 0f
        // First use the duration of the SDK to occupy the space: prepare is asynchronous, and the total length of the progress bar during this period cannot be 0.
        // Otherwise the user will see an empty progress bar that suddenly becomes longer.
        durationMs = fallbackDurationMs

        val mp = MediaPlayer()
        player = mp
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build(),
            )
            mp.setDataSource(source)
            // Connect display first and then prepare: For some models, if there is no display when prepare is completed,
            // There will be only sound but no picture.
            tryAttachDisplay()
            mp.setOnPreparedListener { prepared ->
                isPrepared = true
                isBuffering = false
                // After prepare is completed, the holder may just be ready, hang it again (idempotent)
                tryAttachDisplay()
                // The time parsed by prepare is more accurate (the SDK records the second-level value when sending)
                if (prepared.duration > 0) durationMs = prepared.duration.toLong()
                prepared.start()
                isPlaying = true
                startProgressLoop(scope)
            }
            mp.setOnCompletionListener {
                isPlaying = false
                isCompleted = true
                // Completion state confirmed by user: position returns to 0, center key changes to replay.
                positionMs = 0L
                isBuffering = false
                runCatching { mp.seekTo(0) }
            }
            mp.setOnErrorListener { _, what, extra ->
                NIMLog.e(TAG, "video error what=$what extra=$extra")
                hasError = true
                isPlaying = false
                isBuffering = false
                release()
                true
            }
            mp.setOnBufferingUpdateListener { _, percent ->
                bufferedPercent = percent / 100f
            }
            mp.setOnInfoListener { _, what, _ ->
                when (what) {
                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> isBuffering = true
                    MediaPlayer.MEDIA_INFO_BUFFERING_END -> isBuffering = false
                }
                false
            }
            mp.prepareAsync()
        } catch (e: Exception) {
            NIMLog.e(TAG, "prepare failed: ${e.message}")
            hasError = true
            isBuffering = false
            runCatching { mp.release() }
            player = null
        }
    }

    /** Re-prepare and play automatically after releasing old player.*/
    fun retry(source: String, fallbackDurationMs: Long, scope: CoroutineScope) {
        disposed = false
        prepareAndPlay(source, fallbackDurationMs, scope)
    }

    /** Play/pause switch. After the playback is called, it will be played again from the beginning.*/
    fun togglePlay() {
        val mp = player ?: return
        if (isCompleted) {
            seekTo(0L)
            isCompleted = false
            mp.start()
            isPlaying = true
            return
        }
        if (!isPrepared) return
        if (mp.isPlaying) {
            mp.pause()
            isPlaying = false
        } else {
            mp.start()
            isPlaying = true
        }
    }

    /**
     * Drag to the specified location.
     *
     * @param ms target position (milliseconds), will be sandwiched between `0..duration`
     */
    fun seekTo(ms: Long) {
        val mp = player ?: return
        if (!isPrepared) return
        val target = ms.coerceIn(0L, durationMs.coerceAtLeast(0L))
        mp.seekTo(target.toInt())
        positionMs = target
        // Drag back from the finished state: clear "Ended", otherwise there will still be a replay button in the center
        if (target < durationMs) isCompleted = false
    }

    /**
     * Released tag.
     *
     * ## Why is it needed?
     *
     * In `onDispose` and `LaunchedEffect` of `DisposableEffect`
     * `prepareAndPlay` is two independent execution lines. Under extreme timing
     * (Fast sliding page turning) may occur:
     *
     * 1. `onDispose` runs first → `release()` (player is still null at this time, return directly)
     * 2. `prepareAndPlay` runs after → `new MediaPlayer()` hangs on the field
     * 3. This page has been destroyed, **no one will call release again** → decoder leaks
     *
     * With this flag added, `prepareAndPlay` returns directly in the released state.
     */
    private var disposed = false

    /** Stop and release. Must be called when the page exits, otherwise `MediaPlayer` will always occupy the decoder*/
    fun release() {
        disposed = true
        progressJob?.cancel()
        progressJob = null
        val mp = player ?: return
        player = null
        isPlaying = false
        isPrepared = false
        isBuffering = false
        // Remove the display first and then release it: if the SurfaceView is still there when releasing directly,
        // Some models will throw IllegalStateException
        runCatching { mp.setDisplay(null) }
        runCatching { mp.stop() }
        runCatching { mp.release() }
    }

    /**
     * Progress polling.
     *
     * ## Why use polling instead of `setOnSeekCompleteListener`
     *
     * `MediaPlayer` does not have such a thing as "playback progress callback", you can only ask it at your own time
     * `currentPosition`. The old project uses `postDelayed(timeRunnable, 100)`,
     * Coroutine + 200ms is used here - it saves power than 100ms, and the progress bar is 2dp wide.
     * Moving one frame per second, the difference between 100 and 200 cannot be seen with the naked eye.
     */
    private fun startProgressLoop(scope: CoroutineScope) {
        progressJob?.cancel()
        progressJob = scope.launch {
            // Polling cannot be exited when paused/finished: the progress will continue to be updated when playback and replay are resumed.
            // Only terminated by progressJob.cancel() when the page is released (or re-prepared).
            while (isActive) {
                if (isPlaying) {
                    val mp = player ?: break
                    positionMs = runCatching { mp.currentPosition.toLong() }.getOrDefault(positionMs)
                }
                delay(PROGRESS_TICK_MS)
            }
        }
    }

    private companion object {
        const val TAG = "VideoPlayerState"

        /** Progress polling interval (milliseconds)*/
        const val PROGRESS_TICK_MS = 200L
    }
}
