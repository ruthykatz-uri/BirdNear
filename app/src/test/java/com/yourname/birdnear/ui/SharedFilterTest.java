package com.yourname.birdnear.ui;

import static org.junit.Assert.assertEquals;

import com.yourname.birdnear.data.remote.SharedSighting;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** What the Alerts tab shows. */
@RunWith(RobolectricTestRunner.class)
public class SharedFilterTest {

    private static final double[] TEL_AVIV = {32.08, 34.78};

    private final List<SharedSighting> all = List.of(
            sighting("mine", "me", 32.08, 34.78),
            sighting("close", "dana", 32.10, 34.80),
            sighting("haifa", "noam", 32.79, 34.99),
            sighting("no-place", "dana", null, null),
            sighting("reported", "noam", 32.08, 34.78),
            sighting("blocked", "rude", 32.08, 34.78));

    @Test
    public void alertsAreWhatOthersShared() {
        assertEquals(List.of("close", "haifa", "no-place"), alerts("me", null));
    }

    @Test
    public void nearbyKeepsOnlyCloseBirds() {
        assertEquals(List.of("close"), alerts("me", TEL_AVIV));
    }

    @Test
    public void nothingIsMineBeforeTheUserIsKnown() {
        assertEquals(List.of("mine", "close", "haifa", "no-place"), alerts(null, null));
    }

    private List<String> alerts(String myId, double[] near) {
        return SharedFilter.fromOthers(all, myId, Set.of("reported"), Set.of("rude"), near, 10)
                .stream().map(sighting -> sighting.id).collect(Collectors.toList());
    }

    private static SharedSighting sighting(String id, String userId, Double lat, Double lng) {
        SharedSighting sighting = new SharedSighting();
        sighting.id = id;
        sighting.userId = userId;
        sighting.lat = lat;
        sighting.lng = lng;
        return sighting;
    }
}
