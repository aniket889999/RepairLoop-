package com.repairloop.service.engine;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.repairloop.domain.DeviceCategory;

/**
 * Repair-vs-replace decision support.
 *
 * <pre>
 * saving        = replacementCost - repairCost
 * ratio         = repairCost / replacementCost
 * currentValue  = replacementCost * (1 - annualDepreciation)^age
 * REPAIR        ratio <= 0.50 and the device is within its typical lifespan
 * CONSIDER      ratio <= 0.75, or cheap repair on a device past its typical lifespan
 * REPLACE       otherwise, or the repair costs more than the device is currently worth when old
 * </pre>
 * Environmental figures are approximate averages per device category.
 */
public final class RepairReplaceCalculator {

    public enum Recommendation { REPAIR, CONSIDER, REPLACE }

    public record Result(BigDecimal repairCost, BigDecimal replacementCost, BigDecimal saving, double savingPercent,
                         double repairToReplaceRatio, Integer deviceAgeYears, BigDecimal estimatedCurrentValue,
                         int typicalLifespanYears, Recommendation recommendation, String explanation,
                         double ewasteAvoidedKg, double co2AvoidedKg, String disclaimer) {
    }

    static final String DISCLAIMER = "This is an estimate based on typical prices and device lifespans. "
            + "It is not a guarantee of the device's future lifespan or performance.";

    public Result analyse(DeviceCategory category, BigDecimal repairCost, BigDecimal replacementCost,
                          Integer ageYears) {
        if (repairCost == null || repairCost.signum() < 0) {
            throw new IllegalArgumentException("Repair cost must be zero or positive");
        }
        if (replacementCost == null || replacementCost.signum() <= 0) {
            throw new IllegalArgumentException("Replacement cost must be positive");
        }
        BigDecimal saving = replacementCost.subtract(repairCost).setScale(2, RoundingMode.HALF_UP);
        double ratio = repairCost.doubleValue() / replacementCost.doubleValue();
        double savingPct = round(100 * saving.doubleValue() / replacementCost.doubleValue());

        int age = ageYears == null ? 0 : Math.max(0, ageYears);
        BigDecimal currentValue = replacementCost
                .multiply(BigDecimal.valueOf(Math.pow(1 - category.getAnnualDepreciation(), age)))
                .setScale(2, RoundingMode.HALF_UP);
        boolean pastLifespan = age >= category.getTypicalLifespanYears();

        Recommendation rec;
        String why;
        if (ratio > 0.75) {
            rec = Recommendation.REPLACE;
            why = "The repair costs more than 75% of a new device.";
        } else if (pastLifespan && repairCost.compareTo(currentValue) > 0) {
            rec = Recommendation.REPLACE;
            why = "The device is past its typical " + category.getTypicalLifespanYears()
                    + "-year lifespan and the repair costs more than its current value.";
        } else if (ratio > 0.5) {
            rec = Recommendation.CONSIDER;
            why = "The repair costs between 50% and 75% of a new device; compare features and remaining life.";
        } else if (pastLifespan) {
            rec = Recommendation.CONSIDER;
            why = "The repair is affordable, but the device is past its typical lifespan.";
        } else {
            rec = Recommendation.REPAIR;
            why = "Repairing saves " + Math.round(savingPct) + "% of the cost of a new device.";
        }

        boolean repairs = rec != Recommendation.REPLACE;
        return new Result(repairCost.setScale(2, RoundingMode.HALF_UP), replacementCost.setScale(2, RoundingMode.HALF_UP),
                saving, savingPct, round(ratio), ageYears, currentValue, category.getTypicalLifespanYears(), rec, why,
                repairs ? category.getWeightKg() : 0, repairs ? category.getManufacturingCo2Kg() : 0, DISCLAIMER);
    }

    static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
