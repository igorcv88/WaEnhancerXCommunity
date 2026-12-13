package com.waenhancer.xposed.core.devkit;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

final class EditTimestampField {
    private EditTimestampField() {}

    static Field unique(Class<?> owner, Iterable<Field> references) throws NoSuchFieldException {
        Field selected = null;
        for (Field field : references) {
            if (field.getDeclaringClass() != owner || field.getType() != long.class
                    || Modifier.isStatic(field.getModifiers())) continue;
            if (selected != null && !selected.equals(field)) {
                throw new NoSuchFieldException("Ambiguous edit timestamp");
            }
            selected = field;
        }
        if (selected == null) throw new NoSuchFieldException("Missing edit timestamp");
        return selected;
    }
}
