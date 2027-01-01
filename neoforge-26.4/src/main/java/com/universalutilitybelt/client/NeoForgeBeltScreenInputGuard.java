package com.universalutilitybelt.client;

/** One-shot protection against delayed clicks landing on a pouch after the recipe-book rail moves. */
public final class NeoForgeBeltScreenInputGuard {
    private static final long GUARD_WINDOW_NANOS = 400_000_000L;
    private static long armedUntil;

    private NeoForgeBeltScreenInputGuard() {}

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
