package com.genymobile.scrcpy.video;

import org.junit.Assert;
import org.junit.Test;

public class UnlockRequestGuardTest {

    // From Android 17, shortened
    private static String dump(int phone, int virtual) {
        return "POWER MANAGER (dumpsys power)\n\n  mWakefulness=Awake\n  mLastWakeReason=9\n\nPower Groups: size=2\n"
                + "groupId: 0\nuserActivitySummary=0x4\nmWakeLockSummary=0x40\nmLastWakeReason=" + phone + "\nmLastSleepReason=4\nmWakefulness=1\n"
                + "groupId: 1\nuserActivitySummary=0x1\nmLastWakeReason=" + virtual + "\nmLastSleepReason=14\nmWakefulness=1\n";
    }

    @Test
    public void testReasonOfThePhonesOwnScreen() {
        Assert.assertEquals(4, UnlockRequestGuard.lastWakeReason(dump(4, 0)));
        Assert.assertEquals(1, UnlockRequestGuard.lastWakeReason(dump(1, 4)));
        Assert.assertEquals(17, UnlockRequestGuard.lastWakeReason(dump(17, 4).replace("\nm", "\n  m").replace("\ngroup", "\n  group")));
    }

    @Test
    public void testNoReason() {
        Assert.assertEquals(-1, UnlockRequestGuard.lastWakeReason(""));
        // Only the virtual display's group has one
        Assert.assertEquals(-1, UnlockRequestGuard.lastWakeReason(dump(1, 4).replace("mLastWakeReason=1\n", "")));
    }
}
