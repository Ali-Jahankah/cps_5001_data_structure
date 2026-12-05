package com.retailopt.app;

import com.retailopt.model.Priority;
import com.retailopt.model.ReplenishmentRequest;
import com.retailopt.service.RequestQueue;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Queue;

/** Reproducible median comparison of heap, batch-sort and FIFO request processing. */
public final class Benchmark {
    private static final int[] SIZES = {1_000, 10_000, 50_000};
    private static final int WARMUP_RUNS = 2;
    private static final int MEASURED_RUNS = 7;

    private Benchmark() {
    }

    public static void main(String[] args) {
        System.out.println(
                "Requests | Heap median ms | Sort-batch median ms | FIFO median ms | "
                        + "Heap urgent share (top 10%) | FIFO urgent share (top 10%)");
        for (int size : SIZES) {
            List<ReplenishmentRequest> requests = workload(size);
            for (int i = 0; i < WARMUP_RUNS; i++) {
                processHeap(requests);
                processSortedBatch(requests);
                processFifo(requests);
            }

            long heapMedian = medianTime(requests, Benchmark::processHeap);
            long sortMedian = medianTime(requests, Benchmark::processSortedBatch);
            long fifoMedian = medianTime(requests, Benchmark::processFifo);
            System.out.printf(
                    "%d | %.3f | %.3f | %.3f | %.1f%% | %.1f%%%n",
                    size,
                    toMillis(heapMedian),
                    toMillis(sortMedian),
                    toMillis(fifoMedian),
                    urgentShare(requests, true),
                    urgentShare(requests, false));
        }
    }

    private static List<ReplenishmentRequest> workload(int size) {
        List<ReplenishmentRequest> requests = new ArrayList<>(size);
        LocalDateTime base = LocalDateTime.of(2026, 1, 1, 0, 0);
        Priority[] priorities = Priority.values();
        for (int i = 0; i < size; i++) {
            requests.add(new ReplenishmentRequest(
                    "S" + (i % 500),
                    "P" + (i % 100),
                    1 + i % 80,
                    i % 60,
                    priorities[(i * 37) % priorities.length],
                    1 + (i * 13) % 70,
                    base.plusHours((i * 19L) % 96 - 12)));
        }
        return requests;
    }

    private static long medianTime(
            List<ReplenishmentRequest> requests, Processor processor) {
        long[] elapsed = new long[MEASURED_RUNS];
        for (int run = 0; run < MEASURED_RUNS; run++) {
            long start = System.nanoTime();
            processor.process(requests);
            elapsed[run] = System.nanoTime() - start;
        }
        Arrays.sort(elapsed);
        return elapsed[elapsed.length / 2];
    }

    private static void processHeap(List<ReplenishmentRequest> requests) {
        RequestQueue queue = new RequestQueue();
        requests.forEach(queue::submit);
        while (queue.next().isPresent()) {
        }
    }

    private static void processSortedBatch(List<ReplenishmentRequest> requests) {
        List<ReplenishmentRequest> sorted = new ArrayList<>(requests);
        sorted.sort(RequestQueue.priorityComparator());
    }

    private static void processFifo(List<ReplenishmentRequest> requests) {
        Queue<ReplenishmentRequest> queue = new ArrayDeque<>(requests);
        while (queue.poll() != null) {
        }
    }

    private static double urgentShare(
            List<ReplenishmentRequest> requests, boolean prioritised) {
        List<ReplenishmentRequest> ordered = new ArrayList<>(requests);
        Comparator<ReplenishmentRequest> order = RequestQueue.priorityComparator();
        if (prioritised) {
            ordered.sort(order);
        }

        int sampleSize = Math.max(1, requests.size() / 10);
        long urgentCount = ordered.subList(0, sampleSize).stream()
                .filter(request -> request.priority() == Priority.URGENT)
                .count();
        return urgentCount * 100.0 / sampleSize;
    }

    private static double toMillis(long nanos) {
        return nanos / 1_000_000.0;
    }

    @FunctionalInterface
    private interface Processor {
        void process(List<ReplenishmentRequest> requests);
    }
}
