package com.retailopt.algorithm;
import com.retailopt.model.*; import com.retailopt.service.*; import java.util.*;

/** Greedy, multi-constraint allocator. Each request is already heap-prioritised. */
public class StockAllocator {
 private final InventoryService inventory;
 public StockAllocator(InventoryService inventory){this.inventory=inventory;}
 public Optional<Allocation> allocate(ReplenishmentRequest r){
  if (r.fulfilled()) return Optional.empty();
  String best = null;
  int highest = 0;
  for (String centre : inventory.centresWith(r.productCode())) {
   int available = inventory.centreQuantity(centre, r.productCode());
   if (available > highest || (available == highest && available > 0 && centre.compareTo(best) < 0)) {
    highest = available;
    best = centre;
   }
  }
  if (best == null) return Optional.empty();
  int sent = Math.min(highest, r.remaining());
  inventory.transferStock(best, r.storeId(), r.productCode(), sent);
  r.allocate(sent);
  return Optional.of(new Allocation(r.id(),best,r.storeId(),r.productCode(),sent,!r.fulfilled()));
 }

 public List<Allocation> process(RequestQueue q) {
  q.dynamicReprioritise();
  List<Allocation> result = new ArrayList<>();
  int requestCount = q.size();
  for (int i = 0; i < requestCount; i++) {
   ReplenishmentRequest request = q.next().orElseThrow();
   Optional<Allocation> next;
   do {
    next = allocate(request);
    next.ifPresent(result::add);
   } while (next.isPresent() && !request.fulfilled());
   if (!request.fulfilled()) q.submit(request);
  }
  return result;
 }
}
