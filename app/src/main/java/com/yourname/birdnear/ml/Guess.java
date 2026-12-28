package com.yourname.birdnear.ml;

import com.yourname.birdnear.data.local.SpeciesEntity;

/**
 * One possible answer to "which bird is that?".
 *
 * @param species    the bird
 * @param confidence how sure the model is, from 0 to 1
 * @param sound      the 3 seconds in which this bird was heard best
 */
public record Guess(SpeciesEntity species, float confidence, short[] sound) {
}
