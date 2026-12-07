package com.repairloop.service.engine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import com.repairloop.domain.DiagnosisRule;
import com.repairloop.domain.RepairCategory;

/**
 * Rule-based diagnosis. Each selected symptom contributes its rule weights to
 * the repair categories it points to; keywords found in the free-text
 * description contribute half weight. Scores are normalised to a confidence
 * percentage. This is deliberately transparent: every result lists the
 * evidence that produced it.
 */
public final class DiagnosisEngine {

    static final double KEYWORD_FACTOR = 0.5;
    static final int MAX_RESULTS = 3;

    public record Finding(RepairCategory category, int confidence, double score, List<String> evidence) {
    }

    public List<Finding> diagnose(Collection<DiagnosisRule> applicableRules, Set<String> selectedSymptoms,
                                  String description) {
        Map<RepairCategory, Double> scores = new EnumMap<>(RepairCategory.class);
        Map<RepairCategory, Set<String>> evidence = new EnumMap<>(RepairCategory.class);
        String text = description == null ? "" : description.toLowerCase(Locale.ROOT);

        for (DiagnosisRule rule : applicableRules) {
            RepairCategory cat = rule.getRepairCategory();
            if (selectedSymptoms != null && selectedSymptoms.contains(rule.getSymptomCode())) {
                scores.merge(cat, (double) rule.getWeight(), Double::sum);
                evidence.computeIfAbsent(cat, k -> new LinkedHashSet<>()).add("Symptom: " + rule.getSymptomLabel());
                continue;
            }
            String hit = firstKeywordHit(rule.getKeywords(), text);
            if (hit != null) {
                scores.merge(cat, rule.getWeight() * KEYWORD_FACTOR, Double::sum);
                evidence.computeIfAbsent(cat, k -> new LinkedHashSet<>()).add("Description mentions \"" + hit + "\"");
            }
        }

        double total = scores.values().stream().mapToDouble(Double::doubleValue).sum();
        if (total == 0) {
            return List.of(new Finding(RepairCategory.GENERAL_INSPECTION, 100, 0,
                    List.of("No rule matched; a technician will inspect the device")));
        }
        List<Finding> findings = new ArrayList<>();
        scores.forEach((cat, score) -> findings.add(new Finding(cat, (int) Math.round(score * 100 / total), score,
                List.copyOf(evidence.getOrDefault(cat, Set.of())))));
        findings.sort(Comparator.comparingDouble(Finding::score).reversed()
                .thenComparing(f -> f.category().ordinal()));
        return findings.size() > MAX_RESULTS ? findings.subList(0, MAX_RESULTS) : findings;
    }

    /** Negation cue within the few words before a keyword ("no water damage", "not overheating"). */
    private static final Pattern NEGATION_BEFORE =
            Pattern.compile("\\b(no|not|never|without|didn't|did not|isn't|wasn't)\\b(\\W+\\w+){0,2}\\W*$");
    /** Negation directly after a keyword ("spilled nothing"). */
    private static final Pattern NEGATION_AFTER = Pattern.compile("^\\W*(nothing|none)\\b");

    static String firstKeywordHit(String keywords, String text) {
        if (keywords == null || keywords.isBlank() || text.isBlank()) {
            return null;
        }
        for (String raw : keywords.split(",")) {
            String kw = raw.trim().toLowerCase(Locale.ROOT);
            if (kw.isEmpty()) {
                continue;
            }
            var m = Pattern.compile("\\b" + Pattern.quote(kw) + "\\b").matcher(text);
            while (m.find()) {
                String before = text.substring(Math.max(0, m.start() - 40), m.start());
                String after = text.substring(m.end());
                if (!NEGATION_BEFORE.matcher(before).find() && !NEGATION_AFTER.matcher(after).find()) {
                    return kw;
                }
            }
        }
        return null;
    }
}
