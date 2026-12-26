package com.genymobile.scrcpy.control;

import com.genymobile.scrcpy.AndroidVersions;
import com.genymobile.scrcpy.device.Device;
import com.genymobile.scrcpy.model.Point;
import com.genymobile.scrcpy.util.Ln;

import android.os.Build;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;

/**
 * Injects the events that Android itself makes when two fingers scroll on a touchpad (GestureConverter in the input reader): one finger that
 * starts at the pointer and moves with the content, marked as a two-finger swipe. So an app does not take it for a tap or a long press, and
 * flings the content when it ends. The finger may leave the display, as with a real touchpad.
 */
public final class TouchpadScroll {

    // MotionEvent.FLAG_IS_GENERATED_GESTURE, hidden
    private static final int FLAG_IS_GENERATED_GESTURE = 0x8;

    private final MotionEvent.PointerProperties[] properties = {new MotionEvent.PointerProperties()};
    private final MotionEvent.PointerCoords[] coords = {new MotionEvent.PointerCoords()};
    private final ClientClock clock = new ClientClock();

    private boolean scrolling;
    private int displayId;
    private long downTime;
    private long lastTime;

    public TouchpadScroll() {
        properties[0].id = 0;
        properties[0].toolType = MotionEvent.TOOL_TYPE_FINGER;
    }

    public void handle(int action, Point point, float dx, float dy, long clientTime, int targetDisplayId) {
        if (Build.VERSION.SDK_INT < AndroidVersions.API_34_ANDROID_14) {
            Ln.w("Touchpad scrolls need Android 14");
            return;
        }
        switch (action) {
            case ControlMessage.TOUCHPAD_BEGIN:
                cancel();
                begin(point, clientTime, targetDisplayId);
                break;
            case ControlMessage.TOUCHPAD_MOVE:
                if (scrolling) {
                    lastTime = clock.toDevice(clientTime, SystemClock.uptimeMillis());
                    move(dx, dy);
                }
                break;
            case ControlMessage.TOUCHPAD_END:
                if (scrolling) {
                    lastTime = clock.toDevice(clientTime, SystemClock.uptimeMillis());
                    scrolling = false;
                    setDistance(0, 0);
                    inject(MotionEvent.ACTION_UP);
                }
                break;
            case ControlMessage.TOUCHPAD_STOP:
                // Android has no call to stop a fling. Its own touchpad code sends a finger that is cancelled at once.
                if (!scrolling) {
                    begin(point, clientTime, targetDisplayId);
                }
                cancel();
                break;
            default:
                throw new AssertionError("Unexpected touchpad action: " + action);
        }
    }

    public void cancel() {
        if (scrolling) {
            scrolling = false;
            lastTime = Math.max(lastTime, SystemClock.uptimeMillis());
            setDistance(0, 0);
            inject(MotionEvent.ACTION_CANCEL);
        }
    }

    private void begin(Point point, long clientTime, int targetDisplayId) {
        scrolling = true;
        displayId = targetDisplayId;
        clock.reset();
        downTime = clock.toDevice(clientTime, SystemClock.uptimeMillis());
        lastTime = downTime;
        coords[0].clear();
        coords[0].x = point.getX();
        coords[0].y = point.getY();
        coords[0].pressure = 1;
        inject(MotionEvent.ACTION_DOWN);
    }

    private void move(float dx, float dy) {
        coords[0].x += dx;
        coords[0].y += dy;
        setDistance(-dx, -dy);
        inject(MotionEvent.ACTION_MOVE);
    }

    private void setDistance(float x, float y) {
        coords[0].setAxisValue(MotionEvent.AXIS_GESTURE_SCROLL_X_DISTANCE, x);
        coords[0].setAxisValue(MotionEvent.AXIS_GESTURE_SCROLL_Y_DISTANCE, y);
    }

    private void inject(int action) {
        int flags = FLAG_IS_GENERATED_GESTURE;
        if (action == MotionEvent.ACTION_CANCEL) {
            flags |= MotionEvent.FLAG_CANCELED;
        }
        MotionEvent event = MotionEvent.obtain(downTime, lastTime, action, 1, properties, coords, 0, 0, 1f, 1f, 0, 0,
                InputDevice.SOURCE_MOUSE, displayId, flags, MotionEvent.CLASSIFICATION_TWO_FINGER_SWIPE);
        if (event == null) {
            Ln.w("Android made no touchpad event");
            return;
        }
        Device.injectEvent(event, displayId, Device.INJECT_MODE_ASYNC);
    }
}
