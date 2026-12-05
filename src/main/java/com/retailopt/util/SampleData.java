package com.retailopt.util;

import com.retailopt.model.DistributionCentre;
import com.retailopt.model.Product;
import com.retailopt.model.SaleRecord;
import com.retailopt.model.Store;
import com.retailopt.service.DemandAnalysisService;
import com.retailopt.service.DistributionNetwork;
import com.retailopt.service.InventoryService;

import java.time.LocalDate;
import java.util.Locale;

public final class SampleData {
    private SampleData() {
    }

    public static void load(InventoryService inventory, DemandAnalysisService demand) {
        inventory.addProduct(new Product("P100", "Semi Skimmed Milk", "Dairy", "Farm Fresh"));
        inventory.addProduct(new Product("P200", "Wholemeal Bread", "Bakery", "Daily Bake"));
        inventory.addCentre(new DistributionCentre("DC1", "Leeds DC", "North"));
        inventory.addCentre(new DistributionCentre("DC2", "Bristol DC", "South"));
        inventory.addStore(new Store("S1", "Leeds Central", "North"));
        inventory.addStore(new Store("S2", "York Road", "North"));
        inventory.updateCentreStock("DC1", "P100", 500);
        inventory.updateCentreStock("DC2", "P100", 120);
        inventory.updateCentreStock("DC1", "P200", 250);
        addSampleSales(demand, 2, 2, 14, true);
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
        addSampleSales(demand, productCount, storeCount, 14, false);
    }

    public static DistributionNetwork network() {
        DistributionNetwork network = new DistributionNetwork();
        network.addRoute("DC1", "S1", 25);
        network.addRoute("DC1", "S2", 35);
        network.addRoute("DC2", "S1", 40);
        network.addRoute("DC2", "S2", 20);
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
            DemandAnalysisService demand, int productCount, int storeCount, int days, boolean compactIds) {
        LocalDate today = LocalDate.now();
        int itemCount = Math.max(1, Math.min(5, storeCount));
        for (int day = 0; day < days; day++) {
            for (int store = 0; store < storeCount; store++) {
                for (int item = 0; item < itemCount; item++) {
                    int product = (store * 13 + item * 17) % productCount;
                    String code = compactIds
                            ? (product == 0 ? "P100" : "P200")
                            : productCode(product);
                    String storeId = compactIds ? "S" + (store + 1) : storeCode(store);
                    int quantity = compactIds && item == 0 && store == 0
                            ? 30 + day : 5 + (store + item + day) % 20;
                    demand.add(new SaleRecord(storeId, code, quantity, today.minusDays(day)));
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
