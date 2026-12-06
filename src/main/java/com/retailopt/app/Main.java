package com.retailopt.app;

import com.retailopt.algorithm.StockAllocator;
import com.retailopt.model.Priority;
import com.retailopt.model.ReplenishmentRequest;
import com.retailopt.service.DemandAnalysisService;
import com.retailopt.service.DistributionNetwork;
import com.retailopt.service.InventoryService;
import com.retailopt.service.RequestQueue;
import com.retailopt.util.SampleData;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.time.LocalDateTime;
import java.util.Arrays;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        boolean largeSample = Arrays.asList(args).contains("--large");
        InventoryService inventory = new InventoryService();
        DemandAnalysisService demand = new DemandAnalysisService();
        DistributionNetwork network;
        if (largeSample) {
            SampleData.loadLarge(inventory, demand, 1_000, 200, 10);
            network = SampleData.network(10, 200);
        } else {
            SampleData.load(inventory, demand);
            network = SampleData.network();
        }
        RequestQueue requests = new RequestQueue();

        if (Arrays.asList(args).contains("--gui")) {
            if (GraphicsEnvironment.isHeadless()) {
                System.err.println("The graphical application requires a desktop display.");
                return;
            }
            SampleData.seedReplenishmentRequests(requests, inventory, demand);
            SwingUtilities.invokeLater(() ->
                    new RetailStockFrame(inventory, demand, requests, network).setVisible(true));
        } else if (Arrays.asList(args).contains("--interactive")) {
            new InteractiveConsole(inventory, demand, requests, network).run();
        } else {
            runDemo(inventory, demand, requests, largeSample);
        }
    }

    private static void runDemo(
            InventoryService inventory, DemandAnalysisService demand,
            RequestQueue requests, boolean largeSample) {
        String product = largeSample ? "P0000" : "P100";
        String firstStore = largeSample ? "S001" : "S1";
        String secondStore = largeSample ? "S002" : "S2";
        requests.submit(new ReplenishmentRequest(
                firstStore, product, 80, 5, Priority.HIGH, 35, LocalDateTime.now().plusHours(10)));
        requests.submit(new ReplenishmentRequest(
                secondStore, product, 50, 2, Priority.NORMAL, 12, LocalDateTime.now().plusDays(2)));
        var allocations = new StockAllocator(inventory).process(requests);
        System.out.println("Retail Stock Optimisation Demo");
        allocations.forEach(allocation -> System.out.printf(
                "Allocated %d %s from %s to %s%s%n",
                allocation.quantity(), allocation.productCode(), allocation.centreId(), allocation.storeId(),
                allocation.partial() ? " (partial)" : ""));
        System.out.println("Demand ranking: " + demand.rankProducts());
        System.out.println("Emerging demand: " + demand.emergingProducts());
        System.out.println("Remaining requests: " + requests.size());
    }
}
