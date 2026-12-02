package com.retailopt.model;
import java.time.*;
import java.util.UUID;

public final class ReplenishmentRequest {
 private final String id=UUID.randomUUID().toString(); private final String storeId, productCode; private final int requested, currentStock, expectedDailyDemand; private int remaining; private Priority priority; private final LocalDateTime created, deadline;
 public ReplenishmentRequest(String storeId,String productCode,int requested,int currentStock,Priority priority,int expectedDailyDemand,LocalDateTime deadline){this.storeId=storeId;this.productCode=productCode;this.requested=requested;this.remaining=requested;this.currentStock=currentStock;this.priority=priority;this.expectedDailyDemand=expectedDailyDemand;this.deadline=deadline;this.created=LocalDateTime.now();}
 public String id(){return id;} public String storeId(){return storeId;} public String productCode(){return productCode;} public int requested(){return requested;} public int currentStock(){return currentStock;} public int expectedDailyDemand(){return expectedDailyDemand;} public int remaining(){return remaining;} public Priority priority(){return priority;} public LocalDateTime created(){return created;} public LocalDateTime deadline(){return deadline;}
 public void allocate(int quantity){remaining-=quantity;} public void reprioritise(Priority p){priority=p;} public boolean fulfilled(){return remaining<=0;}
}
