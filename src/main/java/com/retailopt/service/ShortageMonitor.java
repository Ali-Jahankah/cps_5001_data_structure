package com.retailopt.service;

import com.retailopt.model.Product;
import com.retailopt.model.Store;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Flags store/product pairs whose stock covers fewer than configured days of demand. */
public class ShortageMonitor {
    public record Risk(
            String storeId,
            String productCode,
            int stock,
            int dailyDemand,
            int daysCover) {
    }

    public List<Risk> findRisks(
            InventoryService inventory, Map<String, Map<String, Double>> storeProductDailyDemand,
            double warningDays) {
        Objects.requireNonNull(inventory, "Inventory is required");
        Objects.requireNonNull(storeProductDailyDemand, "Demand data is required");
        if (!Double.isFinite(warningDays) || warningDays <= 0) {
            throw new IllegalArgumentException("Warning period must be positive");
        }

        List<Risk> risks = new ArrayList<>();
        for (Store store : inventory.allStores()) {
            Map<String, Double> productDemand =
                    storeProductDailyDemand.getOrDefault(store.id(), Map.of());
            for (Product product : inventory.allProducts()) {
                double dailyDemand = productDemand.getOrDefault(product.code(), 0.0);
                if (!Double.isFinite(dailyDemand) || dailyDemand < 0) {
                    throw new IllegalArgumentException("Daily demand must be finite and non-negative");
                }
                int stock = inventory.storeQuantity(store.id(), product.code());
                if (dailyDemand > 0) {
                    double daysCover = stock / dailyDemand;
                    if (daysCover < warningDays) {
                        int wholeUnitsPerDay = (int) Math.ceil(dailyDemand);
                        int wholeDaysCover = (int) Math.min(Integer.MAX_VALUE, Math.floor(daysCover));
                        risks.add(new Risk(
                                store.id(), product.code(), stock, wholeUnitsPerDay, wholeDaysCover));
                    }
                }
            }
        }
        risks.sort(Comparator.comparingInt(Risk::daysCover)
                .thenComparing(Risk::storeId)
                .thenComparing(Risk::productCode));
        return List.copyOf(risks);
    }

    public List<Risk> findRisks(
            InventoryService inventory, Map<String, Integer> productDailyDemand, int warningDays) {
        Objects.requireNonNull(inventory, "Inventory is required");
        Objects.requireNonNull(productDailyDemand, "Demand data is required");
        Map<String, Map<String, Double>> demandByStore = new HashMap<>();
        for (Store store : inventory.allStores()) {
            Map<String, Double> demandByProduct = new HashMap<>();
            productDailyDemand.forEach((product, demand) ->
                    demandByProduct.put(product, demand.doubleValue()));
            demandByStore.put(store.id(), demandByProduct);
        }
        return findRisks(inventory, demandByStore, warningDays);
    }
}
