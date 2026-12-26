package src.model;

import src.exceptions.InvalidQuantityException;

public class Weapon extends Item implements Equippable {
    private final int damage;
    private final String weaponType;
    private boolean equipped;

    public Weapon(String name, int quantity, int damage, String weaponType) throws InvalidQuantityException {
        super(name, quantity);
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
}
