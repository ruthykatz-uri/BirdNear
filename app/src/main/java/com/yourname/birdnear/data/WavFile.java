package com.yourname.birdnear.data;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Writes sound to a WAV file: 44 bytes that describe the sound, and then the sound itself. */
final class WavFile {

    private static final int HEADER_LENGTH = 44;

    private WavFile() {
    }

    static void write(File file, short[] sound, int samplesPerSecond) throws IOException {
        int soundBytes = sound.length * 2;
        ByteBuffer bytes = ByteBuffer.allocate(HEADER_LENGTH + soundBytes);
        bytes.order(ByteOrder.LITTLE_ENDIAN);
        bytes.put(text("RIFF")).putInt(HEADER_LENGTH - 8 + soundBytes).put(text("WAVE"));
        bytes.put(text("fmt ")).putInt(16);
        bytes.putShort((short) 1);              // Not compressed
        bytes.putShort((short) 1);              // One channel (mono)
        bytes.putInt(samplesPerSecond);
        bytes.putInt(samplesPerSecond * 2);     // Bytes per second
        bytes.putShort((short) 2);              // Bytes per number
        bytes.putShort((short) 16);             // Bits per number
        bytes.put(text("data")).putInt(soundBytes);
        for (short number : sound) {
            bytes.putShort(number);
        }
        Files.write(file.toPath(), bytes.array());
    }

    private static byte[] text(String text) {
        return text.getBytes(StandardCharsets.US_ASCII);
    }
}
