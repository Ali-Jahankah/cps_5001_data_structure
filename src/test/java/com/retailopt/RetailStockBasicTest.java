package com.retailopt;

import com.retailopt.algorithm.StockAllocator;
import com.retailopt.model.DistributionCentre;
import com.retailopt.model.Priority;
import com.retailopt.model.Product;
import com.retailopt.model.ReplenishmentRequest;
import com.retailopt.model.SaleRecord;
import com.retailopt.model.Store;
import com.retailopt.service.DemandAnalysisService;
import com.retailopt.service.InventoryService;
import com.retailopt.service.OperationsService;
import com.retailopt.service.RequestQueue;
import com.retailopt.service.ShortageMonitor;
import com.retailopt.util.SampleData;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RetailStockBasicTest {

    @Test
    void canFindAProduct() {
        InventoryService inventory = new InventoryService();
        Product milk = new Product("P1", "Milk", "Dairy", "Farm");
        inventory.addProduct(milk);

        assertEquals(milk, inventory.findProduct("P1").orElseThrow());
    }

    @Test
    void canTransferStockToAStore() {
        InventoryService inventory = new InventoryService();
        inventory.addProduct(new Product("P1", "Milk", "Dairy", "Farm"));
        inventory.addCentre(new DistributionCentre("DC1", "North", "North"));
        inventory.addStore(new Store("S1", "Market Street", "North"));
        inventory.updateCentreStock("DC1", "P1", 10);

        inventory.transferStock("DC1", "S1", "P1", 4);

        assertEquals(6, inventory.centreQuantity("DC1", "P1"));
        assertEquals(4, inventory.storeQuantity("S1", "P1"));
    }

    @Test
    void requestKeepsItsMainDetails() {
        LocalDateTime deadline = LocalDateTime.of(2026, 1, 2, 12, 0);
        ReplenishmentRequest request = new ReplenishmentRequest(
                "S1", "P1", 8, 2, Priority.NORMAL, 3, deadline);

        assertEquals("S1", request.storeId());
        assertEquals("P1", request.productCode());
        assertEquals(8, request.requested());
    }

    @Test
    void urgentRequestComesFirst() {
        RequestQueue queue = new RequestQueue();
        LocalDateTime deadline = LocalDateTime.now().plusDays(1);
        ReplenishmentRequest normal = new ReplenishmentRequest(
                "S1", "P1", 2, 1, Priority.NORMAL, 2, deadline);
        ReplenishmentRequest urgent = new ReplenishmentRequest(
                "S2", "P1", 2, 1, Priority.URGENT, 2, deadline);
        queue.submit(normal);
        queue.submit(urgent);

        assertEquals(urgent, queue.next().orElseThrow());
    }

    @Test
    void deadlineWithinTwelveHoursMakesRequestUrgent() {
        RequestQueue queue = new RequestQueue();
        LocalDateTime now = LocalDateTime.of(2026, 1, 1, 10, 0);
        ReplenishmentRequest request = new ReplenishmentRequest(
                "S1", "P1", 2, 1, Priority.NORMAL, 2, now.plusHours(11));
        queue.submit(request);

        queue.dynamicReprioritise(now, Duration.ofHours(12));

        assertEquals(Priority.URGENT, request.priority());
    }

    @Test
    void canCancelARequest() {
        RequestQueue queue = new RequestQueue();
        ReplenishmentRequest request = new ReplenishmentRequest(
                "S1", "P1", 2, 1, Priority.NORMAL, 2, LocalDateTime.now().plusDays(1));
        queue.submit(request);

        assertTrue(queue.cancel(request.id()));
        assertTrue(queue.next().isEmpty());
    }

    @Test
    void canAllocateAvailableStockToARequest() {
        InventoryService inventory = new InventoryService();
        inventory.addProduct(new Product("P1", "Milk", "Dairy", "Farm"));
        inventory.addCentre(new DistributionCentre("DC1", "North", "North"));
        inventory.addStore(new Store("S1", "Market Street", "North"));
        inventory.updateCentreStock("DC1", "P1", 10);
        ReplenishmentRequest request = new ReplenishmentRequest(
                "S1", "P1", 6, 0, Priority.HIGH, 4, LocalDateTime.now().plusDays(1));

        new StockAllocator(inventory).allocate(request);

        assertTrue(request.fulfilled());
        assertEquals(6, inventory.storeQuantity("S1", "P1"));
    }

    @Test
    void allocationCanPartlyFillARequest() {
        InventoryService inventory = new InventoryService();
        inventory.addProduct(new Product("P1", "Milk", "Dairy", "Farm"));
        inventory.addCentre(new DistributionCentre("DC1", "North", "North"));
        inventory.addStore(new Store("S1", "Market Street", "North"));
        inventory.updateCentreStock("DC1", "P1", 2);
        ReplenishmentRequest request = new ReplenishmentRequest(
                "S1", "P1", 6, 0, Priority.HIGH, 4, LocalDateTime.now().plusDays(1));

        new StockAllocator(inventory).allocate(request);

        assertEquals(4, request.remaining());
        assertEquals(2, inventory.storeQuantity("S1", "P1"));
    }

    @Test
    void productsCanBeListedInCodeOrder() {
        InventoryService inventory = new InventoryService();
        inventory.addProduct(new Product("P3", "Tea", "Drinks", "Supplier"));
        inventory.addProduct(new Product("P1", "Milk", "Dairy", "Supplier"));
        inventory.addProduct(new Product("P2", "Bread", "Bakery", "Supplier"));

        List<Product> products = inventory.productsByCodeRange("P1", "P3");

        assertEquals(List.of("P1", "P2", "P3"), products.stream().map(Product::code).toList());
    }

    @Test
    void highestSellingProductIsRankedFirst() {
        DemandAnalysisService demand = new DemandAnalysisService();
        LocalDate today = LocalDate.now();
        demand.add(new SaleRecord("S1", "P1", 3, today));
        demand.add(new SaleRecord("S1", "P2", 8, today));

        assertEquals("P2", demand.rankProducts().get(0).getKey());
    }

    @Test
    void canReturnTheTopSellingProduct() {
        DemandAnalysisService demand = new DemandAnalysisService();
        LocalDate today = LocalDate.now();
        demand.add(new SaleRecord("S1", "P1", 3, today));
        demand.add(new SaleRecord("S1", "P2", 8, today));

        assertEquals("P2", demand.topProducts(1).get(0).getKey());
    }

    @Test
    void canSpotAProductWithRisingSales() {
        DemandAnalysisService demand = new DemandAnalysisService();
        LocalDate asOf = LocalDate.of(2026, 1, 14);
        for (int day = 0; day < 7; day++) {
            demand.add(new SaleRecord("S1", "P1", 2, asOf.minusDays(7 + day)));
            demand.add(new SaleRecord("S1", "P1", 4, asOf.minusDays(day)));
        }

        assertTrue(demand.emergingProducts(asOf, 7, 1.5).contains("P1"));
    }

    @Test
    void canFindAStoreWithLowStockCover() {
        InventoryService inventory = new InventoryService();
        inventory.addProduct(new Product("P1", "Milk", "Dairy", "Farm"));
        inventory.addStore(new Store("S1", "Market Street", "North"));
        inventory.updateStoreStock("S1", "P1", 5);
        ShortageMonitor monitor = new ShortageMonitor();

        List<ShortageMonitor.Risk> risks = monitor.findRisks(
                inventory, Map.of("S1", Map.of("P1", 2.0)), 3);

        assertEquals(1, risks.size());
        assertEquals("P1", risks.get(0).productCode());
    }

    @Test
    void canUndoAStockDelivery() {
        InventoryService inventory = new InventoryService();
        inventory.addProduct(new Product("P1", "Milk", "Dairy", "Farm"));
        inventory.addCentre(new DistributionCentre("DC1", "North", "North"));
        OperationsService operations = new OperationsService(inventory, new RequestQueue());
        operations.receiveDelivery("DC1", "P1", 5);

        assertTrue(operations.undoLastInventoryChange());
        assertEquals(0, inventory.centreQuantity("DC1", "P1"));
    }

    @Test
    void sampleDataIncludesProductsAndStores() {
        InventoryService inventory = new InventoryService();
        DemandAnalysisService demand = new DemandAnalysisService();
        SampleData.load(inventory, demand);

        assertTrue(inventory.findProduct("P200").isPresent());
        assertFalse(inventory.allStores().isEmpty());
    }
}
