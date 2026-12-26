package com.genymobile.scrcpy.control;

import com.genymobile.scrcpy.device.Device;
import com.genymobile.scrcpy.model.Point;

import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;

/**
 * Turns the gestures of the client's touchpad into touches: a scroll into one finger that drags, a pinch or a rotation into two.
 * <p>
 * Android's own events for a touchpad scroll are not used, because some apps, such as Google Maps, zoom with them.
 * <p>
 * The finger of a scroll may leave the display. Only one gesture runs at a time: a new one cancels the last.
 */
public final class TouchpadTouch {

    /**
     * The finger touches this long before it moves. Android forgets the movement before a pause of 40 ms, so the slop does not count for the
     * speed of a fling.
     */
    private static final int PAUSE_MS = 60;
    private static final int LONGEST_START_MS = 200;

    private final MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[2];
    private final MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[2];
    private final ClientClock clock = new ClientClock();

    // The number of fingers on the display
    private int count;
    // A scroll has begun, its finger touches with the first step
    private boolean waiting;
    private float slop;
    private long beginTime;

    private int displayId;
    private long downTime;
    private long lastTime;

    public TouchpadTouch() {
        for (int i = 0; i < 2; ++i) {
            properties[i] = new MotionEvent.PointerProperties();
            properties[i].id = i;
            properties[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords();
        }
    }

    public void scroll(int action, Point point, float dx, float dy, long clientTime, int targetDisplayId) {
        long now = SystemClock.uptimeMillis();
        switch (action) {
            case ControlMessage.TOUCHPAD_BEGIN:
                cancel();
                displayId = targetDisplayId;
                place(0, point);
                slop = dx;
                beginTime = clientTime;
                clock.reset();
                waiting = true;
                break;
            case ControlMessage.TOUCHPAD_MOVE:
                if (dx == 0 && dy == 0) {
                    break;
                }
                if (waiting) {
                    waiting = false;
                    startDrag(dx, dy, clock.toDevice(clientTime, now), clientTime);
                } else if (count == 1) {
                    drag(dx, dy, clock.toDevice(clientTime, now));
                }
                break;
            case ControlMessage.TOUCHPAD_END:
                waiting = false;
                if (count == 1) {
                    lastTime = clock.toDevice(clientTime, now);
                    inject(MotionEvent.ACTION_UP, 1);
                    count = 0;
                }
                break;
            case ControlMessage.TOUCHPAD_STOP:
                if (count == 0) {
                    // A finger that is cancelled at once stops a fling, and is no tap
                    displayId = targetDisplayId;
                    place(0, point);
                    down(now);
                }
                cancel();
                break;
            default:
                throw new AssertionError("Unexpected touchpad action: " + action);
        }
    }

    public void pair(int action, Point first, Point second, long clientTime, int targetDisplayId) {
        long now = SystemClock.uptimeMillis();
        switch (action) {
            case ControlMessage.TOUCHPAD_BEGIN:
                cancel();
                displayId = targetDisplayId;
                place(0, first);
                place(1, second);
                clock.reset();
                down(clock.toDevice(clientTime, now));
                inject(MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2);
                count = 2;
                break;
            case ControlMessage.TOUCHPAD_MOVE:
                if (count == 2) {
                    place(0, first);
                    place(1, second);
                    lastTime = clock.toDevice(clientTime, now);
                    inject(MotionEvent.ACTION_MOVE, 2);
                }
                break;
            case ControlMessage.TOUCHPAD_END:
                if (count == 2) {
                    lastTime = clock.toDevice(clientTime, now);
                    inject(MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2);
                    inject(MotionEvent.ACTION_UP, 1);
                    count = 0;
                }
                break;
            case ControlMessage.TOUCHPAD_STOP:
                cancel();
                break;
            default:
                throw new AssertionError("Unexpected touchpad action: " + action);
        }
    }

    public void cancel() {
        waiting = false;
        if (count > 0) {
            lastTime = Math.max(lastTime, SystemClock.uptimeMillis());
            inject(MotionEvent.ACTION_CANCEL, count);
            count = 0;
        }
    }

    private void startDrag(float dx, float dy, long time, long clientTime) {
        // When the fingers began, seen from the first step
        long start = time - Math.max(0, Math.min(clientTime - beginTime, LONGEST_START_MS));
        down(start - PAUSE_MS);
        float length = (float) Math.hypot(dx, dy);
        drag(dx / length * slop, dy / length * slop, start - PAUSE_MS + 1);
        // The point where the speed is measured from
        drag(0, 0, start);
        drag(dx, dy, time);
    }

    private void down(long time) {
        downTime = time;
        lastTime = time;
        count = 1;
        inject(MotionEvent.ACTION_DOWN, 1);
    }

    private void drag(float dx, float dy, long time) {
        coords[0].x += dx;
        coords[0].y += dy;
        lastTime = time;
        inject(MotionEvent.ACTION_MOVE, 1);
    }

    private void place(int index, Point point) {
        coords[index].clear();
        coords[index].x = point.getX();
        coords[index].y = point.getY();
        coords[index].pressure = 1;
        coords[index].size = 1;
    }

    private void inject(int action, int pointers) {
        MotionEvent event = MotionEvent.obtain(downTime, lastTime, action, pointers, properties, coords, 0, 0, 1f, 1f, 0, 0,
                InputDevice.SOURCE_TOUCHSCREEN, 0);
        Device.injectEvent(event, displayId, Device.INJECT_MODE_ASYNC);
    }
}
