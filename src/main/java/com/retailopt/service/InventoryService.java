package com.retailopt.service;

import com.retailopt.model.*;
import java.util.*;

/** Hash maps give average O(1) lookups for the operations performed most often. */
public class InventoryService {
    private final Map<String, Product> products = new HashMap<>();
    private final Map<String, Store> stores = new HashMap<>();
    private final Map<String, DistributionCentre> centres = new HashMap<>();
    private final Map<String, Map<String, Integer>> centreStock = new HashMap<>();
    private final Map<String, Map<String, Integer>> storeStock = new HashMap<>();
    public void addProduct(Product p){ products.put(p.code(), p); }
    public void removeProduct(String code){ products.remove(code); centreStock.values().forEach(s -> s.remove(code)); storeStock.values().forEach(s -> s.remove(code)); }
    public Optional<Product> findProduct(String code){ return Optional.ofNullable(products.get(code)); }
    public List<Product> productsInCategory(String category){ return products.values().stream().filter(p -> p.category().equalsIgnoreCase(category)).toList(); }
    public void addStore(Store s){ stores.put(s.id(), s); storeStock.putIfAbsent(s.id(), new HashMap<>()); }
    public void removeStore(String id){ stores.remove(id); storeStock.remove(id); }
    public void addCentre(DistributionCentre c){ centres.put(c.id(), c); centreStock.putIfAbsent(c.id(), new HashMap<>()); }
    public void updateCentreStock(String centre, String product, int change){ change(centreStock, centre, product, change); }
    public void updateStoreStock(String store, String product, int change){ change(storeStock, store, product, change); }
    private void change(Map<String,Map<String,Integer>> stock, String place, String product, int change){ stock.computeIfAbsent(place, k -> new HashMap<>()).merge(product, change, Integer::sum); if(stock.get(place).get(product)<0) throw new IllegalArgumentException("Stock cannot be negative"); }
    public int centreQuantity(String centre, String product){ return centreStock.getOrDefault(centre, Map.of()).getOrDefault(product,0); }
    public int storeQuantity(String store, String product){ return storeStock.getOrDefault(store, Map.of()).getOrDefault(product,0); }
    public Set<String> centresWith(String product){ Set<String> answer=new HashSet<>(); for(var e:centreStock.entrySet()) if(e.getValue().getOrDefault(product,0)>0) answer.add(e.getKey()); return answer; }
    public List<String> belowThreshold(String product, int threshold){ return storeStock.keySet().stream().filter(s->storeQuantity(s,product)<threshold).toList(); }
    public Collection<Product> allProducts(){ return products.values(); }
    public Map<String,Integer> centreInventory(String centre){ return Collections.unmodifiableMap(centreStock.getOrDefault(centre,Map.of())); }
    public Collection<Store> allStores(){ return stores.values(); }
}
