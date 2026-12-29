package com.yourname.birdnear.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.yourname.birdnear.data.local.AlertBird;
import com.yourname.birdnear.data.local.SightingEntity;
import com.yourname.birdnear.data.local.SightingWithSpecies;
import com.yourname.birdnear.data.remote.SharedSighting;

import org.junit.Test;

import java.util.List;

public class LastSpottedTest {

    @Test
    public void theNewestPlaceWinsAndBirdsWithoutOneComeLast() {
        AlertBird hoopoe = bird("hoopoe");
        AlertBirds.moveTo(hoopoe, 32.0, 34.0, 100);
        SightingWithSpecies own = new SightingWithSpecies();
        own.sighting = new SightingEntity();
        own.sighting.speciesCode = "hoopoe";
        own.sighting.lat = 31.0;
        own.sighting.lng = 35.0;
        own.sighting.timestamp = 50;
        SharedSighting shared = new SharedSighting();
        shared.speciesCode = "hoopoe";
        shared.lat = 33.0;
        shared.lng = 35.5;
        shared.timestamp = 200;

        List<LastSpotted.Spot> spots = LastSpotted.find(
                List.of(bird("unseen"), hoopoe), List.of(own), List.of(shared));

        assertEquals(33.0, spots.get(0).lat, 0);
        assertEquals(200, spots.get(0).seenAt);
        assertNull(spots.get(1).lat);
    }

    @Test
    public void anOlderReportDoesNotMoveTheBird() {
        AlertBird bird = bird("hoopoe");
        AlertBirds.moveTo(bird, 32.0, 34.0, 100);
        AlertBirds.moveTo(bird, 10.0, 10.0, 90);
        AlertBirds.moveTo(bird, null, null, 500);

        assertEquals(32.0, bird.lat, 0);
        assertEquals(100, bird.seenAt);
    }

    private static AlertBird bird(String code) {
        AlertBird bird = new AlertBird();
        bird.speciesCode = code;
        return bird;
    }
}
