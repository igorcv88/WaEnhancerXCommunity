package com.waenhancer;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class UpdateUserScopeTest {
    @Test public void sameUidOnly() {
        assertEquals(0, UpdateUserScope.resolve(10123, 10123));
        assertEquals(10, UpdateUserScope.resolve(1010123, 1010123));
        assertEquals(-1, UpdateUserScope.resolve(10123, 1010123));
        assertEquals(-1, UpdateUserScope.resolve(10123, 10124));
        assertEquals(-1, UpdateUserScope.resolve(-1, -1));
    }
}
