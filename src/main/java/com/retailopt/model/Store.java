package com.retailopt.model;

public record Store(String id, String name, String region) {
    public Store {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Store id is required");
        }
    }
}
