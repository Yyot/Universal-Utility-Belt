package com.universalutilitybelt.client;

/** Prevents belt-tool takeover after a successful block placement or native right-click action until release. */
public final class PlacementLatch {
    public static boolean placed;
    private PlacementLatch() {}
}
