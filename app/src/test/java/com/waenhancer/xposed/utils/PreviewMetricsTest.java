package com.waenhancer.xposed.utils;

import org.junit.Test;
import static org.junit.Assert.*;

public class PreviewMetricsTest {
    @Test public void fixedNumericSchemaOnly() {
        for (PreviewMetrics.Event event : PreviewMetrics.Event.values()) {
            long[] values = new long[event.keys.length];
            String line = PreviewMetrics.format(event, 50, 2, values);
            assertTrue(line.matches("[VSC][0-9]{2}( [a-zA-Z][a-zA-Z0-9]{0,20}=-?[0-9]+){1,64}"));
            assertNull(PreviewMetrics.format(event, 50, 2, new long[values.length + 1]));
        }
        assertEquals("S03 t=5 seq=7 generation=2 length=3 result=4",
                PreviewMetrics.format(PreviewMetrics.Event.S03, 5, 7, 2, 3, 4));
    }
}
