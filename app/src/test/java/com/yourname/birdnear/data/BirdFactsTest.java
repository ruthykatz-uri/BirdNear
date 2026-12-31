package com.yourname.birdnear.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.yourname.birdnear.R;
import com.yourname.birdnear.data.BirdFacts.Kind;
import com.yourname.birdnear.data.BirdFacts.Travel;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@RunWith(RobolectricTestRunner.class)
public class BirdFactsTest {

    private static final double[] TEL_AVIV = {32.08, 34.78};
    private static final double[] NEW_YORK = {40.71, -74.01};

    private final Context context = ApplicationProvider.getApplicationContext();

    @Test
    public void knowsHuntersFromOtherBirds() throws IOException {
        for (String code : List.of("goleag", "perfal", "brnowl", "osprey", "eurgri1")) {
            assertEquals(code, Kind.BIRD_OF_PREY, BirdFacts.find(context, code, null).kind());
            assertTrue(BirdFacts.isBirdOfPrey(context, code));
        }
        assertEquals(Kind.HUNTER, BirdFacts.find(context, "norshr4", null).kind());
        assertEquals(Kind.OTHER, BirdFacts.find(context, "houspa", null).kind());
        assertFalse(BirdFacts.isBirdOfPrey(context, "hoopoe"));
        assertNull(BirdFacts.find(context, "madeup", null));
    }

    @Test
    public void storksFlyBetweenEuropeAndEastAfrica() throws IOException {
        BirdFacts stork = BirdFacts.find(context, "whisto1", TEL_AVIV);
        String[] regions = context.getResources().getStringArray(R.array.regions);
        assertEquals(Travel.MOST, stork.travel());
        assertEquals("Eastern Europe", regions[stork.north().region()]);
        assertEquals("East Africa", regions[stork.south().region()]);
        // They are there from May to August, and in Africa from October to February.
        assertEquals(7, stork.north().month());
        assertEquals(1, stork.south().month());
        assertEquals(1, stork.direction(4));
        assertEquals(-1, stork.direction(9));
        assertEquals(0, stork.direction(1));
    }

    @Test
    public void theRouteFitsThePlaceOfTheUser() throws IOException {
        assertTrue(BirdFacts.find(context, "barswa", TEL_AVIV).north().lng() > 0);
        assertTrue(BirdFacts.find(context, "barswa", NEW_YORK).north().lng() < -60);
    }

    @Test
    public void whatIsNotKnownIsNotShown() throws IOException {
        BirdFacts hoopoe = BirdFacts.find(context, "hoopoe", TEL_AVIV);
        assertEquals(Travel.MOST, hoopoe.travel());
        assertEquals(List.of(), hoopoe.route());
        assertNull(hoopoe.in(1));
        // AVONET says that they stay, which is wrong. The app must not repeat it.
        assertEquals(Travel.UNKNOWN, BirdFacts.find(context, "rufhum", null).travel());
        assertEquals(Travel.STAYS, BirdFacts.find(context, "houspa", null).travel());
    }

    /** The list "30:" ends with a month that is not known, and 170 is close to -180. */
    @Test
    public void readsGapsAndTheEdgeOfTheMap() {
        String routes = "x|0:?|150:1,170,3;;;;;;9,175,4;;;;;";
        BirdFacts far = BirdFacts.read("x|N|1|2", routes, new double[] {0, -170});
        assertEquals(12, far.route().size());
        assertNull(far.in(12));
        assertEquals(7, far.north().month());
        assertEquals(1, far.south().month());
        assertEquals(List.of(), BirdFacts.read("x|N|1|2", routes, null).route());
    }

    @Test
    public void everyBirdHasFactsAndEveryRouteIsComplete() throws IOException {
        Set<String> birds = lines("birdnet/species.txt").stream()
                .map(line -> line.split("\\|")[0]).filter(code -> !code.isEmpty())
                .collect(Collectors.toSet());
        int foods = context.getResources().getStringArray(R.array.foods).length;
        int regions = context.getResources().getStringArray(R.array.regions).length;
        Set<String> described = new HashSet<>();
        for (String line : lines("facts/facts.txt")) {
            described.add(line.split("\\|")[0]);
            assertTrue(line, BirdFacts.read(line, null, null).food() < foods);
        }
        assertEquals(birds, described);
        for (String line : lines("birdnet/routes.txt")) {
            for (int lng = -180; lng < 180; lng += 30) {
                BirdFacts facts = BirdFacts.read("x|N|1|3", line, new double[] {0, lng});
                if (!facts.route().isEmpty()) {
                    assertEquals(line, 12, facts.route().size());
                    assertNotNull(line, facts.north());
                    assertTrue(line, facts.north().lat() > facts.south().lat());
                    for (BirdFacts.Stop stop : facts.route()) {
                        assertTrue(line, stop == null || stop.region() < regions
                                && Math.abs(stop.lat()) < 90 && Math.abs(stop.lng()) <= 180);
                    }
                }
            }
        }
    }

    private List<String> lines(String asset) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getAssets().open(asset), StandardCharsets.UTF_8))) {
            return reader.lines().collect(Collectors.toList());
        }
    }
}
