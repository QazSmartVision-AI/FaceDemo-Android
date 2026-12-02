package ai.qazsmartvision.facedemo;

/** Face attribute estimates displayed by Face Demo Pro. */
final class AttributeInfo {
    final float yaw;
    final float pitch;
    final float roll;

    final float ageYears;
    final boolean female;

    final boolean mask;
    final int eyewearLabel;
    final boolean leftEyeOpen;
    final boolean rightEyeOpen;
    final int emotionLabel;

    AttributeInfo(float yaw, float pitch, float roll, float ageYears, boolean female,
            boolean mask, int eyewearLabel, boolean leftEyeOpen, boolean rightEyeOpen,
            int emotionLabel) {
        this.yaw = yaw;
        this.pitch = pitch;
        this.roll = roll;
        this.ageYears = ageYears;
        this.female = female;
        this.mask = mask;
        this.eyewearLabel = eyewearLabel;
        this.leftEyeOpen = leftEyeOpen;
        this.rightEyeOpen = rightEyeOpen;
        this.emotionLabel = emotionLabel;
    }
}
