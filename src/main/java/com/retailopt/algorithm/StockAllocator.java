package com.retailopt.algorithm;

import com.retailopt.model.Allocation;
import com.retailopt.model.ReplenishmentRequest;
import com.retailopt.service.InventoryService;
import com.retailopt.service.RequestQueue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Greedy, multi-constraint allocator. Each request is already heap-prioritised. */
public class StockAllocator {
    private final InventoryService inventory;

    public StockAllocator(InventoryService inventory) {
        this.inventory = inventory;
    }

    public Optional<Allocation> allocate(ReplenishmentRequest request) {
        if (request.fulfilled()) {
            return Optional.empty();
        }

        String best = null;
        int highest = 0;
        for (String centre : inventory.centresWith(request.productCode())) {
            int available = inventory.centreQuantity(centre, request.productCode());
            if (available > highest
                    || (available == highest && available > 0 && centre.compareTo(best) < 0)) {
                highest = available;
                best = centre;
            }
        }
        if (best == null) {
            return Optional.empty();
        }

        int sent = Math.min(highest, request.remaining());
        inventory.transferStock(best, request.storeId(), request.productCode(), sent);
        request.allocate(sent);
        return Optional.of(new Allocation(
                request.id(),
                best,
                request.storeId(),
                request.productCode(),
                sent,
                !request.fulfilled()));
    }

    public List<Allocation> process(RequestQueue queue) {
        queue.dynamicReprioritise();
        List<Allocation> result = new ArrayList<>();
        int requestCount = queue.size();
        for (int i = 0; i < requestCount; i++) {
            ReplenishmentRequest request = queue.next().orElseThrow();
            Optional<Allocation> next;
            do {
                next = allocate(request);
                next.ifPresent(result::add);
            } while (next.isPresent() && !request.fulfilled());
            if (!request.fulfilled()) {
                queue.submit(request);
            }
        }
        return result;
    }
}
