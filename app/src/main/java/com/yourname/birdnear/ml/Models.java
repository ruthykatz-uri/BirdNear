package com.yourname.birdnear.ml;

import android.content.Context;
import android.content.res.AssetFileDescriptor;

import org.tensorflow.lite.Interpreter;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;

/** Opens the BirdNET models that are packed inside the app, in the assets/birdnet folder. */
final class Models {

    private Models() {
    }

    /** An interpreter runs a model: numbers go in, numbers come out. */
    static Interpreter open(Context context, String fileName) throws IOException {
        // "try (...)" closes the files by itself at the end.
        try (AssetFileDescriptor file = context.getAssets().openFd("birdnet/" + fileName);
             FileInputStream stream = new FileInputStream(file.getFileDescriptor())) {
            // "Map" reads the model straight from the file, without a second copy in memory.
            MappedByteBuffer model = stream.getChannel().map(FileChannel.MapMode.READ_ONLY,
                    file.getStartOffset(), file.getDeclaredLength());
            return new Interpreter(model, new Interpreter.Options().setNumThreads(2));
        }
    }
}
