package com.retailopt.algorithm;

import com.retailopt.model.ReplenishmentRequest;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public final class StockAllocationPlanner {
    private static final long MAX_TABLE_CELLS = 2_000_000;

    public Set<String> planFullRequests(List<ReplenishmentRequest> requests, int stockLimit) {
        if (stockLimit < 0) {
            throw new IllegalArgumentException("Stock limit cannot be negative");
        }
        long totalRequired = requests.stream().mapToLong(ReplenishmentRequest::remaining).sum();
        if (stockLimit >= totalRequired) {
            return requests.stream()
                    .map(ReplenishmentRequest::id)
                    .collect(Collectors.toUnmodifiableSet());
        }
        if (stockLimit == 0 || requests.isEmpty()) {
            return Set.of();
        }
        if ((long) (requests.size() + 1) * (stockLimit + 1L) > MAX_TABLE_CELLS) {
            return planInPriorityOrder(requests, stockLimit);
        }

        int requestCount = requests.size();
        long[][] bestValue = new long[requestCount + 1][stockLimit + 1];
        boolean[][] selected = new boolean[requestCount + 1][stockLimit + 1];
        for (int row = 1; row <= requestCount; row++) {
            ReplenishmentRequest request = requests.get(row - 1);
            int quantity = request.remaining();
            long value = requestValue(request);
            for (int stock = 0; stock <= stockLimit; stock++) {
                bestValue[row][stock] = bestValue[row - 1][stock];
                if (quantity <= stock) {
                    long candidate = bestValue[row - 1][stock - quantity] + value;
                    if (candidate > bestValue[row][stock]) {
                        bestValue[row][stock] = candidate;
                        selected[row][stock] = true;
                    }
                }
            }
        }

        Set<String> plan = new HashSet<>();
        int remainingStock = stockLimit;
        for (int row = requestCount; row > 0; row--) {
            if (selected[row][remainingStock]) {
                ReplenishmentRequest request = requests.get(row - 1);
                plan.add(request.id());
                remainingStock -= request.remaining();
            }
        }
        return Set.copyOf(plan);
    }

    private Set<String> planInPriorityOrder(List<ReplenishmentRequest> requests, int stockLimit) {
        List<String> plan = new ArrayList<>();
        int remainingStock = stockLimit;
        for (ReplenishmentRequest request : requests) {
            if (request.remaining() <= remainingStock) {
                plan.add(request.id());
                remainingStock -= request.remaining();
            }
        }
        return Set.copyOf(plan);
    }

    private long requestValue(ReplenishmentRequest request) {
        long hoursToDeadline = Math.max(0,
                Duration.between(LocalDateTime.now(), request.deadline()).toHours());
        long deadlineValue = Math.max(0, 72 - hoursToDeadline) * 100L;
        long demandValue = Math.min(request.expectedDailyDemand(), 99);
        long stockValue = request.expectedDailyDemand() == 0 ? 0
                : Math.max(0, 100 - (long) request.currentStock() * 100 / request.expectedDailyDemand());
        return request.priority().weight() * 100_000L + deadlineValue + demandValue + stockValue * 10L;
    }
}
