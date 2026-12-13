package com.waenhancer.xposed.core.devkit;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class EditTimestampFieldTest {
    private static class Info {
        int A00;
        private long renamed;
        long other;
        static long shared;
    }
    private long unrelated;

    @Test public void acceptsRepeatedReferencesOnlyToTheSameCandidate() throws Exception {
        var target = Info.class.getDeclaredField("renamed");
        assertEquals(target, EditTimestampField.unique(Info.class, Arrays.asList(
                Info.class.getDeclaredField("A00"), target, Info.class.getDeclaredField("shared"),
                getClass().getDeclaredField("unrelated"), Info.class.getDeclaredField("renamed"))));
    }

    @Test(expected = NoSuchFieldException.class)
    public void rejectsTwoDistinctLongs() throws Exception {
        EditTimestampField.unique(Info.class, Arrays.asList(
                Info.class.getDeclaredField("renamed"), Info.class.getDeclaredField("other")));
    }

    @Test(expected = NoSuchFieldException.class)
    public void rejectsMissingCandidate() throws Exception {
        EditTimestampField.unique(Info.class, Arrays.asList(Info.class.getDeclaredField("A00"),
                Info.class.getDeclaredField("shared"), getClass().getDeclaredField("unrelated")));
    }
}
