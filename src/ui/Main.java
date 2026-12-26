package src.ui;

import src.exceptions.InvalidQuantityException;
import src.exceptions.InventoryFullException;
import src.model.Consumable;
import src.model.Equippable;
import src.model.Fruit;
import src.model.Item;
import src.model.Weapon;
import src.service.Inventory;
import src.web.WebServer;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.net.URI;
import java.util.List;

public class Main extends JFrame {
    private final Inventory inventory;
    private final DefaultTableModel tableModel;
    private final JTable table;
    private final JTextField searchField;
    private final JComboBox<String> filterBox;
    private final JComboBox<String> sortBox;
    private final JLabel statusLabel;
    private WebServer webServer;

    public Main() {
        inventory = new Inventory();
        inventory.loadFromFile();

        // Start embedded Web GUI server on http://localhost:8080
        try {
            webServer = new WebServer(inventory, 8080, this::refreshTable);
            webServer.start();
        } catch (IOException ex) {
            System.err.println("Could not start Web GUI server: " + ex.getMessage());
        }

        setTitle("Java OOP Inventory Manager (Desktop + Web GUI)");
        setSize(940, 500);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // Auto-save and stop web server on window close
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                try {
                    inventory.saveToFile();
                } catch (IOException ex) {
                    int choice = JOptionPane.showConfirmDialog(
                        Main.this,
                        "Auto-save failed: " + ex.getMessage() + "\nExit anyway?",
                        "Save Error",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.ERROR_MESSAGE
                    );
                    if (choice != JOptionPane.YES_OPTION) {
                        return;
                    }
                }
                if (webServer != null) {
                    webServer.stop();
                }
                dispose();
                System.exit(0);
            }
        });

        // Top Panel: Live Search, Filter, Sort & Open Web GUI Button
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        topPanel.add(new JLabel("Search:"));
        searchField = new JTextField(14);
        topPanel.add(searchField);

        topPanel.add(new JLabel("Category:"));
        filterBox = new JComboBox<>(new String[]{"All", "Fruit", "Weapon"});
        topPanel.add(filterBox);

        topPanel.add(new JLabel("Sort By:"));
        sortBox = new JComboBox<>(new String[]{"Default", "Name (A-Z)", "Quantity (High-Low)", "Category"});
        topPanel.add(sortBox);

        JButton openWebBtn = new JButton("Open Web GUI");
        topPanel.add(openWebBtn);

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { refreshTable(); }
            @Override
            public void removeUpdate(DocumentEvent e) { refreshTable(); }
            @Override
            public void changedUpdate(DocumentEvent e) { refreshTable(); }
        });

        filterBox.addActionListener(e -> refreshTable());
        sortBox.addActionListener(e -> refreshTable());
        openWebBtn.addActionListener(e -> openWebGuiInBrowser());
        add(topPanel, BorderLayout.NORTH);

        // Center Panel: Inventory Table
        String[] columns = {"Category", "Name", "Quantity", "Details"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(tableModel);
        table.setRowHeight(26);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(new JScrollPane(table), BorderLayout.CENTER);

        // Bottom Panel: Action Buttons + Slot Status Bar
        JPanel bottomContainer = new JPanel(new BorderLayout());
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 8));

        JButton addFruitBtn = new JButton("Add Fruit");
        JButton addWeaponBtn = new JButton("Add Weapon");
        JButton editQtyBtn = new JButton("Edit Quantity");
        JButton useEquipBtn = new JButton("Use / Equip");
        JButton removeBtn = new JButton("Remove Selected");
        JButton saveBtn = new JButton("Save Now");

        buttonPanel.add(addFruitBtn);
        buttonPanel.add(addWeaponBtn);
        buttonPanel.add(editQtyBtn);
        buttonPanel.add(useEquipBtn);
        buttonPanel.add(removeBtn);
        buttonPanel.add(saveBtn);

        statusLabel = new JLabel(" Slots: 0/20 | Web GUI active at http://localhost:8080");
        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 6, 10));

        bottomContainer.add(buttonPanel, BorderLayout.CENTER);
        bottomContainer.add(statusLabel, BorderLayout.SOUTH);
        add(bottomContainer, BorderLayout.SOUTH);

        // Button Listeners
        addFruitBtn.addActionListener(e -> showAddFruitDialog());
        addWeaponBtn.addActionListener(e -> showAddWeaponDialog());
        editQtyBtn.addActionListener(e -> handleEditQuantity());
        useEquipBtn.addActionListener(e -> handleUseOrEquip());
        removeBtn.addActionListener(e -> handleRemove());
        saveBtn.addActionListener(e -> handleManualSave());

        refreshTable();
    }

    private void openWebGuiInBrowser() {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI("http://localhost:8080"));
            } else {
                JOptionPane.showMessageDialog(this, "Open http://localhost:8080 in your browser.");
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Open http://localhost:8080 in your browser.");
        }
    }

    private void refreshTable() {
        SwingUtilities.invokeLater(() -> {
            tableModel.setRowCount(0);
            String query = searchField.getText();
            String category = (String) filterBox.getSelectedItem();
            String sortBy = (String) sortBox.getSelectedItem();

            List<Item> list = inventory.getFilteredAndSortedItems(query, category, sortBy);
            for (Item item : list) {
                tableModel.addRow(new Object[]{
                    item.getCategory(),
                    item.getName(),
                    item.getQuantity(),
                    item.getDetails()
                });
            }
            statusLabel.setText(
                " Slots Used: " + inventory.getUsedSlots() + "/" + inventory.getMaxSlots()
                + " | Web GUI active at http://localhost:8080"
            );
        });
    }

    private void showAddFruitDialog() {
        JTextField nameField = new JTextField();
        JTextField qtyField = new JTextField();
        JTextField typeField = new JTextField();
        JTextField healField = new JTextField();

        Object[] fields = {
            "Fruit Name:", nameField,
            "Quantity:", qtyField,
            "Fruit Type (e.g., Citrus):", typeField,
            "Heal Amount (HP):", healField
        };

        int result = JOptionPane.showConfirmDialog(this, fields, "Add New Fruit", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            try {
                String name = nameField.getText().trim();
                int qty = Integer.parseInt(qtyField.getText().trim());
                String type = typeField.getText().trim();
                int heal = Integer.parseInt(healField.getText().trim());

                if (name.isEmpty() || type.isEmpty()) {
                    throw new IllegalArgumentException("All fields must be filled out.");
                }
                if (name.contains(",") || type.contains(",")) {
                    throw new IllegalArgumentException("Commas are not allowed in text fields.");
                }

                inventory.addItem(new Fruit(name, qty, type, heal));
                refreshTable();
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(
                    this, "Quantity and Heal Amount must be valid numbers.", "Input Error", JOptionPane.ERROR_MESSAGE
                );
            } catch (InvalidQuantityException | InventoryFullException | IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void showAddWeaponDialog() {
        JTextField nameField = new JTextField();
        JTextField qtyField = new JTextField();
        JTextField dmgField = new JTextField();
        JTextField typeField = new JTextField();

        Object[] fields = {
            "Weapon Name:", nameField,
            "Quantity:", qtyField,
            "Damage:", dmgField,
            "Weapon Type (e.g., Melee):", typeField
        };

        int result = JOptionPane.showConfirmDialog(this, fields, "Add New Weapon", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            try {
                String name = nameField.getText().trim();
                int qty = Integer.parseInt(qtyField.getText().trim());
                int dmg = Integer.parseInt(dmgField.getText().trim());
                String type = typeField.getText().trim();

                if (name.isEmpty() || type.isEmpty()) {
                    throw new IllegalArgumentException("All fields must be filled out.");
                }
                if (name.contains(",") || type.contains(",")) {
                    throw new IllegalArgumentException("Commas are not allowed in text fields.");
                }

                inventory.addItem(new Weapon(name, qty, dmg, type));
                refreshTable();
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(
                    this, "Quantity and Damage must be valid numbers.", "Input Error", JOptionPane.ERROR_MESSAGE
                );
            } catch (InvalidQuantityException | InventoryFullException | IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void handleEditQuantity() {
        int row = table.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Select an item from the table to edit its quantity.");
            return;
        }
        String name = (String) tableModel.getValueAt(row, 1);
        Item item = inventory.findItem(name);
        if (item == null) {
            return;
        }

        String input = JOptionPane.showInputDialog(
            this,
            "Enter new quantity for " + name + " (0 to remove):",
            item.getQuantity()
        );

        if (input != null) {
            try {
                int newQty = Integer.parseInt(input.trim());
                if (newQty < 0) {
                    throw new InvalidQuantityException("Quantity cannot be negative.");
                } else if (newQty == 0) {
                    inventory.removeItem(name);
                } else {
                    item.setQuantity(newQty);
                }
                refreshTable();
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(
                    this, "Please enter a valid whole number.", "Input Error", JOptionPane.ERROR_MESSAGE
                );
            } catch (InvalidQuantityException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid Quantity", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void handleUseOrEquip() {
        int row = table.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Select an item from the table first.");
            return;
        }
        String name = (String) tableModel.getValueAt(row, 1);
        Item item = inventory.findItem(name);

        if (item instanceof Consumable) {
            ((Consumable) item).consume();
            inventory.cleanEmptyItems();
            JOptionPane.showMessageDialog(this, "Consumed 1 " + name + "!");
        } else if (item instanceof Equippable) {
            ((Equippable) item).equip();
        }
        refreshTable();
    }

    private void handleRemove() {
        int row = table.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Select an item to remove.");
            return;
        }
        String name = (String) tableModel.getValueAt(row, 1);
        inventory.removeItem(name);
        refreshTable();
    }

    private void handleManualSave() {
        try {
            inventory.saveToFile();
            JOptionPane.showMessageDialog(this, "Inventory saved to inventory.csv!");
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(
                this, "Failed to save: " + ex.getMessage(), "Save Error", JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Main().setVisible(true));
    }
}
