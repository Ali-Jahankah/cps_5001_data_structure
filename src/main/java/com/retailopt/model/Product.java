package com.retailopt.model;

public record Product(String code, String name, String category, String supplier) {
    public Product {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Product code is required");
        }
    }
}
