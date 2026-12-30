package com.yourname.birdnear.background;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.yourname.birdnear.data.local.SightingEntity;
import com.yourname.birdnear.data.remote.SharedSighting;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** The exact place of a sighting must never leave the phone. */
@RunWith(RobolectricTestRunner.class)
public class ShareWorkerTest {

    /** The server refuses a post with a name from somebody who never signed in, also an empty one. */
    @Test
    public void onlyTheFirstNameIsSharedAndAnEmptyOneIsNone() {
        assertEquals("Dana", ShareWorker.shorten("Dana Levi"));
        assertNull(ShareWorker.shorten(null));
        assertNull(ShareWorker.shorten(""));
        assertNull(ShareWorker.shorten("  "));
    }

    @Test
    public void thePlaceOfAPostIsRoundedToAKilometre() {
        SharedSighting post = ShareWorker.toPost(sighting("hoopoe"), null);

        assertEquals(32.09, post.lat, 0);
        assertEquals(34.78, post.lng, 0);
        assertEquals(5, post.geohash.length());
    }

    @Test
    public void thePlaceOfARareBirdIsRoundedToTenKilometres() {
        SharedSighting post = ShareWorker.toPost(sighting("eueowl1"), null);

        assertEquals(32.1, post.lat, 0);
        assertEquals(34.8, post.lng, 0);
    }

    @Test
    public void aBirdWithoutAPlaceIsPostedWithoutOne() {
        SightingEntity sighting = sighting("hoopoe");
        sighting.lat = null;

        SharedSighting post = ShareWorker.toPost(sighting, null);

        assertNull(post.lat);
        assertNull(post.lng);
        assertNull(post.geohash);
    }

    private static SightingEntity sighting(String code) {
        SightingEntity sighting = new SightingEntity();
        sighting.id = "s1";
        sighting.speciesCode = code;
        sighting.scientificName = "Avis";
        sighting.lat = 32.0853;
        sighting.lng = 34.7818;
        return sighting;
    }
}
