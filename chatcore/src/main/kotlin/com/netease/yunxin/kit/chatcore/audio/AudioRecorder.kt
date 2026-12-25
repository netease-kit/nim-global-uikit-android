/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import com.netease.yunxin.kit.chatcore.log.NIMLog
import java.io.File
import kotlin.math.sqrt

/**
 * Voice recorder (`MediaRecorder` package).
 *
 * ## Why not use third-party libraries?
 *
 * There are only three things required: recording, stopping, and giving a path.`MediaRecorder` can be done natively,
 * Introducing one more library means one more dependency, one more set of permission statements, and one more thing that needs to be upgraded.
 *
 * ## API 21 compatible
 *
 * The `MediaRecorder(Context)` construct is **API 31+**.
 * API 21~30 only has no-argument construction (deprecated but available).
 * So branching by version, this is the point that this project minSdk 21 has to deal with.
 *
 * ## Why is the format AMR_NB?
 *
 * | Format | Size | Compatibility |
 * | --- | --- | --- |
 * | AMR_NB | Minimum (about 1KB/second) | **All platforms, old devices are also supported** |
 * | AAC | Small | API 10+ can record, but some old machines decode abnormally |
 *
 * Voice messages are short-term and high-frequency messages, and volume is prioritized.This is also the choice for old projects.
 * Sampling rate 8000Hz / mono / bitrate 12200 are standard parameters for AMR_NB,
 * Any changes will be rejected by MediaRecorder.
 *
 * ## Duration source: `SystemClock.elapsedRealtime()`
 *
 * Do not use `getMaxAmplitude` timing that comes with `MediaRecorder` (it only gives amplitude),
 * No need to use `System.currentTimeMillis()` (the user may change the system time midway,
 * will calculate negative numbers or hours).`elapsedRealtime` is the monotonic clock since boot and is not affected.
 */
class AudioRecorder {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startAt = 0L

    /** is recording */
    val isRecording: Boolean
        get() = recorder != null

    /**
     * Start recording.
     *
     * ## Failure must return false silently and cannot be thrown
     *
     * The microphone is occupied by other applications, permissions are revoked, and the storage is full - these all happen on real phones.
     * Throwing an exception will cause the user to crash directly when "press and hold to speak", which is worse than not being able to record.
     *
     * @param context It is recommended to pass `applicationContext`
     * @return Whether it started successfully.When false, the caller should prompt "Unable to record"
     */
    @Suppress("TooGenericExceptionCaught") // There are too many reasons for recording failure. Let’s share them all.
    fun start(context: Context): Boolean {
        if (isRecording) return false

        val dir = File(context.cacheDir, DIR_NAME).apply { mkdirs() }
        // The file name uses the boot clock: there will be no duplicate names within the same millisecond, and no user information will be exposed.
        val file = File(dir, "voice_${SystemClock.elapsedRealtime()}.amr")

        val rec = try {
            newRecorder(context)
        } catch (e: Exception) {
            NIMLog.e(TAG, "create recorder failed: ${e.message}")
            return false
        }

        return try {
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.AMR_NB)
                setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
                setAudioSamplingRate(SAMPLE_RATE)
                setAudioChannels(MONO)
                setAudioEncodingBitRate(BIT_RATE)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            outputFile = file
            startAt = SystemClock.elapsedRealtime()
            true
        } catch (e: Exception) {
            NIMLog.e(TAG, "start record failed: ${e.message}")
            // When it fails, the semi-initialized recorder must be released, otherwise the next start will report
            // "MediaRecorder is already in use"
            runCatching { rec.release() }
            runCatching { file.delete() }
            recorder = null
            outputFile = null
            false
        }
    }

    /**
     * Stop recording.
     *
     * @return audio file and duration (milliseconds).Not recording, or the recording is invalid (less than 1 second)
     *   Returns null, and deletes empty files - otherwise the cache directory will accumulate a bunch of KB fragments.
     */
    fun stop(): AudioClip? {
        val rec = recorder ?: return null
        val file = outputFile
        val elapsed = SystemClock.elapsedRealtime() - startAt

        recorder = null
        outputFile = null

        // stop() will throw RuntimeException when there is insufficient data, and you must catch it yourself.
        // Otherwise, "click and let go" will crash.
        val stopped = runCatching { rec.stop() }
            .onFailure { NIMLog.w(TAG, "stop failed (too short?): ${it.message}") }
            .isSuccess
        runCatching { rec.release() }

        if (!stopped || file == null || !file.exists() || file.length() == 0L) {
            file?.let { runCatching { it.delete() } }
            return null
        }

        return AudioClip(
            path = file.absolutePath,
            // The SDK's createAudioMessage collects **seconds**. Here, the millisecond precision is retained first.
            // Conversion is placed in MessageService (unified conversion at data boundaries)
            durationMs = elapsed,
        )
    }

    /**
     * Cancel recording and discard files (swipe up to cancel/slide out of the button).
     *
     * The difference from [stop]: No matter how long it has been recorded or whether there is data, it will be deleted.
     */
    fun cancel() {
        val rec = recorder ?: return
        val file = outputFile
        recorder = null
        outputFile = null

        runCatching { rec.stop() }
        runCatching { rec.release() }
        file?.let { runCatching { it.delete() } }
    }

    /**
     * Get the current amplitude and use it to drive the waveform on the recording strip.
     *
     * `getMaxAmplitude` returns the **maximum amplitude** (0~32767) since the last call.
     * It will not be updated if it is not called, so the UI must be actively pulled at a fixed interval (about 60~100ms).
     *
     * @return normalized value of 0~1; returns 0 when not recording
     */
    fun amplitude(): Float {
        val rec = recorder ?: return 0f
        val raw = runCatching { rec.maxAmplitude }.getOrDefault(0)
        // 32767 is the upper limit of 16bit, but actual speech rarely reaches this level.
        // Direct division will result in an almost flat line.Open the root sign to spread out the low amplitude section.
        // Visually, it can be seen more clearly that "something is talking".
        return sqrt(raw.coerceIn(0, MAX_AMPLITUDE).toFloat() / MAX_AMPLITUDE)
    }

    private fun newRecorder(context: Context): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION") // API 21~30 the only construction method
            MediaRecorder()
        }

    private companion object {
        const val TAG = "AudioRecorder"
        const val LIB_TAG = "chatcore"

        /** Cache subdirectory: separate from user-visible files and can be cleaned by the system at any time */
        const val DIR_NAME = "voice"

        // Standard parameters of AMR_NB. If changed to other values, MediaRecorder will
        // "invalid audio parameters" reject
        const val SAMPLE_RATE = 8000
        const val BIT_RATE = 12200
        const val MONO = 1

        const val MAX_AMPLITUDE = 32767
    }
}

/**
 * Audio recorded in one go.
 *
 * @property path The absolute path of the local file (must exist before sending, the SDK reads the file according to the path)
 * @property durationMs duration (milliseconds)
 */
data class AudioClip(
    val path: String,
    val durationMs: Long,
)
