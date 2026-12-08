package com.repairloop.domain;

/**
 * Device categories with reference figures used by the repair-vs-replace analyser.
 * Weights, footprints and fees are approximate averages, used for estimates only.
 */
public enum DeviceCategory {
    SMARTPHONE("Smartphone", 0.19, 60, 0.25, 5, 150),
    LAPTOP("Laptop", 2.2, 300, 0.20, 6, 250),
    TABLET("Tablet", 0.5, 100, 0.22, 5, 150),
    TELEVISION("Television", 15.0, 400, 0.15, 9, 300),
    REFRIGERATOR("Refrigerator", 60.0, 350, 0.10, 12, 350),
    WASHING_MACHINE("Washing machine", 70.0, 300, 0.10, 11, 350),
    AIR_CONDITIONER("Air conditioner", 40.0, 500, 0.10, 12, 400);

    private final String label;
    private final double weightKg;
    private final double manufacturingCo2Kg;
    private final double annualDepreciation;
    private final int typicalLifespanYears;
    /** Standard inspection / diagnostic fee in rupees, used by the cost estimator. */
    private final int inspectionFee;

    DeviceCategory(String label, double weightKg, double manufacturingCo2Kg,
                   double annualDepreciation, int typicalLifespanYears, int inspectionFee) {
        this.inspectionFee = inspectionFee;
        this.label = label;
        this.weightKg = weightKg;
        this.manufacturingCo2Kg = manufacturingCo2Kg;
        this.annualDepreciation = annualDepreciation;
        this.typicalLifespanYears = typicalLifespanYears;
    }

    public String getLabel() { return label; }
    public double getWeightKg() { return weightKg; }
    public double getManufacturingCo2Kg() { return manufacturingCo2Kg; }
    public double getAnnualDepreciation() { return annualDepreciation; }
    public int getTypicalLifespanYears() { return typicalLifespanYears; }
    public int getInspectionFee() { return inspectionFee; }
}
