package com.yourname.birdnear.ui;

import android.graphics.Bitmap;
import android.location.Location;

import androidx.annotation.Nullable;

import com.yourname.birdnear.ml.Guess;

import java.util.List;

/**
 * What one listening session or one photo gave.
 *
 * @param guesses  up to three birds, the most likely one first. There is always at least one.
 * @param time     when, in milliseconds since 1970
 * @param location where the phone was, or null if that is not known
 * @param photo    the picture, or null when the bird was heard
 * @param fromOnline true if the guesses came from the online AI
 */
record Detection(List<Guess> guesses, long time, @Nullable Location location,
        @Nullable Bitmap photo, boolean fromOnline) {
}
