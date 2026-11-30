package com.example

import com.example.data.BloodPressureCategory
import com.example.data.BloodPressureReadingEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class BloodPressureModelTest {

    @Test
    fun `classify normal elevated stage1 stage2 and crisis correctly`() {
        assertEquals(BloodPressureCategory.NORMAL, BloodPressureCategory.classify(115, 74))
        assertEquals(BloodPressureCategory.ELEVATED, BloodPressureCategory.classify(124, 78))
        assertEquals(BloodPressureCategory.STAGE_1, BloodPressureCategory.classify(134, 78))
        assertEquals(BloodPressureCategory.STAGE_1, BloodPressureCategory.classify(122, 84))
        assertEquals(BloodPressureCategory.STAGE_2, BloodPressureCategory.classify(144, 88))
        assertEquals(BloodPressureCategory.STAGE_2, BloodPressureCategory.classify(128, 92))
        assertEquals(BloodPressureCategory.CRISIS, BloodPressureCategory.classify(185, 110))
        assertEquals(BloodPressureCategory.CRISIS, BloodPressureCategory.classify(160, 125))
    }

    @Test
    fun `calculates pulse pressure and mean arterial pressure accurately`() {
        val reading = BloodPressureReadingEntity(
            systolicMmHg = 120,
            diastolicMmHg = 80
        )
        assertEquals(40, reading.pulsePressureMmHg)
        assertEquals(93, reading.meanArterialPressureMmHg)
    }
}
