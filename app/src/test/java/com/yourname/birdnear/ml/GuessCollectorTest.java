package com.yourname.birdnear.ml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.IOException;
import java.util.List;

/** Tests how scores become guesses, with made-up scores and the real list of birds. */
@RunWith(RobolectricTestRunner.class)
public class GuessCollectorTest {

    private final short[] firstSound = {1};
    private final short[] secondSound = {2};

    private SpeciesList species;
    private GuessCollector collector;

    @Before
    public void readSpecies() throws IOException {
        species = new SpeciesList(ApplicationProvider.getApplicationContext());
        collector = new GuessCollector(species);
    }

    @Test
    public void theListHasOneLineForEveryScoreOfTheModel() {
        assertEquals(6522, species.size());
        assertEquals("דוכיפת", species.getBird(line("hoopoe")).nameHe);
        assertEquals("צוצלת", species.getBird(line("laudov1")).nameHe);
        assertNull(species.getBird(line("grycro1")).nameHe);
    }

    @Test
    public void theBestWindowOfEachBirdCounts() {
        collector.add(scores("hoopoe", 0.9f, "eurrob1", 0.2f), firstSound);
        collector.add(scores("hoopoe", 0.3f, "eurrob1", 0.6f), secondSound);

        List<Guess> guesses = collector.best(3, null);

        assertEquals("hoopoe", guesses.get(0).species().speciesCode);
        assertEquals(0.9f, guesses.get(0).confidence(), 0);
        assertSame(firstSound, guesses.get(0).sound());
        assertEquals("eurrob1", guesses.get(1).species().speciesCode);
        assertSame(secondSound, guesses.get(1).sound());
    }

    @Test
    public void onlyTheAskedNumberOfGuessesIsReturned() {
        collector.add(scores("hoopoe", 0.9f, "eurrob1", 0.2f, "comcra", 0.3f), firstSound);

        assertEquals(2, collector.best(2, null).size());
    }

    @Test
    public void weakGuessesAndOtherSoundsAreLeftOut() {
        float[] scores = scores("hoopoe", 0.05f);
        for (int i = 0; i < scores.length; i++) {
            if (species.getBird(i) == null) {
                scores[i] = 1; // People, dogs, engines...
            }
        }
        collector.add(scores, firstSound);

        assertTrue(collector.best(3, null).isEmpty());
    }

    @Test
    public void birdsThatDoNotLiveHereAreRuledOut() {
        collector.add(scores("bkcchi", 0.9f, "hoopoe", 0.6f), firstSound);

        List<Guess> guesses = collector.best(3, scores("hoopoe", 1f)); // 0 for the chickadee

        assertEquals(1, guesses.size());
        assertEquals("hoopoe", guesses.get(0).species().speciesCode);
    }

    /** For example scores("hoopoe", 0.9f): 0.9 for the hoopoe and 0 for all the rest. */
    private float[] scores(Object... codesAndScores) {
        float[] scores = new float[species.size()];
        for (int i = 0; i < codesAndScores.length; i += 2) {
            scores[line((String) codesAndScores[i])] = (Float) codesAndScores[i + 1];
        }
        return scores;
    }

    private int line(String speciesCode) {
        for (int i = 0; i < species.size(); i++) {
            if (species.getBird(i) != null && species.getBird(i).speciesCode.equals(speciesCode)) {
                return i;
            }
        }
        throw new AssertionError("No such bird: " + speciesCode);
    }
}
