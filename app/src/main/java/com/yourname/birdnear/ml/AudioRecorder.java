package com.yourname.birdnear.ml;

import android.Manifest;
import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import androidx.annotation.RequiresPermission;

import java.io.IOException;

/**
 * Records from the microphone and cuts the sound into pieces of 3 seconds, the length BirdNET wants.
 *
 * <p>Sound is a long row of numbers that say how far the microphone moved. There are 48,000 of them
 * every second, and each one is a "short", a whole number between -32,768 and 32,767.
 */
public class AudioRecorder {

    public static final int SAMPLES_PER_SECOND = 48_000;
    public static final int WINDOW_LENGTH = 3 * SAMPLES_PER_SECOND;

    /** The microphone is read 20 times a second, so the wave on screen moves smoothly. */
    private static final int CHUNK_LENGTH = SAMPLES_PER_SECOND / 20;

    /** Whoever uses the recorder writes these methods, to say what to do with the sound. */
    public interface Listener {
        /** How loud it is right now, from 0 to 1. */
        void onLevel(float level);

        /** Another 3 seconds are ready. */
        void onWindow(short[] sound);
    }

    // "volatile" because one thread records while another one calls stop(). Without it, the recording
    // thread might never notice the change.
    private volatile boolean stopped;

    /** Makes {@link #record} return soon. */
    public void stop() {
        stopped = true;
    }

    /**
     * Records until {@link #stop} is called, or until enough windows were recorded. It does not return
     * before that, so call it on a background thread.
     */
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    public void record(Context context, int maxWindows, Listener listener) throws IOException {
        int smallestBuffer = AudioRecord.getMinBufferSize(SAMPLES_PER_SECOND,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        // The buffer holds sound we did not read yet. One second (2 bytes a number) is plenty.
        int buffer = Math.max(smallestBuffer, 2 * SAMPLES_PER_SECOND);
        AudioRecord microphone = new AudioRecord(bestSource(context), SAMPLES_PER_SECOND,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, buffer);
        // "finally" runs whatever happens, so the microphone is always handed back.
        try {
            if (microphone.getState() != AudioRecord.STATE_INITIALIZED) {
                throw new IOException("The microphone is not available");
            }
            microphone.startRecording();
            for (int i = 0; i < maxWindows && !stopped; i++) {
                recordWindow(microphone, listener);
            }
        } finally {
            microphone.release();
        }
    }

    private void recordWindow(AudioRecord microphone, Listener listener) throws IOException {
        short[] window = new short[WINDOW_LENGTH];
        int filled = 0;
        while (filled < WINDOW_LENGTH) {
            if (stopped) {
                return; // Less than 3 seconds is too short to identify.
            }
            int wanted = Math.min(CHUNK_LENGTH, WINDOW_LENGTH - filled);
            int count = microphone.read(window, filled, wanted);
            if (count <= 0) {
                throw new IOException("The microphone stopped, error " + count);
            }
            listener.onLevel(level(window, filled, count));
            filled += count;
        }
        listener.onWindow(window);
    }

    /** Most phones clean up speech and remove birds with the noise. "Unprocessed" turns that off. */
    private static int bestSource(Context context) {
        AudioManager audio = context.getSystemService(AudioManager.class);
        boolean unprocessed = Boolean.parseBoolean(
                audio.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED));
        return unprocessed ? MediaRecorder.AudioSource.UNPROCESSED
                : MediaRecorder.AudioSource.VOICE_RECOGNITION;
    }

    /**
     * Turns a piece of sound into its loudness. Ears notice loudness in steps of ten, called decibels:
     * 0 is the loudest a phone can record, and -60 is close to silence.
     */
    static float level(short[] sound, int start, int count) {
        double sum = 0;
        for (int i = start; i < start + count; i++) {
            sum += (double) sound[i] * sound[i];
        }
        double average = Math.sqrt(sum / count) / Short.MAX_VALUE;
        double decibels = 20 * Math.log10(Math.max(average, 0.000_001));
        return (float) Math.min(1, Math.max(0, 1 + decibels / 60));
    }
}
