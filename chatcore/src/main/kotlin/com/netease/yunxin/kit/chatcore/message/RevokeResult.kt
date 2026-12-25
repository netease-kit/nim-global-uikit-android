package com.netease.yunxin.kit.chatcore.message

/**
 * Withdraw results.
 *
 * ## Why not use Boolean
 *
 * The old project `ChatBaseViewModel.revokeMessage` distinguished two types of failures:
 * ```java
 * errorCode == RES_REVOKE_TIMEOUT
 *   ? R.string.chat_message_revoke_over_time // The recall time has expired
 *   : R.string.chat_message_revoke_error // Revocation failed
 * ```
 * Boolean compresses the two into one, and the user sees "Recall Failed" but doesn't know why.
 */
enum class RevokeResult {
    /** Withdrawal successful */
    SUCCESS,

    /** Exceeded the recall time window allowed by the server */
    TIMEOUT,

    /** Other failures (network, no permission, message deleted, etc.) */
    FAILED,
}
