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

    private static class Audited { int A00; long A01; long A02; }

    @Test public void verifiedWriterUsesEditInsteadOfSenderTime() throws Exception {
        var edit = Audited.class.getDeclaredField("A01");
        var sender = Audited.class.getDeclaredField("A02");
        assertEquals(edit, EditTimestampField.verifiedPair(Audited.class,
                Arrays.asList(sender, Audited.class.getDeclaredField("A00"), edit, sender)));
    }

    @Test(expected = NoSuchFieldException.class)
    public void sameNamesWithoutEvidenceRemainAmbiguous() throws Exception {
        EditTimestampField.unique(Audited.class, Arrays.asList(Audited.class.getDeclaredFields()));
    }

    @Test(expected = NoSuchFieldException.class)
    public void incompletePairRejectsSenderOnly() throws Exception {
        EditTimestampField.verifiedPair(Audited.class, Arrays.asList(Audited.class.getDeclaredField("A02")));
    }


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
