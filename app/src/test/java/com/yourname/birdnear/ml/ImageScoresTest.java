package com.yourname.birdnear.ml;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.List;

/** Tests how the answers of the photo model become scores. */
public class ImageScoresTest {

    @Test
    public void answersAboutOneSpeciesAreAddedAndUnknownOnesAreDropped() {
        // Answers 0 and 2 are both about the bird on line 1. Answer 1 is about no bird in the list.
        byte[] output = {(byte) 128, (byte) 200, (byte) 64};

        float[] scores = ImageClassifier.scoresBySpecies(output, List.of(1, -1, 1), 3);

        assertEquals(0, scores[0], 0);
        assertEquals(0.75f, scores[1], 0);
        assertEquals(0, scores[2], 0);
    }
}
