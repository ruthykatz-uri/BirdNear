package com.yourname.birdnear.background;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ListeningRulesTest {

    @Test
    public void listeningStopsWhenTheBatteryIsLowAndNotCharging() {
        assertTrue(ListeningRules.batteryIsTooLow(19, false));
        assertFalse(ListeningRules.batteryIsTooLow(20, false));
        assertFalse(ListeningRules.batteryIsTooLow(5, true));
    }

    @Test
    public void theHoursMayPassMidnight() {
        assertTrue(ListeningRules.isListeningHour(6, 6, 20));
        assertFalse(ListeningRules.isListeningHour(20, 6, 20));
        assertTrue(ListeningRules.isListeningHour(2, 22, 5));
        assertFalse(ListeningRules.isListeningHour(12, 22, 5));
        assertTrue(ListeningRules.isListeningHour(3, 0, 0));
    }

    @Test
    public void aBirdIsSavedOnceAnHour() {
        ListeningRules rules = new ListeningRules();
        assertTrue(rules.shouldSave("hoopoe", 1_000));
        assertFalse(rules.shouldSave("hoopoe", 2_000));
        assertTrue(rules.shouldSave("eurrob1", 2_000));
        assertTrue(rules.shouldSave("hoopoe", 3_601_000));
    }
}
