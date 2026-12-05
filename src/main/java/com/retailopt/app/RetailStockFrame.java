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

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class RetailStockFrame extends JFrame {
    private final InventoryService inventory;
    private final DemandAnalysisService demand;
    private final RequestQueue requests;
    private final DistributionNetwork network;
    private final StockAllocator allocator;
    private final OperationsService operations;
    private final DefaultTableModel productsModel = tableModel("Code", "Name", "Category", "Supplier");
    private final DefaultTableModel centreStockModel = tableModel("Centre", "Product", "Quantity");
    private final DefaultTableModel storeStockModel = tableModel("Store", "Product", "Quantity");
    private final DefaultTableModel requestsModel =
            tableModel("Request ID", "Priority", "Store", "Product", "Requested", "Remaining",
                    "Current stock", "Daily demand", "Deadline");
    private final JTable requestsTable = new JTable(requestsModel);
    private final NetworkPanel networkPanel;
    private final JTextArea searchResults = outputArea();
    private final JTextArea demandResults = outputArea();
    private final JTextArea allocationResults = outputArea();
    private final JTextArea eventResults = outputArea();
    private final JTextField searchInput = new JTextField(22);
    private final JComboBox<String> searchType =
            new JComboBox<>(
                    new String[]{
                        "Product code",
                        "Category",
                        "Below-threshold stores",
                        "Centres holding product"
                    });

    public RetailStockFrame(
            InventoryService inventory, DemandAnalysisService demand,
            RequestQueue requests, DistributionNetwork network) {
        super("Retail Stock Optimisation");
        this.inventory = inventory;
        this.demand = demand;
        this.requests = requests;
        this.network = network;
        allocator = new StockAllocator(inventory, network);
        operations = new OperationsService(inventory, requests);
        networkPanel = new NetworkPanel(network);
        requestsTable.setAutoCreateRowSorter(true);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1120, 760);
        setLocationByPlatform(true);
        setLayout(new BorderLayout());
        add(buildHeader(), BorderLayout.NORTH);
        add(buildTabs(), BorderLayout.CENTER);
        refreshAll();
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(28, 57, 78));
        header.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
        JLabel title = new JLabel("Retail Stock Optimisation");
        title.setForeground(Color.WHITE);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        header.add(title, BorderLayout.WEST);
        JLabel subtitle = new JLabel("Inventory, replenishment, demand and distribution network");
        subtitle.setForeground(new Color(218, 231, 239));
        header.add(subtitle, BorderLayout.EAST);
        return header;
    }

    private JTabbedPane buildTabs() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Inventory", buildInventoryTab());
        tabs.addTab("Search", buildSearchTab());
        tabs.addTab("Requests", buildRequestsTab());
        tabs.addTab("Demand & shortages", buildDemandTab());
        tabs.addTab("Network", new JScrollPane(networkPanel));
        tabs.addTab("Activity", buildActivityTab());
        return tabs;
    }

    private JPanel buildInventoryTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        addButton(actions, "Add product", this::addProduct);
        addButton(actions, "Remove product", this::removeProduct);
        addButton(actions, "Add store", this::addStore);
        addButton(actions, "Remove store", this::removeStore);
        addButton(actions, "Set store stock", this::setStoreStock);
        addButton(actions, "Receive delivery", this::receiveDelivery);
        addButton(actions, "Mark unavailable", this::markUnavailable);
        addButton(actions, "Undo inventory change", this::undoInventoryChange);
        addButton(actions, "Refresh", this::refreshAll);
        panel.add(actions, BorderLayout.NORTH);

        JTabbedPane inventoryTabs = new JTabbedPane();
        inventoryTabs.addTab("Products", new JScrollPane(createTable(productsModel)));
        inventoryTabs.addTab("Distribution-centre stock", new JScrollPane(createTable(centreStockModel)));
        inventoryTabs.addTab("Store stock", new JScrollPane(createTable(storeStockModel)));
        panel.add(inventoryTabs, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildSearchTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(searchType);
        controls.add(searchInput);
        addButton(controls, "Search", this::search);
        panel.add(controls, BorderLayout.NORTH);
        panel.add(new JScrollPane(searchResults), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildRequestsTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        addButton(actions, "Submit request", this::submitRequest);
        addButton(actions, "Cancel selected", this::cancelSelectedRequest);
        addButton(actions, "Refresh priorities", this::refreshPriorities);
        addButton(actions, "Process requests", this::processRequests);
        addButton(actions, "Refresh", this::refreshAll);
        panel.add(actions, BorderLayout.NORTH);
        panel.add(new JScrollPane(requestsTable), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildDemandTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        addButton(actions, "Analyse demand and shortage risks", this::analyseDemand);
        panel.add(actions, BorderLayout.NORTH);
        panel.add(new JScrollPane(demandResults), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildActivityTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        addButton(actions, "Refresh activity", this::refreshActivity);
        panel.add(actions, BorderLayout.NORTH);
        JTabbedPane activityTabs = new JTabbedPane();
        activityTabs.addTab("Allocations", new JScrollPane(allocationResults));
        activityTabs.addTab("Inventory events", new JScrollPane(eventResults));
        panel.add(activityTabs, BorderLayout.CENTER);
        return panel;
    }

    private void addProduct() {
        String code = ask("Product code");
        String name = ask("Product name");
        String category = ask("Category");
        String supplier = ask("Supplier");
        if (code == null || name == null || category == null || supplier == null) {
            return;
        }
        if (code.isBlank() || name.isBlank() || category.isBlank() || supplier.isBlank()) {
            showError("All product fields are required.");
            return;
        }
        if (inventory.findProduct(code).isPresent()) {
            showError("Product already exists: " + code);
            return;
        }
        inventory.addProduct(new Product(code, name, category, supplier));
        refreshAll();
    }

    private void removeProduct() {
        String code = ask("Product code to remove");
        if (code == null) {
            return;
        }
        if (inventory.findProduct(code).isEmpty()) {
            showError("Product not found: " + code);
            return;
        }
        if (requests.snapshot().stream().anyMatch(request -> request.productCode().equals(code))) {
            showError("Cancel pending requests for this product before removing it.");
            return;
        }
        inventory.removeProduct(code);
        refreshAll();
    }

    private void addStore() {
        String id = ask("Store ID");
        String name = ask("Store name");
        String region = ask("Region");
        if (id == null || name == null || region == null) {
            return;
        }
        if (id.isBlank() || name.isBlank() || region.isBlank()) {
            showError("All store fields are required.");
            return;
        }
        if (inventory.allStores().stream().anyMatch(store -> store.id().equals(id))) {
            showError("Store already exists: " + id);
            return;
        }
        inventory.addStore(new Store(id, name, region));
        inventory.allCentres().stream().min(Comparator.comparing(DistributionCentre::id))
                .ifPresent(centre -> network.addRoute(centre.id(), id, 25));
        networkPanel.repaint();
        refreshAll();
    }

    private void removeStore() {
        String id = ask("Store ID to remove");
        if (id == null) {
            return;
        }
        if (inventory.allStores().stream().noneMatch(store -> store.id().equals(id))) {
            showError("Store not found: " + id);
            return;
        }
        if (requests.snapshot().stream().anyMatch(request -> request.storeId().equals(id))) {
            showError("Cancel pending requests for this store before removing it.");
            return;
        }
        inventory.removeStore(id);
        network.removeLocation(id);
        networkPanel.repaint();
        refreshAll();
    }

    private void setStoreStock() {
        String store = ask("Store ID");
        String product = ask("Product code");
        Integer target = askInteger("New stock level");
        if (store == null || product == null || target == null) {
            return;
        }
        if (target < 0) {
            showError("Stock cannot be negative.");
            return;
        }
        try {
            inventory.updateStoreStock(store, product, target - inventory.storeQuantity(store, product));
            refreshAll();
        } catch (IllegalArgumentException exception) {
            showError(exception.getMessage());
        }
    }

    private void receiveDelivery() {
        String centre = ask("Distribution-centre ID");
        String product = ask("Product code");
        Integer quantity = askInteger("Quantity delivered");
        if (centre == null || product == null || quantity == null) {
            return;
        }
        try {
            operations.receiveDelivery(centre, product, quantity);
            refreshAll();
        } catch (IllegalArgumentException exception) {
            showError(exception.getMessage());
        }
    }

    private void markUnavailable() {
        String centre = ask("Distribution-centre ID");
        String product = ask("Product code");
        if (centre == null || product == null) {
            return;
        }
        try {
            operations.markUnavailable(centre, product);
            refreshAll();
        } catch (IllegalArgumentException exception) {
            showError(exception.getMessage());
        }
    }

    private void undoInventoryChange() {
        try {
            if (!operations.undoLastInventoryChange()) {
                showMessage("There is no inventory change to undo.");
                return;
            }
            refreshAll();
        } catch (IllegalArgumentException exception) {
            showError(exception.getMessage());
        }
    }

    private void search() {
        String term = searchInput.getText().trim();
        if (term.isEmpty()) {
            showError("Enter a search term.");
            return;
        }
        StringBuilder result = new StringBuilder();
        try {
            switch ((String) searchType.getSelectedItem()) {
                case "Product code" -> inventory.findProduct(term)
                        .ifPresentOrElse(product -> result.append(product), () -> result.append("Product not found."));
                case "Category" -> inventory.productsInCategory(term).forEach(product ->
                        result.append(product).append(System.lineSeparator()));
                case "Below-threshold stores" -> {
                    String[] values = term.split(",", 2);
                    if (values.length != 2) {
                        throw new IllegalArgumentException("Use productCode,threshold.");
                    }
                    String product = values[0].trim();
                    if (inventory.findProduct(product).isEmpty()) {
                        throw new IllegalArgumentException("Unknown product: " + product);
                    }
                    int threshold = Integer.parseInt(values[1].trim());
                    if (threshold < 0) {
                        throw new IllegalArgumentException("Threshold cannot be negative.");
                    }
                    inventory.belowThreshold(product, threshold).forEach(store ->
                            result.append(store).append(": ")
                                    .append(inventory.storeQuantity(store, product))
                                    .append(System.lineSeparator()));
                }
                case "Centres holding product" -> {
                    String product = term;
                    if (inventory.findProduct(product).isEmpty()) {
                        throw new IllegalArgumentException("Unknown product: " + product);
                    }
                    Set<String> centreIds = inventory.centresWith(product);
                    inventory.allCentres().stream().filter(centre -> centreIds.contains(centre.id()))
                            .sorted(Comparator.comparing(DistributionCentre::id))
                            .forEach(centre -> result.append(centre.id()).append(": ")
                                    .append(inventory.centreQuantity(centre.id(), product))
                                    .append(System.lineSeparator()));
                }
                default -> throw new IllegalStateException("Unknown search type.");
            }
        } catch (NumberFormatException exception) {
            result.setLength(0);
            result.append("Threshold must be a whole number.");
        } catch (IllegalArgumentException exception) {
            result.setLength(0);
            result.append(exception.getMessage());
        }
        searchResults.setText(result.isEmpty() ? "No matching records." : result.toString());
    }

    private void submitRequest() {
        if (inventory.allStores().isEmpty() || inventory.allProducts().isEmpty()) {
            showError("Add at least one store and one product before submitting a request.");
            return;
        }
        String store = ask("Store ID");
        String product = ask("Product code");
        Integer quantity = askInteger("Quantity required");
        Integer dailyDemand = askInteger("Expected daily demand");
        Integer hours = askInteger("Deadline in hours");
        if (store == null || product == null || quantity == null || dailyDemand == null || hours == null) {
            return;
        }
        Object selectedPriority = JOptionPane.showInputDialog(this, "Priority", "Submit request",
                JOptionPane.QUESTION_MESSAGE, null, Priority.values(), Priority.NORMAL);
        if (!(selectedPriority instanceof Priority priority)) {
            return;
        }
        try {
            int currentStock = inventory.storeQuantity(store, product);
            requests.submit(new ReplenishmentRequest(store, product, quantity, currentStock, priority,
                    dailyDemand, LocalDateTime.now().plusHours(hours)));
            refreshAll();
        } catch (IllegalArgumentException exception) {
            showError(exception.getMessage());
        }
    }

    private void cancelSelectedRequest() {
        int selected = requestsTable.getSelectedRow();
        if (selected < 0) {
            showError("Select a pending request first.");
            return;
        }
        String id = String.valueOf(requestsModel.getValueAt(requestsTable.convertRowIndexToModel(selected), 0));
        if (!requests.cancel(id)) {
            showError("The selected request is no longer pending.");
        }
        refreshAll();
    }

    private void processRequests() {
        try {
            List<Allocation> allocations = allocator.process(requests);
            refreshAll();
            if (allocations.isEmpty()) {
                showMessage("No stock could be allocated; unfilled requests remain pending.");
            } else {
                showMessage("Allocated " + allocations.stream().mapToInt(Allocation::quantity).sum()
                        + " units across " + allocations.size() + " allocation(s).");
            }
        } catch (IllegalArgumentException exception) {
            showError(exception.getMessage());
        }
    }

    private void refreshPriorities() {
        operations.refreshPriorities(LocalDateTime.now(), Duration.ofHours(12));
        refreshRequests();
    }

    private void analyseDemand() {
        LocalDate today = LocalDate.now();
        StringBuilder result = new StringBuilder();
        result.append("Highest-demand products\n").append(demand.topProducts(10))
                .append("\n\nLowest-demand products\n").append(limit(demand.lowDemandProducts(), 10))
                .append("\n\nStores with greatest sales demand\n").append(limit(demand.rankStores(), 10))
                .append("\n\nEmerging products\n").append(demand.emergingProducts(today, 7, 1.5));

        Map<String, Map<String, Double>> dailyDemand =
                demand.averageDailyDemandByStoreProduct(14, today);
        List<ShortageMonitor.Risk> risks =
                new ShortageMonitor().findRisks(inventory, dailyDemand, 3);
        result.append("\n\nStore/product pairs below three days of stock cover\n");
        if (risks.isEmpty()) {
            result.append("No shortage risks identified.");
        } else {
            risks.stream().limit(30).forEach(risk -> result.append(risk).append('\n'));
        }

        List<Product> products = new ArrayList<>(inventory.allProducts());
        if (!products.isEmpty()) {
            result.append("\nAverage weekday demand for ").append(products.getFirst().code()).append('\n')
                    .append(demand.averageDemandByWeekday(products.getFirst().code(), 4, today));
        }
        demandResults.setText(result.toString());
    }

    private void refreshAll() {
        refreshProducts();
        refreshStock();
        refreshRequests();
        refreshActivity();
    }

    private void refreshProducts() {
        clear(productsModel);
        inventory.allProducts().stream().sorted(Comparator.comparing(Product::code))
                .forEach(product -> productsModel.addRow(new Object[]{
                        product.code(), product.name(), product.category(), product.supplier()}));
    }

    private void refreshStock() {
        clear(centreStockModel);
        inventory.allCentres().stream().sorted(Comparator.comparing(DistributionCentre::id))
                .forEach(centre -> inventory.centreInventory(centre.id()).entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .forEach(stock -> centreStockModel.addRow(
                                new Object[]{centre.id(), stock.getKey(), stock.getValue()})));
        clear(storeStockModel);
        inventory.allStores().stream().sorted(Comparator.comparing(Store::id))
                .forEach(store -> inventory.storeInventory(store.id()).entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .forEach(stock -> storeStockModel.addRow(
                                new Object[]{store.id(), stock.getKey(), stock.getValue()})));
    }

    private void refreshRequests() {
        clear(requestsModel);
        requests.snapshot().forEach(request -> requestsModel.addRow(new Object[]{
                request.id(), request.priority(), request.storeId(), request.productCode(),
                request.requested(), request.remaining(), request.currentStock(),
                request.expectedDailyDemand(), request.deadline()}));
    }

    private void refreshActivity() {
        StringBuilder allocations = new StringBuilder("Allocation history\n");
        if (allocator.allocationHistory().isEmpty()) {
            allocations.append("No allocations yet.");
        } else {
            allocator.allocationHistory()
                    .forEach(allocation -> allocations.append(allocation).append('\n'));
        }
        allocationResults.setText(allocations.toString());

        StringBuilder events = new StringBuilder("Inventory operations\n");
        if (operations.eventHistory().isEmpty()) {
            events.append("No inventory changes recorded.");
        } else {
            operations.eventHistory().forEach(event -> events.append(event).append('\n'));
        }
        eventResults.setText(events.toString());
    }

    private static <T> List<T> limit(List<T> values, int count) {
        return values.stream().limit(count).toList();
    }

    private static DefaultTableModel tableModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private static void clear(DefaultTableModel model) {
        model.setRowCount(0);
    }

    private static JTable createTable(DefaultTableModel model) {
        JTable table = new JTable(model);
        table.setAutoCreateRowSorter(true);
        return table;
    }

    private static JTextArea outputArea() {
        JTextArea area = new JTextArea();
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        return area;
    }

    private void addButton(JPanel panel, String label, Runnable action) {
        JButton button = new JButton(label);
        button.addActionListener(event -> action.run());
        panel.add(button);
    }

    private String ask(String prompt) {
        String value = JOptionPane.showInputDialog(this, prompt);
        return value == null ? null : value.trim();
    }

    private Integer askInteger(String prompt) {
        String value = ask(prompt);
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException exception) {
            showError("Enter a whole number for " + prompt.toLowerCase() + ".");
            return null;
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Unable to complete", JOptionPane.ERROR_MESSAGE);
    }

    private void showMessage(String message) {
        JOptionPane.showMessageDialog(this, message);
    }

    private static final class NetworkPanel extends JPanel {
        private final DistributionNetwork network;

        private NetworkPanel(DistributionNetwork network) {
            this.network = network;
            setBackground(Color.WHITE);
            setPreferredSize(network.locations().size() > 40
                    ? new java.awt.Dimension(1200, 900) : new java.awt.Dimension(850, 560));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D drawing = (Graphics2D) graphics.create();
            drawing.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            List<String> locations = network.locations();
            if (locations.isEmpty()) {
                drawing.setColor(Color.DARK_GRAY);
                drawing.drawString("No distribution routes are configured.", 24, 32);
                drawing.dispose();
                return;
            }

            Map<String, Point> points = positions(locations);
            drawing.setColor(new Color(166, 181, 190));
            for (DistributionNetwork.Route route : network.routes()) {
                Point first = points.get(route.firstLocation());
                Point second = points.get(route.secondLocation());
                drawing.drawLine(first.x, first.y, second.x, second.y);
                int middleX = (first.x + second.x) / 2;
                int middleY = (first.y + second.y) / 2;
                if (locations.size() <= 40) {
                    drawing.setColor(new Color(78, 93, 102));
                    drawing.drawString(Integer.toString(route.distance()), middleX + 3, middleY - 3);
                }
                drawing.setColor(new Color(166, 181, 190));
            }

            int labelInterval = Math.max(1, (locations.size() + 39) / 40);
            int nodeRadius = locations.size() > 40 ? 5 : 12;
            for (int index = 0; index < locations.size(); index++) {
                String location = locations.get(index);
                Point point = points.get(location);
                boolean centre = location.startsWith("DC");
                drawing.setColor(centre ? new Color(34, 111, 172) : new Color(41, 143, 101));
                drawing.fillOval(point.x - nodeRadius, point.y - nodeRadius, nodeRadius * 2, nodeRadius * 2);
                drawing.setColor(Color.WHITE);
                drawing.drawOval(point.x - nodeRadius, point.y - nodeRadius, nodeRadius * 2, nodeRadius * 2);
                if (locations.size() <= 40 || centre || index % labelInterval == 0) {
                    drawing.setColor(new Color(35, 48, 57));
                    drawing.drawString(location, point.x + nodeRadius + 3, point.y + 5);
                }
            }
            drawing.dispose();
        }

        private Map<String, Point> positions(List<String> locations) {
            Map<String, Point> points = new HashMap<>();
            double radius = Math.max(70, Math.min(getWidth(), getHeight()) * 0.38);
            double centreX = getWidth() / 2.0;
            double centreY = getHeight() / 2.0;
            for (int index = 0; index < locations.size(); index++) {
                double angle = -Math.PI / 2 + 2 * Math.PI * index / locations.size();
                points.put(locations.get(index), new Point(
                        (int) (centreX + radius * Math.cos(angle)),
                        (int) (centreY + radius * Math.sin(angle))));
            }
            return points;
        }
    }
}
