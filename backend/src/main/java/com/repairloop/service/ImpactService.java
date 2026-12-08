package com.repairloop.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.repairloop.config.AppProperties;
import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.DeviceModel;
import com.repairloop.domain.RepairRequest;
import com.repairloop.domain.RepairStatus;
import com.repairloop.repository.RepairRequestRepository;
import com.repairloop.web.dto.ImpactDtos.CategoryImpact;
import com.repairloop.web.dto.ImpactDtos.ImpactDto;
import com.repairloop.web.dto.ImpactDtos.MonthPoint;

/** E-waste impact dashboard, calculated from completed and cancelled repairs in the database. */
@Service
@Transactional(readOnly = true)
public class ImpactService {

    private final RepairRequestRepository repairs;
    private final boolean demoData;

    public ImpactService(RepairRequestRepository repairs, AppProperties props) {
        this.repairs = repairs;
        this.demoData = props.seed() != null && props.seed().demoData();
    }

    public ImpactDto impact() {
        List<RepairRequest> completed = repairs.findByStatus(RepairStatus.COMPLETED);
        long cancelled = repairs.countByStatus(RepairStatus.CANCELLED);
        long active = repairs.count() - completed.size() - cancelled;

        Map<DeviceCategory, long[]> counts = new EnumMap<>(DeviceCategory.class);
        double ewaste = 0;
        double co2 = 0;
        long saved = 0;
        BigDecimal savings = BigDecimal.ZERO;
        BigDecimal costSum = BigDecimal.ZERO;
        int costN = 0;
        for (RepairRequest r : completed) {
            DeviceModel m = r.getDevice().getDeviceModel();
            DeviceCategory c = m.getCategory();
            counts.computeIfAbsent(c, k -> new long[1])[0]++;
            ewaste += c.getWeightKg();
            co2 += c.getManufacturingCo2Kg();
            BigDecimal cost = r.getAcceptedEstimate() != null ? r.getAcceptedEstimate().getTotalCost()
                    : r.getEstimatedTotalCost();
            if (cost != null) {
                costSum = costSum.add(cost);
                costN++;
                if (cost.compareTo(m.getReplacementCost()) < 0) {
                    saved++;
                    savings = savings.add(m.getReplacementCost().subtract(cost));
                }
            }
        }
        List<CategoryImpact> byCategory = new ArrayList<>();
        counts.forEach((c, n) -> byCategory.add(new CategoryImpact(c.name(), c.getLabel(), n[0],
                round1(n[0] * c.getWeightKg()), Math.round(n[0] * c.getManufacturingCo2Kg()))));
        byCategory.sort((a, b) -> Long.compare(b.repaired(), a.repaired()));

        Map<YearMonth, Long> months = new LinkedHashMap<>();
        YearMonth now = YearMonth.now();
        for (int i = 5; i >= 0; i--) {
            months.put(now.minusMonths(i), 0L);
        }
        for (RepairRequest r : completed) {
            if (r.getCompletedAt() != null) {
                months.computeIfPresent(YearMonth.from(r.getCompletedAt()), (k, v) -> v + 1);
            }
        }
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);
        List<MonthPoint> trend = months.entrySet().stream()
                .map(e -> new MonthPoint(e.getKey().format(fmt), e.getValue())).toList();

        long closed = completed.size() + cancelled;
        return new ImpactDto(completed.size(), saved, active, cancelled,
                closed == 0 ? 0 : Math.round(completed.size() * 1000.0 / closed) / 1000.0, round1(ewaste),
                Math.round(co2), savings.setScale(0, RoundingMode.HALF_UP),
                costN == 0 ? BigDecimal.ZERO : costSum.divide(BigDecimal.valueOf(costN), 0, RoundingMode.HALF_UP),
                byCategory, trend, assumptions());
    }

    private List<String> assumptions() {
        List<String> a = new ArrayList<>();
        if (demoData) {
            a.add("Sample data: this instance was started with demo repairs, so the totals include them.");
        }
        a.addAll(List.of(
                        "Counts, costs and dates come from repair records in the database.",
                        "E-waste avoided uses a typical weight per device type (for example 0.19 kg for a "
                                + "smartphone, 2.2 kg for a laptop); it is an estimate.",
                        "CO2e avoided uses typical manufacturing footprints per device type; it is an estimate.",
                        "A device counts as saved when its repair cost less than buying a replacement.",
                        "Success rate = completed repairs / (completed + cancelled)."));
        return a;
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
