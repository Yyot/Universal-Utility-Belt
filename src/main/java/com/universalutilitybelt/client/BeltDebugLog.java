package com.universalutilitybelt.client;

import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Small in-memory ring buffer for live belt diagnostics shown in the developer screen. */
public final class BeltDebugLog {
    public enum Level { INFO, WARNING, ERROR, SUCCESS }
    public record Entry(String time, Level level, String system, String message) {}

    private static final int LIMIT = 1200;
    private static final ArrayDeque<Entry> ENTRIES = new ArrayDeque<>();

    private BeltDebugLog() {}

    public static synchronized void add(Level level, String system, String message) {
        ENTRIES.addLast(new Entry(LocalTime.now().withNano(0).toString(), level, system, message));
        while (ENTRIES.size() > LIMIT) ENTRIES.removeFirst();
    }

    public static synchronized List<Entry> snapshot() {
        return new ArrayList<>(ENTRIES);
    }

    public static synchronized void clear() {
        ENTRIES.clear();
    }

    public static String format(Entry entry) {
        return "[" + entry.time() + "] [" + entry.level() + "] [" + entry.system() + "] " + entry.message();
    }
}
