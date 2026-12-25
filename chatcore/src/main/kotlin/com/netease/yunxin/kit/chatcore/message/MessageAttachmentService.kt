package com.netease.yunxin.kit.chatcore.message

import com.netease.nimlib.sdk.NIMClient
import com.netease.nimlib.sdk.v2.storage.V2NIMStorageService

/** Message search result attachment download is only responsible for SDK download and progress callback, and does not hold UI Context. */
class MessageAttachmentService {
    private val storageService: V2NIMStorageService
        get() = NIMClient.getService(V2NIMStorageService::class.java)

    fun download(
        url: String,
        path: String,
        onProgress: (Int) -> Unit,
        onSuccess: (String) -> Unit,
        onFailure: (String) -> Unit,
    ) {
        if (url.isBlank()) {
            onFailure("attachment url is empty")
            return
        }
        storageService.downloadFile(
            url,
            path,
            { result -> onSuccess(result) },
            { error -> onFailure(error.desc.orEmpty()) },
            { progress -> onProgress(progress.coerceIn(0, 100)) },
        )
    }
}
