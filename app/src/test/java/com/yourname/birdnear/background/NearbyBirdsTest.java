package com.yourname.birdnear.background;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
public class NearbyBirdsTest {

    @Test
    public void onlyCloseBirdsAreAnnouncedOnceEachAndAtMostThree() {
        List<NearbyBirds.Report> picked = NearbyBirds.pick(List.of(
                report("hoopoe", 32.1),
                report("hoopoe", 32.11),
                report("far", 33.0),
                report("a", 32.1),
                report("b", 32.1),
                report("c", 32.1)), 32.1, 34.8, 10);

        assertEquals(3, picked.size());
        assertEquals("hoopoe", picked.get(0).speciesCode);
        assertEquals("b", picked.get(2).speciesCode);
    }

    private static NearbyBirds.Report report(String code, double lat) {
        return new NearbyBirds.Report(code, code, lat, 34.8);
    }
}
