package com.fitnessapp.ui.photos

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.fitnessapp.core.domain.calc.PhotoAlignment
import com.fitnessapp.core.domain.calc.TiltHint
import com.fitnessapp.core.domain.model.PhoneTilt

/**
 * The phone's current angle from the gravity sensor, or null if there's no reading yet.
 * Listens only while the screen is showing, so it doesn't drain the battery in the background.
 */
@Composable
fun rememberPhoneTilt(): State<PhoneTilt?> {
    val context = LocalContext.current
    val tilt = remember { mutableStateOf<PhoneTilt?>(null) }

    LifecycleResumeEffect(context) {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(p0: SensorEvent) {
                val (x,y,z) = p0.values
                tilt.value = PhotoAlignment.tiltFromGravity(x, y, z)
            }

            override fun onAccuracyChanged(p0: Sensor?, p1: Int) = Unit
        }

        if (sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)

        onPauseOrDispose { manager?.unregisterListener(listener) }
    }

    return tilt
}

val AlignedColor = Color(0xFF66BB6A)

fun TiltHint.text(): String = when (this) {
    TiltHint.TOP_TOWARD_YOU -> "手機上緣往自己收一點"
    TiltHint.TOP_TOWARD_MIRROR -> "手機上緣往鏡子靠一點"
    TiltHint.LOWER_RIGHT_EDGE -> "右邊太高了，把右邊壓低"
    TiltHint.LOWER_LEFT_EDGE -> "左邊太高了，把左邊壓低"
}