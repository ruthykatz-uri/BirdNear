package com.yourname.birdnear.data.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.IOException;

/** Tests how Wikipedia's answers are read, with made-up answers and no internet. */
@RunWith(RobolectricTestRunner.class)
public class WikipediaClientTest {

    @Test
    public void aFullPageIsRead() throws IOException {
        WikipediaClient client = new WikipediaClient(url -> {
            if (url.contains("en.wikipedia.org/api/rest_v1/page/summary/Upupa_epops")) {
                return "{\"title\":\"Eurasian hoopoe\",\"extract\":\"A colourful bird.\","
                        + "\"thumbnail\":{\"source\":\"https://upload.example/thumb.jpg\"},"
                        + "\"originalimage\":{\"source\":\"https://upload.example/a/Hoopoe%2C_1.jpg\"}}";
            }
            if (url.contains("langlinks")) {
                return "{\"query\":{\"pages\":[{\"langlinks\":[{\"lang\":\"he\",\"title\":\"דוכיפת\"}]}]}}";
            }
            if (url.startsWith("https://he.wikipedia.org")) {
                return "{\"extract\":\"ציפור צבעונית.\"}";
            }
            if (url.contains("media-list")) {
                return "{\"items\":[{\"type\":\"image\",\"title\":\"File:A.jpg\"},"
                        + "{\"type\":\"audio\",\"title\":\"File:Song.ogg\"}]}";
            }
            if (url.contains("imageinfo") && url.contains("Song.ogg")) {
                return info("https://upload.example/Song.ogg", "Sam", "CC0");
            }
            if (url.contains("imageinfo") && url.contains("File%3AHoopoe%2C_1.jpg")) {
                return info("x", "<a href=\\\"//example\\\">Dana</a>", "CC BY-SA 4.0");
            }
            throw new AssertionError("Unexpected address " + url);
        });

        WikipediaClient.BirdPage page = client.find("Upupa epops");

        assertEquals("A colourful bird.", page.textEn);
        assertEquals("ציפור צבעונית.", page.textHe);
        assertEquals("דוכיפת", page.nameHe);
        assertEquals("https://upload.example/thumb.jpg", page.imageUrl);
        assertEquals("Dana, CC BY-SA 4.0, Wikimedia Commons", page.imageCredit);
        assertEquals("https://upload.example/Song.ogg", page.soundUrl);
        assertEquals("Sam, CC0, Wikimedia Commons", page.soundCredit);
    }

    @Test
    public void anUnknownBirdGivesNothing() throws IOException {
        assertNull(new WikipediaClient(url -> null).find("Nothing here"));
    }

    @Test
    public void aPageWithoutPictureSoundOrHebrewStillHasItsText() throws IOException {
        WikipediaClient.BirdPage page = new WikipediaClient(url ->
                url.contains("summary") ? "{\"extract\":\"Text.\"}" : null).find("Some bird");

        assertEquals("Text.", page.textEn);
        assertNull(page.textHe);
        assertNull(page.imageUrl);
        assertNull(page.soundUrl);
    }

    @Test
    public void theFileNameIsFoundInRealAddresses() throws IOException {
        assertEquals("Israel._Hoopoe_(1).jpg", WikipediaClient.fileName("https://upload.example/"
                + "thumb/a/ab/Israel._Hoopoe_%281%29.jpg/3840px-Israel._Hoopoe_%281%29.jpg"
                + "?utm_source=en.wikipedia.org"));
        assertEquals("A+b.jpg", WikipediaClient.fileName("https://upload.example/a/ab/A+b.jpg?x=1"));
    }

    @Test
    public void aRefusedPartDoesNotHideTheText() throws IOException {
        WikipediaClient.BirdPage page = new WikipediaClient(url -> {
            if (url.contains("rest_v1/page/summary")) {
                return "{\"extract\":\"Text.\"}";
            }
            throw new IOException("429 Too Many Requests");
        }).find("Some bird");

        assertEquals("Text.", page.textEn);
        assertTrue(page.partial);
    }

    private static String info(String url, String artist, String licence) {
        return "{\"query\":{\"pages\":[{\"imageinfo\":[{\"url\":\"" + url + "\",\"extmetadata\":{"
                + "\"Artist\":{\"value\":\"" + artist + "\"},"
                + "\"LicenseShortName\":{\"value\":\"" + licence + "\"}}}]}]}}";
    }
}
