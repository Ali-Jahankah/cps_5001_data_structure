package com.retailopt.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.PriorityQueue;

public final class DistributionNetwork {
    public record Route(String firstLocation, String secondLocation, int distance) {
    }

    private final Map<String, Map<String, Integer>> connections = new HashMap<>();

    public void addRoute(String firstLocation, String secondLocation, int distance) {
        if (firstLocation == null || firstLocation.isBlank()
                || secondLocation == null || secondLocation.isBlank()
                || firstLocation.equals(secondLocation) || distance <= 0) {
            throw new IllegalArgumentException("A route needs two locations and a positive distance");
        }
        connections.computeIfAbsent(firstLocation, ignored -> new HashMap<>())
                .merge(secondLocation, distance, Math::min);
        connections.computeIfAbsent(secondLocation, ignored -> new HashMap<>())
                .merge(firstLocation, distance, Math::min);
    }

    public void removeLocation(String location) {
        if (location == null || location.isBlank()) {
            throw new IllegalArgumentException("Location is required");
        }
        connections.remove(location);
        connections.values().forEach(adjacent -> adjacent.remove(location));
    }

    public OptionalInt shortestDistance(String start, String destination) {
        if (!connections.containsKey(start) || !connections.containsKey(destination)) {
            return OptionalInt.empty();
        }
        Map<String, Integer> distances = new HashMap<>();
        PriorityQueue<Step> work = new PriorityQueue<>(
                Comparator.comparingInt(Step::distance).thenComparing(Step::location));
        distances.put(start, 0);
        work.add(new Step(start, 0));

        while (!work.isEmpty()) {
            Step current = work.poll();
            if (current.distance() != distances.get(current.location())) {
                continue;
            }
            if (current.location().equals(destination)) {
                return OptionalInt.of(current.distance());
            }
            for (Map.Entry<String, Integer> connection :
                    connections.getOrDefault(current.location(), Map.of()).entrySet()) {
                long nextDistance = (long) current.distance() + connection.getValue();
                if (nextDistance > Integer.MAX_VALUE) {
                    continue;
                }
                int distance = (int) nextDistance;
                if (distance < distances.getOrDefault(connection.getKey(), Integer.MAX_VALUE)) {
                    distances.put(connection.getKey(), distance);
                    work.add(new Step(connection.getKey(), distance));
                }
            }
        }
        return OptionalInt.empty();
    }

    public List<String> locations() {
        return connections.keySet().stream().sorted().toList();
    }

    public List<Route> routes() {
        List<Route> routes = new ArrayList<>();
        connections.forEach((location, adjacent) -> adjacent.forEach((other, distance) -> {
            if (location.compareTo(other) < 0) {
                routes.add(new Route(location, other, distance));
            }
        }));
        routes.sort(Comparator.comparing(Route::firstLocation).thenComparing(Route::secondLocation));
        return List.copyOf(routes);
    }

    public Map<String, Map<String, Integer>> adjacencyList() {
        Map<String, Map<String, Integer>> result = new HashMap<>();
        connections.forEach((location, adjacent) ->
                result.put(location, Collections.unmodifiableMap(new HashMap<>(adjacent))));
        return Collections.unmodifiableMap(result);
    }

    private record Step(String location, int distance) {
        private Step {
            Objects.requireNonNull(location);
        }
    }
}
