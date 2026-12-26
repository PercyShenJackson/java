package src.model;

import src.exceptions.InvalidQuantityException;

public class Weapon extends Item implements Equippable {
    private final int damage;
    private final String weaponType;
    private boolean equipped;

    public Weapon(String name, int quantity, int damage, String weaponType) throws InvalidQuantityException {
        super(name, quantity);
        if (weaponType == null || weaponType.trim().isEmpty()) {
            throw new IllegalArgumentException("Weapon type cannot be empty.");
        }
        this.damage = damage;
        this.weaponType = weaponType.trim();
        this.equipped = false;
    }

    @Override
    public void equip() {
        this.equipped = !this.equipped;
    }

    public boolean isEquipped() {
        return equipped;
    }

    @Override
    public String getCategory() {
        return "Weapon";
    }

    @Override
    public String getDetails() {
        String status = equipped ? " [EQUIPPED]" : "";
        return "Damage: " + damage + " | Type: " + weaponType + status;
    }

    @Override
    public String toCSV() {
        return "WEAPON," + getName() + "," + getQuantity() + "," + damage + "," + weaponType;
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
