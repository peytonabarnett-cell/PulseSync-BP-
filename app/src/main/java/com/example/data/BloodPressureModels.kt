package com.example.data

import androidx.compose.ui.graphics.Color
import androidx.health.connect.client.records.BloodPressureRecord
import com.example.ui.theme.CategoryCrisisColor
import com.example.ui.theme.CategoryElevatedColor
import com.example.ui.theme.CategoryNormalColor
import com.example.ui.theme.CategoryStage1Color
import com.example.ui.theme.CategoryStage2Color
import java.util.UUID

enum class BloodPressureCategory(
    val label: String,
    val guidance: String,
    val color: Color
) {
    NORMAL(
        label = "Normal",
        guidance = "Below 120 / 80 mmHg. Maintain regular habits and hydration.",
        color = CategoryNormalColor
    ),
    ELEVATED(
        label = "Elevated",
        guidance = "Systolic 120–129 and diastolic below 80 mmHg. Monitor trends over time.",
        color = CategoryElevatedColor
    ),
    STAGE_1(
        label = "Stage 1 High",
        guidance = "Systolic 130–139 or diastolic 80–89 mmHg. Discuss trends with a clinician.",
        color = CategoryStage1Color
    ),
    STAGE_2(
        label = "Stage 2 High",
        guidance = "Systolic 140+ or diastolic 90+ mmHg. Follow up with your healthcare provider.",
        color = CategoryStage2Color
    ),
    CRISIS(
        label = "Hypertensive Crisis",
        guidance = "Above 180 / 120 mmHg. Re-check with a cuff and seek prompt medical care if persistent.",
        color = CategoryCrisisColor
    );

    companion object {
        fun classify(systolic: Int, diastolic: Int): BloodPressureCategory {
            return when {
                systolic > 180 || diastolic > 120 -> CRISIS
                systolic >= 140 || diastolic >= 90 -> STAGE_2
                systolic >= 130 || diastolic >= 80 -> STAGE_1
                systolic >= 120 && diastolic < 80 -> ELEVATED
                else -> NORMAL
            }
        }
    }
}

enum class BodyPositionOption(val hcValue: Int, val label: String) {
    SITTING(BloodPressureRecord.BODY_POSITION_SITTING_DOWN, "Sitting"),
    STANDING(BloodPressureRecord.BODY_POSITION_STANDING_UP, "Standing"),
    LYING_DOWN(BloodPressureRecord.BODY_POSITION_LYING_DOWN, "Lying Down"),
    RECLINING(BloodPressureRecord.BODY_POSITION_RECLINING, "Reclining"),
    UNKNOWN(BloodPressureRecord.BODY_POSITION_UNKNOWN, "Unspecified");

    companion object {
        fun fromHcValue(value: Int): BodyPositionOption =
            entries.firstOrNull { it.hcValue == value } ?: SITTING
    }
}

enum class MeasurementLocationOption(val hcValue: Int, val label: String) {
    LEFT_UPPER_ARM(BloodPressureRecord.MEASUREMENT_LOCATION_LEFT_UPPER_ARM, "Left Upper Arm"),
    RIGHT_UPPER_ARM(BloodPressureRecord.MEASUREMENT_LOCATION_RIGHT_UPPER_ARM, "Right Upper Arm"),
    LEFT_WRIST(BloodPressureRecord.MEASUREMENT_LOCATION_LEFT_WRIST, "Left Wrist"),
    RIGHT_WRIST(BloodPressureRecord.MEASUREMENT_LOCATION_RIGHT_WRIST, "Right Wrist"),
    UNKNOWN(BloodPressureRecord.MEASUREMENT_LOCATION_UNKNOWN, "Unspecified");

    companion object {
        fun fromHcValue(value: Int): MeasurementLocationOption =
            entries.firstOrNull { it.hcValue == value } ?: LEFT_UPPER_ARM
    }
}

data class BloodPressureReadingEntity(
    val id: Long = 0L,
    val clientRecordId: String = UUID.randomUUID().toString(),
    val timestampMillis: Long = System.currentTimeMillis(),
    val systolicMmHg: Int,
    val diastolicMmHg: Int,
    val pulseBpm: Int? = null,
    val hrvMs: Int? = null,
    val bodyPosition: Int = BloodPressureRecord.BODY_POSITION_SITTING_DOWN,
    val measurementLocation: Int = BloodPressureRecord.MEASUREMENT_LOCATION_LEFT_UPPER_ARM,
    val sourceLabel: String = "Cuff + Fingerprint",
    val fingerprintVerified: Boolean = false,
    val notes: String = "",
    val syncedToHealthConnect: Boolean = false,
    val healthConnectRecordId: String? = null
) {
    val category: BloodPressureCategory
        get() = BloodPressureCategory.classify(systolicMmHg, diastolicMmHg)

    val pulsePressureMmHg: Int
        get() = (systolicMmHg - diastolicMmHg).coerceAtLeast(0)

    val meanArterialPressureMmHg: Int
        get() = diastolicMmHg + (pulsePressureMmHg / 3)

    val bodyPositionOption: BodyPositionOption
        get() = BodyPositionOption.fromHcValue(bodyPosition)

    val measurementLocationOption: MeasurementLocationOption
        get() = MeasurementLocationOption.fromHcValue(measurementLocation)
}
