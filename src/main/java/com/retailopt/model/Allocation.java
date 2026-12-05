package com.retailopt.model;

public record Allocation(
        String requestId,
        String centreId,
        String storeId,
        String productCode,
        int quantity,
        boolean partial) {
}
