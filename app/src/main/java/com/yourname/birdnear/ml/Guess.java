package com.yourname.birdnear.ml;

import androidx.annotation.Nullable;

import com.yourname.birdnear.data.local.SpeciesEntity;

/**
 * One possible answer to "which bird is that?".
 *
 * @param species    the bird
 * @param confidence how sure the model is, from 0 to 1
 * @param sound      the 3 seconds in which this bird was heard best, or null for a photo
 */
public record Guess(SpeciesEntity species, float confidence, @Nullable short[] sound) {
}
