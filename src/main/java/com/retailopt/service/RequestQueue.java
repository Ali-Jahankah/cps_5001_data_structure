package com.retailopt.service;
import com.retailopt.model.*;
import java.time.*; import java.util.*;

/** Heap order: explicit priority, urgency (hours remaining), demand, then arrival. */
public class RequestQueue {
 private final PriorityQueue<ReplenishmentRequest> queue=new PriorityQueue<>(this::compare);
 private int compare(ReplenishmentRequest a, ReplenishmentRequest b){ int c=Integer.compare(b.priority().weight(),a.priority().weight()); if(c!=0)return c; c=Long.compare(hours(a),hours(b)); if(c!=0)return c; c=Integer.compare(b.expectedDailyDemand(),a.expectedDailyDemand()); return c!=0?c:a.created().compareTo(b.created()); }
 private long hours(ReplenishmentRequest r){return Math.max(0,Duration.between(LocalDateTime.now(),r.deadline()).toHours());}
 public void submit(ReplenishmentRequest r){queue.offer(r);} public Optional<ReplenishmentRequest> next(){return Optional.ofNullable(queue.poll());} public int size(){return queue.size();}
 public boolean cancel(String id){return queue.removeIf(r->r.id().equals(id));}
 public void dynamicReprioritise(){var list=new ArrayList<>(queue); queue.clear(); for(var r:list){ if(hours(r)<12 && r.priority().weight()<Priority.URGENT.weight())r.reprioritise(Priority.URGENT); queue.offer(r); }}
 public List<ReplenishmentRequest> snapshot(){return queue.stream().sorted(this::compare).toList();}
}
