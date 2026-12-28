package com.yourname.birdnear.ui;

import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.util.Log;

import androidx.annotation.Nullable;

import java.io.File;
import java.io.IOException;

/** Plays one sound at a time. Starting a new one stops the one before it. */
class ClipPlayer {

    @Nullable
    private MediaPlayer player;

    void play(File file) {
        stop();
        MediaPlayer player = new MediaPlayer();
        this.player = player;
        try {
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA).build());
            player.setDataSource(file.getPath());
            player.prepare();
            player.start();
        } catch (IOException e) {
            Log.w("ClipPlayer", "Could not play " + file, e);
            stop();
        }
    }

    /** Stops the sound and frees the player. Call it when the screen is hidden. */
    void stop() {
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
