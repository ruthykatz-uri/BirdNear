package com.yourname.birdnear;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;

import com.yourname.birdnear.ml.AudioClassifier;
import com.yourname.birdnear.ml.AudioRecorder;
import com.yourname.birdnear.ml.GuessCollector;
import com.yourname.birdnear.ml.ImageClassifier;
import com.yourname.birdnear.ml.LocationFilter;
import com.yourname.birdnear.ml.SpeciesList;

import org.junit.Test;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.LocalDate;

/** Runs the three real models on a recording and a photo of a Black-capped Chickadee. */
public class ModelsTest {

    private final Context app = ApplicationProvider.getApplicationContext();
    private final Context tests = InstrumentationRegistry.getInstrumentation().getContext();

    @Test
    public void theSoundIsRecognisedAndKeptOnlyWhereTheBirdLives() throws IOException {
        SpeciesList species = new SpeciesList(app);
        short[] sound = new short[AudioRecorder.WINDOW_LENGTH];
        try (DataInputStream in = new DataInputStream(tests.getAssets().open("chickadee.wav"))) {
            byte[] bytes = new byte[sound.length * 2];
            in.skipBytes(44); // The header of a WAV file
            in.readFully(bytes);
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(sound);
        }
        try (AudioClassifier classifier = new AudioClassifier(app);
             LocationFilter filter = new LocationFilter(app)) {
            GuessCollector collector = new GuessCollector(species);
            collector.add(classifier.classify(sound), sound);
            LocalDate june = LocalDate.of(2026, 6, 15);

            assertEquals("bkcchi", collector.best(3, null).get(0).species().speciesCode);
            assertTrue(collector.best(3, null).get(0).confidence() > 0.7f);
            // Ithaca, New York: the chickadee lives there.
            assertEquals("bkcchi", collector.best(3, filter.weights(42.44, -76.5, june))
                    .get(0).species().speciesCode);
            // Tel Aviv: it does not.
            assertTrue(collector.best(3, filter.weights(32.08, 34.78, june)).stream()
                    .noneMatch(g -> g.species().speciesCode.equals("bkcchi")));
        }
    }

    @Test
    public void thePhotoIsRecognised() throws IOException {
        SpeciesList species = new SpeciesList(app);
        Bitmap photo;
        try (InputStream in = tests.getAssets().open("chickadee.bmp")) {
            photo = BitmapFactory.decodeStream(in);
        }
        try (ImageClassifier classifier = new ImageClassifier(app)) {
            GuessCollector collector = new GuessCollector(species);
            collector.add(classifier.classify(photo, species.size()), null);

            assertEquals("bkcchi", collector.best(3, null).get(0).species().speciesCode);
        }
    }
}
