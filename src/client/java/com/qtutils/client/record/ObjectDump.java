package com.qtutils.client.record;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Writes any object as one line of text by walking its fields, so that a packet nobody wrote a
 * reader for is still recorded in full. No game code: game types that need their own wording are
 * handled by the function passed in.
 */
public final class ObjectDump {

    private static final int MAX_DEPTH = 6;
    private static final int MAX_ITEMS = 100;
    private static final int MAX_STRING = 2_000;
    private static final int MAX_LINE = 12_000;
    private static final int SHOWN_PRIMITIVES = 32;

    private final Function<Object, String> special;
    private final StringBuilder out = new StringBuilder();
    private final Set<Object> open = Collections.newSetFromMap(new IdentityHashMap<>());

    private ObjectDump(Function<Object, String> special) {
        this.special = special;
    }

    /**
     * Describes an object.
     *
     * @param value   the object, or {@code null}
     * @param special gives the text for a type that needs its own wording, or {@code null} to walk
     *                its fields
     * @return the text, cut short if it is very long
     */
    public static String describe(Object value, Function<Object, String> special) {
        ObjectDump dump = new ObjectDump(special);
        dump.add(value, 0);
        if (dump.out.length() > MAX_LINE) {
            dump.out.setLength(MAX_LINE);
            dump.out.append("...");
        }
        return dump.out.toString();
    }

    private void add(Object value, int depth) {
        if (out.length() > MAX_LINE) return;
        if (value == null) {
            out.append("null");
            return;
        }
        String own = special.apply(value);
        if (own != null) {
            out.append(cut(own));
            return;
        }
        if (value instanceof CharSequence || value instanceof Number || value instanceof Boolean
                || value instanceof Character) {
            out.append(cut(value.toString()));
        } else if (value instanceof Enum<?> constant) {
            out.append(constant.name());
        } else if (value instanceof Optional<?> optional) {
            add(optional.orElse(null), depth);
        } else if (value.getClass().isArray()) {
            addArray(value, depth);
        } else if (depth >= MAX_DEPTH) {
            out.append("..");
        } else if (!open.add(value)) {
            out.append("(loop)");
        } else {
            if (value instanceof Collection<?> collection) {
                addList(collection, depth);
            } else if (value instanceof Map<?, ?> map) {
                addList(map.entrySet(), depth);
            } else if (value instanceof Map.Entry<?, ?> entry) {
                add(entry.getKey(), depth + 1);
                out.append('=');
                add(entry.getValue(), depth + 1);
            } else if (value.getClass().getName().startsWith("java.")) {
                out.append(cut(value.toString()));
            } else {
                addFields(value, depth);
            }
            open.remove(value);
        }
    }

    private void addList(Collection<?> items, int depth) {
        out.append('[');
        int count = 0;
        for (Object item : items) {
            if (count == MAX_ITEMS || out.length() > MAX_LINE) {
                out.append(", +").append(items.size() - count);
                break;
            }
            if (count++ > 0) out.append(", ");
            add(item, depth + 1);
        }
        out.append(']');
    }

    //Long number arrays are raw data, so only their length is kept
    private void addArray(Object array, int depth) {
        int length = Array.getLength(array);
        Class<?> type = array.getClass().getComponentType();
        if (type.isPrimitive() && (type == byte.class || length > SHOWN_PRIMITIVES)) {
            out.append(type.getSimpleName()).append('[').append(length).append(']');
            return;
        }
        List<Object> items = new ArrayList<>(length);
        for (int i = 0; i < length; i++) items.add(Array.get(array, i));
        addList(items, depth);
    }

    private void addFields(Object value, int depth) {
        String name = value.getClass().getSimpleName();
        out.append(name).append('{');
        boolean first = true;
        for (Class<?> type = value.getClass(); type != null && type != Object.class && type != Record.class;
             type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) continue;
                if (!first) out.append(", ");
                first = false;
                out.append(field.getName()).append('=');
                try {
                    field.setAccessible(true);
                    add(field.get(value), depth + 1);
                } catch (ReflectiveOperationException | RuntimeException exception) {
                    out.append('?');
                }
            }
        }
        out.append('}');
    }

    private static String cut(String text) {
        return text.length() <= MAX_STRING ? text : text.substring(0, MAX_STRING) + "...";
    }
}
