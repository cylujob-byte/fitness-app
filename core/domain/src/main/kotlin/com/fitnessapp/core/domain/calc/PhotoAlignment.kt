package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.PhoneTilt
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/** Which way to move the phone to match last photo's angle. */
enum class TiltHint { LOWER_RIGHT_EDGE, LOWER_LEFT_EDGE, TOP_TOWARD_YOU, TOP_TOWARD_MIRROR }

object PhotoAlignment {

    /** Degrees either way that still count as the same angle. */
    const val TILT_TOLERANCE = 3f

    /** Gravity sensor reading (x right, y up, z out of the screen) to the phone's angle.*/
    fun tiltFromGravity(x: Float, y: Float, z: Float) = PhoneTilt(
        pitch = degrees(atan2(z, sqrt(x * x + y * y))),
        roll = degrees(atan2(x, y)),
    )

    /** What to fix first, or null when both are within [TILT_TOLERANCE]. The one further off comes first.
     *
     * pitchOff > 0: 螢幕比上次更往後仰
     * rollOff > 0: 右邊比上次高
     * */
    fun tiltHint(current: PhoneTilt, target: PhoneTilt): TiltHint? {
        val pitchOff = current.pitch - target.pitch
        val rollOff = current.roll - target.roll
        if (abs(pitchOff) <= TILT_TOLERANCE && abs(rollOff) <= TILT_TOLERANCE) return null
        return if (abs(pitchOff) >= abs(rollOff)) {
            if (pitchOff > 0) TiltHint.TOP_TOWARD_YOU else TiltHint.TOP_TOWARD_MIRROR
        } else {
            if (rollOff > 0) TiltHint.LOWER_RIGHT_EDGE else TiltHint.LOWER_LEFT_EDGE
        }
    }

    private fun degrees(radians: Float) = Math.toDegrees(radians.toDouble()).toFloat()
}