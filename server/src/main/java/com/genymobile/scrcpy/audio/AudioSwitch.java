package com.genymobile.scrcpy.audio;

/**
 * Lets the client give the sound back to the device, and take it again.
 * <p>
 * A switch takes longer than a control message may, so it runs on its own thread. If several arrive meanwhile, only the last one counts.
 */
public final class AudioSwitch {

    public interface Target {
        void switchTo(boolean onDevice, int[] uids);
    }

    private boolean onDevice;
    private int[] uids;
    private boolean changed;
    private Thread thread;

    public synchronized void set(boolean onDevice, int[] uids) {
        this.onDevice = onDevice;
        this.uids = uids;
        changed = true;
        notifyAll();
    }

    synchronized void start(Target target) {
        thread = new Thread(() -> run(target), "audio-switch");
        thread.setDaemon(true);
        thread.start();
    }

    synchronized void stop() {
        if (thread != null) {
            thread.interrupt();
        }
    }

    private void run(Target target) {
        try {
            while (true) {
                boolean toDevice;
                int[] silentUids;
                synchronized (this) {
                    while (!changed) {
                        wait();
                    }
                    changed = false;
                    toDevice = onDevice;
                    silentUids = uids;
                }
                target.switchTo(toDevice, silentUids);
            }
        } catch (InterruptedException e) {
            // Stopped
        }
    }
}
