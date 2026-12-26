package src.model;

import src.exceptions.InvalidQuantityException;

public class Fruit extends Item implements Consumable {
    private final String type;
    private final int healAmount;

    public Fruit(String name, int quantity, String type, int healAmount) throws InvalidQuantityException {
        super(name, quantity);
        if (type == null || type.trim().isEmpty()) {
            throw new IllegalArgumentException("Fruit type cannot be empty.");
        }
        this.type = type.trim();
        this.healAmount = healAmount;
    }

    @Override
    public void consume() {
        if (getQuantity() > 0) {
            try {
                setQuantity(getQuantity() - 1);
            } catch (InvalidQuantityException ignored) {
            }
        }
    }

    public int getHealAmount() {
        return healAmount;
    }

    @Override
    public String getCategory() {
        return "Fruit";
    }

    @Override
    public String getDetails() {
        return "Type: " + type + " | Heals: +" + healAmount + " HP";
    }

    @Override
    public String toCSV() {
        return "FRUIT," + getName() + "," + getQuantity() + "," + type + "," + healAmount;
    }

    @Override
    public String toJSON() {
        return String.format(
            "{\"category\":\"%s\",\"name\":\"%s\",\"quantity\":%d,\"details\":\"%s\"}",
            escapeJson(getCategory()),
            escapeJson(getName()),
            getQuantity(),
            escapeJson(getDetails())
        );
    }
}
