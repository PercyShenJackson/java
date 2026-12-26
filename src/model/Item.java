package src.model;

import src.exceptions.InvalidQuantityException;

public abstract class Item {
    private final String name;
    private int quantity;

    public Item(String name, int quantity) throws InvalidQuantityException {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Item name cannot be empty.");
        }
        if (quantity <= 0) {
            throw new InvalidQuantityException("Quantity must be greater than zero.");
        }
        this.name = name.trim();
        this.quantity = quantity;
    }

    public String getName() {
        return name;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) throws InvalidQuantityException {
        if (quantity < 0) {
            throw new InvalidQuantityException("Quantity cannot be negative.");
        }
        this.quantity = quantity;
    }

    public abstract String getCategory();
    public abstract String getDetails();
    public abstract String toCSV();
    public abstract String toJSON();

    protected static String escapeJson(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
