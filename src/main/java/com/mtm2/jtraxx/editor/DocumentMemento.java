package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The state of a whole {@link TrackDocument} at one moment, by value.
 *
 * <p>The object graph is walked by reflection over the mutable classes of {@code domain.track}, so a field added to
 * the model is covered without touching this class. Objects keep their identity when state is restored: a box that is
 * selected stays selected after an undo. Records and strings are immutable and are kept by reference.
 */
final class DocumentMemento {
    private static final String DOMAIN_PACKAGE = TrackDocument.class.getPackageName();
    private static final Map<Class<?>, Field[]> FIELDS = new ConcurrentHashMap<>();

    /** Domain object to its field values, or list to its elements. Arrays are stored as copies. */
    private final IdentityHashMap<Object, Object[]> nodes;

    private DocumentMemento(IdentityHashMap<Object, Object[]> nodes) {
        this.nodes = nodes;
    }

    static DocumentMemento capture(TrackDocument document) {
        IdentityHashMap<Object, Object[]> nodes = new IdentityHashMap<>();
        List<Object> pending = new ArrayList<>();
        pending.add(document);
        while (!pending.isEmpty()) {
            Object node = pending.remove(pending.size() - 1);
            if (nodes.containsKey(node)) {
                continue;
            }
            Object[] state;
            if (node instanceof List<?> list) {
                state = list.toArray();
            } else {
                Field[] fields = fieldsOf(node.getClass());
                state = new Object[fields.length];
                for (int i = 0; i < fields.length; i++) {
                    state[i] = get(fields[i], node);
                }
            }
            for (int i = 0; i < state.length; i++) {
                if (isNode(state[i])) {
                    pending.add(state[i]);
                } else {
                    state[i] = copyArray(state[i]);
                }
            }
            nodes.put(node, state);
        }
        return new DocumentMemento(nodes);
    }

    /** What changed between two captures of the same document, or {@code null} when nothing did. */
    static Change difference(DocumentMemento before, DocumentMemento after) {
        IdentityHashMap<Object, Object[]> old = new IdentityHashMap<>();
        IdentityHashMap<Object, Object[]> now = new IdentityHashMap<>();
        before.nodes.forEach((node, state) -> {
            Object[] later = after.nodes.get(node);
            if (later != null && !same(state, later)) {
                old.put(node, state);
                now.put(node, later);
            }
        });
        return old.isEmpty() ? null : new Change(old, now);
    }

    /** One reversible change. */
    record Change(IdentityHashMap<Object, Object[]> before, IdentityHashMap<Object, Object[]> after) {
        void undo() {
            before.forEach(DocumentMemento::restore);
        }

        void redo() {
            after.forEach(DocumentMemento::restore);
        }
    }

    @SuppressWarnings("unchecked")
    private static void restore(Object node, Object[] state) {
        if (node instanceof List<?> list) {
            ((List<Object>) list).clear();
            for (Object value : state) {
                ((List<Object>) list).add(copyArray(value));
            }
            return;
        }
        Field[] fields = fieldsOf(node.getClass());
        for (int i = 0; i < fields.length; i++) {
            Object value = state[i];
            if (!Modifier.isFinal(fields[i].getModifiers())) {
                set(fields[i], node, copyArray(value));
            } else if (value != null && value.getClass().isArray()) {
                System.arraycopy(value, 0, get(fields[i], node), 0, Array.getLength(value));
            }
        }
    }

    private static boolean isNode(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof List<?>) {
            return value instanceof ArrayList<?>;
        }
        Class<?> type = value.getClass();
        return !type.isRecord() && !type.isEnum() && !type.isArray()
                && type.getPackageName().equals(DOMAIN_PACKAGE)
                && !(value instanceof Enum<?>);
    }

    private static boolean same(Object[] a, Object[] b) {
        if (a.length != b.length) {
            return false;
        }
        for (int i = 0; i < a.length; i++) {
            if (a[i] == b[i]) {
                continue;
            }
            // Two different nodes are a change even when they hold equal values.
            if (isNode(a[i]) || isNode(b[i]) || !Arrays.deepEquals(new Object[] {a[i]}, new Object[] {b[i]})) {
                return false;
            }
        }
        return true;
    }

    private static Object copyArray(Object value) {
        if (value == null || !value.getClass().isArray()) {
            return value;
        }
        int length = Array.getLength(value);
        Object copy = Array.newInstance(value.getClass().getComponentType(), length);
        if (value instanceof Object[] elements) {
            for (int i = 0; i < length; i++) {
                Array.set(copy, i, copyArray(elements[i]));
            }
        } else {
            System.arraycopy(value, 0, copy, 0, length);
        }
        return copy;
    }

    private static Field[] fieldsOf(Class<?> type) {
        return FIELDS.computeIfAbsent(type, key -> {
            Field[] fields = Arrays.stream(key.getDeclaredFields())
                    .filter(field -> !Modifier.isStatic(field.getModifiers()))
                    .toArray(Field[]::new);
            for (Field field : fields) {
                field.setAccessible(true);
            }
            return fields;
        });
    }

    private static Object get(Field field, Object target) {
        try {
            return field.get(target);
        } catch (IllegalAccessException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void set(Field field, Object target, Object value) {
        try {
            field.set(target, value);
        } catch (IllegalAccessException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
