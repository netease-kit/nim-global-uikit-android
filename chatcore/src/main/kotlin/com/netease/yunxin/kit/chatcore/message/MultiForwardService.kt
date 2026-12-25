/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.V2NIMFailureCallback
import com.netease.nimlib.sdk.v2.V2NIMProgressCallback
import com.netease.nimlib.sdk.v2.V2NIMSuccessCallback
import com.netease.nimlib.sdk.v2.message.V2NIMMessage
import com.netease.nimlib.sdk.v2.message.V2NIMMessageConverter
import com.netease.nimlib.sdk.v2.storage.V2NIMStorageService
import com.netease.nimlib.sdk.v2.storage.V2NIMUploadFileParams
import com.netease.yunxin.kit.chatcore.log.NIMLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.resume

/** Merge forwarding (chat history) detail page data. */
data class MultiForwardDetail(
    /** Deserialized + sorted message list. */
    val messages: List<NIMessage>,
    /** Source session (sessionId, for reference) */
    val sessionId: String,
    /** Source session name (details page title) */
    val sessionName: String,
)

/**
 * Combine the downloading, parsing and uploading of forwarded (chat history) files.
 *
 * ## Align old projects
 *
 * | Old projects | New projects |
 * | --- | --- |
 * | `ChatRepo.downloadMultiMsg`（`StorageProvider.downloadFile` + `V2NIMMessageConverter.messageDeserialization`）| [downloadMultiMsg] |
 * | `ChatForwardMsgViewModel.downloadFile` (md5 verification, local cache, sorting) | [loadDetail] |
 * | `MessageHelper.createForwardMessageListFileDetail` (header + per-row serialization) | [buildForwardFileContent] |
 * | `MessageOperateUtils.sendMultiForwardMessage`（writeLocalFile + upload + md5）| [uploadForwardFile] |
 *
 * ## File format (consistent with the old project)
 *
 * ```text
 * First line: header JSON (version/terminal/sdk_version/message_count)
 * Starting from the second line: one per line V2NIMMessageConverter.messageSerialization(msg)
 * ```
 *
 * ## Why do we need md5 verification?
 *
 * After downloading the old project `ChatForwardMsgViewModel`, compare `attachment.md5` with local md5.
 * Inconsistency is considered a failure - the file may be truncated/corrupted, and half the message may be deserialized without verification.
 */
class MultiForwardService {

    private val storage: V2NIMStorageService
        get() = NIMClient.getService(V2NIMStorageService::class.java)

    /**
     * Load merge forwarding details.
     *
     * The sequence is consistent with the old project `ChatForwardMsgViewModel`:
     * 1. The local cache file exists and the md5 is consistent → use it directly without downloading;
     * 2. Otherwise, download `url` to the local cache path;
     * 3. MD5 verification after downloading;
     * 4. Read the file → Deserialize → Sort → Convert to `NIMessage`.
     *
     * @param url chat record file address
     * @param md5 md5 in the attachment (the empty string means that the old data does not have md5, and the verification is skipped)
     * @param messageClientId clientId of the source message (used for caching file names)
     * @param sessionId source session id
     * @param sessionName source session name (title)
     * @param selfAccountId current login account
     * @param onProgress Download progress 0-100
     * @return Returns [MultiForwardDetail] successfully, returns null if failed
     */
    suspend fun loadDetail(
        url: String,
        md5: String,
        messageClientId: String,
        sessionId: String,
        sessionName: String,
        selfAccountId: String,
        onProgress: (Int) -> Unit = {},
    ): MultiForwardDetail? = withContext(Dispatchers.IO) {
        NIMLog.i(
            TAG,
            "loadDetail: start messageClientId=$messageClientId md5=$md5 urlLen=${url.length} " +
                "urlHasBackslash=${url.contains('\\')} url=$url",
        )
        if (url.isBlank()) {
            NIMLog.w(TAG, "loadDetail: url is blank, messageClientId=$messageClientId")
            return@withContext null
        }
        val file = cacheFile(messageClientId)
        NIMLog.i(TAG, "loadDetail: cache path=${file.absolutePath} exists=${file.exists()} md5Match=${file.exists() && md5Matches(file, md5)}")

        // 1. Local cache: exists and md5 matches → use directly (aligned with the old project "no network but still viewable with cache")
        if (file.exists() && md5Matches(file, md5)) {
            NIMLog.i(TAG, "loadDetail: hit cache ${file.absolutePath}")
            return@withContext parseDetailFile(file, sessionId, sessionName, selfAccountId)
        }

        // 2. Download
        val ok = downloadFile(url, file.absolutePath) {
            runCatching { onProgress(it) }
        }
        if (!ok || !file.exists()) {
            NIMLog.w(TAG, "loadDetail: download failed url=$url fileExists=${file.exists()}")
            return@withContext null
        }
        NIMLog.i(TAG, "loadDetail: downloaded size=${file.length()} path=${file.absolutePath}")
        // 3. md5 verification
        if (!md5Matches(file, md5)) {
            NIMLog.w(TAG, "loadDetail: md5 mismatch md5=$md5 file=${file.absolutePath}")
            runCatching { file.delete() }
            return@withContext null
        }
        // 4. Analysis
        parseDetailFile(file, sessionId, sessionName, selfAccountId)
    }

    /**
     * Upload the chat history file and return (url, md5).
     *
     * Align old project `MessageOperateUtils.sendMultiForwardMessage`:
     * Write file → Upload NOS (get url) → md5 check value.
     *
     * @param content file content (header + serialized message per line)
     * @param key file name key (usually the clientId or timestamp of the first message)
     * @return Pair(url, md5); returns null on failure
     */
    suspend fun uploadForwardFile(content: String, key: String): Pair<String, String>? =
        withContext(Dispatchers.IO) {
            val file = File(multiMsgDir(), "upload_${key.ifBlank { System.currentTimeMillis().toString() }}.txt")
            runCatching {
                file.parentFile?.mkdirs()
                file.writeText(content)
            }.onFailure {
                NIMLog.w(TAG, "uploadForwardFile: write file failed: ${it.message}")
                return@withContext null
            }
            val md5 = md5Of(file) ?: return@withContext null
            val url = uploadFile(file.absolutePath) ?: return@withContext null
            url to md5
        }

    // ────────────────────────────────────────────────────────────────
    // internal implementation
    // ────────────────────────────────────────────────────────────────

    private fun parseDetailFile(
        file: File,
        sessionId: String,
        sessionName: String,
        selfAccountId: String,
    ): MultiForwardDetail? {
        val content = runCatching { file.readText() }.getOrNull() ?: return null
        val rawMessages = deserializeLines(content)
        if (rawMessages.isEmpty()) {
            NIMLog.w(TAG, "parseDetailFile: no message deserialized lines")
            return null
        }
        NIMLog.i(TAG, "parseDetailFile: lines=${rawMessages.size} nonNull=${rawMessages.count { it != null }}")
        val domain = rawMessages
            .filter { it != null }
            .mapNotNull { raw ->
                val sdk = raw ?: return@mapNotNull null
                MessageMapper.map(
                    raw = sdk,
                    selfAccountId = selfAccountId,
                    conversationType = ConversationType.TEAM, // All messages on the details page are unified according to the group chat style (avatar + nickname)
                    sender = senderFromExtension(sdk),
                )
            }
            .sortedBy { it.createTime }
        val uniqueKeyed = ensureUniqueForwardMessageKeys(domain)
        NIMLog.i(TAG, "parseDetailFile: mapped=${domain.size} sessionId=$sessionId")
        return MultiForwardDetail(uniqueKeyed, sessionId, sessionName)
    }

    /**
     * Deserialize file content: skip header line 1 and start from line 2 `messageDeserialization`.
     *
     * The pure logic is separated to facilitate single testing (align `split("\n")` of the old project `downloadMultiMsg`).
     */
    internal fun deserializeLines(content: String): List<V2NIMMessage?> {
        val lines = content.split("\n")
        if (lines.size <= 1) return emptyList()
        return lines.subList(1, lines.size)
            .mapNotNull { line ->
                val trimmed = line.trim().trimEnd('\r')
                if (trimmed.isEmpty()) return@mapNotNull null
                runCatching { V2NIMMessageConverter.messageDeserialization(trimmed) }.getOrNull()
            }
    }

    /**
     * Merge the deserialized message key of the forwarding record.
     *
     * The `messageDeserialization()` of the SDK will cause multiple records to have the same `messageServerId`.
     * But `messageClientId` is different.The normal chat list is deduplicated by serverId, which is not applicable.
     * Disposable chat record here: `NIMessage.key` conflict will cause LazyColumn to be thrown directly
     * `Key "s:..." was already used`。
     *
     * Only use the clientId if the key does conflict; other messages (and the general chat list) keep the original key.
     */
    internal fun ensureUniqueForwardMessageKeys(
        messages: List<NIMessage>,
    ): List<NIMessage> {
        if (messages.size < 2) return messages
        val collidingKeys = messages
            .groupingBy { it.key }
            .eachCount()
            .filterValues { it > 1 }
            .keys
        if (collidingKeys.isEmpty()) return messages

        val used = HashSet<String>(messages.size)
        return messages.mapIndexed { index, message ->
            val candidateBase = if (message.key in collidingKeys) {
                message.messageClientId
                    .takeIf { it.isNotBlank() }
                    ?.let { MessageMapper.buildKey("", it) }
                    ?: "forward:$index"
            } else {
                message.key
            }
            var key = candidateBase
            var suffix = 1
            while (!used.add(key)) {
                key = "$candidateBase#$suffix"
                suffix++
            }
            if (key == message.key) message else message.copy(key = key)
        }
    }

    /**
     * Read the nickname/avatar written when merging and forwarding from `serverExtension`.
     *
     * Align old project `ChatBaseMessageViewHolder.loadNickAndAvatarForOthers`:
     * `mergedMessageNickKey` → Nickname, `mergedMessageAvatarKey` → Avatar.
     */
    private fun senderFromExtension(raw: V2NIMMessage): MessageMapper.SenderInfo? {
        val ext = raw.serverExtension ?: return null
        val nick = stringField(ext, KEY_MERGE_NICK)?.takeIf { it.isNotBlank() }
        val avatar = stringField(ext, KEY_MERGE_AVATAR).orEmpty()
        if (nick == null && avatar.isBlank()) return null
        return MessageMapper.SenderInfo(
            accountId = raw.senderId.orEmpty(),
            displayName = nick ?: raw.senderId.orEmpty(),
            avatar = avatar,
        )
    }

    /**
     * Get the JSON string field by hand (no need to use org.json: it will return an empty implementation in JVM single test).
     *
     * Supports `\"` / `\\` escape; if the field name does not exist, null will be returned.
     */
    private fun stringField(json: String, name: String): String? {
        val regex = Regex("\"$name\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
        val raw = regex.find(json)?.groupValues?.getOrNull(1) ?: return null
        // Complete restoration of JSON string escape (including \/: the avatar url is in the form of https:\/\/...)
        return raw
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
            .replace("\\/", "/")
    }

    private fun cacheFile(messageClientId: String): File =
        File(multiMsgDir(), "${messageClientId}.txt")

    private fun multiMsgDir(): File {
        val root = NIMClient.getSdkStorageDirPath().orEmpty()
        return if (root.isNotBlank()) File(root, "multiMsg") else File(System.getProperty("java.io.tmpdir") ?: ".", "multiMsg")
    }

    /** md5 verification: skip when the attachment md5 is empty (old data without md5 is considered passed). */
    private fun md5Matches(file: File, expected: String): Boolean {
        if (expected.isBlank()) return true
        val actual = md5Of(file) ?: return false
        return actual.equals(expected, ignoreCase = true)
    }

    private fun md5Of(file: File): String? = runCatching {
        val digest = MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buf = ByteArray(8 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    private suspend fun downloadFile(
        url: String,
        path: String,
        onProgress: (Int) -> Unit,
    ): Boolean = withTimeoutOrNull(DOWNLOAD_TIMEOUT_MS) {
        suspendCancellableCoroutine<Boolean> { cont ->
            storage.downloadFile(
                url,
                path,
                V2NIMSuccessCallback<String> { result ->
                    if (cont.isActive) cont.resume(true)
                },
                V2NIMFailureCallback { error ->
                    NIMLog.w(TAG, "downloadFile error: ${error.code} ${error.desc}")
                    if (cont.isActive) cont.resume(false)
                },
                V2NIMProgressCallback { progress ->
                    runCatching { onProgress(progress) }
                },
            )
        }
    } ?: false

    private suspend fun uploadFile(path: String): String? = withTimeoutOrNull(UPLOAD_TIMEOUT_MS) {
        suspendCancellableCoroutine<String?> { cont ->
            val service = storage
            val params = V2NIMUploadFileParams(path)
            val task = service.createUploadFileTask(params)
            service.uploadFile(
                task,
                V2NIMSuccessCallback<String> { url ->
                    if (cont.isActive) cont.resume(url)
                },
                V2NIMFailureCallback { error ->
                    NIMLog.w(TAG, "uploadFile error: ${error.code} ${error.desc}")
                    if (cont.isActive) cont.resume(null)
                },
                V2NIMProgressCallback { },
            )
        }
    }

    companion object {
        private const val TAG = "MultiForwardService"

        /** Merge and forward the key of nickname/avatar stored in serverExtension (aligned with the old project ChatKitUIConstant). */
        const val KEY_MERGE_NICK = "mergedMessageNickKey"
        const val KEY_MERGE_AVATAR = "mergedMessageAvatarKey"

        /** Old project constants: The maximum number of merged forwarding summaries is 3, and the depth of nesting is no more than 3 levels. */
        const val ABSTRACT_LIMIT = 3
        const val MAX_DEPTH = 3

        private const val DOWNLOAD_TIMEOUT_MS = 60_000L
        private const val UPLOAD_TIMEOUT_MS = 60_000L

        /**
         * Construct the chat record file content (header + serialization per line).
         *
         * Align old project `MessageHelper.createForwardMessageListFileDetail`:
         * The first line header JSON (version=0, terminal=1, sdk_version, message_count),
         * The second line starts with `V2NIMMessageConverter.messageSerialization(msg)`.
         *
         * @param serializedMessages Serialized string for each message (filtered)
         */
        fun buildForwardFileContent(serializedMessages: List<String>): String {
            if (serializedMessages.isEmpty()) return ""
            val sdkVersion = runCatching { NIMClient.getSDKVersion() }.getOrNull().orEmpty()
            // Handwritten header (no need for org.json: it is an empty implementation in JVM single test)
            val header = "{\"version\":0,\"terminal\":1,\"sdk_version\":\"$sdkVersion\"," +
                "\"message_count\":${serializedMessages.size}}"
            return (listOf(header) + serializedMessages).joinToString("\n")
        }
    }
}
