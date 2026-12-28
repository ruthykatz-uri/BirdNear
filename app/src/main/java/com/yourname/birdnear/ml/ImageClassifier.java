package com.yourname.birdnear.ml;

import android.content.Context;
import android.graphics.Bitmap;

import org.tensorflow.lite.Interpreter;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Names the bird in a photo, with a small model (MobileNet) that Google trained on the bird photos
 * of iNaturalist. It knows 964 species, far fewer than the sound model, and runs on the phone.
 */
public class ImageClassifier implements AutoCloseable {

    /** The model looks at a square picture of 224 by 224 dots. */
    public static final int SIZE = 224;

    private final Interpreter interpreter;

    /** For each answer of the model: its line in species.txt, or -1. */
    private final List<Integer> lines = new ArrayList<>();

    public ImageClassifier(Context context) throws IOException {
        interpreter = Models.open(context, "photo_model.tflite");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getAssets().open("birdnet/photo_species.txt"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line.isEmpty() ? -1 : Integer.parseInt(line));
            }
        }
    }

    /**
     * Looks at a photo. Only the square in the middle is used, so the bird should be there.
     *
     * @return a score from 0 to 1 for every line of species.txt, in the same order
     */
    public float[] classify(Bitmap photo, int speciesCount) {
        int side = Math.min(photo.getWidth(), photo.getHeight());
        Bitmap square = Bitmap.createBitmap(photo,
                (photo.getWidth() - side) / 2, (photo.getHeight() - side) / 2, side, side);
        Bitmap small = Bitmap.createScaledBitmap(square, SIZE, SIZE, true);

        int[] dots = new int[SIZE * SIZE];
        small.getPixels(dots, 0, SIZE, 0, 0, SIZE, SIZE);
        // The model reads three bytes a dot: how much red, green and blue it has.
        ByteBuffer input = ByteBuffer.allocateDirect(SIZE * SIZE * 3).order(ByteOrder.nativeOrder());
        for (int dot : dots) {
            input.put((byte) (dot >> 16));
            input.put((byte) (dot >> 8));
            input.put((byte) dot);
        }
        input.rewind();

        byte[][] output = new byte[1][lines.size()];
        interpreter.run(input, output);
        return scoresBySpecies(output[0], lines, speciesCount);
    }

    /** The model's bytes mean 0/256 to 255/256. Two answers about one species are added up. */
    static float[] scoresBySpecies(byte[] output, List<Integer> lines, int speciesCount) {
        float[] scores = new float[speciesCount];
        for (int i = 0; i < output.length; i++) {
            int line = lines.get(i);
            if (line >= 0) {
                // A Java byte goes from -128 to 127. "& 0xFF" reads it as 0 to 255.
                scores[line] = Math.min(1, scores[line] + (output[i] & 0xFF) / 256f);
            }
        }
        return scores;
    }

    @Override
    public void close() {
        interpreter.close();
    }
}
