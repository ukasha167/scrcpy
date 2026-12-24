package com.genymobile.scrcpy.audio;

/**
 * Lets the client pause the audio capture.
 * <p>
 * The recorder keeps running, but nobody reads it: stopping it would remove the audio route, and the device would play the sound itself.
 */
public final class AudioPause {

    private boolean paused;

    public synchronized void set(boolean paused) {
        this.paused = paused;
        notifyAll();
    }

    /**
     * Block while the capture is paused.
     *
     * @return {@code true} if it was paused, so the recorder holds old sound
     */
    public synchronized boolean await() throws InterruptedException {
        boolean wasPaused = paused;
        while (paused) {
            wait();
        }
        return wasPaused;
    }
}
