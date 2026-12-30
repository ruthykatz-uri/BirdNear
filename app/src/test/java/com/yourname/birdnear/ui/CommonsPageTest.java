package com.yourname.birdnear.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class CommonsPageTest {

    private static final String PAGE = "https://commons.wikimedia.org/wiki/File:";

    @Test
    public void findsThePageOfASmallerCopyAndOfAnOriginal() {
        assertEquals(PAGE + "Bird.jpg", CommonsPage.of(
                "https://upload.wikimedia.org/wikipedia/commons/thumb/1/12/Bird.jpg/640px-Bird.jpg"));
        assertEquals(PAGE + "A%20song.ogg", CommonsPage.of(
                "https://upload.wikimedia.org/wikipedia/commons/1/12/A%20song.ogg?x=1"));
    }

    @Test
    public void otherFilesHaveNoPage() {
        assertNull(CommonsPage.of("https://example.com/bird.jpg"));
    }
}
