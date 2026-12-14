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

    //validate equipment.
    public synchronized boolean validateEquipment() {
        return equipmentId != null && !equipmentId.trim().isEmpty()
                && name != null && !name.trim().isEmpty()
                && usage != null && !usage.trim().isEmpty()
                && quantity >= 0;
    }

    public synchronized boolean isAvailable() {
        return available && quantity > 0;
    }

    public synchronized boolean reserve() {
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

    public synchronized void release() {
        quantity++;
        available = true;
    }

    public synchronized void updateEquipment(String name, String usage) {
        setName(name);
        setUsage(usage);
    }

    public synchronized String getEquipmentId() {
        return equipmentId;
    }

    public synchronized void setEquipmentId(String equipmentId) {
        if (equipmentId == null || equipmentId.trim().isEmpty()) {
            throw new IllegalArgumentException("Equipment ID cannot be empty.");
        }
        this.equipmentId = equipmentId.trim();
    }

    public synchronized String getName() {
        return name;
    }

    public synchronized void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Equipment name cannot be empty.");
        }
        this.name = name.trim();
    }

    public synchronized String getUsage() {
        return usage;
    }

    public synchronized void setUsage(String usage) {
        if (usage == null || usage.trim().isEmpty()) {
            throw new IllegalArgumentException("Equipment usage cannot be empty.");
        }
        this.usage = usage.trim();
    }

    public synchronized int getQuantity() {
        return quantity;
    }

    public synchronized void setQuantity(int quantity) {
        if (quantity < 0) {
            throw new IllegalArgumentException("Equipment quantity cannot be negative.");
        }
        this.quantity = quantity;
        this.available = quantity > 0;
    }

    public synchronized void setAvailable(boolean available) {
        this.available = available && quantity > 0;
    }

    @Override
    public synchronized String toString() {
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
