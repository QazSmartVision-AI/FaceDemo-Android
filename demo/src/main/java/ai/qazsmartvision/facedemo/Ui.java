package ai.qazsmartvision.facedemo;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import ai.qazsmartvision.facesdk.LivenessResult;
import java.util.Locale;

/** Small shared UI helpers. */
final class Ui {
    private Ui() {}

    /** Shows "Live 0.95" or "Spoof 0.31" in green or red on a pill-shaped label. */
    static void showLiveness(TextView label, LivenessResult liveness) {
        Context context = label.getContext();
        boolean live = liveness.score >= Config.LIVENESS_THRESHOLD;
        label.setText(context.getString(live ? R.string.liveness_live : R.string.liveness_spoof,
                liveness.score));
        label.setCompoundDrawablesRelativeWithIntrinsicBounds(
                live ? R.drawable.ic_verified : R.drawable.ic_error, 0, 0, 0);
        int color = ContextCompat.getColor(context, live ? R.color.live : R.color.spoof);
        int container = ContextCompat.getColor(context,
                live ? R.color.live_container : R.color.spoof_container);
        label.setTextColor(color);
        label.setCompoundDrawableTintList(ColorStateList.valueOf(color));
        label.setBackgroundTintList(ColorStateList.valueOf(container));
    }

    /** "Y +6°  P −8°  R +12°" (yaw, pitch, roll) for a face's head pose. */
    static String formatPose(float yaw, float pitch, float roll) {
        return String.format(Locale.US, "Y %+d°  P %+d°  R %+d°",
                        Math.round(yaw), Math.round(pitch), Math.round(roll))
                .replace('-', '−');
    }

    /** A short description, e.g. "Facing the camera" or "Turned right, looking up". */
    static String describePose(float yaw, float pitch, float roll) {
        StringBuilder text = new StringBuilder();
        if (Math.abs(yaw) >= 15) text.append(yaw > 0 ? "Turned right" : "Turned left");
        if (Math.abs(pitch) >= 15) {
            if (text.length() > 0) text.append(", ");
            text.append(text.length() > 0 ? (pitch > 0 ? "looking up" : "looking down")
                    : (pitch > 0 ? "Looking up" : "Looking down"));
        }
        if (Math.abs(roll) >= 15) {
            if (text.length() > 0) text.append(", ");
            text.append(text.length() > 0 ? "head tilted" : "Head tilted");
        }
        return text.length() == 0 ? "Facing the camera" : text.toString();
    }

    /** Fills an attribute container (card_attributes / live panel), or hides it in Face Demo. */
    static void showAttributes(View container, AttributeInfo a) {
        showAttributes(container, a, false);
    }

    /**
     * @param mirrored whether the image is shown mirrored (front camera preview), so left/right
     *     and the signs of yaw and roll match what the user sees.
     */
    static void showAttributes(View container, AttributeInfo a, boolean mirrored) {
        if (a == null) {
            container.setVisibility(View.GONE);
            return;
        }
        container.setVisibility(View.VISIBLE);
        Context context = container.getContext();
        boolean leftEyeOpen = mirrored ? a.rightEyeOpen : a.leftEyeOpen;
        boolean rightEyeOpen = mirrored ? a.leftEyeOpen : a.rightEyeOpen;
        float yaw = mirrored ? -a.yaw : a.yaw;
        float roll = mirrored ? -a.roll : a.roll;

        int eyes;
        if (leftEyeOpen && rightEyeOpen) eyes = R.string.eyes_open;
        else if (!leftEyeOpen && !rightEyeOpen) eyes = R.string.eyes_closed;
        else eyes = leftEyeOpen ? R.string.eyes_right_closed : R.string.eyes_left_closed;

        setAttribute(container, R.id.attr_age, R.string.attr_age,
                String.format(Locale.getDefault(), "%d", Math.round(a.ageYears)));
        setAttribute(container, R.id.attr_gender, R.string.attr_gender,
                context.getString(a.female ? R.string.gender_female : R.string.gender_male));
        setAttribute(container, R.id.attr_expression, R.string.attr_expression,
                context.getString(a.emotionLabel));
        setAttribute(container, R.id.attr_mask, R.string.attr_mask,
                context.getString(a.mask ? R.string.mask_present : R.string.mask_absent));
        setAttribute(container, R.id.attr_eyewear, R.string.attr_eyewear,
                context.getString(a.eyewearLabel));
        setAttribute(container, R.id.attr_eyes, R.string.attr_eyes, context.getString(eyes));
        setAttribute(container, R.id.attr_pose, R.string.attr_head_pose,
                describePose(yaw, a.pitch, roll));
        ((TextView) container.findViewById(R.id.attr_pose_angles))
                .setText(formatPose(yaw, a.pitch, roll));
    }

    private static void setAttribute(View container, int id, int label, CharSequence value) {
        View item = container.findViewById(id);
        ((TextView) item.findViewById(R.id.attribute_label)).setText(label);
        ((TextView) item.findViewById(R.id.attribute_value)).setText(value);
    }
}
