package com.retailopt.algorithm;

import com.retailopt.model.Allocation;
import com.retailopt.model.Priority;
import com.retailopt.model.ReplenishmentRequest;
import com.retailopt.service.DistributionNetwork;
import com.retailopt.service.InventoryService;
import com.retailopt.service.RequestQueue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

public class StockAllocator {
    private final InventoryService inventory;
    private final DistributionNetwork network;
    private final StockAllocationPlanner planner = new StockAllocationPlanner();
    private final LinkedList<Allocation> allocationHistory = new LinkedList<>();

    public StockAllocator(InventoryService inventory) {
        this(inventory, null);
    }

    public StockAllocator(InventoryService inventory, DistributionNetwork network) {
        this.inventory = inventory;
        this.network = network;
    }

    public Optional<Allocation> allocate(ReplenishmentRequest request) {
        if (request.fulfilled()) {
            return Optional.empty();
        }
        String bestCentre = null;
        int bestQuantity = 0;
        int bestDistance = Integer.MAX_VALUE;
        for (String centre : inventory.centresWith(request.productCode())) {
            int available = inventory.centreQuantity(centre, request.productCode());
            if (available == 0) {
                continue;
            }
            int distance = 0;
            if (network != null) {
                OptionalInt routeDistance = network.shortestDistance(request.storeId(), centre);
                if (routeDistance.isEmpty()) {
                    continue;
                }
                distance = routeDistance.getAsInt();
            }
            if (bestCentre == null || distance < bestDistance
                    || (distance == bestDistance && available > bestQuantity)
                    || (distance == bestDistance && available == bestQuantity
                            && centre.compareTo(bestCentre) < 0)) {
                bestCentre = centre;
                bestQuantity = available;
                bestDistance = distance;
            }
        }
        if (bestCentre == null) {
            return Optional.empty();
        }

        int sent = Math.min(bestQuantity, request.remaining());
        inventory.transferStock(bestCentre, request.storeId(), request.productCode(), sent);
        request.allocate(sent);
        Allocation allocation = new Allocation(
                request.id(), bestCentre, request.storeId(), request.productCode(), sent, !request.fulfilled());
        allocationHistory.addLast(allocation);
        return Optional.of(allocation);
    }

    public List<Allocation> process(RequestQueue requests) {
        requests.dynamicReprioritise();
        List<ReplenishmentRequest> pending = new ArrayList<>();
        while (requests.size() > 0) {
            pending.add(requests.next().orElseThrow());
        }
        List<Allocation> allocations = new ArrayList<>();

        try {
            for (ReplenishmentRequest request : makeProcessingPlan(pending)) {
                Optional<Allocation> next;
                do {
                    next = allocate(request);
                    next.ifPresent(allocations::add);
                } while (next.isPresent() && !request.fulfilled());
            }
        } finally {
            pending.stream().filter(request -> !request.fulfilled()).forEach(requests::submit);
        }
        return List.copyOf(allocations);
    }

    public List<Allocation> allocationHistory() {
        return List.copyOf(allocationHistory);
    }

    private List<ReplenishmentRequest> makeProcessingPlan(List<ReplenishmentRequest> requests) {
        Map<String, List<ReplenishmentRequest>> byProduct = new LinkedHashMap<>();
        for (ReplenishmentRequest request : requests) {
            byProduct.computeIfAbsent(request.productCode(), ignored -> new ArrayList<>()).add(request);
        }

        List<ReplenishmentRequest> order = new ArrayList<>();
        for (Map.Entry<String, List<ReplenishmentRequest>> productGroup : byProduct.entrySet()) {
            long available = 0;
            for (String centre : inventory.centresWith(productGroup.getKey())) {
                available += inventory.centreQuantity(centre, productGroup.getKey());
            }
            int remainingCapacity = (int) Math.min(available, Integer.MAX_VALUE);
            for (int priorityIndex = Priority.values().length - 1; priorityIndex >= 0; priorityIndex--) {
                Priority priority = Priority.values()[priorityIndex];
                List<ReplenishmentRequest> tier = productGroup.getValue().stream()
                        .filter(request -> request.priority() == priority)
                        .toList();
                if (tier.isEmpty()) {
                    continue;
                }
                long tierDemand = tier.stream().mapToLong(ReplenishmentRequest::remaining).sum();
                if (tierDemand <= remainingCapacity) {
                    order.addAll(tier);
                    remainingCapacity -= (int) tierDemand;
                    continue;
                }

                Set<String> fullySelected = planner.planFullRequests(tier, remainingCapacity);
                for (ReplenishmentRequest request : tier) {
                    if (fullySelected.contains(request.id())) {
                        order.add(request);
                        remainingCapacity -= request.remaining();
                    }
                }
                for (ReplenishmentRequest request : tier) {
                    if (!fullySelected.contains(request.id())) {
                        order.add(request);
                    }
                }
            }
        }
        return order;
    }
}
