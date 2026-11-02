package com.fitnessapp.ui.photos

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.fitnessapp.core.domain.calc.PhotoAlignment
import com.fitnessapp.core.domain.model.PhoneTilt

/** How many dp the dot moves per degree off. */
private const val DP_PER_DEGREE = 2.5f

/**
 * A small level: the ring is last photo's angle and the dot is now. The dot sits on the side
 * that's too high, and lower when the camera aims lower than last time. The ring's size is the
 * tolerance, so the dot is inside it exactly when the angle counts as lined up.
 */
@Composable
fun TiltLevel(current: PhoneTilt, target: PhoneTilt, aligned: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.size(64.dp)) {
        val center = Offset(size.width / 2, size.height / 2)
        val outer = size.minDimension / 2
        val step = DP_PER_DEGREE.dp.toPx()
        val dotRadius = 5.dp.toPx()

        drawCircle(Color.Black.copy(alpha = 0.45f), outer, center)
        drawCircle(
            color = if (aligned) AlignedColor else Color.White,
            radius = PhotoAlignment.TILT_TOLERANCE * step,
            center = center,
            style = Stroke(1.5.dp.toPx()),
        )

        var offset = Offset(current.roll - target.roll, current.pitch - target.pitch) * step
        // Far off: keep the dot on the edge of the background, still pointing the right way.
        val max = outer - dotRadius
        if (offset.getDistance() > max) offset *= max / offset.getDistance()
        drawCircle(if (aligned) AlignedColor else Color(0xFFFFD54F), dotRadius, center + offset)
    }
}
