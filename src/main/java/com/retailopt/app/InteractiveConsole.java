package com.retailopt.app;

import com.retailopt.algorithm.StockAllocator;
import com.retailopt.model.Allocation;
import com.retailopt.model.DistributionCentre;
import com.retailopt.model.Priority;
import com.retailopt.model.Product;
import com.retailopt.model.ReplenishmentRequest;
import com.retailopt.model.Store;
import com.retailopt.service.DemandAnalysisService;
import com.retailopt.service.DistributionNetwork;
import com.retailopt.service.InventoryService;
import com.retailopt.service.OperationsService;
import com.retailopt.service.RequestQueue;
import com.retailopt.service.ShortageMonitor;
import com.retailopt.util.SampleData;

import java.io.PrintStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Scanner;
import java.util.Set;
import java.util.TreeMap;

/** Console interface for inventory, replenishment and demand-analysis operations. */
public final class InteractiveConsole {
    private final InventoryService inventory;
    private final DemandAnalysisService demand;
    private final RequestQueue queue;
    private final DistributionNetwork network;
    private final StockAllocator allocator;
    private final OperationsService operations;
    private final Scanner input;
    private final PrintStream output;

    public InteractiveConsole(InventoryService inventory, DemandAnalysisService demand, RequestQueue queue) {
        this(inventory, demand, queue, SampleData.network(), new Scanner(System.in), System.out);
    }

    public InteractiveConsole(
            InventoryService inventory, DemandAnalysisService demand, RequestQueue queue,
            Scanner input, PrintStream output) {
        this(inventory, demand, queue, null, input, output);
    }

    public InteractiveConsole(
            InventoryService inventory, DemandAnalysisService demand, RequestQueue queue,
            DistributionNetwork network) {
        this(inventory, demand, queue, network, new Scanner(System.in), System.out);
    }

    public InteractiveConsole(
            InventoryService inventory, DemandAnalysisService demand, RequestQueue queue,
            DistributionNetwork network, Scanner input, PrintStream output) {
        this.inventory = Objects.requireNonNull(inventory, "Inventory is required");
        this.demand = Objects.requireNonNull(demand, "Demand analysis is required");
        this.queue = Objects.requireNonNull(queue, "Request queue is required");
        this.network = network;
        this.input = Objects.requireNonNull(input, "Console input is required");
        this.output = Objects.requireNonNull(output, "Console output is required");
        allocator = new StockAllocator(inventory, network);
        operations = new OperationsService(inventory, queue);
    }

    public void run() {
        output.println("\nRetail Stock Optimisation System");
        boolean running = true;
        while (running && input.hasNextLine()) {
            printMenu();
            String choice = readLine("Choose an option: ");
            if (choice == null) {
                break;
            }
            switch (choice) {
                case "1" -> showInventory();
                case "2" -> searchProduct();
                case "3" -> searchCategory();
                case "4" -> showStoresBelowThreshold();
                case "5" -> showCentresHoldingProduct();
                case "6" -> addProduct();
                case "7" -> removeProduct();
                case "8" -> addStore();
                case "9" -> removeStore();
                case "10" -> setStoreStock();
                case "11" -> submitRequest();
                case "12" -> showRequests();
                case "13" -> processRequests();
                case "14" -> receiveDelivery();
                case "15" -> markUnavailable();
                case "16" -> cancelRequest();
                case "17" -> showDemandAnalysis();
                case "18" -> showRisks();
                case "19" -> undoInventoryChange();
                case "20" -> showOperationHistory();
                case "0" -> running = false;
                default -> output.println("Please enter a number from the menu.");
            }
        }
        output.println("Goodbye.");
    }

    private void printMenu() {
        output.println("\n1 Inventory  2 Find product  3 Find category  4 Below threshold");
        output.println("5 Centres by product  6 Add product  7 Remove product");
        output.println("8 Add store  9 Remove store  10 Set store stock");
        output.println("11 Submit request  12 Pending requests  13 Process requests");
        output.println("14 Delivery  15 Mark unavailable  16 Cancel request");
        output.println("17 Demand analysis  18 Shortage risks  19 Undo stock change");
        output.println("20 Operation history  0 Exit");
    }

    private void showInventory() {
        output.println("Products:");
        inventory.allProducts().stream().sorted(Comparator.comparing(Product::code))
                .forEach(output::println);
        output.println("Distribution centres:");
        inventory.allCentres().stream().sorted(Comparator.comparing(DistributionCentre::id))
                .forEach(centre -> output.printf("%s (%s): %s%n", centre.name(), centre.id(),
                        new TreeMap<>(inventory.centreInventory(centre.id()))));
        output.println("Stores:");
        inventory.allStores().stream().sorted(Comparator.comparing(Store::id))
                .forEach(store -> output.printf("%s (%s): %s%n", store.name(), store.id(),
                        new TreeMap<>(inventory.storeInventory(store.id()))));
        output.println("Pending requests: " + queue.size());
    }

    private void searchProduct() {
        String code = readLine("Product code: ");
        if (code == null) {
            return;
        }
        inventory.findProduct(code).ifPresentOrElse(
                output::println, () -> output.println("Product not found: " + code));
    }

    private void searchCategory() {
        String category = readLine("Category: ");
        if (category == null) {
            return;
        }
        List<Product> products = inventory.productsInCategory(category);
        if (products.isEmpty()) {
            output.println("No products found in category: " + category);
        } else {
            products.stream().sorted(Comparator.comparing(Product::code)).forEach(output::println);
        }
    }

    private void showStoresBelowThreshold() {
        String product = readLine("Product code: ");
        Integer threshold = readInteger("Stock threshold: ");
        if (product == null || threshold == null) {
            return;
        }
        if (inventory.findProduct(product).isEmpty()) {
            output.println("Unknown product: " + product);
            return;
        }
        if (threshold < 0) {
            output.println("Threshold cannot be negative.");
            return;
        }
        List<String> stores = inventory.belowThreshold(product, threshold);
        if (stores.isEmpty()) {
            output.println("No stores are below the threshold.");
        } else {
            stores.stream().sorted().forEach(store ->
                output.printf("%s stock=%d (threshold=%d)%n",
                        store, inventory.storeQuantity(store, product), threshold));
        }
    }

    private void showCentresHoldingProduct() {
        String product = readLine("Product code: ");
        if (product == null) {
            return;
        }
        if (inventory.findProduct(product).isEmpty()) {
            output.println("Unknown product: " + product);
            return;
        }
        Set<String> centreIds = inventory.centresWith(product);
        if (centreIds.isEmpty()) {
            output.println("No distribution centres currently hold " + product + ".");
            return;
        }
        inventory.allCentres().stream().filter(centre -> centreIds.contains(centre.id()))
                .sorted(Comparator.comparing(DistributionCentre::id))
                .forEach(centre -> output.printf("%s (%s): %d%n", centre.name(), centre.id(),
                        inventory.centreQuantity(centre.id(), product)));
    }

    private void addProduct() {
        String code = readLine("Product code: ");
        String name = readLine("Product name: ");
        String category = readLine("Category: ");
        String supplier = readLine("Supplier: ");
        if (code == null || name == null || category == null || supplier == null) {
            return;
        }
        if (code.isBlank() || name.isBlank() || category.isBlank() || supplier.isBlank()) {
            output.println("Product code, name, category and supplier are required.");
            return;
        }
        if (inventory.findProduct(code).isPresent()) {
            output.println("Product already exists: " + code);
            return;
        }
        inventory.addProduct(new Product(code, name, category, supplier));
        output.println("Product added: " + code);
    }

    private void removeProduct() {
        String code = readLine("Product code to remove: ");
        if (code == null) {
            return;
        }
        if (inventory.findProduct(code).isEmpty()) {
            output.println("Product not found: " + code);
            return;
        }
        if (queue.snapshot().stream().anyMatch(request -> request.productCode().equals(code))) {
            output.println("Cannot remove a product with pending replenishment requests.");
            return;
        }
        inventory.removeProduct(code);
        output.println("Product removed: " + code);
    }

    private void addStore() {
        String id = readLine("Store ID: ");
        String name = readLine("Store name: ");
        String region = readLine("Region: ");
        if (id == null || name == null || region == null) {
            return;
        }
        if (id.isBlank() || name.isBlank() || region.isBlank()) {
            output.println("Store ID, name and region are required.");
            return;
        }
        if (inventory.allStores().stream().anyMatch(store -> store.id().equals(id))) {
            output.println("Store already exists: " + id);
            return;
        }
        inventory.addStore(new Store(id, name, region));
        if (network != null) {
            inventory.allCentres().stream().findFirst()
                    .ifPresent(centre -> network.addRoute(centre.id(), id, 25));
        }
        output.println("Store added: " + id);
    }

    private void removeStore() {
        String id = readLine("Store ID to remove: ");
        if (id == null) {
            return;
        }
        if (inventory.allStores().stream().noneMatch(store -> store.id().equals(id))) {
            output.println("Store not found: " + id);
            return;
        }
        if (queue.snapshot().stream().anyMatch(request -> request.storeId().equals(id))) {
            output.println("Cannot remove a store with pending replenishment requests.");
            return;
        }
        inventory.removeStore(id);
        if (network != null) {
            network.removeLocation(id);
        }
        output.println("Store removed: " + id);
    }

    private void setStoreStock() {
        String store = readLine("Store ID: ");
        String product = readLine("Product code: ");
        Integer target = readInteger("New stock level: ");
        if (store == null || product == null || target == null) {
            return;
        }
        if (target < 0) {
            output.println("Stock cannot be negative.");
            return;
        }
        try {
            int current = inventory.storeQuantity(store, product);
            inventory.updateStoreStock(store, product, target - current);
            output.printf("Store %s now holds %d of %s.%n", store, target, product);
        } catch (IllegalArgumentException e) {
            output.println(e.getMessage());
        }
    }

    private void submitRequest() {
        String store = readLine("Store ID: ");
        String product = readLine("Product code: ");
        Integer quantity = readInteger("Quantity required: ");
        Integer dailyDemand = readInteger("Expected daily demand: ");
        Integer deadlineHours = readInteger("Deadline in hours: ");
        String requestedPriority = readLine("Priority (LOW/NORMAL/HIGH/URGENT; blank=automatic): ");
        if (store == null || product == null || quantity == null || dailyDemand == null
                || deadlineHours == null || requestedPriority == null) return;
        if (inventory.allStores().stream().noneMatch(candidate -> candidate.id().equals(store))) {
            output.println("Unknown store: " + store);
            return;
        }
        if (inventory.findProduct(product).isEmpty()) {
            output.println("Unknown product: " + product);
            return;
        }
        if (quantity <= 0 || dailyDemand < 0 || deadlineHours < 0) {
            output.println("Quantity must be positive; demand and deadline cannot be negative.");
            return;
        }
        int currentStock = inventory.storeQuantity(store, product);
        try {
            Priority priority = requestedPriority.isBlank()
                    ? (currentStock == 0 ? Priority.URGENT : Priority.NORMAL)
                    : Priority.valueOf(requestedPriority.toUpperCase(Locale.ROOT));
            ReplenishmentRequest request = new ReplenishmentRequest(
                    store, product, quantity, currentStock, priority, dailyDemand,
                    LocalDateTime.now().plusHours(deadlineHours));
            queue.submit(request);
            output.printf("Request %s added with %s priority.%n", request.id(), priority);
        } catch (IllegalArgumentException e) {
            output.println("Invalid request: " + e.getMessage());
        }
    }

    private void showRequests() {
        List<ReplenishmentRequest> requests = queue.snapshot();
        if (requests.isEmpty()) {
            output.println("No pending replenishment requests.");
            return;
        }
        requests.forEach(request -> output.printf(
                "%s store=%s product=%s remaining=%d/%d stock=%d demand=%d priority=%s deadline=%s%n",
                request.id(), request.storeId(), request.productCode(), request.remaining(),
                request.requested(), request.currentStock(), request.expectedDailyDemand(),
                request.priority(), request.deadline()));
    }

    private void processRequests() {
        List<Allocation> allocations = allocator.process(queue);
        if (allocations.isEmpty()) {
            output.println("No stock could be allocated; requests remain pending.");
        } else {
            allocations.forEach(allocation -> output.printf(
                    "Allocated %d %s from %s to %s%s%n",
                    allocation.quantity(),
                    allocation.productCode(),
                    allocation.centreId(),
                    allocation.storeId(),
                    allocation.partial() ? " (partial)" : ""));
        }
    }

    private void receiveDelivery() {
        String centre = readLine("Centre ID: ");
        String product = readLine("Product code: ");
        Integer quantity = readInteger("Quantity delivered: ");
        if (centre == null || product == null || quantity == null) {
            return;
        }
        try {
            operations.receiveDelivery(centre, product, quantity);
            output.println("Delivery recorded.");
        } catch (IllegalArgumentException e) {
            output.println(e.getMessage());
        }
    }

    private void markUnavailable() {
        String centre = readLine("Centre ID: ");
        String product = readLine("Product code: ");
        if (centre == null || product == null) {
            return;
        }
        try {
            operations.markUnavailable(centre, product);
            output.printf("%s is now unavailable at %s.%n", product, centre);
        } catch (IllegalArgumentException e) {
            output.println(e.getMessage());
        }
    }

    private void cancelRequest() {
        showRequests();
        String id = readLine("Request ID to cancel: ");
        if (id == null) {
            return;
        }
        if (operations.cancelRequest(id)) {
            output.println("Request cancelled.");
        } else {
            output.println("Pending request not found: " + id);
        }
    }

    private void showDemandAnalysis() {
        output.println("Highest-demand products: " + demand.rankProducts());
        output.println("Lowest-demand products: " + demand.lowDemandProducts());
        output.println("Stores ranked by sales demand: " + demand.rankStores());
        output.println("Emerging products: " + demand.emergingProducts());
        String product = readLine("Product code for weekday pattern (blank to skip): ");
        if (product != null && !product.isBlank()) {
            output.println("Average weekday demand: "
                    + demand.averageDemandByWeekday(product, 4, LocalDate.now()));
        }
    }

    private void showRisks() {
        Map<String, Map<String, Double>> demandByStore =
                demand.averageDailyDemandByStoreProduct(14, LocalDate.now());
        List<ShortageMonitor.Risk> risks = new ShortageMonitor().findRisks(inventory, demandByStore, 3);
        if (risks.isEmpty()) {
            output.println("No shortage risks below three days of cover.");
        } else {
            risks.forEach(output::println);
        }
    }

    private void undoInventoryChange() {
        try {
            if (operations.undoLastInventoryChange()) {
                output.println("Last inventory change undone.");
            } else {
                output.println("There is no inventory change to undo.");
            }
        } catch (IllegalArgumentException exception) {
            output.println(exception.getMessage());
        }
    }

    private void showOperationHistory() {
        List<String> events = operations.eventHistory();
        if (events.isEmpty()) {
            output.println("No inventory changes recorded.");
        } else {
            events.forEach(output::println);
        }
    }

    private Integer readInteger(String prompt) {
        String value = readLine(prompt);
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException e) {
            output.println("Please enter a whole number.");
            return null;
        }
    }

    private String readLine(String prompt) {
        output.print(prompt);
        output.flush();
        return input.hasNextLine() ? input.nextLine().trim() : null;
    }
}
