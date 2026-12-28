package com.yourname.birdnear.ui;

import android.location.Location;

import androidx.annotation.Nullable;

import com.yourname.birdnear.ml.Guess;

import java.util.List;

/**
 * What one listening session found.
 *
 * @param guesses  up to three birds, the most likely one first. There is always at least one.
 * @param heardAt  milliseconds since 1970
 * @param location where the phone was, or null if that is not known
 */
record Detection(List<Guess> guesses, long heardAt, @Nullable Location location) {
}
