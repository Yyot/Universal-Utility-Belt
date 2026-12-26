package com.universalutilitybelt.client;

import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;

/** Small in-memory ring buffer used by the NeoForge developer debug screen. */
public final class NeoForgeBeltDebugLog {
    public enum Level { INFO, WARNING, ERROR, SUCCESS }
    public record Entry(String time, Level level, String system, String message) {}

    private static final int LIMIT = 1200;
    private static final ArrayDeque<Entry> ENTRIES = new ArrayDeque<>();

    private NeoForgeBeltDebugLog() {}

    public static synchronized void add(Level level, String system, String message) {
        ENTRIES.addLast(new Entry(LocalTime.now().withNano(0).toString(), level, system, message));
        while (ENTRIES.size() > LIMIT) ENTRIES.removeFirst();
    }

    public static synchronized List<Entry> snapshot() {
        return new ArrayList<>(ENTRIES);
    }

    /** Combines client diagnostics with the in-process server buffer for integrated worlds. */
    public static synchronized List<Entry> snapshotCombined() {
        List<Entry> combined = new ArrayList<>();
        for (com.universalutilitybelt.NeoForgeBeltDebugLog.Entry entry
                : com.universalutilitybelt.NeoForgeBeltDebugLog.snapshot()) {
            combined.add(new Entry(entry.time(), Level.valueOf(entry.level().name()),
                    entry.system(), entry.message()));
        }
        combined.addAll(ENTRIES);
        combined.sort(Comparator.comparing(Entry::time));
        return combined;
    }

    public static synchronized void clear() {
        ENTRIES.clear();
        com.universalutilitybelt.NeoForgeBeltDebugLog.clear();
    }

    public static String format(Entry entry) {
        return "[" + entry.time() + "] [" + entry.level() + "] [" + entry.system() + "] " + entry.message();
    }
}
