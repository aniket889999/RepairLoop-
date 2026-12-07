package com.repairloop.service.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.repairloop.domain.Compatibility;
import com.repairloop.domain.DeviceModel;
import com.repairloop.domain.Part;

/**
 * Decides whether a part fits a device model.
 * <ol>
 *   <li>An explicit compatibility record wins (verified: 100, listed: 90).</li>
 *   <li>Otherwise every {@code fit:} spec of the part must equal the device
 *       model's spec of the same key (case/space insensitive). A full match
 *       gives 70-85 depending on how many fitment keys were checked.</li>
 *   <li>Any missing or conflicting fitment key means "not compatible".</li>
 * </ol>
 */
public final class CompatibilityMatcher {

    public enum MatchType { VERIFIED, LISTED, SPEC_MATCH }

    public record Match(MatchType type, int score, List<String> reasons) {
    }

    /** @param record explicit compatibility record, or null */
    public Match match(DeviceModel model, Part part, Compatibility record) {
        if (part.getDeviceCategory() != model.getCategory()) {
            return null;
        }
        if (record != null) {
            List<String> reasons = new ArrayList<>();
            reasons.add(record.isVerified() ? "Verified compatibility record" : "Listed in compatibility database");
            if (record.getNotes() != null && !record.getNotes().isBlank()) {
                reasons.add(record.getNotes());
            }
            return new Match(record.isVerified() ? MatchType.VERIFIED : MatchType.LISTED,
                    record.isVerified() ? 100 : 90, reasons);
        }
        return matchBySpecs(model.getSpecs(), part.getSpecs());
    }

    Match matchBySpecs(Map<String, String> modelSpecs, Map<String, String> partSpecs) {
        List<String> reasons = new ArrayList<>();
        int checked = 0;
        for (Map.Entry<String, String> e : partSpecs.entrySet()) {
            if (!e.getKey().startsWith(Part.FIT_PREFIX)) {
                continue;
            }
            String key = e.getKey().substring(Part.FIT_PREFIX.length());
            String required = normalise(e.getValue());
            String actual = normalise(modelSpecs.get(key));
            if (actual == null || !actual.equals(required)) {
                return null;
            }
            checked++;
            reasons.add(key.replace('_', ' ') + " matches (" + e.getValue() + ")");
        }
        if (checked == 0) {
            return null;
        }
        return new Match(MatchType.SPEC_MATCH, 70 + Math.min(checked - 1, 3) * 5, reasons);
    }

    static String normalise(String v) {
        return v == null ? null : v.trim().replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }
}
