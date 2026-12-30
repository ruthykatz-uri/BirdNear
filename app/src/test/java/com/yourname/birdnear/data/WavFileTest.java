package com.yourname.birdnear.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class WavFileTest {

    @Test
    public void quietSoundIsMadeLouder() {
        assertEquals(4f, WavFile.gain(new short[] {100, -7250}), 0.001f);
    }

    @Test
    public void silenceIsNotBlownUp() {
        assertEquals(8f, WavFile.gain(new short[] {0, 3, -2}), 0.001f);
    }

    @Test
    public void loudSoundStaysAsItIs() {
        assertEquals(1f, WavFile.gain(new short[] {Short.MIN_VALUE, 0}), 0.001f);
    }
}
