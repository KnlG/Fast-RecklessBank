package com.fastreckless.bank.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CircularBufferTest {

    @Test
    void shouldInitiallyBeEmpty() {
        CircularBuffer<Integer> buffer =
                new CircularBuffer<>(3);

        assertEquals(0, buffer.size());
        assertEquals(3, buffer.capacity());
        assertTrue(buffer.newestFirst().isEmpty());
    }

    @Test
    void shouldReturnElementsNewestFirst() {
        CircularBuffer<Integer> buffer =
                new CircularBuffer<>(3);

        buffer.add(1);
        buffer.add(2);

        assertEquals(
                List.of(2, 1),
                buffer.newestFirst()
        );
    }

    @Test
    void shouldOverwriteOldestElement() {
        CircularBuffer<Integer> buffer =
                new CircularBuffer<>(3);

        buffer.add(1);
        buffer.add(2);
        buffer.add(3);
        buffer.add(4);

        assertEquals(3, buffer.size());

        assertEquals(
                List.of(4, 3, 2),
                buffer.newestFirst()
        );
    }

    @Test
    void shouldSupportMultipleWraparounds() {
        CircularBuffer<Integer> buffer =
                new CircularBuffer<>(3);

        for (int i = 1; i <= 100; i++) {
            buffer.add(i);
        }

        assertEquals(
                List.of(100, 99, 98),
                buffer.newestFirst()
        );
    }

    @Test
    void shouldSupportCapacityOfOne() {
        CircularBuffer<Integer> buffer =
                new CircularBuffer<>(1);

        buffer.add(1);
        buffer.add(2);

        assertEquals(List.of(2), buffer.newestFirst());
    }

    @Test
    void shouldRejectInvalidCapacity() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new CircularBuffer<>(0)
        );
    }

    @Test
    void shouldRejectNullElements() {
        CircularBuffer<Integer> buffer =
                new CircularBuffer<>(3);

        assertThrows(
                NullPointerException.class,
                () -> buffer.add(null)
        );

        assertEquals(0, buffer.size());
    }

    @Test
    void shouldReturnImmutableSnapshot() {
        CircularBuffer<Integer> buffer =
                new CircularBuffer<>(3);

        buffer.add(1);

        List<Integer> snapshot = buffer.newestFirst();

        buffer.add(2);

        assertEquals(List.of(1), snapshot);

        assertThrows(
                UnsupportedOperationException.class,
                () -> snapshot.add(3)
        );
    }
}