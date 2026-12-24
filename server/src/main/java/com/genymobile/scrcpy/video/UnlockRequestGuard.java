package com.genymobile.scrcpy.video;

import com.genymobile.scrcpy.AndroidVersions;
import com.genymobile.scrcpy.util.Ln;
import com.genymobile.scrcpy.wrappers.DisplayManager;
import com.genymobile.scrcpy.wrappers.PowerManager;
import com.genymobile.scrcpy.wrappers.ServiceManager;

import android.annotation.TargetApi;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.RemoteException;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns the screen of a locked phone off again when an app on the virtual display turned it on.
 * <p>
 * The window of some apps (Google's Calculator) has FLAG_DISMISS_KEYGUARD. When such an app comes back to the front, Android 17 asks the user to
 * unlock the phone, although the virtual display is always unlocked: the phone turns its own screen on and shows the PIN screen.
 * <p>
 * The power button, a tap, a lift or a cable give another reason for the wake-up, so the screen stays on then.
 */
@TargetApi(AndroidVersions.API_35_ANDROID_15)
public final class UnlockRequestGuard {

    private static final int PHONE_DISPLAY = 0;
    // android.os.PowerManager.WAKE_REASON_GESTURE, which SystemUI gives when it leaves the lock screen
    private static final int WAKE_REASON_GESTURE = 4;
    private static final Pattern LAST_WAKE_REASON = Pattern.compile(
            "^\\s*groupId: 0$(?:\\R(?!\\s*groupId:).*)*?\\R\\s*mLastWakeReason=(\\d+)", Pattern.MULTILINE);

    private final HandlerThread thread = new HandlerThread("unlock-guard");
    private final PowerManager powerManager = ServiceManager.getPowerManager();
    private final DisplayManager.DisplayListenerHandle listener;
    private boolean wasOn;

    public UnlockRequestGuard() {
        thread.start();
        wasOn = powerManager.isScreenOn(PHONE_DISPLAY);
        listener = ServiceManager.getDisplayManager().registerDisplayStateListener(this::onDisplayChanged, new Handler(thread.getLooper()));
    }

    public void stop() {
        if (listener != null) {
            ServiceManager.getDisplayManager().unregisterDisplayListener(listener);
        }
        thread.quitSafely();
    }

    private void onDisplayChanged(int displayId) {
        if (displayId != PHONE_DISPLAY) {
            return;
        }
        boolean isOn = powerManager.isScreenOn(PHONE_DISPLAY);
        boolean turnedOn = isOn && !wasOn;
        wasOn = isOn;
        if (!turnedOn) {
            return;
        }
        try {
            if (lastWakeReason(powerManager.dump()) == WAKE_REASON_GESTURE) {
                Ln.i("An app on the virtual display turned the phone's screen on, turning it off");
                powerManager.goToSleep(PHONE_DISPLAY);
            }
        } catch (IOException | RemoteException e) {
            Ln.w("Could not read why the phone's screen turned on", e);
        }
    }

    /** The reason for the last wake-up of the phone's own screen, or -1. */
    public static int lastWakeReason(String dump) {
        Matcher matcher = LAST_WAKE_REASON.matcher(dump);
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : -1;
    }
}
