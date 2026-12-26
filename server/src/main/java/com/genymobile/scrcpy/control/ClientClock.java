package com.genymobile.scrcpy.control;

/**
 * Converts the times of one gesture from the client's clock to the device's.
 * <p>
 * The network delays each message by another time. The message with the shortest delay so far tells best how far the clocks are apart, so
 * the events keep the distances they had on the client, and with them the speed of the fingers.
 */
public final class ClientClock {

    private long offset;
    private long last;
    private boolean started;

    /**
     * Start a new gesture. Its times do not depend on the last one's, since the clocks may have drifted or stopped in between.
     */
    public void reset() {
        started = false;
    }

    /**
     * @param clientTime when the event happened, on the client's clock
     * @param now the present time on the device's clock
     * @return when the event happened on the device's clock: not after now, and not before the last event of this gesture
     */
    public long toDevice(long clientTime, long now) {
        long seen = now - clientTime;
        if (!started) {
            started = true;
            offset = seen;
            last = now;
            return now;
        }
        offset = Math.min(offset, seen);
        last = Math.max(last, clientTime + offset);
        return last;
    }
}
