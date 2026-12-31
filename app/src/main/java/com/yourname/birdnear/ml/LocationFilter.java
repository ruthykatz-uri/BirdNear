package com.yourname.birdnear.ml;

import android.content.Context;

import org.tensorflow.lite.Interpreter;

import java.io.IOException;
import java.time.LocalDate;

/** Rules out birds that don't live at your place at this time of the year, with a second model. */
public class LocationFilter implements AutoCloseable {

    /**
     * From this chance on, a bird counts as living here. It is the value BirdNET itself uses. It is
     * low on purpose: a hoopoe in Tel Aviv gets only 0.38 in January, and it should not be ruled out.
     */
    private static final float LIVES_HERE = 0.03f;

    private final Interpreter interpreter;

    public LocationFilter(Context context) throws IOException {
        interpreter = Models.open(context, "location_model.tflite");
    }

    /**
     * @return a number from 0 to 1 for every line of species.txt, to multiply the scores by. It is 1
     *         for every bird that lives here, and close to 0 for birds from far away.
     */
    public float[] weights(double lat, double lng, LocalDate date) {
        float[] weights = chances(lat, lng, date);
        for (int i = 0; i < weights.length; i++) {
            weights[i] = Math.min(1, weights[i] / LIVES_HERE);
        }
        return weights;
    }

    /** How likely each bird is at this place in this season, from 0 to 1, for every line of species.txt. */
    float[] chances(double lat, double lng, LocalDate date) {
        float[][] input = {{(float) lat, (float) lng, week(date)}};
        float[][] output = new float[1][interpreter.getOutputTensor(0).shape()[1]];
        interpreter.run(input, output);
        return output[0];
    }

    /** BirdNET's year has 48 weeks, four in every month. */
    static int week(LocalDate date) {
        int weekOfMonth = Math.min(4, (date.getDayOfMonth() - 1) / 7 + 1);
        return (date.getMonthValue() - 1) * 4 + weekOfMonth;
    }

    @Override
    public void close() {
        interpreter.close();
    }
}
