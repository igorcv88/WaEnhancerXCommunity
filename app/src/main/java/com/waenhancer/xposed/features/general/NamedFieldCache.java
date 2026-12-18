package com.waenhancer.xposed.features.general;

import java.lang.reflect.Field;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Cache structural misses only. An access error during discovery remains retryable. */
final class NamedFieldCache {
    private record Key(Class<?> owner, String name) {}
    private final ConcurrentHashMap<Key, Optional<Field>> entries = new ConcurrentHashMap<>();

    Field find(Class<?> owner, String name) {
        if (owner == null || name == null) return null;
        return entries.computeIfAbsent(new Key(owner, name), NamedFieldCache::resolve).orElse(null);
    }

    private static Optional<Field> resolve(Key key) {
        for (Class<?> type = key.owner(); type != null && type != Object.class; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(key.name());
                field.setAccessible(true);
                return Optional.of(field);
            } catch (NoSuchFieldException missing) {
                // Continue with the parent in the same loader.
            }
        }
        return Optional.empty();
    }
}
