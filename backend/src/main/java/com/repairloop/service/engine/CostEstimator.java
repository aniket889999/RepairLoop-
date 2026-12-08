package com.repairloop.service.engine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.RepairCategory;

/**
 * Repair cost estimator (pure, no framework dependencies).
 *
 * <pre>
 * parts       = price of the chosen compatible part (0 for repairs without parts)
 * labour      = hourly rate x standard hours for the repair category
 * additional  = inspection fee for the device type + consumables and handling (5% of parts)
 * total       = parts + labour + additional
 * range       = total -15% .. +15%  (typical spread between technicians and part grades)
 * </pre>
 *
 * A final quotation is compared against the estimate with {@link #compare}.
 */
public final class CostEstimator {

    public static final BigDecimal CONSUMABLES_RATE = new BigDecimal("0.05");
    public static final BigDecimal RANGE = new BigDecimal("0.15");
    /** A quotation within this fraction of the estimate is reported as "in line". */
    public static final double TOLERANCE = 0.15;

    public record Input(DeviceCategory deviceCategory, RepairCategory repairCategory, BigDecimal partPrice,
                        String partName, BigDecimal hourlyRate, String rateSource) {
    }

    public record Line(String code, String label, BigDecimal amount, String basis) {
    }

    public record Estimate(BigDecimal partsCost, BigDecimal labourCost, BigDecimal additionalCost, BigDecimal total,
                           BigDecimal low, BigDecimal high, double labourHours, List<Line> lines) {
    }

    public record Comparison(BigDecimal estimated, BigDecimal quoted, BigDecimal difference, double differencePct,
                             String verdict, String explanation) {
    }

    public Estimate estimate(Input in) {
        RepairCategory cat = in.repairCategory() == null ? RepairCategory.GENERAL_INSPECTION : in.repairCategory();
        BigDecimal part = cat.isPartBased() && in.partPrice() != null ? in.partPrice() : BigDecimal.ZERO;
        double hours = cat.getStandardHours();
        BigDecimal labour = money(in.hourlyRate().multiply(BigDecimal.valueOf(hours)));
        BigDecimal inspection = BigDecimal.valueOf(in.deviceCategory().getInspectionFee());
        BigDecimal consumables = money(part.multiply(CONSUMABLES_RATE));
        BigDecimal additional = inspection.add(consumables);
        BigDecimal total = part.add(labour).add(additional);

        List<Line> lines = new ArrayList<>();
        lines.add(new Line("PARTS", "Spare parts", money(part), part.signum() == 0
                ? (cat.isPartBased() ? "No compatible part priced yet" : "No part needed for " + cat.getLabel())
                : in.partName()));
        lines.add(new Line("LABOUR", "Technician labour", labour,
                fmt(hours) + " h × ₹" + money(in.hourlyRate()).toPlainString() + "/h (" + in.rateSource() + ")"));
        lines.add(new Line("INSPECTION", "Inspection fee", inspection,
                "Standard fee for a " + in.deviceCategory().getLabel().toLowerCase()));
        lines.add(new Line("CONSUMABLES", "Consumables & handling", consumables, "5% of the parts cost"));
        return new Estimate(money(part), labour, money(additional), money(total),
                round10(total.multiply(BigDecimal.ONE.subtract(RANGE))),
                round10(total.multiply(BigDecimal.ONE.add(RANGE))), hours, lines);
    }

    public Comparison compare(BigDecimal estimated, BigDecimal quoted) {
        BigDecimal diff = quoted.subtract(estimated);
        double pct = estimated.signum() == 0 ? 0 : diff.doubleValue() / estimated.doubleValue();
        String verdict;
        String why;
        if (Math.abs(pct) <= TOLERANCE) {
            verdict = "IN_LINE";
            why = "The quotation is within 15% of the platform estimate.";
        } else if (pct > 0) {
            verdict = "ABOVE_ESTIMATE";
            why = "The quotation is " + Math.round(pct * 100) + "% above the estimate. Ask the technician what the "
                    + "inspection found, or compare the part grade and warranty.";
        } else {
            verdict = "BELOW_ESTIMATE";
            why = "The quotation is " + Math.round(-pct * 100) + "% below the estimate. Check the part quality and "
                    + "warranty offered.";
        }
        return new Comparison(money(estimated), money(quoted), money(diff), Math.round(pct * 1000) / 10.0, verdict, why);
    }

    static BigDecimal money(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal round10(BigDecimal v) {
        return v.divide(BigDecimal.TEN, 0, RoundingMode.HALF_UP).multiply(BigDecimal.TEN).setScale(2, RoundingMode.UNNECESSARY);
    }

    private static String fmt(double h) {
        return h == Math.floor(h) ? String.valueOf((int) h) : String.valueOf(h);
    }
}
