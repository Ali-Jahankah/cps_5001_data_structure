package com.retailopt.service;

import com.retailopt.model.Priority;
import com.retailopt.model.ReplenishmentRequest;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;

/** Applies operational events to the affected inventory and request records. */
public class OperationsService {
    public record InventoryEvent(
            LocalDateTime time,
            String operation,
            String centreId,
            String productCode,
            int quantityChange) {
    }

    private final InventoryService inventory;
    private final RequestQueue requests;
    private final Deque<StockChange> undoStack = new ArrayDeque<>();
    private final LinkedList<InventoryEvent> eventHistory = new LinkedList<>();

    public OperationsService(InventoryService inventory, RequestQueue requests) {
        this.inventory = Objects.requireNonNull(inventory, "Inventory is required");
        this.requests = Objects.requireNonNull(requests, "Request queue is required");
    }

    public void receiveDelivery(String centre, String product, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Delivery quantity must be positive");
        }
        inventory.updateCentreStock(centre, product, quantity);
        undoStack.push(new StockChange(centre, product, quantity));
        eventHistory.addLast(new InventoryEvent(LocalDateTime.now(), "Delivery", centre, product, quantity));
    }

    public void markUnavailable(String centre, String product) {
        inventory.updateCentreStock(centre, product, 0);
        int quantity = inventory.centreQuantity(centre, product);
        if (quantity > 0) {
            inventory.updateCentreStock(centre, product, -quantity);
            undoStack.push(new StockChange(centre, product, -quantity));
            eventHistory.addLast(new InventoryEvent(LocalDateTime.now(), "Marked unavailable",
                    centre, product, -quantity));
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

    public boolean undoLastInventoryChange() {
        if (undoStack.isEmpty()) {
            return false;
        }
        StockChange change = undoStack.peek();
        inventory.updateCentreStock(change.centre(), change.product(), Math.negateExact(change.quantityChange()));
        undoStack.pop();
        eventHistory.addLast(new InventoryEvent(LocalDateTime.now(), "Undo", change.centre(),
                change.product(), Math.negateExact(change.quantityChange())));
        return true;
    }

    public List<String> eventHistory() {
        return eventHistory.stream()
                .map(event -> switch (event.operation()) {
                    case "Delivery" -> "Delivery +" + event.quantityChange() + " "
                            + event.productCode() + " at " + event.centreId();
                    case "Marked unavailable" -> "Unavailable " + event.productCode()
                            + " at " + event.centreId();
                    default -> "Undo " + event.productCode() + " at " + event.centreId();
                })
                .toList();
    }

    public List<InventoryEvent> inventoryEvents() {
        return List.copyOf(eventHistory);
    }

    private record StockChange(String centre, String product, int quantityChange) {
    }
}
