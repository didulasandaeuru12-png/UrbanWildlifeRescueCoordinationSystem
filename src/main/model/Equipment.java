package main.model;

import java.util.Objects;

public class Equipment {
    private String equipmentId;
    private String name;
    private String usage;
    private int quantity;
    private boolean available;

    public Equipment(String equipmentId, String name, String usage) {
        this(equipmentId, name, usage, 1);
    }

    public Equipment(String equipmentId, String name, String usage, int quantity) {
        setEquipmentId(equipmentId);
        setName(name);
        setUsage(usage);
        setQuantity(quantity);
        this.available = quantity > 0;
    }

    public boolean validateEquipment() {
        return equipmentId != null && !equipmentId.trim().isEmpty()
                && name != null && !name.trim().isEmpty()
                && usage != null && !usage.trim().isEmpty()
                && quantity >= 0;
    }

    public boolean isAvailable() {
        return available && quantity > 0;
    }

    public boolean reserve() {
        if (!isAvailable()) {
            available = false;
            return false;
        }
        quantity--;
        if (quantity == 0) {
            available = false;
        }
        return true;
    }

    public void release() {
        quantity++;
        available = true;
    }

    public String getEquipmentId() {
        return equipmentId;
    }

    public void setEquipmentId(String equipmentId) {
        if (equipmentId == null || equipmentId.trim().isEmpty()) {
            throw new IllegalArgumentException("Equipment ID cannot be empty.");
        }
        this.equipmentId = equipmentId.trim();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Equipment name cannot be empty.");
        }
        this.name = name.trim();
    }

    public String getUsage() {
        return usage;
    }

    public void setUsage(String usage) {
        if (usage == null || usage.trim().isEmpty()) {
            throw new IllegalArgumentException("Equipment usage cannot be empty.");
        }
        this.usage = usage.trim();
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        if (quantity < 0) {
            throw new IllegalArgumentException("Equipment quantity cannot be negative.");
        }
        this.quantity = quantity;
        this.available = quantity > 0;
    }

    public void setAvailable(boolean available) {
        this.available = available && quantity > 0;
    }

    @Override
    public String toString() {
        return name + " (ID: " + equipmentId
                + ", Usage: " + usage
                + ", Quantity: " + quantity
                + ", Available: " + isAvailable() + ")";
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof Equipment)) {
            return false;
        }
        Equipment other = (Equipment) object;
        return Objects.equals(equipmentId, other.equipmentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(equipmentId);
    }
}
