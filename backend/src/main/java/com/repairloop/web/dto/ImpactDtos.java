package com.repairloop.web.dto;

import java.math.BigDecimal;
import java.util.List;

/** E-waste impact dashboard. Every figure is computed from repair records; per-device weights are estimates. */
public final class ImpactDtos {

    private ImpactDtos() {
    }

    public record CategoryImpact(String category, String label, long repaired, double ewasteKg, double co2Kg) {
    }

    public record MonthPoint(String month, long repaired) {
    }

    /**
     * @param devicesRepaired      completed repairs
     * @param devicesSaved         completed repairs that cost less than replacing the device
     * @param successRate          completed / (completed + cancelled), 0-1
     * @param ewasteAvoidedKg      sum of typical device weights of repaired devices (estimate)
     * @param co2AvoidedKg         sum of typical manufacturing CO2e of repaired devices (estimate)
     * @param customerSavings      sum over saved devices of (replacement cost - repair cost)
     * @param averageRepairCost    average approved quotation of completed repairs
     */
    public record ImpactDto(long devicesRepaired, long devicesSaved, long activeRepairs, long cancelledRepairs,
                            double successRate, double ewasteAvoidedKg, double co2AvoidedKg,
                            BigDecimal customerSavings, BigDecimal averageRepairCost,
                            List<CategoryImpact> byCategory, List<MonthPoint> lastSixMonths,
                            List<String> assumptions) {
    }
}
