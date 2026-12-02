package ai.qazsmartvision.quickstart;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Build;
import androidx.exifinterface.media.ExifInterface;
import ai.qazsmartvision.facesdk.Face;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/** Image helpers that are not part of the SDK. */
final class Images {
    private Images() {}

    /**
     * Decodes a photo as an upright software bitmap, at most maxEdge pixels on its longest
     * side. The SDK expects upright images, so EXIF rotation is applied.
     */
    static Bitmap decode(Context context, Uri uri, int maxEdge) throws IOException {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.Source source = ImageDecoder.createSource(context.getContentResolver(), uri);
            return ImageDecoder.decodeBitmap(source, (decoder, info, unused) -> {
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                int width = info.getSize().getWidth();
                int height = info.getSize().getHeight();
                int edge = Math.max(width, height);
                if (edge > maxEdge) {
                    float scale = (float) maxEdge / edge;
                    decoder.setTargetSize(Math.max(1, Math.round(width * scale)),
                            Math.max(1, Math.round(height * scale)));
                }
            });
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(input, null, options);
        }
        int edge = Math.max(options.outWidth, options.outHeight);
        if (edge <= 0) throw new IOException("Image dimensions are unavailable.");
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (edge / options.inSampleSize > maxEdge) options.inSampleSize *= 2;
        Bitmap image;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            image = BitmapFactory.decodeStream(input, null, options);
        }
        if (image == null) throw new IOException("Image could not be decoded.");
        return rotateByExif(context, uri, image);
    }

    private static Bitmap rotateByExif(Context context, Uri uri, Bitmap image) {
        int orientation;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) return image;
            orientation = new ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (IOException error) {
            return image;
        }
        Matrix transform = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: transform.setScale(-1, 1); break;
            case ExifInterface.ORIENTATION_ROTATE_180: transform.setRotate(180); break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL: transform.setScale(1, -1); break;
            case ExifInterface.ORIENTATION_TRANSPOSE: transform.setRotate(90); transform.postScale(-1, 1); break;
            case ExifInterface.ORIENTATION_ROTATE_90: transform.setRotate(90); break;
            case ExifInterface.ORIENTATION_TRANSVERSE: transform.setRotate(-90); transform.postScale(-1, 1); break;
            case ExifInterface.ORIENTATION_ROTATE_270: transform.setRotate(-90); break;
            default: return image;
        }
        Bitmap upright = Bitmap.createBitmap(image, 0, 0, image.getWidth(), image.getHeight(), transform, true);
        if (upright != image) image.recycle();
        return upright;
    }

    /** Returns a square crop around the face, scaled to size x size, for display. */
    static Bitmap cropFace(Bitmap photo, Face face, int size) {
        android.graphics.RectF box = face.bounds();
        int side = Math.min(Math.round(Math.max(box.width(), box.height()) * 1.4f),
                Math.min(photo.getWidth(), photo.getHeight()));
        int left = Math.max(0, Math.min(Math.round(box.centerX() - side / 2f), photo.getWidth() - side));
        int top = Math.max(0, Math.min(Math.round(box.centerY() - side / 2f), photo.getHeight() - side));
        Bitmap crop = Bitmap.createBitmap(photo, left, top, side, side);
        Bitmap scaled = Bitmap.createScaledBitmap(crop, size, size, true);
        if (scaled != crop) crop.recycle();
        return scaled;
    }

    /** Returns a copy of the photo with a box around each detected face. */
    static Bitmap withFaceBoxes(Bitmap photo, List<Face> faces) {
        Bitmap copy = photo.copy(Bitmap.Config.ARGB_8888, true);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(3f, Math.max(photo.getWidth(), photo.getHeight()) / 150f));
        paint.setColor(Color.rgb(47, 116, 224));
        Canvas canvas = new Canvas(copy);
        for (Face face : faces) canvas.drawRect(face.bounds(), paint);
        return copy;
    }
}
