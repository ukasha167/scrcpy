package com.genymobile.scrcpy.display;

import com.genymobile.scrcpy.model.Size;
import com.genymobile.scrcpy.util.Ln;

import android.os.SystemClock;

public final class DisplayResizeDebouncer {

    private static final long DEBOUNCE_DELAY_MS = 300;

    public interface Callback {
        /**
         * @param dpi the requested density, 0 to keep the current one
         */
        void trigger(Size size, int dpi);
    }

    private final Callback callback;
    private Size request;
    private int requestDpi; // 0 to keep the current one
    private long deadline;

    private Thread thread;

    public DisplayResizeDebouncer(Callback callback) {
        this.callback = callback;
    }

    public void start() {
        assert thread == null;
        thread = new Thread(this::debounce);
        thread.setName("debouncer");
        thread.setDaemon(true);
        thread.start();
    }

    public void stop() {
        if (thread != null) {
            thread.interrupt();
            thread = null;
        }
    }

    private void debounce() {
        try {
            while (true) {
                Size newSize;
                int newDpi;
                synchronized (this) {
                    while (true) {
                        long now = SystemClock.uptimeMillis();
                        if (request != null && now >= deadline) {
                            break;
                        }
                        if (request == null) {
                            wait();
                        } else {
                            assert now < deadline;
                            wait(deadline - now);
                        }
                    }
                    assert request != null : "An active deadline implies request != null";
                    newSize = request;
                    newDpi = requestDpi;
                    request = null;
                    requestDpi = 0;
                }
                callback.trigger(newSize, newDpi);
            }
        } catch (InterruptedException e) {
            // ignore
        } finally {
            Ln.d("Debouncer thread stopped");
        }
    }

    public synchronized void requestResize(Size size) {
        requestResize(size, 0, DEBOUNCE_DELAY_MS);
    }

    /**
     * Resize without a delay, for a client that waits for the end of the drag by itself.
     */
    public synchronized void requestResize(Size size, int dpi) {
        requestResize(size, dpi, 0);
    }

    private void requestResize(Size size, int dpi, long delay) {
        assert size != null;
        long newDeadline = SystemClock.uptimeMillis() + delay;
        if (request == null || newDeadline < deadline) {
            deadline = newDeadline;
        }
        request = size;
        if (dpi != 0) {
            requestDpi = dpi;
        }
        notify();
    }

    public synchronized void cancelResize() {
        request = null;
        requestDpi = 0;
        deadline = 0;
        notify();
    }
}
