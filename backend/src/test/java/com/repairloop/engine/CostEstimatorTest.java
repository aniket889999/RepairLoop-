package com.repairloop.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.RepairCategory;
import com.repairloop.service.engine.CostEstimator;
import com.repairloop.service.engine.CostEstimator.Estimate;
import com.repairloop.service.engine.CostEstimator.Input;

class CostEstimatorTest {

    private final CostEstimator estimator = new CostEstimator();

    @Test
    void addsPartsLabourAndAdditionalCharges() {
        // Laptop keyboard: part 3400, 1.5 h at 500/h, inspection 250 + 5% consumables (170)
        Estimate e = estimator.estimate(new Input(DeviceCategory.LAPTOP, RepairCategory.KEYBOARD,
                new BigDecimal("3400"), "OEM keyboard", new BigDecimal("500"), "market rate"));
        assertThat(e.partsCost()).isEqualByComparingTo("3400");
        assertThat(e.labourCost()).isEqualByComparingTo("750");
        assertThat(e.additionalCost()).isEqualByComparingTo("420");
        assertThat(e.total()).isEqualByComparingTo("4570");
        assertThat(e.low()).isEqualByComparingTo("3880");
        assertThat(e.high()).isEqualByComparingTo("5260");
        assertThat(e.lines()).extracting(CostEstimator.Line::code)
                .containsExactly("PARTS", "LABOUR", "INSPECTION", "CONSUMABLES");
        BigDecimal sum = e.lines().stream().map(CostEstimator.Line::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sum).isEqualByComparingTo(e.total());
    }

    @Test
    void serviceRepairsIgnoreThePartPrice() {
        Estimate e = estimator.estimate(new Input(DeviceCategory.LAPTOP, RepairCategory.SOFTWARE,
                new BigDecimal("9999"), "ignored", new BigDecimal("500"), "market rate"));
        assertThat(e.partsCost()).isZero();
        assertThat(e.total()).isEqualByComparingTo(e.labourCost().add(new BigDecimal("250")));
    }

    @Test
    void comparesQuotationWithEstimate() {
        assertThat(estimator.compare(new BigDecimal("1000"), new BigDecimal("1100")).verdict()).isEqualTo("IN_LINE");
        var above = estimator.compare(new BigDecimal("1000"), new BigDecimal("1300"));
        assertThat(above.verdict()).isEqualTo("ABOVE_ESTIMATE");
        assertThat(above.differencePct()).isEqualTo(30.0);
        assertThat(above.difference()).isEqualByComparingTo("300");
        assertThat(estimator.compare(new BigDecimal("1000"), new BigDecimal("700")).verdict())
                .isEqualTo("BELOW_ESTIMATE");
    }
}
