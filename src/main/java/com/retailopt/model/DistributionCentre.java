package com.retailopt.model;

public record DistributionCentre(String id, String name, String region) {
    public DistributionCentre {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Centre id is required");
        }
    }
}
