package com.yourname.birdnear.ml;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDate;
import java.util.Arrays;

/** Tests the small calculations of the ml package. */
public class SoundMathTest {

    @Test
    public void aYearHas48Weeks() {
        assertEquals(1, LocationFilter.week(LocalDate.of(2026, 1, 1)));
        assertEquals(1, LocationFilter.week(LocalDate.of(2026, 1, 7)));
        assertEquals(2, LocationFilter.week(LocalDate.of(2026, 1, 8)));
        assertEquals(4, LocationFilter.week(LocalDate.of(2026, 1, 31)));
        assertEquals(48, LocationFilter.week(LocalDate.of(2026, 12, 31)));
    }

    @Test
    public void levelGoesFromSilenceToTheLoudestSound() {
        short[] sound = new short[100];
        assertEquals(0, AudioRecorder.level(sound, 0, 100), 0);

        Arrays.fill(sound, Short.MAX_VALUE);
        assertEquals(1, AudioRecorder.level(sound, 0, 100), 0.001);

        Arrays.fill(sound, (short) (Short.MAX_VALUE / 10)); // 20 decibels less
        assertEquals(0.667, AudioRecorder.level(sound, 0, 100), 0.001);
    }
}
