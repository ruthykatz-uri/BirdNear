package com.yourname.birdnear.data.game;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.yourname.birdnear.data.remote.SharedSighting;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@RunWith(RobolectricTestRunner.class)
public class ExploreTest {

    private static final long NOW = 1_800_000_000_000L;
    private static final long DAY = 24L * 60 * 60 * 1000;
    private static final double[] HERE = {32.1, 34.8};

    @Test
    public void newKindsComeFirstAndThenTheClosest() {
        List<Explore.Nearby> birds = find(Set.of("known"), bird("known", 32.1, NOW),
                bird("far", 32.2, NOW), bird("close", 32.11, NOW));
        assertEquals(List.of("close", "far", "known"), codes(birds));
        assertTrue(birds.get(0).isNew());
        assertFalse(birds.get(2).isNew());
        assertEquals(1.1, birds.get(0).km(), 0.1);
    }

    @Test
    public void everyKindIsThereOnceWithItsNewestPlace() {
        List<Explore.Nearby> birds = find(Set.of(), bird("tit", 32.1, NOW - DAY),
                bird("tit", 32.2, NOW), bird("tit", 32.3, NOW - 2 * DAY));
        assertEquals(1, birds.size());
        assertEquals(32.2, birds.get(0).sighting().lat, 0);
    }

    @Test
    public void oldAndHiddenBirdsAndBirdsWithoutAPlaceAreLeftOut() {
        SharedSighting hidden = bird("hidden", 32.1, NOW);
        hidden.hidden = true;
        SharedSighting nowhere = bird("nowhere", 32.1, NOW);
        nowhere.lat = null;
        assertTrue(find(Set.of(), hidden, nowhere, bird("old", 32.1, NOW - 8 * DAY)).isEmpty());
    }

    /** A game must not send people to birds that suffer from visitors. */
    @Test
    public void birdsThatPeopleDisturbAreNeverOnTheMap() {
        assertTrue(find(Set.of(), bird("eueowl1", 32.1, NOW)).isEmpty());
    }

    @Test
    public void aLongListIsCut() {
        List<SharedSighting> many = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            many.add(bird("bird" + i, 32.1, NOW));
        }
        assertEquals(Explore.MOST, Explore.find(many, Set.of(), HERE, NOW).size());
    }

    @Test
    public void aPinStaysInsideItsSquare() {
        for (String code : List.of("hoopoe", "gretit1", "houspa", "eurbla", "a", "zzzzzz9")) {
            double[] place = Explore.pinPlace(bird(code, 32.1, NOW));
            assertEquals(32.1, place[0], 0.0031);
            assertEquals(34.8, place[1], 0.0031);
            assertArrayEquals(place, Explore.pinPlace(bird(code, 32.1, NOW)), 0);
        }
    }

    private static List<Explore.Nearby> find(Set<String> mine, SharedSighting... others) {
        return Explore.find(List.of(others), mine, HERE, NOW);
    }

    private static List<String> codes(List<Explore.Nearby> birds) {
        return birds.stream().map(bird -> bird.sighting().speciesCode).toList();
    }

    private static SharedSighting bird(String code, double lat, long time) {
        SharedSighting sighting = new SharedSighting();
        sighting.speciesCode = code;
        sighting.lat = lat;
        sighting.lng = 34.8;
        sighting.timestamp = time;
        return sighting;
    }
}
