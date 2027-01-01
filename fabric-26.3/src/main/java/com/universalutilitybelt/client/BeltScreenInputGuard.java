package com.universalutilitybelt.client;

/**
 * Prevents a delayed inventory click from landing in a belt pouch after the
 * recipe-book layout has moved the pouch column.
 */
public final class BeltScreenInputGuard {
    private static final long GUARD_WINDOW_NANOS = 400_000_000L;
    private static long armedUntil;

    private BeltScreenInputGuard() {}

    public static void armForLayoutTransition() {
        armedUntil = System.nanoTime() + GUARD_WINDOW_NANOS;
    }

    public static boolean consumeIfArmed() {
        long now = System.nanoTime();
        if (now > armedUntil) {
            armedUntil = 0L;
            return false;
        }
        armedUntil = 0L;
        return true;
    }
}
