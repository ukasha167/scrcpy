package com.genymobile.scrcpy.video;

import com.genymobile.scrcpy.util.Ln;

import android.media.MediaCodec;
import android.media.MediaFormat;
import android.os.Bundle;

public class CaptureControl {

    public static final int RESET_REASON_TERMINATED = 1;
    public static final int RESET_REASON_DISPLAY_PROPERTIES_CHANGED = 1 << 1;
    public static final int RESET_REASON_CLIENT_RESET = 1 << 2;
    public static final int RESET_REASON_CLIENT_RESIZED = 1 << 3;

    private int reset = 0;
    private boolean paused;

    // Requested by the client while running (0 = never)
    private int videoBitRate;
    private int configuredVideoBitRate;

    // The encoder of a still picture gets no input, so it cannot produce a key frame
    private boolean encoderIdle;
    private boolean keyFrameRequested;

    // Current instance of MediaCodec to "interrupt" on reset
    private MediaCodec runningMediaCodec;

    /**
     * Indicate if the encoder must not run now.
     */
    public synchronized boolean isInterrupted() {
        return paused || reset != 0;
    }

    public synchronized int consumeReset() {
        int value = reset;
        reset = 0;
        return value;
    }

    public synchronized void reset(int reason) {
        assert reason != 0;
        reset |= reason;
        notifyAll(); // for awaitUnpaused()
        interrupt();
    }

    /**
     * Stop the encoder until the client wants the video again. The next encoder starts with a config packet and a key frame.
     */
    public synchronized void setPaused(boolean paused) {
        if (paused != this.paused) {
            this.paused = paused;
            if (paused) {
                interrupt();
            } else {
                notifyAll();
            }
        }
    }

    public synchronized boolean isPaused() {
        return paused;
    }

    /**
     * Block while the capture is paused, but not once it is terminated.
     */
    public synchronized void awaitUnpaused() throws InterruptedException {
        while (paused && (reset & RESET_REASON_TERMINATED) == 0) {
            wait();
        }
    }

    private void interrupt() {
        if (runningMediaCodec != null) {
            try {
                runningMediaCodec.signalEndOfInputStream();
            } catch (IllegalStateException e) {
                // ignore
            }
        }
    }

    public synchronized void setRunningMediaCodec(MediaCodec runningMediaCodec) {
        this.runningMediaCodec = runningMediaCodec;
        encoderIdle = false;
        keyFrameRequested = false;
        if (runningMediaCodec != null && videoBitRate != configuredVideoBitRate) {
            // The client changed it after configureVideoBitRate()
            applyVideoBitRate();
        }
    }

    /**
     * Set the bit rate requested by the client, if any, before the encoder is configured.
     */
    public synchronized void configureVideoBitRate(MediaFormat format) {
        if (videoBitRate != 0) {
            format.setInteger(MediaFormat.KEY_BIT_RATE, videoBitRate);
        }
        configuredVideoBitRate = videoBitRate;
    }

    public synchronized void setVideoBitRate(int bitRate) {
        videoBitRate = bitRate;
        if (runningMediaCodec != null) {
            applyVideoBitRate();
        }
    }

    public synchronized void requestKeyFrame() {
        if (runningMediaCodec == null) {
            // The first frame of the next encoder is a key frame
            return;
        }
        if (encoderIdle) {
            reset(RESET_REASON_CLIENT_RESET);
            return;
        }
        Bundle params = new Bundle();
        params.putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0);
        setRunningParameters(params);
        keyFrameRequested = true; // in case this was the last frame
    }

    public synchronized void onFrameEncoded(boolean keyFrame) {
        encoderIdle = false;
        if (keyFrame) {
            keyFrameRequested = false;
        }
    }

    /**
     * Must be called when the encoder has stopped producing frames, until the next {@link #onFrameEncoded(boolean)}.
     */
    public synchronized void onEncoderIdle() {
        encoderIdle = true;
        if (keyFrameRequested) {
            keyFrameRequested = false;
            reset(RESET_REASON_CLIENT_RESET);
        }
    }

    private void applyVideoBitRate() {
        Bundle params = new Bundle();
        params.putInt(MediaCodec.PARAMETER_KEY_VIDEO_BITRATE, videoBitRate);
        setRunningParameters(params);
    }

    // Must be called with the lock held: the encoder thread clears runningMediaCodec before it stops the codec
    private void setRunningParameters(Bundle params) {
        try {
            runningMediaCodec.setParameters(params);
        } catch (IllegalStateException e) {
            // The encoder has failed, the encoder thread handles it
            Ln.w("Could not change the video encoder parameters: " + e.getMessage());
        }
    }
}
