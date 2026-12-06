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
import com.retailopt.service.OperationsService.InventoryEvent;
import com.retailopt.service.RequestQueue;
import com.retailopt.service.ShortageMonitor;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.RowFilter;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Component;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public final class RetailStockFrame extends JFrame {
    private final InventoryService inventory;
    private final DemandAnalysisService demand;
    private final RequestQueue requests;
    private final DistributionNetwork network;
    private final StockAllocator allocator;
    private final OperationsService operations;
    private final DefaultTableModel productsModel =
            tableModel("Code", "Product", "Category", "Supplier", "Centre units", "Store units");
    private final DefaultTableModel locationsModel =
            tableModel("Type", "ID", "Name", "Region", "Products stocked", "Units on hand");
    private final DefaultTableModel centreStockModel =
            tableModel("Centre ID", "Centre name", "Product", "Product name", "Quantity", "Availability");
    private final DefaultTableModel storeStockModel =
            tableModel("Store ID", "Store name", "Product", "Product name", "Quantity", "Availability");
    private final DefaultTableModel availabilityModel =
            tableModel("Product", "Name", "Centre units", "Store units", "Centres holding stock");
    private final DefaultTableModel requestsModel =
            tableModel("Request ID", "Priority", "Store ID", "Store", "Product ID", "Product",
                    "Requested", "Remaining", "Current stock", "Daily demand (units/day)", "Deadline");
    private final DefaultTableModel shortagesModel =
            tableModel("Store", "Product", "Stock units", "Daily use (units/day)", "Whole days cover");
    private final DefaultTableModel productDemandModel =
            tableModel("Rank", "Product ID", "Product", "Category", "Units sold");
    private final DefaultTableModel storeDemandModel =
            tableModel("Rank", "Store ID", "Retailer", "Units sold");
    private final DefaultTableModel emergingDemandModel =
            tableModel("Product ID", "Product", "Category", "Historical units");
    private final DefaultTableModel weekdayDemandModel =
            tableModel("Weekday", "Average units sold");
    private final DefaultTableModel allocationHistoryModel =
            tableModel("Request ID", "Centre", "Retailer", "Product ID", "Product", "Units", "Result");
    private final DefaultTableModel operationHistoryModel =
            tableModel("Time", "Operation", "Centre ID", "Centre", "Product ID", "Product", "Unit change");
    private final DefaultTableModel searchModel = tableModel();
    private final JTable requestsTable = new JTable(requestsModel);
    private final JTable productDemandTable = createTable(productDemandModel);
    private final JTable storeDemandTable = createTable(storeDemandModel);
    private final JTable emergingDemandTable = createTable(emergingDemandModel);
    private final JTable weekdayDemandTable = createTable(weekdayDemandModel);
    private final JTable searchTable = createTable(searchModel);
    private final JTable allocationHistoryTable = createTable(allocationHistoryModel);
    private final JTable operationHistoryTable = createTable(operationHistoryModel);
    private final TableRowSorter<DefaultTableModel> searchSorter = new TableRowSorter<>(searchModel);
    private final NetworkPanel networkPanel;
    private final JTextField searchInput = new JTextField(32);
    private final JComboBox<String> searchType =
            new JComboBox<>(new String[]{"Products", "Product categories", "Retailers", "Distribution centres",
                    "Centre stock", "Retailer stock", "Product availability", "Pending requests", "Shortage risks"});
    private final JComboBox<ManagementOperation> managementOperation =
            new JComboBox<>(ManagementOperation.values());
    private final JPanel managementFields = new JPanel(new GridLayout(0, 2, 8, 6));
    private final JLabel managementStatus = new JLabel("Choose an operation.");
    private final JLabel searchCount = new JLabel();
    private JLabel overviewSummary;
    private final Map<String, JTextField> textFields = new HashMap<>();
    private final Map<String, JComboBox<EntityChoice>> entitySelectors = new HashMap<>();
    private JComboBox<Priority> prioritySelector;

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
        styleTable(requestsTable);
        searchTable.setRowSorter(searchSorter);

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
        tabs.addTab("Overview", buildOverviewTab());
        tabs.addTab("Manage & data", buildManagementTab());
        tabs.addTab("Search", buildSearchTab());
        tabs.addTab("Demand & shortages", buildDemandTab());
        tabs.addTab("Network", new JScrollPane(networkPanel));
        tabs.addTab("Activity", buildActivityTab());
        return tabs;
    }

    private JPanel buildOverviewTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JLabel summary = new JLabel();
        panel.add(summary, BorderLayout.NORTH);

        JPanel tables = new JPanel(new GridLayout(3, 2, 8, 8));
        tables.add(tableCard("Products and suppliers", productsModel));
        tables.add(tableCard("Distribution centres and retailers", locationsModel));
        tables.add(tableCard("Distribution-centre stock", centreStockModel));
        tables.add(tableCard("Retail-store stock", storeStockModel));
        tables.add(tableCard("Pending replenishment requests", requestsModel));
        tables.add(tableCard("Shortage risks", shortagesModel));
        panel.add(tables, BorderLayout.CENTER);
        overviewSummary = summary;
        return panel;
    }

    private JPanel buildManagementTab() {
        JPanel form = new JPanel(new BorderLayout(8, 8));
        form.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JPanel selector = new JPanel(new BorderLayout(6, 6));
        selector.add(new JLabel("Choose what to manage:"), BorderLayout.NORTH);
        selector.add(managementOperation, BorderLayout.CENTER);
        form.add(selector, BorderLayout.NORTH);
        form.add(new JScrollPane(managementFields), BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(6, 6));
        JButton apply = new JButton("Apply operation");
        apply.addActionListener(event -> applyManagementOperation());
        footer.add(apply, BorderLayout.WEST);
        footer.add(managementStatus, BorderLayout.CENTER);
        form.add(footer, BorderLayout.SOUTH);

        JTabbedPane dataTabs = new JTabbedPane();
        dataTabs.addTab("Products", new JScrollPane(createTable(productsModel)));
        dataTabs.addTab("Locations", new JScrollPane(createTable(locationsModel)));
        dataTabs.addTab("Availability", new JScrollPane(createTable(availabilityModel)));
        dataTabs.addTab("Centre stock", new JScrollPane(createTable(centreStockModel)));
        dataTabs.addTab("Store stock", new JScrollPane(createTable(storeStockModel)));
        dataTabs.addTab("Requests", new JScrollPane(requestsTable));
        dataTabs.addTab("Shortages", new JScrollPane(createTable(shortagesModel)));
        JPanel data = new JPanel(new BorderLayout(6, 6));
        data.setBorder(BorderFactory.createEmptyBorder(10, 0, 10, 10));
        data.add(new JLabel("Current data — these tables stay visible while you manage records"),
                BorderLayout.NORTH);
        data.add(dataTabs, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, form, data);
        split.setResizeWeight(0.42);
        split.setDividerLocation(450);
        managementOperation.addActionListener(event -> rebuildManagementForm());
        rebuildManagementForm();
        JPanel panel = new JPanel(new BorderLayout());
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildSearchTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Data to search"));
        controls.add(searchType);
        controls.add(new JLabel("Filter by any visible value"));
        controls.add(searchInput);
        panel.add(controls, BorderLayout.NORTH);
        panel.add(new JScrollPane(searchTable), BorderLayout.CENTER);
        searchCount.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        panel.add(searchCount, BorderLayout.SOUTH);
        searchType.addActionListener(event -> refreshSearchTable());
        searchInput.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                applySearchFilter();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                applySearchFilter();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                applySearchFilter();
            }
        });
        refreshSearchTable();
        return panel;
    }

    private JPanel buildDemandTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JLabel note = new JLabel("Whole units only: average daily demand is rounded up; stock cover shows complete days.");
        note.setBorder(BorderFactory.createEmptyBorder(8, 10, 4, 10));
        panel.add(note, BorderLayout.NORTH);
        JTabbedPane demandTabs = new JTabbedPane();
        demandTabs.addTab("Product demand", new JScrollPane(productDemandTable));
        demandTabs.addTab("Retailer demand", new JScrollPane(storeDemandTable));
        demandTabs.addTab("Emerging products", new JScrollPane(emergingDemandTable));
        demandTabs.addTab("Weekday demand", new JScrollPane(weekdayDemandTable));
        demandTabs.addTab("Shortage risks", new JScrollPane(createTable(shortagesModel)));
        panel.add(demandTabs, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildActivityTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        addButton(actions, "Refresh activity", this::refreshActivity);
        panel.add(actions, BorderLayout.NORTH);
        JTabbedPane activityTabs = new JTabbedPane();
        activityTabs.addTab("Allocations", new JScrollPane(allocationHistoryTable));
        activityTabs.addTab("Inventory operations", new JScrollPane(operationHistoryTable));
        panel.add(activityTabs, BorderLayout.CENTER);
        return panel;
    }

    private void rebuildManagementForm() {
        managementFields.removeAll();
        textFields.clear();
        entitySelectors.clear();
        prioritySelector = null;
        switch ((ManagementOperation) managementOperation.getSelectedItem()) {
            case PRODUCT -> buildProductForm();
            case REMOVE_PRODUCT -> addEntitySelector("Product", "product", EntityType.PRODUCT, false, null);
            case STORE -> buildStoreForm();
            case REMOVE_STORE -> addEntitySelector("Retail store", "store", EntityType.STORE, false, null);
            case CENTRE -> buildCentreForm();
            case STORE_STOCK -> {
                addEntitySelector("Retail store", "store", EntityType.STORE, true, ManagementOperation.STORE);
                addEntitySelector("Product", "product", EntityType.PRODUCT, true, ManagementOperation.PRODUCT);
                addTextField("New store quantity", "quantity", "0");
            }
            case CENTRE_STOCK -> {
                addEntitySelector("Distribution centre", "centre", EntityType.CENTRE, true, ManagementOperation.CENTRE);
                addEntitySelector("Product", "product", EntityType.PRODUCT, true, ManagementOperation.PRODUCT);
                addTextField("New centre quantity", "quantity", "0");
            }
            case DELIVERY -> {
                addEntitySelector("Distribution centre", "centre", EntityType.CENTRE, true, ManagementOperation.CENTRE);
                addEntitySelector("Product", "product", EntityType.PRODUCT, true, ManagementOperation.PRODUCT);
                addTextField("Delivered quantity", "quantity", "100");
            }
            case UNAVAILABLE -> {
                addEntitySelector("Distribution centre", "centre", EntityType.CENTRE, false, null);
                addEntitySelector("Product", "product", EntityType.PRODUCT, false, null);
            }
            case REQUEST -> buildRequestForm();
            case CANCEL_REQUEST -> addEntitySelector(
                    "Pending request", "request", EntityType.REQUEST, false, null);
            case PROCESS_REQUESTS -> addRow(new JLabel(
                    "Allocate available stock to pending requests in priority order."));
            case REFRESH_PRIORITIES -> addRow(new JLabel(
                    "Promote requests with deadlines within the next 12 hours."));
            case UNDO -> addRow(new JLabel("Reverse the last delivery or unavailable-stock operation."));
        }
        managementFields.revalidate();
        managementFields.repaint();
    }

    private void buildProductForm() {
        JComboBox<EntityChoice> product = addEntitySelector(
                "Existing product / new product", "product", EntityType.PRODUCT, true, null);
        addTextField("Product code", "id", "");
        addTextField("Product name", "name", "");
        addTextField("Category", "category", "");
        addTextField("Supplier", "supplier", "");
        product.addActionListener(event -> populateProductFields());
        populateProductFields();
    }

    private void buildStoreForm() {
        JComboBox<EntityChoice> store = addEntitySelector(
                "Existing retailer / new retailer", "store", EntityType.STORE, true, null);
        addTextField("Store ID", "id", "");
        addTextField("Store name", "name", "");
        addTextField("Region", "region", "");
        store.addActionListener(event -> populateStoreFields());
        populateStoreFields();
    }

    private void buildCentreForm() {
        JComboBox<EntityChoice> centre = addEntitySelector(
                "Existing centre / new centre", "centre", EntityType.CENTRE, true, null);
        addTextField("Centre ID", "id", "");
        addTextField("Centre name", "name", "");
        addTextField("Region", "region", "");
        centre.addActionListener(event -> populateCentreFields());
        populateCentreFields();
    }

    private void buildRequestForm() {
        JComboBox<EntityChoice> store = addEntitySelector(
                "Retail store", "store", EntityType.STORE, true, ManagementOperation.STORE);
        JComboBox<EntityChoice> product = addEntitySelector(
                "Product", "product", EntityType.PRODUCT, true, ManagementOperation.PRODUCT);
        addTextField("Quantity required", "quantity", "100");
        JLabel currentStock = new JLabel();
        addRow(new JLabel("Current store stock"), currentStock);
        JLabel historicalDemand = new JLabel();
        addRow(new JLabel("Historical average / day"), historicalDemand);
        addTextField("Expected demand / day", "demand", "0");
        prioritySelector = new JComboBox<>(Priority.values());
        prioritySelector.setSelectedItem(Priority.NORMAL);
        addRow(new JLabel("Request priority"), prioritySelector);
        addTextField("Deadline in hours", "deadline", "24");

        Runnable updateDemandPreview = () -> {
            String storeId = selectedId("store");
            String productCode = selectedId("product");
            if (storeId == null || productCode == null) {
                currentStock.setText("Choose a store and product");
                historicalDemand.setText("-");
                return;
            }
            int stock = inventory.storeQuantity(storeId, productCode);
            double average = demand.averageDailyDemandByStoreProduct(14, LocalDate.now())
                    .getOrDefault(storeId, Map.of()).getOrDefault(productCode, 0.0);
            currentStock.setText(Integer.toString(stock));
            int wholeUnitsPerDay = (int) Math.ceil(average);
            historicalDemand.setText(wholeUnitsPerDay + " units/day");
            textFields.get("demand").setText(Integer.toString(wholeUnitsPerDay));
        };
        store.addActionListener(event -> updateDemandPreview.run());
        product.addActionListener(event -> updateDemandPreview.run());
        updateDemandPreview.run();
    }

    private void populateProductFields() {
        EntityChoice selected = selectedChoice("product");
        JTextField code = textFields.get("id");
        if (selected == null || selected.id() == null) {
            code.setText("");
            code.setEditable(true);
            textFields.get("name").setText("");
            textFields.get("category").setText("");
            textFields.get("supplier").setText("");
            return;
        }
        Product product = inventory.findProduct(selected.id()).orElseThrow();
        code.setText(product.code());
        code.setEditable(false);
        textFields.get("name").setText(product.name());
        textFields.get("category").setText(product.category());
        textFields.get("supplier").setText(product.supplier());
    }

    private void populateStoreFields() {
        EntityChoice selected = selectedChoice("store");
        JTextField id = textFields.get("id");
        if (selected == null || selected.id() == null) {
            id.setText("");
            id.setEditable(true);
            textFields.get("name").setText("");
            textFields.get("region").setText("");
            return;
        }
        Store store = inventory.allStores().stream()
                .filter(candidate -> candidate.id().equals(selected.id())).findFirst().orElseThrow();
        id.setText(store.id());
        id.setEditable(false);
        textFields.get("name").setText(store.name());
        textFields.get("region").setText(store.region());
    }

    private void populateCentreFields() {
        EntityChoice selected = selectedChoice("centre");
        JTextField id = textFields.get("id");
        if (selected == null || selected.id() == null) {
            id.setText("");
            id.setEditable(true);
            textFields.get("name").setText("");
            textFields.get("region").setText("");
            return;
        }
        DistributionCentre centre = inventory.allCentres().stream()
                .filter(candidate -> candidate.id().equals(selected.id())).findFirst().orElseThrow();
        id.setText(centre.id());
        id.setEditable(false);
        textFields.get("name").setText(centre.name());
        textFields.get("region").setText(centre.region());
    }

    private void applyManagementOperation() {
        try {
            String result = switch ((ManagementOperation) managementOperation.getSelectedItem()) {
                case PRODUCT -> saveProduct();
                case REMOVE_PRODUCT -> removeProduct();
                case STORE -> saveStore();
                case REMOVE_STORE -> removeStore();
                case CENTRE -> saveCentre();
                case STORE_STOCK -> setStoreStock();
                case CENTRE_STOCK -> setCentreStock();
                case DELIVERY -> receiveDelivery();
                case UNAVAILABLE -> markUnavailable();
                case REQUEST -> submitRequest();
                case CANCEL_REQUEST -> cancelRequest();
                case PROCESS_REQUESTS -> processRequests();
                case REFRESH_PRIORITIES -> refreshPriorities();
                case UNDO -> undoInventoryChange();
            };
            refreshAll();
            managementStatus.setText(result);
        } catch (IllegalArgumentException | ArithmeticException exception) {
            showError(exception.getMessage());
        }
    }

    private String saveProduct() {
        EntityChoice selected = selectedChoice("product");
        String code = selected == null || selected.id() == null
                ? requiredText("id", "Product code") : selected.id();
        Product product = new Product(code, requiredText("name", "Product name"),
                requiredText("category", "Category"), requiredText("supplier", "Supplier"));
        if ((selected == null || selected.id() == null) && inventory.findProduct(code).isPresent()) {
            throw new IllegalArgumentException("Product code already exists: " + code);
        }
        inventory.addProduct(product);
        return (selected == null || selected.id() == null ? "Added " : "Updated ") + code + ".";
    }

    private String removeProduct() {
        String code = requireSelection("product", "Choose a product to remove");
        if (requests.snapshot().stream().anyMatch(request -> request.productCode().equals(code))) {
            throw new IllegalArgumentException("Cancel pending requests for this product before removing it.");
        }
        inventory.removeProduct(code);
        return "Removed product " + code + ".";
    }

    private String saveStore() {
        EntityChoice selected = selectedChoice("store");
        String id = selected == null || selected.id() == null
                ? requiredText("id", "Store ID") : selected.id();
        Store store = new Store(id, requiredText("name", "Store name"), requiredText("region", "Region"));
        if ((selected == null || selected.id() == null)
                && inventory.allStores().stream().anyMatch(existing -> existing.id().equals(id))) {
            throw new IllegalArgumentException("Store ID already exists: " + id);
        }
        inventory.addStore(store);
        if (selected == null || selected.id() == null) {
            inventory.allCentres().stream().min(Comparator.comparing(DistributionCentre::id))
                    .ifPresent(centre -> network.addRoute(centre.id(), id, 25));
        }
        return (selected == null || selected.id() == null ? "Added " : "Updated ") + id + ".";
    }

    private String removeStore() {
        String id = requireSelection("store", "Choose a retailer to remove");
        if (requests.snapshot().stream().anyMatch(request -> request.storeId().equals(id))) {
            throw new IllegalArgumentException("Cancel pending requests for this store before removing it.");
        }
        inventory.removeStore(id);
        network.removeLocation(id);
        return "Removed retailer " + id + ".";
    }

    private String saveCentre() {
        EntityChoice selected = selectedChoice("centre");
        String id = selected == null || selected.id() == null
                ? requiredText("id", "Centre ID") : selected.id();
        DistributionCentre centre = new DistributionCentre(
                id, requiredText("name", "Centre name"), requiredText("region", "Region"));
        if ((selected == null || selected.id() == null)
                && inventory.allCentres().stream().anyMatch(existing -> existing.id().equals(id))) {
            throw new IllegalArgumentException("Centre ID already exists: " + id);
        }
        inventory.addCentre(centre);
        if (selected == null || selected.id() == null) {
            for (Store store : inventory.allStores()) network.addRoute(id, store.id(), 25);
        }
        return (selected == null || selected.id() == null ? "Added " : "Updated ") + id + ".";
    }

    private String setStoreStock() {
        String store = requireSelection("store", "Choose a retailer");
        String product = requireSelection("product", "Choose a product");
        int target = requiredInteger("quantity", "New store quantity");
        if (target < 0) throw new IllegalArgumentException("Stock cannot be negative.");
        inventory.updateStoreStock(store, product, target - inventory.storeQuantity(store, product));
        return "Updated store " + store + " to " + target + " units of " + product + ".";
    }

    private String setCentreStock() {
        String centre = requireSelection("centre", "Choose a distribution centre");
        String product = requireSelection("product", "Choose a product");
        int target = requiredInteger("quantity", "New centre quantity");
        if (target < 0) throw new IllegalArgumentException("Stock cannot be negative.");
        inventory.updateCentreStock(
                centre, product, target - inventory.centreQuantity(centre, product));
        return "Updated centre " + centre + " to " + target + " units of " + product + ".";
    }

    private String receiveDelivery() {
        String centre = requireSelection("centre", "Choose a distribution centre");
        String product = requireSelection("product", "Choose a product");
        operations.receiveDelivery(centre, product, requiredInteger("quantity", "Delivered quantity"));
        return "Delivery recorded at " + centre + ".";
    }

    private String markUnavailable() {
        String centre = requireSelection("centre", "Choose a distribution centre");
        String product = requireSelection("product", "Choose a product");
        operations.markUnavailable(centre, product);
        return product + " marked unavailable at " + centre + ".";
    }

    private String submitRequest() {
        String store = requireSelection("store", "Choose a retailer");
        String product = requireSelection("product", "Choose a product");
        int quantity = requiredInteger("quantity", "Quantity required");
        int expectedDemand = requiredInteger("demand", "Expected demand per day");
        int deadlineHours = requiredInteger("deadline", "Deadline in hours");
        if (deadlineHours < 0) throw new IllegalArgumentException("Deadline cannot be negative.");
        Priority priority = (Priority) prioritySelector.getSelectedItem();
        int currentStock = inventory.storeQuantity(store, product);
        ReplenishmentRequest request = new ReplenishmentRequest(
                store, product, quantity, currentStock, priority, expectedDemand,
                LocalDateTime.now().plusHours(deadlineHours));
        requests.submit(request);
        return "Submitted " + request.id() + " for " + quantity + " units.";
    }

    private String cancelRequest() {
        String requestId = requireSelection("request", "Choose a pending request");
        if (!requests.cancel(requestId)) throw new IllegalArgumentException("Request is no longer pending.");
        return "Cancelled request " + requestId + ".";
    }

    private String processRequests() {
        List<Allocation> allocations = allocator.process(requests);
        int total = allocations.stream().mapToInt(Allocation::quantity).sum();
        return allocations.isEmpty()
                ? "No stock allocated; unfilled requests remain pending."
                : "Allocated " + total + " units across " + allocations.size() + " allocation(s).";
    }

    private String refreshPriorities() {
        operations.refreshPriorities(LocalDateTime.now(), Duration.ofHours(12));
        return "Requests with close deadlines were reprioritised.";
    }

    private String undoInventoryChange() {
        if (!operations.undoLastInventoryChange()) {
            throw new IllegalArgumentException("There is no inventory change to undo.");
        }
        return "Last inventory change undone.";
    }

    private JComboBox<EntityChoice> addEntitySelector(
            String label, String key, EntityType type, boolean includeNew, ManagementOperation addNewOperation) {
        List<EntityChoice> choices = entityChoices(type, includeNew);
        JComboBox<EntityChoice> selector = new JComboBox<>(choices.toArray(EntityChoice[]::new));
        entitySelectors.put(key, selector);
        addRow(new JLabel(label), selector);
        if (addNewOperation != null) {
            selector.addActionListener(event -> {
                EntityChoice choice = (EntityChoice) selector.getSelectedItem();
                if (choice != null && choice.id() == null) managementOperation.setSelectedItem(addNewOperation);
            });
        }
        return selector;
    }

    private List<EntityChoice> entityChoices(EntityType type, boolean includeNew) {
        List<EntityChoice> choices = new ArrayList<>();
        if (includeNew) {
            String label = switch (type) {
                case PRODUCT -> "+ Add new product...";
                case STORE -> "+ Add new retailer...";
                case CENTRE -> "+ Add new centre...";
                case REQUEST -> "+ New request...";
            };
            choices.add(new EntityChoice(null, label));
        } else {
            String label = switch (type) {
                case PRODUCT -> "Select a product...";
                case STORE -> "Select a retailer...";
                case CENTRE -> "Select a centre...";
                case REQUEST -> "Select a pending request...";
            };
            choices.add(new EntityChoice(null, label));
        }
        switch (type) {
            case PRODUCT -> inventory.allProducts().stream().sorted(Comparator.comparing(Product::code))
                    .forEach(product -> choices.add(new EntityChoice(product.code(),
                            product.code() + " — " + product.name() + " [" + product.category() + "]")));
            case STORE -> inventory.allStores().stream().sorted(Comparator.comparing(Store::id))
                    .forEach(store -> choices.add(new EntityChoice(store.id(),
                            store.id() + " — " + store.name() + " (" + store.region() + ")")));
            case CENTRE -> inventory.allCentres().stream().sorted(Comparator.comparing(DistributionCentre::id))
                    .forEach(centre -> choices.add(new EntityChoice(centre.id(),
                            centre.id() + " — " + centre.name() + " (" + centre.region() + ")")));
            case REQUEST -> requests.snapshot().forEach(request -> choices.add(new EntityChoice(request.id(),
                    request.storeId() + " — " + request.productCode() + ", "
                            + request.remaining() + " units, " + request.priority())));
        }
        return choices;
    }

    private JTextField addTextField(String label, String key, String initialValue) {
        JTextField field = new JTextField(initialValue, 16);
        textFields.put(key, field);
        addRow(new JLabel(label), field);
        return field;
    }

    private void addRow(JComponent label, JComponent input) {
        managementFields.add(label);
        managementFields.add(input);
    }

    private void addRow(JComponent label) {
        managementFields.add(label);
        managementFields.add(new JLabel());
    }

    private EntityChoice selectedChoice(String key) {
        JComboBox<EntityChoice> selector = entitySelectors.get(key);
        return selector == null ? null : (EntityChoice) selector.getSelectedItem();
    }

    private String selectedId(String key) {
        EntityChoice choice = selectedChoice(key);
        return choice == null ? null : choice.id();
    }

    private String requireSelection(String key, String message) {
        String id = selectedId(key);
        if (id == null) throw new IllegalArgumentException(message + ".");
        return id;
    }

    private String requiredText(String key, String label) {
        String value = textFields.get(key).getText().trim();
        if (value.isEmpty()) throw new IllegalArgumentException(label + " is required.");
        return value;
    }

    private int requiredInteger(String key, String label) {
        try {
            return Integer.parseInt(requiredText(key, label));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(label + " must be a whole number.");
        }
    }

    private void refreshSearchTable() {
        DefaultTableModel source = switch ((String) searchType.getSelectedItem()) {
            case "Products" -> productsModel;
            case "Product categories" -> categorySearchModel();
            case "Retailers" -> locationsByType("Retail store");
            case "Distribution centres" -> locationsByType("Distribution centre");
            case "Centre stock" -> centreStockModel;
            case "Retailer stock" -> storeStockModel;
            case "Product availability" -> availabilityModel;
            case "Pending requests" -> requestsModel;
            case "Shortage risks" -> shortagesModel;
            default -> throw new IllegalStateException("Unknown search topic.");
        };
        Object[] columns = new Object[source.getColumnCount()];
        for (int column = 0; column < source.getColumnCount(); column++) {
            columns[column] = source.getColumnName(column);
        }
        Object[][] rows = new Object[source.getRowCount()][source.getColumnCount()];
        for (int row = 0; row < source.getRowCount(); row++) {
            for (int column = 0; column < source.getColumnCount(); column++) {
                rows[row][column] = source.getValueAt(row, column);
            }
        }
        searchModel.setDataVector(rows, columns);
        applySearchFilter();
    }

    private DefaultTableModel categorySearchModel() {
        DefaultTableModel categories = tableModel("Category", "Products", "Product names", "Suppliers");
        Map<String, List<Product>> productsByCategory = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        inventory.allProducts().forEach(product ->
                productsByCategory.computeIfAbsent(product.category(), ignored -> new ArrayList<>()).add(product));
        productsByCategory.forEach((category, products) -> categories.addRow(new Object[]{
                category, products.size(),
                products.stream().map(Product::name).sorted().reduce((first, second) -> first + ", " + second).orElse(""),
                products.stream().map(Product::supplier).distinct().sorted()
                        .reduce((first, second) -> first + ", " + second).orElse("")}));
        return categories;
    }

    private DefaultTableModel locationsByType(String locationType) {
        DefaultTableModel locations = tableModel("ID", "Name", "Region", "Products stocked", "Units on hand");
        for (int row = 0; row < locationsModel.getRowCount(); row++) {
            if (locationType.equals(locationsModel.getValueAt(row, 0))) {
                locations.addRow(new Object[]{
                        locationsModel.getValueAt(row, 1), locationsModel.getValueAt(row, 2),
                        locationsModel.getValueAt(row, 3), locationsModel.getValueAt(row, 4),
                        locationsModel.getValueAt(row, 5)});
            }
        }
        return locations;
    }

    private void applySearchFilter() {
        String filter = searchInput.getText().trim();
        searchSorter.setRowFilter(filter.isEmpty()
                ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(filter)));
        searchCount.setText(searchSorter.getViewRowCount() + " matching row(s)");
    }

    private void refreshAll() {
        refreshProducts();
        refreshLocations();
        refreshStock();
        refreshRequests();
        refreshShortages();
        refreshDemandTables();
        refreshActivity();
        refreshSearchTable();
        if (overviewSummary != null) {
            overviewSummary.setText("Products: " + inventory.allProducts().size()
                    + "    Distribution centres: " + inventory.allCentres().size()
                    + "    Retailers: " + inventory.allStores().size()
                    + "    Pending requests: " + requests.size()
                    + "    Shortage risks: " + shortagesModel.getRowCount());
        }
        if (networkPanel != null) networkPanel.repaint();
        if (managementOperation != null) rebuildManagementForm();
    }

    private void refreshProducts() {
        clear(productsModel);
        clear(availabilityModel);
        for (Product product : inventory.allProducts().stream()
                .sorted(Comparator.comparing(Product::code)).toList()) {
            int centreUnits = inventory.allCentres().stream()
                    .mapToInt(centre -> inventory.centreQuantity(centre.id(), product.code())).sum();
            int storeUnits = inventory.allStores().stream()
                    .mapToInt(store -> inventory.storeQuantity(store.id(), product.code())).sum();
            int centreCount = inventory.centresWith(product.code()).size();
            productsModel.addRow(new Object[]{
                    product.code(), product.name(), product.category(), product.supplier(), centreUnits, storeUnits});
            availabilityModel.addRow(new Object[]{
                    product.code(), product.name(), centreUnits, storeUnits, centreCount});
        }
    }

    private void refreshLocations() {
        clear(locationsModel);
        inventory.allCentres().stream().sorted(Comparator.comparing(DistributionCentre::id))
                .forEach(centre -> locationsModel.addRow(new Object[]{
                        "Distribution centre", centre.id(), centre.name(), centre.region(),
                        inventory.centreInventory(centre.id()).size(), totalStock(inventory.centreInventory(centre.id()))}));
        inventory.allStores().stream().sorted(Comparator.comparing(Store::id))
                .forEach(store -> locationsModel.addRow(new Object[]{
                        "Retail store", store.id(), store.name(), store.region(),
                        inventory.storeInventory(store.id()).size(), totalStock(inventory.storeInventory(store.id()))}));
    }

    private void refreshStock() {
        clear(centreStockModel);
        inventory.allCentres().stream().sorted(Comparator.comparing(DistributionCentre::id))
                .forEach(centre -> inventory.centreInventory(centre.id()).entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .forEach(stock -> {
                            Product product = inventory.findProduct(stock.getKey()).orElseThrow();
                            centreStockModel.addRow(new Object[]{
                                    centre.id(), centre.name(), product.code(), product.name(),
                                    stock.getValue(), "Available"});
                        }));
        clear(storeStockModel);
        inventory.allStores().stream().sorted(Comparator.comparing(Store::id))
                .forEach(store -> inventory.storeInventory(store.id()).entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .forEach(stock -> {
                            Product product = inventory.findProduct(stock.getKey()).orElseThrow();
                            storeStockModel.addRow(new Object[]{
                                    store.id(), store.name(), product.code(), product.name(),
                                    stock.getValue(), "Available"});
                        }));
    }

    private void refreshRequests() {
        clear(requestsModel);
        requests.snapshot().forEach(request -> {
            String storeName = inventory.allStores().stream()
                    .filter(store -> store.id().equals(request.storeId()))
                    .map(Store::name).findFirst().orElse("Unknown store");
            String productName = inventory.findProduct(request.productCode())
                    .map(Product::name).orElse("Unknown product");
            requestsModel.addRow(new Object[]{
                    request.id(), request.priority(), request.storeId(), storeName,
                    request.productCode(), productName, request.requested(), request.remaining(),
                    request.currentStock(), request.expectedDailyDemand(), request.deadline()});
        });
    }

    private void refreshShortages() {
        clear(shortagesModel);
        Map<String, Map<String, Double>> dailyDemand =
                demand.averageDailyDemandByStoreProduct(14, LocalDate.now());
        List<ShortageMonitor.Risk> risks =
                new ShortageMonitor().findRisks(inventory, dailyDemand, 3);
        risks.stream().limit(100).forEach(risk -> {
            String productName = inventory.findProduct(risk.productCode())
                    .map(Product::name).orElse("Unknown product");
            shortagesModel.addRow(new Object[]{
                    risk.storeId(), risk.productCode() + " — " + productName,
                    risk.stock(), risk.dailyDemand(), risk.daysCover()});
        });
    }

    private void refreshDemandTables() {
        clear(productDemandModel);
        Map<String, Integer> productTotals = demand.productDemand();
        int rank = 1;
        for (Map.Entry<String, Integer> entry : demand.rankProducts()) {
            Product product = inventory.findProduct(entry.getKey()).orElse(null);
            productDemandModel.addRow(new Object[]{
                    rank++, entry.getKey(), product == null ? "Unknown product" : product.name(),
                    product == null ? "Unknown category" : product.category(), entry.getValue()});
        }

        clear(storeDemandModel);
        rank = 1;
        for (Map.Entry<String, Integer> entry : demand.rankStores()) {
            String storeName = inventory.allStores().stream()
                    .filter(store -> store.id().equals(entry.getKey()))
                    .map(Store::name).findFirst().orElse("Unknown retailer");
            storeDemandModel.addRow(new Object[]{rank++, entry.getKey(), storeName, entry.getValue()});
        }

        clear(emergingDemandModel);
        for (String code : demand.emergingProducts(LocalDate.now(), 7, 1.5)) {
            Product product = inventory.findProduct(code).orElse(null);
            emergingDemandModel.addRow(new Object[]{
                    code, product == null ? "Unknown product" : product.name(),
                    product == null ? "Unknown category" : product.category(),
                    productTotals.getOrDefault(code, 0)});
        }

        clear(weekdayDemandModel);
        List<Map.Entry<String, Integer>> topProducts = demand.rankProducts();
        if (!topProducts.isEmpty()) {
            String topProduct = topProducts.getFirst().getKey();
            demand.averageDemandByWeekday(topProduct, 4, LocalDate.now())
                    .forEach((weekday, average) -> weekdayDemandModel.addRow(new Object[]{
                            weekday, (int) Math.ceil(average)}));
        }
    }

    private static int totalStock(Map<String, Integer> stock) {
        return stock.values().stream().mapToInt(Integer::intValue).sum();
    }

    private void refreshActivity() {
        clear(allocationHistoryModel);
        allocator.allocationHistory().forEach(allocation -> {
            String storeName = inventory.allStores().stream()
                    .filter(store -> store.id().equals(allocation.storeId()))
                    .map(Store::name).findFirst().orElse("Unknown retailer");
            String productName = inventory.findProduct(allocation.productCode())
                    .map(Product::name).orElse("Unknown product");
            allocationHistoryModel.addRow(new Object[]{
                    allocation.requestId(), allocation.centreId(), storeName + " (" + allocation.storeId() + ")",
                    allocation.productCode(), productName, allocation.quantity(),
                    allocation.partial() ? "Partial" : "Fulfilled"});
        });

        clear(operationHistoryModel);
        DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        for (InventoryEvent event : operations.inventoryEvents()) {
            String centreName = inventory.allCentres().stream()
                    .filter(centre -> centre.id().equals(event.centreId()))
                    .map(DistributionCentre::name).findFirst().orElse("Removed centre");
            String productName = inventory.findProduct(event.productCode())
                    .map(Product::name).orElse("Removed product");
            operationHistoryModel.addRow(new Object[]{
                    event.time().format(timeFormat), event.operation(), event.centreId(), centreName,
                    event.productCode(), productName, event.quantityChange()});
        }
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

    private static int columnIndex(TableModel model, String name) {
        for (int column = 0; column < model.getColumnCount(); column++) {
            if (name.equals(model.getColumnName(column))) return column;
        }
        return -1;
    }

    private JPanel tableCard(String title, DefaultTableModel model) {
        JPanel card = new JPanel(new BorderLayout());
        card.setBorder(BorderFactory.createTitledBorder(title));
        card.add(new JScrollPane(createTable(model)), BorderLayout.CENTER);
        return card;
    }

    private static JTable createTable(DefaultTableModel model) {
        JTable table = new JTable(model);
        table.setAutoCreateRowSorter(true);
        styleTable(table);
        return table;
    }

    private static void styleTable(JTable table) {
        table.setRowHeight(23);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable source, Object value, boolean selected, boolean focused, int row, int column) {
                Component cell = super.getTableCellRendererComponent(
                        source, value, selected, focused, row, column);
                if (selected) return cell;
                cell.setForeground(new Color(38, 48, 57));
                cell.setBackground(Color.WHITE);

                int modelRow = source.convertRowIndexToModel(row);
                int priorityColumn = columnIndex(source.getModel(), "Priority");
                int daysCoverColumn = columnIndex(source.getModel(), "Whole days cover");
                int categoryColumn = columnIndex(source.getModel(), "Category");
                int availabilityColumn = columnIndex(source.getModel(), "Availability");
                if (priorityColumn >= 0) {
                    switch (String.valueOf(source.getModel().getValueAt(modelRow, priorityColumn))) {
                        case "URGENT" -> cell.setBackground(new Color(255, 215, 215));
                        case "HIGH" -> cell.setBackground(new Color(255, 232, 204));
                        case "NORMAL" -> cell.setBackground(new Color(255, 247, 204));
                        case "LOW" -> cell.setBackground(new Color(218, 242, 222));
                        default -> { }
                    }
                }
                if (daysCoverColumn >= 0) {
                    Object cover = source.getModel().getValueAt(modelRow, daysCoverColumn);
                    if (cover instanceof Number number) {
                        if (number.intValue() == 0) cell.setBackground(new Color(255, 215, 215));
                        else if (number.intValue() == 1) cell.setBackground(new Color(255, 232, 204));
                        else cell.setBackground(new Color(255, 247, 204));
                    }
                }
                if (categoryColumn == source.convertColumnIndexToModel(column)) {
                    cell.setBackground(new Color(225, 238, 250));
                }
                if (availabilityColumn == source.convertColumnIndexToModel(column)
                        && "Available".equals(value)) {
                    cell.setForeground(new Color(25, 115, 64));
                }
                return cell;
            }
        });
    }

    private void addButton(JPanel panel, String label, Runnable action) {
        JButton button = new JButton(label);
        button.addActionListener(event -> action.run());
        panel.add(button);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Unable to complete", JOptionPane.ERROR_MESSAGE);
    }

    private enum ManagementOperation {
        PRODUCT("Add / edit product"),
        REMOVE_PRODUCT("Remove product"),
        STORE("Add / edit retailer"),
        REMOVE_STORE("Remove retailer"),
        CENTRE("Add / edit distribution centre"),
        STORE_STOCK("Set retailer stock"),
        CENTRE_STOCK("Set centre stock"),
        DELIVERY("Record delivery"),
        UNAVAILABLE("Mark centre stock unavailable"),
        REQUEST("Submit replenishment request"),
        CANCEL_REQUEST("Cancel pending request"),
        PROCESS_REQUESTS("Process pending requests"),
        REFRESH_PRIORITIES("Refresh request priorities"),
        UNDO("Undo last inventory operation");

        private final String label;

        ManagementOperation(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private enum EntityType {
        PRODUCT,
        STORE,
        CENTRE,
        REQUEST
    }

    private record EntityChoice(String id, String label) {
        @Override
        public String toString() {
            return label;
        }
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
