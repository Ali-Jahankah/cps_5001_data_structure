package com.retailopt.algorithm;
import com.retailopt.model.*; import com.retailopt.service.*; import java.util.*;

/** Greedy, multi-constraint allocator. Each request is already heap-prioritised. */
public class StockAllocator {
 private final InventoryService inventory;
 public StockAllocator(InventoryService inventory){this.inventory=inventory;}
 public Optional<Allocation> allocate(ReplenishmentRequest r){
  String best=null; int highest=0;
  for(String centre:inventory.centresWith(r.productCode())){int q=inventory.centreQuantity(centre,r.productCode()); if(q>highest){highest=q;best=centre;}}
  if(best==null)return Optional.empty(); int sent=Math.min(highest,r.remaining());
  inventory.updateCentreStock(best,r.productCode(),-sent); inventory.updateStoreStock(r.storeId(),r.productCode(),sent); r.allocate(sent);
  return Optional.of(new Allocation(r.id(),best,r.storeId(),r.productCode(),sent,!r.fulfilled()));
 }
 public List<Allocation> process(RequestQueue q){q.dynamicReprioritise(); List<Allocation> result=new ArrayList<>(); int count=q.size(); for(int i=0;i<count;i++){var r=q.next().orElseThrow(); allocate(r).ifPresent(result::add); if(!r.fulfilled())q.submit(r);} return result;}
}
