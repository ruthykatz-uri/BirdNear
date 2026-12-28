package com.yourname.birdnear.ml;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Remembers the best score of every bird while the app listens. A bird rarely sings all the time, so
 * one clear window says more than the average of all of them.
 */
public class GuessCollector {

    /** Weaker guesses than this are mostly noise, so they are not shown. */
    static final float WEAKEST = 0.1f;

    private final SpeciesList species;
    private final float[] bestScores;
    private final short[][] bestSounds;

    public GuessCollector(SpeciesList species) {
        this.species = species;
        bestScores = new float[species.size()];
        bestSounds = new short[species.size()][];
    }

    /** Adds the scores of one window of sound. */
    public void add(float[] scores, @Nullable short[] sound) {
        for (int i = 0; i < scores.length; i++) {
            if (scores[i] > bestScores[i]) {
                bestScores[i] = scores[i];
                bestSounds[i] = sound;
            }
        }
    }

    /**
     * The most likely birds, best first.
     *
     * @param weights the answer of {@link LocationFilter}, or null when the place is not known
     */
    public List<Guess> best(int count, @Nullable float[] weights) {
        List<Guess> guesses = new ArrayList<>();
        for (int i = 0; i < bestScores.length; i++) {
            float confidence = weights == null ? bestScores[i] : bestScores[i] * weights[i];
            if (confidence >= WEAKEST && species.getBird(i) != null) {
                guesses.add(new Guess(species.getBird(i), confidence, bestSounds[i]));
            }
        }
        guesses.sort(Comparator.comparing(Guess::confidence).reversed());
        return List.copyOf(guesses.subList(0, Math.min(count, guesses.size())));
    }
}
