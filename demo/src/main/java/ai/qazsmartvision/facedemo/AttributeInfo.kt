package ai.qazsmartvision.facedemo

import androidx.annotation.StringRes

/** Face attribute estimates displayed by Face Demo Pro. */
internal class AttributeInfo(
    val yaw: Float,
    val pitch: Float,
    val roll: Float,
    val ageYears: Float,
    val female: Boolean,
    val mask: Boolean,
    @param:StringRes val eyewearLabel: Int,
    val leftEyeOpen: Boolean,
    val rightEyeOpen: Boolean,
    @param:StringRes val emotionLabel: Int,
)
