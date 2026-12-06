package com.retailopt.util;

import com.retailopt.model.DistributionCentre;
import com.retailopt.model.Priority;
import com.retailopt.model.Product;
import com.retailopt.model.ReplenishmentRequest;
import com.retailopt.model.SaleRecord;
import com.retailopt.model.Store;
import com.retailopt.service.DemandAnalysisService;
import com.retailopt.service.DistributionNetwork;
import com.retailopt.service.InventoryService;
import com.retailopt.service.RequestQueue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;

public final class SampleData {
    private SampleData() {
    }

    public static void load(InventoryService inventory, DemandAnalysisService demand) {
        inventory.addProduct(new Product("P100", "Semi Skimmed Milk", "Dairy", "Farm Fresh"));
        inventory.addProduct(new Product("P200", "Wholemeal Bread", "Bakery", "Daily Bake"));
        inventory.addProduct(new Product("P300", "Free Range Eggs", "Dairy", "Green Farm"));
        inventory.addProduct(new Product("P400", "Red Apples", "Produce", "Orchard Co"));
        inventory.addProduct(new Product("P500", "Chicken Breast", "Meat", "Farm Fresh"));
        inventory.addProduct(new Product("P600", "Breakfast Cereal", "Grocery", "Morning Foods"));
        inventory.addProduct(new Product("P700", "Penne Pasta", "Grocery", "Daily Foods"));
        inventory.addProduct(new Product("P800", "English Breakfast Tea", "Drinks", "Tea House"));
        inventory.addProduct(new Product("P900", "Ground Coffee", "Drinks", "Roast Co"));
        inventory.addProduct(new Product("P1000", "Long Grain Rice", "Grocery", "Daily Foods"));
        inventory.addCentre(new DistributionCentre("DC1", "Leeds DC", "North"));
        inventory.addCentre(new DistributionCentre("DC2", "Bristol DC", "South"));
        inventory.addCentre(new DistributionCentre("DC3", "Manchester DC", "North"));
        inventory.addCentre(new DistributionCentre("DC4", "London DC", "South"));
        inventory.addStore(new Store("S1", "Leeds Central", "North"));
        inventory.addStore(new Store("S2", "York Road", "North"));
        inventory.addStore(new Store("S3", "Manchester Market", "North"));
        inventory.addStore(new Store("S4", "Bristol High Street", "South"));
        inventory.addStore(new Store("S5", "London Riverside", "South"));
        inventory.addStore(new Store("S6", "Sheffield Square", "North"));
        inventory.addStore(new Store("S7", "Cardiff Central", "South"));
        inventory.addStore(new Store("S8", "Newcastle North", "North"));
        inventory.updateCentreStock("DC1", "P100", 500);
        inventory.updateCentreStock("DC1", "P200", 250);
        inventory.updateCentreStock("DC1", "P300", 180);
        inventory.updateCentreStock("DC1", "P600", 90);
        inventory.updateCentreStock("DC2", "P400", 200);
        inventory.updateCentreStock("DC2", "P500", 100);
        inventory.updateCentreStock("DC2", "P800", 80);
        inventory.updateCentreStock("DC3", "P200", 100);
        inventory.updateCentreStock("DC3", "P300", 80);
        inventory.updateCentreStock("DC3", "P700", 120);
        inventory.updateCentreStock("DC3", "P900", 60);
        inventory.updateCentreStock("DC4", "P400", 150);
        inventory.updateCentreStock("DC4", "P600", 100);
        inventory.updateCentreStock("DC4", "P1000", 200);
        inventory.updateStoreStock("S1", "P100", 10);
        inventory.updateStoreStock("S1", "P200", 5);
        inventory.updateStoreStock("S1", "P400", 3);
        inventory.updateStoreStock("S2", "P100", 20);
        inventory.updateStoreStock("S2", "P300", 8);
        inventory.updateStoreStock("S2", "P600", 4);
        inventory.updateStoreStock("S3", "P200", 3);
        inventory.updateStoreStock("S3", "P500", 2);
        inventory.updateStoreStock("S4", "P100", 30);
        inventory.updateStoreStock("S4", "P400", 10);
        inventory.updateStoreStock("S4", "P900", 1);
        inventory.updateStoreStock("S5", "P100", 50);
        inventory.updateStoreStock("S5", "P600", 7);
        inventory.updateStoreStock("S5", "P800", 5);
        inventory.updateStoreStock("S6", "P200", 6);
        inventory.updateStoreStock("S6", "P500", 12);
        inventory.updateStoreStock("S7", "P300", 4);
        inventory.updateStoreStock("S7", "P700", 2);
        inventory.updateStoreStock("S8", "P1000", 3);
        addSmallSales(demand);
    }

    public static void seedReplenishmentRequests(
            RequestQueue requests, InventoryService inventory, DemandAnalysisService demand) {
        boolean standardSample = inventory.findProduct("P100").isPresent();
        String product = standardSample ? "P100" : "P0000";
        String[] stores = standardSample
                ? new String[]{"S1", "S2", "S3", "S4", "S5"}
                : new String[]{"S001", "S002", "S003", "S004", "S005"};
        int[] quantities = standardSample
                ? new int[]{200, 150, 100, 150, 150}
                : new int[]{40, 35, 30, 35, 30};
        Priority[] priorities = {
                Priority.URGENT, Priority.HIGH, Priority.HIGH, Priority.NORMAL, Priority.LOW
        };
        LocalDateTime now = LocalDateTime.now();
        Map<String, Map<String, Double>> historicalDemand =
                demand.averageDailyDemandByStoreProduct(14, LocalDate.now());
        int[] deadlines = {8, 24, 36, 48, 72};
        for (int index = 0; index < stores.length; index++) {
            int dailyDemand = (int) Math.ceil(historicalDemand
                    .getOrDefault(stores[index], Map.of())
                    .getOrDefault(product, 0.0));
            requests.submit(new ReplenishmentRequest(
                    stores[index], product, quantities[index],
                    inventory.storeQuantity(stores[index], product), priorities[index],
                    dailyDemand, now.plusHours(deadlines[index])));
        }
    }

    public static void loadLarge(
            InventoryService inventory, DemandAnalysisService demand,
            int productCount, int storeCount, int centreCount) {
        if (productCount <= 0 || storeCount <= 0 || centreCount <= 0) {
            throw new IllegalArgumentException("Large sample sizes must be positive");
        }
        for (int product = 0; product < productCount; product++) {
            inventory.addProduct(new Product(
                    productCode(product), "Product " + product, "Category " + product % 8,
                    "Supplier " + product % 20));
        }
        for (int centre = 0; centre < centreCount; centre++) {
            inventory.addCentre(new DistributionCentre(
                    centreCode(centre), "Distribution Centre " + centre, "Region " + centre % 6));
        }
        for (int store = 0; store < storeCount; store++) {
            inventory.addStore(new Store(
                    storeCode(store), "Retail Store " + store, "Region " + store % 6));
        }
        for (int product = 0; product < productCount; product++) {
            int firstCentre = product % centreCount;
            int secondCentre = (firstCentre + 1) % centreCount;
            inventory.updateCentreStock(centreCode(firstCentre), productCode(product), 80 + product % 40);
            if (secondCentre != firstCentre) {
                inventory.updateCentreStock(centreCode(secondCentre), productCode(product), 60 + product % 30);
            }
        }
        for (int store = 0; store < storeCount; store++) {
            for (int item = 0; item < Math.min(8, productCount); item++) {
                int product = (store * 13 + item * 17) % productCount;
                inventory.updateStoreStock(storeCode(store), productCode(product), 2 + (store + item) % 18);
            }
        }
        addSampleSales(demand, productCount, storeCount, 14);
    }

    public static DistributionNetwork network() {
        DistributionNetwork network = new DistributionNetwork();
        network.addRoute("DC1", "DC2", 35);
        network.addRoute("DC2", "DC3", 30);
        network.addRoute("DC3", "DC4", 40);
        network.addRoute("DC4", "DC1", 50);
        for (int store = 1; store <= 8; store++) {
            String firstCentre = "DC" + ((store - 1) % 4 + 1);
            String secondCentre = "DC" + (store % 4 + 1);
            network.addRoute(firstCentre, "S" + store, 15 + store % 20);
            network.addRoute(secondCentre, "S" + store, 25 + store % 20);
        }
        return network;
    }

    public static DistributionNetwork network(int centreCount, int storeCount) {
        if (centreCount <= 0 || storeCount <= 0) {
            throw new IllegalArgumentException("Network sizes must be positive");
        }
        DistributionNetwork network = new DistributionNetwork();
        for (int store = 0; store < storeCount; store++) {
            int firstCentre = store % centreCount;
            int secondCentre = (firstCentre + 1) % centreCount;
            network.addRoute(centreCode(firstCentre), storeCode(store), 15 + store % 25);
            if (secondCentre != firstCentre) {
                network.addRoute(centreCode(secondCentre), storeCode(store), 25 + store % 30);
            }
        }
        return network;
    }

    private static void addSampleSales(
            DemandAnalysisService demand, int productCount, int storeCount, int days) {
        LocalDate today = LocalDate.now();
        int itemCount = Math.max(1, Math.min(5, storeCount));
        for (int day = 0; day < days; day++) {
            for (int store = 0; store < storeCount; store++) {
                for (int item = 0; item < itemCount; item++) {
                    int product = (store * 13 + item * 17) % productCount;
                    int quantity = 5 + (store + item + day) % 20;
                    demand.add(new SaleRecord(storeCode(store), productCode(product), quantity, today.minusDays(day)));
                }
            }
        }
    }

    private static void addSmallSales(DemandAnalysisService demand) {
        LocalDate today = LocalDate.now();
        String[] products = {"P100", "P200", "P300", "P400", "P500", "P600", "P700", "P800", "P900", "P1000"};
        for (int day = 0; day < 28; day++) {
            for (int store = 1; store <= 8; store++) {
                demand.add(new SaleRecord(
                        "S" + store, "P100", 15 + store, today.minusDays(day)));
                for (int item = 0; item < 4; item++) {
                    int product = (store * 3 + item * 2) % products.length;
                    int quantity = products[product].equals("P500")
                            ? (day < 7 ? 35 + store : 3)
                            : 5 + (store + item + day) % 20;
                    demand.add(new SaleRecord(
                            "S" + store, products[product], quantity, today.minusDays(day)));
                }
            }
        }
    }

    private static String productCode(int index) {
        return String.format(Locale.ROOT, "P%04d", index);
    }

    private static String centreCode(int index) {
        return String.format(Locale.ROOT, "DC%02d", index + 1);
    }

    private static String storeCode(int index) {
        return String.format(Locale.ROOT, "S%03d", index + 1);
    }
}
