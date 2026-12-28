package com.yourname.birdnear.data;

import android.content.Context;

import com.yourname.birdnear.ml.AudioRecorder;

import java.io.File;
import java.io.IOException;

/** The sound files of saved sightings. Each file is named after the id of its sighting. */
public class SoundClips {

    private final File folder;
    private final File preview;

    public SoundClips(Context context) {
        // Android copies most files of an app to the user's cloud backup, which has room for only
        // 25 MB. Sound would fill it quickly, so it goes to the folder that is not backed up.
        folder = new File(context.getNoBackupFilesDir(), "sounds");
        preview = new File(context.getCacheDir(), "preview.wav");
    }

    /** Where the sound of a sighting is. The file does not exist if there is no sound. */
    public File get(String sightingId) {
        return new File(folder, sightingId + ".wav");
    }

    void save(String sightingId, short[] sound) throws IOException {
        folder.mkdirs();
        WavFile.write(get(sightingId), sound, AudioRecorder.SAMPLES_PER_SECOND);
    }

    /** Writes a sound that is not saved yet to a temporary file, so that it can be played. */
    public File writePreview(short[] sound) throws IOException {
        WavFile.write(preview, sound, AudioRecorder.SAMPLES_PER_SECOND);
        return preview;
    }
}
