package com.retailopt.model;

import java.time.LocalDateTime;
import java.util.UUID;

public final class ReplenishmentRequest {
    private final String id = UUID.randomUUID().toString();
    private final String storeId;
    private final String productCode;
    private final int requested;
    private final int currentStock;
    private final int expectedDailyDemand;
    private int remaining;
    private Priority priority;
    private final LocalDateTime created;
    private final LocalDateTime deadline;

    public ReplenishmentRequest(
            String storeId,
            String productCode,
            int requested,
            int currentStock,
            Priority priority,
            int expectedDailyDemand,
            LocalDateTime deadline) {
        if (storeId == null || storeId.isBlank()) {
            throw new IllegalArgumentException("Store id is required");
        }
        if (productCode == null || productCode.isBlank()) {
            throw new IllegalArgumentException("Product code is required");
        }
        if (requested <= 0) {
            throw new IllegalArgumentException("Requested quantity must be positive");
        }
        if (currentStock < 0) {
            throw new IllegalArgumentException("Current stock cannot be negative");
        }
        if (expectedDailyDemand < 0) {
            throw new IllegalArgumentException("Expected demand cannot be negative");
        }
        if (priority == null) {
            throw new IllegalArgumentException("Priority is required");
        }
        if (deadline == null) {
            throw new IllegalArgumentException("Deadline is required");
        }

        this.storeId = storeId;
        this.productCode = productCode;
        this.requested = requested;
        this.remaining = requested;
        this.currentStock = currentStock;
        this.priority = priority;
        this.expectedDailyDemand = expectedDailyDemand;
        this.deadline = deadline;
        this.created = LocalDateTime.now();
    }

    public String id() {
        return id;
    }

    public String storeId() {
        return storeId;
    }

    public String productCode() {
        return productCode;
    }

    public int requested() {
        return requested;
    }

    public int currentStock() {
        return currentStock;
    }

    public int expectedDailyDemand() {
        return expectedDailyDemand;
    }

    public int remaining() {
        return remaining;
    }

    public Priority priority() {
        return priority;
    }

    public LocalDateTime created() {
        return created;
    }

    public LocalDateTime deadline() {
        return deadline;
    }

    public void allocate(int quantity) {
        if (quantity <= 0 || quantity > remaining) {
            throw new IllegalArgumentException(
                    "Allocation must be positive and no greater than remaining quantity");
        }
        remaining -= quantity;
    }

    public void reprioritise(Priority priority) {
        if (priority == null) {
            throw new IllegalArgumentException("Priority is required");
        }
        this.priority = priority;
    }

    public boolean fulfilled() {
        return remaining == 0;
    }
}
