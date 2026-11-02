package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.PhoneTilt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhotoAlignmentTest {

    @Test
    fun pitchHintsPointBackToTarget() {
        val target = PhoneTilt(pitch = 8f, roll = 0f)
        assertEquals(TiltHint.TOP_TOWARD_YOU, PhotoAlignment.tiltHint(PhoneTilt(12f, 0f), target))
        assertEquals(TiltHint.TOP_TOWARD_MIRROR, PhotoAlignment.tiltHint(PhoneTilt(4f, 0f), target))
    }

    @Test
    fun rollHintsPointBackToTarget() {
        val target = PhoneTilt(pitch = 0f, roll = 8f)
        assertEquals(TiltHint.LOWER_RIGHT_EDGE, PhotoAlignment.tiltHint(PhoneTilt(0f, 12f), target))
        assertEquals(TiltHint.LOWER_LEFT_EDGE, PhotoAlignment.tiltHint(PhoneTilt(0f, 4f), target))
    }

    @Test
    fun exactlyAtToleranceIsAligned() {
        val target = PhoneTilt(pitch = 8f, roll = 8f)
        assertNull(PhotoAlignment.tiltHint(PhoneTilt(8f, 8f), target))
        assertNull(PhotoAlignment.tiltHint(PhoneTilt(8f, 5f), target))
        assertNull(PhotoAlignment.tiltHint(PhoneTilt(5f, 8f), target))
        assertNull(PhotoAlignment.tiltHint(PhoneTilt(5f, 5f), target))

        assertEquals(TiltHint.TOP_TOWARD_YOU, PhotoAlignment.tiltHint(PhoneTilt(11.5f, 8f), PhoneTilt(8f, 8f)))
    }

    @Test
    fun furtherOffComesFirst() {
        val target = PhoneTilt(0f, 0f)
        assertEquals(TiltHint.LOWER_LEFT_EDGE, PhotoAlignment.tiltHint(PhoneTilt(5f, -9f), target))
        assertEquals(TiltHint.TOP_TOWARD_MIRROR, PhotoAlignment.tiltHint(PhoneTilt(-9f, 5f), target))
    }

}