package com.retailopt.service;

import com.retailopt.model.Priority;
import com.retailopt.model.ReplenishmentRequest;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/** Applies operational events to the affected inventory and request records. */
public class OperationsService {
    private final InventoryService inventory;
    private final RequestQueue requests;

    public OperationsService(InventoryService inventory, RequestQueue requests) {
        this.inventory = Objects.requireNonNull(inventory, "Inventory is required");
        this.requests = Objects.requireNonNull(requests, "Request queue is required");
    }

    public void receiveDelivery(String centre, String product, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Delivery quantity must be positive");
        }
        inventory.updateCentreStock(centre, product, quantity);
    }

    public void markUnavailable(String centre, String product) {
        inventory.updateCentreStock(centre, product, 0);
        int quantity = inventory.centreQuantity(centre, product);
        if (quantity > 0) {
            inventory.updateCentreStock(centre, product, -quantity);
        }
    }

    public void submitUrgent(ReplenishmentRequest request) {
        Objects.requireNonNull(request, "Request is required").reprioritise(Priority.URGENT);
        requests.submit(request);
    }

    public boolean cancelRequest(String id) {
        return requests.cancel(id);
    }

    public void refreshPriorities(LocalDateTime now, Duration urgencyWindow) {
        requests.dynamicReprioritise(now, urgencyWindow);
    }
}
