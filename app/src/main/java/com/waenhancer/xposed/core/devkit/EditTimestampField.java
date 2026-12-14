package com.waenhancer.xposed.core.devkit;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

final class EditTimestampField {
    private EditTimestampField() {}

    /** DEX offsets 46..54 write A01 to edited_timestamp; 57..65 write A02 to sender_timestamp. */
    static Field verifiedPair(Class<?> owner, Iterable<Field> references) throws NoSuchFieldException {
        Field edited = null;
        boolean sender = false;
        for (Field field : references) {
            if (field.getDeclaringClass() != owner || field.getType() != long.class
                    || Modifier.isStatic(field.getModifiers())) continue;
            if ("A01".equals(field.getName())) edited = field;
            else if ("A02".equals(field.getName())) sender = true;
            else throw new NoSuchFieldException("Unexpected edit timestamp reference");
        }
        if (edited == null || !sender) throw new NoSuchFieldException("Incomplete edit timestamp pair");
        return edited;
    }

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
