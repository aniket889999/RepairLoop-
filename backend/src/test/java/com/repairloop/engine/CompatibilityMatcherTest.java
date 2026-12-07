package com.repairloop.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.repairloop.domain.Compatibility;
import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.DeviceModel;
import com.repairloop.domain.Part;
import com.repairloop.domain.RepairCategory;
import com.repairloop.service.engine.CompatibilityMatcher;
import com.repairloop.service.engine.CompatibilityMatcher.Match;
import com.repairloop.service.engine.CompatibilityMatcher.MatchType;

class CompatibilityMatcherTest {

    private final CompatibilityMatcher matcher = new CompatibilityMatcher();

    private static DeviceModel model(Map<String, String> specs) {
        DeviceModel m = new DeviceModel();
        m.setCategory(DeviceCategory.LAPTOP);
        m.setBrand("Lenovo");
        m.setModelName("LOQ");
        m.setReplacementCost(BigDecimal.TEN);
        m.setSpecs(new HashMap<>(specs));
        return m;
    }

    private static Part part(DeviceCategory dc, Map<String, String> specs) {
        Part p = new Part();
        p.setCategory(RepairCategory.SCREEN);
        p.setDeviceCategory(dc);
        p.setSpecs(new HashMap<>(specs));
        return p;
    }

    @Test
    void verifiedRecordWins() {
        Compatibility c = new Compatibility();
        c.setVerified(true);
        Match m = matcher.match(model(Map.of()), part(DeviceCategory.LAPTOP, Map.of()), c);
        assertThat(m.type()).isEqualTo(MatchType.VERIFIED);
        assertThat(m.score()).isEqualTo(100);
    }

    @Test
    void unverifiedRecordIsListed() {
        Match m = matcher.match(model(Map.of()), part(DeviceCategory.LAPTOP, Map.of()), new Compatibility());
        assertThat(m.type()).isEqualTo(MatchType.LISTED);
        assertThat(m.score()).isEqualTo(90);
    }

    @Test
    void allFitmentSpecsMustMatchIgnoringCaseAndSpaces() {
        DeviceModel model = model(Map.of("display_panel", "15.6-FHD-144-eDP40", "charger_watt", "170W"));
        Match m = matcher.match(model, part(DeviceCategory.LAPTOP,
                Map.of("fit:display_panel", "15.6-fhd-144-edp40 ", "fit:charger_watt", "170W", "brightness", "300")), null);
        assertThat(m.type()).isEqualTo(MatchType.SPEC_MATCH);
        assertThat(m.score()).isEqualTo(75);
        assertThat(m.reasons()).hasSize(2);
    }

    @Test
    void conflictingOrMissingSpecMeansIncompatible() {
        DeviceModel model = model(Map.of("display_panel", "15.6-FHD-60-eDP30"));
        assertThat(matcher.match(model, part(DeviceCategory.LAPTOP, Map.of("fit:display_panel", "15.6-FHD-144-eDP40")), null)).isNull();
        assertThat(matcher.match(model, part(DeviceCategory.LAPTOP, Map.of("fit:battery_connector", "X")), null)).isNull();
    }

    @Test
    void partWithoutFitmentSpecsOrWrongDeviceTypeIsNotInferred() {
        DeviceModel model = model(Map.of("display_panel", "A"));
        assertThat(matcher.match(model, part(DeviceCategory.LAPTOP, Map.of("size", "15")), null)).isNull();
        assertThat(matcher.match(model, part(DeviceCategory.SMARTPHONE, Map.of("fit:display_panel", "A")), null)).isNull();
    }
}
