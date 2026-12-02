package ai.qazsmartvision.facedemo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Draws face boxes, with optional labels, from an analysis frame over a FILL_CENTER preview. */
public final class FaceBoxView extends View {
    /** One face box. label may be null. */
    static final class Box {
        final RectF bounds;
        final int color;
        final String label;

        Box(RectF bounds, int color, @Nullable String label) {
            this.bounds = bounds;
            this.color = color;
            this.label = label;
        }
    }

    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int defaultColor;
    private final float density;
    private List<Box> boxes = Collections.emptyList();
    private int imageWidth;
    private int imageHeight;
    private boolean mirrored;

    public FaceBoxView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(3 * density);
        text.setColor(Color.WHITE);
        text.setTextSize(16 * density);
        text.setFakeBoldText(true);
        defaultColor = ContextCompat.getColor(context, R.color.brand_accent);
    }

    /** Unlabelled boxes in the brand accent color. */
    void show(List<RectF> faces, int imageWidth, int imageHeight, boolean mirrored) {
        List<Box> plain = new ArrayList<>(faces.size());
        for (RectF face : faces) plain.add(new Box(face, defaultColor, null));
        showBoxes(plain, imageWidth, imageHeight, mirrored);
    }

    /** Boxes are in the upright, unmirrored frame; mirrored flips them to match the preview. */
    void showBoxes(List<Box> boxes, int imageWidth, int imageHeight, boolean mirrored) {
        this.boxes = boxes;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        this.mirrored = mirrored;
        invalidate();
    }

    void clear() {
        boxes = Collections.emptyList();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (imageWidth == 0 || imageHeight == 0) return;
        float scale = Math.max(getWidth() / (float) imageWidth, getHeight() / (float) imageHeight);
        float dx = (getWidth() - imageWidth * scale) / 2f;
        float dy = (getHeight() - imageHeight * scale) / 2f;
        float radius = 12 * density;
        float pad = 8 * density;
        for (Box box : boxes) {
            float left = box.bounds.left * scale + dx;
            float right = box.bounds.right * scale + dx;
            if (mirrored) {
                float flipped = getWidth() - right;
                right = getWidth() - left;
                left = flipped;
            }
            float top = box.bounds.top * scale + dy;
            float bottom = box.bounds.bottom * scale + dy;
            stroke.setColor(box.color);
            canvas.drawRoundRect(left, top, right, bottom, radius, radius, stroke);
            if (box.label == null) continue;

            // Label chip above the box (below it if there is no room).
            float textWidth = text.measureText(box.label);
            float chipHeight = text.getTextSize() + 2 * pad;
            float chipTop = top - chipHeight - 6 * density;
            if (chipTop < 0) chipTop = bottom + 6 * density;
            float chipLeft = Math.max(0, Math.min(left, getWidth() - textWidth - 2 * pad));
            fill.setColor(box.color);
            canvas.drawRoundRect(chipLeft, chipTop, chipLeft + textWidth + 2 * pad,
                    chipTop + chipHeight, chipHeight / 2, chipHeight / 2, fill);
            canvas.drawText(box.label, chipLeft + pad,
                    chipTop + pad + text.getTextSize() - text.descent() / 2, text);
        }
    }
}
