package com.yourname.birdnear.ui;

import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.util.Log;

import androidx.annotation.Nullable;

import com.yourname.birdnear.background.ListeningService;

import java.io.File;
import java.io.IOException;

/** Plays one sound at a time. Starting a new one stops the one before it. */
class ClipPlayer {

    @Nullable
    private MediaPlayer player;

    void play(File file) {
        play(file.getPath());
    }

    /** Plays a sound file, or a sound on the internet. */
    void play(String pathOrAddress) {
        play(pathOrAddress, () -> { });
    }

    /** The same, and {@code failed} runs if the sound cannot be played. */
    void play(String pathOrAddress, Runnable onFailure) {
        stop();
        MediaPlayer player = new MediaPlayer();
        this.player = player;
        try {
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA).build());
            player.setDataSource(pathOrAddress);
            // "Async" prepares in the background, so the screen does not freeze on a slow network.
            player.setOnPreparedListener(MediaPlayer::start);
            player.setOnCompletionListener(done -> ListeningService.setSoundPlaying(false));
            player.setOnErrorListener((failed, what, extra) -> {
                ListeningService.setSoundPlaying(false);
                onFailure.run();
                return true;
            });
            ListeningService.setSoundPlaying(true);
            player.prepareAsync();
        } catch (IOException e) {
            Log.w("ClipPlayer", "Could not play " + pathOrAddress, e);
            stop();
            onFailure.run();
        }
    }

    /** Stops the sound and frees the player. Call it when the screen is hidden. */
    void stop() {
        if (player != null) {
            player.release();
            player = null;
            ListeningService.setSoundPlaying(false);
        }
    }
}
