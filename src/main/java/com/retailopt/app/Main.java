package com.retailopt.app;

import com.retailopt.algorithm.StockAllocator;
import com.retailopt.model.Priority;
import com.retailopt.model.ReplenishmentRequest;
import com.retailopt.service.DemandAnalysisService;
import com.retailopt.service.InventoryService;
import com.retailopt.service.RequestQueue;
import com.retailopt.util.SampleData;

import java.time.LocalDateTime;

public class Main {
    public static void main(String[] args) {
        var inventory = new InventoryService();
        var demand = new DemandAnalysisService();
        SampleData.load(inventory, demand);

        var queue = new RequestQueue();
        queue.submit(new ReplenishmentRequest(
                "S1",
                "P100",
                80,
                5,
                Priority.HIGH,
                35,
                LocalDateTime.now().plusHours(10)));
        queue.submit(new ReplenishmentRequest(
                "S2",
                "P100",
                50,
                2,
                Priority.NORMAL,
                12,
                LocalDateTime.now().plusDays(2)));

        var allocations = new StockAllocator(inventory).process(queue);
        System.out.println("Retail Stock Optimisation Demo");
        allocations.forEach(allocation -> System.out.printf(
                "Allocated %d %s from %s to %s%s%n",
                allocation.quantity(),
                allocation.productCode(),
                allocation.centreId(),
                allocation.storeId(),
                allocation.partial() ? " (partial)" : ""));
        System.out.println("Demand ranking: " + demand.rankProducts());
        System.out.println("Emerging demand: " + demand.emergingProducts());
        System.out.println("Remaining requests: " + queue.size());
    }
}
