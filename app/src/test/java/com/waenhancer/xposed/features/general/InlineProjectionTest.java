package com.waenhancer.xposed.features.general;

import org.junit.Test;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class InlineProjectionTest {
    @Test public void prefixesDeleteAndRefreshNeverFilterThePreviousProjection() {
        List<String> base = Arrays.asList("Importante", "Imposto", "Outro");
        InlineProjection p = new InlineProjection(base);
        List<?> rows = base;
        for (String prefix : new String[]{"imp","impor","import","importa","importan","importante","imp"}) {
            rows = p.project(p.edit(), rows, x -> HomeInlineSearchMatcher.matches(prefix, (String)x, "", ""));
            assertTrue(rows.contains("Importante"));
        }
        assertEquals(2, rows.size());
        assertSame(base, p.project(p.edit(), rows, null));
    }

    @Test public void stalePublicationAndCloseCannotOverwriteHostRefresh() {
        List<String> base = Arrays.asList("A","B"), refresh = Arrays.asList("B","C");
        InlineProjection p = new InlineProjection(base);
        long old = p.edit();
        List<?> result = p.project(p.edit(), base, x -> false);
        assertTrue(result.isEmpty());
        assertNull(p.project(old, result, x -> true));
        assertSame(refresh, p.restore(refresh));
        p.replace(refresh);
        assertNull(p.project(old, refresh, x -> true));
        assertSame(refresh, p.restore(p.project(p.edit(), refresh, x -> true)));
    }
}
