package src.service;

import src.exceptions.InvalidQuantityException;
import src.exceptions.InventoryFullException;
import src.model.Fruit;
import src.model.Item;
import src.model.Weapon;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public class Inventory {
    private final List<Item> items;
    private static final int MAX_SLOTS = 20;
    private static final String FILE_NAME = "inventory.csv";

    public Inventory() {
        this.items = new ArrayList<>();
    }

    public synchronized void addItem(Item newItem) throws InventoryFullException {
        for (Item existing : items) {
            if (existing.getName().equalsIgnoreCase(newItem.getName())
                    && existing.getClass() == newItem.getClass()) {
                try {
                    existing.setQuantity(existing.getQuantity() + newItem.getQuantity());
                } catch (InvalidQuantityException ignored) {
                }
                return;
            }
        }
        if (items.size() >= MAX_SLOTS) {
            throw new InventoryFullException("Inventory is full! Maximum " + MAX_SLOTS + " unique slots allowed.");
        }
        items.add(newItem);
    }

    public synchronized boolean removeItem(String name) {
        return items.removeIf(item -> item.getName().equalsIgnoreCase(name));
    }

    public synchronized Item findItem(String name) {
        for (Item item : items) {
            if (item.getName().equalsIgnoreCase(name)) {
                return item;
            }
        }
        return null;
    }

    public synchronized void cleanEmptyItems() {
        items.removeIf(item -> item.getQuantity() <= 0);
    }

    public synchronized int getUsedSlots() {
        return items.size();
    }

    public int getMaxSlots() {
        return MAX_SLOTS;
    }

    public synchronized List<Item> getFilteredAndSortedItems(String searchQuery, String categoryFilter, String sortBy) {
        String query = searchQuery == null ? "" : searchQuery.trim().toLowerCase();
        String category = categoryFilter == null ? "All" : categoryFilter;
        String sort = sortBy == null ? "Default" : sortBy;

        List<Item> result = items.stream()
                .filter(item -> "All".equalsIgnoreCase(category) || item.getCategory().equalsIgnoreCase(category))
                .filter(item -> query.isEmpty() || item.getName().toLowerCase().contains(query))
                .collect(Collectors.toList());

        switch (sort) {
            case "Name (A-Z)":
                result.sort(Comparator.comparing(Item::getName, String.CASE_INSENSITIVE_ORDER));
                break;
            case "Quantity (High-Low)":
                result.sort(Comparator.comparingInt(Item::getQuantity).reversed());
                break;
            case "Category":
                result.sort(Comparator.comparing(Item::getCategory));
                break;
            default:
                break;
        }
        return result;
    }

    public synchronized void saveToFile() throws IOException {
        try (PrintWriter writer = new PrintWriter(new FileWriter(FILE_NAME))) {
            for (Item item : items) {
                writer.println(item.toCSV());
            }
        }
    }

    public synchronized void loadFromFile() {
        File file = new File(FILE_NAME);
        if (!file.exists()) {
            return;
        }
        items.clear();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }
                String[] parts = line.split(",");
                String category = parts[0];
                String name = parts[1];
                int qty = Integer.parseInt(parts[2]);

                if ("FRUIT".equals(category)) {
                    items.add(new Fruit(name, qty, parts[3], Integer.parseInt(parts[4])));
                } else if ("WEAPON".equals(category)) {
                    items.add(new Weapon(name, qty, Integer.parseInt(parts[3]), parts[4]));
                }
            }
        } catch (Exception e) {
            System.err.println("Error loading inventory: " + e.getMessage());
        }
    }
}
