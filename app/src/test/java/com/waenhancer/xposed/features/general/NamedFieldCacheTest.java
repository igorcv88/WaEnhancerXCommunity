package com.waenhancer.xposed.features.general;

import org.junit.Test;
import static org.junit.Assert.*;

public class NamedFieldCacheTest {
    private static class Parent { private long timestamp; }
    private static class Child extends Parent {}
    private static class Other { private String timestamp; }

    @Test public void cacheKeyIncludesOwnerAndName() {
        var cache = new NamedFieldCache();
        assertTrue(cache.find(String.class, "timestamp") == null);
        var inherited = cache.find(Child.class, "timestamp");
        assertEquals(Parent.class, inherited.getDeclaringClass());
        assertTrue(inherited == cache.find(Child.class, "timestamp"));
        assertEquals(String.class, cache.find(Other.class, "timestamp").getType());
        assertTrue(cache.find(Child.class, "absent") == null);
    }
}
