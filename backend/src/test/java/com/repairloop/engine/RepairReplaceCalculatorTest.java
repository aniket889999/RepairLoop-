package com.repairloop.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.service.engine.RepairReplaceCalculator;
import com.repairloop.service.engine.RepairReplaceCalculator.Recommendation;
import com.repairloop.service.engine.RepairReplaceCalculator.Result;

class RepairReplaceCalculatorTest {

    private final RepairReplaceCalculator calc = new RepairReplaceCalculator();

    @Test
    void specExampleRepairSavesTwelveThousand() {
        Result r = calc.analyse(DeviceCategory.LAPTOP, BigDecimal.valueOf(3000), BigDecimal.valueOf(15000), 1);
        assertThat(r.saving()).isEqualByComparingTo("12000");
        assertThat(r.savingPercent()).isEqualTo(80.0);
        assertThat(r.recommendation()).isEqualTo(Recommendation.REPAIR);
        assertThat(r.ewasteAvoidedKg()).isEqualTo(2.2);
        assertThat(r.disclaimer()).contains("not a guarantee");
    }

    @Test
    void expensiveRepairSuggestsReplacement() {
        Result r = calc.analyse(DeviceCategory.SMARTPHONE, BigDecimal.valueOf(16000), BigDecimal.valueOf(20000), 1);
        assertThat(r.recommendation()).isEqualTo(Recommendation.REPLACE);
        assertThat(r.ewasteAvoidedKg()).isZero();
    }

    @Test
    void midRangeRatioIsConsider() {
        Result r = calc.analyse(DeviceCategory.LAPTOP, BigDecimal.valueOf(6000), BigDecimal.valueOf(10000), 1);
        assertThat(r.recommendation()).isEqualTo(Recommendation.CONSIDER);
    }

    @Test
    void oldDeviceWorthLessThanRepairIsReplace() {
        // 8-year-old phone: current value 20000 * 0.75^8 ≈ 2002, repair 5000 is 25% of new price
        Result r = calc.analyse(DeviceCategory.SMARTPHONE, BigDecimal.valueOf(5000), BigDecimal.valueOf(20000), 8);
        assertThat(r.recommendation()).isEqualTo(Recommendation.REPLACE);
        assertThat(r.estimatedCurrentValue()).isLessThan(BigDecimal.valueOf(5000));
    }

    @Test
    void rejectsInvalidInput() {
        assertThatThrownBy(() -> calc.analyse(DeviceCategory.LAPTOP, BigDecimal.ONE, BigDecimal.ZERO, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
