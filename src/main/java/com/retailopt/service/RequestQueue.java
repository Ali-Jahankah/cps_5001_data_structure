package com.retailopt.service;

import com.retailopt.model.Priority;
import com.retailopt.model.ReplenishmentRequest;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;

/** Heap order combines declared priority, deadline, stock cover, demand and arrival. */
public class RequestQueue {
    private final PriorityQueue<ReplenishmentRequest> queue =
            new PriorityQueue<>(priorityComparator());

    public static Comparator<ReplenishmentRequest> priorityComparator() {
        return RequestQueue::comparePriority;
    }

    private static int comparePriority(
            ReplenishmentRequest first, ReplenishmentRequest second) {
        int result = Integer.compare(second.priority().weight(), first.priority().weight());
        if (result != 0) {
            return result;
        }
        result = first.deadline().compareTo(second.deadline());
        if (result != 0) {
            return result;
        }
        result = compareStockCover(first, second);
        if (result != 0) {
            return result;
        }
        result = Integer.compare(second.expectedDailyDemand(), first.expectedDailyDemand());
        if (result != 0) {
            return result;
        }
        result = first.created().compareTo(second.created());
        return result != 0 ? result : first.id().compareTo(second.id());
    }

    private static int compareStockCover(
            ReplenishmentRequest first, ReplenishmentRequest second) {
        long firstDemand = first.expectedDailyDemand();
        long secondDemand = second.expectedDailyDemand();
        if (firstDemand == 0 || secondDemand == 0) {
            return firstDemand == secondDemand ? 0 : (firstDemand == 0 ? 1 : -1);
        }
        long firstStock = (long) first.currentStock() + first.requested() - first.remaining();
        long secondStock = (long) second.currentStock() + second.requested() - second.remaining();
        long firstCover = firstStock * secondDemand;
        long secondCover = secondStock * firstDemand;
        return Long.compare(firstCover, secondCover);
    }

    public void submit(ReplenishmentRequest request) {
        queue.offer(Objects.requireNonNull(request, "Request is required"));
    }

    public Optional<ReplenishmentRequest> next() {
        return Optional.ofNullable(queue.poll());
    }

    public int size() {
        return queue.size();
    }

    public boolean cancel(String id) {
        return queue.removeIf(request -> request.id().equals(id));
    }

    public void dynamicReprioritise() {
        dynamicReprioritise(LocalDateTime.now(), Duration.ofHours(12));
    }

    public void dynamicReprioritise(LocalDateTime now, Duration urgencyWindow) {
        Objects.requireNonNull(now, "Current time is required");
        Objects.requireNonNull(urgencyWindow, "Urgency window is required");
        if (urgencyWindow.isNegative()) {
            throw new IllegalArgumentException("Urgency window cannot be negative");
        }

        LocalDateTime cutoff = now.plus(urgencyWindow);
        List<ReplenishmentRequest> requests = new ArrayList<>(queue);
        queue.clear();
        for (ReplenishmentRequest request : requests) {
            if (!request.deadline().isAfter(cutoff)
                    && request.priority() != Priority.URGENT) {
                request.reprioritise(Priority.URGENT);
            }
            queue.offer(request);
        }
    }

    public List<ReplenishmentRequest> snapshot() {
        return queue.stream().sorted(priorityComparator()).toList();
    }
}
