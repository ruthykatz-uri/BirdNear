package com.yourname.birdnear.background;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class NearbyCheckWorkerTest {

    private static final long HOUR = 60L * 60 * 1000;
    private static final long NOW = 1_000 * HOUR;

    @Test
    public void theFirstCheckReadsOneDay() {
        assertEquals(NOW - 24 * HOUR, NearbyCheckWorker.lookBackTo(NOW, 0));
    }

    @Test
    public void laterChecksReadOnlyWhatIsNewAndSomeOverlap() {
        long last = NOW - HOUR / 4;
        assertEquals(last - NearbyCheckWorker.OVERLAP, NearbyCheckWorker.lookBackTo(NOW, last));
    }

    @Test
    public void aClockThatWasSetBackDoesNotStopTheChecks() {
        assertEquals(NOW - NearbyCheckWorker.OVERLAP,
                NearbyCheckWorker.lookBackTo(NOW, NOW + 50 * HOUR));
    }
}
