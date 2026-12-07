package com.repairloop.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.DiagnosisRule;
import com.repairloop.domain.RepairCategory;
import com.repairloop.service.engine.DiagnosisEngine;
import com.repairloop.service.engine.DiagnosisEngine.Finding;

class DiagnosisEngineTest {

    private final DiagnosisEngine engine = new DiagnosisEngine();

    private static DiagnosisRule rule(String code, RepairCategory cat, int weight, String keywords) {
        DiagnosisRule r = new DiagnosisRule();
        r.setDeviceCategory(DeviceCategory.LAPTOP);
        r.setSymptomCode(code);
        r.setSymptomLabel(code.toLowerCase());
        r.setRepairCategory(cat);
        r.setWeight(weight);
        r.setKeywords(keywords);
        return r;
    }

    private final List<DiagnosisRule> rules = List.of(
            rule("KEYS_NOT_WORKING", RepairCategory.KEYBOARD, 10, "keyboard,keys"),
            rule("NOT_CHARGING", RepairCategory.POWER_SUPPLY, 5, "charger"),
            rule("NOT_CHARGING", RepairCategory.BATTERY, 4, ""),
            rule("LIQUID_DAMAGE", RepairCategory.WATER_DAMAGE, 9, "spilled,water"));

    @Test
    void selectedSymptomGivesFullConfidence() {
        List<Finding> f = engine.diagnose(rules, Set.of("KEYS_NOT_WORKING"), "");
        assertThat(f).hasSize(1);
        assertThat(f.get(0).category()).isEqualTo(RepairCategory.KEYBOARD);
        assertThat(f.get(0).confidence()).isEqualTo(100);
    }

    @Test
    void multipleCategoriesAreNormalisedAndRanked() {
        List<Finding> f = engine.diagnose(rules, Set.of("NOT_CHARGING"), null);
        assertThat(f).extracting(Finding::category)
                .containsExactly(RepairCategory.POWER_SUPPLY, RepairCategory.BATTERY);
        assertThat(f.get(0).confidence() + f.get(1).confidence()).isEqualTo(100);
    }

    @Test
    void keywordsInDescriptionAddHalfWeight() {
        List<Finding> f = engine.diagnose(rules, Set.of(), "Coffee was spilled on it");
        assertThat(f.get(0).category()).isEqualTo(RepairCategory.WATER_DAMAGE);
        assertThat(f.get(0).score()).isEqualTo(4.5);
        assertThat(f.get(0).evidence()).anyMatch(e -> e.contains("spilled"));
    }

    @Test
    void negatedKeywordsAreIgnored() {
        assertThat(engine.diagnose(rules, Set.of(), "No liquid was spilled. Some keys are dead.").get(0).category())
                .isEqualTo(RepairCategory.KEYBOARD);
        assertThat(engine.diagnose(rules, Set.of(), "I spilled nothing on it").get(0).category())
                .isEqualTo(RepairCategory.GENERAL_INSPECTION);
    }

    @Test
    void noMatchFallsBackToGeneralInspection() {
        List<Finding> f = engine.diagnose(rules, Set.of(), "strange behaviour");
        assertThat(f).singleElement().extracting(Finding::category).isEqualTo(RepairCategory.GENERAL_INSPECTION);
    }
}
