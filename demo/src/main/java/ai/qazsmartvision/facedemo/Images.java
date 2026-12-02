package ai.qazsmartvision.facedemo;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Build;
import androidx.exifinterface.media.ExifInterface;
import java.io.IOException;
import java.io.InputStream;

final class Images {
    private Images() {}

    /** Decodes an upright software bitmap no larger than maxEdge on its longest side. */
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
        return applyExif(context, uri, image);
    }

    private static Bitmap applyExif(Context context, Uri uri, Bitmap image) {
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

    /** Returns a square crop around the face, with margin, scaled to size x size. */
    static Bitmap cropFace(Bitmap image, RectF face, int size) {
        float side = Math.max(face.width(), face.height()) * 1.6f;
        float cx = face.centerX();
        float cy = face.centerY();
        int left = Math.round(cx - side / 2);
        int top = Math.round(cy - side / 2);
        int edge = Math.round(side);
        // Keep the square inside the image.
        edge = Math.min(edge, Math.min(image.getWidth(), image.getHeight()));
        left = Math.max(0, Math.min(left, image.getWidth() - edge));
        top = Math.max(0, Math.min(top, image.getHeight() - edge));
        Bitmap crop = Bitmap.createBitmap(image, left, top, edge, edge);
        Bitmap scaled = Bitmap.createScaledBitmap(crop, size, size, true);
        if (crop != image && scaled != crop) crop.recycle();
        // The caller recycles the input after analysis. Android may return it for a full crop.
        return scaled == image ? image.copy(Bitmap.Config.ARGB_8888, false) : scaled;
    }

    /** Scales the bitmap down so its longest edge is at most maxEdge. */
    static Bitmap limit(Bitmap image, int maxEdge) {
        int edge = Math.max(image.getWidth(), image.getHeight());
        if (edge <= maxEdge) return image;
        float scale = (float) maxEdge / edge;
        Bitmap scaled = Bitmap.createScaledBitmap(image,
                Math.max(1, Math.round(image.getWidth() * scale)),
                Math.max(1, Math.round(image.getHeight() * scale)), true);
        if (scaled != image) image.recycle();
        return scaled;
    }
}
