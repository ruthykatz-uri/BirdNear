package com.yourname.birdnear;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;

import com.yourname.birdnear.ml.AudioClassifier;
import com.yourname.birdnear.ml.AudioRecorder;
import com.yourname.birdnear.ml.Guess;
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
import java.util.List;
import java.util.Random;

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

    /** Sounds that are not birds, and a bird that is far away. */
    @Test
    public void noiseIsNotABirdAndAQuietBirdIsStillHeard() throws IOException {
        SpeciesList species = new SpeciesList(app);
        int length = AudioRecorder.WINDOW_LENGTH;
        short[] silence = new short[length];
        short[] noise = new short[length];
        short[] tone = new short[length];
        Random random = new Random(1);
        for (int i = 0; i < length; i++) {
            noise[i] = (short) (random.nextGaussian() * 3000);
            tone[i] = (short) (8000 * Math.sin(2 * Math.PI * 1000 * i / AudioRecorder.SAMPLES_PER_SECOND));
        }
        short[] quiet = new short[length];
        try (DataInputStream in = new DataInputStream(tests.getAssets().open("chickadee.wav"))) {
            byte[] bytes = new byte[length * 2];
            in.skipBytes(44);
            in.readFully(bytes);
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(quiet);
        }
        for (int i = 0; i < length; i++) {
            quiet[i] = (short) (quiet[i] / 20);
        }
        try (AudioClassifier classifier = new AudioClassifier(app)) {
            String[] names = {"silence", "noise", "tone", "quiet chickadee"};
            short[][] sounds = {silence, noise, tone, quiet};
            for (int i = 0; i < sounds.length; i++) {
                GuessCollector collector = new GuessCollector(species);
                collector.add(classifier.classify(sounds[i]), sounds[i]);
                List<Guess> best = collector.best(1, null);
                String result = best.isEmpty() ? "nothing"
                        : best.get(0).species().nameEn + " " + best.get(0).confidence();
                Log.i("SoundCheck", names[i] + ": " + result);
                if (i < 3) {
                    // Less than ListeningRules.LEAST_SURE_TO_SAVE, so nothing is saved by itself.
                    assertTrue(names[i] + " gave " + result,
                            best.isEmpty() || best.get(0).confidence() < 0.6f);
                } else {
                    assertEquals(result, "bkcchi", best.get(0).species().speciesCode);
                }
            }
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
