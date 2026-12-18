package com.waenhancer.xposed.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class ContactLookupTest {
    @Test public void eitherSavedIdentityProtectsTheContact() {
        assertFalse(ContactLookup.confirmedUnsaved("pn", "lid", "pn"::equals));
        assertFalse(ContactLookup.confirmedUnsaved("pn", "lid", "lid"::equals));
        assertFalse(ContactLookup.confirmedUnsaved(null, "lid", "lid"::equals));
        assertTrue(ContactLookup.confirmedUnsaved(null, "lid", id -> false));
        assertTrue(ContactLookup.confirmedUnsaved("pn", "lid", id -> false));
    }

    @Test public void missingIdentityDoesNotBlockOrQuery() {
        assertFalse(ContactLookup.confirmedUnsaved(null, "", id -> { throw new AssertionError(); }));
    }

    @Test public void sameIdentityIsQueriedOnce() {
        var seen = new java.util.ArrayList<String>();
        assertTrue(ContactLookup.confirmedUnsaved("same", "same", id -> !seen.add(id)));
        assertEquals(1, seen.size());
    }
}
