package com.yourname.birdnear.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.util.Base64;

import com.yourname.birdnear.data.SoundClips;
import com.yourname.birdnear.data.local.SpeciesEntity;
import com.yourname.birdnear.data.remote.OnlineFunctions;
import com.yourname.birdnear.ml.Guess;
import com.yourname.birdnear.ml.SpeciesList;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

/** Sends the sound or photo of a result to the online AI, and reads its answer. */
final class OnlineIdentifier {

    private static final int PHOTO_SIDE = 768;

    private OnlineIdentifier() {
    }

    /** Waits for the internet, so call it on a background thread. */
    static List<Guess> identify(Context context, Detection detection)
            throws IOException, ExecutionException, InterruptedException {
        byte[] file;
        String kind;
        short[] sound = detection.guesses().get(0).sound();
        if (detection.photo() != null) {
            kind = "image";
            file = shrink(detection.photo());
        } else {
            kind = "audio";
            file = Files.readAllBytes(new SoundClips(context).writePreview(sound).toPath());
        }

        List<OnlineFunctions.OnlineGuess> answer =
                OnlineFunctions.identify(kind, Base64.encodeToString(file, Base64.NO_WRAP));
        SpeciesList species = new SpeciesList(context);
        List<Guess> guesses = new ArrayList<>();
        for (OnlineFunctions.OnlineGuess guess : answer) {
            // Only birds the app knows are shown, so that each one has its names and page.
            for (int i = 0; i < species.size(); i++) {
                SpeciesEntity bird = species.getBird(i);
                if (bird != null && bird.scientificName.equalsIgnoreCase(guess.scientificName)) {
                    guesses.add(new Guess(bird, guess.confidence, sound));
                    break;
                }
            }
        }
        return guesses;
    }

    private static byte[] shrink(Bitmap photo) {
        float scale = Math.min(1,
                (float) PHOTO_SIDE / Math.max(photo.getWidth(), photo.getHeight()));
        Bitmap small = Bitmap.createScaledBitmap(photo, Math.round(photo.getWidth() * scale),
                Math.round(photo.getHeight() * scale), true);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        small.compress(Bitmap.CompressFormat.JPEG, 85, bytes);
        return bytes.toByteArray();
    }
}
