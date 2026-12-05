package com.retailopt.model;

import java.time.LocalDate;

public record SaleRecord(String storeId, String productCode, int quantity, LocalDate date) {
}
