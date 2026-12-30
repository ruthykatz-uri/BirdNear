package com.yourname.birdnear.data.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.yourname.birdnear.data.local.SpeciesEntity;

import org.junit.Test;

import java.util.Map;

public class SharedSightingsTest {

    @Test
    public void theNameOfABirdComesFromTheAppAndNotFromTheAuthor() {
        SpeciesEntity hoopoe = new SpeciesEntity();
        hoopoe.speciesCode = "hoopoe";
        hoopoe.scientificName = "Upupa epops";
        hoopoe.nameEn = "Eurasian Hoopoe";
        SharedSighting post = new SharedSighting();
        post.speciesCode = "hoopoe";
        post.nameEn = post.nameHe = post.scientificName = "Something rude";

        assertTrue(SharedSightings.useOwnNames(post, Map.of("hoopoe", hoopoe)));
        assertEquals("Eurasian Hoopoe", post.name("en"));
        assertEquals("Eurasian Hoopoe", post.name("he"));

        post.speciesCode = "madeup";
        assertFalse(SharedSightings.useOwnNames(post, Map.of("hoopoe", hoopoe)));
    }
}
