package com.waenhancer.xposed.features.general;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Only an adapter's current view of the source may be replaced or restored. */
final class InlineProjection {
    private List<?> nativeRows;
    private List<?> projected;
    private List<?> snapshot;
    private volatile long generation;

    List<?> source() { return snapshot; }

    InlineProjection(List<?> rows) { replace(rows); }

    boolean replace(List<?> rows) {
        if (rows == projected || (rows == nativeRows && projected == null && sameRows(rows))) return false;
        nativeRows = rows;
        snapshot = new ArrayList<>(rows);
        projected = null;
        generation++;
        return true;
    }

    private boolean sameRows(List<?> rows) {
        if (snapshot == null || snapshot.size() != rows.size()) return false;
        for (int i = 0; i < rows.size(); i++) if (snapshot.get(i) != rows.get(i)) return false;
        return true;
    }

    long edit() { return ++generation; }
    boolean current(long ticket) { return ticket == generation; }
    boolean owns(List<?> rows) { return rows == (projected == null ? nativeRows : projected); }

    List<?> project(long ticket, List<?> current, Predicate<Object> match) {
        if (!current(ticket) || !owns(current)) return null;
        if (match == null) {
            projected = null;
            return nativeRows;
        }
        List<Object> result = new ArrayList<>();
        for (Object row : snapshot) if (match.test(row)) result.add(row);
        if (!current(ticket)) return null;
        projected = result;
        return result;
    }

    List<?> restore(List<?> current) {
        generation++;
        return projected != null && current == projected ? nativeRows : current;
    }
}
