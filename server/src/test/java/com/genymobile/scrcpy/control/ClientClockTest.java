package com.genymobile.scrcpy.control;

import org.junit.Assert;
import org.junit.Test;

public class ClientClockTest {

    @Test
    public void testKeepsDistancesWhenMessagesComeLate() {
        ClientClock clock = new ClientClock();
        Assert.assertEquals(1000, clock.toDevice(50, 1000));
        // Sent every 8 ms, the second and third arrive together
        Assert.assertEquals(1008, clock.toDevice(58, 1024));
        Assert.assertEquals(1016, clock.toDevice(66, 1024));
        Assert.assertEquals(1024, clock.toDevice(74, 1025));
    }

    @Test
    public void testNeverInTheFutureNorBackwards() {
        ClientClock clock = new ClientClock();
        // The first message was 30 ms late
        Assert.assertEquals(1030, clock.toDevice(0, 1030));
        Assert.assertEquals(1030, clock.toDevice(8, 1010 + 20));
        Assert.assertEquals(1031, clock.toDevice(31, 1031));
        Assert.assertEquals(1039, clock.toDevice(39, 1060));
        // A client clock that jumps back
        Assert.assertEquals(1039, clock.toDevice(0, 1061));
    }

    @Test
    public void testNewGestureStartsAgain() {
        ClientClock clock = new ClientClock();
        clock.toDevice(0, 1000);
        clock.reset();
        Assert.assertEquals(9000, clock.toDevice(2000, 9000));
    }
}
