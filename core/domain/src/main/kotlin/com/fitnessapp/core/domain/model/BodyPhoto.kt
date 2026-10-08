package com.fitnessapp.core.domain.model

/** A front progress photo. [uri] points at the image in the phone's gallery. */
data class BodyPhoto(
    val id: String,
    val uri: String,
    /** Epoch milliseconds. */
    val takenAt: Long,
    /** The workout it was taken after, if any. */
    val sessionId: String? = null,
    /** That workout's title, e.g. "胸+三頭". */
    val sessionTitle: String? = null,
)
