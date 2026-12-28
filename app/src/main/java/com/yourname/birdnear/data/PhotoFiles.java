package com.yourname.birdnear.data;

import android.content.Context;
import android.graphics.Bitmap;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** The photos of saved sightings. Like the sounds, each file is named after its sighting. */
public class PhotoFiles {

    private final File folder;

    public PhotoFiles(Context context) {
        folder = new File(context.getNoBackupFilesDir(), "photos");
    }

    /** Where the photo of a sighting is. The file does not exist if there is no photo. */
    public File get(String sightingId) {
        return new File(folder, sightingId + ".jpg");
    }

    void save(String sightingId, Bitmap photo) throws IOException {
        folder.mkdirs();
        try (OutputStream out = new FileOutputStream(get(sightingId))) {
            // A new JPEG carries none of the camera's hidden notes, such as where it was taken.
            if (!photo.compress(Bitmap.CompressFormat.JPEG, 85, out)) {
                throw new IOException("Could not write the photo");
            }
        }
    }
}
