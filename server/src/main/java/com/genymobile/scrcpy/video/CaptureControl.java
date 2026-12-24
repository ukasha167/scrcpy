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

    // Requested by the client while running (0 = never)
    private int videoBitRate;
    private int configuredVideoBitRate;

    // Current instance of MediaCodec to "interrupt" on reset
    private MediaCodec runningMediaCodec;

    public synchronized boolean isResetRequested() {
        return reset != 0;
    }

    public synchronized int consumeReset() {
        int value = reset;
        reset = 0;
        return value;
    }

    public synchronized void reset(int reason) {
        assert reason != 0;
        reset |= reason;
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
