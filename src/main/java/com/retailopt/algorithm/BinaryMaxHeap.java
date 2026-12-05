package com.retailopt.algorithm;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

public final class BinaryMaxHeap<T> {
    private final ArrayList<T> items = new ArrayList<>();
    private final Comparator<? super T> comparator;

    public BinaryMaxHeap(Comparator<? super T> comparator) {
        this.comparator = Objects.requireNonNull(comparator, "Comparator is required");
    }

    public void add(T item) {
        items.add(Objects.requireNonNull(item, "Heap item is required"));
        moveUp(items.size() - 1);
    }

    public Optional<T> peekMax() {
        return items.isEmpty() ? Optional.empty() : Optional.of(items.getFirst());
    }

    public T removeMax() {
        if (items.isEmpty()) {
            throw new NoSuchElementException("Heap is empty");
        }
        T maximum = items.getFirst();
        T last = items.removeLast();
        if (!items.isEmpty()) {
            items.set(0, last);
            moveDown(0);
        }
        return maximum;
    }

    public int size() {
        return items.size();
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    private void moveUp(int index) {
        while (index > 0) {
            int parent = (index - 1) / 2;
            if (comparator.compare(items.get(index), items.get(parent)) <= 0) {
                return;
            }
            swap(index, parent);
            index = parent;
        }
    }

    private void moveDown(int index) {
        while (true) {
            int left = index * 2 + 1;
            int right = left + 1;
            int larger = index;
            if (left < items.size() && comparator.compare(items.get(left), items.get(larger)) > 0) {
                larger = left;
            }
            if (right < items.size() && comparator.compare(items.get(right), items.get(larger)) > 0) {
                larger = right;
            }
            if (larger == index) {
                return;
            }
            swap(index, larger);
            index = larger;
        }
    }

    private void swap(int first, int second) {
        T item = items.get(first);
        items.set(first, items.get(second));
        items.set(second, item);
    }
}
