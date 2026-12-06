package com.retailopt.service;

import com.retailopt.algorithm.ProductBinarySearchTree;
import com.retailopt.model.DistributionCentre;
import com.retailopt.model.Product;
import com.retailopt.model.Store;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Hash maps give average O(1) lookups for the operations performed most often. */
public class InventoryService {
    private final Map<String, Product> products = new HashMap<>();
    private final Map<String, Store> stores = new HashMap<>();
    private final Map<String, DistributionCentre> centres = new HashMap<>();
    private final Map<String, Map<String, Integer>> centreStock = new HashMap<>();
    private final Map<String, Map<String, Integer>> storeStock = new HashMap<>();
    private final Map<String, Set<String>> centresByProduct = new HashMap<>();
    private final ProductBinarySearchTree productsByCode = new ProductBinarySearchTree();

    public void addProduct(Product product) {
        products.put(product.code(), product);
        productsByCode.put(product);
    }

    public void removeProduct(String code) {
        products.remove(code);
        productsByCode.remove(code);
        centreStock.values().forEach(stock -> stock.remove(code));
        storeStock.values().forEach(stock -> stock.remove(code));
        centresByProduct.remove(code);
    }

    public Optional<Product> findProduct(String code) {
        return Optional.ofNullable(products.get(code));
    }

    public List<Product> productsInCategory(String category) {
        return productsByCode.inOrder().stream()
                .filter(product -> product.category().equalsIgnoreCase(category))
                .toList();
    }

    public List<Product> productsByCodeRange(String firstCode, String lastCode) {
        return productsByCode.codeRange(firstCode, lastCode);
    }

    public void addStore(Store store) {
        stores.put(store.id(), store);
        storeStock.putIfAbsent(store.id(), new HashMap<>());
    }

    public void removeStore(String id) {
        stores.remove(id);
        storeStock.remove(id);
    }

    public void addCentre(DistributionCentre centre) {
        centres.put(centre.id(), centre);
        centreStock.putIfAbsent(centre.id(), new HashMap<>());
    }

    public void updateCentreStock(String centre, String product, int quantityChange) {
        requireKnown(centres, centre, "distribution centre");
        requireKnown(products, product, "product");
        int previous = centreQuantity(centre, product);
        change(centreStock.get(centre), product, quantityChange);
        int updated = centreQuantity(centre, product);
        if (previous == 0 && updated > 0) {
            centresByProduct.computeIfAbsent(product, ignored -> new HashSet<>()).add(centre);
        } else if (previous > 0 && updated == 0) {
            Set<String> holders = centresByProduct.get(product);
            holders.remove(centre);
            if (holders.isEmpty()) {
                centresByProduct.remove(product);
            }
        }
    }

    public void updateStoreStock(String store, String product, int quantityChange) {
        requireKnown(stores, store, "store");
        requireKnown(products, product, "product");
        change(storeStock.get(store), product, quantityChange);
    }

    public void transferStock(String centre, String store, String product, int quantity) {
        requireKnown(centres, centre, "distribution centre");
        requireKnown(stores, store, "store");
        requireKnown(products, product, "product");
        if (quantity <= 0) {
            throw new IllegalArgumentException("Transfer quantity must be positive");
        }
        int available = centreQuantity(centre, product);
        if (available < quantity) {
            throw new IllegalArgumentException("Insufficient distribution centre stock");
        }
        int updatedStoreQuantity = Math.addExact(storeQuantity(store, product), quantity);
        Map<String, Integer> sourceStock = centreStock.get(centre);
        Map<String, Integer> destinationStock = storeStock.get(store);
        int updatedCentreQuantity = available - quantity;
        if (updatedCentreQuantity == 0) {
            sourceStock.remove(product);
        } else {
            sourceStock.put(product, updatedCentreQuantity);
        }
        destinationStock.put(product, updatedStoreQuantity);
        if (updatedCentreQuantity == 0) {
            Set<String> holders = centresByProduct.get(product);
            holders.remove(centre);
            if (holders.isEmpty()) {
                centresByProduct.remove(product);
            }
        }
    }

    private static void requireKnown(Map<String, ?> records, String id, String type) {
        if (!records.containsKey(id)) {
            throw new IllegalArgumentException("Unknown " + type + ": " + id);
        }
    }

    private static void change(Map<String, Integer> stock, String product, int quantityChange) {
        int updated = Math.addExact(stock.getOrDefault(product, 0), quantityChange);
        if (updated < 0) {
            throw new IllegalArgumentException("Stock cannot be negative");
        }
        if (updated == 0) {
            stock.remove(product);
        } else {
            stock.put(product, updated);
        }
    }

    public int centreQuantity(String centre, String product) {
        return centreStock.getOrDefault(centre, Map.of()).getOrDefault(product, 0);
    }

    public int storeQuantity(String store, String product) {
        return storeStock.getOrDefault(store, Map.of()).getOrDefault(product, 0);
    }

    public Set<String> centresWith(String product) {
        return Set.copyOf(centresByProduct.getOrDefault(product, Set.of()));
    }

    public List<String> belowThreshold(String product, int threshold) {
        return storeStock.keySet().stream()
                .filter(store -> storeQuantity(store, product) < threshold)
                .toList();
    }

    public Collection<Product> allProducts() {
        return productsByCode.inOrder();
    }

    public Collection<DistributionCentre> allCentres() {
        return List.copyOf(centres.values());
    }

    public Map<String, Integer> centreInventory(String centre) {
        return Collections.unmodifiableMap(centreStock.getOrDefault(centre, Map.of()));
    }

    public Map<String, Integer> storeInventory(String store) {
        return Collections.unmodifiableMap(storeStock.getOrDefault(store, Map.of()));
    }

    public Collection<Store> allStores() {
        return List.copyOf(stores.values());
    }
}
