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
    /** Camera zoom it was taken at, e.g. 0.5 for ultra-wide. */
    val zoomRatio: Float = 1f,
    /** How the phone was held; null for photos from before this was recorded. */
    val tilt: PhoneTilt? = null,
)

data class PhoneTilt(
    val pitch: Float,
    val roll: Float,
)
