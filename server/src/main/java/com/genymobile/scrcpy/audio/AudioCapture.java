package com.genymobile.scrcpy.audio;

import android.media.MediaCodec;

import java.nio.ByteBuffer;

public interface AudioCapture {
    void checkCompatibility() throws AudioCaptureException;
    void start() throws AudioCaptureException;
    void stop();

    /**
     * Read a chunk of {@link AudioConfig#MAX_READ_SIZE} samples.
     *
     * @param outDirectBuffer The target buffer
     * @param outBufferInfo The info to provide to MediaCodec
     * @return the number of bytes actually read.
     */
    int read(ByteBuffer outDirectBuffer, MediaCodec.BufferInfo outBufferInfo);

    /**
     * Discard the audio which has been captured but not read.
     *
     * @param directBuffer A buffer for {@link AudioConfig#MAX_READ_SIZE} samples, to be overwritten
     */
    void skip(ByteBuffer directBuffer);
}
