package com.fastreckless.bank.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Overwrites the oldest entry when full and returns immutable snapshots
 * in reverse insertion order. Callers must synchronize concurrent access.
 */
public final class CircularBuffer<T> {

    private final Object[] elements;

    private int nextIndex;
    private int size;

    public CircularBuffer(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException(
                    "Capacity must be positive"
            );
        }

        this.elements = new Object[capacity];
    }

    public void add(T element) {
        Objects.requireNonNull(element);

        elements[nextIndex] = element;

        nextIndex = (nextIndex + 1) % elements.length;

        if (size < elements.length) {
            size++;
        }
    }

    public List<T> newestFirst() {
        List<T> result = new ArrayList<>(size);

        for (int i = 0; i < size; i++) {
            int index = (
                    nextIndex - 1 - i + elements.length
            ) % elements.length;

            result.add(elementAt(index));
        }

        return List.copyOf(result);
    }

    public int size() {
        return size;
    }

    public int capacity() {
        return elements.length;
    }

    @SuppressWarnings("unchecked")
    private T elementAt(int index) {
        return (T) elements[index];
    }
}
