package com.repairloop.domain;

/**
 * Repair categories. Doubles as technician skill and spare-part category.
 * {@code partBased} is false for repairs that need no physical part.
 */
public enum RepairCategory {
    SCREEN("Screen / display", true),
    BATTERY("Battery", true),
    KEYBOARD("Keyboard", true),
    CHARGING_PORT("Charging port", true),
    MOTHERBOARD("Motherboard / logic board", true),
    COOLING_FAN("Cooling fan / thermal", true),
    STORAGE("Storage (SSD / HDD)", true),
    MEMORY("Memory (RAM)", true),
    SPEAKER("Speaker / audio", true),
    CAMERA("Camera", true),
    POWER_SUPPLY("Power supply / adapter", true),
    COMPRESSOR("Compressor / gas", true),
    MOTOR("Motor / drum", true),
    SOFTWARE("Software / OS", false),
    WATER_DAMAGE("Liquid damage treatment", false),
    GENERAL_INSPECTION("General inspection", false);

    private final String label;
    private final boolean partBased;

    RepairCategory(String label, boolean partBased) {
        this.label = label;
        this.partBased = partBased;
    }

    public String getLabel() { return label; }
    public boolean isPartBased() { return partBased; }
}
