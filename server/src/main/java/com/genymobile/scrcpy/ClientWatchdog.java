package com.genymobile.scrcpy;

import android.util.Log;

/**
 * Ends the server when the client goes silent.
 * <p>
 * When Wi-Fi drops, adbd keeps the sockets open until TCP gives up, which can take many minutes. Until then the virtual display, the
 * encoder and the keep-alive thread would keep running for nobody.
 */
public final class ClientWatchdog {

    // System.nanoTime() stops while the phone sleeps, so a sleeping phone does not count as a silent client
    private static volatile long lastMessage;

    private ClientWatchdog() {
        // not instantiable
    }

    public static void onMessage() {
        lastMessage = System.nanoTime();
    }

    public static void start(int timeoutSeconds) {
        onMessage();
        Thread thread = new Thread(() -> {
            long timeout = timeoutSeconds * 1_000_000_000L;
            while (System.nanoTime() - lastMessage < timeout) {
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    return;
                }
            }
            // Not Ln: it also prints to the adb shell, and that pipe may be full because nobody reads it
            Log.w("scrcpy", "No message from the client for " + timeoutSeconds + " s, exiting");
            // Not a normal stop: other threads may be blocked writing to the dead sockets. Android removes the virtual display with
            // the process, and the CleanUp process restores the settings.
            Runtime.getRuntime().halt(1);
        }, "client-watchdog");
        thread.setDaemon(true);
        thread.start();
    }
}
