package com.retailopt.service;

import com.retailopt.algorithm.BinaryMaxHeap;
import com.retailopt.algorithm.MergeSort;
import com.retailopt.model.SaleRecord;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

public class DemandAnalysisService {
    private final List<SaleRecord> sales = new ArrayList<>();

    public void add(SaleRecord record) {
        Objects.requireNonNull(record, "Sale record is required");
        if (record.storeId() == null || record.storeId().isBlank()
                || record.productCode() == null || record.productCode().isBlank()
                || record.date() == null || record.quantity() < 0) {
            throw new IllegalArgumentException("Sale records require store, product, date and non-negative quantity");
        }
        sales.add(record);
    }

    public Map<String, Integer> productDemand() {
        Map<String, Integer> totals = new HashMap<>();
        for (SaleRecord record : sales) {
            totals.merge(record.productCode(), record.quantity(), Math::addExact);
        }
        return Collections.unmodifiableMap(totals);
    }

    public List<Map.Entry<String, Integer>> rankProducts() {
        return rank(productDemand(), Comparator
                .<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                .thenComparing(Map.Entry::getKey));
    }

    public List<Map.Entry<String, Integer>> topProducts(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("Result count cannot be negative");
        }
        Comparator<Map.Entry<String, Integer>> order = Comparator
                .<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue)
                .thenComparing(Map.Entry::getKey, Comparator.reverseOrder());
        BinaryMaxHeap<Map.Entry<String, Integer>> heap = new BinaryMaxHeap<>(order);
        productDemand().forEach((code, total) -> heap.add(Map.entry(code, total)));
        List<Map.Entry<String, Integer>> result = new ArrayList<>();
        while (result.size() < count && !heap.isEmpty()) {
            result.add(heap.removeMax());
        }
        return List.copyOf(result);
    }

    public List<Map.Entry<String, Integer>> lowDemandProducts() {
        return rank(productDemand(), Comparator
                .<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue)
                .thenComparing(Map.Entry::getKey));
    }

    public Map<String, Integer> storeDemand() {
        Map<String, Integer> totals = new HashMap<>();
        for (SaleRecord record : sales) {
            totals.merge(record.storeId(), record.quantity(), Math::addExact);
        }
        return Collections.unmodifiableMap(totals);
    }

    public List<Map.Entry<String, Integer>> rankStores() {
        return rank(storeDemand(), Comparator
                .<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                .thenComparing(Map.Entry::getKey));
    }

    public Set<String> emergingProducts() {
        return emergingProducts(LocalDate.now(), 7, 1.5);
    }

    public Set<String> emergingProducts(LocalDate asOf, int windowDays, double increaseRatio) {
        Objects.requireNonNull(asOf, "Analysis date is required");
        if (windowDays <= 0 || !Double.isFinite(increaseRatio) || increaseRatio <= 1.0) {
            throw new IllegalArgumentException("Window must be positive and increase ratio must exceed 1");
        }
        LocalDate recentStart = asOf.minusDays(windowDays - 1L);
        LocalDate previousStart = recentStart.minusDays(windowDays);
        LocalDate previousEnd = recentStart.minusDays(1);
        Map<String, Integer> recent = new HashMap<>();
        Map<String, Integer> previous = new HashMap<>();
        Map<String, Set<LocalDate>> recentDays = new HashMap<>();
        Map<String, Set<LocalDate>> previousDays = new HashMap<>();
        for (SaleRecord record : sales) {
            if (!record.date().isBefore(recentStart) && !record.date().isAfter(asOf)) {
                recent.merge(record.productCode(), record.quantity(), Math::addExact);
                recentDays.computeIfAbsent(record.productCode(), ignored -> new TreeSet<>()).add(record.date());
            } else if (!record.date().isBefore(previousStart) && !record.date().isAfter(previousEnd)) {
                previous.merge(record.productCode(), record.quantity(), Math::addExact);
                previousDays.computeIfAbsent(record.productCode(), ignored -> new TreeSet<>()).add(record.date());
            }
        }
        Set<String> products = new TreeSet<>();
        for (Map.Entry<String, Integer> entry : recent.entrySet()) {
            double recentDaily = entry.getValue() / (double) recentDays.get(entry.getKey()).size();
            int previousObservedDays = previousDays.getOrDefault(entry.getKey(), Set.of()).size();
            double previousDaily = previousObservedDays == 0 ? 0
                    : previous.get(entry.getKey()) / (double) previousObservedDays;
            if (recentDaily > 0 && recentDaily > previousDaily * increaseRatio) {
                products.add(entry.getKey());
            }
        }
        return Collections.unmodifiableSet(products);
    }

    public Map<String, Map<String, Double>> averageDailyDemandByStoreProduct(int days, LocalDate asOf) {
        Objects.requireNonNull(asOf, "Analysis date is required");
        if (days <= 0) {
            throw new IllegalArgumentException("Analysis period must be positive");
        }
        LocalDate start = asOf.minusDays(days - 1L);
        Map<String, Map<String, Integer>> totals = new HashMap<>();
        for (SaleRecord record : sales) {
            if (!record.date().isBefore(start) && !record.date().isAfter(asOf)) {
                totals.computeIfAbsent(record.storeId(), ignored -> new HashMap<>())
                        .merge(record.productCode(), record.quantity(), Math::addExact);
            }
        }
        Map<String, Map<String, Double>> averages = new LinkedHashMap<>();
        totals.keySet().stream().sorted().forEach(store -> {
            Map<String, Double> productAverages = new LinkedHashMap<>();
            totals.get(store).keySet().stream().sorted().forEach(product ->
                    productAverages.put(product, totals.get(store).get(product) / (double) days));
            averages.put(store, Collections.unmodifiableMap(productAverages));
        });
        return Collections.unmodifiableMap(averages);
    }

    public Map<DayOfWeek, Double> averageDemandByWeekday(String productCode, int weeks, LocalDate asOf) {
        Objects.requireNonNull(productCode, "Product code is required");
        Objects.requireNonNull(asOf, "Analysis date is required");
        if (weeks <= 0) {
            throw new IllegalArgumentException("Analysis period must be positive");
        }
        LocalDate start = asOf.minusDays(weeks * 7L - 1);
        Map<DayOfWeek, Integer> totals = new EnumMap<>(DayOfWeek.class);
        Map<DayOfWeek, Integer> dayCounts = new EnumMap<>(DayOfWeek.class);
        for (int day = 0; day < weeks * 7; day++) {
            DayOfWeek weekday = start.plusDays(day).getDayOfWeek();
            dayCounts.merge(weekday, 1, Integer::sum);
        }
        for (SaleRecord record : sales) {
            if (record.productCode().equals(productCode)
                    && !record.date().isBefore(start) && !record.date().isAfter(asOf)) {
                totals.merge(record.date().getDayOfWeek(), record.quantity(), Math::addExact);
            }
        }
        Map<DayOfWeek, Double> averages = new EnumMap<>(DayOfWeek.class);
        dayCounts.forEach((weekday, count) ->
                averages.put(weekday, totals.getOrDefault(weekday, 0) / (double) count));
        return Collections.unmodifiableMap(averages);
    }

    private static List<Map.Entry<String, Integer>> rank(
            Map<String, Integer> totals, Comparator<Map.Entry<String, Integer>> comparator) {
        List<Map.Entry<String, Integer>> entries = new ArrayList<>();
        totals.forEach((key, value) -> entries.add(Map.entry(key, value)));
        return MergeSort.sort(entries, comparator);
    }
}
