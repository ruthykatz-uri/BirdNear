package com.yourname.birdnear.ui;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;

import androidx.exifinterface.media.ExifInterface;

import java.io.IOException;
import java.io.InputStream;

/** Small jobs with pictures. */
final class Photos {

    /** Big enough to look good on screen, small enough to not fill the phone's memory. */
    private static final int LONGEST_SIDE = 1600;

    private Photos() {
    }

    /** Reads a picture the user chose in the gallery, the right way up. */
    static Bitmap read(ContentResolver resolver, Uri uri) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        // First only the size is read, to know how much to shrink it.
        options.inJustDecodeBounds = true;
        decode(resolver, uri, options);
        options.inSampleSize = 1;
        while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > LONGEST_SIDE) {
            options.inSampleSize *= 2;
        }
        options.inJustDecodeBounds = false;
        Bitmap photo = decode(resolver, uri, options);
        if (photo == null) {
            throw new IOException("Not a picture: " + uri);
        }
        // Cameras often save a picture lying on its side, with a note that says how to turn it.
        try (InputStream in = resolver.openInputStream(uri)) {
            return turn(photo, new ExifInterface(in).getRotationDegrees());
        }
    }

    private static Bitmap decode(ContentResolver resolver, Uri uri, BitmapFactory.Options options)
            throws IOException {
        try (InputStream in = resolver.openInputStream(uri)) {
            return BitmapFactory.decodeStream(in, null, options);
        }
    }

    /** Turns a picture, and shrinks it if it is very big. */
    static Bitmap turn(Bitmap photo, int degrees) {
        Matrix matrix = new Matrix();
        float scale = Math.min(1, (float) LONGEST_SIDE / Math.max(photo.getWidth(), photo.getHeight()));
        matrix.postScale(scale, scale);
        matrix.postRotate(degrees);
        return Bitmap.createBitmap(photo, 0, 0, photo.getWidth(), photo.getHeight(), matrix, true);
    }
}
