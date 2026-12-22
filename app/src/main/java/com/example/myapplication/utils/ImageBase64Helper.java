package com.example.myapplication.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Base64;

import androidx.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public final class ImageBase64Helper {

    private static final int MAX_DIMENSION_PX = 640;
    private static final int JPEG_QUALITY = 72;

    private ImageBase64Helper() {
    }

    @Nullable
    public static String bitmapToBase64(@Nullable Bitmap source) {
        if (source == null) return null;
        Bitmap scaled = scaleBitmapDown(source, MAX_DIMENSION_PX);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, baos);
        if (scaled != source) {
            scaled.recycle();
        }
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
    }

    @Nullable
    public static String uriToBase64(Context context, @Nullable Uri uri) {
        if (context == null || uri == null) return null;
        try (InputStream is = context.getContentResolver().openInputStream(uri)) {
            if (is == null) return null;
            Bitmap bitmap = BitmapFactory.decodeStream(is);
            if (bitmap == null) return null;
            String base64 = bitmapToBase64(bitmap);
            bitmap.recycle();
            return base64;
        } catch (Exception e) {
            return null;
        }
    }

    @Nullable
    public static Bitmap base64ToBitmap(@Nullable String base64) {
        if (TextUtils.isEmpty(base64)) return null;
        try {
            byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception e) {
            return null;
        }
    }

    private static Bitmap scaleBitmapDown(Bitmap bitmap, int maxDim) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        if (width <= maxDim && height <= maxDim) {
            return bitmap;
        }
        float ratio = Math.min((float) maxDim / width, (float) maxDim / height);
        int newWidth = Math.max(1, Math.round(width * ratio));
        int newHeight = Math.max(1, Math.round(height * ratio));
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true);
    }
}
