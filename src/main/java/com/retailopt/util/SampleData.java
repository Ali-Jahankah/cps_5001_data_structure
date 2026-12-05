package com.retailopt.util;

import com.retailopt.model.DistributionCentre;
import com.retailopt.model.Product;
import com.retailopt.model.SaleRecord;
import com.retailopt.model.Store;
import com.retailopt.service.DemandAnalysisService;
import com.retailopt.service.InventoryService;

import java.time.LocalDate;

public final class SampleData {
    private SampleData() {
    }

    public static void load(InventoryService inventory, DemandAnalysisService demandAnalysis) {
        inventory.addProduct(new Product("P100", "Semi Skimmed Milk", "Dairy", "Farm Fresh"));
        inventory.addProduct(new Product("P200", "Wholemeal Bread", "Bakery", "Daily Bake"));
        inventory.addCentre(new DistributionCentre("DC1", "Leeds DC", "North"));
        inventory.addCentre(new DistributionCentre("DC2", "Bristol DC", "South"));
        inventory.addStore(new Store("S1", "Leeds Central", "North"));
        inventory.addStore(new Store("S2", "York Road", "North"));
        inventory.updateCentreStock("DC1", "P100", 500);
        inventory.updateCentreStock("DC2", "P100", 120);
        inventory.updateCentreStock("DC1", "P200", 250);

        LocalDate today = LocalDate.now();
        for (int day = 0; day < 14; day++) {
            demandAnalysis.add(
                    new SaleRecord("S1", "P100", 30 + day, today.minusDays(day)));
            demandAnalysis.add(
                    new SaleRecord("S2", "P100", 12, today.minusDays(day)));
            demandAnalysis.add(
                    new SaleRecord("S1", "P200", 20, today.minusDays(day)));
        }
    }
}
