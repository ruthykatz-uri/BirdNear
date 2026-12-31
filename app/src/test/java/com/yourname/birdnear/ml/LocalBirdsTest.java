package com.yourname.birdnear.ml;

import static org.junit.Assert.assertEquals;

import androidx.test.core.app.ApplicationProvider;

import com.yourname.birdnear.data.local.SpeciesEntity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.IOException;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
public class LocalBirdsTest {

    @Test
    public void theMostCommonBirdsComeFirstWithoutRareOnesAndDisturbedOnes() throws IOException {
        SpeciesList species = new SpeciesList(ApplicationProvider.getApplicationContext());
        float[] chances = new float[species.size()];
        chances[line(species, "hoopoe")] = 0.5f;
        chances[line(species, "houspa")] = 0.9f;
        chances[line(species, "eurrob1")] = 0.05f; // Too seldom here.
        chances[line(species, "perfal")] = 0.8f; // People disturb its nests.

        List<String> codes = LocalBirds.pick(species, chances).stream()
                .map((SpeciesEntity bird) -> bird.speciesCode).toList();
        assertEquals(List.of("houspa", "hoopoe"), codes);
    }

    private static int line(SpeciesList species, String code) {
        for (int i = 0; i < species.size(); i++) {
            if (species.getBird(i) != null && species.getBird(i).speciesCode.equals(code)) {
                return i;
            }
        }
        throw new AssertionError("No such bird: " + code);
    }
}
