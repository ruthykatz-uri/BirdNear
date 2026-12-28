package com.yourname.birdnear.ml;

import android.content.Context;

import org.tensorflow.lite.Interpreter;

import java.io.IOException;

/**
 * Runs BirdNET, a model by the Cornell Lab of Ornithology that learned the sounds of 6,522 species.
 *
 * <p>Everything happens on the phone. No sound is sent anywhere.
 */
public class AudioClassifier implements AutoCloseable {

    private final Interpreter interpreter;

    public AudioClassifier(Context context) throws IOException {
        interpreter = Models.open(context, "sound_model.tflite");
    }

    /**
     * Listens to one window of 3 seconds.
     *
     * @return a score from 0 to 1 for every line of species.txt, in the same order
     */
    public float[] classify(short[] sound) {
        // The model wants numbers between -1 and 1. The outer array is there because a model can
        // take several sounds at once, and we give it one.
        float[][] input = new float[1][sound.length];
        for (int i = 0; i < sound.length; i++) {
            input[0][i] = sound[i] / 32_768f;
        }
        float[][] output = new float[1][interpreter.getOutputTensor(0).shape()[1]];
        interpreter.run(input, output);

        float[] scores = output[0];
        for (int i = 0; i < scores.length; i++) {
            // The model's answers can be any number. This formula, the sigmoid, squeezes them
            // between 0 and 1.
            scores[i] = (float) (1 / (1 + Math.exp(-scores[i])));
        }
        return scores;
    }

    @Override
    public void close() {
        interpreter.close();
    }
}
