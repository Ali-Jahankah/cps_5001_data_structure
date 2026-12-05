package com.retailopt.algorithm;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Stable O(n log n) merge sort used to make ranking algorithm explicit. */
public final class MergeSort {
    private MergeSort() {
    }

    public static <T> List<T> sort(List<T> input, Comparator<T> comparator) {
        if (input.size() < 2) {
            return new ArrayList<>(input);
        }

        int middle = input.size() / 2;
        var left = sort(input.subList(0, middle), comparator);
        var right = sort(input.subList(middle, input.size()), comparator);
        var output = new ArrayList<T>();
        int leftIndex = 0;
        int rightIndex = 0;

        while (leftIndex < left.size() && rightIndex < right.size()) {
            if (comparator.compare(left.get(leftIndex), right.get(rightIndex)) <= 0) {
                output.add(left.get(leftIndex++));
            } else {
                output.add(right.get(rightIndex++));
            }
        }
        while (leftIndex < left.size()) {
            output.add(left.get(leftIndex++));
        }
        while (rightIndex < right.size()) {
            output.add(right.get(rightIndex++));
        }
        return output;
    }
}
